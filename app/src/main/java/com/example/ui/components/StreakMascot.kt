package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.model.StreakTier
import com.example.ui.theme.VynceTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.sin

fun streakStageCode(days: Int, tier: StreakTier): String = when {
    days <= 0 -> "Lv0 · Percik Tidur"
    tier == StreakTier.EMBER -> "Lv${days.coerceIn(1, 3)} · Percik Baru"
    tier == StreakTier.BLAZE -> "Lv${(days + 1).coerceIn(4, 6)} · Api Muda"
    tier == StreakTier.PLASMA -> "Lv${((days - 7) / 2 + 7).coerceIn(7, 9)} · Ksatria Api"
    else -> "Lv10 · Raja Api"
}

fun streakMoodStatus(days: Int): String = when {
    days <= 0 -> "Menunggu catatan"
    days in 1..2 -> "Baru menyala"
    days in 3..6 -> "Semangat membara"
    days in 7..13 -> "Fokus penuh"
    days in 14..29 -> "Disiplin Sultan"
    else -> "Legenda Abadi"
}

fun streakMoodHeadline(days: Int): String = when {
    days <= 0 -> "Lagi ngantuk nih..."
    days in 1..2 -> "Percik apimu mulai menyala!"
    days in 3..6 -> "Yey, selamat! Sudah $days hari!"
    days in 7..13 -> "Ksatria Api aktif $days hari!"
    days in 14..29 -> "Raja Api menyala $days hari!"
    else -> "Legenda Api Abadi $days hari!"
}

fun streakMoodSubtitle(days: Int): String = when {
    days <= 0 -> "Catat transaksi atau tabungan hari ini agar apimu bangun."
    days in 1..2 -> "Bagus! Pertahankan catatan harianmu untuk menetas ke Api Muda."
    days in 3..6 -> "Mantap! Apimu tumbuh makin ceria menuju tahap Ksatria Api di hari ke-7."
    days in 7..13 -> "Konsisten banget! Tinggal sedikit lagi menuju mahkota Raja Api."
    days in 14..29 -> "Luar biasa! Kamu sudah membangun kebiasaan finansial tingkat raja."
    else -> "Terus menyala dengan energi biru murni tanpa putus!"
}

fun streakSpeechBubbleText(days: Int): String = when {
    days <= 0 -> "Catat transaksimu hari ini yuk, biar apiku langsung menyala!"
    days in 1..2 -> "Aku baru menetas nih! Catat aktivitas rutin biar aku cepat tumbuh."
    days in 3..6 -> "Yey! Sudah $days hari beruntun, semangatku lagi membara banget!"
    days in 7..13 -> "Mode Ksatria aktif! Dompetmu terpantau makin rapi dan terkendali."
    days in 14..29 -> "Mahkota Raja Api menyala! Disiplin keuanganmu patut diacungi jempol."
    else -> "Sudah $days hari tanpa putus! Energi api biru kita tak tergoyahkan."
}

private val SPRITE_EMBER_AWAKE = arrayOf(
    ".......KK.......",
    "......KMMK......",
    ".....KMMMMK.....",
    "....KBMCCMBK....",
    "...KBBMMMMBBK...",
    "...KBLWMMWLBK...",
    "..KBBPLMMPLBBK..",
    "..KKSKSSSKSSKK..",
    "..KEEEEEEEEEEK..",
    "..KEESEEEEESEK..",
    "...KEEEEEEEEK...",
    "...KEESEEESEK...",
    "....KEEEEEEK....",
    ".....KEEEEK.....",
    "......KKKK......",
    "................"
)

private val SPRITE_EMBER_SLEEP = arrayOf(
    ".......KK.......",
    "......KBBK......",
    ".....KBBBBK.....",
    "....KBBMMBBK....",
    "...KBBMMMMBBK...",
    "...KBBLLLLBBK...",
    "..KBBMMMMMMBBK..",
    "..KKSKSSSKSSKK..",
    "..KEEEEEEEEEEK..",
    "..KEESEEEEESEK..",
    "...KEEEEEEEEK...",
    "...KEESEEESEK...",
    "....KEEEEEEK....",
    ".....KEEEEK.....",
    "......KKKK......",
    "................"
)

private val SPRITE_BLAZE = arrayOf(
    ".......KK.......",
    "......KMMK......",
    "....KKMMMMKK....",
    "...KMBMMMMBMK...",
    "..KBBMMMMMMBBK..",
    "..KBBCCCCCCBBK..",
    "..KBLWCCCCWLBK..",
    "..KBPCCCCCCPBK..",
    "..KBBCKKKKCBBK..",
    ".KKBBCMMMMCBBKK.",
    ".KMBBMMMMMMBBMK.",
    "..KKBMMMMMMBKK..",
    "....KBBBBBBK....",
    "....KBBKKBBK....",
    ".....KK..KK.....",
    "................"
)

