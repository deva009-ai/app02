package com.householdbox.app.ui.screens

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.householdbox.app.data.NotificationPreferences
import com.householdbox.app.ui.components.ScreenHeader

@Composable
fun NotificationSettingsScreen(
    preferences: NotificationPreferences,
    onSave: (NotificationPreferences) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 22.dp),
    ) {
        NotificationSettingsSection(preferences, onSave)
    }
}

@Composable
fun NotificationSettingsSection(
    preferences: NotificationPreferences,
    onSave: (NotificationPreferences) -> Unit,
) {
    val context = LocalContext.current
    val notificationManager =
        context.getSystemService(NotificationManager::class.java)
    var lowStockEnabled by remember(preferences) { mutableStateOf(preferences.lowStockEnabled) }
    var purchaseEnabled by remember(preferences) {
        mutableStateOf(preferences.upcomingPurchaseEnabled)
    }
    var expiryEnabled by remember(preferences) { mutableStateOf(preferences.expiryEnabled) }
    var gasEnabled by remember(preferences) { mutableStateOf(preferences.gasRefillEnabled) }
    var purchaseLeadDays by remember(preferences) {
        mutableStateOf(preferences.purchaseLeadDays.toString())
    }
    var expiryLeadDays by remember(preferences) {
        mutableStateOf(preferences.expiryLeadDays.toString())
    }
    var gasLeadDays by remember(preferences) {
        mutableStateOf(preferences.gasRefillLeadDays.toString())
    }
    var systemPermissionGranted by remember {
        mutableStateOf(hasNotificationPermission(context))
    }
    var permissionRequestDenied by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        systemPermissionGranted = granted && notificationManager?.areNotificationsEnabled() == true
        permissionRequestDenied = !granted
    }
    val parsedPurchaseDays = purchaseLeadDays.toIntOrNull()
    val parsedExpiryDays = expiryLeadDays.toIntOrNull()
    val parsedGasDays = gasLeadDays.toIntOrNull()
    val canSave = isValidLeadDays(purchaseLeadDays) &&
        isValidLeadDays(expiryLeadDays) &&
        isValidLeadDays(gasLeadDays)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ScreenHeader(
            title = "Notifications",
            subtitle = "Choose which household reminders you receive.",
            icon = Icons.Default.NotificationsActive,
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Android permission", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (systemPermissionGranted) {
                        "Notifications are allowed on this device."
                    } else {
                        "Allow notifications in Android so Household Box can show reminders."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!systemPermissionGranted) {
                    OutlinedButton(
                        onClick = {
                            if (
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !permissionRequestDenied &&
                                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                val settingsIntent =
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(
                                                Settings.EXTRA_APP_PACKAGE,
                                                context.packageName,
                                            )
                                        }
                                    } else {
                                        Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            android.net.Uri.parse("package:${context.packageName}"),
                                        )
                                    }
                                context.startActivity(settingsIntent)
                            }
                        },
                    ) {
                        Text(
                            if (
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !permissionRequestDenied &&
                                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                "Allow notifications"
                            } else {
                                "Open notification settings"
                            },
                        )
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
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Reminder types", style = MaterialTheme.typography.titleMedium)
                PreferenceSwitchRow("Low grocery stock", lowStockEnabled) {
                    lowStockEnabled = it
                }
                PreferenceSwitchRow("Upcoming grocery purchases", purchaseEnabled) {
                    purchaseEnabled = it
                }
                PreferenceSwitchRow("Grocery expiry dates", expiryEnabled) {
                    expiryEnabled = it
                }
                PreferenceSwitchRow("Estimated gas refill", gasEnabled) {
                    gasEnabled = it
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Reminder lead time", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Choose how many days ahead to be reminded. Values must be from 1 to 30.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LeadDaysField("Upcoming purchases", purchaseLeadDays) {
                    purchaseLeadDays = it
                }
                LeadDaysField("Expiry dates", expiryLeadDays) {
                    expiryLeadDays = it
                }
                LeadDaysField("Gas refill estimate", gasLeadDays) {
                    gasLeadDays = it
                }
            }
        }

        Text(
            "The app checks reminders daily around 9:00 AM. Android may delay delivery to save battery.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            modifier = Modifier.fillMaxWidth(),
            enabled = canSave,
            onClick = {
                onSave(
                    NotificationPreferences(
                        lowStockEnabled = lowStockEnabled,
                        upcomingPurchaseEnabled = purchaseEnabled,
                        expiryEnabled = expiryEnabled,
                        gasRefillEnabled = gasEnabled,
                        purchaseLeadDays = requireNotNull(parsedPurchaseDays),
                        expiryLeadDays = requireNotNull(parsedExpiryDays),
                        gasRefillLeadDays = requireNotNull(parsedGasDays),
                    ),
                )
            },
        ) {
            Text("Save notification preferences")
        }
    }
}

@Composable
private fun PreferenceSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun LeadDaysField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = value,
        onValueChange = { input ->
            if (input.length <= 2 && input.all { it.isDigit() }) onValueChange(input)
        },
        label = { Text("$label (days)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        isError = !isValidLeadDays(value),
    )
}

private fun hasNotificationPermission(context: Context): Boolean {
    val notificationManager = context.getSystemService(NotificationManager::class.java)
        ?: return false
    val runtimePermissionGranted =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    return runtimePermissionGranted && notificationManager.areNotificationsEnabled()
}

private fun isValidLeadDays(value: String): Boolean =
    value.toIntOrNull()?.let { it in 1..30 } == true
