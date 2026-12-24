package com.householdbox.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.householdbox.app.data.HouseholdRepository
import com.householdbox.app.notifications.HouseholdNotificationScheduler
import com.householdbox.app.ui.HouseholdBoxRoot
import com.householdbox.app.ui.theme.HouseholdBoxTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = HouseholdRepository(applicationContext)
        HouseholdNotificationScheduler.createNotificationChannel(applicationContext)
        HouseholdNotificationScheduler.scheduleNextCheck(applicationContext)
        setContent {
            var themePreference by remember {
                mutableStateOf(repository.loadThemePreference())
            }
            HouseholdBoxTheme(themePreference) {
                HouseholdBoxRoot(
                    repository = repository,
                    themePreference = themePreference,
                    onThemePreferenceChanged = { updatedTheme ->
                        repository.saveThemePreference(updatedTheme)
                        themePreference = updatedTheme
                    },
                )
            }
        }
    }
}
