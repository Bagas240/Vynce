package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.model.StreakArchetype
import com.example.model.StreakLevelMeta
import com.example.model.StreakTier
import com.example.ui.theme.VynceTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

fun streakLevelCode(meta: StreakLevelMeta): String =
    if (meta.level <= 0) "Lv0 · ${meta.title}"
    else "Lv${meta.level} / 30 · ${meta.title}"

fun streakStageCode(days: Int, tier: StreakTier): String {
    val meta = StreakLevelMeta.fromDays(days)
    return streakLevelCode(meta)
}

fun streakMoodStatus(days: Int, isToleranceFrozen: Boolean = false): String {
    val meta = StreakLevelMeta.fromDays(days)
    return when {
        isToleranceFrozen && days >= 2 -> "Terkunci (Toleransi 24j+)"
        days <= 0 -> "Telur siap menetas"
        meta.level <= 5 -> "Baru menyala · Lv${meta.level}"
        meta.level <= 12 -> "Semangat tempur · Lv${meta.level}"
        meta.level <= 19 -> "Aura tinggi · Lv${meta.level}"
        meta.level <= 25 -> "Bintang astral · Lv${meta.level}"
        else -> "Legenda abadi · Lv${meta.level}"
    }
}

fun streakMoodHeadline(days: Int): String {
    val meta = StreakLevelMeta.fromDays(days)
    return when {
        days <= 0 -> "Telur streak bergoyang..."
        days == 1 -> "Telur menetas! Lv1 Percik Awal!"
        else -> "${meta.title} (Lv${meta.level}) aktif $days hari!"
    }
}

fun streakMoodSubtitle(days: Int): String {
    val meta = StreakLevelMeta.fromDays(days)
    val nextMeta = StreakLevelMeta.LEVELS_30.firstOrNull { it.level == meta.level + 1 }
    return when {
        days <= 0 -> "Catat transaksi atau tabungan hari ini agar telur menetas ke Lv1."
        nextMeta != null -> {
            val remaining = (nextMeta.minDays - days).coerceAtLeast(1)
            "Keren! $remaining hari lagi menuju Lv${nextMeta.level} ${nextMeta.title}."
        }
        else -> "Semua 30 level streak terbuka! Disiplin finansialmu mencapai puncak."
    }
}

fun streakSpeechBubbleText(days: Int, isToleranceFrozen: Boolean = false, previewMeta: StreakLevelMeta? = null): String {
    if (previewMeta != null && previewMeta.level > 0) {
        return "Pratinjau Lv${previewMeta.level}: ${previewMeta.title} · Terbuka di ${previewMeta.minDays} hari beruntun."
    }
    val meta = StreakLevelMeta.fromDays(days)
    return when {
        isToleranceFrozen && days >= 2 ->
            "Sudah lewat 24 jam tanpa transaksi! Streak terkunci di $days hari (toleransi 2 hari). Catat transaksi sebelum 48 jam!"
        days <= 0 -> "Goyang-goyang! Catat 1 transaksi hari ini biar aku langsung menetas!"
        meta.level == 1 -> "Aku baru menetas di Lv1! Catat rutin setiap hari untuk naik hingga Lv30."
        meta.level in 2..9 -> "Sudah Lv${meta.level} (${meta.title})! Jaga transaksi tiap hari supaya evolusi terus naik."
        meta.level in 10..19 -> "Aura Lv${meta.level} menyala terang! Konsistensimu menuju puncak 30 level."
        meta.level in 20..29 -> "Luar biasa! Lv${meta.level} ${meta.title} menjaga keuanganmu tetap disiplin."
        else -> "Selamat! Lv30 ${meta.title} tercapai ($days hari tanpa putus)!"
    }
}

