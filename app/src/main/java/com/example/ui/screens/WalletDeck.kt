package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.BankCardPreset
import com.example.data.CardArtworkStore
import com.example.data.rememberCardArtwork
import com.example.model.CardColorKey
import com.example.model.TransactionItem
import com.example.model.TransactionKind
import com.example.model.WalletCard
import com.example.ui.VynceUiState
import com.example.ui.components.CardPhotoCropModal
import com.example.ui.components.VyncePrimaryButton
import com.example.ui.components.VynceSurfaceCard
import com.example.ui.components.iosPressScale
import com.example.ui.components.vynceIcon
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.VynceTheme
import com.example.ui.theme.resolveContainerAndContentColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

internal enum class WalletFilter(val id: String, val label: String) {
    ALL("all", "All"),
    CARD("card", "Cards"),
    ASSET("asset", "Assets")
}

internal data class CardFlowSummary(
    val inflow: Double,
    val outflow: Double,
    val transactions: List<TransactionItem>
)

internal val WALLET_SWATCHES = listOf(
    CardColorKey.CARD_MINT to "Sky Blue",
    CardColorKey.CARD_FOREST to "Cerulean",
    CardColorKey.CARD_SAND to "Mist",
    CardColorKey.CARD_SLATE to "Ocean",
    CardColorKey.CARD_SAGE to "Sage",
    CardColorKey.CARD_PLUM to "Cobalt"
)

