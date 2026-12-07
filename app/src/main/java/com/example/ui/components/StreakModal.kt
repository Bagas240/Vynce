package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.VynceRepository
import com.example.model.StreakTier
import com.example.ui.theme.VynceTheme

private data class FlameStageMeta(
    val id: String,
    val tier: StreakTier,
    val title: String,
    val levelTag: String,
    val minDays: Int
)

private val FLAME_EVOLUTION_STAGES = listOf(
    FlameStageMeta("ember", StreakTier.EMBER, "Percik", "Lv1", 1),
    FlameStageMeta("flare", StreakTier.FLARE, "Kilat", "Lv2", 2),
    FlameStageMeta("blaze", StreakTier.BLAZE, "Blaze", "Lv3", 3),
    FlameStageMeta("torch", StreakTier.TORCH, "Obor", "Lv4", 5),
    FlameStageMeta("plasma", StreakTier.PLASMA, "Ksatria", "Lv5", 7),
    FlameStageMeta("inferno", StreakTier.INFERNO, "Inferno", "Lv6", 10),
    FlameStageMeta("obsidian", StreakTier.OBSIDIAN, "Raja", "Lv7", 14),
    FlameStageMeta("aurora", StreakTier.AURORA, "Aurora", "Lv8", 21),
    FlameStageMeta("nova", StreakTier.NOVA, "Nova", "Lv9", 30),
    FlameStageMeta("solaris", StreakTier.SOLARIS, "Solaris", "Lv10", 45)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreakModal(
    open: Boolean,
    streakDays: Int,
    lastActiveDate: String = "",
    lastStreakTxAtMillis: Long = 0L,
    onDismiss: () -> Unit
) {
    if (!open) return
    val checkResult = VynceRepository.evaluateStreakOnCheck(
        streakDays = streakDays,
        lastActiveDate = lastActiveDate,
        lastStreakTxAtMillis = lastStreakTxAtMillis
    )
    val effectiveDays = checkResult.streakDays
    val isToleranceFrozen = checkResult.status == VynceRepository.StreakEvaluationStatus.TOLERANCE_FROZEN
    val currentTier = StreakTier.fromDays(effectiveDays)
    val currentStageIndex = FLAME_EVOLUTION_STAGES.indexOfLast { effectiveDays >= it.minDays }
    val nextStageIdx = FLAME_EVOLUTION_STAGES.indexOfFirst { it.minDays > effectiveDays }
    val nextStage = FLAME_EVOLUTION_STAGES.getOrNull(nextStageIdx)
    val nextProgress = if (nextStage == null) {
        1f
    } else {
        val prevMin = if (nextStageIdx > 0) FLAME_EVOLUTION_STAGES[nextStageIdx - 1].minDays else 0
        val span = (nextStage.minDays - prevMin).coerceAtLeast(1)
        ((effectiveDays - prevMin).toFloat() / span.toFloat()).coerceIn(0.08f, 1f)
    }
    val isDark = VynceTheme.colors.isDark

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Top bar matching crisp mascot view header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(VynceTheme.colors.surfaceContainerLow)
                            .testTag("streak_modal_close")
                    ) {
                        Icon(
                            imageVector = vynceIcon("close"),
                            contentDescription = "Tutup streak",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "Streak",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Hero streak number + HARI STREAK pill
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = effectiveDays.toString(),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 52.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = VynceTheme.colors.accent
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = VynceTheme.colors.accent,
                    contentColor = VynceTheme.colors.onAccent
                ) {
                    Text(
                        text = if (isToleranceFrozen) "STREAK TERKUNCI" else "HARI STREAK",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        ),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Structured info rows inspired by screenshot #3
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StreakMetaRow(
                    label = "Tahap",
                    value = streakStageCode(effectiveDays, currentTier)
                )
                StreakMetaRow(
                    label = "Kondisi",
                    value = streakMoodStatus(effectiveDays, isToleranceFrozen = isToleranceFrozen)
                )
                StreakMetaRow(
                    label = "Target",
                    value = if (nextStage != null) {
                        "${(nextStage.minDays - effectiveDays).coerceAtLeast(1)} hari menuju ${nextStage.title}"
                    } else {
                        "Semua tahap terbuka"
                    }
                )
            }

            // Pixel-grid stage backdrop + speech bubble + animated pixel flame mascot
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(258.dp),
                contentAlignment = Alignment.Center
            ) {
                val pixelBlockColor = if (isDark) {
                    Color.White.copy(alpha = 0.04f)
                } else {
                    VynceTheme.colors.accent.copy(alpha = 0.12f)
                }
                Canvas(modifier = Modifier.matchParentSize()) {
                    val block = 26.dp.toPx()
                    val blocks = listOf(
                        Offset(size.width * 0.14f, size.height * 0.44f),
                        Offset(size.width * 0.28f, size.height * 0.30f),
                        Offset(size.width * 0.72f, size.height * 0.34f),
                        Offset(size.width * 0.86f, size.height * 0.56f),
                        Offset(size.width * 0.18f, size.height * 0.72f)
                    )
                    blocks.forEach { topLeft ->
                        drawRect(
                            color = pixelBlockColor,
                            topLeft = topLeft,
                            size = Size(block, block)
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Speech bubble pointing toward the flame character
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDark) Color(0xFFF3F5F8) else MaterialTheme.colorScheme.inverseSurface,
                            contentColor = if (isDark) Color(0xFF14161A) else MaterialTheme.colorScheme.inverseOnSurface,
                            shadowElevation = 2.dp
                        ) {
                            Text(
                                text = streakSpeechBubbleText(effectiveDays, isToleranceFrozen = isToleranceFrozen),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                        val tailColor = if (isDark) Color(0xFFF3F5F8) else MaterialTheme.colorScheme.inverseSurface
                        Canvas(modifier = Modifier.size(width = 16.dp, height = 8.dp)) {
                            val tail = Path().apply {
                                moveTo(0f, 0f)
                                lineTo(size.width, 0f)
                                lineTo(size.width * 0.65f, size.height)
                                close()
                            }
                            drawPath(tail, color = tailColor)
                        }
                    }

                    StreakFlameCharacter(
                        days = effectiveDays,
                        tier = currentTier,
                        modifier = Modifier.size(134.dp),
                        animate = true
                    )
                }
            }

            // Bottom 10-character evolution track (two balanced rows of 5)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = VynceTheme.colors.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    val stageRows = FLAME_EVOLUTION_STAGES.chunked(5)
                    stageRows.forEachIndexed { rowIdx, rowStages ->
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp)
                                    .offset(y = 22.dp)
                                    .height(2.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                rowStages.forEachIndexed { colIdx, stage ->
                                    val globalIdx = rowIdx * 5 + colIdx
                                    val unlocked = effectiveDays >= stage.minDays
                                    val isCurrent = globalIdx == currentStageIndex
                                    val tierTag = "streak_tier_${stage.id}"
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag(tierTag),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (unlocked) VynceTheme.colors.surfaceContainer
                                                    else VynceTheme.colors.surfaceContainerHigh.copy(alpha = 0.6f)
                                                )
                                                .then(
                                                    if (isCurrent) {
                                                        Modifier.border(
                                                            width = 2.dp,
                                                            color = VynceTheme.colors.accent,
                                                            shape = CircleShape
                                                        )
                                                    } else {
                                                        Modifier
                                                    }
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            StreakFlameCharacter(
                                                days = stage.minDays,
                                                tier = stage.tier,
                                                modifier = Modifier.size(30.dp),
                                                compact = true,
                                                animate = false,
                                                silhouette = !unlocked
                                            )
                                        }

                                        Text(
                                            text = stage.title,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (unlocked) MaterialTheme.colorScheme.onSurface
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = stage.levelTag,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (nextStage != null) {
                                "${(nextStage.minDays - effectiveDays).coerceAtLeast(1)} hari menuju ${nextStage.title} (${nextStage.levelTag})"
                            } else {
                                "Semua 10 karakter streak terbuka · $effectiveDays hari"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(VynceTheme.colors.surfaceContainerHigh)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(nextProgress)
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(VynceTheme.colors.accent)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakMetaRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(86.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
