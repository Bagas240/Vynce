package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.CardColorKey
import com.example.model.SavingPot
import com.example.ui.VynceUiState
import com.example.ui.components.VynceSurfaceCard
import com.example.ui.components.iosPressScale
import com.example.ui.components.vynceCardWobbleReveal
import com.example.ui.components.vynceIcon
import com.example.ui.components.vynceStaggeredReveal
import com.example.ui.theme.VynceTheme
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun SavingsScreen(
    uiState: VynceUiState,
    widthSizeClass: WindowWidthSizeClass,
    onTopUpPot: (String, Double, String, String) -> Unit,
    onCreatePot: (String, Double, String, String, CardColorKey, Boolean, Double, String) -> Unit,
    onUpdatePot: (String, String, Double, Double, String, String, CardColorKey, Boolean, Double, String) -> Unit,
    onDeletePot: (String) -> Unit,
    onReorderPots: (List<String>) -> Unit,
    onUpdatePotAutoSave: (String, Boolean, Double, String?) -> Unit,
    onRunAutoSaveNow: (String) -> Unit
) {
    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded
    val bottomPad = if (isExpanded) 24.dp else 112.dp
    val haptics = LocalHapticFeedback.current

    var isFanned by remember { mutableStateOf(false) }
    var editorTarget by remember { mutableStateOf<SavingPot?>(null) }
    var newPotOpen by remember { mutableStateOf(false) }
    var topUpTarget by remember { mutableStateOf<SavingPot?>(null) }
    var historyTarget by remember { mutableStateOf<SavingPot?>(null) }
    var autoSaveOpen by remember { mutableStateOf(false) }

    val visiblePots = uiState.savingsPots
    val frontPot = visiblePots.firstOrNull()
    val frontPotHistoryCount = remember(frontPot?.id, uiState.potTransactions) {
        if (frontPot == null) 0 else uiState.potTransactions.count { it.potId == frontPot.id }
    }

    val summary = remember(uiState.savingsPots) {
        val totalSaved = uiState.savingsPots.sumOf { it.saved }
        val totalGoal = uiState.savingsPots.sumOf { it.goal }.takeIf { it > 0.0 } ?: 0.0
        val pct = if (totalGoal > 0.0) {
            String.format(Locale.US, "%.1f", (totalSaved / totalGoal) * 100.0)
        } else "0.0"
        val autoCount = uiState.savingsPots.count { it.autoSaveEnabled }
        listOf(totalSaved, totalGoal, pct, autoCount)
    }

    fun triggerHaptic() {
        if (uiState.settings.hapticFeedback) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun bringPotToFront(potId: String) {
        val ids = visiblePots.map { it.id }
        if (ids.firstOrNull() == potId) return
        val nextOrder = listOf(potId) + ids.filter { it != potId }
        triggerHaptic()
        onReorderPots(nextOrder)
    }

    fun shuffleFrontToBack(frontId: String) {
        if (visiblePots.size < 2) return
        val ids = visiblePots.map { it.id }
        val nextOrder = ids.filter { it != frontId } + frontId
        triggerHaptic()
        onReorderPots(nextOrder)
    }

    fun swapPotPositions(fromIdx: Int, toIdx: Int) {
        if (fromIdx == toIdx || fromIdx !in visiblePots.indices || toIdx !in visiblePots.indices) return
        val reordered = visiblePots.map { it.id }.toMutableList()
        val moved = reordered.removeAt(fromIdx)
        reordered.add(toIdx, moved)
        triggerHaptic()
        onReorderPots(reordered)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Savings",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${visiblePots.size} pots · ${uiState.formatMoney(summary[0] as Double)}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("savings_total_saved")
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val autoSaveInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = { autoSaveOpen = true },
                        interactionSource = autoSaveInteraction,
                        modifier = Modifier
                            .height(44.dp)
                            .iosPressScale(autoSaveInteraction, 0.94f)
                            .testTag("savings_auto_save_button"),
                        shape = CircleShape,
                        color = VynceTheme.colors.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = vynceIcon("autorenew"),
                                contentDescription = "Pengaturan bayar otomatis tabungan",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Auto-pay",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    val newPotInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = { newPotOpen = true },
                        interactionSource = newPotInteraction,
                        modifier = Modifier
                            .height(44.dp)
                            .iosPressScale(newPotInteraction, 0.94f)
                            .testTag("savings_new_pot_button"),
                        shape = CircleShape,
                        color = VynceTheme.colors.accent,
                        contentColor = VynceTheme.colors.onAccent
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = vynceIcon("add"),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Add",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VynceSurfaceCard(
                    modifier = Modifier.weight(1f),
                    containerColor = VynceTheme.colors.surfaceContainerLow,
                    cornerRadius = 24
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (visiblePots.isEmpty()) {
                                "Siap mulai target tabungan"
                            } else {
                                "${summary[2]}% tercapai · ${summary[3]} auto-pay"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (visiblePots.isNotEmpty()) {
                            Text(
                                text = uiState.formatMoney(summary[1] as Double),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                val fanInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        triggerHaptic()
                        isFanned = !isFanned
                    },
                    interactionSource = fanInteraction,
                    modifier = Modifier
                        .height(44.dp)
                        .iosPressScale(fanInteraction, 0.94f)
                        .testTag("savings_fan_toggle"),
                    shape = CircleShape,
                    color = VynceTheme.colors.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon(if (isFanned) "expand_less" else "expand_more"),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isFanned) "Stack" else "Fan",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        if (isExpanded) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(modifier = Modifier.weight(7f)) {
                        SavingPotDeck(
                            visiblePots = visiblePots,
                            potTransactions = uiState.potTransactions,
                            isFanned = isFanned,
                            uiState = uiState,
                            onSetFanned = { next ->
                                if (isFanned != next) {
                                    triggerHaptic()
                                    isFanned = next
                                }
                            },
                            onBringToFront = ::bringPotToFront,
                            onShuffleFrontToBack = ::shuffleFrontToBack,
                            onSwapPositions = ::swapPotPositions,
                            onTopUpPot = { pot -> topUpTarget = pot },
                            onEditPot = { pot -> editorTarget = pot },
                            onOpenPotHistory = { pot -> historyTarget = pot },
                            onRequestAddPot = { newPotOpen = true }
                        )
                    }
                    Column(
                        modifier = Modifier.weight(5f),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        if (frontPot != null) {
                            Box(modifier = Modifier.vynceCardWobbleReveal(index = 1)) {
                                SelectedPotDetailsCard(
                                    pot = frontPot,
                                    potHistoryCount = frontPotHistoryCount,
                                    uiState = uiState,
                                    onTopUp = { topUpTarget = frontPot },
                                    onEdit = { editorTarget = frontPot },
                                    onOpenHistory = { historyTarget = frontPot },
                                    onRunAutoSaveNow = { onRunAutoSaveNow(frontPot.id) }
                                )
                            }
                        }
                        Box(modifier = Modifier.vynceStaggeredReveal(2)) {
                            SavingsMixSummaryCard(pots = visiblePots, uiState = uiState)
                        }
                    }
                }
            }
        } else {
            item {
                SavingPotDeck(
                    visiblePots = visiblePots,
                    potTransactions = uiState.potTransactions,
                    isFanned = isFanned,
                    uiState = uiState,
                    onSetFanned = { next ->
                        if (isFanned != next) {
                            triggerHaptic()
                            isFanned = next
                        }
                    },
                    onBringToFront = ::bringPotToFront,
                    onShuffleFrontToBack = ::shuffleFrontToBack,
                    onSwapPositions = ::swapPotPositions,
                    onTopUpPot = { pot -> topUpTarget = pot },
                    onEditPot = { pot -> editorTarget = pot },
                    onOpenPotHistory = { pot -> historyTarget = pot },
                    onRequestAddPot = { newPotOpen = true }
                )
            }
            if (frontPot != null) {
                item {
                    Box(modifier = Modifier.vynceCardWobbleReveal(index = 1)) {
                        SelectedPotDetailsCard(
                            pot = frontPot,
                            potHistoryCount = frontPotHistoryCount,
                            uiState = uiState,
                            onTopUp = { topUpTarget = frontPot },
                            onEdit = { editorTarget = frontPot },
                            onOpenHistory = { historyTarget = frontPot },
                            onRunAutoSaveNow = { onRunAutoSaveNow(frontPot.id) }
                        )
                    }
                }
            }
            if (visiblePots.isNotEmpty()) {
                item {
                    Box(modifier = Modifier.vynceStaggeredReveal(2)) {
                        SavingsMixSummaryCard(pots = visiblePots, uiState = uiState)
                    }
                }
            }
        }
    }

    topUpTarget?.let { target ->
        TopUpPotSheet(
            pot = target,
            cards = uiState.cards,
            primaryCurrency = uiState.settings.primaryCurrency,
            onDismiss = { topUpTarget = null },
            onAddFunds = { amountUsd, sourceCardId, note ->
                onTopUpPot(target.id, amountUsd, sourceCardId, note)
                topUpTarget = null
            }
        )
    }

    if (newPotOpen) {
        PotEditorSheet(
            editingPot = null,
            cards = uiState.cards,
            primaryCurrency = uiState.settings.primaryCurrency,
            onDismiss = { newPotOpen = false },
            onSave = { name, goalUsd, _, targetDate, icon, color, autoSaveEnabled, monthlyUsd, sourceCardId ->
                onCreatePot(
                    name,
                    goalUsd,
                    targetDate,
                    icon,
                    color,
                    autoSaveEnabled,
                    monthlyUsd,
                    sourceCardId
                )
                newPotOpen = false
            }
        )
    }

    editorTarget?.let { target ->
        PotEditorSheet(
            editingPot = target,
            cards = uiState.cards,
            primaryCurrency = uiState.settings.primaryCurrency,
            onDismiss = { editorTarget = null },
            onSave = { name, goalUsd, savedUsd, targetDate, icon, color, autoSaveEnabled, monthlyUsd, sourceCardId ->
                onUpdatePot(
                    target.id,
                    name,
                    goalUsd,
                    savedUsd,
                    targetDate,
                    icon,
                    color,
                    autoSaveEnabled,
                    monthlyUsd,
                    sourceCardId
                )
                editorTarget = null
            },
            onDelete = {
                onDeletePot(target.id)
                editorTarget = null
            }
        )
    }

    historyTarget?.let { target ->
        PotHistorySheet(
            pot = target,
            transactions = uiState.potTransactions,
            uiState = uiState,
            onDismiss = { historyTarget = null },
            onTopUpFromHistory = {
                historyTarget = null
                topUpTarget = target
            }
        )
    }

    if (autoSaveOpen) {
        AutoSaveSheet(
            pots = visiblePots,
            uiState = uiState,
            onDismiss = { autoSaveOpen = false },
            onToggle = { pot, enabled ->
                onUpdatePotAutoSave(pot.id, enabled, pot.autoSaveMonthly, pot.autoSaveSourceCardId)
            },
            onEditPot = { pot ->
                autoSaveOpen = false
                editorTarget = pot
            },
            onRunAutoSaveNow = { pot ->
                onRunAutoSaveNow(pot.id)
            }
        )
    }
}

@Composable
private fun SavingsMixSummaryCard(
    pots: List<SavingPot>,
    uiState: VynceUiState
) {
    val totalSaved = pots.sumOf { it.saved }
    val totalGoal = pots.sumOf { it.goal }.takeIf { it > 0.0 } ?: 1.0
    val pct = min(100, ((totalSaved / totalGoal) * 100.0).roundToInt())
    val activeAutoMonthly = pots.filter { it.autoSaveEnabled }.sumOf { it.autoSaveMonthly }

    VynceSurfaceCard(
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        cornerRadius = 20
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ringkasan tabungan",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$pct% total",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Total terkumpul",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = uiState.formatMoney(totalSaved),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Komitmen auto-pay",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (activeAutoMonthly > 0.0) "${uiState.formatMoney(activeAutoMonthly)}/bln" else "Nonaktif",
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = if (activeAutoMonthly > 0.0) VynceTheme.colors.accent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
