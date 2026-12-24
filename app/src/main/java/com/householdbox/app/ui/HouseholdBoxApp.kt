package com.householdbox.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.householdbox.app.data.GroceryConsumption
import com.householdbox.app.data.FamilyAccount
import com.householdbox.app.data.FirebaseHouseholdRepository
import com.householdbox.app.data.GasRefill
import com.householdbox.app.data.GroceryExpense
import com.householdbox.app.data.GroceryItem
import com.householdbox.app.data.HouseholdRepository
import com.householdbox.app.data.MeasurementSystem
import com.householdbox.app.data.NotificationPreferences
import com.householdbox.app.data.ThemePreference
import com.householdbox.app.data.UserProfile
import com.householdbox.app.data.addToShoppingList
import com.householdbox.app.data.clearDismissedSuggestionWhenRestocked
import com.householdbox.app.data.markAsPurchased
import com.householdbox.app.data.removeFromShoppingList
import com.householdbox.app.data.upsertGroceryConsumptions
import com.householdbox.app.notifications.HouseholdNotificationScheduler
import com.householdbox.app.ui.screens.GasScreen
import com.householdbox.app.ui.screens.GroceriesScreen
import com.householdbox.app.ui.screens.FamilyManagementScreen
import com.householdbox.app.ui.screens.HouseholdHistoryScreen
import com.householdbox.app.ui.screens.NotificationSettingsScreen
import com.householdbox.app.ui.screens.OverviewScreen
import com.householdbox.app.ui.screens.ProfileScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class Destination(val label: String) {
    Home("Home"),
    Groceries("Groceries"),
    Gas("Gas"),
    Alerts("Alerts"),
    Profile("Settings"),
    History("History"),
    Family("Family"),
}