private val SPRITE_KNIGHT = arrayOf(
    "....KK....KK....",
    "...KMMK..KMMK...",
    "...KMBKKKKBMK...",
    "..KBBMMMMMMBBK..",
    "..KBSSSSSSSSBK..",
    "..KBLWCCCCWLBK..",
    "..KBBCCCCCCBBK..",
    "..KBBCKKKKCBBK..",
    ".KKBSSSSSSSSBKK.",
    ".KMSSSSSSSSSSMK.",
    "..KKBMMMMMMBKK..",
    "...KBBMMMMBBK...",
    "...KBBBBBBBBK...",
    "....KBBKKBBK....",
    "....KKK..KKK....",
    "................"
)

private val SPRITE_KING = arrayOf(
    "...K...KK...K...",
    "...KG.KGGK.GK...",
    "...KGGGGGGGGK...",
    "..KKMBMMMMBMKK..",
    ".KMMBMMMMMMBMMK.",
    "..KBBCCCCCCBBK..",
    "..KBLWCCCCWLBK..",
    "..KBPCCCCCCPBK..",
    ".KKGGCCCCCCGGKK.",
    ".KMGGGGGGGGGGMK.",
    "..KKBBMMMMBBKK..",
    "...KBBBBBBBBK...",
    "...KBBMMMMBBK...",
    "....KBBKKBBK....",
    "....KKK..KKK....",
    "................"
)

