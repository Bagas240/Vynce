package com.example.ui.components

import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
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

@Composable
fun rememberMotionAnimationsEnabled(): Boolean {
    val context = LocalContext.current.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    fun computeEnabled(): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isPowerSave = powerManager?.isPowerSaveMode == true
        val animatorsEnabled = ValueAnimator.areAnimatorsEnabled()
        return !isPowerSave && animatorsEnabled
    }

    var enabled by remember { mutableStateOf(computeEnabled()) }

    DisposableEffect(context, lifecycleOwner) {
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                enabled = computeEnabled()
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                enabled = computeEnabled()
            }
        }
        val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(receiver, filter)
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
    return enabled
}

// Ambient duotone backdrop; animation pauses outside RESUMED lifecycle state or Power Save / Reduced Motion.
@Composable
fun MotionGraphicBackdrop(
    modifier: Modifier = Modifier,
    isDark: Boolean = VynceTheme.colors.isDark,
    intense: Boolean = false
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val motionEnabled = rememberMotionAnimationsEnabled()
    val drift = remember { Animatable(0f) }

    LaunchedEffect(lifecycleOwner, motionEnabled) {
        if (!motionEnabled) return@LaunchedEffect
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
                    Color(0xFF1597FF),
                    Color(0xFF118DF2),
                    Color(0xFF1597FF)
                )
            )
        }
    } else {
        VynceTheme.backgroundBrush
    }

    val skyAlpha = if (intense) 0.18f else if (isDark) 0.05f else 0.11f
    val mintAlpha = if (intense) 0.12f else if (isDark) 0.03f else 0.09f

    val skyBlobBrush = remember(skyAlpha, isDark, intense) {
        Brush.radialGradient(
            colors = listOf(
                (if (intense) Color.White else if (isDark) Color(0xFF0E294B) else VynceSky).copy(alpha = skyAlpha),
                Color.Transparent
            )
        )
    }
    val mintBlobBrush = remember(mintAlpha, isDark, intense) {
        Brush.radialGradient(
            colors = listOf(
                (if (intense) Color(0xFF66C2FF) else if (isDark) Color(0xFF153B6B) else VynceMint).copy(alpha = mintAlpha),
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

// Animated emblem matching Vynce's #1597FF twin-wave app icon via PathMeasure stroke reveal.
@Composable
fun KineticVynceEmblem(
    modifier: Modifier = Modifier
) {
    val containerScale = remember { Animatable(0.68f) }
    val containerAlpha = remember { Animatable(0f) }
    val waveDrawProgress = remember { Animatable(0f) }
    val lowerWaveProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            containerAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
            )
        }
        launch {
            containerScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.66f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            delay(140)
            waveDrawProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(260)
            lowerWaveProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing)
            )
        }
    }

    val pathMeasure = remember { PathMeasure() }
    val upperWavePath = remember { Path() }
    val partialUpperPath = remember { Path() }
    val lowerWavePath = remember { Path() }
    val partialLowerPath = remember { Path() }
    val emblemShape = remember { RoundedCornerShape(30.dp) }

    Box(
        modifier = modifier
            .size(116.dp)
            .graphicsLayer {
                alpha = containerAlpha.value
                scaleX = containerScale.value
                scaleY = containerScale.value
            }
            .clip(emblemShape)
            .background(Color(0xFF1597FF))
            .border(width = 1.4.dp, color = Color.White.copy(alpha = 0.34f), shape = emblemShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(86.dp)) {
            val w = size.width
            val h = size.height
            val strokeW = (w * 0.072f).coerceAtLeast(4.dp.toPx())

            upperWavePath.reset()
            upperWavePath.moveTo(w * 0.08f, h * 0.47f)
            upperWavePath.cubicTo(
                w * 0.22f, h * 0.41f,
                w * 0.29f, h * 0.21f,
                w * 0.42f, h * 0.21f
            )
            upperWavePath.cubicTo(
                w * 0.55f, h * 0.21f,
                w * 0.59f, h * 0.50f,
                w * 0.71f, h * 0.50f
            )
            upperWavePath.cubicTo(
                w * 0.81f, h * 0.50f,
                w * 0.87f, h * 0.39f,
                w * 0.94f, h * 0.31f
            )

            lowerWavePath.reset()
            lowerWavePath.moveTo(w * 0.24f, h * 0.59f)
            lowerWavePath.cubicTo(
                w * 0.27f, h * 0.45f,
                w * 0.33f, h * 0.43f,
                w * 0.39f, h * 0.44f
            )
            lowerWavePath.cubicTo(
                w * 0.47f, h * 0.45f,
                w * 0.49f, h * 0.74f,
                w * 0.62f, h * 0.74f
            )
            lowerWavePath.cubicTo(
                w * 0.74f, h * 0.74f,
                w * 0.83f, h * 0.58f,
                w * 0.92f, h * 0.37f
            )

            partialUpperPath.reset()
            pathMeasure.setPath(upperWavePath, false)
            pathMeasure.getSegment(
                startDistance = 0f,
                stopDistance = pathMeasure.length * waveDrawProgress.value.coerceIn(0f, 1f),
                destination = partialUpperPath,
                startWithMoveTo = true
            )

            partialLowerPath.reset()
            pathMeasure.setPath(lowerWavePath, false)
            pathMeasure.getSegment(
                startDistance = 0f,
                stopDistance = pathMeasure.length * lowerWaveProgress.value.coerceIn(0f, 1f),
                destination = partialLowerPath,
                startWithMoveTo = true
            )

            val strokeStyle = Stroke(
                width = strokeW,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
            if (waveDrawProgress.value > 0.01f) {
                drawPath(path = partialUpperPath, color = Color.White, style = strokeStyle)
            }
            if (lowerWaveProgress.value > 0.01f) {
                drawPath(path = partialLowerPath, color = Color.White, style = strokeStyle)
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
    val isDarkTheme = VynceTheme.colors.isDark
    val accentColor = VynceTheme.colors.accent
    val frameBrush = remember(isDarkTheme, accentColor) {
        if (isDarkTheme) {
            Brush.linearGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.82f),
                    Color(0xFF3E6B22).copy(alpha = 0.85f)
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    VynceMint.copy(alpha = 0.80f),
                    VynceSky.copy(alpha = 0.75f)
                )
            )
        }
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
