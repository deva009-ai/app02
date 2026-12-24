package com.householdbox.app.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID

data class FamilyMember(
    val uid: String,
    val displayName: String,
    val email: String,
    val role: String,
)

data class FamilyAccount(
    val id: String,
    val name: String,
    val ownerUid: String,
    val inviteCode: String,
    val inviteExpiresAtMillis: Long,
    val members: List<FamilyMember>,
)

class FirebaseHouseholdRepository private constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
) {
    val currentUser: FirebaseUser?
        get() = auth.currentUser

    fun addAuthStateListener(listener: FirebaseAuth.AuthStateListener) {
        auth.addAuthStateListener(listener)
    }

    fun removeAuthStateListener(listener: FirebaseAuth.AuthStateListener) {
        auth.removeAuthStateListener(listener)
    }

    suspend fun signIn(email: String, password: String): FirebaseUser =
        auth.signInWithEmailAndPassword(email.trim(), password).await().user
            ?: error("Firebase signed in without returning a user.")

    suspend fun createAccount(profile: UserProfile, password: String): FirebaseUser {
        val user = auth.createUserWithEmailAndPassword(profile.email.trim(), password)
            .await()
            .user
            ?: error("Firebase created an account without returning a user.")
        user.updateProfile(
            UserProfileChangeRequest.Builder()
                .setDisplayName(profile.name.trim())
                .build(),
        ).await()
        return user
    }

    fun signOut() {
        auth.signOut()
    }

    suspend fun loadFamilyAccount(uid: String): FamilyAccount? {
        val userSnapshot = firestore.collection(USERS).document(uid).get().await()
        val familyId = userSnapshot.getString(FAMILY_ID_FIELD) ?: return null
        val familySnapshot = firestore.collection(FAMILIES).document(familyId).get().await()
        check(familySnapshot.exists()) {
            "Your account points to a family that no longer exists. Contact the family owner."
        }
        val memberSnapshots = familySnapshot.reference
            .collection(MEMBERS)
            .orderBy(JOINED_AT_FIELD, Query.Direction.ASCENDING)
            .get()
            .await()
        return familySnapshot.toFamilyAccount(memberSnapshots.documents.map { it.toFamilyMember() })
    }

    suspend fun createFamily(
        uid: String,
        displayName: String,
        email: String,
        familyName: String,
        localGroceries: List<GroceryItem>,
    ): FamilyAccount {
        val normalizedName = familyName.trim()
        require(normalizedName.length in 2..60) { "Family name must be between 2 and 60 characters." }
        requireNoFamily(uid)

        val familyId = UUID.randomUUID().toString()
        val inviteCode = newInviteCode()
        val now = System.currentTimeMillis()
        val expiresAt = now + INVITE_VALIDITY_MILLIS
        val family = firestore.collection(FAMILIES).document(familyId)
        val member = family.collection(MEMBERS).document(uid)
        val invite = firestore.collection(FAMILY_INVITES).document(inviteCode)
        val user = firestore.collection(USERS).document(uid)
        val batch = firestore.batch()
        batch.set(
            family,
            mapOf(
                "name" to normalizedName,
                "ownerUid" to uid,
                "inviteCode" to inviteCode,
                "inviteExpiresAtMillis" to expiresAt,
                "createdAtMillis" to now,
            ),
        )
        batch.set(member, memberData(uid, displayName, email, OWNER_ROLE, now))
        batch.set(user, mapOf(FAMILY_ID_FIELD to familyId))
        batch.set(invite, inviteData(familyId, uid, expiresAt, now))
        batch.commit().await()
        saveGroceryItems(familyId, localGroceries)
        return loadFamilyAccount(uid) ?: error("The new family account could not be loaded.")
    }

    suspend fun joinFamily(
        uid: String,
        displayName: String,
        email: String,
        inviteCode: String,
        localGroceries: List<GroceryItem>,
        mergeLocalGroceries: Boolean,
    ): FamilyAccount {
        val code = inviteCode.trim().uppercase(Locale.ROOT)
        require(code.length == INVITE_CODE_LENGTH) { "Enter the 12-character family invite code." }
        requireNoFamily(uid)
        val inviteRef = firestore.collection(FAMILY_INVITES).document(code)
        val userRef = firestore.collection(USERS).document(uid)
        val joinedAt = System.currentTimeMillis()

        val familyId = firestore.runTransaction { transaction ->
            val invite = transaction.get(inviteRef)
            check(invite.getBoolean("active") == true) {
                "That invite code is invalid or has expired."
            }
            val expiresAt = invite.getLong("expiresAtMillis")
                ?: error("The family invite is missing its expiry date.")
            check(expiresAt > joinedAt) { "That invite code has expired. Ask the family owner for a new one." }
            val inviteFamilyId = invite.getString("familyId")
                ?: error("The family invite is invalid.")
            val familyRef = firestore.collection(FAMILIES).document(inviteFamilyId)
            val existingUser = transaction.get(userRef)
            check(existingUser.getString(FAMILY_ID_FIELD).isNullOrBlank()) {
                "This account already belongs to a family."
            }
            val memberRef = familyRef.collection(MEMBERS).document(uid)
            transaction.set(
                memberRef,
                memberData(uid, displayName, email, MEMBER_ROLE, joinedAt) + ("inviteCode" to code),
            )
            transaction.set(userRef, mapOf(FAMILY_ID_FIELD to inviteFamilyId))
            inviteFamilyId
        }.await()

        if (mergeLocalGroceries) {
            saveGroceryItems(familyId, localGroceries)
        }
        return loadFamilyAccount(uid) ?: error("The family account could not be loaded after joining.")
    }

    suspend fun rotateInviteCode(familyId: String, ownerUid: String): String {
        val familyRef = firestore.collection(FAMILIES).document(familyId)
        val family = familyRef.get().await()
        check(family.getString("ownerUid") == ownerUid) {
            "Only the family owner can create a new invite code."
        }
        val oldCode = family.getString("inviteCode")
            ?: error("The family account has no current invite code.")
        val newCode = newInviteCode()
        val now = System.currentTimeMillis()
        val expiresAt = now + INVITE_VALIDITY_MILLIS
        val batch = firestore.batch()
        batch.update(
            familyRef,
            mapOf(
                "inviteCode" to newCode,
                "inviteExpiresAtMillis" to expiresAt,
            ),
        )
        batch.set(
            firestore.collection(FAMILY_INVITES).document(newCode),
            inviteData(familyId, ownerUid, expiresAt, now),
        )
        batch.delete(firestore.collection(FAMILY_INVITES).document(oldCode))
        batch.commit().await()
        return newCode
    }

    suspend fun renameFamily(
        familyId: String,
        ownerUid: String,
        familyName: String,
    ): FamilyAccount {
        val normalizedName = familyName.trim()
        require(normalizedName.length in 2..60) {
            "Family name must be between 2 and 60 characters."
        }
        val familyRef = firestore.collection(FAMILIES).document(familyId)
        val family = familyRef.get().await()
        check(family.getString("ownerUid") == ownerUid) {
            "Only the family owner can change the household name."
        }
        familyRef.update("name", normalizedName).await()
        return loadFamilyAccount(ownerUid)
            ?: error("The family account could not be loaded after updating its name.")
    }

    suspend fun upsertGrocery(familyId: String, item: GroceryItem) {
        validateGrocery(item)
        firestore.collection(FAMILIES)
            .document(familyId)
            .collection(GROCERIES)
            .document(item.id)
            .set(item.toFirestoreData())
            .await()
    }

    suspend fun deleteGrocery(familyId: String, productId: String) {
        firestore.collection(FAMILIES)
            .document(familyId)
            .collection(GROCERIES)
            .document(productId)
            .delete()
            .await()
    }

    fun observeGroceries(
        familyId: String,
        onChanged: (List<GroceryItem>) -> Unit,
        onError: (Exception) -> Unit,
    ): ListenerRegistration =
        firestore.collection(FAMILIES)
            .document(familyId)
            .collection(GROCERIES)
            .orderBy("name", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError(error)
                    return@addSnapshotListener
                }
                if (snapshot == null) {
                    onError(IllegalStateException("The shared grocery list could not be loaded."))
                    return@addSnapshotListener
                }
                try {
                    onChanged(snapshot.documents.map { it.toGroceryItem() })
                } catch (error: Exception) {
                    onError(error)
                }
            }

    fun observeFamilyMembers(
        familyId: String,
        onChanged: (List<FamilyMember>) -> Unit,
        onError: (Exception) -> Unit,
    ): ListenerRegistration =
        firestore.collection(FAMILIES)
            .document(familyId)
            .collection(MEMBERS)
            .orderBy(JOINED_AT_FIELD, Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError(error)
                    return@addSnapshotListener
                }
                if (snapshot == null) {
                    onError(IllegalStateException("The family member list could not be loaded."))
                    return@addSnapshotListener
                }
                try {
                    onChanged(snapshot.documents.map { it.toFamilyMember() })
                } catch (error: Exception) {
                    onError(error)
                }
            }

    private suspend fun requireNoFamily(uid: String) {
        val existing = firestore.collection(USERS).document(uid).get().await()
        check(existing.getString(FAMILY_ID_FIELD).isNullOrBlank()) {
            "This account already belongs to a family."
        }
    }

    private suspend fun saveGroceryItems(familyId: String, items: List<GroceryItem>) {
        items.forEach(::validateGrocery)
        items.chunked(MAX_BATCH_WRITES).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { item ->
                batch.set(
                    firestore.collection(FAMILIES)
                        .document(familyId)
                        .collection(GROCERIES)
                        .document(item.id),
                    item.toFirestoreData(),
                )
            }
            batch.commit().await()
        }
    }

    private fun newInviteCode(): String =
        buildString(INVITE_CODE_LENGTH) {
            repeat(INVITE_CODE_LENGTH) {
                append(INVITE_ALPHABET[random.nextInt(INVITE_ALPHABET.length)])
            }
        }

    private fun memberData(
        uid: String,
        displayName: String,
        email: String,
        role: String,
        joinedAtMillis: Long,
    ): Map<String, Any> =
        mapOf(
            "uid" to uid,
            "displayName" to displayName.trim().ifBlank { email.trim() },
            "email" to email.trim(),
            "role" to role,
            JOINED_AT_FIELD to joinedAtMillis,
        )

    private fun inviteData(
        familyId: String,
        createdBy: String,
        expiresAtMillis: Long,
        createdAtMillis: Long,
    ): Map<String, Any> =
        mapOf(
            "familyId" to familyId,
            "createdBy" to createdBy,
            "active" to true,
            "expiresAtMillis" to expiresAtMillis,
            "createdAtMillis" to createdAtMillis,
        )

    private fun validateGrocery(item: GroceryItem) {
        require(item.id.isNotBlank()) { "Grocery product id cannot be blank." }
        require(item.name.isNotBlank()) { "Grocery product name cannot be blank." }
        require(item.lowStockThreshold >= 0) { "Low-stock threshold cannot be negative." }
        require(item.stockQuantity == null || item.stockQuantity >= 0) {
            "Grocery stock quantity cannot be negative."
        }
    }

    private fun GroceryItem.toFirestoreData(): Map<String, Any?> =
        mapOf(
            "name" to name,
            "quantity" to quantity,
            "isChecked" to isChecked,
            "stockQuantity" to stockQuantity,
            "lowStockThreshold" to lowStockThreshold,
            "category" to category,
            "unit" to unit,
            "purchaseDateMillis" to purchaseDateMillis,
            "expiryDateMillis" to expiryDateMillis,
            "isOnShoppingList" to isOnShoppingList,
            "isShoppingSuggestionDismissed" to isShoppingSuggestionDismissed,
        )

    private fun DocumentSnapshot.toFamilyAccount(members: List<FamilyMember>): FamilyAccount =
        FamilyAccount(
            id = id,
            name = getString("name") ?: error("Family name is missing."),
            ownerUid = getString("ownerUid") ?: error("Family owner is missing."),
            inviteCode = getString("inviteCode") ?: error("Family invite code is missing."),
            inviteExpiresAtMillis = getLong("inviteExpiresAtMillis")
                ?: error("Family invite expiry is missing."),
            members = members,
        )

    private fun DocumentSnapshot.toFamilyMember(): FamilyMember {
        val data = data ?: error("Family member ${id} is empty.")
        return FamilyMember(
            uid = id,
            displayName = data["displayName"] as? String
                ?: error("Family member ${id} has no display name."),
            email = data["email"] as? String ?: "",
            role = data["role"] as? String ?: error("Family member ${id} has no role."),
        )
    }

    private fun DocumentSnapshot.toGroceryItem(): GroceryItem {
        val data = data ?: error("Shared grocery ${id} is empty.")
        return GroceryItem(
            id = id,
            name = data.requiredString("name"),
            quantity = data.requiredString("quantity"),
            isChecked = data.requiredBoolean("isChecked"),
            stockQuantity = data.nullableInteger("stockQuantity"),
            lowStockThreshold = data.requiredInteger("lowStockThreshold"),
            category = data.requiredString("category"),
            unit = data.requiredString("unit"),
            purchaseDateMillis = data.nullableLong("purchaseDateMillis"),
            expiryDateMillis = data.nullableLong("expiryDateMillis"),
            isOnShoppingList = data.requiredBoolean("isOnShoppingList"),
            isShoppingSuggestionDismissed = data.requiredBoolean("isShoppingSuggestionDismissed"),
        )
    }

    private fun Map<String, Any?>.requiredString(key: String): String =
        this[key] as? String ?: error("Shared grocery field '$key' is invalid.")

    private fun Map<String, Any?>.requiredBoolean(key: String): Boolean =
        this[key] as? Boolean ?: error("Shared grocery field '$key' is invalid.")

    private fun Map<String, Any?>.requiredInteger(key: String): Int =
        (this[key] as? Number)?.toInt() ?: error("Shared grocery field '$key' is invalid.")

    private fun Map<String, Any?>.nullableInteger(key: String): Int? =
        when (val value = this[key]) {
            null -> null
            is Number -> value.toInt()
            else -> error("Shared grocery field '$key' is invalid.")
        }

    private fun Map<String, Any?>.nullableLong(key: String): Long? =
        when (val value = this[key]) {
            null -> null
            is Number -> value.toLong()
            else -> error("Shared grocery field '$key' is invalid.")
        }

    companion object {
        private const val USERS = "users"
        private const val FAMILIES = "families"
        private const val MEMBERS = "members"
        private const val GROCERIES = "groceries"
        private const val FAMILY_INVITES = "familyInvites"
        private const val FAMILY_ID_FIELD = "familyId"
        private const val JOINED_AT_FIELD = "joinedAtMillis"
        private const val OWNER_ROLE = "owner"
        private const val MEMBER_ROLE = "member"
        private const val INVITE_CODE_LENGTH = 12
        private const val MAX_BATCH_WRITES = 400
        private const val INVITE_VALIDITY_MILLIS = 14L * 24 * 60 * 60 * 1000
        private const val INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private val random = SecureRandom()

        fun createIfConfigured(context: Context): FirebaseHouseholdRepository? {
            val app = FirebaseApp.getApps(context).firstOrNull() ?: return null
            return FirebaseHouseholdRepository(
                auth = FirebaseAuth.getInstance(app),
                firestore = FirebaseFirestore.getInstance(app),
            )
        }
    }
}
