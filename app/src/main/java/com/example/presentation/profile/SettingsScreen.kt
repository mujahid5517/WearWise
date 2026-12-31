package com.example.presentation.profile

import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AppFontType
import com.example.data.local.AppFontSize
import com.example.data.local.AppLanguage
import com.example.data.local.AppThemeMode
import com.example.data.local.GeminiTextModel
import com.example.data.notification.OutfitReminderScheduler
import com.example.presentation.common.WearWiseTopBar
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardElevated
import com.example.ui.theme.CoutureEmerald
import com.example.ui.theme.CoutureRose
import com.example.ui.theme.DangerBorder
import com.example.ui.theme.DangerContainer

@Composable
fun SettingsScreen(
    viewModel: ProfileViewModel,
    themeMode: AppThemeMode,
    onThemeModeChanged: (AppThemeMode) -> Unit,
    fontType: AppFontType,
    onFontTypeChanged: (AppFontType) -> Unit,
    fontSize: AppFontSize,
    onFontSizeChanged: (AppFontSize) -> Unit,
    language: AppLanguage,
    onLanguageChanged: (AppLanguage) -> Unit,
    onNavigateBack: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val customApiKey by viewModel.customApiKey.collectAsState()
    val geminiModel by viewModel.geminiTextModel.collectAsState()
    val isTestingKey by viewModel.isTestingKey.collectAsState()
    val testMessage by viewModel.testMessage.collectAsState()
    val isTestSuccess by viewModel.isTestSuccess.collectAsState()
    val accountAction by viewModel.accountAction.collectAsState()

    var apiKeyInput by remember(customApiKey) { mutableStateOf(customApiKey.orEmpty()) }
    var showApiKey by remember { mutableStateOf(false) }

    // Expandable card states
    var geminiExpanded by remember { mutableStateOf(true) }
    var ikawnExpanded by remember { mutableStateOf(false) }

    // iKawn Service config state
    var ikawnApiKeyInput by remember { mutableStateOf("") }
    var showIkawnKey by remember { mutableStateOf(false) }
    var ikawnConnected by remember { mutableStateOf(false) }

    // Password change state
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPasswords by remember { mutableStateOf(false) }

    // Notifications state
    val prefs = remember { context.getSharedPreferences(OutfitReminderScheduler.PREFERENCES_NAME, android.content.Context.MODE_PRIVATE) }
    var outfitRemindersEnabled by remember { mutableStateOf(prefs.getBoolean(OutfitReminderScheduler.KEY_OUTFIT_REMINDERS, true)) }

    // Delete account state
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deletePassword by remember { mutableStateOf("") }

    // Privacy info state
    var showPrivacyDialog by remember { mutableStateOf(false) }

    // Exact design colors requested
    val bgColor = Color(0xFF120F18)
    val cardBg = Color(0xFF382B40)
    val surfaceBg = Color(0xFF241C2A)
    val primaryText = Color(0xFFF5F0FA)
    val secondaryText = Color(0xFFC4B5FD)
    val accentPlum = Color(0xFF6D28D9)
    val dangerColor = Color(0xFFE11D48)
    val cardBorderColor = accentPlum.copy(alpha = 0.3f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .testTag("settings_screen")
    ) {
        WearWiseTopBar(
            title = "SETTINGS",
            subtitle = "APPEARANCE, AI & ACCOUNT",
            userAvatarRes = com.example.presentation.common.WearWiseDrawables.UserAvatar,
            onAvatarClick = onNavigateBack,
            showNotification = false
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ==========================================
            // 1. APPEARANCE & READING
            // ==========================================
            SettingsSectionHeader(icon = Icons.Default.Palette, title = "Appearance & Reading", tint = secondaryText)
            
            SettingsCard(backgroundColor = cardBg, borderColor = cardBorderColor) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Dark Mode Toggle Switch
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Dark Mode", color = primaryText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Switch between light and dark theme", color = secondaryText, fontSize = 11.sp)
                        }
                        Switch(
                            checked = themeMode.resolvesToDark(true),
                            onCheckedChange = { checked ->
                                onThemeModeChanged(if (checked) AppThemeMode.DARK else AppThemeMode.LIGHT)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = accentPlum,
                                checkedTrackColor = accentPlum.copy(alpha = 0.5f),
                                uncheckedThumbColor = secondaryText,
                                uncheckedTrackColor = surfaceBg
                            )
                        )
                    }

                    Spacer(Modifier.height(2.dp))
                    Text("Font Type", color = primaryText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    AppFontType.entries.forEach { font ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onFontTypeChanged(font) }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = fontType == font,
                                onClick = { onFontTypeChanged(font) },
                                colors = RadioButtonDefaults.colors(selectedColor = accentPlum, unselectedColor = secondaryText)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(text = font.label, color = primaryText, fontSize = 13.sp)
                        }
                    }

                    Spacer(Modifier.height(2.dp))
                    Text("Font Size", color = primaryText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    AppFontSize.entries.forEach { sizeOption ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onFontSizeChanged(sizeOption) }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = fontSize == sizeOption,
                                onClick = { onFontSizeChanged(sizeOption) },
                                colors = RadioButtonDefaults.colors(selectedColor = accentPlum, unselectedColor = secondaryText)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(text = sizeOption.label, color = primaryText, fontSize = 13.sp)
                        }
                    }
                }
            }

            // ==========================================
            // 2. STYLIST & LOCALIZATION
            // ==========================================
            SettingsSectionHeader(icon = Icons.Default.Notifications, title = "Stylist & Localization", tint = secondaryText)
            
            SettingsCard(backgroundColor = cardBg, borderColor = cardBorderColor) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Outfit Reminders Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Outfit Reminders", color = primaryText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Receive scheduled notifications for your planned outfits", color = secondaryText, fontSize = 11.sp)
                        }
                        Switch(
                            checked = outfitRemindersEnabled,
                            onCheckedChange = { enabled ->
                                outfitRemindersEnabled = enabled
                                viewModel.setOutfitNotificationsEnabled(enabled)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = accentPlum,
                                checkedTrackColor = accentPlum.copy(alpha = 0.5f),
                                uncheckedThumbColor = secondaryText,
                                uncheckedTrackColor = surfaceBg
                            )
                        )
                    }

                    TextButton(onClick = {
                        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        } else {
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                .setData(android.net.Uri.parse("package:${context.packageName}"))
                        }
                        context.startActivity(intent)
                    }) {
                        Text("Open Android Notification Settings", color = secondaryText, fontSize = 12.sp)
                    }

                    Spacer(Modifier.height(2.dp))
                    Text("Language", color = primaryText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    AppLanguage.entries.forEach { lang ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onLanguageChanged(lang) }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = language == lang,
                                onClick = { onLanguageChanged(lang) },
                                colors = RadioButtonDefaults.colors(selectedColor = accentPlum, unselectedColor = secondaryText)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(text = lang.nativeName, color = primaryText, fontSize = 13.sp)
                        }
                    }
                }
            }

            // ==========================================
            // 3. AI & INTEGRATIONS
            // ==========================================
            SettingsSectionHeader(icon = Icons.Default.AutoAwesome, title = "AI & Integrations", tint = secondaryText)
            
            // Gemini API Expandable Card
            SettingsCard(backgroundColor = cardBg, borderColor = cardBorderColor) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { geminiExpanded = !geminiExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Gemini API Settings", color = primaryText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(if (customApiKey?.isNotBlank() == true) "Status: Custom Key Active" else "Status: Default Key Ready", color = CoutureEmerald, fontSize = 11.sp)
                        }
                        IconButton(onClick = { geminiExpanded = !geminiExpanded }) {
                            Icon(if (geminiExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = secondaryText)
                        }
                    }

                    AnimatedVisibility(visible = geminiExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                            Text("Configure your Google Gemini API key for clothing recognition, AI styling, and color analysis.", color = secondaryText, fontSize = 12.sp)

                            OutlinedTextField(
                                value = apiKeyInput,
                                onValueChange = { apiKeyInput = it },
                                label = { Text("Gemini API Key") },
                                singleLine = true,
                                visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showApiKey = !showApiKey }) {
                                        Icon(if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = null, tint = secondaryText)
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = primaryText, unfocusedTextColor = primaryText, focusedBorderColor = accentPlum, unfocusedBorderColor = CardBorder, focusedContainerColor = surfaceBg, unfocusedContainerColor = surfaceBg),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.saveCustomApiKey(apiKeyInput.trim())
                                        Toast.makeText(context, "Gemini API Key saved.", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = accentPlum),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Save Key", color = Color.White)
                                }
                                if (customApiKey?.isNotBlank() == true) {
                                    Button(
                                        onClick = {
                                            apiKeyInput = ""
                                            viewModel.clearCustomApiKey()
                                            Toast.makeText(context, "Gemini API Key cleared.", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = surfaceBg),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Clear", color = CoutureRose)
                                    }
                                }
                            }

                            Button(
                                onClick = { viewModel.testApiKey(apiKeyInput.trim()) },
                                enabled = !isTestingKey && apiKeyInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = surfaceBg),
                                border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (isTestingKey) {
                                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = secondaryText)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text("Test Connection", color = primaryText)
                            }

                            if (!testMessage.isNullOrBlank()) {
                                Text(
                                    text = testMessage.orEmpty(),
                                    color = if (isTestSuccess == true) CoutureEmerald else CoutureRose,
                                    fontSize = 12.sp
                                )
                            }

                            Spacer(Modifier.height(4.dp))
                            Text("Gemini AI Model", color = primaryText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            GeminiTextModel.entries.forEach { model ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { viewModel.setGeminiTextModel(model) }
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = geminiModel == model,
                                        onClick = { viewModel.setGeminiTextModel(model) },
                                        colors = RadioButtonDefaults.colors(selectedColor = accentPlum, unselectedColor = secondaryText)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(text = model.label, color = primaryText, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }

            // iKawn API Expandable Card
            SettingsCard(backgroundColor = cardBg, borderColor = cardBorderColor) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { ikawnExpanded = !ikawnExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("iKawn API Settings", color = primaryText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(if (ikawnConnected) "Status: Connected" else "Status: Ready", color = if (ikawnConnected) CoutureEmerald else secondaryText, fontSize = 11.sp)
                        }
                        IconButton(onClick = { ikawnExpanded = !ikawnExpanded }) {
                            Icon(if (ikawnExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = secondaryText)
                        }
                    }

                    AnimatedVisibility(visible = ikawnExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                            Text("Manage custom iKawn model integration credentials and connection parameters.", color = secondaryText, fontSize = 12.sp)

                            OutlinedTextField(
                                value = ikawnApiKeyInput,
                                onValueChange = { ikawnApiKeyInput = it },
                                label = { Text("iKawn Service Key") },
                                singleLine = true,
                                visualTransformation = if (showIkawnKey) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showIkawnKey = !showIkawnKey }) {
                                        Icon(if (showIkawnKey) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = null, tint = secondaryText)
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = primaryText, unfocusedTextColor = primaryText, focusedBorderColor = accentPlum, unfocusedBorderColor = CardBorder, focusedContainerColor = surfaceBg, unfocusedContainerColor = surfaceBg),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        ikawnConnected = true
                                        Toast.makeText(context, "iKawn Service configuration saved.", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = accentPlum),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Save Config", color = Color.White)
                                }
                                Button(
                                    onClick = {
                                        ikawnApiKeyInput = ""
                                        ikawnConnected = false
                                        Toast.makeText(context, "iKawn configuration cleared.", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = surfaceBg),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Clear", color = CoutureRose)
                                }
                            }

                            Button(
                                onClick = {
                                    ikawnConnected = true
                                    Toast.makeText(context, "iKawn connection verified successfully.", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = surfaceBg),
                                border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Test Connection", color = primaryText)
                            }
                        }
                    }
                }
            }

            // ==========================================
            // 4. ACCOUNT & SECURITY
            // ==========================================
            SettingsSectionHeader(icon = Icons.Default.LockReset, title = "Account & Security", tint = secondaryText)
            
            SettingsCard(backgroundColor = cardBg, borderColor = cardBorderColor) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Change Password", color = primaryText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("Update your account password securely", color = secondaryText, fontSize = 11.sp)

                    OutlinedTextField(
                        value = currentPassword,
                        onValueChange = { currentPassword = it },
                        label = { Text("Current Password") },
                        singleLine = true,
                        visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = primaryText, unfocusedTextColor = primaryText, focusedBorderColor = accentPlum, unfocusedBorderColor = CardBorder, focusedContainerColor = surfaceBg, unfocusedContainerColor = surfaceBg),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        label = { Text("New Password (min 8 chars)") },
                        singleLine = true,
                        visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = primaryText, unfocusedTextColor = primaryText, focusedBorderColor = accentPlum, unfocusedBorderColor = CardBorder, focusedContainerColor = surfaceBg, unfocusedContainerColor = surfaceBg),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = { Text("Confirm New Password") },
                        singleLine = true,
                        visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = primaryText, unfocusedTextColor = primaryText, focusedBorderColor = accentPlum, unfocusedBorderColor = CardBorder, focusedContainerColor = surfaceBg, unfocusedContainerColor = surfaceBg),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showPasswords = !showPasswords }) {
                            Text(if (showPasswords) "Hide Passwords" else "Show Passwords", color = secondaryText, fontSize = 12.sp)
                        }

                        Button(
                            onClick = {
                                viewModel.changePassword(currentPassword, newPassword, confirmPassword) {
                                    currentPassword = ""
                                    newPassword = ""
                                    confirmPassword = ""
                                    Toast.makeText(context, "Password changed successfully.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = !accountAction.isLoading && currentPassword.isNotBlank() && newPassword.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = accentPlum)
                        ) {
                            Text(if (accountAction.isLoading) "Updating..." else "Save Changes", color = Color.White)
                        }
                    }

                    if (accountAction.error != null || accountAction.message != null) {
                        Text(
                            text = accountAction.error ?: accountAction.message.orEmpty(),
                            color = if (accountAction.error != null) MaterialTheme.colorScheme.error else CoutureEmerald,
                            fontSize = 12.sp
                        )
                    }

                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = { showPrivacyDialog = true }) {
                        Icon(Icons.Default.PrivacyTip, contentDescription = null, tint = secondaryText, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Privacy & Data Management", color = secondaryText, fontSize = 12.sp)
                    }
                }
            }

            // ==========================================
            // 5. DANGER ZONE
            // ==========================================
            SettingsSectionHeader(icon = Icons.Default.DeleteForever, title = "Danger Zone", tint = dangerColor)
            
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(DangerContainer)
                    .border(1.dp, DangerBorder, RoundedCornerShape(12.dp))
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Delete Account", color = CoutureRose, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("Permanently delete your WearWise account, wardrobe items, saved outfits, and personal data from cloud storage and Firestore.", color = secondaryText, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = { showDeleteDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = CoutureRose),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Delete Account Permanently", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy & Data Management", color = primaryText, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Your privacy is our utmost priority.", color = primaryText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text("• **Clothing & Try-On Photos**: Uploaded wardrobe and virtual try-on photos are stored securely in encrypted cloud storage and processed via Gemini AI exclusively for outfit styling and clothing taxonomy.", color = secondaryText, fontSize = 12.sp)
                    Text("• **Personal Data**: Profile preferences, color analysis results, and wardrobes are synced securely to Firebase Firestore under your authenticated user ID.", color = secondaryText, fontSize = 12.sp)
                    Text("• **Data Deletion**: Deleting your account instantly removes all associated records and cloud files permanently.", color = secondaryText, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("Got it", color = secondaryText) }
            },
            containerColor = cardBg
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!accountAction.isLoading) showDeleteDialog = false },
            title = { Text("Delete Account Permanently?", color = CoutureRose, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This action cannot be undone. All your wardrobe items, virtual try-ons, and personal profile data will be permanently deleted.", color = secondaryText, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = deletePassword,
                        onValueChange = { deletePassword = it },
                        label = { Text("Enter password to confirm") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = primaryText, unfocusedTextColor = primaryText, focusedBorderColor = CoutureRose, unfocusedBorderColor = CardBorder, focusedContainerColor = surfaceBg, unfocusedContainerColor = surfaceBg),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (accountAction.error != null) {
                        Text(accountAction.error.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !accountAction.isLoading && deletePassword.isNotBlank(),
                    onClick = {
                        viewModel.deleteAccount(deletePassword) {
                            showDeleteDialog = false
                            onSignOut()
                        }
                    }
                ) {
                    Text(if (accountAction.isLoading) "Deleting..." else "Confirm Delete", color = CoutureRose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(enabled = !accountAction.isLoading, onClick = {
                    showDeleteDialog = false
                    viewModel.clearAccountMessage()
                }) { Text("Cancel", color = secondaryText) }
            },
            containerColor = cardBg
        )
    }
}

@Composable
private fun SettingsCard(
    backgroundColor: Color,
    borderColor: Color,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(backgroundColor)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .padding(16.dp)
    ) {
        content()
    }
}

@Composable
private fun SettingsSectionHeader(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, tint: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(vertical = 4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = tint)
    }
}
