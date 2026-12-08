package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.CardColorKey
import com.example.model.SubscriptionBrand
import com.example.ui.theme.containerAndContentColors

@Immutable
data class SubscriptionCardStyle(
    val brush: Brush,
    val primaryColor: Color,
    val fgColor: Color,
    val pillBg: Color,
    val borderColor: Color
)

@Composable
fun resolveSubscriptionCardStyle(
    brand: SubscriptionBrand,
    fallbackColorKey: CardColorKey
): SubscriptionCardStyle {
    val isDarkTheme = com.example.ui.theme.VynceTheme.colors.isDark
    if (brand == SubscriptionBrand.CUSTOM) {
        val (bgColor, fgColor) = fallbackColorKey.containerAndContentColors()
        val brush = remember(bgColor, isDarkTheme) {
            if (isDarkTheme) {
                val top = lerp(bgColor, Color.White, 0.02f)
                val bottom = lerp(bgColor, Color(0xFF0B0E14), 0.08f)
                Brush.verticalGradient(colors = listOf(top, bgColor, bottom))
            } else {
                val top = lerp(bgColor, Color.White, 0.14f)
                val bottom = lerp(bgColor, Color(0xFF0A2A4A), 0.08f)
                Brush.linearGradient(colors = listOf(top, bgColor, bottom))
            }
        }
        return SubscriptionCardStyle(
            brush = brush,
            primaryColor = bgColor,
            fgColor = fgColor,
            pillBg = fgColor.copy(alpha = 0.16f),
            borderColor = if (isDarkTheme) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.28f)
        )
    }

    val primary = Color(brand.primaryHex)
    val secondary = Color(brand.secondaryHex)
    val tertiary = brand.tertiaryHex?.let { Color(it) }
    val fgColor = if (brand.isDarkText) Color(0xFF052413) else Color.White

    val brush = remember(brand) {
        val stops = if (tertiary != null) {
            listOf(primary, secondary, tertiary)
        } else {
            val highlight = lerp(primary, Color.White, 0.08f)
            listOf(highlight, primary, secondary)
        }
        Brush.linearGradient(colors = stops)
    }

    return SubscriptionCardStyle(
        brush = brush,
        primaryColor = primary,
        fgColor = fgColor,
        pillBg = fgColor.copy(alpha = if (brand.isDarkText) 0.14f else 0.18f),
        borderColor = if (brand.isDarkText) Color(0xFF052413).copy(alpha = 0.16f) else Color.White.copy(alpha = 0.26f)
    )
}

