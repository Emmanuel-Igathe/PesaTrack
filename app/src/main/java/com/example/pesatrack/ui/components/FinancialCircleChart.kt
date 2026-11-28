package com.example.pesatrack.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pesatrack.ui.theme.AlertRed
import com.example.pesatrack.ui.theme.EmeraldGreen

/**
 * A circular financial visualization displaying:
 * - Green ring for Total Income (what came in)
 * - Red ring for Total Expenses (what went out)
 * - Center displays What is Remaining (Income - Expense)
 */
@Composable
fun FinancialCircleChart(
    income: Double,
    expense: Double,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    size: Dp = 220.dp,
    strokeWidth: Dp = 20.dp
) {
    val total = income + expense
    val remaining = income - expense

    // Proportion calculations (degrees out of 360)
    val targetIncomeAngle = if (total > 0) ((income / total).toFloat() * 360f) else 0f
    val targetExpenseAngle = if (total > 0) ((expense / total).toFloat() * 360f) else 0f

    val animatedIncomeAngle by animateFloatAsState(
        targetValue = targetIncomeAngle,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "IncomeAngleAnim"
    )

    val animatedExpenseAngle by animateFloatAsState(
        targetValue = targetExpenseAngle,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "ExpenseAngleAnim"
    )

    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Circle Box with Canvas & Center Info
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(strokeWidth / 2)) {
                val canvasSize = this.size.width
                val arcStroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)

                // Background track
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth.toPx())
                )

                if (total > 0) {
                    val gap = if (income > 0 && expense > 0) 4f else 0f

                    // 1. Green Arc: What came in (Income)
                    if (income > 0) {
                        drawArc(
                            color = EmeraldGreen,
                            startAngle = -90f + (gap / 2),
                            sweepAngle = (animatedIncomeAngle - gap).coerceAtLeast(1f),
                            useCenter = false,
                            style = arcStroke
                        )
                    }

                    // 2. Red Arc: What went out (Expense)
                    if (expense > 0) {
                        drawArc(
                            color = AlertRed,
                            startAngle = -90f + animatedIncomeAngle + (gap / 2),
                            sweepAngle = (animatedExpenseAngle - gap).coerceAtLeast(1f),
                            useCenter = false,
                            style = arcStroke
                        )
                    }
                }
            }

            // Center Content: Remaining
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                Text(
                    text = "REMAINING",
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = String.format("%s %,.2f", currencySymbol, remaining),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp
                    ),
                    color = if (remaining >= 0) EmeraldGreen else AlertRed,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (remaining >= 0) EmeraldGreen.copy(alpha = 0.15f) else AlertRed.copy(alpha = 0.15f)
                ) {
                    val retentionRate = if (income > 0) {
                        ((remaining / income) * 100).toInt()
                    } else if (expense > 0) -100 else 0

                    Text(
                        text = if (remaining >= 0) "$retentionRate% Retained" else "Exceeded",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (remaining >= 0) EmeraldGreen else AlertRed,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Legend Cards: Green (Came In) & Red (Went Out)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Came In (Income - Green)
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = EmeraldGreen.copy(alpha = 0.12f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(EmeraldGreen)
                        )
                        Text(
                            text = "Money In",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldGreen
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = String.format("%s %,.2f", currencySymbol, income),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = EmeraldGreen
                    )
                }
            }

            // Went Out (Expense - Red)
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = AlertRed.copy(alpha = 0.12f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(AlertRed)
                        )
                        Text(
                            text = "Money Out",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = AlertRed
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = String.format("%s %,.2f", currencySymbol, expense),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = AlertRed
                    )
                }
            }
        }
    }
}
