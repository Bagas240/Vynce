package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VynceTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun Modifier.iosPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "iosPressScale"
    )
    return this.graphicsLayer {
        val s = scale.value
        scaleX = s
        scaleY = s
    }
}

/**
 * Animates width fraction during the layout pass only so parent composables
 * do not recompose on every animation frame.
 */
fun Modifier.fractionalWidth(
    fractionState: State<Float>,
    minFraction: Float = 0f
): Modifier = this.layout { measurable, constraints ->
    if (!constraints.hasBoundedWidth) {
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
    } else {
        val fraction = fractionState.value.coerceIn(minFraction, 1f)
        val targetWidth = (constraints.maxWidth * fraction).roundToInt()
            .coerceIn(constraints.minWidth, constraints.maxWidth)
        val placeable = measurable.measure(
            constraints.copy(minWidth = targetWidth, maxWidth = targetWidth)
        )
        layout(placeable.width, placeable.height) {
            placeable.placeRelative(0, 0)
        }
    }
}

/**
 * Animates height fraction during the layout pass only so parent composables
 * do not recompose on every animation frame.
 */
fun Modifier.fractionalHeight(
    fractionState: State<Float>,
    minFraction: Float = 0f
): Modifier = this.layout { measurable, constraints ->
    if (!constraints.hasBoundedHeight) {
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
    } else {
        val fraction = fractionState.value.coerceIn(minFraction, 1f)
        val targetHeight = (constraints.maxHeight * fraction).roundToInt()
            .coerceIn(constraints.minHeight, constraints.maxHeight)
        val placeable = measurable.measure(
            constraints.copy(minHeight = targetHeight, maxHeight = targetHeight)
        )
        layout(placeable.width, placeable.height) {
            placeable.placeRelative(0, 0)
        }
    }
}

/**
 * Event-driven one-shot spring entrance animation on GPU render layer.
 * Executes once per mount with zero idle CPU/battery wakeups after settling.
 */
@Composable
fun Modifier.vynceStaggeredReveal(index: Int = 0): Modifier {
    val progress = remember { Animatable(0f) }
    val density = LocalDensity.current
    val initialShiftPx = remember(density) { with(density) { 18.dp.toPx() } }

    LaunchedEffect(Unit) {
        if (index > 0) {
            delay((index.coerceAtMost(6) * 42L))
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    return this.graphicsLayer {
        val t = progress.value
        val s = 0.95f + 0.05f * t
        alpha = t.coerceIn(0f, 1f)
        scaleX = s
        scaleY = s
        translationY = (1f - t) * initialShiftPx
    }
}

/**
 * Playful card entrance with spring drop + subtle damped tilt/wobble so cards
 * visibly settle into place when navigating across tabs.
 */
@Composable
fun Modifier.vynceCardWobbleReveal(
    index: Int = 0,
    triggerKey: Any = Unit
): Modifier {
    val progress = remember(triggerKey) { Animatable(0f) }
    val wobble = remember(triggerKey) { Animatable(0f) }
    val density = LocalDensity.current
    val initialShiftPx = remember(density) { with(density) { 22.dp.toPx() } }
    val sign = if (index % 2 == 0) 1f else -1f

    LaunchedEffect(triggerKey) {
        if (index > 0) {
            delay((index.coerceAtMost(6) * 50L))
        }
        launch {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        launch {
            wobble.snapTo(2.8f * sign)
            wobble.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.38f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    return this.graphicsLayer {
        val t = progress.value
        val s = 0.92f + 0.08f * t
        alpha = t.coerceIn(0f, 1f)
        scaleX = s
        scaleY = s
        translationY = (1f - t) * initialShiftPx
        rotationZ = wobble.value
    }
}

@Composable
fun VynceSurfaceCard(
    modifier: Modifier = Modifier,
    containerColor: Color = VynceTheme.colors.surfaceContainerLowest,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    cornerRadius: Int = 20,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        Column(content = content)
    }
}

@Composable
fun VynceHeroCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = VynceTheme.colors.isDark
    val base = VynceTheme.colors.heroContainer
    val heroBrush = remember(base, isDark) {
        Brush.linearGradient(
            colors = if (isDark) {
                listOf(
                    lerp(base, Color(0xFF284D76), 0.25f),
                    base,
                    lerp(base, Color(0xFF112134), 0.35f)
                )
            } else {
                listOf(
                    lerp(base, Color.White, 0.10f),
                    base,
                    lerp(base, Color(0xFF0A2B52), 0.08f)
                )
            }
        )
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        contentColor = VynceTheme.colors.onHeroContainer,
        border = BorderStroke(
            1.dp,
            if (isDark) MaterialTheme.colorScheme.outlineVariant
            else Color.White.copy(alpha = 0.24f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(heroBrush)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            content = content
        )
    }
}

@Composable
fun VyncePillTabRow(
    items: List<Pair<String, String>>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "tab"
) {
    val selectedIndex = items.indexOfFirst { it.first == selectedId }.coerceAtLeast(0)
    val count = items.size.coerceAtLeast(1)
    var innerWidthPx by remember { mutableIntStateOf(0) }

    BoxWithConstraints(
        modifier = modifier
            .clip(CircleShape)
            .background(VynceTheme.colors.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .padding(4.dp)
            .onSizeChanged { innerWidthPx = it.width }
    ) {
        val segmentWidth = maxWidth / count
        val targetXPx = if (count > 0) (innerWidthPx.toFloat() / count) * selectedIndex else 0f
        val animatedXPx = animateFloatAsState(
            targetValue = targetXPx,
            animationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "pillTabIndicatorX"
        )

        Box(
            modifier = Modifier
                .graphicsLayer { translationX = animatedXPx.value }
                .width(segmentWidth)
                .height(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (id, label) ->
                val selected = id == selectedId
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .iosPressScale(interaction, 0.95f)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Tab
                        ) { onSelect(id) }
                        .padding(horizontal = 8.dp)
                        .testTag("${tagPrefix}_$id"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun VynceModalHeader(
    title: String,
    onClose: () -> Unit,
    closeTag: String,
    trailingAction: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            trailingAction?.invoke()
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(VynceTheme.colors.surfaceContainerLow)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    .testTag(closeTag)
            ) {
                Icon(
                    imageVector = vynceIcon("close"),
                    contentDescription = "Close",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun VynceSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.onPrimaryContainer,
            checkedTrackColor = MaterialTheme.colorScheme.primaryContainer,
            uncheckedThumbColor = VynceTheme.colors.surfaceContainerLowest,
            uncheckedTrackColor = VynceTheme.colors.surfaceContainerHigh,
            uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant
        )
    )
}

@Composable
fun VyncePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    enabled: Boolean = true
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .iosPressScale(interaction, 0.97f),
        shape = CircleShape,
        color = if (enabled) containerColor else containerColor.copy(alpha = 0.5f),
        contentColor = contentColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        }
    }
}