@Composable
fun HouseholdBoxApp(
    repository: HouseholdRepository,
    familyRepository: FirebaseHouseholdRepository? = null,
    firebaseUserId: String? = null,
    firebaseDisplayName: String? = null,
    firebaseEmail: String? = null,
    themePreference: ThemePreference,
    onThemePreferenceChanged: (ThemePreference) -> Unit,
    onSignInForFamily: () -> Unit = {},
    onSignOut: () -> Unit = {},
) {
    val context = LocalContext.current
    var selectedDestination by rememberSaveable { mutableStateOf(Destination.Home) }
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var dataLoaded by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var familyAccount by remember(firebaseUserId) { mutableStateOf<FamilyAccount?>(null) }
    var familyAccountLoaded by remember(firebaseUserId) {
        mutableStateOf(firebaseUserId == null || familyRepository == null)
    }
    var familyAccountLoadError by remember(firebaseUserId) { mutableStateOf<String?>(null) }
    var sharedGroceries by remember(familyAccount?.id) {
        mutableStateOf<List<GroceryItem>?>(null)
    }
    var grocerySyncAttempt by remember(familyAccount?.id) { mutableStateOf(0) }
    var sharedGroceriesError by remember(familyAccount?.id) { mutableStateOf<String?>(null) }
    var familyMembersError by remember(familyAccount?.id) { mutableStateOf<String?>(null) }
    var groceries by remember { mutableStateOf(emptyList<GroceryItem>()) }
    var refills by remember { mutableStateOf(emptyList<GasRefill>()) }
    var groceryExpenses by remember { mutableStateOf(emptyList<GroceryExpense>()) }
    var groceryConsumptions by remember { mutableStateOf(emptyList<GroceryConsumption>()) }
    var userProfile by remember { mutableStateOf<UserProfile?>(null) }
    var gasLevelPercent by remember { mutableStateOf<Int?>(null) }
    var gasLevelUpdatedAtMillis by remember { mutableStateOf<Long?>(null) }
    var notificationPreferences by remember {
        mutableStateOf(repository.loadNotificationPreferences())
    }
    var measurementSystem by remember {
        mutableStateOf(repository.loadMeasurementSystem())
    }
    var householdName by remember {
        mutableStateOf(repository.loadHouseholdName())
    }
    val displayedGroceries = if (familyAccount != null) sharedGroceries.orEmpty() else groceries

    fun launchStorageWrite(
        failureMessage: String,
        operation: suspend () -> Unit,
    ) {
        coroutineScope.launch {
            try {
                operation()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                snackbarHostState.showSnackbar(
                    "$failureMessage: ${error.message ?: "Please try again."}",
                )
            }
        }
    }

    fun saveGroceryChanges(
        updatedGroceries: List<GroceryItem>,
        changedProductId: String? = null,
        deletedProductId: String? = null,
        failureMessage: String,
    ) {
        val activeFamily = familyAccount
        val activeFamilyRepository = familyRepository
        if (activeFamily != null && activeFamilyRepository != null) {
            sharedGroceries = updatedGroceries
            sharedGroceriesError = null
            launchStorageWrite(failureMessage) {
                if (deletedProductId != null) {
                    activeFamilyRepository.deleteGrocery(activeFamily.id, deletedProductId)
                } else {
                    val changedProduct = updatedGroceries.firstOrNull { it.id == changedProductId }
                        ?: error("The updated grocery product could not be found.")
                    activeFamilyRepository.upsertGrocery(activeFamily.id, changedProduct)
                }
            }
        } else {
            groceries = updatedGroceries
            launchStorageWrite(failureMessage) {
                repository.saveGroceries(updatedGroceries)
            }
        }
    }

    LaunchedEffect(repository) {
        try {
            repository.migrateLegacyData()
            groceries = repository.loadGroceries()
            refills = repository.loadGasRefills()
            groceryExpenses = repository.loadGroceryExpenses()
            groceryConsumptions = repository.loadGroceryConsumptions()
            userProfile = repository.loadUserProfile()
            gasLevelPercent = repository.loadGasLevelPercent()
            gasLevelUpdatedAtMillis = repository.loadGasLevelUpdatedAtMillis()
            dataLoaded = true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            loadError = error.message ?: "Could not load household data."
        }
    }

    LaunchedEffect(firebaseUserId, familyRepository) {
        if (firebaseUserId == null || familyRepository == null) {
            familyAccountLoaded = true
            return@LaunchedEffect
        }
        familyAccountLoaded = false
        familyAccountLoadError = null
        try {
            familyAccount = familyRepository.loadFamilyAccount(firebaseUserId)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            familyAccountLoadError = error.message ?: "Could not load family account."
            selectedDestination = Destination.Family
        } finally {
            familyAccountLoaded = true
        }
    }

    DisposableEffect(familyRepository, familyAccount?.id, grocerySyncAttempt) {
        val activeFamilyRepository = familyRepository
        val activeFamilyId = familyAccount?.id
        if (activeFamilyRepository == null || activeFamilyId == null) {
            onDispose {}
        } else {
            val groceryRegistration = activeFamilyRepository.observeGroceries(
                familyId = activeFamilyId,
                onChanged = {
                    sharedGroceries = it
                    sharedGroceriesError = null
                },
                onError = {
                    sharedGroceriesError = it.message ?: "Could not sync the shared grocery list."
                },
            )
            val memberRegistration = activeFamilyRepository.observeFamilyMembers(
                familyId = activeFamilyId,
                onChanged = { members ->
                    familyAccount?.let { account ->
                        if (account.members != members) {
                            familyAccount = account.copy(members = members)
                        }
                    }
                },
                onError = {
                    familyMembersError = it.message ?: "Could not sync the family member list."
                },
            )
            onDispose {
                groceryRegistration.remove()
                memberRegistration.remove()
            }
        }
    }

    LaunchedEffect(familyAccountLoadError) {
        familyAccountLoadError?.let {
            snackbarHostState.showSnackbar("Could not load family account: $it")
        }
    }
    LaunchedEffect(sharedGroceriesError) {
        sharedGroceriesError?.let {
            snackbarHostState.showSnackbar("Shared grocery sync failed: $it")
        }
    }
    LaunchedEffect(familyMembersError) {
        familyMembersError?.let {
            snackbarHostState.showSnackbar("Family member sync failed: $it")
        }
    }

    if (!dataLoaded || !familyAccountLoaded) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            if (loadError == null) {
                CircularProgressIndicator()
            } else {
                Text(
                    "Could not open household storage: $loadError",
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        return
    }

    BackHandler(enabled = selectedDestination != Destination.Home) {
        selectedDestination = Destination.Home
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                NavigationBar(
                    modifier = Modifier.widthIn(max = 900.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                ) {
                    Destination.values()
                        .filterNot {
                            it == Destination.Alerts ||
                                it == Destination.History ||
                                it == Destination.Family
                        }
                        .forEach { destination ->
                        NavigationBarItem(
                            selected = selectedDestination == destination ||
                                (selectedDestination == Destination.Alerts &&
                                    destination == Destination.Profile) ||
                                ((selectedDestination == Destination.History ||
                                    selectedDestination == Destination.Family) &&
                                    destination == Destination.Home),
                            onClick = { selectedDestination = destination },
                            icon = {
                                Icon(
                                    imageVector = when (destination) {
                                        Destination.Home -> Icons.Default.Home
                                        Destination.Groceries -> Icons.Default.ShoppingBasket
                                        Destination.Gas -> Icons.Default.LocalGasStation
                                        Destination.Alerts -> Icons.Default.NotificationsActive
                                        Destination.Profile -> Icons.Default.Settings
                                        Destination.History -> Icons.Default.History
                                        Destination.Family -> Icons.Default.Group
                                    },
                                    contentDescription = destination.label,
                                )
                            },
                            label = { Text(destination.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 900.dp)
                    .fillMaxSize()
                    .padding(padding),
            ) {
                if (familyAccount != null && sharedGroceries == null &&
                    selectedDestination != Destination.Family
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (sharedGroceriesError == null) {
                            CircularProgressIndicator()
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    "Could not load the shared grocery list: $sharedGroceriesError",
                                    color = MaterialTheme.colorScheme.error,
                                )
                                Button(
                                    onClick = {
                                        sharedGroceriesError = null
                                        grocerySyncAttempt += 1
                                    },
                                ) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                    return@Column
                }
                when (selectedDestination) {
                    Destination.Home -> OverviewScreen(
                        groceries = displayedGroceries,
                        refills = refills,
                        groceryExpenses = groceryExpenses,
                        groceryConsumptions = groceryConsumptions,
                        gasLevelPercent = gasLevelPercent,
                        gasLevelUpdatedAtMillis = gasLevelUpdatedAtMillis,
                        onOpenGroceries = { selectedDestination = Destination.Groceries },
                        onOpenGas = { selectedDestination = Destination.Gas },
                        onOpenHistory = { selectedDestination = Destination.History },
                        onOpenFamily = { selectedDestination = Destination.Family },
                    )

                    Destination.Groceries -> GroceriesScreen(
                        groceries = displayedGroceries,
                        groceryExpenses = groceryExpenses,
                        groceryConsumptions = groceryConsumptions,
                        measurementSystem = measurementSystem,
                        onSaveProduct = { product ->
                            val savedProduct = product.clearDismissedSuggestionWhenRestocked()
                            val updatedGroceries = if (displayedGroceries.any { it.id == savedProduct.id }) {
                                displayedGroceries.map {
                                    if (it.id == savedProduct.id) savedProduct else it
                                }
                            } else {
                                displayedGroceries + savedProduct
                            }
                            saveGroceryChanges(
                                updatedGroceries = updatedGroceries,
                                changedProductId = savedProduct.id,
                                failureMessage = "Could not save grocery products",
                            )
                        },
                        onToggle = { id ->
                            val updatedGroceries = displayedGroceries.map { item ->
                                if (item.id == id) item.markAsPurchased(!item.isChecked) else item
                            }
                            saveGroceryChanges(
                                updatedGroceries = updatedGroceries,
                                changedProductId = id,
                                failureMessage = "Could not update the shopping list",
                            )
                        },
                        onAddToShoppingList = { id ->
                            val updatedGroceries = displayedGroceries.map { item ->
                                if (item.id == id) item.addToShoppingList() else item
                            }
                            saveGroceryChanges(
                                updatedGroceries = updatedGroceries,
                                changedProductId = id,
                                failureMessage = "Could not update the shopping list",
                            )
                        },
                        onRemoveFromShoppingList = { id ->
                            val updatedGroceries = displayedGroceries.map { item ->
                                if (item.id == id) item.removeFromShoppingList() else item
                            }
                            saveGroceryChanges(
                                updatedGroceries = updatedGroceries,
                                changedProductId = id,
                                failureMessage = "Could not update the shopping list",
                            )
                        },
                        onDelete = { id ->
                            val updatedGroceries = displayedGroceries.filterNot { it.id == id }
                            saveGroceryChanges(
                                updatedGroceries = updatedGroceries,
                                deletedProductId = id,
                                failureMessage = "Could not delete the grocery product",
                            )
                        },
                        onRecordExpense = { amount, note ->
                            val updatedExpenses = (
                                groceryExpenses + GroceryExpense(
                                    id = java.util.UUID.randomUUID().toString(),
                                    dateMillis = System.currentTimeMillis(),
                                    amount = amount,
                                    note = note,
                                )
                                ).sortedByDescending { it.dateMillis }
                            groceryExpenses = updatedExpenses
                            launchStorageWrite("Could not save the grocery expense") {
                                repository.saveGroceryExpenses(updatedExpenses)
                            }
                        },
                        onSaveDailyConsumption = { records ->
                            val updatedConsumptions =
                                upsertGroceryConsumptions(groceryConsumptions, records)
                            groceryConsumptions = updatedConsumptions
                            launchStorageWrite("Could not save consumption history") {
                                repository.saveGroceryConsumptions(updatedConsumptions)
                            }
                        },
                    )

                    Destination.Gas -> GasScreen(
                        refills = refills,
                        gasLevelPercent = gasLevelPercent,
                        gasLevelUpdatedAtMillis = gasLevelUpdatedAtMillis,
                        onGasLevelChanged = { level ->
                            val updatedAt = System.currentTimeMillis()
                            gasLevelPercent = level
                            gasLevelUpdatedAtMillis = updatedAt
                            launchStorageWrite("Could not save the gas level") {
                                repository.saveGasLevelPercent(level, updatedAt)
                            }
                        },
                        onAdd = { purchaseDateMillis, cylinderKg, dailyUsageKg, cost ->
                            val updatedRefills = (refills + GasRefill(
                                id = java.util.UUID.randomUUID().toString(),
                                dateMillis = purchaseDateMillis,
                                cylinderKg = cylinderKg,
                                cost = cost,
                                estimatedDailyUsageKg = dailyUsageKg,
                            )).sortedByDescending { it.dateMillis }
                            refills = updatedRefills
                            gasLevelPercent = 100
                            gasLevelUpdatedAtMillis = purchaseDateMillis
                            launchStorageWrite("Could not save the gas refill") {
                                repository.saveGasRefillsAndLevel(
                                    updatedRefills,
                                    100,
                                    purchaseDateMillis,
                                )
                            }
                        },
                        onDelete = { id ->
                            val updatedRefills = refills.filterNot { it.id == id }
                            refills = updatedRefills
                            launchStorageWrite("Could not delete the gas refill") {
                                repository.saveGasRefills(updatedRefills)
                            }
                        },
                    )

                    Destination.Alerts -> NotificationSettingsScreen(
                        preferences = notificationPreferences,
                        onSave = { updatedPreferences: NotificationPreferences ->
                            repository.saveNotificationPreferences(updatedPreferences)
                            notificationPreferences = updatedPreferences
                            HouseholdNotificationScheduler.scheduleNextCheck(context.applicationContext)
                        },
                    )

                    Destination.Profile -> ProfileScreen(
                        profile = userProfile,
                        localHouseholdName = householdName,
                        familyAccount = familyAccount,
                        firebaseUserId = firebaseUserId,
                        isAuthenticated = firebaseUserId != null,
                        measurementSystem = measurementSystem,
                        themePreference = themePreference,
                        notificationPreferences = notificationPreferences,
                        onSave = { updatedProfile ->
                            launchStorageWrite("Could not save the user profile") {
                                repository.saveUserProfile(updatedProfile)
                                userProfile = repository.loadUserProfile()
                            }
                        },
                        onDelete = {
                            launchStorageWrite("Could not delete the user profile") {
                                repository.deleteUserProfile()
                                userProfile = null
                            }
                        },
                        onSaveHouseholdName = { updatedName ->
                            val activeFamily = familyAccount
                            val activeFamilyRepository = familyRepository
                            val userId = firebaseUserId
                            launchStorageWrite("Could not save the household name") {
                                if (activeFamily != null && activeFamilyRepository != null && userId != null) {
                                    familyAccount = activeFamilyRepository.renameFamily(
                                        familyId = activeFamily.id,
                                        ownerUid = userId,
                                        familyName = updatedName,
                                    )
                                } else {
                                    repository.saveHouseholdName(updatedName)
                                    householdName = updatedName.trim()
                                }
                            }
                        },
                        onMeasurementSystemChanged = { updatedSystem ->
                            repository.saveMeasurementSystem(updatedSystem)
                            measurementSystem = updatedSystem
                        },
                        onThemePreferenceChanged = onThemePreferenceChanged,
                        onSaveNotifications = { updatedPreferences ->
                            repository.saveNotificationPreferences(updatedPreferences)
                            notificationPreferences = updatedPreferences
                            HouseholdNotificationScheduler.scheduleNextCheck(context.applicationContext)
                        },
                        onSignOut = onSignOut,
                    )

                    Destination.History -> HouseholdHistoryScreen(
                        groceries = displayedGroceries,
                        consumptions = groceryConsumptions,
                        gasRefills = refills,
                        groceryExpenses = groceryExpenses,
                    )

                    Destination.Family -> FamilyManagementScreen(
                        userId = firebaseUserId,
                        userDisplayName = firebaseDisplayName ?: userProfile?.name,
                        userEmail = firebaseEmail ?: userProfile?.email,
                        firebaseConfigured = familyRepository != null,
                        account = familyAccount,
                        familyLoadError = familyAccountLoadError,
                        localGroceries = groceries,
                        onRetryLoad = {
                            val uid = checkNotNull(firebaseUserId)
                            familyAccount = checkNotNull(familyRepository)
                                .loadFamilyAccount(uid)
                            familyAccountLoadError = null
                        },
                        onCreateFamily = { name ->
                            val uid = checkNotNull(firebaseUserId) {
                                "Sign in before creating a family."
                            }
                            val createdAccount = checkNotNull(familyRepository) {
                                "Firebase is not configured."
                            }.createFamily(
                                uid = uid,
                                displayName = firebaseDisplayName ?: userProfile?.name.orEmpty(),
                                email = firebaseEmail ?: userProfile?.email.orEmpty(),
                                familyName = name,
                                localGroceries = groceries,
                            )
                            familyAccount = createdAccount
                            familyAccountLoadError = null
                        },
                        onJoinFamily = { code, mergeLocalGroceries ->
                            val uid = checkNotNull(firebaseUserId) {
                                "Sign in before joining a family."
                            }
                            val joinedAccount = checkNotNull(familyRepository) {
                                "Firebase is not configured."
                            }.joinFamily(
                                uid = uid,
                                displayName = firebaseDisplayName ?: userProfile?.name.orEmpty(),
                                email = firebaseEmail ?: userProfile?.email.orEmpty(),
                                inviteCode = code,
                                localGroceries = groceries,
                                mergeLocalGroceries = mergeLocalGroceries,
                            )
                            familyAccount = joinedAccount
                            familyAccountLoadError = null
                        },
                        onRotateInviteCode = {
                            val account = checkNotNull(familyAccount) {
                                "The family account is not loaded."
                            }
                            val uid = checkNotNull(firebaseUserId)
                            checkNotNull(familyRepository).rotateInviteCode(account.id, uid)
                            familyAccount = checkNotNull(familyRepository)
                                .loadFamilyAccount(uid)
                                ?: error("The family account could not be refreshed.")
                        },
                        onSignIn = onSignInForFamily,
                        onSignOut = onSignOut,
                    )
                }
            }
        }
    }
}
