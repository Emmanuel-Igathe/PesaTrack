package com.example.pesatrack.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.pesatrack.data.local.entity.CategoryEntity
import com.example.pesatrack.data.local.entity.DetectedTransactionEntity
import com.example.pesatrack.ui.components.getCategoryIcon
import com.example.pesatrack.ui.theme.AlertRed
import com.example.pesatrack.ui.theme.IncomeBlue
import com.example.pesatrack.ui.theme.SavingsPurple
import com.example.pesatrack.util.ParsedTransaction
import com.example.pesatrack.util.TransactionParser
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewDetectedTransactionDialog(
    detected: DetectedTransactionEntity,
    categories: List<CategoryEntity>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (categoryId: Long, amount: Double, description: String) -> Unit
) {
    var amountText by remember { mutableStateOf(String.format(Locale.US, "%.2f", detected.amount)) }
    var descriptionText by remember { mutableStateOf("${detected.counterparty} (${detected.sender})") }
    
    val initialCat = remember {
        categories.firstOrNull { it.name.equals(detected.suggestedCategoryName, ignoreCase = true) }
            ?: categories.firstOrNull { if (detected.type == "INCOME") it.type == "INCOME" else it.type == "EXPENSE" }
            ?: categories.firstOrNull()
    }
    var selectedCategory by remember { mutableStateOf(initialCat) }
    var expandedDropdown by remember { mutableStateOf(false) }

    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Review Detected Transaction",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Source Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Source: ${detected.sender}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (!detected.referenceCode.isNullOrBlank()) {
                                Text(
                                    text = "Ref: ${detected.referenceCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = dateFormat.format(Date(detected.timestamp)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Amount
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // Category Selector
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectedCategory?.name ?: "Select Category",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category") },
                        trailingIcon = {
                            IconButton(onClick = { expandedDropdown = !expandedDropdown }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = "Dropdown")
                            }
                        },
                        leadingIcon = {
                            selectedCategory?.let { cat ->
                                Icon(
                                    imageVector = getCategoryIcon(cat.name),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandedDropdown = true }
                    )

                    DropdownMenu(
                        expanded = expandedDropdown,
                        onDismissRequest = { expandedDropdown = false },
                        modifier = Modifier.fillMaxWidth(0.8f)
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = getCategoryIcon(cat.name),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(cat.name)
                                    }
                                },
                                onClick = {
                                    selectedCategory = cat
                                    expandedDropdown = false
                                }
                            )
                        }
                    }
                }

                // Description
                OutlinedTextField(
                    value = descriptionText,
                    onValueChange = { descriptionText = it },
                    label = { Text("Description / Counterparty") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                // Raw snippet preview
                Text(
                    text = "Raw Message:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(8.dp),
                    border = CardDefaults.outlinedCardBorder()
                ) {
                    Text(
                        text = detected.rawMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull() ?: detected.amount
                    val catId = selectedCategory?.id ?: 1L
                    onConfirm(catId, amount, descriptionText)
                }
            ) {
                Text("Approve & Record")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Dismiss")
            }
        }
    )
}

@Composable
fun ManualPasteMessageDialog(
    currencySymbol: String,
    onDismiss: () -> Unit,
    onParsedAndConfirmed: (rawText: String) -> Unit
) {
    var messageText by remember { mutableStateOf("") }
    var previewParsed by remember { mutableStateOf<ParsedTransaction?>(null) }
    var parseError by remember { mutableStateOf(false) }

    // Sample messages for instant testing
    val sampleMpesaSend = "QA12BC34DE Confirmed. Ksh500.00 sent to JOHN DOE 0712345678 on 15/10/26 at 11:30 AM. New M-PESA balance is Ksh1,250.00."
    val sampleMpesaPaybill = "QA12BC34DG Confirmed. Ksh1,200.00 paid to KPLC PREPAID for account 12345678901 on 15/10/26 at 1:45 PM. New M-PESA balance is Ksh50.00."
    val sampleMpesaTill = "QA12BC34DF Confirmed. Ksh850.00 paid to NAIVAS SUPERMARKET. on 15/10/26 at 4:20 PM. New M-PESA balance is Ksh3,900.00."
    val sampleBankDebit = "A/C 123456789 debited with KES 2,500.00 on 15/10/26 at TOTAL ENGEN PETROL. Ref: TX998."

    fun updateMessage(text: String) {
        messageText = text
        if (text.isNotBlank()) {
            val parsed = TransactionParser.parse(text)
            previewParsed = parsed
            parseError = parsed == null
        } else {
            previewParsed = null
            parseError = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Paste & Parse Message",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Paste any SMS or notification from M-PESA, Airtel Money, or your Bank to automatically extract the transaction details.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Quick test sample chips
                Text(
                    text = "Quick Test Samples:",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SuggestionChip(
                        onClick = { updateMessage(sampleMpesaTill) },
                        label = { Text("M-PESA Till", style = MaterialTheme.typography.labelSmall) }
                    )
                    SuggestionChip(
                        onClick = { updateMessage(sampleMpesaPaybill) },
                        label = { Text("KPLC Paybill", style = MaterialTheme.typography.labelSmall) }
                    )
                    SuggestionChip(
                        onClick = { updateMessage(sampleBankDebit) },
                        label = { Text("Bank Debit", style = MaterialTheme.typography.labelSmall) }
                    )
                }

                // Message Text Field
                OutlinedTextField(
                    value = messageText,
                    onValueChange = { updateMessage(it) },
                    label = { Text("Message Text") },
                    placeholder = { Text("e.g. Confirmed. Ksh850 paid to...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp),
                    maxLines = 4
                )

                // Live Preview Card
                if (previewParsed != null) {
                    val p = previewParsed!!
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Successfully Parsed!",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "Amount: ${p.currency} ${p.amount} • Type: ${p.type}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Merchant/Recipient: ${p.counterparty}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Suggested Category: ${p.suggestedCategory}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else if (parseError && messageText.isNotBlank()) {
                    Text(
                        text = "Could not recognize financial details in this message. Please check the text format.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AlertRed
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (previewParsed != null) {
                        onParsedAndConfirmed(messageText)
                    }
                },
                enabled = previewParsed != null
            ) {
                Text("Process Transaction")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
