package com.example.pesatrack.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.pesatrack.ui.dialogs.FontPickerDialog
import com.example.pesatrack.ui.dialogs.LanguagePickerDialog
import com.example.pesatrack.ui.dialogs.ManualPasteMessageDialog
import com.example.pesatrack.ui.theme.AppThemeMode
import com.example.pesatrack.ui.viewmodel.MainViewModel
import com.example.pesatrack.util.LocalAppStrings
import com.example.pesatrack.util.NotificationPermissionHelper
import com.example.pesatrack.util.SmsInboxScanner

/**
 * App settings: language & voice, appearance, and the Smart Message Reader.
 * Opened from My Profile (and the gear icon on the Budget tab).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val currencyInfo by viewModel.currentCurrencyInfo.collectAsState()
    val autoRecordEnabled by viewModel.autoRecordEnabled.collectAsState()
    val notificationReaderEnabled by viewModel.notificationReaderEnabled.collectAsState()
    val appLanguage by viewModel.appLanguage.collectAsState()
    val voiceReaderEnabled by viewModel.voiceReaderEnabled.collectAsState()
    val autoReadBotEnabled by viewModel.autoReadBotEnabled.collectAsState()
    val voiceSpeechRate by viewModel.voiceSpeechRate.collectAsState()
    val isVoiceSpeaking by viewModel.isVoiceSpeaking.collectAsState()
    val voiceWarning by viewModel.voiceWarning.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val fontChoice by viewModel.fontChoice.collectAsState()
    val strings = LocalAppStrings.current

    var showLanguageDialog by remember { mutableStateOf(false) }
    var showFontDialog by remember { mutableStateOf(false) }
    var showTestPasteDialog by remember { mutableStateOf(false) }

    var hasNotificationAccess by remember {
        mutableStateOf(NotificationPermissionHelper.isNotificationAccessGranted(context))
    }
    // Re-check when you come back from Android Settings
    LifecycleResumeEffect(Unit) {
        hasNotificationAccess = NotificationPermissionHelper.isNotificationAccessGranted(context)
        onPauseOrDispose {}
    }

    val isScanningSms by viewModel.isScanningSms.collectAsState()
    var scanFeedback by remember { mutableStateOf<String?>(null) }
    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.scanAndImportDeviceMessages(context) { scanned, imported ->
                scanFeedback = "Scanned $scanned messages. Imported $imported new transactions!"
            }
        } else {
            scanFeedback = "SMS permission was denied."
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // Language & Voice Accessibility Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = strings.languageAccessibilityTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        // Language Picker Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showLanguageDialog = true }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(appLanguage.flag, style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(strings.appLanguageLabel, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        text = "${appLanguage.nativeName} (${appLanguage.englishName})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                Icons.Default.Translate,
                                contentDescription = strings.appLanguageLabel,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                        // Voice Reader Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(strings.voiceReaderLabel, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = strings.voiceReaderDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = voiceReaderEnabled,
                                onCheckedChange = { viewModel.setVoiceReaderEnabled(it) }
                            )
                        }

                        if (voiceReaderEnabled) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                            // Auto-read PesaBot toggle
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(strings.autoReadRepliesLabel, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = strings.autoReadRepliesDesc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = autoReadBotEnabled,
                                    onCheckedChange = { viewModel.setAutoReadBotEnabled(it) }
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = strings.speechSpeedLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(0.8f to "Slow", 1.0f to "Normal", 1.25f to "Fast").forEach { (rate, label) ->
                                    FilterChip(
                                        selected = kotlin.math.abs(voiceSpeechRate - rate) < 0.05f,
                                        onClick = { viewModel.setVoiceSpeechRate(rate) },
                                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (isVoiceSpeaking) {
                                            viewModel.stopSpeaking()
                                        } else {
                                            viewModel.speakText(strings.voiceSampleSentence)
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isVoiceSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isVoiceSpeaking) strings.stopReading else "${strings.testVoiceLabel} (${appLanguage.code.uppercase()})",
                                        maxLines = 1
                                    )
                                }
                            }

                            val warn = voiceWarning
                            if (warn != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = warn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                                TextButton(
                                    onClick = { viewModel.openTtsInstallSettings(context) },
                                    contentPadding = PaddingValues(horizontal = 0.dp)
                                ) {
                                    Text("Install Voice Language Pack in Android Settings")
                                }
                            }
                        }
                    }
                }
            }

            // Appearance: Theme Mode (Default / Light / Dark) & Font Choice
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Appearance & Font",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Theme Mode",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                Triple(AppThemeMode.SYSTEM, "Default", Icons.Default.BrightnessAuto),
                                Triple(AppThemeMode.LIGHT, "Light", Icons.Default.LightMode),
                                Triple(AppThemeMode.DARK, "Dark", Icons.Default.DarkMode)
                            ).forEach { (mode, label, icon) ->
                                FilterChip(
                                    selected = themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    leadingIcon = {
                                        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showFontDialog = true }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.TextFields,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text("App Font", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        text = "${fontChoice.displayName} — ${fontChoice.description}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = fontChoice.fontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = "Change",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Automated Message & Notification Reader Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Smart Message Reader",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Reads SMS, M-PESA, WhatsApp & bank alerts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = if (hasNotificationAccess) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (hasNotificationAccess) "Active ✓" else "Needs Access",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hasNotificationAccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (!hasNotificationAccess) {
                            Text(
                                text = "To read transactions securely without sensitive SMS permissions, PesaTrack requires Notification Access permission in Android Settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { NotificationPermissionHelper.openNotificationAccessSettings(context) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Enable Notification Access")
                            }
                        } else {
                            // Active Toggles
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Enable Message Listener", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "Listen to incoming notifications for financial alerts",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                               
                                                             Switch(
                                    checked = notificationReaderEnabled,
                                    onCheckedChange = { enabled ->
                                        viewModel.setNotificationReaderEnabled(enabled)
                                        if (enabled) {
                                            if (SmsInboxScanner.hasPermission(context)) {
                                                viewModel.autoScanInBackground(context, force = true)
                                            } else {
                                                smsPermissionLauncher.launch(android.Manifest.permission.READ_SMS)
                                            }
                                        }
                                    }
                                )  
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Auto-record Transactions", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = if (autoRecordEnabled)
                                            "Auto-added immediately into your budget with notifications."
                                        else
                                            "Queued in 'Pending Review' for you to confirm first.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = autoRecordEnabled,
                                    onCheckedChange = { viewModel.setAutoRecordEnabled(it) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedButton(
                            onClick = { showTestPasteDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PostAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Paste / Test Message Parser")
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            onClick = {
                                if (SmsInboxScanner.hasPermission(context)) {
                                    viewModel.scanAndImportDeviceMessages(context) { scanned, imported ->
                                        scanFeedback = if (imported > 0) {
                                            "Scanned $scanned messages. Imported $imported new transactions!"
                                        } else {
                                            "Scanned $scanned messages. All transactions are up-to-date!"
                                        }
                                    }
                                } else {
                                    smsPermissionLauncher.launch(android.Manifest.permission.READ_SMS)
                                }
                            },
                            enabled = !isScanningSms,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isScanningSms) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Scanning Device Messages...")
                            } else {
                                Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Scan Device SMS (M-PESA, Banks, MMFs, PayPal, Payoneer)")
                            }
                        }

                        val msg = scanFeedback
                        if (msg != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }

    // Dialogs
    if (showLanguageDialog) {
        LanguagePickerDialog(
            currentCode = appLanguage.code,
            onDismiss = { showLanguageDialog = false },
            onSelect = { code -> viewModel.setAppLanguage(code) }
        )
    }

    if (showFontDialog) {
        FontPickerDialog(
            currentFont = fontChoice,
            onDismiss = { showFontDialog = false },
            onSelect = { chosen -> viewModel.setFontChoice(chosen) }
        )
    }

    if (showTestPasteDialog) {
        ManualPasteMessageDialog(
            currencySymbol = currencyInfo.symbol,
            onDismiss = { showTestPasteDialog = false },
            onParsedAndConfirmed = { rawText ->
                viewModel.parseAndProcessMessage(rawText)
                showTestPasteDialog = false
            }
        )
    }
}
