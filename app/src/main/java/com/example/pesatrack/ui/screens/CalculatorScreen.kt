package com.example.pesatrack.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.pesatrack.data.preferences.Currencies
import com.example.pesatrack.data.preferences.CurrencyInfo
import com.example.pesatrack.data.preferences.MmfSavingsPlan
import com.example.pesatrack.ui.dialogs.AddTransactionDialog
import com.example.pesatrack.ui.theme.AlertRed
import com.example.pesatrack.ui.theme.EmeraldGreen
import com.example.pesatrack.ui.theme.IncomeBlue
import com.example.pesatrack.ui.theme.SavingsPurple
import com.example.pesatrack.ui.viewmodel.MainViewModel
import com.example.pesatrack.util.ContributionFrequency
import com.example.pesatrack.util.CurrencyExchangeHelper
import com.example.pesatrack.util.PaymentChannel
import com.example.pesatrack.util.SavingsGrowthHelper
import com.example.pesatrack.util.TariffHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class PrefilledTxRequest(
    val type: String,
    val amount: String,
    val description: String
)

private data class BudgetRealitySnapshot(
    val budgetCap: Double,
    val remainingBudget: Double,
    val totalExpenses: Double,
    val primaryGoalTitle: String?,
    val primaryGoalRemaining: Double
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen(
    viewModel: MainViewModel,
    onBack: (() -> Unit)? = null
) {
    val currencyInfo by viewModel.currentCurrencyInfo.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val period by viewModel.activePeriod.collectAsState()
    val totalIncome by viewModel.totalIncome.collectAsState()
    val totalExpenses by viewModel.totalExpenses.collectAsState()
    val activeGoals by viewModel.activeGoals.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    val budgetSnapshot = remember(period, totalIncome, totalExpenses, activeGoals) {
        val cap = maxOf(period?.totalIncome ?: 0.0, totalIncome)
        val remaining = cap - totalExpenses
        val firstGoal = activeGoals.firstOrNull()
        BudgetRealitySnapshot(
            budgetCap = cap,
            remainingBudget = remaining,
            totalExpenses = totalExpenses,
            primaryGoalTitle = firstGoal?.title,
            primaryGoalRemaining = firstGoal?.let { (it.targetAmount - it.savedAmount).coerceAtLeast(0.0) } ?: 0.0
        )
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var prefilledTx by remember { mutableStateOf<PrefilledTxRequest?>(null) }

    val tabTitles = listOf("Fees & Tariffs", "Currency & FX", "MMF & Growth")

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(EmeraldGreen.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Calculate,
                                contentDescription = null,
                                tint = EmeraldGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Smart Finance Calculator",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tariffs, Live FX & MMF Compound Growth",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                modifier = Modifier.fillMaxWidth()
            ) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            when (selectedTab) {
                0 -> TariffCalculatorTab(
                    currencyInfo = currencyInfo,
                    budgetSnapshot = budgetSnapshot,
                    onRequestLogTransaction = { prefilledTx = it }
                )
                1 -> CurrencyConverterTab(
                    viewModel = viewModel,
                    homeCurrency = currencyInfo,
                    budgetSnapshot = budgetSnapshot,
                    onRequestLogTransaction = { prefilledTx = it }
                )
                else -> MmfGrowthTab(
                    viewModel = viewModel,
                    currencyInfo = currencyInfo,
                    budgetSnapshot = budgetSnapshot,
                    snackbarHostState = snackbarHostState,
                    onRequestLogTransaction = { prefilledTx = it }
                )
            }
        }
    }

    val pendingTx = prefilledTx
    if (pendingTx != null) {
        AddTransactionDialog(
            initialType = pendingTx.type,
            categories = categories,
            currencySymbol = currencyInfo.symbol,
            initialAmount = pendingTx.amount,
            initialDescription = pendingTx.description,
            onCreateCategory = { name, type, icon, colorHex, monthlyBudget, onCreated ->
                viewModel.addCategory(name, type, icon, colorHex, monthlyBudget, onCreated)
            },
            onDismiss = { prefilledTx = null },
            onConfirm = { amount, type, catId, desc ->
                viewModel.addTransaction(amount, type, catId, desc)
            }
        )
    }
}

