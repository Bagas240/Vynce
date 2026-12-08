package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import com.example.model.PotTransaction
import com.example.model.SavingPot
import com.example.ui.VynceUiState
import com.example.ui.components.VyncePrimaryButton
import com.example.ui.components.VynceSurfaceCard
import com.example.ui.components.fractionalWidth
import com.example.ui.components.iosPressScale
import com.example.ui.components.vynceIcon
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.VynceTheme
import com.example.ui.theme.containerAndContentColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
internal fun SavingPotDeck(
    visiblePots: List<SavingPot>,
    potTransactions: List<PotTransaction>,
    isFanned: Boolean,
    uiState: VynceUiState,
    onSetFanned: (Boolean) -> Unit,
    onBringToFront: (String) -> Unit,
    onShuffleFrontToBack: (String) -> Unit,
    onSwapPositions: (Int, Int) -> Unit,
    onTopUpPot: (SavingPot) -> Unit,
    onEditPot: (SavingPot) -> Unit,
    onOpenPotHistory: (SavingPot) -> Unit,
    onRequestAddPot: () -> Unit
) {
    if (visiblePots.isEmpty()) {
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
                    text = "Belum ada target tabungan",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Buat pot tabungan pertamamu untuk memantau progres, riwayat setoran, dan bayar otomatis bulanan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                VyncePrimaryButton(
                    text = "Buat target tabungan",
                    containerColor = VynceTheme.colors.accent,
                    contentColor = VynceTheme.colors.onAccent,
                    onClick = onRequestAddPot,
                    modifier = Modifier.testTag("savings_empty_add_button")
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
    val maxPeekDepth = min(visiblePots.lastIndex, 3)

    val latestVisiblePots by rememberUpdatedState(visiblePots)
    val latestIsFanned by rememberUpdatedState(isFanned)
    val latestOnSetFanned by rememberUpdatedState(onSetFanned)
    val latestOnBringToFront by rememberUpdatedState(onBringToFront)
    val latestOnShuffleFrontToBack by rememberUpdatedState(onShuffleFrontToBack)
    val latestOnSwapPositions by rememberUpdatedState(onSwapPositions)
    val latestHapticEnabled by rememberUpdatedState(uiState.settings.hapticFeedback)

    val frontPotId = visiblePots.first().id
    var isFrontFlipped by remember(frontPotId) { mutableStateOf(false) }
    var draggingPotId by remember { mutableStateOf<String?>(null) }
    var draggingOffsetY by remember { mutableFloatStateOf(0f) }

    val horizontalSwipeOffset = remember { Animatable(0f) }
    var isSwipingHorizontal by remember { mutableStateOf(false) }
    var dragSwipeX by remember { mutableFloatStateOf(0f) }
    var verticalPullDelta by remember { mutableFloatStateOf(0f) }
    var deckWidthPx by remember { mutableFloatStateOf(0f) }
    var exitingPotId by remember { mutableStateOf<String?>(null) }
    var activeExitJob by remember { mutableStateOf<Job?>(null) }
    val exitAnimX = remember { Animatable(0f) }

    LaunchedEffect(frontPotId) {
        if (!isSwipingHorizontal) {
            dragSwipeX = 0f
            horizontalSwipeOffset.snapTo(0f)
        }
    }

    val totalHeightTarget = if (isFanned) {
        (visiblePots.lastIndex * fannedStep.value).dp + cardHeight
    } else {
        (maxPeekDepth * peekStep.value).dp + cardHeight
    }

    val animatedTotalHeight by animateDpAsState(
        targetValue = totalHeightTarget,
        animationSpec = spring(
            dampingRatio = 0.80f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "savingsDeckHeight"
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
            visiblePots.forEachIndexed { idx, pot ->
                val isFront = idx == 0
                val isDraggingThis = draggingPotId == pot.id
                val isExitingBehind = exitingPotId == pot.id
                if (!isFanned && idx > maxPeekDepth && !isExitingBehind && !isDraggingThis) {
                    return@forEachIndexed
                }
                key(pot.id) {
                    val (bgColor, fgColor) = pot.accentColor.containerAndContentColors()
                    val pct = min(100, ((pot.saved / pot.goal.coerceAtLeast(1.0)) * 100.0).roundToInt())
                    val progressState = animateFloatAsState(
                        targetValue = (pot.saved / pot.goal.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f),
                        animationSpec = spring(
                            dampingRatio = 0.74f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "potDeckProgress_${pot.id}"
                    )

                    val entranceProgress = remember(pot.id) { Animatable(0f) }
                    val entranceWobble = remember(pot.id) { Animatable(0f) }
                    LaunchedEffect(pot.id) {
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

                    val targetYPx = with(density) {
                        if (isFanned) {
                            val visualSlotFromTop = visiblePots.lastIndex - idx
                            (visualSlotFromTop * fannedStep.value).dp.toPx()
                        } else {
                            val clampedDepth = min(idx, maxPeekDepth)
                            ((maxPeekDepth - clampedDepth) * peekStep.value).dp.toPx()
                        }
                    }

                    val targetScale = when {
                        isDraggingThis -> 1.03f
                        isFanned -> 1f
                        else -> (1f - min(idx, maxPeekDepth) * 0.036f).coerceAtLeast(0.86f)
                    }

                    val targetAlpha = when {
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
                        label = "potCardY_${pot.id}"
                    )
                    val animatedScale = animateFloatAsState(
                        targetValue = targetScale,
                        animationSpec = spring(
                            dampingRatio = 0.78f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "potCardScale_${pot.id}"
                    )
                    val animatedAlpha = animateFloatAsState(
                        targetValue = targetAlpha,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "potCardAlpha_${pot.id}"
                    )
                    val flipAngle = animateFloatAsState(
                        targetValue = if (isFront && isFrontFlipped) 180f else 0f,
                        animationSpec = spring(
                            dampingRatio = 0.82f,
                            stiffness = 750f
                        ),
                        label = "potCardFlip_${pot.id}"
                    )
                    val showBackFace by remember(pot.id) {
                        derivedStateOf { flipAngle.value > 90f }
                    }

                    val zOrder = when {
                        isDraggingThis -> 200f
                        isExitingBehind -> 15f
                        isFront -> 100f
                        else -> (100 - idx).toFloat()
                    }
                    val dropDistancePx = remember(density) { with(density) { 28.dp.toPx() } }
                    val swipeThresholdPx = remember(density) { with(density) { 76.dp.toPx() } }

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
                        .pointerInput(pot.id, isFront) {
                            detectTapGestures(
                                onTap = if (!isFront) {
                                    {
                                        latestOnBringToFront(pot.id)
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
                            if (isFront && visiblePots.size > 1) {
                                Modifier.pointerInput(pot.id, swipeThresholdPx) {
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
                                                    val movedPotId = pot.id
                                                    isSwipingHorizontal = false
                                                    dragSwipeX = 0f
                                                    isFrontFlipped = false
                                                    activeExitJob?.cancel()
                                                    activeExitJob = scope.launch {
                                                        exitingPotId = movedPotId
                                                        exitAnimX.snapTo(finalX)
                                                        horizontalSwipeOffset.snapTo(0f)
                                                        latestOnShuffleFrontToBack(movedPotId)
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
                                                            if (exitingPotId == movedPotId) {
                                                                exitingPotId = null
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
                        .pointerInput(pot.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    if (latestVisiblePots.size <= 1) return@detectDragGesturesAfterLongPress
                                    if (latestHapticEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    draggingPotId = pot.id
                                    draggingOffsetY = 0f
                                },
                                onDragEnd = {
                                    val finalPull = draggingOffsetY
                                    val pullToFrontPx = with(density) { (if (latestIsFanned) 86.dp else 44.dp).toPx() }
                                    val currentIdx = latestVisiblePots.indexOfFirst { it.id == pot.id }
                                    if (currentIdx > 0 && finalPull > pullToFrontPx) {
                                        latestOnBringToFront(pot.id)
                                    }
                                    draggingPotId = null
                                    draggingOffsetY = 0f
                                },
                                onDragCancel = {
                                    draggingPotId = null
                                    draggingOffsetY = 0f
                                }
                            ) { change, dragAmount ->
                                val potsList = latestVisiblePots
                                if (potsList.size <= 1) return@detectDragGesturesAfterLongPress
                                change.consume()
                                draggingOffsetY += dragAmount.y
                                val stepPx = with(density) { (if (latestIsFanned) 58.dp else 28.dp).toPx() }
                                val currentVisibleIndex = potsList.indexOfFirst { it.id == pot.id }
                                if (currentVisibleIndex >= 0) {
                                    if (draggingOffsetY < -stepPx && currentVisibleIndex < potsList.lastIndex) {
                                        latestOnSwapPositions(currentVisibleIndex, currentVisibleIndex + 1)
                                        draggingOffsetY += stepPx
                                    } else if (draggingOffsetY > stepPx && currentVisibleIndex > 0) {
                                        latestOnSwapPositions(currentVisibleIndex, currentVisibleIndex - 1)
                                        draggingOffsetY -= stepPx
                                    }
                                }
                            }
                        }
                        .testTag("savings_stack_card_${pot.id}")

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

                    Surface(
                        modifier = cardModifier,
                        shape = RoundedCornerShape(24.dp),
                        color = Color.Transparent,
                        contentColor = fgColor,
                        shadowElevation = if (isDraggingThis) 14.dp else if (isFront) 8.dp else 2.dp,
                        border = BorderStroke(1.dp, if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.28f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(cardBrush)
                        ) {
                            if (isFront && showBackFace) {
                                val recentHistory = remember(pot.id, potTransactions) {
                                    potTransactions.filter { it.potId == pot.id }.take(2)
                                }
                                SavingPotBackFace(
                                    pot = pot,
                                    recentHistory = recentHistory,
                                    uiState = uiState,
                                    fgColor = fgColor,
                                    onEditPot = { onEditPot(pot) },
                                    onTopUpPot = { onTopUpPot(pot) },
                                    onOpenHistory = { onOpenPotHistory(pot) }
                                )
                            } else {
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
                                                imageVector = vynceIcon(pot.icon),
                                                contentDescription = null,
                                                tint = fgColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = pot.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = fgColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (pot.autoSaveEnabled) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = Color.White.copy(alpha = 0.24f),
                                                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.34f))
                                                ) {
                                                    Text(
                                                        text = "AUTO",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = fgColor,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.White.copy(alpha = 0.24f),
                                            border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.32f))
                                        ) {
                                            Text(
                                                text = "$pct%",
                                                style = MonoTextStyle.copy(fontWeight = FontWeight.SemiBold),
                                                color = fgColor,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    if (isFront) {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(8.dp)
                                                    .clip(CircleShape)
                                                    .background(fgColor.copy(alpha = 0.22f))
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fractionalWidth(progressState, minFraction = if (pot.saved > 0.0) 0.04f else 0f)
                                                        .fillMaxHeight()
                                                        .clip(CircleShape)
                                                        .background(fgColor.copy(alpha = 0.94f))
                                                )
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.Bottom
                                            ) {
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(
                                                        text = "${uiState.formatMoney(pot.saved)} / ${uiState.formatMoney(pot.goal)}",
                                                        style = MonoTextStyle.copy(fontWeight = FontWeight.SemiBold),
                                                        color = fgColor,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${pot.targetDate} · Double-tap untuk balik",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = fgColor.copy(alpha = 0.84f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }

                                                val historyInteraction = remember { MutableInteractionSource() }
                                                Surface(
                                                    onClick = { onOpenPotHistory(pot) },
                                                    interactionSource = historyInteraction,
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .size(42.dp)
                                                        .iosPressScale(historyInteraction, 0.90f)
                                                        .testTag("savings_card_history_button_${pot.id}"),
                                                    shape = CircleShape,
                                                    color = Color.White,
                                                    contentColor = Color(0xFF081624),
                                                    shadowElevation = 2.dp
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = vynceIcon("receipt_long"),
                                                            contentDescription = "Riwayat ${pot.name}",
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
                    "Ketuk kartu untuk bawa ke depan · Tahan & geser untuk urutkan"
                } else {
                    "Tarik ke bawah untuk bentangkan · Geser kartu depan · Tahan untuk urutkan"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (visiblePots.size > 1 && !isFanned) {
                Text(
                    text = "1 / ${visiblePots.size}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun SavingPotBackFace(
    pot: SavingPot,
    recentHistory: List<PotTransaction>,
    uiState: VynceUiState,
    fgColor: Color,
    onEditPot: () -> Unit,
    onTopUpPot: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val sourceTitle = remember(pot.autoSaveSourceCardId, uiState.cards) {
        uiState.cards.firstOrNull { it.id == pot.autoSaveSourceCardId }?.title
    }
    val remaining = (pot.goal - pot.saved).coerceAtLeast(0.0)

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
                    text = "${pot.name} · Info & Riwayat",
                    style = MaterialTheme.typography.labelMedium,
                    color = fgColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Sisa target ${uiState.formatMoney(remaining)} · Double-tap untuk ke depan",
                    style = MaterialTheme.typography.labelSmall,
                    color = fgColor.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onEditPot,
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("savings_card_edit_button_${pot.id}"),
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
                            contentDescription = "Edit ${pot.name}",
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                Surface(
                    onClick = onTopUpPot,
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("savings_card_topup_button_${pot.id}"),
                    shape = CircleShape,
                    color = fgColor.copy(alpha = 0.18f),
                    contentColor = fgColor,
                    border = BorderStroke(0.8.dp, fgColor.copy(alpha = 0.24f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("add"),
                            contentDescription = "Top up ${pot.name}",
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Isi",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                Surface(
                    onClick = onOpenHistory,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("savings_back_history_button_${pot.id}"),
                    shape = CircleShape,
                    color = fgColor.copy(alpha = 0.18f),
                    contentColor = fgColor,
                    border = BorderStroke(0.8.dp, fgColor.copy(alpha = 0.24f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = vynceIcon("receipt_long"),
                            contentDescription = "Lihat semua riwayat ${pot.name}",
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        Text(
            text = if (pot.autoSaveEnabled) {
                val src = sourceTitle?.let { " dari $it" }.orEmpty()
                "Auto-pay aktif: ${uiState.formatMoney(pot.autoSaveMonthly)}/bln$src"
            } else {
                "Auto-pay bulanan nonaktif · Ketuk Edit untuk mengatur"
            },
            style = MaterialTheme.typography.labelSmall,
            color = fgColor.copy(alpha = 0.90f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            HorizontalDivider(color = fgColor.copy(alpha = 0.18f))
            if (recentHistory.isEmpty()) {
                Text(
                    text = "Belum ada riwayat setoran tercatat untuk pot ini.",
                    style = MaterialTheme.typography.labelSmall,
                    color = fgColor.copy(alpha = 0.78f),
                    maxLines = 1
                )
            } else {
                recentHistory.forEach { ptx ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${ptx.title} · ${ptx.timestamp}",
                            style = MaterialTheme.typography.labelSmall,
                            color = fgColor.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        Text(
                            text = "+${uiState.formatMoney(ptx.amount)}",
                            style = MonoTextStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = fgColor
                        )
                    }
                }
            }
        }
    }
}
