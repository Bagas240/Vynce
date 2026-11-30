package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.model.AllocationGroup
import com.example.model.CardColorKey
import com.example.model.TransactionItem
import com.example.model.TransactionKind
import com.example.model.WalletCard
import com.example.model.WalletItemType
import com.example.ui.VynceUiState
import com.example.ui.components.VynceModalHeader
import com.example.ui.components.VyncePillTabRow
import com.example.ui.components.VyncePrimaryButton
import com.example.ui.components.VynceSurfaceCard
import com.example.ui.components.iosPressScale
import com.example.ui.components.vynceIcon
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.VynceTheme
import com.example.ui.theme.containerAndContentColors
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class WalletFilter(val id: String, val label: String) {
    ALL("all", "All"),
    CARD("card", "Cards"),
    ASSET("asset", "Assets")
}

private data class CardFlowSummary(
    val inflow: Double,
    val outflow: Double,
    val transactions: List<TransactionItem>
)

private val WALLET_SWATCHES = listOf(
    CardColorKey.CARD_FOREST to "Forest",
    CardColorKey.CARD_MINT to "Mint",
    CardColorKey.CARD_SAND to "Sand",
    CardColorKey.CARD_SLATE to "Slate",
    CardColorKey.CARD_PLUM to "Plum"
)

private fun computeCardFlowSummary(
    cardId: String,
    allTransactions: List<TransactionItem>
): CardFlowSummary {
    val related = allTransactions.filter { it.cardId == cardId || it.toCardId == cardId }
    var inflow = 0.0
    var outflow = 0.0
    related.forEach { tx ->
        when (tx.kind) {
            TransactionKind.INCOME -> if (tx.cardId == cardId) inflow += tx.amount
            TransactionKind.EXPENSE -> if (tx.cardId == cardId) outflow += tx.amount
            TransactionKind.TRANSFER -> {
                if (tx.toCardId == cardId) inflow += tx.amount
                if (tx.cardId == cardId) outflow += tx.amount
            }
        }
    }
    return CardFlowSummary(inflow = inflow, outflow = outflow, transactions = related)
}

