package com.example.pesatrack.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pesatrack.ui.theme.*
import com.example.pesatrack.data.local.entity.TransactionEntity

@Composable
fun SmartAlertBanner(
    isExceeded: Boolean,
    message: String,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isExceeded) AlertRed.copy(alpha = 0.15f) else AlertAmber.copy(alpha = 0.15f)
    val contentColor = if (isExceeded) AlertRed else AlertAmber
    val icon = if (isExceeded) Icons.Default.Warning else Icons.Default.Info

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = androidx.compose.ui.graphics.SolidColor(contentColor.copy(alpha = 0.5f))
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "Alert",
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = message,
                color = contentColor,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun StatCard(
    title: String,
    amount: Double,
    currencySymbol: String,
    color: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = String.format("%s %,.2f", currencySymbol, amount),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

fun getCategoryIcon(name: String, iconKey: String = ""): ImageVector {
    when (iconKey.lowercase()) {
        "home" -> return Icons.Default.Home
        "restaurant" -> return Icons.Default.Restaurant
        "directions_bus" -> return Icons.Default.DirectionsBus
        "bolt" -> return Icons.Default.Bolt
        "water_drop" -> return Icons.Default.WaterDrop
        "payments" -> return Icons.Default.Payments
        "savings" -> return Icons.Default.Savings
        "smartphone" -> return Icons.Default.Smartphone
        "laptop" -> return Icons.Default.Laptop
        "wifi" -> return Icons.Default.Wifi
        "work" -> return Icons.Default.Work
        "storefront" -> return Icons.Default.Storefront
        "card_giftcard" -> return Icons.Default.CardGiftcard
        "school" -> return Icons.Default.School
        "local_hospital" -> return Icons.Default.LocalHospital
        "movie" -> return Icons.Default.Movie
        "checkroom" -> return Icons.Default.Checkroom
        "shopping_bag" -> return Icons.Default.ShoppingBag
        "fitness_center" -> return Icons.Default.FitnessCenter
        "flight" -> return Icons.Default.Flight
        "pets" -> return Icons.Default.Pets
        "subscriptions" -> return Icons.Default.Subscriptions
        "account_balance" -> return Icons.Default.AccountBalance
    }

    val lower = name.lowercase()
    return when {
        lower.contains("rent") || lower.contains("house") -> Icons.Default.Home
        lower.contains("food") || lower.contains("grocer") -> Icons.Default.Restaurant
        lower.contains("transport") || lower.contains("school") || lower.contains("bus") -> Icons.Default.DirectionsBus
        lower.contains("electri") || lower.contains("power") -> Icons.Default.Bolt
        lower.contains("water") -> Icons.Default.WaterDrop
        lower.contains("pocket") || lower.contains("salary") || lower.contains("income") -> Icons.Default.Payments
        lower.contains("saving") || lower.contains("mmf") || lower.contains("sacco") -> Icons.Default.Savings
        lower.contains("phone") || lower.contains("airtime") -> Icons.Default.Smartphone
        lower.contains("laptop") || lower.contains("tech") -> Icons.Default.Laptop
        lower.contains("wifi") || lower.contains("internet") -> Icons.Default.Wifi
        lower.contains("gym") || lower.contains("fit") -> Icons.Default.FitnessCenter
        lower.contains("shop") -> Icons.Default.ShoppingBag
        lower.contains("travel") || lower.contains("flight") -> Icons.Default.Flight
        lower.contains("health") || lower.contains("med") -> Icons.Default.LocalHospital
        else -> Icons.Default.Category
    }
}

data class CategoryIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector
)

val categoryIconOptions = listOf(
    CategoryIconOption("category", "General", Icons.Default.Category),
    CategoryIconOption("restaurant", "Food", Icons.Default.Restaurant),
    CategoryIconOption("shopping_bag", "Shopping", Icons.Default.ShoppingBag),
    CategoryIconOption("home", "Housing", Icons.Default.Home),
    CategoryIconOption("directions_bus", "Transport", Icons.Default.DirectionsBus),
    CategoryIconOption("bolt", "Bills", Icons.Default.Bolt),
    CategoryIconOption("payments", "Income", Icons.Default.Payments),
    CategoryIconOption("savings", "Savings", Icons.Default.Savings),
    CategoryIconOption("account_balance", "Bank/MMF", Icons.Default.AccountBalance),
    CategoryIconOption("work", "Side Hustle", Icons.Default.Work),
    CategoryIconOption("school", "Education", Icons.Default.School),
    CategoryIconOption("local_hospital", "Health", Icons.Default.LocalHospital),
    CategoryIconOption("fitness_center", "Fitness", Icons.Default.FitnessCenter),
    CategoryIconOption("subscriptions", "Subs", Icons.Default.Subscriptions),
    CategoryIconOption("flight", "Travel", Icons.Default.Flight),
    CategoryIconOption("card_giftcard", "Gift", Icons.Default.CardGiftcard)
)

val categoryColorHexOptions = listOf(
    "#10B981", // Emerald
    "#3B82F6", // Blue
    "#8B5CF6", // Purple
    "#EF4444", // Red
    "#F59E0B", // Amber
    "#EC4899", // Pink
    "#06B6D4", // Cyan
    "#6366F1"  // Indigo
)

fun parseCategoryColor(colorHex: String, fallback: Color = EmeraldGreen): Color {
    return try {
        Color(android.graphics.Color.parseColor(colorHex))
    } catch (_: Exception) {
        fallback
    }
}

/**
 * Saved descriptions look like "EDDYBELL SHOP (M-PESA)".
 * Splits them into the name ("EDDYBELL SHOP") and the source ("M-PESA").
 * When there is no "(...)" at the end, the source is null.
 */
fun splitTransactionDescription(description: String): Pair<String, String?> {
    val text = description.trim()
    val open = text.lastIndexOf(" (")
    return if (text.endsWith(")") && open > 0) {
        text.substring(0, open).trim() to text.substring(open + 2, text.length - 1).trim()
    } else {
        text to null
    }
}

/** Blue for money in, purple for savings, red for spending. */
fun transactionColor(type: String): Color = when (type) {
    "INCOME" -> IncomeBlue
    "SAVINGS" -> SavingsPurple
    else -> AlertRed
}

/**
 * The amount on the right of a transaction row: "+KSh 500.00" / "-KSh 200.00" / "KSh 1,000.00" (savings).
 * If it was converted from another currency (PayPal, Payoneer...), the original shows underneath: "USD 5.00".
 */
@Composable
fun TransactionAmount(tx: TransactionEntity, currencySymbol: String, homeCurrencyCode: String) {
    val sign = when (tx.type) {
        "INCOME" -> "+"
        "SAVINGS" -> ""
        else -> "-"
    }
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = String.format("%s%s %,.2f", sign, currencySymbol, tx.amount),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = transactionColor(tx.type)
        )
        val original = tx.originalAmount
        val originalCode = tx.originalCurrency
        if (original != null && originalCode != null && !originalCode.equals(homeCurrencyCode, ignoreCase = true)) {
            Text(
                text = String.format("%s %,.2f", originalCode, original),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}