@Composable
fun SubscriptionBrandLogo(
    brand: SubscriptionBrand,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    onBrandCard: Boolean = true
) {
    val containerColor = when (brand) {
        SubscriptionBrand.SPOTIFY -> if (onBrandCard) Color(0xFF103F21) else Color(0xFF1DB954)
        SubscriptionBrand.YOUTUBE_MUSIC -> if (onBrandCard) Color(0xFF7A0413) else Color(0xFFE50924)
        SubscriptionBrand.YOUTUBE_PREMIUM -> Color.White
        SubscriptionBrand.APPLE_MUSIC -> if (onBrandCard) Color(0xFFA00F22) else Color(0xFFFA243C)
        SubscriptionBrand.WEBTOON -> Color.White
        SubscriptionBrand.GOOGLE_DRIVE -> Color.White
        SubscriptionBrand.WHATSAPP -> if (onBrandCard) Color(0xFF0F6B5D) else Color(0xFF25D366)
        SubscriptionBrand.INSTAGRAM -> if (onBrandCard) Color(0x33FFFFFF) else Color(0xFFE1306C)
        SubscriptionBrand.X -> Color(0xFF0A0C0E)
        SubscriptionBrand.CUSTOM -> Color.White.copy(alpha = 0.20f)
    }

    val border = BorderStroke(
        width = 0.8.dp,
        color = when (brand) {
            SubscriptionBrand.WEBTOON -> Color(0xFF052413).copy(alpha = 0.18f)
            else -> Color.White.copy(alpha = 0.28f)
        }
    )

    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape((size.value * 0.28f).dp),
        color = containerColor,
        border = border
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding((size.value * 0.18f).dp),
            contentAlignment = Alignment.Center
        ) {
            when (brand) {
                SubscriptionBrand.SPOTIFY -> SpotifyLogoCanvas()
                SubscriptionBrand.YOUTUBE_MUSIC -> YouTubeMusicLogoCanvas()
                SubscriptionBrand.YOUTUBE_PREMIUM -> YouTubePremiumLogoCanvas()
                SubscriptionBrand.APPLE_MUSIC -> AppleMusicLogoCanvas()
                SubscriptionBrand.WEBTOON -> WebtoonLogoCanvas()
                SubscriptionBrand.GOOGLE_DRIVE -> GoogleDriveLogoCanvas()
                SubscriptionBrand.WHATSAPP -> WhatsAppLogoCanvas()
                SubscriptionBrand.INSTAGRAM -> InstagramLogoCanvas()
                SubscriptionBrand.X -> XLogoCanvas()
                SubscriptionBrand.CUSTOM -> Icon(
                    imageVector = vynceIcon("event_repeat"),
                    contentDescription = "Langganan kustom",
                    tint = Color.White,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun SpotifyLogoCanvas() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val radius = w.coerceAtMost(h) / 2f
        val center = Offset(w / 2f, h / 2f)

        drawCircle(color = Color(0xFF1DB954), radius = radius, center = center)

        rotate(degrees = -7f, pivot = center) {
            val topArc = Path().apply {
                moveTo(w * 0.23f, h * 0.37f)
                quadraticTo(w * 0.51f, h * 0.27f, w * 0.78f, h * 0.39f)
            }
            val midArc = Path().apply {
                moveTo(w * 0.27f, h * 0.52f)
                quadraticTo(w * 0.50f, h * 0.43f, w * 0.73f, h * 0.54f)
            }
            val botArc = Path().apply {
                moveTo(w * 0.31f, h * 0.66f)
                quadraticTo(w * 0.50f, h * 0.59f, w * 0.68f, h * 0.68f)
            }
            drawPath(topArc, color = Color(0xFF0A1D11), style = Stroke(width = w * 0.105f, cap = StrokeCap.Round))
            drawPath(midArc, color = Color(0xFF0A1D11), style = Stroke(width = w * 0.088f, cap = StrokeCap.Round))
            drawPath(botArc, color = Color(0xFF0A1D11), style = Stroke(width = w * 0.072f, cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun YouTubeMusicLogoCanvas() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val radius = w.coerceAtMost(h) / 2f
        val center = Offset(w / 2f, h / 2f)

        drawCircle(color = Color(0xFFFF0033), radius = radius, center = center)
        drawCircle(
            color = Color.White,
            radius = radius * 0.64f,
            center = center,
            style = Stroke(width = w * 0.075f)
        )
        val play = Path().apply {
            moveTo(w * 0.42f, h * 0.34f)
            lineTo(w * 0.67f, h * 0.50f)
            lineTo(w * 0.42f, h * 0.66f)
            close()
        }
        drawPath(play, color = Color.White)
    }
}

@Composable
private fun YouTubePremiumLogoCanvas() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val rectTop = h * 0.14f
        val rectHeight = h * 0.72f
        drawRoundRect(
            color = Color(0xFFFF0000),
            topLeft = Offset(0f, rectTop),
            size = Size(w, rectHeight),
            cornerRadius = CornerRadius(w * 0.24f, w * 0.24f)
        )
        val play = Path().apply {
            moveTo(w * 0.40f, h * 0.33f)
            lineTo(w * 0.68f, h * 0.50f)
            lineTo(w * 0.40f, h * 0.67f)
            close()
        }
        drawPath(play, color = Color.White)
    }
}

@Composable
private fun AppleMusicLogoCanvas() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val leftX = w * 0.33f
        val rightX = w * 0.74f
        val beamYLeft = h * 0.25f
        val beamYRight = h * 0.16f

        val beamPath = Path().apply {
            moveTo(leftX, beamYLeft)
            lineTo(rightX, beamYRight)
            lineTo(rightX, beamYRight + h * 0.12f)
            lineTo(leftX, beamYLeft + h * 0.12f)
            close()
        }
        drawPath(beamPath, color = Color.White)

        drawLine(
            color = Color.White,
            start = Offset(leftX + w * 0.03f, beamYLeft + h * 0.04f),
            end = Offset(leftX + w * 0.03f, h * 0.72f),
            strokeWidth = w * 0.09f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White,
            start = Offset(rightX - w * 0.03f, beamYRight + h * 0.04f),
            end = Offset(rightX - w * 0.03f, h * 0.63f),
            strokeWidth = w * 0.09f,
            cap = StrokeCap.Round
        )

        rotate(degrees = -18f, pivot = Offset(w * 0.26f, h * 0.74f)) {
            drawOval(
                color = Color.White,
                topLeft = Offset(w * 0.14f, h * 0.65f),
                size = Size(w * 0.24f, h * 0.18f)
            )
        }
        rotate(degrees = -18f, pivot = Offset(w * 0.66f, h * 0.65f)) {
            drawOval(
                color = Color.White,
                topLeft = Offset(w * 0.54f, h * 0.56f),
                size = Size(w * 0.24f, h * 0.18f)
            )
        }
    }
}