@Composable
fun WalletScreen(
    uiState: VynceUiState,
    widthSizeClass: WindowWidthSizeClass,
    onOpenQuickAdd: (TransactionKind, String) -> Unit,
    onAddWalletCard: (WalletItemType, String, String, Double, String, CardColorKey, String, AllocationGroup) -> Unit,
    onToggleFreezeCard: (String) -> Unit,
    onReorderCards: (List<String>) -> Unit
) {
    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded
    val bottomPad = if (isExpanded) 24.dp else 112.dp
    val haptics = LocalHapticFeedback.current

    var filter by remember { mutableStateOf(WalletFilter.ALL) }
    var isFanned by remember { mutableStateOf(false) }
    var addModalOpen by remember { mutableStateOf(false) }
    var activityCard by remember { mutableStateOf<WalletCard?>(null) }

    val visibleCards = remember(uiState.cards, filter) {
        when (filter) {
            WalletFilter.ALL -> uiState.cards
            WalletFilter.CARD -> uiState.cards.filter { it.type == WalletItemType.CARD }
            WalletFilter.ASSET -> uiState.cards.filter { it.type == WalletItemType.ASSET }
        }
    }

    // Front card is always the top-most card of the visible stack (index 0)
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
            when (card.allocationGroup) {
                AllocationGroup.CASH -> cash += card.balance
                AllocationGroup.STOCKS -> stocks += card.balance
                AllocationGroup.CRYPTO -> crypto += card.balance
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
                            onRequestAddCard = { addModalOpen = true }
                        )
                    }
                    Column(
                        modifier = Modifier.weight(5f),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        if (frontCard != null && frontCardFlow != null) {
                            SelectedCardDetailsCard(
                                card = frontCard,
                                inflowUSD = frontCardFlow.inflow,
                                outflowUSD = frontCardFlow.outflow,
                                uiState = uiState,
                                onOpenQuickAdd = onOpenQuickAdd,
                                onToggleFreeze = onToggleFreezeCard,
                                onOpenActivity = { activityCard = frontCard }
                            )
                        }
                        PortfolioMixCard(
                            holdingsCount = uiState.cards.size,
                            cashPct = allocation.first,
                            stocksPct = allocation.second,
                            cryptoPct = allocation.third
                        )
                    }
                }
            }
        } else {
            item {
                AppleWalletDeck(
                    visibleCards = visibleCards,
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
                    onRequestAddCard = { addModalOpen = true }
                )
            }
            if (frontCard != null && frontCardFlow != null) {
                item {
                    SelectedCardDetailsCard(
                        card = frontCard,
                        inflowUSD = frontCardFlow.inflow,
                        outflowUSD = frontCardFlow.outflow,
                        uiState = uiState,
                        onOpenQuickAdd = onOpenQuickAdd,
                        onToggleFreeze = onToggleFreezeCard,
                        onOpenActivity = { activityCard = frontCard }
                    )
                }
            }
            item {
                PortfolioMixCard(
                    holdingsCount = uiState.cards.size,
                    cashPct = allocation.first,
                    stocksPct = allocation.second,
                    cryptoPct = allocation.third
                )
            }
        }
    }

    if (addModalOpen) {
        AddWalletCardSheet(
            onDismiss = { addModalOpen = false },
            onCreate = { type, category, title, balance, number, color, icon, group ->
                onAddWalletCard(type, category, title, balance, number, color, icon, group)
                addModalOpen = false
            }
        )
    }

    activityCard?.let { targetCard ->
        val summary = computeCardFlowSummary(targetCard.id, uiState.transactions)
        CardActivitySheet(
            card = targetCard,
            summary = summary,
            uiState = uiState,
            onDismiss = { activityCard = null },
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

@Composable
private fun AppleWalletDeck(
    visibleCards: List<WalletCard>,
    isCompletelyEmpty: Boolean,
    isFanned: Boolean,
    uiState: VynceUiState,
    onSetFanned: (Boolean) -> Unit,
    onBringToFront: (String) -> Unit,
    onShuffleFrontToBack: (String) -> Unit,
    onSwapPositions: (Int, Int) -> Unit,
    onOpenCardActivity: (WalletCard) -> Unit,
    onRequestAddCard: () -> Unit
) {
    if (visibleCards.isEmpty()) {
        VynceSurfaceCard(
            containerColor = VynceTheme.colors.surfaceContainerLowest,
            cornerRadius = 20
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isCompletelyEmpty) "No cards or assets yet" else "No cards or assets match this filter.",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (isCompletelyEmpty) {
                    Text(
                        text = "Add your first bank card, cash wallet, or investment holding to build your deck.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    VyncePrimaryButton(
                        text = "Add your first card",
                        containerColor = VynceTheme.colors.accent,
                        contentColor = VynceTheme.colors.onAccent,
                        onClick = onRequestAddCard,
                        modifier = Modifier.testTag("wallet_empty_add_button")
                    )
                }
            }
        }
        return
    }

    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val cardHeight = 190.dp
    val peekStep = 34.dp
    val fannedStep = 68.dp
    val maxPeekDepth = min(visibleCards.lastIndex, 3)

    val frontCardId = visibleCards.first().id
    var isFrontFlipped by remember(frontCardId) { mutableStateOf(false) }
    var draggingCardId by remember { mutableStateOf<String?>(null) }
    var draggingOffsetY by remember { mutableFloatStateOf(0f) }

    val horizontalSwipeOffset = remember { Animatable(0f) }
    var verticalPullDelta by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(frontCardId) {
        horizontalSwipeOffset.snapTo(0f)
    }

    val totalHeightTarget = if (isFanned) {
        // In fanned mode: all behind cards spaced vertically, front card at the bottom in full view
        (visibleCards.lastIndex * fannedStep.value).dp + cardHeight
    } else {
        // In collapsed-back mode: behind cards peek subtly behind/above the front card
        (maxPeekDepth * peekStep.value).dp + cardHeight
    }

    val animatedTotalHeight by animateDpAsState(
        targetValue = totalHeightTarget,
        animationSpec = spring(
            dampingRatio = 0.80f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "deckHeight"
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(animatedTotalHeight)
                .pointerInput(isFanned) {
                    detectVerticalDragGestures(
                        onDragStart = { verticalPullDelta = 0f },
                        onDragEnd = { verticalPullDelta = 0f },
                        onDragCancel = { verticalPullDelta = 0f }
                    ) { _, dragAmount ->
                        verticalPullDelta += dragAmount
                        val thresholdPx = with(density) { 46.dp.toPx() }
                        if (!isFanned && verticalPullDelta > thresholdPx) {
                            onSetFanned(true)
                            verticalPullDelta = 0f
                        } else if (isFanned && verticalPullDelta < -thresholdPx) {
                            onSetFanned(false)
                            verticalPullDelta = 0f
                        }
                    }
                }
        ) {
            visibleCards.forEachIndexed { idx, card ->
                key(card.id) {
                    val isFront = idx == 0
                    val isDraggingThis = draggingCardId == card.id
                    val (bgColor, fgColor) = card.color.containerAndContentColors()
                    val displayBalance = if (card.currency == "EUR") {
                        uiState.formatMoney(card.balance, currencyOverride = "EUR")
                    } else {
                        uiState.formatMoney(card.balance)
                    }

                    // Position calculation:
                    // Collapsed (!isFanned): idx=0 (front) is at bottom of peek stack; idx>0 stack behind/above it
                    // Fanned (isFanned): behind cards fan out from top down (idx=lastIndex at top -> idx=0 front at bottom)
                    val targetY = if (isFanned) {
                        val visualSlotFromTop = visibleCards.lastIndex - idx
                        (visualSlotFromTop * fannedStep.value).dp
                    } else {
                        val clampedDepth = min(idx, maxPeekDepth)
                        ((maxPeekDepth - clampedDepth) * peekStep.value).dp
                    }

                    val targetScale = when {
                        isDraggingThis -> 1.03f
                        isFanned -> 1f
                        else -> (1f - min(idx, maxPeekDepth) * 0.036f).coerceAtLeast(0.86f)
                    }

                    val targetAlpha = when {
                        card.frozen -> 0.82f
                        isFanned || isFront -> 1f
                        idx > maxPeekDepth -> 0f
                        else -> (1f - idx * 0.06f).coerceAtLeast(0.78f)
                    }

                    val animatedY by animateDpAsState(
                        targetValue = targetY,
                        animationSpec = spring(
                            dampingRatio = 0.78f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "cardY_${card.id}"
                    )
                    val animatedScale by animateFloatAsState(
                        targetValue = targetScale,
                        animationSpec = spring(
                            dampingRatio = 0.78f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "cardScale_${card.id}"
                    )
                    val animatedAlpha by animateFloatAsState(
                        targetValue = targetAlpha,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "cardAlpha_${card.id}"
                    )
                    val flipAngle by animateFloatAsState(
                        targetValue = if (isFront && isFrontFlipped) 180f else 0f,
                        animationSpec = spring(
                            dampingRatio = 0.78f,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "cardFlip_${card.id}"
                    )
                    val showBackFace by remember(card.id) {
                        derivedStateOf { flipAngle > 90f }
                    }

                    val zOrder = when {
                        isDraggingThis -> 200f
                        isFront -> 100f
                        else -> (100 - idx).toFloat()
                    }

                    val swipeX = if (isFront) horizontalSwipeOffset.value else 0f
                    val swipeTilt = if (isFront) (swipeX / 36f).coerceIn(-8f, 8f) else 0f
                    val dragY = if (isDraggingThis) draggingOffsetY else 0f

                    val cardModifier = Modifier
                        .fillMaxWidth()
                        .height(cardHeight)
                        .offset {
                            IntOffset(
                                x = swipeX.roundToInt(),
                                y = animatedY.roundToPx() + dragY.roundToInt()
                            )
                        }
                        .zIndex(zOrder)
                        .graphicsLayer {
                            scaleX = animatedScale
                            scaleY = animatedScale
                            alpha = animatedAlpha
                            rotationZ = swipeTilt
                            rotationY = flipAngle
                            cameraDistance = 14f * density.density
                        }
                        .pointerInput(card.id, isFront, visibleCards.size) {
                            detectTapGestures(
                                onTap = {
                                    if (!isFront) {
                                        onBringToFront(card.id)
                                        if (isFanned) onSetFanned(false)
                                    }
                                },
                                onDoubleTap = {
                                    if (isFront) {
                                        isFrontFlipped = !isFrontFlipped
                                    }
                                }
                            )
                        }
                        .then(
                            if (isFront && visibleCards.size > 1) {
                                Modifier.pointerInput(card.id, visibleCards.size) {
                                    val thresholdPx = with(density) { 88.dp.toPx() }
                                    detectHorizontalDragGestures(
                                        onDragEnd = {
                                            val currentX = horizontalSwipeOffset.value
                                            scope.launch {
                                                if (abs(currentX) > thresholdPx) {
                                                    val exitTarget = if (currentX > 0) 420f else -420f
                                                    horizontalSwipeOffset.animateTo(
                                                        exitTarget,
                                                        spring(stiffness = Spring.StiffnessMedium)
                                                    )
                                                    isFrontFlipped = false
                                                    onShuffleFrontToBack(card.id)
                                                    horizontalSwipeOffset.snapTo(0f)
                                                } else {
                                                    horizontalSwipeOffset.animateTo(
                                                        0f,
                                                        spring(
                                                            dampingRatio = 0.72f,
                                                            stiffness = Spring.StiffnessMediumLow
                                                        )
                                                    )
                                                }
                                            }
                                        },
                                        onDragCancel = {
                                            scope.launch {
                                                horizontalSwipeOffset.animateTo(0f, spring())
                                            }
                                        }
                                    ) { _, dragAmount ->
                                        scope.launch {
                                            horizontalSwipeOffset.snapTo(horizontalSwipeOffset.value + dragAmount)
                                        }
                                    }
                                }
                            } else {
                                Modifier
                            }
                        )
                        .pointerInput(card.id, visibleCards.size, isFanned) {
                            if (visibleCards.size > 1) {
                                val stepPx = with(density) { (if (isFanned) 62.dp else 32.dp).toPx() }
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggingCardId = card.id
                                        draggingOffsetY = 0f
                                    },
                                    onDragEnd = {
                                        draggingCardId = null
                                        draggingOffsetY = 0f
                                    },
                                    onDragCancel = {
                                        draggingCardId = null
                                        draggingOffsetY = 0f
                                    }
                                ) { change, dragAmount ->
                                    change.consume()
                                    draggingOffsetY += dragAmount.y
                                    val currentVisibleIndex = visibleCards.indexOfFirst { it.id == card.id }
                                    if (currentVisibleIndex >= 0) {
                                        // Since idx 0 is at the bottom and idx lastIndex is at the top:
                                        // dragging UP (negative Y) moves toward higher idx; dragging DOWN moves toward idx 0
                                        if (draggingOffsetY < -stepPx && currentVisibleIndex < visibleCards.lastIndex) {
                                            onSwapPositions(currentVisibleIndex, currentVisibleIndex + 1)
                                            draggingOffsetY += stepPx
                                        } else if (draggingOffsetY > stepPx && currentVisibleIndex > 0) {
                                            onSwapPositions(currentVisibleIndex, currentVisibleIndex - 1)
                                            draggingOffsetY -= stepPx
                                        }
                                    }
                                }
                            }
                        }
                        .testTag("wallet_stack_card_${card.id}")

                    Surface(
                        modifier = cardModifier,
                        shape = RoundedCornerShape(24.dp),
                        color = bgColor,
                        contentColor = fgColor,
                        shadowElevation = if (isDraggingThis) 14.dp else if (isFront) 8.dp else 2.dp,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                    ) {
                        if (isFront && showBackFace) {
                            // Back face of the front card (3D flipped)
                            val summary = remember(card.id, uiState.transactions) {
                                computeCardFlowSummary(card.id, uiState.transactions)
                            }
                            WalletCardBackFace(
                                card = card,
                                summary = summary,
                                uiState = uiState,
                                fgColor = fgColor,
                                onFlipBack = { isFrontFlipped = false }
                            )
                        } else {
                            // Front / peeking face: Name on LEFT, Nominal/Balance on RIGHT
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = vynceIcon(card.icon),
                                            contentDescription = null,
                                            tint = fgColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = card.title + if (card.frozen) " (Frozen)" else "",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = fgColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = displayBalance,
                                        style = MonoTextStyle.copy(fontWeight = FontWeight.SemiBold),
                                        color = fgColor,
                                        maxLines = 1
                                    )
                                }

                                if (isFront) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "${card.category} · ${card.number}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = fgColor.copy(alpha = 0.85f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = fgColor.copy(alpha = 0.14f)
                                                ) {
                                                    Text(
                                                        text = card.change,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFeatureSettings = "tnum"
                                                        ),
                                                        color = fgColor,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                    )
                                                }
                                                Text(
                                                    text = "Double-tap to flip",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = fgColor.copy(alpha = 0.68f)
                                                )
                                            }
                                        }

                                        // Bottom-right circular diagonal-arrow button -> opens Card Activity Sheet
                                        val activityInteraction = remember { MutableInteractionSource() }
                                        Surface(
                                            onClick = { onOpenCardActivity(card) },
                                            interactionSource = activityInteraction,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(42.dp)
                                                .iosPressScale(activityInteraction, 0.90f)
                                                .testTag("wallet_card_activity_button_${card.id}"),
                                            shape = CircleShape,
                                            color = VynceTheme.colors.surfaceContainerLowest,
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                            shadowElevation = 2.dp
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = vynceIcon("arrow_outward"),
                                                    contentDescription = "Open ${card.title} activity",
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Subtle interactive hint below the Apple Wallet deck
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isFanned) {
                    "Tap any card to bring forward · Hold & drag to reorder"
                } else {
                    "Pull down to fan · Swipe front card · Hold to reorder"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (visibleCards.size > 1 && !isFanned) {
                Text(
                    text = "1 / ${visibleCards.size}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun WalletCardBackFace(
    card: WalletCard,
    summary: CardFlowSummary,
    uiState: VynceUiState,
    fgColor: Color,
    onFlipBack: () -> Unit
) {
    val totalFlow = (summary.inflow + summary.outflow).takeIf { it > 0.0 } ?: 1.0
    val inflowShare = (summary.inflow / totalFlow).toFloat().coerceIn(0.08f, 0.92f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { rotationY = 180f }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${card.title} · Insights",
                    style = MaterialTheme.typography.labelMedium,
                    color = fgColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = card.number,
                    style = MonoTextStyle,
                    color = fgColor.copy(alpha = 0.78f)
                )
            }
            Surface(
                onClick = onFlipBack,
                modifier = Modifier
                    .height(32.dp)
                    .testTag("wallet_card_flip_back_${card.id}"),
                shape = CircleShape,
                color = fgColor.copy(alpha = 0.16f),
                contentColor = fgColor
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = vynceIcon("flip"),
                        contentDescription = "Flip to front",
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Front",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Inflow ${uiState.formatMoney(summary.inflow)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = fgColor
                )
                Text(
                    text = "Outflow ${uiState.formatMoney(summary.outflow)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = fgColor.copy(alpha = 0.85f)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(fgColor.copy(alpha = 0.18f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(inflowShare)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(fgColor.copy(alpha = 0.9f))
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val recent = summary.transactions.take(2)
            if (recent.isEmpty()) {
                Text(
                    text = "No recent activity logged on this wallet.",
                    style = MaterialTheme.typography.labelSmall,
                    color = fgColor.copy(alpha = 0.75f)
                )
            } else {
                recent.forEach { tx ->
                    val isIn = tx.kind == TransactionKind.INCOME ||
                        (tx.kind == TransactionKind.TRANSFER && tx.toCardId == card.id)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = tx.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = fgColor.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = uiState.formatMoney(if (isIn) tx.amount else -tx.amount, signed = true),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = fgColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedCardDetailsCard(
    card: WalletCard,
    inflowUSD: Double,
    outflowUSD: Double,
    uiState: VynceUiState,
    onOpenQuickAdd: (TransactionKind, String) -> Unit,
    onToggleFreeze: (String) -> Unit,
    onOpenActivity: () -> Unit
) {
    val displayBalance = if (card.currency == "EUR") {
        uiState.formatMoney(card.balance, currencyOverride = "EUR")
    } else {
        uiState.formatMoney(card.balance)
    }

    VynceSurfaceCard(
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        cornerRadius = 20
    ) {
        Column(
            modifier = Modifier
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FRONT CARD · ${card.category.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = card.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = displayBalance,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = VynceTheme.colors.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Inflow",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = uiState.formatMoney(inflowUSD, signed = true),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = VynceTheme.colors.success,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = VynceTheme.colors.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Outflow",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = uiState.formatMoney(-outflowUSD, signed = true),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val addIncInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onOpenQuickAdd(TransactionKind.INCOME, card.id) },
                    interactionSource = addIncInteraction,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .iosPressScale(addIncInteraction, 0.95f)
                        .testTag("wallet_card_add_income"),
                    shape = CircleShape,
                    color = VynceTheme.colors.accent,
                    contentColor = VynceTheme.colors.onAccent
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("arrow_downward"),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Add income",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                val addExpInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onOpenQuickAdd(TransactionKind.EXPENSE, card.id) },
                    interactionSource = addExpInteraction,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .iosPressScale(addExpInteraction, 0.95f)
                        .testTag("wallet_card_add_expense"),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("arrow_upward"),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Add expense",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onOpenActivity,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("wallet_details_activity_button"),
                    shape = CircleShape,
                    color = VynceTheme.colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("arrow_outward"),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Card activity",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (card.type == WalletItemType.CARD) {
                    Surface(
                        onClick = { onToggleFreeze(card.id) },
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .testTag("wallet_freeze_button"),
                        shape = CircleShape,
                        color = VynceTheme.colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (card.frozen) "Unfreeze card" else "Freeze card",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardActivitySheet(
    card: WalletCard,
    summary: CardFlowSummary,
    uiState: VynceUiState,
    onDismiss: () -> Unit,
    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit
) {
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
                title = "${card.title} activity",
                onClose = onDismiss,
                closeTag = "card_activity_close"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = VynceTheme.colors.surfaceContainerLow
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Total inflow",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = uiState.formatMoney(summary.inflow, signed = true),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = VynceTheme.colors.success
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = VynceTheme.colors.surfaceContainerLow
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Total outflow",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = uiState.formatMoney(-summary.outflow, signed = true),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (summary.transactions.isEmpty()) {
                VynceSurfaceCard(
                    containerColor = VynceTheme.colors.surfaceContainerLow,
                    cornerRadius = 16
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No transactions recorded for ${card.title} yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                VynceSurfaceCard(
                    containerColor = VynceTheme.colors.surfaceContainerLowest,
                    cornerRadius = 16
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(min(260, summary.transactions.size * 68).dp)
                    ) {
                        itemsIndexed(summary.transactions) { index, tx ->
                            val isPositive = tx.kind == TransactionKind.INCOME ||
                                (tx.kind == TransactionKind.TRANSFER && tx.toCardId == card.id)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isPositive) MaterialTheme.colorScheme.secondaryContainer
                                            else VynceTheme.colors.surfaceContainerLow
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = vynceIcon(tx.icon),
                                        contentDescription = null,
                                        tint = if (isPositive) MaterialTheme.colorScheme.onSecondaryContainer
                                        else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = tx.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = uiState.formatMoney(if (isPositive) tx.amount else -tx.amount, signed = true),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isPositive) VynceTheme.colors.success
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (index < summary.transactions.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VyncePrimaryButton(
                    text = "Add income",
                    containerColor = VynceTheme.colors.accent,
                    contentColor = VynceTheme.colors.onAccent,
                    onClick = onAddIncome,
                    modifier = Modifier.weight(1f)
                )
                VyncePrimaryButton(
                    text = "Add expense",
                    onClick = onAddExpense,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun PortfolioMixCard(
    holdingsCount: Int,
    cashPct: Int,
    stocksPct: Int,
    cryptoPct: Int
) {
    VynceSurfaceCard(
        containerColor = VynceTheme.colors.surfaceContainerLow,
        cornerRadius = 20
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Portfolio mix",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$holdingsCount holdings",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(CircleShape)
                    .background(VynceTheme.colors.surfaceContainerHigh),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (cashPct > 0) {
                    Box(
                        modifier = Modifier
                            .weight(cashPct.toFloat())
                            .fillMaxHeight()
                            .background(VynceTheme.colors.cardForest)
                    )
                }
                if (stocksPct > 0) {
                    Box(
                        modifier = Modifier
                            .weight(stocksPct.toFloat())
                            .fillMaxHeight()
                            .background(VynceTheme.colors.accent)
                    )
                }
                if (cryptoPct > 0) {
                    Box(
                        modifier = Modifier
                            .weight(cryptoPct.toFloat())
                            .fillMaxHeight()
                            .background(VynceTheme.colors.cardPlum)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AllocationLegendItem(
                    label = "Cash $cashPct%",
                    dotColor = VynceTheme.colors.cardForest,
                    modifier = Modifier.weight(1f)
                )
                AllocationLegendItem(
                    label = "Stocks $stocksPct%",
                    dotColor = VynceTheme.colors.accent,
                    modifier = Modifier.weight(1f)
                )
                AllocationLegendItem(
                    label = "Crypto $cryptoPct%",
                    dotColor = VynceTheme.colors.cardPlum,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AllocationLegendItem(
    label: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddWalletCardSheet(
    onDismiss: () -> Unit,
    onCreate: (WalletItemType, String, String, Double, String, CardColorKey, String, AllocationGroup) -> Unit
) {
    var assetKind by remember { mutableStateOf("card") }
    var nameText by remember { mutableStateOf("") }
    var valueText by remember { mutableStateOf("") }
    var codeText by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf(CardColorKey.CARD_FOREST) }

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
                title = "Add card or asset",
                onClose = onDismiss,
                closeTag = "add_wallet_close"
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Asset type",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "card" to "Bank Card",
                        "asset" to "Stocks / ETF",
                        "crypto" to "Crypto"
                    ).forEach { (id, label) ->
                        val active = assetKind == id
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable { assetKind = id }
                                .testTag("add_wallet_kind_$id"),
                            shape = CircleShape,
                            color = if (active) MaterialTheme.colorScheme.primaryContainer
                            else VynceTheme.colors.surfaceContainerLow,
                            border = if (active) null
                            else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = nameText,
                onValueChange = { nameText = it },
                label = { Text("Name or institution") },
                placeholder = { Text("e.g. Fidelity Roth IRA") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_wallet_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it },
                    label = { Text("Balance (USD)") },
                    placeholder = { Text("2500.00") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_wallet_value_input")
                )
                OutlinedTextField(
                    value = codeText,
                    onValueChange = { if (it.length <= 8) codeText = it },
                    label = { Text("Last 4 / Ticker") },
                    placeholder = { Text("e.g. 3910") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_wallet_code_input")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Card color",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WALLET_SWATCHES.forEach { (colorKey, label) ->
                        val (bg, _) = colorKey.containerAndContentColors()
                        val selected = selectedColor == colorKey
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(bg)
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = colorKey }
                                .testTag("add_wallet_color_${label.lowercase()}")
                        )
                    }
                }
            }

            val parsedBalance = valueText.toDoubleOrNull()
            VyncePrimaryButton(
                text = "Add to wallet stack",
                containerColor = VynceTheme.colors.accent,
                contentColor = VynceTheme.colors.onAccent,
                enabled = nameText.isNotBlank() && parsedBalance != null,
                onClick = {
                    val valNum = parsedBalance ?: return@VyncePrimaryButton
                    val isCard = assetKind == "card"
                    val type = if (isCard) WalletItemType.CARD else WalletItemType.ASSET
                    val category = when (assetKind) {
                        "card" -> "Bank Card"
                        "crypto" -> "Digital Asset"
                        else -> "Equities / ETF"
                    }
                    val number = if (isCard) {
                        "•••• ${codeText.trim().ifEmpty { "0000" }}"
                    } else {
                        codeText.trim().ifEmpty { "HOLDING" }.uppercase()
                    }
                    val icon = when (assetKind) {
                        "card" -> "credit_card"
                        "crypto" -> "token"
                        else -> "show_chart"
                    }
                    val group = when (assetKind) {
                        "card" -> AllocationGroup.CASH
                        "crypto" -> AllocationGroup.CRYPTO
                        else -> AllocationGroup.STOCKS
                    }
                    onCreate(type, category, nameText.trim(), valNum, number, selectedColor, icon, group)
                },
                modifier = Modifier.testTag("add_wallet_submit_button")
            )
        }
    }
}
