package com.householdbox.app.ui.screens

import android.util.Patterns
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.householdbox.app.data.UserProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class AuthMode {
    Login,
    Register,
}

@Composable
fun AuthScreen(
    profile: UserProfile?,
    authConfigured: Boolean,
    onLogin: suspend (email: String, password: String) -> Unit,
    onRegister: suspend (profile: UserProfile, password: String) -> Unit,
    onContinueAsGuest: () -> Unit,
) {
    var mode by rememberSaveable { mutableStateOf(AuthMode.Login) }
    var name by remember(profile) { mutableStateOf(profile?.name.orEmpty()) }
    var email by remember(profile) { mutableStateOf(profile?.email.orEmpty()) }
    var phone by remember(profile) { mutableStateOf(profile?.phone.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val registering = mode == AuthMode.Register

    val validEmail = Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()
    val validPhone = isValidPhone(phone)
    val validPassword = isValidPassword(password)
    val formIsValid = validEmail &&
        password.isNotEmpty() &&
        (!registering || (
            name.trim().length >= 2 &&
                validPhone &&
                validPassword &&
                confirmPassword == password
            ))

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { contentPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (maxWidth < 380.dp) 18.dp else 24.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Home,
                            contentDescription = null,
                            modifier = Modifier.padding(12.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "HOUSEHOLD BOX",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "A calmer way to manage home.",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (registering) "Create your account" else "Welcome home",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        if (registering) "Create an account to share groceries with your family."
                        else "Sign in to access your family's shared grocery list.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(if (maxWidth < 380.dp) 18.dp else 22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                modifier = Modifier.weight(1f),
                                selected = !registering,
                                onClick = {
                                    mode = AuthMode.Login
                                    submitted = false
                                },
                                label = { Text("Log in") },
                            )
                            FilterChip(
                                modifier = Modifier.weight(1f),
                                selected = registering,
                                onClick = {
                                    mode = AuthMode.Register
                                    submitted = false
                                },
                                label = { Text("Create account") },
                            )
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                if (authConfigured) {
                                    "Firebase Authentication protects your account. Passwords are handled by Firebase and are not saved in the household profile."
                                } else {
                                    "Firebase is not configured. You can continue in guest mode; family accounts require Firebase setup."
                                },
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (registering) {
                            AuthField(
                                value = name,
                                onValueChange = { name = it },
                                label = "Full name",
                                icon = Icons.Default.Person,
                                error = if (submitted && name.trim().length < 2) "Enter your name." else null,
                            )
                        }
                        AuthField(
                            value = email,
                            onValueChange = { email = it },
                            label = "Email address",
                            icon = Icons.Default.Email,
                            keyboardType = KeyboardType.Email,
                            error = if (submitted && !validEmail) "Enter a valid email address." else null,
                        )
                        if (registering) {
                            AuthField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = "Phone number",
                                icon = Icons.Default.Phone,
                                keyboardType = KeyboardType.Phone,
                                error = if (submitted && !validPhone) "Enter a valid phone number." else null,
                            )
                        }
                        AuthField(
                            value = password,
                            onValueChange = { password = it },
                            label = "Password",
                            icon = Icons.Default.Lock,
                            keyboardType = KeyboardType.Password,
                            passwordVisible = passwordVisible,
                            onTogglePasswordVisibility = { passwordVisible = !passwordVisible },
                            helperText = if (registering) "Use at least 8 characters with a letter and a number." else null,
                            error = when {
                                !submitted -> null
                                password.isEmpty() -> "Enter your password."
                                registering && !validPassword -> "Use at least 8 characters, including a letter and a number."
                                else -> null
                            },
                        )
                        if (registering) {
                            AuthField(
                                value = confirmPassword,
                                onValueChange = { confirmPassword = it },
                                label = "Confirm password",
                                icon = Icons.Default.Lock,
                                keyboardType = KeyboardType.Password,
                                passwordVisible = passwordVisible,
                                onTogglePasswordVisibility = { passwordVisible = !passwordVisible },
                                error = if (submitted && confirmPassword != password) "Passwords do not match." else null,
                            )
                        }

                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                submitted = true
                                if (!authConfigured) {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            "Add Firebase configuration to enable account sign-in.",
                                            duration = SnackbarDuration.Long,
                                        )
                                    }
                                } else if (formIsValid && !submitting) {
                                    coroutineScope.launch {
                                        submitting = true
                                        try {
                                            if (registering) {
                                                onRegister(
                                                    UserProfile(
                                                        name = name.trim(),
                                                        email = email.trim(),
                                                        phone = phone.trim(),
                                                    ),
                                                    password,
                                                )
                                            } else {
                                                onLogin(email.trim(), password)
                                            }
                                        } catch (error: CancellationException) {
                                            throw error
                                        } catch (error: Exception) {
                                            snackbarHostState.showSnackbar(
                                                message = error.message ?: "Account action failed. Please try again.",
                                                duration = SnackbarDuration.Long,
                                            )
                                        } finally {
                                            submitting = false
                                        }
                                    }
                                }
                            },
                            enabled = !submitting,
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Text(
                                when {
                                    submitting -> "Please wait..."
                                    registering -> "Create account"
                                    else -> "Log in"
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.Default.ArrowForward, contentDescription = null)
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                "Prefer to keep using this device?",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(onClick = onContinueAsGuest) {
                                Text("Continue as guest")
                            }
                        }
                    }
                }

                Text(
                    "Your grocery list and gas log remain on this device in guest mode.",
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    keyboardType: KeyboardType = KeyboardType.Text,
    error: String? = null,
    helperText: String? = null,
    passwordVisible: Boolean = false,
    onTogglePasswordVisibility: (() -> Unit)? = null,
) {
    OutlinedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        trailingIcon = if (onTogglePasswordVisibility == null) null else {
            {
                IconButton(onClick = onTogglePasswordVisibility) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                    )
                }
            }
        },
        isError = error != null,
        supportingText = {
            (error ?: helperText)?.let { Text(it) }
        },
        visualTransformation = if (onTogglePasswordVisibility != null && !passwordVisible) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
    )
}

