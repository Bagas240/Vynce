package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.model.SubscriptionItem
import com.example.model.SubscriptionStatus
import com.example.model.evaluateSubscriptionStatus
import com.example.ui.VynceUiState
import com.example.ui.components.SubscriptionBrandLogo
import com.example.ui.components.VyncePrimaryButton
import com.example.ui.components.VynceSurfaceCard
import com.example.ui.components.iosPressScale
import com.example.ui.components.resolveSubscriptionCardStyle
import com.example.ui.components.vynceIcon
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.VynceTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min

@Composable
internal fun SubscriptionDeck(
    visibleSubscriptions: List<SubscriptionItem>,
    isFanned: Boolean,
    uiState: VynceUiState,
    onSetFanned: (Boolean) -> Unit,
    onBringToFront: (String) -> Unit,
    onShuffleFrontToBack: (String) -> Unit,
    onSwapPositions: (Int, Int) -> Unit,
    onRenewSubscription: (SubscriptionItem) -> Unit,
    onEditSubscription: (SubscriptionItem) -> Unit,
    onToggleActive: (SubscriptionItem) -> Unit,
    onRequestAdd: () -> Unit
) {
    if (visibleSubscriptions.isEmpty()) {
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
                    text = "Belum ada kartu langganan",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Catat langganan Spotify, YouTube, Apple Music, Google Drive, atau layanan lainnya untuk memantau tanggal expired & tagihan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                VyncePrimaryButton(
                    text = "Tambah langganan pertama",
                    containerColor = VynceTheme.colors.accent,
                    contentColor = VynceTheme.colors.onAccent,
                    onClick = onRequestAdd,
                    modifier = Modifier.testTag("subscriptions_empty_add_button")
                )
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
    val maxPeekDepth = min(visibleSubscriptions.lastIndex, 3)
    val dropDistancePx = remember(density) { with(density) { 28.dp.toPx() } }
    val swipeThresholdPx = remember(density) { with(density) { 76.dp.toPx() } }
    val peekStepPx = remember(density) { with(density) { peekStep.toPx() } }
    val fannedStepPx = remember(density) { with(density) { fannedStep.toPx() } }

    val latestVisibleSubs by rememberUpdatedState(visibleSubscriptions)
    val latestIsFanned by rememberUpdatedState(isFanned)
    val latestOnSetFanned by rememberUpdatedState(onSetFanned)
    val latestOnBringToFront by rememberUpdatedState(onBringToFront)
    val latestOnShuffleFrontToBack by rememberUpdatedState(onShuffleFrontToBack)
    val latestOnSwapPositions by rememberUpdatedState(onSwapPositions)
    val latestHapticEnabled by rememberUpdatedState(uiState.settings.hapticFeedback)

    val frontSubId = visibleSubscriptions.first().id
    var isFrontFlipped by remember(frontSubId) { mutableStateOf(false) }
    var draggingSubId by remember { mutableStateOf<String?>(null) }
    var draggingOffsetY by remember { mutableFloatStateOf(0f) }

    val horizontalSwipeOffset = remember { Animatable(0f) }
    var isSwipingHorizontal by remember { mutableStateOf(false) }
    var dragSwipeX by remember { mutableFloatStateOf(0f) }
    var verticalPullDelta by remember { mutableFloatStateOf(0f) }
    var deckWidthPx by remember { mutableFloatStateOf(0f) }
    var exitingSubId by remember { mutableStateOf<String?>(null) }
    var activeExitJob by remember { mutableStateOf<Job?>(null) }
    val exitAnimX = remember { Animatable(0f) }

    LaunchedEffect(frontSubId) {
        if (!isSwipingHorizontal) {
            dragSwipeX = 0f
            horizontalSwipeOffset.snapTo(0f)
        }
    }

    val totalHeightTarget = if (isFanned) {
        (visibleSubscriptions.lastIndex * fannedStep.value).dp + cardHeight
    } else {
        (maxPeekDepth * peekStep.value).dp + cardHeight
    }

    val animatedTotalHeight by animateDpAsState(
        targetValue = totalHeightTarget,
        animationSpec = spring(
            dampingRatio = 0.80f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "subDeckHeight"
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
            visibleSubscriptions.forEachIndexed { idx, sub ->
                val isFront = idx == 0
                val isDraggingThis = draggingSubId == sub.id
                val isExitingBehind = exitingSubId == sub.id
                if (!isFanned && idx > maxPeekDepth && !isExitingBehind && !isDraggingThis) {
                    return@forEachIndexed
                }

                key(sub.id) {
                    val brand = sub.resolvedBrand
                    val style = resolveSubscriptionCardStyle(brand = brand, fallbackColorKey = sub.color)
                    val statusInfo = remember(sub.expiryDate, sub.active) {
                        evaluateSubscriptionStatus(sub)
                    }

                    val entranceProgress = remember(sub.id) { Animatable(0f) }
                    val entranceWobble = remember(sub.id) { Animatable(0f) }
                    LaunchedEffect(sub.id) {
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
                            entranceWobble.snapTo(4.0f * dir)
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
                        val visualSlotFromTop = visibleSubscriptions.lastIndex - idx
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
                        !sub.active -> 0.84f
                        isFanned || isFront -> 1f
                        idx > maxPeekDepth -> 0f
                        else -> (1f - idx * 0.06f).coerceAtLeast(0.78f)
                    }

                    val animatedYPx = animateFloatAsState(
                        targetValue = targetYPx,
                        animationSpec = spring(
                            dampingRatio = 0.78f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "subY_${sub.id}"
                    )
                    val animatedScale = animateFloatAsState(
                        targetValue = targetScale,
                        animationSpec = spring(
                            dampingRatio = 0.76f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "subScale_${sub.id}"
                    )
                    val animatedAlpha = animateFloatAsState(
                        targetValue = targetAlpha,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "subAlpha_${sub.id}"
                    )
                    val animatedElevation by animateDpAsState(
                        targetValue = if (isDraggingThis) 16.dp else if (isFront) 8.dp else 2.dp,
                        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium),
                        label = "subElev_${sub.id}"
                    )
                    val flipAngle = animateFloatAsState(
                        targetValue = if (isFront && isFrontFlipped) 180f else 0f,
                        animationSpec = spring(
                            dampingRatio = 0.80f,
                            stiffness = 780f
                        ),
                        label = "subFlip_${sub.id}"
                    )
                    val showBackFace by remember(sub.id) {
                        derivedStateOf { flipAngle.value > 90f }
                    }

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
                            val dragY = if (isDraggingThis) draggingOffsetY else 0f
                            val dropOffsetPx = (1f - entranceProgress.value) * -dropDistancePx
                            val swipeTilt = when {
                                isExitingBehind -> (exitAnimX.value / 36f).coerceIn(-9f, 9f)
                                isFront -> (activeDragX / 32f).coerceIn(-10f, 10f)
                                else -> (-activeDragX / 90f).coerceIn(-3f, 3f)
                            }
                            val entranceScale = 0.90f + 0.10f * entranceProgress.value
                            val s = animatedScale.value * entranceScale
                            translationX = swipeX
                            translationY = animatedYPx.value + dragY + dropOffsetPx
                            scaleX = s
                            scaleY = s
                            alpha = animatedAlpha.value * entranceProgress.value.coerceIn(0f, 1f)
                            rotationZ = swipeTilt + entranceWobble.value
                            rotationY = flipAngle.value
                            cameraDistance = 14f * density.density
                        }
                        .pointerInput(sub.id, isFront) {
                            detectTapGestures(
                                onTap = if (!isFront) {
                                    {
                                        latestOnBringToFront(sub.id)
                                        if (latestIsFanned) latestOnSetFanned(false)
                                    }
                                } else null,
                                onDoubleTap = if (isFront) {
                                    {
                                        isFrontFlipped = !isFrontFlipped
                                    }
                                } else null
                            )
                        }
                        .then(
                            if (isFront && visibleSubscriptions.size > 1) {
                                Modifier.pointerInput(sub.id, swipeThresholdPx) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        var overSlop = 0f
                                        val dragStart = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                                            change.consume()
                                            overSlop = over
                                        }
                                        if (dragStart != null) {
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
                                                    val movedSubId = sub.id
                                                    isSwipingHorizontal = false
                                                    dragSwipeX = 0f
                                                    isFrontFlipped = false
                                                    activeExitJob?.cancel()
                                                    activeExitJob = scope.launch {
                                                        exitingSubId = movedSubId
                                                        exitAnimX.snapTo(finalX)
                                                        horizontalSwipeOffset.snapTo(0f)
                                                        latestOnShuffleFrontToBack(movedSubId)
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
                                                            if (exitingSubId == movedSubId) {
                                                                exitingSubId = null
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
                            } else {
                                Modifier
                            }
                        )
                        .pointerInput(sub.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    if (latestVisibleSubs.size <= 1) return@detectDragGesturesAfterLongPress
                                    if (latestHapticEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    draggingSubId = sub.id
                                    draggingOffsetY = 0f
                                },
                                onDragEnd = {
                                    val finalPull = draggingOffsetY
                                    val pullToFrontPx = with(density) { (if (latestIsFanned) 86.dp else 44.dp).toPx() }
                                    val currentIdx = latestVisibleSubs.indexOfFirst { it.id == sub.id }
                                    if (currentIdx > 0 && finalPull > pullToFrontPx) {
                                        latestOnBringToFront(sub.id)
                                    }
                                    draggingSubId = null
                                    draggingOffsetY = 0f
                                },
                                onDragCancel = {
                                    draggingSubId = null
                                    draggingOffsetY = 0f
                                }
                            ) { change, dragAmount ->
                                val subsList = latestVisibleSubs
                                if (subsList.size <= 1) return@detectDragGesturesAfterLongPress
                                change.consume()
                                draggingOffsetY += dragAmount.y
                                val stepPx = with(density) { (if (latestIsFanned) 58.dp else 28.dp).toPx() }
                                val currentVisibleIndex = subsList.indexOfFirst { it.id == sub.id }
                                if (currentVisibleIndex >= 0) {
                                    if (draggingOffsetY < -stepPx && currentVisibleIndex < subsList.lastIndex) {
                                        latestOnSwapPositions(currentVisibleIndex, currentVisibleIndex + 1)
                                        draggingOffsetY += stepPx
                                    } else if (draggingOffsetY > stepPx && currentVisibleIndex > 0) {
                                        latestOnSwapPositions(currentVisibleIndex, currentVisibleIndex - 1)
                                        draggingOffsetY -= stepPx
                                    }
                                }
                            }
                        }
                        .testTag("subscription_stack_card_${sub.id}")

                    Surface(
                        modifier = cardModifier,
                        shape = RoundedCornerShape(24.dp),
                        color = Color.Transparent,
                        contentColor = style.fgColor,
                        shadowElevation = animatedElevation,
                        border = BorderStroke(1.dp, style.borderColor)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(style.brush)
                        ) {
                            if (isFront && showBackFace) {
                                SubscriptionCardBackFace(
                                    sub = sub,
                                    uiState = uiState,
                                    fgColor = style.fgColor,
                                    onEdit = { onEditSubscription(sub) },
                                    onRenew = { onRenewSubscription(sub) },
                                    onToggleActive = { onToggleActive(sub) }
                                )
                            } else {
                                val badgeBg by animateColorAsState(
                                    targetValue = when (statusInfo.status) {
                                        SubscriptionStatus.OVERDUE -> Color(0xFFDC2626)
                                        SubscriptionStatus.DUE_TODAY -> Color(0xFFD97706)
                                        SubscriptionStatus.DUE_SOON -> Color(0xFFF59E0B)
                                        else -> style.pillBg
                                    },
                                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                    label = "subBadgeBg_${sub.id}"
                                )
                                val badgeFg by animateColorAsState(
                                    targetValue = when (statusInfo.status) {
                                        SubscriptionStatus.OVERDUE,
                                        SubscriptionStatus.DUE_TODAY -> Color.White
                                        SubscriptionStatus.DUE_SOON -> Color(0xFF1F1300)
                                        else -> style.fgColor
                                    },
                                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                    label = "subBadgeFg_${sub.id}"
                                )

                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(20.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            SubscriptionBrandLogo(
                                                brand = brand,
                                                size = 38.dp,
                                                onBrandCard = true
                                            )
                                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                Text(
                                                    text = sub.name,
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = style.fgColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = buildString {
                                                        if (sub.planLabel.isNotBlank()) {
                                                            append(sub.planLabel)
                                                            append(" · ")
                                                        }
                                                        append(sub.cycle.label)
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = style.fgColor.copy(alpha = 0.80f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        Surface(
                                            shape = CircleShape,
                                            color = badgeBg,
                                            border = BorderStroke(0.5.dp, badgeFg.copy(alpha = 0.25f))
                                        ) {
                                            Text(
                                                text = statusInfo.badgeText,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = badgeFg,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    if (isFront) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Bottom
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    verticalAlignment = Alignment.Bottom
                                                ) {
                                                    Text(
                                                        text = uiState.formatMoney(sub.amount),
                                                        style = MaterialTheme.typography.headlineSmall.copy(
                                                            fontWeight = FontWeight.Bold,
                                                            fontFeatureSettings = "tnum"
                                                        ),
                                                        color = style.fgColor,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = sub.cycle.shortLabel,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = style.fgColor.copy(alpha = 0.84f),
                                                        modifier = Modifier.padding(bottom = 3.dp)
                                                    )
                                                }
                                                Text(
                                                    text = "Mulai ${sub.subscribedDate} · Expired ${sub.expiryDate}",
                                                    style = MonoTextStyle,
                                                    color = style.fgColor.copy(alpha = 0.86f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            val renewInteraction = remember { MutableInteractionSource() }
                                            Surface(
                                                onClick = { onRenewSubscription(sub) },
                                                interactionSource = renewInteraction,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .size(42.dp)
                                                    .iosPressScale(renewInteraction, 0.90f)
                                                    .testTag("subscription_card_renew_button_${sub.id}"),
                                                shape = CircleShape,
                                                color = Color.White,
                                                contentColor = Color(0xFF081624),
                                                shadowElevation = 2.dp
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = vynceIcon("autorenew"),
                                                        contentDescription = "Perpanjang ${sub.name}",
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
                    "Ketuk kartu untuk bawa ke depan · Tahan & tarik turun untuk pindah depan"
                } else {
                    "Tahan kartu belakang & tarik turun ke depan · Double-tap untuk balik"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (visibleSubscriptions.size > 1 && !isFanned) {
                Text(
                    text = "1 / ${visibleSubscriptions.size}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun SubscriptionCardBackFace(
    sub: SubscriptionItem,
    uiState: VynceUiState,
    fgColor: Color,
    onEdit: () -> Unit,
    onRenew: () -> Unit,
    onToggleActive: () -> Unit
) {
    val walletName = remember(sub.walletCardId, uiState.cards) {
        uiState.cards.firstOrNull { it.id == sub.walletCardId }?.title ?: "Belum tertaut ke kartu"
    }
    val statusInfo = remember(sub.expiryDate, sub.active) {
        evaluateSubscriptionStatus(sub)
    }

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
                    text = "${sub.name} · Info & Expired",
                    style = MaterialTheme.typography.labelMedium,
                    color = fgColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${statusInfo.detailText} · Double-tap kembali",
                    style = MaterialTheme.typography.labelSmall,
                    color = fgColor.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onEdit,
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("subscription_back_edit_${sub.id}"),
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
                            contentDescription = "Edit ${sub.name}",
                            modifier = Modifier.size(14.dp)
                        )
                        Text("Edit", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Surface(
                    onClick = onRenew,
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("subscription_back_renew_${sub.id}"),
                    shape = CircleShape,
                    color = fgColor.copy(alpha = 0.20f),
                    contentColor = fgColor,
                    border = BorderStroke(0.8.dp, fgColor.copy(alpha = 0.28f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("autorenew"),
                            contentDescription = "Perpanjang ${sub.name}",
                            modifier = Modifier.size(14.dp)
                        )
                        Text("Bayar", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Mulai langganan: ${sub.subscribedDate}",
                    style = MaterialTheme.typography.labelSmall,
                    color = fgColor.copy(alpha = 0.90f)
                )
                Text(
                    text = "Sumber bayar: $walletName · ${if (sub.autoRenew) "Auto-renew" else "Manual"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = fgColor.copy(alpha = 0.84f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                onClick = onToggleActive,
                modifier = Modifier
                    .height(30.dp)
                    .testTag("subscription_back_toggle_${sub.id}"),
                shape = CircleShape,
                color = fgColor.copy(alpha = 0.16f),
                contentColor = fgColor,
                border = BorderStroke(0.8.dp, fgColor.copy(alpha = 0.24f))
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (sub.active) "Jeda" else "Aktifkan",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            HorizontalDivider(color = fgColor.copy(alpha = 0.20f))
            Text(
                text = sub.notes.ifBlank { "Ketuk Edit untuk ubah tanggal langganan, expired, atau paket." },
                style = MaterialTheme.typography.labelSmall,
                color = fgColor.copy(alpha = 0.80f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
