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
import com.example.model.AllocationGroup
import com.example.model.CardColorKey
import com.example.model.CurrencyCode
import com.example.model.TransactionKind
import com.example.model.WalletCard
import com.example.model.WalletItemType
import com.example.ui.VynceUiState
import com.example.ui.components.VyncePillTabRow
import com.example.ui.components.iosPressScale
import com.example.ui.components.vynceCardWobbleReveal
import com.example.ui.components.vynceIcon
import com.example.ui.components.vynceStaggeredReveal
import com.example.ui.theme.VynceTheme
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun WalletScreen(
    uiState: VynceUiState,
    widthSizeClass: WindowWidthSizeClass,
    onOpenQuickAdd: (TransactionKind, String) -> Unit,
    onAddWalletCard: (WalletItemType, String, String, Double, String, CardColorKey, String, AllocationGroup, String, String, String) -> Unit,
    onUpdateWalletCard: (String, WalletItemType, String, String, Double, String, CardColorKey, String, AllocationGroup, String, String, String) -> Unit,
    onDeleteWalletCard: (String) -> Unit,
    onUpdateCardArtwork: (String, String) -> Unit,
    onOpenNfcScan: () -> Unit,
    onSelectPrimaryCurrency: (CurrencyCode) -> Unit,
    onToggleFreezeCard: (String) -> Unit,
    onReorderCards: (List<String>) -> Unit,
    onSelectTransaction: (com.example.model.TransactionItem) -> Unit,
    onShowToast: (String) -> Unit
) {
    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded
    val bottomPad = if (isExpanded) 24.dp else 112.dp
    val haptics = LocalHapticFeedback.current

    var filter by remember { mutableStateOf(WalletFilter.ALL) }
    var isFanned by remember { mutableStateOf(false) }
    var isDraggingDeckCard by remember { mutableStateOf(false) }
    var addModalOpen by remember { mutableStateOf(false) }
    var editingCard by remember { mutableStateOf<WalletCard?>(null) }
    var activityCard by remember { mutableStateOf<WalletCard?>(null) }

    val visibleCards = remember(uiState.cards, filter) {
        when (filter) {
            WalletFilter.ALL -> uiState.cards
            WalletFilter.CARD -> uiState.cards.filter { it.type == WalletItemType.CARD }
            WalletFilter.ASSET -> uiState.cards.filter { it.type == WalletItemType.ASSET }
        }
    }

    val frontCard = visibleCards.firstOrNull()
    val frontCardFlow = remember(frontCard?.id, uiState.transactions) {
        frontCard?.let { computeCardFlowSummary(it.id, uiState.transactions) }
    }

    fun triggerHaptic() {
        if (uiState.settings.hapticFeedback) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun bringCardToFront(cardId: String) {
        val ids = uiState.cards.map { it.id }
        if (ids.firstOrNull() == cardId) return
        val nextOrder = listOf(cardId) + ids.filter { it != cardId }
        triggerHaptic()
        onReorderCards(nextOrder)
    }

    fun shuffleFrontToBack(frontId: String) {
        if (visibleCards.size < 2) return
        val ids = uiState.cards.map { it.id }
        val nextOrder = ids.filter { it != frontId } + frontId
        triggerHaptic()
        onReorderCards(nextOrder)
    }

    fun swapVisiblePositions(fromVisibleIdx: Int, toVisibleIdx: Int) {
        if (fromVisibleIdx == toVisibleIdx ||
            fromVisibleIdx !in visibleCards.indices ||
            toVisibleIdx !in visibleCards.indices
        ) return
        val reorderedVisible = visibleCards.map { it.id }.toMutableList()
        val moved = reorderedVisible.removeAt(fromVisibleIdx)
        reorderedVisible.add(toVisibleIdx, moved)

        val visibleSet = reorderedVisible.toSet()
        var cursor = 0
        val nextFullOrder = uiState.cards.map { card ->
            if (card.id in visibleSet) {
                reorderedVisible[cursor++]
            } else {
                card.id
            }
        }
        triggerHaptic()
        onReorderCards(nextFullOrder)
    }

    val allocation = remember(uiState.cards) {
        var cash = 0.0
        var stocks = 0.0
        var crypto = 0.0
        uiState.cards.forEach { card ->
            val positivePart = max(0.0, card.balance)
            when (card.allocationGroup) {
                AllocationGroup.CASH -> cash += positivePart
                AllocationGroup.STOCKS -> stocks += positivePart
                AllocationGroup.CRYPTO -> crypto += positivePart
            }
        }
        val total = (cash + stocks + crypto).takeIf { it > 0.0 } ?: 1.0
        val cashPct = ((cash / total) * 100.0).roundToInt()
        val stocksPct = ((stocks / total) * 100.0).roundToInt()
        val cryptoPct = max(0, 100 - cashPct - stocksPct)
        Triple(cashPct, stocksPct, cryptoPct)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        userScrollEnabled = !isDraggingDeckCard,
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
                        text = "Wallet",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${uiState.cards.size} holdings · ${uiState.formatMoney(uiState.netWorthUSD)}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val nfcInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = onOpenNfcScan,
                        interactionSource = nfcInteraction,
                        modifier = Modifier
                            .height(44.dp)
                            .iosPressScale(nfcInteraction, 0.94f)
                            .testTag("wallet_nfc_button"),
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
                                imageVector = vynceIcon("contactless"),
                                contentDescription = "Tap E-Money NFC",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Tap NFC",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    val addInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = { addModalOpen = true },
                        interactionSource = addInteraction,
                        modifier = Modifier
                            .height(44.dp)
                            .iosPressScale(addInteraction, 0.94f)
                            .testTag("wallet_add_button"),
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
                VyncePillTabRow(
                    items = WalletFilter.entries.map { it.id to it.label },
                    selectedId = filter.id,
                    onSelect = { nextId ->
                        filter = WalletFilter.entries.first { it.id == nextId }
                    },
                    modifier = Modifier.weight(1f),
                    tagPrefix = "wallet_filter"
                )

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
                        .testTag("wallet_fan_toggle"),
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
                        AppleWalletDeck(
                            visibleCards = visibleCards,
                            filterKey = filter,
                            isCompletelyEmpty = uiState.cards.isEmpty(),
                            isFanned = isFanned,
                            uiState = uiState,
                            onSetFanned = { next ->
                                if (isFanned != next) {
                                    triggerHaptic()
                                    isFanned = next
                                }
                            },
                            onBringToFront = ::bringCardToFront,
                            onShuffleFrontToBack = ::shuffleFrontToBack,
                            onSwapPositions = ::swapVisiblePositions,
                            onOpenCardActivity = { card -> activityCard = card },
                            onEditCard = { card -> editingCard = card },
                            onUpdateCardArtwork = onUpdateCardArtwork,
                            onShowToast = onShowToast,
                            onRequestAddCard = { addModalOpen = true },
                            onDraggingStateChanged = { isDraggingDeckCard = it }
                        )
                    }
                    Column(
                        modifier = Modifier.weight(5f),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        if (frontCard != null && frontCardFlow != null) {
                            Box(modifier = Modifier.vynceCardWobbleReveal(index = 1, triggerKey = filter)) {
                                SelectedCardDetailsCard(
                                    card = frontCard,
                                    inflowUSD = frontCardFlow.inflow,
                                    outflowUSD = frontCardFlow.outflow,
                                    uiState = uiState,
                                    onOpenQuickAdd = onOpenQuickAdd,
                                    onToggleFreeze = onToggleFreezeCard,
                                    onOpenActivity = { activityCard = frontCard },
                                    onOpenNfcScan = onOpenNfcScan
                                )
                            }
                        }
                        Box(modifier = Modifier.vynceStaggeredReveal(2)) {
                            PortfolioMixCard(
                                holdingsCount = uiState.cards.size,
                                cashPct = allocation.first,
                                stocksPct = allocation.second,
                                cryptoPct = allocation.third
                            )
                        }
                    }
                }
            }
        } else {
            item {
                AppleWalletDeck(
                    visibleCards = visibleCards,
                    filterKey = filter,
                    isCompletelyEmpty = uiState.cards.isEmpty(),
                    isFanned = isFanned,
                    uiState = uiState,
                    onSetFanned = { next ->
                        if (isFanned != next) {
                            triggerHaptic()
                            isFanned = next
                        }
                    },
                    onBringToFront = ::bringCardToFront,
                    onShuffleFrontToBack = ::shuffleFrontToBack,
                    onSwapPositions = ::swapVisiblePositions,
                    onOpenCardActivity = { card -> activityCard = card },
                    onEditCard = { card -> editingCard = card },
                    onUpdateCardArtwork = onUpdateCardArtwork,
                    onShowToast = onShowToast,
                    onRequestAddCard = { addModalOpen = true },
                    onDraggingStateChanged = { isDraggingDeckCard = it }
                )
            }
            if (frontCard != null && frontCardFlow != null) {
                item {
                    Box(modifier = Modifier.vynceCardWobbleReveal(index = 1, triggerKey = filter)) {
                        SelectedCardDetailsCard(
                            card = frontCard,
                            inflowUSD = frontCardFlow.inflow,
                            outflowUSD = frontCardFlow.outflow,
                            uiState = uiState,
                            onOpenQuickAdd = onOpenQuickAdd,
                            onToggleFreeze = onToggleFreezeCard,
                            onOpenActivity = { activityCard = frontCard },
                            onOpenNfcScan = onOpenNfcScan
                        )
                    }
                }
            }
            item {
                Box(modifier = Modifier.vynceStaggeredReveal(2)) {
                    PortfolioMixCard(
                        holdingsCount = uiState.cards.size,
                        cashPct = allocation.first,
                        stocksPct = allocation.second,
                        cryptoPct = allocation.third
                    )
                }
            }
        }
    }

    if (addModalOpen) {
        AddWalletCardSheet(
            primaryCurrency = uiState.settings.primaryCurrency,
            onSelectPrimaryCurrency = onSelectPrimaryCurrency,
            onShowToast = onShowToast,
            onDismiss = { addModalOpen = false },
            onCreate = { type, category, title, balance, number, color, icon, group, currency, customImagePath, customColorHex ->
                onAddWalletCard(type, category, title, balance, number, color, icon, group, currency, customImagePath, customColorHex)
                addModalOpen = false
            }
        )
    }

    editingCard?.let { targetCard ->
        EditWalletCardSheet(
            card = targetCard,
            primaryCurrency = uiState.settings.primaryCurrency,
            onShowToast = onShowToast,
            onDismiss = { editingCard = null },
            onSave = { type, category, title, balance, number, color, icon, group, currency, customImagePath, customColorHex ->
                onUpdateWalletCard(
                    targetCard.id,
                    type,
                    category,
                    title,
                    balance,
                    number,
                    color,
                    icon,
                    group,
                    currency,
                    customImagePath,
                    customColorHex
                )
                editingCard = null
            },
            onDelete = {
                onDeleteWalletCard(targetCard.id)
                editingCard = null
            }
        )
    }

    activityCard?.let { targetCard ->
        val summary = remember(targetCard.id, uiState.transactions) {
            computeCardFlowSummary(targetCard.id, uiState.transactions)
        }
        CardActivitySheet(
            card = targetCard,
            summary = summary,
            uiState = uiState,
            onDismiss = { activityCard = null },
            onSelectTransaction = { tx ->
                activityCard = null
                onSelectTransaction(tx)
            },
            onAddIncome = {
                activityCard = null
                onOpenQuickAdd(TransactionKind.INCOME, targetCard.id)
            },
            onAddExpense = {
                activityCard = null
                onOpenQuickAdd(TransactionKind.EXPENSE, targetCard.id)
            }
        )
    }
}
