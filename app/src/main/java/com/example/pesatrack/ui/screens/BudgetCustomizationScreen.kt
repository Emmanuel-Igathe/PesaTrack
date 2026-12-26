package com.example.pesatrack.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.pesatrack.data.local.entity.CategoryEntity
import com.example.pesatrack.data.local.entity.RecurringExpenseEntity
import com.example.pesatrack.ui.components.getCategoryIcon
import com.example.pesatrack.ui.components.parseCategoryColor
import com.example.pesatrack.ui.dialogs.AddRecurringExpenseDialog
import com.example.pesatrack.ui.dialogs.CategoryEditorDialog
import com.example.pesatrack.ui.dialogs.CurrencyPickerDialog
import com.example.pesatrack.ui.dialogs.FontPickerDialog
import com.example.pesatrack.ui.dialogs.LanguagePickerDialog
import com.example.pesatrack.ui.dialogs.ManualPasteMessageDialog
import com.example.pesatrack.ui.theme.AppThemeMode
import com.example.pesatrack.ui.viewmodel.MainViewModel
import com.example.pesatrack.util.LocalAppStrings
import com.example.pesatrack.util.NotificationPermissionHelper
import com.example.pesatrack.util.SmsInboxScanner

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetCustomizationScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val currencyInfo by viewModel.currentCurrencyInfo.collectAsState()
    val period by viewModel.activePeriod.collectAsState()
    val userName by viewModel.userName.collectAsState()
    val budgetAlertsEnabled by viewModel.budgetAlertsEnabled.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val recurringExpenses by viewModel.recurringExpenses.collectAsState()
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

    var hasNotificationAccess by remember {
        mutableStateOf(NotificationPermissionHelper.isNotificationAccessGranted(context))
    }

    LifecycleResumeEffect(Unit) {
        hasNotificationAccess = NotificationPermissionHelper.isNotificationAccessGranted(context)
        onPauseOrDispose {}
    }

    var showCurrencyDialog by remember { mutableStateOf(false) }
    var showAddRecurringDialog by remember { mutableStateOf(false) }
    var showEditBudgetDialog by remember { mutableStateOf(false) }
    var showTestPasteDialog by remember { mutableStateOf(false) }
    var showCategoryEditorDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var categoryFilterType by remember { mutableStateOf("ALL") }
    val profile by viewModel.userProfile.collectAsState()
    var showEditNameDialog by remember { mutableStateOf(false) }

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

    val totalRecurring = recurringExpenses.filter { it.isActive }.sumOf { it.amount }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Budget & Settings", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { viewModel.logout() }) {
                        Icon(Icons.Default.Logout, contentDescription = "Sign Out", tint = MaterialTheme.colorScheme.error)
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Profile & Currency Setting Card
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
                            Text(
                                text = "Profile & Account",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            AssistChip(
                                onClick = { viewModel.logout() },
                                label = { Text("Lock / Sign Out") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))

                        // User Name Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showEditNameDialog = true }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("Name", style = MaterialTheme.typography.bodyLarge)
                            }
                            Text(
                                text = if (profile.fullName.isNotBlank()) profile.fullName else userName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        // Phone Number Row
                        if (profile.phoneNumber.isNotBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text("Phone", style = MaterialTheme.typography.bodyLarge)
                                }
                                Text(
                                    text = profile.phoneNumber,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Email Row
                        if (profile.email.isNotBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text("Email", style = MaterialTheme.typography.bodyLarge)
                                }
                                Text(
                                    text = profile.email,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        // Currency Selector Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showCurrencyDialog = true }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(currencyInfo.flag, style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text("Country / Currency", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "${currencyInfo.country} (${currencyInfo.name})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = "${currencyInfo.symbol} (${currencyInfo.code})",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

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

            // Period Budget & Pocket Money Card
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
                            Column {
                                Text(
                                    text = "Period Budget / Pocket Money",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = period?.name ?: "Active Period",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { showEditBudgetDialog = true }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Budget")
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Starting Budget / Pocket Money",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f).padding(end = 12.dp)
                            )
                            Text(
                                text = String.format("%s %,.2f", currencyInfo.symbol, period?.totalIncome ?: 0.0),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Target Period Savings",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f).padding(end = 12.dp)
                            )
                            Text(
                                text = String.format("%s %,.2f", currencyInfo.symbol, period?.savingsTarget ?: 0.0),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }

            // Fixed Monthly Costs (Rent, Electricity, Water bills, School Transport, etc.)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Custom Fixed Monthly Costs",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Rent, Water, Electricity, Transport to school",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { showAddRecurringDialog = true }) {
                        Icon(Icons.Default.AddCircle, contentDescription = "Add Fixed Cost", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            if (recurringExpenses.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No recurring expenses set yet.\nAdd your house rent, electricity, water, or transport costs!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(onClick = { showAddRecurringDialog = true }) {
                                Text("+ Add Fixed Bill")
                            }
                        }
                    }
                }
            } else {
                items(recurringExpenses, key = { it.id }) { rec ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = getCategoryIcon(rec.name),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rec.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Monthly due around day ${rec.dayOfMonth}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = String.format("%s %,.2f", currencyInfo.symbol, rec.amount),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { viewModel.deleteRecurringExpense(rec) }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = { viewModel.applyRecurringExpensesToCurrentPeriod() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.DoneAll, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Apply All to This Month (${currencyInfo.symbol} $totalRecurring)")
                    }
                }
            }

            // Custom & Spending Categories Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Categories & Limits",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Create custom categories, icons & monthly limits",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        editingCategory = null
                        showCategoryEditorDialog = true
                    }) {
                        Icon(
                            Icons.Default.AddCircle,
                            contentDescription = "Add Custom Category",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("ALL" to "All", "EXPENSE" to "Expenses", "INCOME" to "Income", "SAVINGS" to "Savings").forEach { (key, label) ->
                        FilterChip(
                            selected = categoryFilterType == key,
                            onClick = { categoryFilterType = key },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            val displayedCategories = if (categoryFilterType == "ALL") {
                categories
            } else {
                categories.filter { it.type == categoryFilterType }
            }

            items(displayedCategories, key = { "cat_${it.id}" }) { cat ->
                val catColor = parseCategoryColor(cat.colorHex, MaterialTheme.colorScheme.primary)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(catColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = getCategoryIcon(cat.name, cat.icon),
                                contentDescription = null,
                                tint = catColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (cat.isCustom) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "Custom",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = buildString {
                                    append(cat.type)
                                    if (cat.monthlyBudget > 0.0) {
                                        append(" • Limit: ${currencyInfo.symbol} ${String.format("%,.0f", cat.monthlyBudget)}/mo")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = {
                            editingCategory = cat
                            showCategoryEditorDialog = true
                        }) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "Customize Category",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (cat.isCustom) {
                            IconButton(onClick = { viewModel.deleteCategory(cat) }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete Category",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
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

            // Smart Alerts & Notifications Toggles
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Smart Budget Alerts",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("80% & Budget Exceeded Alerts", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Warn me when approaching 80% or when budget is exceeded",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = budgetAlertsEnabled,
                                onCheckedChange = { viewModel.setBudgetAlertsEnabled(it) }
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(72.dp))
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

    if (showCurrencyDialog) {
        CurrencyPickerDialog(
            currentCode = currencyInfo.code,
            onDismiss = { showCurrencyDialog = false },
            onSelect = { code -> viewModel.setCurrency(code) }
        )
    }

    if (showAddRecurringDialog) {
        AddRecurringExpenseDialog(
            categories = categories,
            currencySymbol = currencyInfo.symbol,
            onDismiss = { showAddRecurringDialog = false },
            onConfirm = { name, amount, catId, day ->
                viewModel.addRecurringExpense(name, amount, catId, day)
            }
        )
    }

    if (showEditBudgetDialog) {
        var budgetText by remember { mutableStateOf(period?.totalIncome?.toString() ?: "0") }
        var targetText by remember { mutableStateOf(period?.savingsTarget?.toString() ?: "0") }

        AlertDialog(
            onDismissRequest = { showEditBudgetDialog = false },
            title = { Text("Set Starting Money & Goals") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { budgetText = it },
                        label = { Text("Period Pocket Money / Income (${currencyInfo.symbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it },
                        label = { Text("Period Savings Target (${currencyInfo.symbol})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val budget = budgetText.toDoubleOrNull() ?: 0.0
                    val target = targetText.toDoubleOrNull() ?: 0.0
                    viewModel.updateActivePeriodBudget(budget, target)
                    showEditBudgetDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditBudgetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showEditNameDialog) {
        var nameInput by remember { mutableStateOf(userName) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text("Edit Your Name") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (nameInput.isNotBlank()) {
                        viewModel.setUserName(nameInput.trim())
                    }
                    showEditNameDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel")
                }
            }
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

    if (showCategoryEditorDialog) {
        val currentEdit = editingCategory
        CategoryEditorDialog(
            currencySymbol = currencyInfo.symbol,
            existingCategory = currentEdit,
            defaultType = if (categoryFilterType in listOf("EXPENSE", "INCOME", "SAVINGS")) categoryFilterType else "EXPENSE",
            onDismiss = {
                showCategoryEditorDialog = false
                editingCategory = null
            },
            onSave = { name, type, icon, colorHex, monthlyBudget ->
                if (currentEdit == null) {
                    viewModel.addCategory(name, type, icon, colorHex, monthlyBudget)
                } else {
                    viewModel.updateCategory(
                        currentEdit.copy(
                            name = name,
                            type = type,
                            icon = icon,
                            colorHex = colorHex,
                            monthlyBudget = monthlyBudget
                        )
                    )
                }
                showCategoryEditorDialog = false
                editingCategory = null
            }
        )
    }
}