@Composable
fun StreakFlameCharacter(
    days: Int,
    tier: StreakTier,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    animate: Boolean = !compact,
    silhouette: Boolean = false
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val bobPhase = remember { Animatable(0f) }
    val blink = remember { Animatable(1f) }
    val bouncePop = remember(days) { Animatable(if (days > 0 && animate) 0.86f else 1f) }

    LaunchedEffect(days, animate) {
        if (days > 0 && animate) {
            bouncePop.snapTo(0.86f)
            bouncePop.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    LaunchedEffect(lifecycleOwner, animate, silhouette) {
        if (!animate || silhouette) return@LaunchedEffect
        val twoPi = (2.0 * PI).toFloat()
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            launch {
                while (true) {
                    bobPhase.animateTo(
                        targetValue = twoPi,
                        animationSpec = tween(durationMillis = 2100, easing = FastOutSlowInEasing)
                    )
                    bobPhase.snapTo(0f)
                }
            }
            launch {
                while (true) {
                    delay(3100)
                    blink.animateTo(0f, animationSpec = tween(80))
                    delay(70)
                    blink.animateTo(1f, animationSpec = tween(110))
                }
            }
        }
    }

    val isSleeping = days <= 0 && !silhouette
    val sprite = when {
        isSleeping -> SPRITE_EMBER_SLEEP
        tier == StreakTier.EMBER -> SPRITE_EMBER_AWAKE
        tier == StreakTier.BLAZE -> SPRITE_BLAZE
        tier == StreakTier.PLASMA -> SPRITE_KNIGHT
        else -> SPRITE_KING
    }

    // Flame palette anchored to Vynce blue & ember warmth
    val (flameDark, flameMain, flameCore, sparkColor, crownColor) = when {
        silhouette -> listOf(
            Color(0xFF474D58),
            Color(0xFF565D6A),
            Color(0xFF565D6A),
            Color(0xFF474D58),
            Color(0xFF565D6A)
        )
        isSleeping -> listOf(
            Color(0xFF475569),
            Color(0xFF64748B),
            Color(0xFF94A3B8),
            Color(0xFF5FA8FF),
            Color(0xFF5FA8FF)
        )
        tier == StreakTier.EMBER -> listOf(
            Color(0xFF1D4ED8),
            Color(0xFF5FA8FF),
            Color(0xFFE0F2FE),
            Color(0xFF60A5FA),
            Color(0xFFFACC15)
        )
        tier == StreakTier.BLAZE -> listOf(
            Color(0xFFDC2626),
            Color(0xFFFB923C),
            Color(0xFFFEF3C7),
            Color(0xFF60A5FA),
            Color(0xFFFACC15)
        )
        tier == StreakTier.PLASMA -> listOf(
            Color(0xFF1E40AF),
            Color(0xFF38BDF8),
            Color(0xFFE0F2FE),
            Color(0xFF7DD3FC),
            Color(0xFF38BDF8)
        )
        tier == StreakTier.OBSIDIAN -> listOf(
            Color(0xFF1E293B),
            Color(0xFF3B82F6),
            Color(0xFFDBEAFE),
            Color(0xFF60A5FA),
            Color(0xFFFACC15)
        )
        else -> listOf(
            Color(0xFF38BDF8),
            Color(0xFFBAE6FD),
            Color(0xFFFFFFFF),
            Color(0xFF7DD3FC),
            Color(0xFFFDE047)
        )
    }

    val outlineInk = if (silhouette) Color(0xFF3D424C) else Color(0xFF0B0E14)
    val shellDark = if (silhouette) Color(0xFF4A505B) else Color(0xFF282D37)
    val blushColor = if (silhouette) Color(0xFF565D6A) else Color(0xFFFB7185)
    val eyeInk = if (silhouette) Color(0xFF474D58) else Color(0xFF0A0D12)
    val glintInk = if (silhouette) Color(0xFF565D6A) else Color.White

    Canvas(
        modifier = modifier.graphicsLayer {
            val wave = sin(bobPhase.value)
            val s = bouncePop.value * if (animate && !silhouette) (1f + 0.025f * wave) else 1f
            scaleX = s
            scaleY = s
            translationY = if (animate && !silhouette) -wave * (size.height * 0.03f) else 0f
        }
    ) {
        val grid = 16
        val pixelW = size.width / grid
        val pixelH = size.height / grid
        val blinkClosed = animate && !isSleeping && !silhouette && blink.value < 0.35f

        for (y in 0 until grid) {
            val row = sprite[y]
            for (x in 0 until grid) {
                val ch = row[x]
                if (ch == '.') continue
                val color = when {
                    blinkClosed && (ch == 'W' || ch == 'L') -> eyeInk
                    blinkClosed && y == 4 && (row == SPRITE_EMBER_AWAKE[4]) -> flameMain
                    ch == 'K' -> outlineInk
                    ch == 'B' -> flameDark
                    ch == 'M' -> flameMain
                    ch == 'C' -> flameCore
                    ch == 'E' -> shellDark
                    ch == 'S' -> sparkColor
                    ch == 'G' -> crownColor
                    ch == 'P' -> blushColor
                    ch == 'L' -> eyeInk
                    ch == 'W' -> glintInk
                    else -> Color.Transparent
                }
                if (color != Color.Transparent) {
                    drawRect(
                        color = color,
                        topLeft = Offset(x * pixelW, y * pixelH),
                        size = Size(ceil(pixelW + 0.5f), ceil(pixelH + 0.5f))
                    )
                }
            }
        }

        // Subtle floating pixel ember spark when active
        if (animate && !isSleeping && !silhouette && !compact) {
            val sparkPhase = sin(bobPhase.value * 1.5f)
            val sparkSize = pixelW * 0.9f
            drawRect(
                color = sparkColor.copy(alpha = 0.78f),
                topLeft = Offset(size.width * 0.12f, size.height * (0.20f - 0.04f * sparkPhase)),
                size = Size(sparkSize, sparkSize)
            )
            drawRect(
                color = crownColor.copy(alpha = 0.72f),
                topLeft = Offset(size.width * 0.84f, size.height * (0.26f + 0.04f * sparkPhase)),
                size = Size(sparkSize * 0.85f, sparkSize * 0.85f)
            )
        }
    }
}

@Composable
fun StreakCelebrationPopup(
    celebrationDays: Int?,
    onDismiss: () -> Unit,
    onOpenStreakModal: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = celebrationDays != null,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow)
        ) + fadeIn(tween(200)),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(220)
        ) + fadeOut(tween(180)),
        modifier = modifier
    ) {
        val days = celebrationDays ?: 1
        val tier = StreakTier.fromDays(days)

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .testTag("streak_celebration_popup"),
            shape = RoundedCornerShape(24.dp),
            color = VynceTheme.colors.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(VynceTheme.colors.surfaceContainerLow),
                        contentAlignment = Alignment.Center
                    ) {
                        StreakFlameCharacter(
                            days = days,
                            tier = tier,
                            modifier = Modifier.size(46.dp),
                            animate = true
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = streakMoodHeadline(days),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = streakMoodSubtitle(days),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = vynceIcon("close"),
                            contentDescription = "Tutup perayaan streak",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = {
                            onDismiss()
                            onOpenStreakModal()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("streak_celebration_view_button"),
                        shape = CircleShape,
                        color = VynceTheme.colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Lihat level api",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Surface(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("streak_celebration_ok_button"),
                        shape = CircleShape,
                        color = VynceTheme.colors.accent,
                        contentColor = VynceTheme.colors.onAccent
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Mantap!",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }
        }
    }
}
