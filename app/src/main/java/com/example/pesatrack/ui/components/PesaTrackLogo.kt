package com.example.pesatrack.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pesatrack.ui.theme.EmeraldGreen

/**
 * Official Brand Emblem for PesaTrack:
 * Automatically displays `app_logo.png` from `res/drawable` when present,
 * or renders the custom vector PT growth mark.
 */
@Composable
fun PesaTrackLogoIcon(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    hasGlow: Boolean = false
) {
    val context = LocalContext.current
    val logoResId = remember {
        val id = context.resources.getIdentifier("app_logo", "drawable", context.packageName)
        if (id != 0) id else null
    }

    val containerModifier = if (hasGlow) {
        modifier
            .size(size)
            .shadow(
                elevation = 12.dp,
                shape = CircleShape,
                ambientColor = EmeraldGreen.copy(alpha = 0.5f),
                spotColor = EmeraldGreen
            )
            .clip(CircleShape)
    } else {
        modifier
            .size(size)
            .clip(CircleShape)
    }

    if (logoResId != null) {
        Image(
            painter = painterResource(id = logoResId),
            contentDescription = "PesaTrack Logo",
            modifier = containerModifier
        )
    } else {
        Canvas(modifier = containerModifier) {
            val w = this.size.width
            val h = this.size.height

            // Background rounded gradient container
            val bgGradient = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF0F382A), // Deep Forest Green
                    Color(0xFF004D40), // Dark Teal
                    Color(0xFF00796B)  // Rich Emerald
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )

            drawCircle(
                brush = bgGradient,
                radius = w / 2f,
                center = Offset(w / 2f, h / 2f)
            )

            // Inner rim highlight
            drawCircle(
                color = Color(0xFF00E676).copy(alpha = 0.4f),
                radius = (w / 2f) - (w * 0.04f),
                center = Offset(w / 2f, h / 2f),
                style = Stroke(width = w * 0.035f)
            )

            // Stylized 'P' stem
            val strokeW = w * 0.12f
            val stemLeft = w * 0.30f
            val stemTop = h * 0.26f
            val stemBottom = h * 0.74f

            drawLine(
                color = Color.White,
                start = Offset(stemLeft, stemTop),
                end = Offset(stemLeft, stemBottom),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )

            val loopPath = Path().apply {
                moveTo(stemLeft, stemTop)
                cubicTo(
                    w * 0.70f, stemTop - (h * 0.02f),
                    w * 0.75f, h * 0.50f,
                    stemLeft, h * 0.50f
                )
            }
            drawPath(
                path = loopPath,
                color = Color.White,
                style = Stroke(
                    width = strokeW,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Rising growth Arrow (up-right)
            val arrowPath = Path().apply {
                moveTo(w * 0.45f, h * 0.65f)
                lineTo(w * 0.62f, h * 0.48f)
                lineTo(w * 0.72f, h * 0.54f)
                lineTo(w * 0.88f, h * 0.22f)
            }
            drawPath(
                path = arrowPath,
                color = Color(0xFF00E676),
                style = Stroke(
                    width = strokeW * 0.85f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Gold Coin Accent
            drawCircle(
                color = Color(0xFFFFD700),
                radius = w * 0.13f,
                center = Offset(w * 0.50f, h * 0.72f)
            )
            drawCircle(
                color = Color(0xFFB8860B),
                radius = w * 0.13f,
                center = Offset(w * 0.50f, h * 0.72f),
                style = Stroke(width = w * 0.02f)
            )
        }
    }
}

/**
 * Full Brand Lockup with Logo Emblem and Typography Wordmark.
 */
@Composable
fun PesaTrackLogoWithText(
    modifier: Modifier = Modifier,
    iconSize: Dp = 38.dp,
    textColor: Color = MaterialTheme.colorScheme.onBackground
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PesaTrackLogoIcon(size = iconSize)
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Pesa",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = textColor,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = "Track",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = EmeraldGreen,
                    letterSpacing = (-0.5).sp
                )
            }
        }
    }
}

/**
 * Clean Top Bar Brand Logo placement (like X and Instagram),
 * perfectly positioned at the top without interfering with navigation actions.
 */
@Composable
fun PesaTrackTopBarBrand(
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PesaTrackLogoIcon(size = 32.dp)
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Pesa",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.3).sp
                )
                Text(
                    text = "Track",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = EmeraldGreen,
                    letterSpacing = (-0.3).sp
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
