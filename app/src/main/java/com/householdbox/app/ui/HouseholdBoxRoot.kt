package com.householdbox.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.householdbox.app.data.FirebaseHouseholdRepository
import com.householdbox.app.data.HouseholdRepository
import com.householdbox.app.data.ThemePreference
import com.householdbox.app.data.UserProfile
import com.householdbox.app.ui.screens.AuthScreen
import kotlinx.coroutines.CancellationException

@Composable
fun HouseholdBoxRoot(
    repository: HouseholdRepository,
    themePreference: ThemePreference,
    onThemePreferenceChanged: (ThemePreference) -> Unit,
) {
    val context = LocalContext.current
    val firebaseRepository = remember(context) {
        FirebaseHouseholdRepository.createIfConfigured(context)
    }
    var firebaseUser by remember(firebaseRepository) {
        mutableStateOf(firebaseRepository?.currentUser)
    }
    var authActionInProgress by remember { mutableStateOf(false) }
    var continuingAsGuest by rememberSaveable { mutableStateOf(false) }
    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var profileLoaded by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }

    DisposableEffect(firebaseRepository) {
        if (firebaseRepository == null) {
            onDispose {}
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                if (!authActionInProgress) {
                    firebaseUser = auth.currentUser
                }
            }
            firebaseRepository.addAuthStateListener(listener)
            onDispose { firebaseRepository.removeAuthStateListener(listener) }
        }
    }

    LaunchedEffect(repository) {
        try {
            repository.migrateLegacyData()
            profile = repository.loadUserProfile()
            profileLoaded = true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            loadError = error.message ?: "Could not load the saved user profile."
        }
    }

    if (firebaseUser != null) {
        val signedInUser: FirebaseUser = checkNotNull(firebaseUser)
        HouseholdBoxApp(
            repository = repository,
            familyRepository = firebaseRepository,
            firebaseUserId = signedInUser.uid,
            firebaseDisplayName = signedInUser.displayName,
            firebaseEmail = signedInUser.email,
            themePreference = themePreference,
            onThemePreferenceChanged = onThemePreferenceChanged,
            onSignInForFamily = { continuingAsGuest = false },
            onSignOut = { firebaseRepository?.signOut() },
        )
    } else if (continuingAsGuest) {
        HouseholdBoxApp(
            repository = repository,
            familyRepository = firebaseRepository,
            themePreference = themePreference,
            onThemePreferenceChanged = onThemePreferenceChanged,
            onSignInForFamily = { continuingAsGuest = false },
            onSignOut = { continuingAsGuest = false },
        )
    } else if (profileLoaded) {
        AuthScreen(
            profile = profile,
            authConfigured = firebaseRepository != null,
            onLogin = { email, password ->
                authActionInProgress = true
                try {
                    checkNotNull(firebaseRepository) {
                        "Firebase is not configured. Add app/google-services.json first."
                    }.signIn(email, password)
                } finally {
                    authActionInProgress = false
                    firebaseUser = firebaseRepository?.currentUser
                }
            },
            onRegister = { savedProfile, password ->
                repository.saveUserProfile(savedProfile)
                profile = repository.loadUserProfile()
                authActionInProgress = true
                try {
                    checkNotNull(firebaseRepository) {
                        "Firebase is not configured. Add app/google-services.json first."
                    }.createAccount(savedProfile, password)
                } finally {
                    authActionInProgress = false
                    firebaseUser = firebaseRepository?.currentUser
                }
            },
            onContinueAsGuest = { continuingAsGuest = true },
        )
    } else {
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
    }
}
