package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.ui.theme.VynceTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

val VynceMint = Color(0xFF2FE8B8)
val VynceSky = Color(0xFF5EB4FF)

// Ambient duotone backdrop; animation pauses outside RESUMED lifecycle state.
@Composable
fun MotionGraphicBackdrop(
    modifier: Modifier = Modifier,
    isDark: Boolean = VynceTheme.colors.isDark,
    intense: Boolean = false
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val drift = remember { Animatable(0f) }

    LaunchedEffect(lifecycleOwner) {
        val twoPi = (2.0 * PI).toFloat()
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val remainingFraction = ((twoPi - drift.value) / twoPi).coerceIn(0f, 1f)
                val durationMs = (14_000f * remainingFraction).roundToInt().coerceAtLeast(1)
                drift.animateTo(
                    targetValue = twoPi,
                    animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
                )
                drift.snapTo(0f)
            }
        }
    }

    val bgBrush = if (intense) {
        remember {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF0E1115),
                    Color(0xFF141A22),
                    Color(0xFF0F1318)
                )
            )
        }
    } else {
        VynceTheme.backgroundBrush
    }

    val skyAlpha = if (intense) 0.14f else if (isDark) 0.11f else 0.11f
    val mintAlpha = if (intense) 0.08f else if (isDark) 0.04f else 0.09f

    val skyBlobBrush = remember(skyAlpha, isDark) {
        Brush.radialGradient(
            colors = listOf(
                (if (isDark) Color(0xFF235699) else VynceSky).copy(alpha = skyAlpha),
                Color.Transparent
            )
        )
    }
    val mintBlobBrush = remember(mintAlpha, isDark) {
        Brush.radialGradient(
            colors = listOf(
                (if (isDark) Color(0xFF1B3A63) else VynceMint).copy(alpha = mintAlpha),
                Color.Transparent
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(340.dp)
                .graphicsLayer {
                    val phase = drift.value
                    translationX = size.width * 0.22f + size.width * 0.08f * cos(phase)
                    translationY = -size.height * 0.14f + size.height * 0.06f * sin(phase)
                }
                .background(skyBlobBrush)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .size(320.dp)
                .graphicsLayer {
                    val phase = drift.value * 0.8f
                    translationX = -size.width * 0.22f + size.width * 0.08f * sin(phase)
                    translationY = size.height * 0.16f + size.height * 0.06f * cos(phase)
                }
                .background(mintBlobBrush)
        )
    }
}

// Animated emblem drawn via PathMeasure stroke reveal.
@Composable
fun KineticVynceEmblem(
    modifier: Modifier = Modifier
) {
    val containerScale = remember { Animatable(0.62f) }
    val containerAlpha = remember { Animatable(0f) }
    val containerTilt = remember { Animatable(-12f) }
    val vDrawProgress = remember { Animatable(0f) }
    val dotPop = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            containerAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
            )
        }
        launch {
            containerScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.62f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            containerTilt.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.68f,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        launch {
            delay(180)
            vDrawProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(620)
            dotPop.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.50f,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    val pathMeasure = remember { PathMeasure() }
    val fullVPath = remember { Path() }
    val partialVPath = remember { Path() }
    val containerBrush = remember {
        Brush.linearGradient(colors = listOf(Color(0xFF132A45), Color(0xFF0A192D)))
    }
    val borderBrush = remember {
        Brush.linearGradient(colors = listOf(VynceMint.copy(alpha = 0.85f), VynceSky.copy(alpha = 0.78f)))
    }
    val vStrokeBrush = remember {
        Brush.linearGradient(colors = listOf(VynceMint, VynceSky))
    }
    val emblemShape = remember { RoundedCornerShape(30.dp) }

    Box(
        modifier = modifier
            .size(104.dp)
            .graphicsLayer {
                alpha = containerAlpha.value
                scaleX = containerScale.value
                scaleY = containerScale.value
                rotationZ = containerTilt.value
            }
            .clip(emblemShape)
            .background(containerBrush)
            .border(width = 1.6.dp, brush = borderBrush, shape = emblemShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(52.dp)) {
            val strokeW = 6.5.dp.toPx()
            fullVPath.reset()
            fullVPath.moveTo(size.width * 0.16f, size.height * 0.22f)
            fullVPath.lineTo(size.width * 0.50f, size.height * 0.82f)
            fullVPath.lineTo(size.width * 0.84f, size.height * 0.22f)

            partialVPath.reset()
            pathMeasure.setPath(fullVPath, false)
            pathMeasure.getSegment(
                startDistance = 0f,
                stopDistance = pathMeasure.length * vDrawProgress.value.coerceIn(0f, 1f),
                destination = partialVPath,
                startWithMoveTo = true
            )

            if (vDrawProgress.value > 0.01f) {
                drawPath(
                    path = partialVPath,
                    brush = vStrokeBrush,
                    style = Stroke(
                        width = strokeW,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            if (dotPop.value > 0.01f) {
                drawCircle(
                    color = VynceMint,
                    radius = 4.dp.toPx() * dotPop.value.coerceIn(0f, 1.15f),
                    center = Offset(size.width * 0.50f, size.height * 0.26f)
                )
            }
        }
    }
}

@Composable
fun VynceAvatarBadge(
    initials: String,
    avatarBitmap: ImageBitmap?,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    cornerRadius: Dp = 20.dp,
    fontSize: TextUnit = 20.sp,
    showCameraBadge: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val innerShape = remember(cornerRadius) {
        RoundedCornerShape((cornerRadius - 3.dp).coerceAtLeast(8.dp))
    }
    val frameBrush = remember {
        Brush.linearGradient(
            colors = listOf(
                VynceMint.copy(alpha = 0.80f),
                VynceSky.copy(alpha = 0.75f)
            )
        )
    }
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val primaryColor = MaterialTheme.colorScheme.primary
    val fillBrush = remember(primaryContainer, primaryColor) {
        Brush.linearGradient(colors = listOf(primaryContainer, primaryColor))
    }

    Box(
        modifier = modifier
            .size(size)
            .then(
                if (onClick != null) {
                    Modifier
                        .iosPressScale(interaction, 0.94f)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = onClick
                        )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .border(width = 1.6.dp, brush = frameBrush, shape = shape)
                .padding(3.dp)
                .clip(innerShape)
                .background(fillBrush),
            contentAlignment = Alignment.Center
        ) {
            if (avatarBitmap != null) {
                Image(
                    bitmap = avatarBitmap,
                    contentDescription = "Profile photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = fontSize,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        if (showCameraBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 3.dp, y = 3.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(VynceTheme.colors.accent)
                    .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = vynceIcon("photo_camera"),
                    contentDescription = "Pick profile photo",
                    tint = VynceTheme.colors.onAccent,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}
