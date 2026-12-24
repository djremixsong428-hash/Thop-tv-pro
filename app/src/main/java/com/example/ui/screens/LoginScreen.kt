package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.AuthUiState
import com.example.ui.theme.TvCardBorder
import com.example.ui.theme.TvCrimson
import com.example.ui.theme.TvCrimsonDark
import com.example.ui.theme.TvCrimsonGlow
import com.example.ui.theme.TvFocusRing
import com.example.ui.theme.TvObsidian
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvSurfaceElevated
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

@Composable
fun LoginScreen(
    authState: AuthUiState,
    providerLabel: String = "Xtream Codes",
    isStarshareConfigured: Boolean = false,
    autoLoginDefault: Boolean = true,
    initialServerUrl: String = "",
    initialUsername: String = "",
    onConnectStarshare: () -> Unit = {},
    onConnect: (serverUrl: String, username: String, password: String, autoLogin: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    // Never hardcode provider URLs or passwords in source code; only prefill non-sensitive last-used hints.
    var serverUrl by remember(initialServerUrl) { mutableStateOf(initialServerUrl) }
    var username by remember(initialUsername) { mutableStateOf(initialUsername) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var autoLoginChecked by remember(autoLoginDefault) { mutableStateOf(autoLoginDefault) }

    val focusManager = LocalFocusManager.current
    val isConnecting = authState is AuthUiState.Connecting
    val errorMessage = (authState as? AuthUiState.Guest)?.errorMessage

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvObsidian)
    ) {
        // Cinematic radial crimson glow behind obsidian background
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            TvCrimsonDark.copy(alpha = 0.42f),
                            Color(0xFF150A12).copy(alpha = 0.65f),
                            TvObsidian
                        ),
                        radius = 1200f
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 36.dp, vertical = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(36.dp)
        ) {
            // Left hero branding & feature overview panel
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("login_back_without_login")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Continue without login",
                            tint = TvTextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(TvCrimson),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.cd_app_logo),
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TvTextPrimary
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = stringResource(R.string.login_headline),
                    style = MaterialTheme.typography.displaySmall,
                    color = TvTextPrimary
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(R.string.login_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TvTextSecondary,
                    modifier = Modifier.widthIn(max = 460.dp)
                )

                Spacer(modifier = Modifier.height(28.dp))

                FeatureBadgeRow(Icons.Filled.LiveTv, "Live Digital TV & Catch Up EPG")
                Spacer(modifier = Modifier.height(10.dp))
                FeatureBadgeRow(Icons.Filled.Movie, "Full HD Movies with Resume Support")
                Spacer(modifier = Modifier.height(10.dp))
                FeatureBadgeRow(Icons.Filled.Tv, "Series Seasons & Episode Browsing")
                Spacer(modifier = Modifier.height(10.dp))
                FeatureBadgeRow(Icons.Filled.Shield, "Keystore-Encrypted Local Credentials")
            }

            // Right Xtream Codes login form card
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                color = TvSurface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = if (providerLabel == "Starshare") "Starshare Login" else "Xtream Codes Login",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TvTextPrimary
                    )

                    if (isStarshareConfigured && !isConnecting) {
                        Button(
                            onClick = onConnectStarshare,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TvCrimsonDark,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("login_starshare_quick_connect")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Quick Connect Starshare",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    val usingHttp = serverUrl.trim().startsWith("http://", ignoreCase = true)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(TvCrimsonDark.copy(alpha = 0.35f))
                            .border(1.dp, TvCrimson.copy(alpha = 0.5f), RoundedCornerShape(50))
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = TvCrimsonGlow,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (usingHttp) "HTTP (Unencrypted) • /player_api.php" else "HTTP / HTTPS • /player_api.php",
                            style = MaterialTheme.typography.labelMedium,
                            color = TvTextPrimary
                        )
                    }

                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TvFocusRing,
                        unfocusedBorderColor = TvCardBorder,
                        focusedTextColor = TvTextPrimary,
                        unfocusedTextColor = TvTextPrimary,
                        focusedContainerColor = TvSurfaceElevated,
                        unfocusedContainerColor = TvSurfaceElevated,
                        focusedLabelColor = TvTextPrimary,
                        unfocusedLabelColor = TvTextSecondary,
                        cursorColor = TvCrimson
                    )

                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = { Text(stringResource(R.string.login_server_url_label)) },
                        placeholder = { Text(stringResource(R.string.login_server_url_hint), color = TvTextMuted) },
                        singleLine = true,
                        enabled = !isConnecting,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_server_url_input")
                    )

                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text(stringResource(R.string.login_username_label)) },
                        placeholder = { Text(stringResource(R.string.login_username_hint), color = TvTextMuted) },
                        singleLine = true,
                        enabled = !isConnecting,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_username_input")
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(stringResource(R.string.login_password_label)) },
                        placeholder = { Text(stringResource(R.string.login_password_hint), color = TvTextMuted) },
                        singleLine = true,
                        enabled = !isConnecting,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                modifier = Modifier.testTag("login_password_visibility_toggle")
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = stringResource(R.string.cd_toggle_password),
                                    tint = TvTextSecondary
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { onConnect(serverUrl, username, password, autoLoginChecked) }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_password_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = stringResource(R.string.login_auto_login_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = TvTextPrimary
                            )
                            Text(
                                text = stringResource(R.string.login_auto_login_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = TvTextMuted
                            )
                        }
                        Switch(
                            checked = autoLoginChecked,
                            onCheckedChange = { autoLoginChecked = it },
                            enabled = !isConnecting,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = TvCrimson
                            ),
                            modifier = Modifier.testTag("login_auto_login_switch")
                        )
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            color = TvCrimsonDark.copy(alpha = 0.42f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, TvCrimsonGlow.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TvTextPrimary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    var btnFocused by remember { mutableStateOf(false) }
                    Button(
                        onClick = { onConnect(serverUrl, username, password, autoLoginChecked) },
                        enabled = !isConnecting,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (btnFocused) Color.White else TvCrimson,
                            contentColor = if (btnFocused) TvObsidian else Color.White,
                            disabledContainerColor = TvCrimsonDark
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .onFocusChanged { btnFocused = it.isFocused }
                            .border(
                                width = if (btnFocused) 2.dp else 0.dp,
                                color = if (btnFocused) TvFocusRing else Color.Transparent,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .testTag("login_connect_button")
                    ) {
                        if (isConnecting) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.login_connecting),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.login_connect_button),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.login_security_note),
                        style = MaterialTheme.typography.labelMedium,
                        color = TvTextMuted
                    )
                    androidx.compose.material3.TextButton(
                        onClick = onDismiss,
                        enabled = !isConnecting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_skip_button")
                    ) {
                        Text(
                            text = "Continue Without Login",
                            style = MaterialTheme.typography.labelLarge,
                            color = TvTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureBadgeRow(icon: ImageVector, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TvCrimsonGlow,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = TvTextPrimary
        )
    }
}