@Composable
private fun TariffCalculatorTab(
    currencyInfo: CurrencyInfo,
    budgetSnapshot: BudgetRealitySnapshot,
    onRequestLogTransaction: (PrefilledTxRequest) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current

    var inputAmountText by remember { mutableStateOf("1000") }
    var selectedChannel by remember { mutableStateOf(PaymentChannel.MPESA_REGISTERED) }
    var isSendExactCash by remember { mutableStateOf(false) }

    val amount = inputAmountText.toDoubleOrNull() ?: 0.0
    val result = remember(amount, selectedChannel, isSendExactCash) {
        TariffHelper.calculate(amount, selectedChannel, isSendExactCash)
    }
    val presetAmounts = listOf("100", "500", "1,000", "2,500", "5,000", "10,000", "25,000")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Select Payment Channel:",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PaymentChannel.entries.forEach { channel ->
                FilterChip(
                    selected = selectedChannel == channel,
                    onClick = { selectedChannel = channel },
                    label = { Text(channel.displayName, style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = if (selectedChannel == channel) {
                        { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null
                )
            }
        }

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Enter Transfer Amount (${currencyInfo.symbol}):",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = inputAmountText,
                    onValueChange = { inputAmountText = it.filter { char -> char.isDigit() || char == '.' } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold, color = EmeraldGreen),
                    placeholder = { Text("0.00") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presetAmounts.forEach { preset ->
                        SuggestionChip(
                            onClick = { inputAmountText = preset.replace(",", "") },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                            shape = RoundedCornerShape(16.dp)
                        )
                    }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isSendExactCash) EmeraldGreen.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface
            ),
            border = CardDefaults.outlinedCardBorder(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Recipient Receives Exact Cash",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Auto-adds the agent withdrawal fee so recipient walks away with full cash in hand.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = isSendExactCash,
                    onCheckedChange = { isSendExactCash = it }
                )
            }
        }

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Cost & Tariff Breakdown",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                BreakdownRow(
                    label = "Transfer Fee (${selectedChannel.provider}):",
                    value = if (result.transferFee == 0.0) "FREE (${currencyInfo.symbol} 0.00)"
                    else "${currencyInfo.symbol} ${String.format(Locale.US, "%,.2f", result.transferFee)}",
                    valueColor = if (result.transferFee == 0.0) EmeraldGreen else MaterialTheme.colorScheme.onSurface
                )

                BreakdownRow(
                    label = "Agent Cash Withdrawal Fee:",
                    value = "${currencyInfo.symbol} ${String.format(Locale.US, "%,.2f", result.withdrawalFee)}"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Total Charged From You:",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${currencyInfo.symbol} ${String.format(Locale.US, "%,.2f", result.totalCostToSender)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = AlertRed
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldGreen.copy(alpha = 0.15f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recipient Net Cash:",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldGreen
                        )
                        Text(
                            text = "${currencyInfo.symbol} ${String.format(Locale.US, "%,.2f", result.amountReceived)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = EmeraldGreen
                        )
                    }
                }
            }
        }

        val tip = result.tariffOptimizationTip
        if (tip != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = IncomeBlue.copy(alpha = 0.12f),
                border = CardDefaults.outlinedCardBorder(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lightbulb,
                        contentDescription = null,
                        tint = IncomeBlue,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = tip,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (result.totalCostToSender > 0.0) {
            BudgetRealityCheckCard(
                mode = "EXPENSE",
                amountInHomeCurrency = result.totalCostToSender,
                feeInHomeCurrency = result.transferFee,
                currencySymbol = currencyInfo.symbol,
                snapshot = budgetSnapshot
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val summaryText = "PesaTrack Calculation:\nAmount: ${currencyInfo.symbol} ${String.format(Locale.US, "%,.2f", result.amount)}\nChannel: ${selectedChannel.displayName}\nTransfer Fee: ${currencyInfo.symbol} ${String.format(Locale.US, "%,.2f", result.transferFee)}\nTotal Cost: ${currencyInfo.symbol} ${String.format(Locale.US, "%,.2f", result.totalCostToSender)}"
                    clipboardManager.setText(AnnotatedString(summaryText))
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy", maxLines = 1)
            }

            Button(
                onClick = {
                    if (result.totalCostToSender > 0.0) {
                        onRequestLogTransaction(
                            PrefilledTxRequest(
                                type = "EXPENSE",
                                amount = String.format(Locale.US, "%.2f", result.totalCostToSender),
                                description = "${selectedChannel.displayName} (incl. fee ${String.format(Locale.US, "%.0f", result.transferFee)})"
                            )
                        )
                    }
                },
                enabled = result.totalCostToSender > 0.0,
                modifier = Modifier
                    .weight(1.3f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Log as Expense", maxLines = 1)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun CurrencyConverterTab(
    viewModel: MainViewModel,
    homeCurrency: CurrencyInfo,
    budgetSnapshot: BudgetRealitySnapshot,
    onRequestLogTransaction: (PrefilledTxRequest) -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val fxRates by viewModel.fxRates.collectAsState()
    val fxUpdatedAt by viewModel.fxUpdatedAt.collectAsState()
    val isRefreshing by viewModel.fxIsRefreshing.collectAsState()
    val fxStatus by viewModel.fxStatusMessage.collectAsState()

    // Fetch live rates on first visit if not cached yet
    LaunchedEffect(Unit) {
        if (fxUpdatedAt == 0L) {
            viewModel.refreshFxRates()
        }
    }

    var fromCode by remember { mutableStateOf(if (homeCurrency.code == "USD") "EUR" else "USD") }
    var toCode by remember { mutableStateOf(homeCurrency.code) }
    var amountText by remember { mutableStateOf("100") }
    var isReverseInvoice by remember { mutableStateOf(false) }

    val amount = amountText.toDoubleOrNull() ?: 0.0
    val quote = remember(amount, fromCode, toCode, fxRates, isReverseInvoice) {
        CurrencyExchangeHelper.convert(amount, fromCode, toCode, fxRates, isReverseInvoice)
    }

    val fromInfo = Currencies.getByCode(fromCode)
    val toInfo = Currencies.getByCode(toCode)
    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        // Live Rate Refresh Banner
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (fxUpdatedAt > 0L) "Rates updated: ${dateFormat.format(Date(fxUpdatedAt))}"
                        else "Using baseline offline FX rates",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    val statusMsg = fxStatus
                    if (statusMsg != null) {
                        Text(
                            text = statusMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = { viewModel.refreshFxRates() },
                    enabled = !isRefreshing
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Refresh")
                    }
                }
            }
        }

        // From / Swap / To Picker Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CurrencyDropdownSelector(
                label = "From",
                selected = fromInfo,
                onSelect = { fromCode = it.code },
                modifier = Modifier.weight(1f)
            )

            IconButton(
                onClick = {
                    val temp = fromCode
                    fromCode = toCode
                    toCode = temp
                },
                modifier = Modifier
                    .padding(top = 6.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(EmeraldGreen.copy(alpha = 0.15f))
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = "Swap currencies", tint = EmeraldGreen)
            }

            CurrencyDropdownSelector(
                label = "To",
                selected = toInfo,
                onSelect = { toCode = it.code },
                modifier = Modifier.weight(1f)
            )
        }

        // Live Rate Display Pill
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = IncomeBlue.copy(alpha = 0.12f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "1 $fromCode = ${String.format(Locale.US, "%,.4f", quote.unitRate)} $toCode",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = IncomeBlue
                )
                Text(
                    text = "1 $toCode = ${String.format(Locale.US, "%,.5f", quote.inverseRate)} $fromCode",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Amount Input Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isReverseInvoice) "Target Net Amount to Receive ($toCode):"
                    else "Amount to Convert ($fromCode):",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold, color = EmeraldGreen),
                    placeholder = { Text("0.00") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("50", "100", "250", "500", "1000", "5000").forEach { preset ->
                        SuggestionChip(
                            onClick = { amountText = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }

        // Reverse Invoice Mode Switch
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isReverseInvoice) EmeraldGreen.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface
            ),
            border = CardDefaults.outlinedCardBorder(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Reverse Invoice Mode (Freelancers)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Enter what you want in hand ($toCode) to see what to bill ($fromCode) after ~3.5% gateway fees.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = isReverseInvoice, onCheckedChange = { isReverseInvoice = it })
            }
        }

        // Result Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isReverseInvoice) "Suggested Invoice Amount ($fromCode)"
                    else "Mid-Market Converted Amount ($toCode)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (isReverseInvoice) {
                        "${fromInfo.symbol} ${String.format(Locale.US, "%,.2f", quote.invoiceGrossNeeded)} ($fromCode)"
                    } else {
                        "${toInfo.symbol} ${String.format(Locale.US, "%,.2f", quote.convertedAmount)} ($toCode)"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = EmeraldGreen
                )

                if (quote.payouts.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Estimated Net Payout by Platform:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    quote.payouts.forEach { est ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = est.providerName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (est.isBestOption) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = EmeraldGreen.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = "BEST",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldGreen,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = est.feeNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${toInfo.symbol} ${String.format(Locale.US, "%,.2f", est.netReceivedInTarget)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (est.isBestOption) EmeraldGreen else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        val homeConvertedAmount = remember(quote, homeCurrency.code, toCode, fromCode, fxRates) {
            if (toCode == homeCurrency.code) quote.convertedAmount
            else CurrencyExchangeHelper.convert(quote.inputAmount, fromCode, homeCurrency.code, fxRates).convertedAmount
        }
        if (homeConvertedAmount > 0.0) {
            BudgetRealityCheckCard(
                mode = "FX",
                amountInHomeCurrency = homeConvertedAmount,
                feeInHomeCurrency = 0.0,
                currencySymbol = homeCurrency.symbol,
                snapshot = budgetSnapshot
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val summary = "FX Rate: 1 $fromCode = ${String.format(Locale.US, "%.4f", quote.unitRate)} $toCode\nConverted: ${toInfo.symbol} ${String.format(Locale.US, "%,.2f", quote.convertedAmount)} $toCode"
                    clipboardManager.setText(AnnotatedString(summary))
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy Rate", maxLines = 1)
            }

            Button(
                onClick = {
                    val logAmt = if (toCode == homeCurrency.code) quote.convertedAmount
                    else CurrencyExchangeHelper.convert(quote.inputAmount, fromCode, homeCurrency.code, fxRates).convertedAmount
                    if (logAmt > 0.0) {
                        onRequestLogTransaction(
                            PrefilledTxRequest(
                                type = "INCOME",
                                amount = String.format(Locale.US, "%.2f", logAmt),
                                description = "FX Conversion: ${String.format(Locale.US, "%.2f", quote.inputAmount)} $fromCode -> ${homeCurrency.code}"
                            )
                        )
                    }
                },
                enabled = amount > 0.0,
                modifier = Modifier
                    .weight(1.3f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Log Income", maxLines = 1)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun MmfGrowthTab(
    viewModel: MainViewModel,
    currencyInfo: CurrencyInfo,
    budgetSnapshot: BudgetRealitySnapshot,
    snackbarHostState: SnackbarHostState,
    onRequestLogTransaction: (PrefilledTxRequest) -> Unit
) {
    val savedPlan by viewModel.mmfPlan.collectAsState()

    val isSavedPreset = remember(savedPlan.fundName) {
        SavingsGrowthHelper.fundPresets.any { it.name != "SACCO / Custom" && it.name == savedPlan.fundName }
    }
    var selectedFundName by remember(savedPlan) {
        mutableStateOf(if (isSavedPreset) savedPlan.fundName else "SACCO / Custom")
    }
    var customFundName by remember(savedPlan) {
        mutableStateOf(if (isSavedPreset) "" else savedPlan.fundName)
    }
    var contributionText by remember(savedPlan) { mutableStateOf(String.format(Locale.US, "%.0f", savedPlan.contributionAmount)) }
    var startingBalanceText by remember(savedPlan) { mutableStateOf(String.format(Locale.US, "%.0f", savedPlan.currentBalance)) }
    var yieldText by remember(savedPlan) { mutableStateOf(String.format(Locale.US, "%.1f", savedPlan.annualYieldPercent)) }
    var frequency by remember(savedPlan) { mutableStateOf(ContributionFrequency.fromCode(savedPlan.frequency)) }
    var applyWht by remember(savedPlan) { mutableStateOf(savedPlan.applyWithholdingTax) }
    var selectedHorizonYears by remember { mutableIntStateOf(5) }
    var justSaved by remember { mutableStateOf(false) }

    val contribution = contributionText.toDoubleOrNull() ?: 0.0
    val startingBalance = startingBalanceText.toDoubleOrNull() ?: 0.0
    val annualYield = yieldText.toDoubleOrNull() ?: 0.0
    val activeFundLabel = if (selectedFundName == "SACCO / Custom") customFundName.ifBlank { "Custom Savings" } else selectedFundName

    val projections = remember(startingBalance, contribution, frequency, annualYield, applyWht) {
        SavingsGrowthHelper.calculateProjections(
            startingBalance = startingBalance,
            periodicContribution = contribution,
            frequency = frequency,
            annualYieldPercent = annualYield,
            applyWithholdingTax = applyWht
        )
    }
    val focusedProjection = projections.firstOrNull { it.years == selectedHorizonYears } ?: projections.first()

    LaunchedEffect(justSaved) {
        if (justSaved) {
            snackbarHostState.showSnackbar("Saved $activeFundLabel plan (${currencyInfo.symbol} ${String.format(Locale.US, "%,.0f", contribution)} ${frequency.label})")
            justSaved = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Which MMF / Savings Fund Are You Using?",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SavingsGrowthHelper.fundPresets.forEach { preset ->
                val isSelected = selectedFundName == preset.name
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        selectedFundName = preset.name
                        if (preset.name != "SACCO / Custom") {
                            customFundName = preset.name
                        }
                        yieldText = String.format(Locale.US, "%.1f", preset.defaultYieldPercent)
                    },
                    label = {
                        Text(
                            text = "${preset.name} (${preset.defaultYieldPercent}%)",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    leadingIcon = if (isSelected) {
                        { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null
                )
            }
        }

        if (selectedFundName == "SACCO / Custom") {
            OutlinedTextField(
                value = customFundName,
                onValueChange = { customFundName = it },
                label = { Text("Your SACCO or Fund Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )
        }

        // Periodic Contribution & Frequency
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "How Much Are You Saving (${frequency.label})?",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = contributionText,
                    onValueChange = { contributionText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Periodic Deposit (${currencyInfo.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = EmeraldGreen),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ContributionFrequency.entries.forEach { freq ->
                        FilterChip(
                            selected = frequency == freq,
                            onClick = { frequency = freq },
                            label = { Text(freq.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = startingBalanceText,
                        onValueChange = { startingBalanceText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Current Balance") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1.3f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = yieldText,
                        onValueChange = { yieldText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Yield % p.a.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Deduct 15% Withholding Tax",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Kenya statutory 15% tax on MMF interest earned.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = applyWht, onCheckedChange = { applyWht = it })
                }
            }
        }

        // Horizon Selector Chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(1, 3, 5, 10).forEach { yrs ->
                FilterChip(
                    selected = selectedHorizonYears == yrs,
                    onClick = { selectedHorizonYears = yrs },
                    label = { Text("$yrs ${if (yrs == 1) "Year" else "Years"}") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Projected Wealth Card
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "$activeFundLabel • After ${focusedProjection.years} ${if (focusedProjection.years == 1) "Year" else "Years"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${currencyInfo.symbol} ${String.format(Locale.US, "%,.0f", focusedProjection.futureValue)}",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = EmeraldGreen
                )

                val principalRatio = if (focusedProjection.futureValue > 0.0) {
                    (focusedProjection.totalContributed / focusedProjection.futureValue).toFloat().coerceIn(0f, 1f)
                } else 1f

                LinearProgressIndicator(
                    progress = { principalRatio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp)),
                    color = IncomeBlue,
                    trackColor = EmeraldGreen
                )

                BreakdownRow(
                    label = "Your Deposits (Principal):",
                    value = "${currencyInfo.symbol} ${String.format(Locale.US, "%,.0f", focusedProjection.totalContributed)}",
                    valueColor = IncomeBlue
                )
                BreakdownRow(
                    label = "Compound Interest Earned:",
                    value = "+${currencyInfo.symbol} ${String.format(Locale.US, "%,.0f", focusedProjection.interestEarned)}",
                    valueColor = EmeraldGreen
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SavingsPurple.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Est. Monthly Passive Interest:",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = SavingsPurple
                        )
                        Text(
                            text = "${currencyInfo.symbol} ${String.format(Locale.US, "%,.0f", focusedProjection.monthlyPassiveIncome)}/mo",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = SavingsPurple
                        )
                    }
                }
            }
        }

        // Multi-Year Snapshot List
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = CardDefaults.outlinedCardBorder(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Growth Milestones",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                projections.forEach { p ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Year ${p.years}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${currencyInfo.symbol} ${String.format(Locale.US, "%,.0f", p.futureValue)} (+${String.format(Locale.US, "%,.0f", p.interestEarned)} int.)",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Actions: Save MMF Plan & Log Deposit
        val monthlyEquivalentDeposit = contribution * (frequency.periodsPerYear / 12.0)
        if (monthlyEquivalentDeposit > 0.0) {
            BudgetRealityCheckCard(
                mode = "SAVINGS",
                amountInHomeCurrency = monthlyEquivalentDeposit,
                feeInHomeCurrency = 0.0,
                currencySymbol = currencyInfo.symbol,
                snapshot = budgetSnapshot
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    viewModel.saveMmfPlan(
                        MmfSavingsPlan(
                            fundName = activeFundLabel,
                            contributionAmount = contribution,
                            frequency = frequency.code,
                            annualYieldPercent = annualYield,
                            currentBalance = startingBalance,
                            applyWithholdingTax = applyWht,
                            isConfigured = true
                        )
                    )
                    justSaved = true
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.BookmarkAdded, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save My Plan", maxLines = 1)
            }

            Button(
                onClick = {
                    if (contribution > 0.0) {
                        onRequestLogTransaction(
                            PrefilledTxRequest(
                                type = "SAVINGS",
                                amount = String.format(Locale.US, "%.2f", contribution),
                                description = "$activeFundLabel (${frequency.label} deposit)"
                            )
                        )
                    }
                },
                enabled = contribution > 0.0,
                modifier = Modifier
                    .weight(1.2f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Savings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Log Deposit", maxLines = 1)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CurrencyDropdownSelector(
    label: String,
    selected: CurrencyInfo,
    onSelect: (CurrencyInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = "${selected.flag} ${selected.code}",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
            },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            Currencies.list.forEach { info ->
                DropdownMenuItem(
                    text = { Text("${info.flag} ${info.code} — ${info.name}") },
                    onClick = {
                        onSelect(info)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun BreakdownRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

@Composable
private fun BudgetRealityCheckCard(
    mode: String, // "EXPENSE", "FX", "SAVINGS"
    amountInHomeCurrency: Double,
    feeInHomeCurrency: Double,
    currencySymbol: String,
    snapshot: BudgetRealitySnapshot
) {
    val lines = mutableListOf<String>()
    var isWarning = false

    when (mode) {
        "EXPENSE" -> {
            if (snapshot.budgetCap > 0.0) {
                if (snapshot.remainingBudget <= 0.0) {
                    isWarning = true
                    lines += "⚠️ Your active period budget is already exhausted (${currencySymbol} ${String.format(Locale.US, "%,.0f", snapshot.totalExpenses)} spent)."
                } else if (amountInHomeCurrency > snapshot.remainingBudget) {
                    isWarning = true
                    val overBy = amountInHomeCurrency - snapshot.remainingBudget
                    lines += "⚠️ Exceeds your remaining budget (${currencySymbol} ${String.format(Locale.US, "%,.0f", snapshot.remainingBudget)}) by ${currencySymbol} ${String.format(Locale.US, "%,.0f", overBy)}."
                } else {
                    val pctOfRemaining = ((amountInHomeCurrency / snapshot.remainingBudget) * 100).toInt().coerceAtMost(100)
                    lines += "Uses $pctOfRemaining% of your ${currencySymbol} ${String.format(Locale.US, "%,.0f", snapshot.remainingBudget)} remaining budget."
                }
            } else {
                lines += "Log income or set a period budget to track remaining cashflow impact."
            }

            if (feeInHomeCurrency > 0.0 && amountInHomeCurrency > 0.0) {
                val feePct = (feeInHomeCurrency / amountInHomeCurrency) * 100.0
                lines += "Fee overhead: ${String.format(Locale.US, "%.2f", feePct)}% of total outflow."
            }

            if (snapshot.primaryGoalTitle != null && snapshot.primaryGoalRemaining > 0.0) {
                val goalPct = ((amountInHomeCurrency / snapshot.primaryGoalRemaining) * 100).toInt()
                lines += "Equals $goalPct% of what remains on your '${snapshot.primaryGoalTitle}' goal."
            }
        }
        "FX" -> {
            if (snapshot.budgetCap > 0.0) {
                val pctOfBudget = ((amountInHomeCurrency / snapshot.budgetCap) * 100).toInt()
                lines += "Equals $pctOfBudget% of your active period income/budget (${currencySymbol} ${String.format(Locale.US, "%,.0f", snapshot.budgetCap)})."
            } else {
                lines += "Home value: $currencySymbol ${String.format(Locale.US, "%,.2f", amountInHomeCurrency)}."
            }
            if (snapshot.primaryGoalTitle != null && snapshot.primaryGoalRemaining > 0.0) {
                val goalPct = ((amountInHomeCurrency / snapshot.primaryGoalRemaining) * 100).toInt().coerceAtMost(999)
                lines += if (goalPct >= 100) {
                    "🎯 This amount can fully fund the rest of your '${snapshot.primaryGoalTitle}' goal!"
                } else {
                    "Covers $goalPct% of what remains on your '${snapshot.primaryGoalTitle}' goal."
                }
            }
        }
        else -> { // SAVINGS
            if (snapshot.budgetCap > 0.0) {
                val savingsPct = (amountInHomeCurrency / snapshot.budgetCap) * 100.0
                lines += "Monthly deposit rate: ${String.format(Locale.US, "%.1f", savingsPct)}% of your ${currencySymbol} ${String.format(Locale.US, "%,.0f", snapshot.budgetCap)} period budget/income."
                val target20 = snapshot.budgetCap * 0.20
                lines += if (savingsPct >= 20.0) {
                    "🎯 Meets the 20% savings benchmark (50/30/20 rule)!"
                } else {
                    val gap = (target20 - amountInHomeCurrency).coerceAtLeast(0.0)
                    "💡 Add ${currencySymbol} ${String.format(Locale.US, "%,.0f", gap)}/mo more to hit the 20% rule."
                }
            } else {
                lines += "Monthly equivalent contribution: ${currencySymbol} ${String.format(Locale.US, "%,.0f", amountInHomeCurrency)}/mo."
            }
        }
    }

    val accentColor = if (isWarning) AlertRed else EmeraldGreen
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accentColor.copy(alpha = 0.10f),
        border = CardDefaults.outlinedCardBorder(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = if (isWarning) Icons.Default.Warning else Icons.Default.AccountBalanceWallet,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Budget Reality Check",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
                lines.forEach { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