internal fun computeCardFlowSummary(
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
internal fun AppleWalletDeck(
    visibleCards: List<WalletCard>,
    filterKey: WalletFilter,
    isCompletelyEmpty: Boolean,
    isFanned: Boolean,
    uiState: VynceUiState,
    onSetFanned: (Boolean) -> Unit,
    onBringToFront: (String) -> Unit,
    onShuffleFrontToBack: (String) -> Unit,
    onSwapPositions: (Int, Int) -> Unit,
    onOpenCardActivity: (WalletCard) -> Unit,
    onEditCard: (WalletCard) -> Unit,
    onUpdateCardArtwork: (String, String) -> Unit,
    onShowToast: (String) -> Unit,
    onRequestAddCard: () -> Unit,
    onDraggingStateChanged: (Boolean) -> Unit = {}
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
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val cardHeight = 190.dp
    val peekStep = 34.dp
    val fannedStep = 68.dp
    val maxPeekDepth = min(visibleCards.lastIndex, 3)
    val dropDistancePx = remember(density) { with(density) { 28.dp.toPx() } }
    val swipeThresholdPx = remember(density) { with(density) { 76.dp.toPx() } }
    val peekStepPx = remember(density) { with(density) { peekStep.toPx() } }
    val fannedStepPx = remember(density) { with(density) { fannedStep.toPx() } }

    val latestVisibleCards by rememberUpdatedState(visibleCards)
    val latestIsFanned by rememberUpdatedState(isFanned)
    val latestOnSetFanned by rememberUpdatedState(onSetFanned)
    val latestOnBringToFront by rememberUpdatedState(onBringToFront)
    val latestOnShuffleFrontToBack by rememberUpdatedState(onShuffleFrontToBack)
    val latestOnSwapPositions by rememberUpdatedState(onSwapPositions)
    val latestHapticEnabled by rememberUpdatedState(uiState.settings.hapticFeedback)

    val frontCardId = visibleCards.first().id
    var isFrontFlipped by remember(frontCardId) { mutableStateOf(false) }
    var draggingCardId by remember { mutableStateOf<String?>(null) }
    var dragAnchorYPx by remember { mutableFloatStateOf(0f) }
    var draggingOffsetY by remember { mutableFloatStateOf(0f) }

    val horizontalSwipeOffset = remember { Animatable(0f) }
    var isSwipingHorizontal by remember { mutableStateOf(false) }
    var dragSwipeX by remember { mutableFloatStateOf(0f) }
    var verticalPullDelta by remember { mutableFloatStateOf(0f) }
    var deckWidthPx by remember { mutableFloatStateOf(0f) }
    var exitingCardId by remember { mutableStateOf<String?>(null) }
    var activeExitJob by remember { mutableStateOf<Job?>(null) }
    val exitAnimX = remember { Animatable(0f) }

    LaunchedEffect(draggingCardId) {
        onDraggingStateChanged(draggingCardId != null)
    }
    DisposableEffect(Unit) {
        onDispose { onDraggingStateChanged(false) }
    }

    LaunchedEffect(frontCardId) {
        if (!isSwipingHorizontal) {
            dragSwipeX = 0f
            horizontalSwipeOffset.snapTo(0f)
        }
    }

    LaunchedEffect(filterKey) {
        activeExitJob?.cancel()
        activeExitJob = null
        draggingCardId = null
        dragAnchorYPx = 0f
        draggingOffsetY = 0f
        exitingCardId = null
        isSwipingHorizontal = false
        dragSwipeX = 0f
        isFrontFlipped = false
        horizontalSwipeOffset.snapTo(0f)
        exitAnimX.snapTo(0f)
    }

    val totalHeightTarget = if (isFanned) {
        (visibleCards.lastIndex * fannedStep.value).dp + cardHeight
    } else {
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
                .onSizeChanged { deckWidthPx = it.width.toFloat() }
                .pointerInput(isFanned) {
                    detectVerticalDragGestures(
                        onDragStart = { verticalPullDelta = 0f },
                        onDragEnd = { verticalPullDelta = 0f },
                        onDragCancel = { verticalPullDelta = 0f }
                    ) { _, dragAmount ->
                        if (draggingCardId != null) return@detectVerticalDragGestures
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
                val isFront = idx == 0
                val isDraggingThis = draggingCardId == card.id
                val isExitingBehind = exitingCardId == card.id
                if (!isFanned && idx > maxPeekDepth && !isExitingBehind && !isDraggingThis) {
                    return@forEachIndexed
                }
                key(card.id) {
                    val (bgColor, fgColor) = card.resolveContainerAndContentColors()
                    val displayBalance = if (card.currency == "EUR") {
                        uiState.formatMoney(card.balance, currencyOverride = "EUR")
                    } else {
                        uiState.formatMoney(card.balance)
                    }

                    val entranceProgress = remember(card.id, filterKey) { Animatable(0f) }
                    val entranceWobble = remember(card.id, filterKey) { Animatable(0f) }
                    LaunchedEffect(card.id, filterKey) {
                        delay((idx.coerceAtMost(5) * 55L))
                        launch {
                            entranceProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(
                                    dampingRatio = 0.68f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                        launch {
                            val dir = if (idx % 2 == 0) 1f else -1f
                            entranceWobble.snapTo(4.2f * dir)
                            entranceWobble.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = 0.34f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                    }

                    val targetYPx = if (isFanned) {
                        val visualSlotFromTop = visibleCards.lastIndex - idx
                        visualSlotFromTop * fannedStepPx
                    } else {
                        val clampedDepth = min(idx, maxPeekDepth)
                        (maxPeekDepth - clampedDepth) * peekStepPx
                    }

                    val targetScale = when {
                        isDraggingThis -> 1.035f
                        isFanned -> 1f
                        else -> (1f - min(idx, maxPeekDepth) * 0.036f).coerceAtLeast(0.86f)
                    }

                    val targetAlpha = when {
                        card.frozen -> 0.88f
                        isFanned || isFront -> 1f
                        idx > maxPeekDepth -> 0f
                        else -> (1f - idx * 0.06f).coerceAtLeast(0.78f)
                    }

                    val yAnim = remember(card.id) { Animatable(targetYPx) }
                    LaunchedEffect(targetYPx, isDraggingThis) {
                        if (!isDraggingThis) {
                            yAnim.animateTo(
                                targetValue = targetYPx,
                                animationSpec = spring(
                                    dampingRatio = 0.78f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                    }

                    // Freeze / Frost transition animations (zero idle loop overhead)
                    val freezeProgress by animateFloatAsState(
                        targetValue = if (card.frozen) 1f else 0f,
                        animationSpec = spring(
                            dampingRatio = 0.84f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "cardFreezeProgress_${card.id}"
                    )
                    val freezeGlintAnim = remember(card.id) { Animatable(0f) }
                    val freezeChillScale = remember(card.id) { Animatable(1f) }
                    var prevFrozen by remember(card.id) { mutableStateOf(card.frozen) }
                    LaunchedEffect(card.frozen) {
                        if (card.frozen && !prevFrozen) {
                            launch {
                                freezeChillScale.snapTo(0.965f)
                                freezeChillScale.animateTo(
                                    targetValue = 1f,
                                    animationSpec = spring(
                                        dampingRatio = 0.56f,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                            }
                            launch {
                                freezeGlintAnim.snapTo(0f)
                                freezeGlintAnim.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing)
                                )
                                freezeGlintAnim.snapTo(0f)
                            }
                        } else if (!card.frozen && prevFrozen) {
                            freezeGlintAnim.snapTo(0f)
                            freezeChillScale.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(stiffness = Spring.StiffnessMedium)
                            )
                        }
                        prevFrozen = card.frozen
                    }

                    val animatedScale = animateFloatAsState(
                        targetValue = targetScale,
                        animationSpec = spring(
                            dampingRatio = 0.78f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "cardScale_${card.id}"
                    )
                    val animatedAlpha = animateFloatAsState(
                        targetValue = targetAlpha,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "cardAlpha_${card.id}"
                    )
                    val flipAngle = animateFloatAsState(
                        targetValue = if (isFront && isFrontFlipped) 180f else 0f,
                        animationSpec = spring(
                            dampingRatio = 0.82f,
                            stiffness = 750f
                        ),
                        label = "cardFlip_${card.id}"
                    )
                    val showBackFace by remember(card.id) {
                        derivedStateOf { flipAngle.value > 90f }
                    }

                    val latestIsFront by rememberUpdatedState(isFront)
                    val latestIdx by rememberUpdatedState(idx)

                    val zOrder = when {
                        isDraggingThis -> 200f
                        isExitingBehind -> 15f
                        isFront -> 100f
                        else -> (100 - idx).toFloat()
                    }

                    val cardModifier = Modifier
                        .fillMaxWidth()
                        .height(cardHeight)
                        .zIndex(zOrder)
                        .graphicsLayer {
                            val activeDragX = if (isSwipingHorizontal) dragSwipeX else horizontalSwipeOffset.value
                            val swipeX = when {
                                isExitingBehind -> exitAnimX.value
                                isFront -> activeDragX
                                else -> -activeDragX * (0.05f * idx.coerceAtMost(3))
                            }
                            val dropOffsetPx = (1f - entranceProgress.value) * -dropDistancePx
                            val swipeTilt = when {
                                isExitingBehind -> (exitAnimX.value / 36f).coerceIn(-9f, 9f)
                                isFront -> (activeDragX / 32f).coerceIn(-10f, 10f)
                                else -> (-activeDragX / 90f).coerceIn(-3f, 3f)
                            }
                            val entranceScale = 0.90f + 0.10f * entranceProgress.value
                            val s = animatedScale.value * entranceScale * freezeChillScale.value
                            translationX = swipeX
                            translationY = yAnim.value + dropOffsetPx
                            scaleX = s
                            scaleY = s
                            alpha = animatedAlpha.value * entranceProgress.value.coerceIn(0f, 1f)
                            rotationZ = swipeTilt + entranceWobble.value
                            rotationY = flipAngle.value
                            cameraDistance = 14f * density.density
                        }
                        // Hold & drag modifier placed FIRST with constant key card.id so swapping across slot 0 never cancels drag
                        .pointerInput(card.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    if (latestVisibleCards.size <= 1) return@detectDragGesturesAfterLongPress
                                    if (latestHapticEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    isFrontFlipped = false
                                    draggingCardId = card.id
                                    dragAnchorYPx = yAnim.value
                                    draggingOffsetY = 0f
                                },
                                onDragEnd = {
                                    draggingCardId = null
                                    dragAnchorYPx = 0f
                                    draggingOffsetY = 0f
                                },
                                onDragCancel = {
                                    draggingCardId = null
                                    dragAnchorYPx = 0f
                                    draggingOffsetY = 0f
                                }
                            ) { change, dragAmount ->
                                val cardsList = latestVisibleCards
                                if (cardsList.size <= 1 || draggingCardId != card.id) return@detectDragGesturesAfterLongPress
                                change.consume()
                                draggingOffsetY += dragAmount.y
                                val stepPx = if (latestIsFanned) fannedStepPx else peekStepPx
                                val maxSlotFromTop = if (latestIsFanned) {
                                    cardsList.lastIndex
                                } else {
                                    min(cardsList.lastIndex, maxPeekDepth)
                                }
                                val maxVisualY = maxSlotFromTop * stepPx
                                val currentVisualY = (dragAnchorYPx + draggingOffsetY)
                                    .coerceIn(-stepPx * 0.45f, maxVisualY + stepPx * 0.45f)
                                scope.launch { yAnim.snapTo(currentVisualY) }

                                val targetSlotFromTop = (currentVisualY / stepPx).roundToInt().coerceIn(0, maxSlotFromTop)
                                val targetIdx = (maxSlotFromTop - targetSlotFromTop).coerceIn(0, cardsList.lastIndex)
                                val currentIdx = cardsList.indexOfFirst { it.id == card.id }.takeIf { it >= 0 } ?: latestIdx
                                if (currentIdx != targetIdx) {
                                    latestOnSwapPositions(currentIdx, targetIdx)
                                }
                            }
                        }
                        // Tap / double-tap with constant key card.id
                        .pointerInput(card.id) {
                            detectTapGestures(
                                onTap = {
                                    if (!latestIsFront) {
                                        latestOnBringToFront(card.id)
                                        if (latestIsFanned) latestOnSetFanned(false)
                                    }
                                },
                                onDoubleTap = {
                                    if (latestIsFront && draggingCardId == null) {
                                        isFrontFlipped = !isFrontFlipped
                                    }
                                }
                            )
                        }
                        // Horizontal swipe ALWAYS attached with constant key so index changes never disrupt pointer pipeline
                        .pointerInput(card.id, swipeThresholdPx) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (!latestIsFront || latestVisibleCards.size <= 1 || draggingCardId != null) {
                                    return@awaitEachGesture
                                }
                                var overSlop = 0f
                                val dragStart = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                                    if (draggingCardId != null) return@awaitHorizontalTouchSlopOrCancellation
                                    change.consume()
                                    overSlop = over
                                }
                                if (dragStart != null && latestIsFront && draggingCardId == null) {
                                    val velocityTracker = VelocityTracker()
                                    velocityTracker.addPosition(dragStart.uptimeMillis, dragStart.position)
                                    var didShuffle = false
                                    var lastSwipeX = horizontalSwipeOffset.value + overSlop
                                    dragSwipeX = lastSwipeX
                                    isSwipingHorizontal = true
                                    try {
                                        val completed = horizontalDrag(dragStart.id) { change ->
                                            val deltaX = change.positionChange().x
                                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                                            if (deltaX != 0f) {
                                                change.consume()
                                                lastSwipeX += deltaX
                                                dragSwipeX = lastSwipeX
                                            }
                                        }
                                        val velocityX = velocityTracker.calculateVelocity().x
                                        val finalX = lastSwipeX
                                        val enoughDistance = abs(finalX) > swipeThresholdPx
                                        val enoughFlick = abs(velocityX) > 650f && abs(finalX) > swipeThresholdPx * 0.35f
                                        if (completed && (enoughDistance || enoughFlick)) {
                                            didShuffle = true
                                            val movedCardId = card.id
                                            isSwipingHorizontal = false
                                            dragSwipeX = 0f
                                            isFrontFlipped = false
                                            activeExitJob?.cancel()
                                            activeExitJob = scope.launch {
                                                exitingCardId = movedCardId
                                                exitAnimX.snapTo(finalX)
                                                horizontalSwipeOffset.snapTo(0f)
                                                latestOnShuffleFrontToBack(movedCardId)
                                                try {
                                                    val sign = if (finalX != 0f) {
                                                        if (finalX > 0f) 1f else -1f
                                                    } else if (velocityX >= 0f) 1f else -1f
                                                    val peakClearance = (deckWidthPx * 0.46f).coerceAtLeast(195f)
                                                    if (abs(finalX) < peakClearance) {
                                                        exitAnimX.animateTo(
                                                            targetValue = sign * peakClearance,
                                                            animationSpec = tween(durationMillis = 75)
                                                        )
                                                    }
                                                    exitAnimX.animateTo(
                                                        targetValue = 0f,
                                                        animationSpec = spring(
                                                            dampingRatio = 0.85f,
                                                            stiffness = Spring.StiffnessMedium
                                                        )
                                                    )
                                                } finally {
                                                    if (exitingCardId == movedCardId) {
                                                        exitingCardId = null
                                                    }
                                                }
                                            }
                                        }
                                    } finally {
                                        if (!didShuffle) {
                                            val snapBackFrom = dragSwipeX
                                            isSwipingHorizontal = false
                                            dragSwipeX = 0f
                                            scope.launch {
                                                horizontalSwipeOffset.snapTo(snapBackFrom)
                                                horizontalSwipeOffset.animateTo(
                                                    0f,
                                                    spring(
                                                        dampingRatio = 0.78f,
                                                        stiffness = Spring.StiffnessMedium
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        .testTag("wallet_stack_card_${card.id}")

                    val isDark = VynceTheme.colors.isDark
                    val cardBrush = remember(bgColor, isDark) {
                        if (isDark) {
                            val top = lerp(bgColor, Color.White, 0.02f)
                            val bottom = lerp(bgColor, Color(0xFF0B0E14), 0.08f)
                            Brush.verticalGradient(colors = listOf(top, bgColor, bottom))
                        } else {
                            val gradientTop = lerp(bgColor, Color.White, 0.14f)
                            val gradientBottom = lerp(bgColor, Color(0xFF0A2A4A), 0.06f)
                            Brush.linearGradient(
                                colors = listOf(gradientTop, bgColor, gradientBottom)
                            )
                        }
                    }

                    val customArtwork = rememberCardArtwork(card.customImagePath)
                    val frontFgColor = if (customArtwork != null && !(isFront && showBackFace)) {
                        Color.White
                    } else {
                        fgColor
                    }

                    Surface(
                        modifier = cardModifier,
                        shape = RoundedCornerShape(24.dp),
                        color = Color.Transparent,
                        contentColor = frontFgColor,
                        shadowElevation = if (isDraggingThis) 16.dp else if (isFront) 8.dp else 2.dp,
                        border = BorderStroke(
                            if (freezeProgress > 0.1f) 1.5.dp else 1.dp,
                            if (freezeProgress > 0.05f) {
                                lerp(
                                    if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.28f),
                                    Color(0xFF93C5FD).copy(alpha = 0.85f),
                                    freezeProgress
                                )
                            } else if (isDark) {
                                Color.White.copy(alpha = 0.14f)
                            } else {
                                Color.White.copy(alpha = 0.28f)
                            }
                        )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(cardBrush)
                        ) {
                            if (isFront && showBackFace) {
                                val summary = remember(card.id, uiState.transactions) {
                                    computeCardFlowSummary(card.id, uiState.transactions)
                                }
                                WalletCardBackFace(
                                    card = card,
                                    summary = summary,
                                    uiState = uiState,
                                    fgColor = fgColor,
                                    onEditCard = onEditCard,
                                    onUpdateCardArtwork = onUpdateCardArtwork,
                                    onShowToast = onShowToast
                                )
                            } else {
                                if (customArtwork != null) {
                                    Image(
                                        bitmap = customArtwork,
                                        contentDescription = "${card.title} card design",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                if (freezeProgress > 0.01f) {
                                    CardFreezeOverlay(
                                        freezeProgress = freezeProgress,
                                        glintProgress = freezeGlintAnim.value,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                val artworkTextShadow = if (customArtwork != null) {
                                    Shadow(
                                        color = Color.Black.copy(alpha = 0.62f),
                                        offset = Offset(0f, 1.5f),
                                        blurRadius = 6f
                                    )
                                } else {
                                    null
                                }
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
                                                imageVector = vynceIcon(if (card.frozen) "lock" else card.icon),
                                                contentDescription = null,
                                                tint = frontFgColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = card.title,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    shadow = artworkTextShadow
                                                ),
                                                color = frontFgColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            AnimatedVisibility(
                                                visible = card.frozen,
                                                enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.7f, animationSpec = spring(dampingRatio = 0.62f)),
                                                exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.75f)
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = Color(0xFF0B1E38).copy(alpha = 0.80f),
                                                    border = BorderStroke(0.75.dp, Color(0xFFBAE6FD).copy(alpha = 0.65f))
                                                ) {
                                                    Text(
                                                        text = "FROZEN",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = Color(0xFFE0F2FE),
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = displayBalance,
                                            style = MonoTextStyle.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                shadow = artworkTextShadow
                                            ),
                                            color = frontFgColor,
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
                                                    text = if (card.number.isNotBlank()) "${card.category} · ${card.number}" else card.category,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        shadow = artworkTextShadow
                                                    ),
                                                    color = frontFgColor.copy(alpha = 0.90f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = Color.White.copy(alpha = 0.24f),
                                                        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.32f))
                                                    ) {
                                                        Text(
                                                            text = if (card.frozen) "Terkunci · Frozen" else card.change,
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontFeatureSettings = "tnum",
                                                                shadow = artworkTextShadow
                                                            ),
                                                            color = frontFgColor,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = "Double-tap to flip",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            shadow = artworkTextShadow
                                                        ),
                                                        color = frontFgColor.copy(alpha = 0.80f)
                                                    )
                                                }
                                            }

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
                                                color = Color.White,
                                                contentColor = Color(0xFF081624),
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
        }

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
    onEditCard: (WalletCard) -> Unit,
    onUpdateCardArtwork: (String, String) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isProcessingPhoto by remember(card.id) { mutableStateOf(false) }
    var pendingCropBitmap by remember(card.id) { mutableStateOf<Bitmap?>(null) }
    var artworkSourcePickerOpen by remember(card.id) { mutableStateOf(false) }
    var urlInputDialogOpen by remember(card.id) { mutableStateOf(false) }
    var imageUrlInput by remember(card.id) { mutableStateOf("") }
    var loadingPresetId by remember(card.id) { mutableStateOf<String?>(null) }

    DisposableEffect(card.id) {
        onDispose {
            val leftover = pendingCropBitmap
            pendingCropBitmap = null
            if (leftover != null && !leftover.isRecycled) {
                leftover.recycle()
            }
        }
    }
    val cardPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingPhoto = true
                val decoded = CardArtworkStore.decodePreviewFromUri(context, uri)
                isProcessingPhoto = false
                if (decoded != null) {
                    val prev = pendingCropBitmap
                    pendingCropBitmap = decoded
                    if (prev != null && prev !== decoded && !prev.isRecycled) {
                        prev.recycle()
                    }
                } else {
                    onShowToast("Foto kartu gagal dimuat. Coba pilih gambar lain.")
                }
            }
        }
    }

    if (artworkSourcePickerOpen) {
        AlertDialog(
            onDismissRequest = { if (loadingPresetId == null && !isProcessingPhoto) artworkSourcePickerOpen = false },
            containerColor = VynceTheme.colors.surfaceContainerLowest,
            title = {
                Text(
                    text = "Desain Kartu Bank & Foto",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Ambil desain kartu bank dari internet:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BankCardPreset.entries.forEach { preset ->
                            val loadingThis = loadingPresetId == preset.id
                            Surface(
                                onClick = {
                                    if (loadingPresetId == null && !isProcessingPhoto) {
                                        scope.launch {
                                            loadingPresetId = preset.id
                                            val result = CardArtworkStore.fetchOrRenderBankCardPreset(context, preset)
                                            loadingPresetId = null
                                            if (result != null) {
                                                artworkSourcePickerOpen = false
                                                onUpdateCardArtwork(card.id, result.path)
                                                onShowToast(
                                                    if (result.fromInternet) "Kartu ${preset.displayName} diambil dari internet."
                                                    else "Desain kartu ${preset.displayName} diterapkan (offline)."
                                                )
                                            } else {
                                                onShowToast("Gagal memuat kartu ${preset.displayName}.")
                                            }
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = Color(preset.bgStartHex),
                                contentColor = Color.White,
                                modifier = Modifier.testTag("back_bank_preset_${preset.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (loadingThis) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(13.dp),
                                            strokeWidth = 2.dp,
                                            color = Color.White
                                        )
                                    }
                                    Text(
                                        text = preset.displayName,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = {
                                artworkSourcePickerOpen = false
                                cardPhotoLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f),
                            shape = CircleShape,
                            color = VynceTheme.colors.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Galeri", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Surface(
                            onClick = {
                                artworkSourcePickerOpen = false
                                urlInputDialogOpen = true
                            },
                            modifier = Modifier.weight(1f),
                            shape = CircleShape,
                            color = VynceTheme.colors.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("URL Internet", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { if (loadingPresetId == null) artworkSourcePickerOpen = false }
                ) {
                    Text("Tutup")
                }
            }
        )
    }

    if (urlInputDialogOpen) {
        AlertDialog(
            onDismissRequest = { if (!isProcessingPhoto) urlInputDialogOpen = false },
            containerColor = VynceTheme.colors.surfaceContainerLowest,
            title = { Text("Ambil foto kartu dari URL", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = imageUrlInput,
                    onValueChange = { imageUrlInput = it },
                    label = { Text("URL gambar (https://...)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isProcessingPhoto && CardArtworkStore.isSafeHttpsImageUrl(imageUrlInput),
                    onClick = {
                        val url = imageUrlInput.trim()
                        scope.launch {
                            isProcessingPhoto = true
                            val decoded = CardArtworkStore.decodePreviewFromUrl(context, url)
                            isProcessingPhoto = false
                            if (decoded != null) {
                                urlInputDialogOpen = false
                                val prev = pendingCropBitmap
                                pendingCropBitmap = decoded
                                if (prev != null && prev !== decoded && !prev.isRecycled) {
                                    prev.recycle()
                                }
                            } else {
                                onShowToast("Gagal mengunduh gambar dari URL. Pastikan link HTTPS valid & terhubung internet.")
                            }
                        }
                    }
                ) {
                    Text(if (isProcessingPhoto) "Mengunduh..." else "Ambil")
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!isProcessingPhoto) urlInputDialogOpen = false }) {
                    Text("Batal")
                }
            }
        )
    }

    CardPhotoCropModal(
        sourceBitmap = pendingCropBitmap,
        isSaving = isProcessingPhoto,
        onCancel = {
            val toRecycle = pendingCropBitmap
            pendingCropBitmap = null
            if (toRecycle != null && !toRecycle.isRecycled) {
                toRecycle.recycle()
            }
        },
        onConfirmCrop = { zoom, panX, panY, vw, vh ->
            val targetBitmap = pendingCropBitmap ?: return@CardPhotoCropModal
            scope.launch {
                isProcessingPhoto = true
                val savedPath = CardArtworkStore.saveCroppedBitmap(
                    context = context,
                    source = targetBitmap,
                    zoom = zoom,
                    panX = panX,
                    panY = panY,
                    viewportWidthPx = vw,
                    viewportHeightPx = vh
                )
                isProcessingPhoto = false
                pendingCropBitmap = null
                if (!targetBitmap.isRecycled) {
                    targetBitmap.recycle()
                }
                if (!savedPath.isNullOrBlank()) {
                    onUpdateCardArtwork(card.id, savedPath)
                    onShowToast("Foto kartu berhasil diperbarui.")
                } else {
                    onShowToast("Foto kartu gagal disimpan. Coba pilih gambar lain.")
                }
            }
        }
    )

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
                    text = if (card.number.isNotBlank()) "${card.number} · Double-tap untuk ke depan"
                    else "Double-tap untuk ke depan",
                    style = MaterialTheme.typography.labelSmall,
                    color = fgColor.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { onEditCard(card) },
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("wallet_card_edit_button_${card.id}"),
                    shape = CircleShape,
                    color = fgColor.copy(alpha = 0.22f),
                    contentColor = fgColor,
                    border = BorderStroke(0.8.dp, fgColor.copy(alpha = 0.28f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("edit"),
                            contentDescription = "Edit ${card.title}",
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                Surface(
                    onClick = {
                        if (!isProcessingPhoto) {
                            artworkSourcePickerOpen = true
                        }
                    },
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("wallet_card_photo_button_${card.id}"),
                    shape = CircleShape,
                    color = fgColor.copy(alpha = 0.18f),
                    contentColor = fgColor,
                    border = BorderStroke(0.8.dp, fgColor.copy(alpha = 0.24f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("image"),
                            contentDescription = "Tambah atau ganti foto kartu",
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = when {
                                isProcessingPhoto -> "..."
                                card.customImagePath.isNotBlank() -> "Ganti"
                                else -> "Foto"
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                if (card.customImagePath.isNotBlank()) {
                    Surface(
                        onClick = { onUpdateCardArtwork(card.id, "") },
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("wallet_card_photo_remove_${card.id}"),
                        shape = CircleShape,
                        color = fgColor.copy(alpha = 0.18f),
                        contentColor = fgColor,
                        border = BorderStroke(0.8.dp, fgColor.copy(alpha = 0.24f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = vynceIcon("delete_outline"),
                                contentDescription = "Hapus foto kartu",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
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
internal fun PortfolioMixCard(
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

@Composable
private fun CardFreezeOverlay(
    freezeProgress: Float,
    glintProgress: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val p = freezeProgress.coerceIn(0f, 1f)
        if (p <= 0.01f) return@Canvas

        val w = size.width
        val h = size.height
        val frostOrigin = Offset(w * 0.88f, h * 0.18f)
        val maxRadius = kotlin.math.hypot(w.toDouble(), h.toDouble()).toFloat() * (0.28f + 0.95f * p)

        // Spreading crystalline ice tint from top-right corner across the card
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFE0F2FE).copy(alpha = 0.28f * p),
                    Color(0xFF93C5FD).copy(alpha = 0.22f * p),
                    Color(0xFF1E3A5F).copy(alpha = 0.14f * p),
                    Color.Transparent
                ),
                center = frostOrigin,
                radius = maxRadius.coerceAtLeast(1f)
            ),
            radius = maxRadius,
            center = frostOrigin
        )

        // Subtle frosted rim & corner ice crystals
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFBAE6FD).copy(alpha = 0.18f * p),
                    Color.Transparent,
                    Color(0xFF7DD3FC).copy(alpha = 0.14f * p)
                )
            )
        )

        // Draw crisp 6-branch ice crystal in top-right and smaller shard in bottom-left
        val crystalStroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        val crystalAlpha = (p * 0.72f).coerceIn(0f, 1f)
        val crystalColor = Color(0xFFE0F2FE).copy(alpha = crystalAlpha)

        fun drawSnowCrystal(center: Offset, armLen: Float) {
            if (armLen <= 2f) return
            for (i in 0 until 6) {
                val angle = (i * 60.0) * PI / 180.0
                val dx = cos(angle).toFloat()
                val dy = sin(angle).toFloat()
                val end = Offset(center.x + dx * armLen, center.y + dy * armLen)
                drawLine(color = crystalColor, start = center, end = end, strokeWidth = crystalStroke.width, cap = StrokeCap.Round)
                // Side barbs at 62% along each arm
                val branchBase = Offset(center.x + dx * armLen * 0.62f, center.y + dy * armLen * 0.62f)
                val barbLen = armLen * 0.28f
                val leftA = angle + 0.58
                val rightA = angle - 0.58
                drawLine(
                    color = crystalColor,
                    start = branchBase,
                    end = Offset(branchBase.x + cos(leftA).toFloat() * barbLen, branchBase.y + sin(leftA).toFloat() * barbLen),
                    strokeWidth = (crystalStroke.width * 0.78f),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = crystalColor,
                    start = branchBase,
                    end = Offset(branchBase.x + cos(rightA).toFloat() * barbLen, branchBase.y + sin(rightA).toFloat() * barbLen),
                    strokeWidth = (crystalStroke.width * 0.78f),
                    cap = StrokeCap.Round
                )
            }
        }

        drawSnowCrystal(Offset(w * 0.87f, h * 0.26f), 26.dp.toPx() * p)
        drawSnowCrystal(Offset(w * 0.13f, h * 0.78f), 16.dp.toPx() * p)

        // One-shot diagonal ice glint sweep when freezing activates
        if (glintProgress in 0.01f..0.99f) {
            val sweepX = -w * 0.3f + (w * 1.6f) * glintProgress
            val glintPath = Path().apply {
                moveTo(sweepX, 0f)
                lineTo(sweepX + w * 0.22f, 0f)
                lineTo(sweepX - w * 0.08f, h)
                lineTo(sweepX - w * 0.30f, h)
                close()
            }
            val glintAlpha = sin(glintProgress * PI).toFloat().coerceIn(0f, 1f) * 0.36f
            drawPath(
                path = glintPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFFE0F2FE).copy(alpha = glintAlpha),
                        Color.Transparent
                    ),
                    startX = (sweepX - w * 0.3f),
                    endX = (sweepX + w * 0.25f)
                )
            )
        }
    }
}
