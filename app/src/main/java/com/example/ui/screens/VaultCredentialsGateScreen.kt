package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MAX_MEMBER_CREDENTIAL_SLOTS
import com.example.security.VaultCrypto
import com.example.ui.VaultUiState
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultGlassCard
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OpticalCyan
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusCrimsonContainer
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun VaultCredentialsGateScreen(
    state: VaultUiState,
    onSetupAdmin: (username: String, password: String) -> Unit,
    onVaultSignIn: (username: String, password: String) -> Unit,
    onClearError: () -> Unit,
    onDisconnectGoogle: () -> Unit
) {
    val needsSetup = state.adminVaultCredential == null
    val activeSlotCount = state.vaultSlots.count { it.active }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.img_vault_hero_1797774331049),
                contentDescription = stringResource(R.string.content_desc_vault_logo),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(0.55f)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianVoid.copy(alpha = 0.2f),
                                ObsidianVoid.copy(alpha = 0.78f),
                                ObsidianVoid
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 440.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = ObsidianVoid.copy(alpha = 0.9f),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                    modifier = Modifier.size(76.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.neural_shield_icon_1797774331993),
                        contentDescription = stringResource(R.string.content_desc_vault_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                StatusPill(
                    label = if (needsSetup) "First-Time Admin Setup"
                    else "1 Admin + $activeSlotCount/$MAX_MEMBER_CREDENTIAL_SLOTS Member Logins",
                    textColor = if (needsSetup) StatusAmber else MaterialTheme.colorScheme.primary,
                    backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                    icon = if (needsSetup) Icons.Outlined.AdminPanelSettings else Icons.Outlined.Shield
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.brand_wordmark),
                    style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = 1.4.sp),
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (needsSetup)
                        "Create your Admin username & password first. Afterward, configure up to 9 member usernames & passwords."
                    else
                        "Enter your Admin or Member username and password to unlock the vault.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                if (needsSetup) {
                    AdminPasswordSetupCard(
                        isLoading = state.vaultLoginInProgress,
                        errorMessage = state.vaultLoginError,
                        onClearError = onClearError,
                        onSubmit = onSetupAdmin
                    )
                } else {
                    UsernamePasswordLoginCard(
                        isLoading = state.vaultLoginInProgress,
                        errorMessage = state.vaultLoginError,
                        onClearError = onClearError,
                        onSubmit = onVaultSignIn
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                TextButton(
                    onClick = onDisconnectGoogle,
                    modifier = Modifier.testTag("disconnect_google_account_btn")
                ) {
                    Text(
                        text = "Switch Google Cloud Account (${state.currentUser?.email ?: ""})",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminPasswordSetupCard(
    isLoading: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onSubmit: (String, String) -> Unit
) {
    var username by rememberSaveable { mutableStateOf("admin") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var showPw by rememberSaveable { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val strength = remember(password) { VaultCrypto.evaluatePasswordStrength(password) }
    val shownError = localError ?: errorMessage

    VaultGlassCard(borderColor = StatusAmber.copy(alpha = 0.45f)) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Set Admin Username & Password", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(
                "Stored securely as a salted PBKDF2-HMAC-SHA256 hash in Firestore (never plaintext).",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            OutlinedTextField(
                value = username,
                onValueChange = {
                    username = it.lowercase().take(32)
                    localError = null
                    onClearError()
                },
                label = { Text("Admin Username") },
                leadingIcon = { Icon(Icons.Outlined.AdminPanelSettings, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("setup_admin_username")
            )

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it.take(64)
                    localError = null
                    onClearError()
                },
                label = { Text("Admin Password (6+ chars)") },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showPw = !showPw }) {
                        Icon(
                            if (showPw) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = "Toggle password visibility"
                        )
                    }
                },
                visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("setup_admin_password")
            )

            if (password.isNotEmpty()) {
                VaultStrengthBar(score = strength.score, label = strength.label)
            }

            OutlinedTextField(
                value = confirmPassword,
                onValueChange = {
                    confirmPassword = it.take(64)
                    localError = null
                    onClearError()
                },
                label = { Text("Confirm Admin Password") },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("setup_admin_confirm_password")
            )

            if (shownError != null) {
                VaultErrorBanner(shownError)
            }

            Button(
                onClick = {
                    when {
                        username.trim().length < 3 -> localError = "Admin username must be at least 3 characters."
                        password.length < 6 -> localError = "Admin password must be at least 6 characters."
                        password != confirmPassword -> localError = "Passwords do not match."
                        else -> onSubmit(username.trim(), password)
                    }
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("setup_admin_submit_btn")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text("Save Admin Credentials & Enter", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun UsernamePasswordLoginCard(
    isLoading: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onSubmit: (String, String) -> Unit
) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPw by rememberSaveable { mutableStateOf(false) }

    VaultGlassCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Vault Credential Login", style = MaterialTheme.typography.titleMedium, color = TextPrimary)

            OutlinedTextField(
                value = username,
                onValueChange = {
                    username = it.lowercase().take(32)
                    onClearError()
                },
                label = { Text("Username") },
                placeholder = { Text("admin or member username") },
                leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("vault_login_username")
            )

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it.take(64)
                    onClearError()
                },
                label = { Text("Password") },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showPw = !showPw }) {
                        Icon(
                            if (showPw) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = "Toggle password visibility"
                        )
                    }
                },
                visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("vault_login_password")
            )

            if (errorMessage != null) {
                VaultErrorBanner(errorMessage)
            }

            Button(
                onClick = { onSubmit(username, password) },
                enabled = !isLoading && username.isNotBlank() && password.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("vault_login_submit_btn")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Verifying hash...")
                } else {
                    Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Unlock Vault", fontWeight = FontWeight.Bold)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = OpticalCyan, modifier = Modifier.size(14.dp))
                Text(
                    text = "Protected by PBKDF2-SHA256 & 5-attempt lockout cooldown",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
fun VaultStrengthBar(score: Int, label: String) {
    val barColor = when (score) {
        0, 1 -> StatusCrimson
        2 -> StatusAmber
        else -> StatusEmerald
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LinearProgressIndicator(
            progress = { (score.coerceIn(0, 4)) / 4f },
            color = barColor,
            trackColor = ObsidianSurfaceHigh,
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50))
        )
        Text(
            text = "Strength: $label",
            style = MaterialTheme.typography.labelSmall,
            color = barColor
        )
    }
}

@Composable
private fun VaultErrorBanner(message: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StatusCrimsonContainer)
            .border(1.dp, StatusCrimson.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Outlined.Lock, contentDescription = null, tint = StatusCrimson, modifier = Modifier.size(16.dp))
        Text(message, style = MaterialTheme.typography.bodySmall, color = StatusCrimson)
    }
}
