package com.householdbox.app.ui.screens

import android.util.Patterns
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.householdbox.app.data.FamilyAccount
import com.householdbox.app.data.MeasurementSystem
import com.householdbox.app.data.NotificationPreferences
import com.householdbox.app.data.ThemePreference
import com.householdbox.app.data.UserProfile
import com.householdbox.app.ui.components.ScreenHeader

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    localHouseholdName: String,
    familyAccount: FamilyAccount?,
    firebaseUserId: String?,
    isAuthenticated: Boolean,
    measurementSystem: MeasurementSystem,
    themePreference: ThemePreference,
    notificationPreferences: NotificationPreferences,
    onSave: (UserProfile) -> Unit,
    onDelete: () -> Unit,
    onSaveHouseholdName: (String) -> Unit,
    onMeasurementSystemChanged: (MeasurementSystem) -> Unit,
    onThemePreferenceChanged: (ThemePreference) -> Unit,
    onSaveNotifications: (NotificationPreferences) -> Unit,
    onSignOut: () -> Unit,
) {
    var name by remember(profile) { mutableStateOf(profile?.name.orEmpty()) }
    var email by remember(profile) { mutableStateOf(profile?.email.orEmpty()) }
    var phone by remember(profile) { mutableStateOf(profile?.phone.orEmpty()) }
    var householdName by remember(familyAccount?.id, familyAccount?.name, localHouseholdName) {
        mutableStateOf(familyAccount?.name ?: localHouseholdName)
    }
    var submitted by remember { mutableStateOf(false) }
    var householdNameSubmitted by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    val validName = name.trim().length >= 2
    val validEmail = Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    val validPhone = isValidPhone(phone)
    val validHouseholdName = householdName.trim().length in 2..60
    val isFamilyOwner = familyAccount != null && familyAccount.ownerUid == firebaseUserId

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenHeader(
            title = "Settings & profile",
            subtitle = "Manage your household, preferences, and account.",
            icon = Icons.Default.Settings,
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Profile details", style = MaterialTheme.typography.titleMedium)
                Text(
                    "These contact details are stored on this device. Your Firebase sign-in password is managed separately.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full name") },
                    singleLine = true,
                    isError = submitted && !validName,
                    supportingText = if (submitted && !validName) {
                        { Text("Enter at least 2 characters.") }
                    } else {
                        null
                    },
                )
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email address") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    isError = submitted && !validEmail,
                    supportingText = if (submitted && !validEmail) {
                        { Text("Enter a valid email address.") }
                    } else {
                        null
                    },
                )
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    isError = submitted && !validPhone,
                    supportingText = if (submitted && !validPhone) {
                        { Text("Enter a valid phone number.") }
                    } else {
                        null
                    },
                )
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        submitted = true
                        if (validName && validEmail && validPhone) {
                            onSave(UserProfile(name.trim(), email.trim(), phone.trim()))
                        }
                    },
                ) {
                    Text(if (profile == null) "Save profile" else "Update profile")
                }
                if (profile != null) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text("Delete local profile", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Household", style = MaterialTheme.typography.titleMedium)
                if (familyAccount != null) {
                    Text(
                        "${familyAccount.members.size} ${if (familyAccount.members.size == 1) "member" else "members"} · shared family account",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        "This household name is stored only on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = householdName,
                    onValueChange = { householdName = it },
                    label = { Text(if (familyAccount == null) "Household name" else "Family name") },
                    readOnly = familyAccount != null && !isFamilyOwner,
                    singleLine = true,
                    isError = householdNameSubmitted && !validHouseholdName,
                    supportingText = if (householdNameSubmitted && !validHouseholdName) {
                        { Text("Enter 2 to 60 characters.") }
                    } else {
                        null
                    },
                )
                if (familyAccount == null || isFamilyOwner) {
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            householdNameSubmitted = true
                            if (validHouseholdName) onSaveHouseholdName(householdName.trim())
                        },
                    ) {
                        Text("Save household name")
                    }
                } else {
                    Text(
                        "Only the family owner can change this name.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        PreferenceCard(
            title = "Measurement units",
            description = "Sets the default unit for new grocery products. Existing item units and saved values are not converted.",
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MeasurementSystem.values().forEach { option ->
                    FilterChip(
                        selected = measurementSystem == option,
                        onClick = { onMeasurementSystemChanged(option) },
                        label = { Text(option.label) },
                    )
                }
            }
            Text(
                "Gas records continue to use kilograms; edit each grocery item's unit when needed.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        PreferenceCard(
            title = "Appearance",
            description = "Choose how Household Box looks on this device.",
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemePreference.values().forEach { option ->
                    FilterChip(
                        selected = themePreference == option,
                        onClick = { onThemePreferenceChanged(option) },
                        label = { Text(option.label) },
                    )
                }
            }
        }

        NotificationSettingsSection(
            preferences = notificationPreferences,
            onSave = onSaveNotifications,
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Account", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (isAuthenticated) {
                        "Sign out of this Firebase account on this device."
                    } else {
                        "Leave guest mode and return to the sign-in screen."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { confirmSignOut = true }) {
                    Text(if (isAuthenticated) "Sign out" else "Exit guest mode")
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete local profile?") },
            text = { Text("Your name, email, and phone number will be removed from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text(if (isAuthenticated) "Sign out?" else "Exit guest mode?") },
            text = {
                Text(
                    if (isAuthenticated) {
                        "You can sign in again to access your family grocery list."
                    } else {
                        "You will return to the sign-in screen. Your on-device household data will remain saved."
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmSignOut = false
                        onSignOut()
                    },
                ) {
                    Text(if (isAuthenticated) "Sign out" else "Exit")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun PreferenceCard(
    title: String,
    description: String,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            content()
        }
    }
}
