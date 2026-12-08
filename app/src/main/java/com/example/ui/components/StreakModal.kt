package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.VynceRepository
import com.example.model.StreakLevelMeta
import com.example.model.StreakTier
import com.example.ui.theme.VynceTheme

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
    val currentMeta = remember(effectiveDays) { StreakLevelMeta.fromDays(effectiveDays) }
    var previewLevel by remember(open) { mutableStateOf<Int?>(null) }
    val previewMeta = remember(previewLevel) {
        previewLevel?.let { StreakLevelMeta.fromLevel(it) }
    }
    val shownMeta = previewMeta ?: currentMeta

    val nextStageIdx = StreakLevelMeta.LEVELS_30.indexOfFirst { it.minDays > effectiveDays }
    val nextStage = StreakLevelMeta.LEVELS_30.getOrNull(nextStageIdx)
    val nextProgress = if (nextStage == null) {
        1f
    } else {
        val prevMin = if (nextStageIdx > 0) StreakLevelMeta.LEVELS_30[nextStageIdx - 1].minDays else 0
        val span = (nextStage.minDays - prevMin).coerceAtLeast(1)
        ((effectiveDays - prevMin).toFloat() / span.toFloat()).coerceIn(0.06f, 1f)
    }
    val unlockedCount = StreakLevelMeta.LEVELS_30.count { effectiveDays >= it.minDays }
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

                Surface(
                    shape = CircleShape,
                    color = VynceTheme.colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = "$unlockedCount / 30 Terbuka",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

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

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StreakMetaRow(
                    label = "Level",
                    value = streakLevelCode(shownMeta)
                )
                StreakMetaRow(
                    label = "Kondisi",
                    value = streakMoodStatus(effectiveDays, isToleranceFrozen = isToleranceFrozen)
                )
                StreakMetaRow(
                    label = "Target",
                    value = if (nextStage != null) {
                        "${(nextStage.minDays - effectiveDays).coerceAtLeast(1)} hari menuju Lv${nextStage.level} ${nextStage.title}"
                    } else {
                        "Semua 30 level terbuka"
                    }
                )
            }

            // Stage backdrop + speech bubble + animated pixel character / wobbling egg
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(256.dp),
                contentAlignment = Alignment.Center
            ) {
                val pixelBlockColor = if (isDark) {
                    Color.White.copy(alpha = 0.04f)
                } else {
                    VynceTheme.colors.accent.copy(alpha = 0.12f)
                }
                Canvas(modifier = Modifier.matchParentSize()) {
                    val block = 24.dp.toPx()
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
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDark) Color(0xFFF3F5F8) else MaterialTheme.colorScheme.inverseSurface,
                            contentColor = if (isDark) Color(0xFF14161A) else MaterialTheme.colorScheme.inverseOnSurface,
                            shadowElevation = 2.dp
                        ) {
                            Text(
                                text = streakSpeechBubbleText(
                                    days = effectiveDays,
                                    isToleranceFrozen = isToleranceFrozen,
                                    previewMeta = previewMeta
                                ),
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

                    AnimatedContent(
                        targetState = shownMeta.level,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "streakHeroCharacter"
                    ) { targetLv ->
                        StreakFlameCharacter(
                            days = if (previewMeta != null) previewMeta.minDays else effectiveDays,
                            tier = shownMeta.tier,
                            levelOverride = if (targetLv == 0) 0 else targetLv,
                            modifier = Modifier.size(134.dp),
                            animate = true
                        )
                    }
                }
            }

            // Interactive 30-level progression grid (5 columns x 6 rows)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = VynceTheme.colors.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Evolusi 30 Level",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (previewMeta != null) {
                                    "Menampilkan pratinjau Lv${previewMeta.level} · ketuk lagi untuk kembali"
                                } else {
                                    "Ketuk level mana saja untuk pratinjau karakter"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (previewMeta != null) {
                            Surface(
                                onClick = { previewLevel = null },
                                shape = CircleShape,
                                color = VynceTheme.colors.surfaceContainer
                            ) {
                                Text(
                                    text = "Reset",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = VynceTheme.colors.accent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    val levelRows = remember { StreakLevelMeta.LEVELS_30.chunked(5) }
                    levelRows.forEach { rowStages ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowStages.forEach { stage ->
                                val unlocked = effectiveDays >= stage.minDays
                                val isCurrent = stage.level == currentMeta.level
                                val isPreviewed = stage.level == previewLevel
                                val accentColor = Color(stage.mainHex)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            previewLevel = if (previewLevel == stage.level) null else stage.level
                                        }
                                        .padding(vertical = 4.dp)
                                        .testTag("streak_level_${stage.level}"),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isPreviewed -> accentColor.copy(alpha = 0.20f)
                                                    unlocked -> VynceTheme.colors.surfaceContainer
                                                    else -> VynceTheme.colors.surfaceContainerHigh.copy(alpha = 0.55f)
                                                }
                                            )
                                            .then(
                                                when {
                                                    isPreviewed -> Modifier.border(2.dp, accentColor, CircleShape)
                                                    isCurrent -> Modifier.border(2.dp, VynceTheme.colors.accent, CircleShape)
                                                    else -> Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), CircleShape)
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        StreakFlameCharacter(
                                            days = stage.minDays,
                                            tier = stage.tier,
                                            levelOverride = stage.level,
                                            modifier = Modifier.size(28.dp),
                                            compact = true,
                                            animate = false,
                                            silhouette = !unlocked && !isPreviewed
                                        )
                                    }

                                    Text(
                                        text = "Lv${stage.level}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isCurrent || isPreviewed) FontWeight.Bold else FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = when {
                                            isPreviewed -> accentColor
                                            unlocked -> MaterialTheme.colorScheme.onSurface
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${stage.minDays}h",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (nextStage != null) {
                                "${(nextStage.minDays - effectiveDays).coerceAtLeast(1)} hari menuju Lv${nextStage.level} ${nextStage.title} (${nextStage.minDays} hari)"
                            } else {
                                "Semua 30 level streak terbuka · $effectiveDays hari"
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