@Composable
private fun WebtoonLogoCanvas() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val bubble = Path().apply {
            moveTo(w * 0.10f, h * 0.18f)
            lineTo(w * 0.90f, h * 0.08f)
            lineTo(w * 0.94f, h * 0.74f)
            lineTo(w * 0.44f, h * 0.79f)
            lineTo(w * 0.26f, h * 0.94f)
            lineTo(w * 0.28f, h * 0.79f)
            lineTo(w * 0.06f, h * 0.76f)
            close()
        }
        drawPath(bubble, color = Color(0xFF00D564))

        val wGlyph = Path().apply {
            moveTo(w * 0.22f, h * 0.30f)
            lineTo(w * 0.34f, h * 0.60f)
            lineTo(w * 0.50f, h * 0.36f)
            lineTo(w * 0.66f, h * 0.60f)
            lineTo(w * 0.78f, h * 0.30f)
        }
        drawPath(
            path = wGlyph,
            color = Color.White,
            style = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun GoogleDriveLogoCanvas() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Top-right yellow ribbon
        val yellowWing = Path().apply {
            moveTo(w * 0.36f, h * 0.12f)
            lineTo(w * 0.64f, h * 0.12f)
            lineTo(w * 0.92f, h * 0.62f)
            lineTo(w * 0.66f, h * 0.62f)
            close()
        }
        drawPath(yellowWing, color = Color(0xFFFBBC04))

        // Left green ribbon
        val greenWing = Path().apply {
            moveTo(w * 0.36f, h * 0.12f)
            lineTo(w * 0.50f, h * 0.37f)
            lineTo(w * 0.22f, h * 0.87f)
            lineTo(w * 0.08f, h * 0.62f)
            close()
        }
        drawPath(greenWing, color = Color(0xFF0F9D58))

        // Bottom blue ribbon
        val blueWing = Path().apply {
            moveTo(w * 0.34f, h * 0.62f)
            lineTo(w * 0.92f, h * 0.62f)
            lineTo(w * 0.78f, h * 0.87f)
            lineTo(w * 0.22f, h * 0.87f)
            close()
        }
        drawPath(blueWing, color = Color(0xFF4285F4))

        // Red corner fold accent
        val redFold = Path().apply {
            moveTo(w * 0.66f, h * 0.62f)
            lineTo(w * 0.92f, h * 0.62f)
            lineTo(w * 0.78f, h * 0.87f)
            close()
        }
        drawPath(redFold, color = Color(0xFFEA4335))
    }
}

@Composable
private fun WhatsAppLogoCanvas() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val center = Offset(w * 0.52f, h * 0.48f)
        val r = w * 0.40f

        drawCircle(color = Color(0xFF25D366), radius = r, center = center)
        drawCircle(
            color = Color.White,
            radius = r,
            center = center,
            style = Stroke(width = w * 0.095f)
        )
        val tail = Path().apply {
            moveTo(w * 0.18f, h * 0.68f)
            lineTo(w * 0.12f, h * 0.90f)
            lineTo(w * 0.35f, h * 0.82f)
            close()
        }
        drawPath(tail, color = Color.White)

        val handset = Path().apply {
            moveTo(w * 0.37f, h * 0.31f)
            cubicTo(
                w * 0.31f, h * 0.44f,
                w * 0.48f, h * 0.64f,
                w * 0.67f, h * 0.62f
            )
        }
        drawPath(
            path = handset,
            color = Color.White,
            style = Stroke(width = w * 0.115f, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun InstagramLogoCanvas() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.10f, h * 0.10f),
            size = Size(w * 0.80f, h * 0.80f),
            cornerRadius = CornerRadius(w * 0.24f, w * 0.24f),
            style = Stroke(width = w * 0.09f)
        )
        drawCircle(
            color = Color.White,
            radius = w * 0.20f,
            center = Offset(w * 0.50f, h * 0.50f),
            style = Stroke(width = w * 0.09f)
        )
        drawCircle(
            color = Color.White,
            radius = w * 0.055f,
            center = Offset(w * 0.72f, h * 0.28f)
        )
    }
}

@Composable
private fun XLogoCanvas() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        // First diagonal (bottom-left to top-right)
        drawLine(
            color = Color.White,
            start = Offset(w * 0.16f, h * 0.86f),
            end = Offset(w * 0.82f, h * 0.14f),
            strokeWidth = w * 0.11f,
            cap = StrokeCap.Round
        )
        // Hollow double-stroke diagonal (top-left to bottom-right)
        val hollow = Path().apply {
            moveTo(w * 0.16f, h * 0.14f)
            lineTo(w * 0.34f, h * 0.14f)
            lineTo(w * 0.84f, h * 0.86f)
            lineTo(w * 0.66f, h * 0.86f)
            close()
        }
        drawPath(hollow, color = Color(0xFF0A0C0E))
        drawPath(
            hollow,
            color = Color.White,
            style = Stroke(width = w * 0.075f, join = StrokeJoin.Round)
        )
    }
}
