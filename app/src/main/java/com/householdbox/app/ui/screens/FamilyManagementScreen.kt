package com.householdbox.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.householdbox.app.data.FamilyAccount
import com.householdbox.app.data.GroceryItem
import com.householdbox.app.ui.components.ScreenHeader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun FamilyManagementScreen(
    userId: String?,
    userDisplayName: String?,
    userEmail: String?,
    firebaseConfigured: Boolean,
    account: FamilyAccount?,
    familyLoadError: String?,
    localGroceries: List<GroceryItem>,
    onRetryLoad: suspend () -> Unit,
    onCreateFamily: suspend (String) -> Unit,
    onJoinFamily: suspend (String, Boolean) -> Unit,
    onRotateInviteCode: suspend () -> Unit,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
) {
    var familyName by remember { mutableStateOf("") }
    var inviteCode by remember { mutableStateOf("") }
    var mergeLocalGroceries by remember { mutableStateOf(true) }
    var working by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showRotateConfirmation by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current

    fun perform(action: suspend () -> Unit) {
        coroutineScope.launch {
            working = true
            errorMessage = null
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                errorMessage = error.message ?: "The family action could not be completed."
            } finally {
                working = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenHeader(
            title = "Family management",
            subtitle = "One family account, one shared grocery list.",
            icon = Icons.Default.Group,
        )

        if (errorMessage != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            ) {
                Text(
                    errorMessage.orEmpty(),
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }

        when {
            userId == null -> {
                FamilyInfoCard(
                    text = if (firebaseConfigured) {
                        "Sign in or create an account to create a family or join a shared grocery list."
                    } else {
                        "Firebase is not configured yet. Add the app's google-services.json and enable Firebase Authentication and Firestore to use family sharing."
                    },
                )
                if (firebaseConfigured) {
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onSignIn,
                        enabled = !working,
                    ) {
                        Text("Sign in or create account")
                    }
                }
            }

            familyLoadError != null -> {
                FamilyInfoCard(
                    text = "Could not check this account's family membership: $familyLoadError",
                )
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { perform(onRetryLoad) },
                    enabled = !working,
                ) {
                    Text(if (working) "Please wait..." else "Retry")
                }
            }

            account == null -> {
                FamilyInfoCard(
                    text = "Create a family account to share groceries, or join one with an invite code. Only grocery inventory is synced; consumption, gas, and expense records stay on this device.",
                )
                FamilyFormCard(title = "Create a family") {
                    OutlinedTextField(
                        modifier = Modifier.fillMaxWidth(),
                        value = familyName,
                        onValueChange = { familyName = it },
                        label = { Text("Family name") },
                        singleLine = true,
                        enabled = !working,
                    )
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !working && familyName.trim().length in 2..60,
                        onClick = {
                            perform { onCreateFamily(familyName.trim()) }
                        },
                    ) {
                        Text(if (working) "Please wait..." else "Create family and share my groceries")
                    }
                }
                FamilyFormCard(title = "Join a family") {
                    OutlinedTextField(
                        modifier = Modifier.fillMaxWidth(),
                        value = inviteCode,
                        onValueChange = {
                            inviteCode = it
                                .filter(Char::isLetterOrDigit)
                                .uppercase(Locale.ROOT)
                                .take(12)
                        },
                        label = { Text("12-character invite code") },
                        singleLine = true,
                        enabled = !working,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = mergeLocalGroceries,
                            onCheckedChange = { mergeLocalGroceries = it },
                            enabled = !working,
                        )
                        Text(
                            "Add this device's grocery items to the family list",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !working && inviteCode.length == 12,
                        onClick = {
                            perform {
                                onJoinFamily(inviteCode, mergeLocalGroceries)
                            }
                        },
                    ) {
                        Text(if (working) "Please wait..." else "Join family")
                    }
                }
                Text(
                    "This device has ${localGroceries.size} grocery item(s). Creating a family copies them to the shared list. Joining adds them only if the option above is selected.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            else -> {
                FamilyInfoCard(
                    text = "Signed in as ${userDisplayName?.takeIf { it.isNotBlank() } ?: userEmail.orEmpty()}. The grocery list is shared with this family account.",
                )
                FamilyFormCard(title = account.name) {
                    Text(
                        "${account.members.size} family member(s)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    account.members.forEach { member ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(member.displayName, fontWeight = FontWeight.SemiBold)
                            Text(
                                listOf(member.email, member.role.replaceFirstChar { it.titlecase() })
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                FamilyFormCard(title = "Family invite code") {
                    Text(
                        account.inviteCode,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        "Expires ${formatProductDate(account.inviteExpiresAtMillis)}. Share it only with people you want in this family.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            clipboardManager.setText(AnnotatedString(account.inviteCode))
                        },
                    ) {
                        Text("Copy invite code")
                    }
                    if (account.ownerUid == userId) {
                        TextButton(
                            onClick = { showRotateConfirmation = true },
                            enabled = !working,
                        ) {
                            Text("Generate a new code")
                        }
                    }
                }
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onSignOut,
                    enabled = !working,
                ) {
                    Text("Sign out")
                }
            }
        }
    }

    if (showRotateConfirmation) {
        AlertDialog(
            onDismissRequest = { showRotateConfirmation = false },
            title = { Text("Replace family invite code?") },
            text = {
                Text("The current code will stop working. Anyone who has not joined yet will need the new code.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRotateConfirmation = false
                        perform(onRotateInviteCode)
                    },
                ) {
                    Text("Replace code")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRotateConfirmation = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun FamilyFormCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun FamilyInfoCard(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Text(
            text,
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
