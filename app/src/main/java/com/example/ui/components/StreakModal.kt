package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.StreakTier
import com.example.ui.theme.VynceTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreakModal(
    open: Boolean,
    streakDays: Int,
    onDismiss: () -> Unit
) {
    if (!open) return
    val currentTier = StreakTier.fromDays(streakDays)
    val flameColor = streakFlameColor(currentTier)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            VynceModalHeader(
                title = "Activity streak",
                onClose = onDismiss,
                closeTag = "streak_modal_close"
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = VynceTheme.colors.heroContainer,
                contentColor = VynceTheme.colors.onHeroContainer
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = vynceIcon("flame", filled = true),
                            contentDescription = currentTier.label,
                            tint = flameColor,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (streakDays == 1) "1 day active" else "$streakDays days active",
                            style = MaterialTheme.typography.headlineMedium,
                            color = VynceTheme.colors.onHeroContainer
                        )
                        Text(
                            text = if (streakDays == 0) {
                                "Record a transaction, transfer, or savings top-up today to ignite your streak."
                            } else {
                                "${currentTier.label} · Keep logging transactions, transfers, or savings daily."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = VynceTheme.colors.heroSubtext
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Flame progression tiers",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                StreakTier.entries.forEach { tier ->
                    val tierColor = streakFlameColor(tier)
                    val isUnlocked = streakDays >= tier.minDays
                    val isCurrent = streakDays > 0 && currentTier == tier
                    val rangeLabel = when (tier) {
                        StreakTier.EMBER -> "1–2 days"
                        StreakTier.BLAZE -> "3–6 days"
                        StreakTier.PLASMA -> "7–13 days"
                        StreakTier.OBSIDIAN -> "14–29 days"
                        StreakTier.NOVA -> "30+ days"
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("streak_tier_${tier.name.lowercase()}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isCurrent) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        else VynceTheme.colors.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (isCurrent) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (tier == StreakTier.NOVA) Color(0xFF0C3659)
                                            else if (tier == StreakTier.OBSIDIAN) Color.White
                                            else tierColor.copy(alpha = 0.18f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = vynceIcon("flame", filled = true),
                                        contentDescription = null,
                                        tint = tierColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = tier.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = rangeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = if (isCurrent) "Active" else if (isUnlocked) "Unlocked" else "Locked",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isCurrent) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