// Lv0: True 16x16 pixel Egg (gently wobbles left-right, never grows big/small)
private val SPRITE_EGG = arrayOf(
    "......KKKK......",
    "....KKMMMMKK....",
    "...KMCCCCCCMK...",
    "..KMCCCCCCCCMK..",
    "..KMMCCWCCCCMK..",
    ".KMMMMCCCCCCMMK.",
    ".KMMMSSMMCCCMMK.",
    ".KMMMMSMMCCCMMK.",
    ".KMMMMKMKMMGMBK.",
    ".KMMMKMMKMMGMBK.",
    ".KBBBBMMMMBBBBK.",
    "..KBBBBBBBBBBK..",
    "..KEKBBBBBBKEK..",
    "...KEEEEEEEEK...",
    "....KKKKKKKK....",
    "................"
)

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

private val SPRITE_FLARE = arrayOf(
    "..KK........KK..",
    ".KMMK......KMMK.",
    ".KMBMK....KMBMK.",
    "..KBMKKKKKKMBK..",
    "..KBBMMMMMMBBK..",
    "..KBMCCCCCCMBK..",
    "..KBLWCCCCWLBK..",
    "..KBPCCCCCCPBK..",
    "...KBBMMMMBBK...",
    "..KKSSMMMMSSKK..",
    "..KBBMMMMMMBBK..",
    "...KBBMMMMBBK...",
    "....KBBBBBBK....",
    "....KBBKKBBK....",
    ".....KK..KK.....",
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

private val SPRITE_TORCH = arrayOf(
    "....KK....KK....",
    "...KSSK..KSSK...",
    "...KBMBKKBMBK...",
    "..KBBMMMMMMBBK..",
    "..KBBCCCCCCBBK..",
    "..KBLWCCCCWLBK..",
    "..KBPCCCCCCPBK..",
    "..KKGGGGGGGGKK..",
    ".KGGCCCCCCCCGGK.",
    ".KMMBBMMMMBBMMK.",
    "..KKBMMMMMMBKK..",
    "...KBBCCCCBBK...",
    "...KBBBBBBBBK...",
    "....KBBKKBBK....",
    "....KK....KK....",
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

private val SPRITE_INFERNO = arrayOf(
    "......KKKK......",
    ".....KMMMMK.....",
    "....KBMCCMBK....",
    ".KK.KBBMMBBK.KK.",
    "KMMKKBCCCCBKKMMK",
    "KBMMBCCCCCCBMMBK",
    "KBBMBLWCCWLBMBBK",
    ".KBBMPCCCCPMBBK.",
    "..KKBBCCCCBBKK..",
    "...KBBMMMMBBK...",
    "..KSBBMMMMBBSK..",
    "...KBBMMMMBBK...",
    "....KBBBBBBK....",
    "...KKBBKKBBKK...",
    "....KK....KK....",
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

private val SPRITE_AURORA = arrayOf(
    "....KKKKKKKK....",
    "...KGGGGGGGGK...",
    "....KKKKKKKK....",
    ".....KMMMMK.....",
    "....KBMCCMBK....",
    "...KBBCCCCBBK...",
    "...KBLWCCWLBK...",
    "...KBPCCCCPBK...",
    "..KSSCCCCCCSSK..",
    "..KMBBMMMMBBMK..",
    "..KSSMMMMMMSSK..",
    "...KKBMMMMBKK...",
    "....KBBCCBBK....",
    "....KBBKKBBK....",
    ".....KK..KK.....",
    "................"
)

private val SPRITE_NOVA = arrayOf(
    ".......KK.......",
    "......KGGK......",
    "....KKGGGGKK....",
    "...KMBMMMMBMK...",
    "..KBBCCCCCCBBK..",
    "..KBLWCCCCWLBK..",
    "..KBBCCCCCCBBK..",
    ".KKGGBBMMBBGGKK.",
    "KSSBBCCCCCCBBSSK",
    "KSSBBMMMMMMBBSSK",
    "KSSKBBMMMMBBKSSK",
    ".KK.KBBCCBBK.KK.",
    "....KBBBBBBK....",
    "....KBBKKBBK....",
    "....KKK..KKK....",
    "................"
)

private val SPRITE_SOLARIS = arrayOf(
    "..KK...KK...KK..",
    "..KGK.KGGK.KGK..",
    "..KGGGGGGGGGGK..",
    ".KKMMBMMMMBMMKK.",
    "KGGKBCCCCCCBKGGK",
    "KGMKBLWCCWLBKMGK",
    "KBBKBPCCCCPBKBBK",
    ".KKGGCCCCCCGGKK.",
    ".KSSCCCCCCCCSSK.",
    ".KMSSMMMMMMSSMK.",
    "..KKBBCCCCBBKK..",
    "...KBBBBBBBBK...",
    "...KBBMMMMBBK...",
    "...KKBBKKBBKK...",
    "....KKK..KKK....",
    "................"
)

// Lv20-22: Cosmic twin-crystal guardian
private val SPRITE_CELESTIAL = arrayOf(
    ".K....KKKK....K.",
    "KSK..KGGGGK..KSK",
    ".KK.KMBMMBMK.KK.",
    "...KBBCCCCBBK...",
    "..KBMCCCCCCMBK..",
    "..KBLWCCCCWLBK..",
    ".KKSBCCCCCCBSKK.",
    "KSSGGBCCCCBGGSSK",
    "KMMGGBMMMMBGGMMK",
    ".KK.KBBMMBBK.KK.",
    "...KSBCCCCBSK...",
    "...KBBMMMMBBK...",
    "....KBBBBBBK....",
    "...KKBBKKBBKK...",
    "....KK....KK....",
    "................"
)

// Lv23-25: Winged Astral seraph with third-eye gem
private val SPRITE_ASTRAL = arrayOf(
    "......KKKK......",
    ".....KGGGGK.....",
    "KK..KMMSSMMK..KK",
    "KSKKBBCCCCBBKKSK",
    "KMMKBCCCCCCBKMMK",
    "KBMKBLWCCWLBKMBK",
    ".KKKBPCCCCPBKKK.",
    "..KSSGCCCCGSSK..",
    ".KSSMMGGGGMMSSK.",
    "..KKBBCCCCBBKK..",
    "...KBBMMMMBBK...",
    "...KSBBMMBBSK...",
    "....KBBBBBBK....",
    "...KKBBKKBBKK...",
    "....KKK..KKK....",
    "................"
)

// Lv26-30: Sovereign Eterna deity with radiant halo & twin wings
private val SPRITE_ETERNA = arrayOf(
    "..K.KKKKKKKK.K..",
    ".KGKGGGGGGGGKGK.",
    ".KKMMMBBBBMMMKK.",
    "KSSKBCCCCCCBKSSK",
    "KGMKBLWCCWLBKMGK",
    "KBMKBPCCCCPBKMBK",
    "KBBKGGGGGGGGKBBK",
    ".KKSSCCCCCCSSKK.",
    ".KMSSGGGGGGSSMK.",
    "..KKBBCCCCBBKK..",
    "...KBBMMMMBBK...",
    "..KSBBBMMBBBSK..",
    "...KKBBBBBBKK...",
    "...KKBBKKBBKK...",
    "....KKK..KKK....",
    "................"
)

private fun spriteForArchetype(archetype: StreakArchetype): Array<String> = when (archetype) {
    StreakArchetype.EGG -> SPRITE_EGG
    StreakArchetype.EMBER -> SPRITE_EMBER_AWAKE
    StreakArchetype.FLARE -> SPRITE_FLARE
    StreakArchetype.BLAZE -> SPRITE_BLAZE
    StreakArchetype.TORCH -> SPRITE_TORCH
    StreakArchetype.KNIGHT -> SPRITE_KNIGHT
    StreakArchetype.INFERNO -> SPRITE_INFERNO
    StreakArchetype.KING -> SPRITE_KING
    StreakArchetype.AURORA -> SPRITE_AURORA
    StreakArchetype.NOVA -> SPRITE_NOVA
    StreakArchetype.SOLARIS -> SPRITE_SOLARIS
    StreakArchetype.CELESTIAL -> SPRITE_CELESTIAL
    StreakArchetype.ASTRAL -> SPRITE_ASTRAL
    StreakArchetype.ETERNA -> SPRITE_ETERNA
}

@Composable
fun StreakFlameCharacter(
    days: Int,
    tier: StreakTier,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    animate: Boolean = !compact,
    silhouette: Boolean = false,
    levelOverride: Int? = null
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val motionEnabled = rememberMotionAnimationsEnabled()
    val effectiveAnimate = animate && motionEnabled
    val meta = remember(days, levelOverride) {
        when {
            levelOverride != null -> StreakLevelMeta.fromLevel(levelOverride)
            else -> StreakLevelMeta.fromDays(days)
        }
    }
    val isEgg = meta.archetype == StreakArchetype.EGG && !silhouette

    val phase = remember { Animatable(0f) }
    val blink = remember { Animatable(1f) }
    val bouncePop = remember(meta.level, isEgg) {
        Animatable(if (!isEgg && meta.level > 0 && effectiveAnimate) 0.88f else 1f)
    }

    LaunchedEffect(meta.level, isEgg, effectiveAnimate) {
        if (!isEgg && meta.level > 0 && effectiveAnimate) {
            bouncePop.snapTo(0.88f)
            bouncePop.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMediumLow)
            )
        } else {
            bouncePop.snapTo(1f)
        }
    }

    LaunchedEffect(lifecycleOwner, effectiveAnimate, silhouette, isEgg) {
        if (!effectiveAnimate || silhouette) return@LaunchedEffect
        val twoPi = (2.0 * PI).toFloat()
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            launch {
                val cycleMs = if (isEgg) 1800 else 2400
                while (true) {
                    phase.animateTo(
                        targetValue = twoPi,
                        animationSpec = tween(durationMillis = cycleMs, easing = LinearEasing)
                    )
                    phase.snapTo(0f)
                }
            }
            if (!isEgg) {
                launch {
                    while (true) {
                        delay(3000)
                        blink.animateTo(0f, animationSpec = tween(75))
                        delay(65)
                        blink.animateTo(1f, animationSpec = tween(105))
                    }
                }
            }
        }
    }

    val sprite = spriteForArchetype(
        if (silhouette && meta.archetype == StreakArchetype.EGG) StreakArchetype.EMBER else meta.archetype
    )

    val flameDark = if (silhouette) Color(0xFF3E444D) else Color(meta.darkHex)
    val flameMain = if (silhouette) Color(0xFF4D545F) else Color(meta.mainHex)
    val flameCore = if (silhouette) Color(0xFF575F6B) else Color(meta.coreHex)
    val sparkColor = if (silhouette) Color(0xFF474E59) else Color(meta.sparkHex)
    val crownColor = if (silhouette) Color(0xFF575F6B) else Color(meta.crownHex)

    val outlineInk = if (silhouette) Color(0xFF343942) else Color(0xFF0B0E14)
    val shellDark = if (silhouette) Color(0xFF444A54) else Color(0xFF282D37)
    val blushColor = if (silhouette) Color(0xFF4D545F) else Color(0xFFFB7185)
    val eyeInk = if (silhouette) Color(0xFF3E444D) else Color(0xFF0A0D12)
    val glintInk = if (silhouette) Color(0xFF4D545F) else Color.White
    val bottomPivot = remember { TransformOrigin(0.5f, 0.88f) }

    Canvas(
        modifier = modifier.graphicsLayer {
            val p = phase.value
            if (isEgg) {
                // Egg rocks left and right around bottom nest pivot — NO big-small scaling!
                transformOrigin = bottomPivot
                scaleX = 1f
                scaleY = 1f
                translationY = 0f
                rotationZ = if (effectiveAnimate) {
                    (sin(p * 2f) * 8.5f + sin(p * 4f) * 2.2f)
                } else {
                    0f
                }
            } else {
                val wave = sin(p)
                val breath = if (effectiveAnimate && !silhouette) wave else 0f
                scaleX = bouncePop.value * (1f + 0.022f * breath)
                scaleY = bouncePop.value * (1f - 0.014f * breath)
                translationY = if (effectiveAnimate && !silhouette) -wave * (size.height * 0.042f) else 0f
                rotationZ = if (effectiveAnimate && !silhouette) cos(p) * 2.4f else 0f
            }
        }
    ) {
        val p = phase.value
        val grid = 16
        val pixelW = size.width / grid
        val pixelH = size.height / grid
        val blinkClosed = effectiveAnimate && !isEgg && !silhouette && blink.value < 0.35f

        // Background aura ring for higher levels (Lv6+) when not compact
        if (effectiveAnimate && !isEgg && !silhouette && !compact && meta.level >= 6) {
            val haloAlpha = (0.14f + 0.08f * sin(p * 2f)).coerceIn(0.06f, 0.28f)
            val ringStroke = if (meta.level >= 20) 2.2.dp.toPx() else 1.5.dp.toPx()
            drawCircle(
                color = sparkColor.copy(alpha = haloAlpha),
                radius = size.minDimension * 0.46f,
                style = Stroke(width = ringStroke)
            )
            if (meta.level >= 20) {
                drawCircle(
                    color = crownColor.copy(alpha = haloAlpha * 0.85f),
                    radius = size.minDimension * (0.50f + 0.025f * sin(p * 2f)),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }

        for (y in 0 until grid) {
            val row = sprite[y]
            for (x in 0 until grid) {
                val ch = row[x]
                if (ch == '.') continue
                val color = when {
                    blinkClosed && (ch == 'W' || ch == 'L') -> eyeInk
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

        // Level-scaled animated pixel sparks / orbiting stars (disabled on egg, compact, or silhouette)
        if (effectiveAnimate && !isEgg && !silhouette && !compact) {
            val sparkSize = pixelW * 0.9f
            val lift1 = sin(p * 2f)
            val lift2 = cos(p * 2f)
            drawRect(
                color = sparkColor.copy(alpha = 0.82f),
                topLeft = Offset(size.width * 0.10f, size.height * (0.22f - 0.05f * lift1)),
                size = Size(sparkSize, sparkSize)
            )
            drawRect(
                color = crownColor.copy(alpha = 0.78f),
                topLeft = Offset(size.width * 0.84f, size.height * (0.26f + 0.05f * lift2)),
                size = Size(sparkSize * 0.88f, sparkSize * 0.88f)
            )

            if (meta.level >= 10) {
                val orbitR = size.minDimension * 0.44f
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val ox1 = cx + cos(p) * orbitR
                val oy1 = cy + sin(p) * orbitR * 0.62f
                drawRect(
                    color = crownColor.copy(alpha = 0.85f),
                    topLeft = Offset(ox1 - sparkSize * 0.45f, oy1 - sparkSize * 0.45f),
                    size = Size(sparkSize * 0.9f, sparkSize * 0.9f)
                )
            }

            if (meta.level >= 20) {
                val orbitR = size.minDimension * 0.45f
                val cx = size.width * 0.5f
                val cy = size.height * 0.48f
                val ox2 = cx + cos(p + PI.toFloat()) * orbitR
                val oy2 = cy + sin(p + PI.toFloat()) * orbitR * 0.62f
                drawRect(
                    color = sparkColor.copy(alpha = 0.9f),
                    topLeft = Offset(ox2 - sparkSize * 0.5f, oy2 - sparkSize * 0.5f),
                    size = Size(sparkSize, sparkSize)
                )
            }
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
                                text = "Lihat level streak",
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
