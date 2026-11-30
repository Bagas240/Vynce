package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.GenZAvatarBadge
import com.example.ui.components.GenZMint
import com.example.ui.components.GenZSky
import com.example.ui.components.iosPressScale
import com.example.ui.components.vynceIcon
import com.example.ui.theme.VynceTheme
import kotlin.math.roundToInt

private val WHITESPACE_REGEX = Regex("\\s+")

internal fun computeInitials(rawName: String): String? {
    val parts = rawName.trim().split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
    if (parts.isEmpty()) return null
    return if (parts.size == 1) {
        parts[0].take(2).uppercase()
    } else {
        "${parts.first().first()}${parts.last().first()}".uppercase()
    }
}

@Composable
internal fun ModernAuthInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    leadingIcon: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    helperText: String? = null,
    isValid: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    testTag: String
) {
    var focused by remember { mutableStateOf(false) }

    val focusScale by animateFloatAsState(
        targetValue = if (focused) 1.012f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "authInputScale"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            focused -> MaterialTheme.colorScheme.primary
            isValid -> GenZMint.copy(alpha = 0.85f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "authInputBorder"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (focused || isValid) 1.8.dp else 1.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "authInputBorderWidth"
    )
    val containerColor by animateColorAsState(
        targetValue = if (focused) {
            VynceTheme.colors.surfaceContainerLowest
        } else if (VynceTheme.colors.isDark) {
            VynceTheme.colors.surfaceContainerLow.copy(alpha = 0.90f)
        } else {
            VynceTheme.colors.surfaceContainerLowest.copy(alpha = 0.92f)
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "authInputBg"
    )

    Column(
        modifier = Modifier.graphicsLayer {
            scaleX = focusScale
            scaleY = focusScale
        },
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 0.9.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = if (focused) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )

            AnimatedVisibility(
                visible = isValid,
                enter = scaleIn(spring(dampingRatio = 0.6f)) + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(VynceTheme.colors.success.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = vynceIcon("check"),
                            contentDescription = "Valid",
                            tint = VynceTheme.colors.success,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                    Text(
                        text = "Ready",
                        style = MaterialTheme.typography.labelSmall,
                        color = VynceTheme.colors.success
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = containerColor,
            border = BorderStroke(borderWidth, borderColor),
            shadowElevation = if (focused) 6.dp else 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (focused) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            else VynceTheme.colors.surfaceContainerLow
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    leadingIcon()
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.50f)
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = keyboardOptions,
                        keyboardActions = keyboardActions,
                        modifier = modifier
                            .fillMaxWidth()
                            .onFocusChanged { focused = it.isFocused }
                            .testTag(testTag)
                    )
                }

                AnimatedVisibility(
                    visible = value.isNotEmpty(),
                    enter = scaleIn() + fadeIn(),
                    exit = scaleOut() + fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(VynceTheme.colors.surfaceContainer)
                            .clickable { onValueChange("") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = vynceIcon("close"),
                            contentDescription = "Clear",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        if (helperText != null) {
            Text(
                text = helperText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp)
            )
        }
    }
}

@Composable
internal fun ErrorBanner(
    message: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

@Composable
internal fun StepCounterBadge(current: Int, total: Int) {
    Surface(
        shape = CircleShape,
        color = VynceTheme.colors.surfaceContainerLowest.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    ) {
        Text(
            text = "0$current / 0$total",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
internal fun OnboardingStepIndicator(
    activeIndex: Int,
    totalSteps: Int = 3,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(totalSteps) { index ->
            val active = index <= activeIndex
            val barColor by animateColorAsState(
                targetValue = if (active) MaterialTheme.colorScheme.primary
                else VynceTheme.colors.surfaceContainerHigh,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "stepBarColor_$index"
            )
            Box(
                modifier = Modifier
                    .weight(if (index == activeIndex) 1.6f else 1f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}

@Composable
internal fun ModernPrimaryCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailingIconName: String? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val containerColor by animateColorAsState(
        targetValue = if (enabled) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "ctaContainerColor"
    )
    val contentColor by animateColorAsState(
        targetValue = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.60f),
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "ctaContentColor"
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .iosPressScale(interaction, 0.96f),
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        contentColor = contentColor,
        shadowElevation = if (enabled) 6.dp else 0.dp
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold
                )
            )
            if (trailingIconName != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = vynceIcon(trailingIconName),
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
internal fun PinEntryScaffold(
    topBar: (@Composable () -> Unit)?,
    profileCardName: String?,
    profileCardHandle: String?,
    avatarInitials: String,
    avatarBitmap: ImageBitmap?,
    onPickAvatarPhoto: (() -> Unit)?,
    badgeIconName: String?,
    title: String,
    subtitle: String,
    pinLength: Int,
    shakeOffsetPx: Float,
    errorText: String?,
    actionLabel: String,
    actionEnabled: Boolean,
    keypadEnabled: Boolean = true,
    onDigit: (String) -> Unit,
    onClear: () -> Unit,
    onBackspace: () -> Unit,
    onAction: () -> Unit,
    actionTag: String,
    footer: (@Composable () -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (topBar != null) {
                topBar()
            } else {
                Spacer(modifier = Modifier.height(6.dp))
            }

            if (!profileCardName.isNullOrBlank() || !profileCardHandle.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = VynceTheme.colors.surfaceContainerLowest.copy(alpha = 0.88f),
                    border = BorderStroke(
                        1.dp,
                        Brush.horizontalGradient(
                            listOf(
                                GenZMint.copy(alpha = 0.55f),
                                GenZSky.copy(alpha = 0.55f)
                            )
                        )
                    ),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier.padding(start = 8.dp, end = 16.dp, top = 7.dp, bottom = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GenZAvatarBadge(
                            initials = avatarInitials,
                            avatarBitmap = avatarBitmap,
                            size = 46.dp,
                            cornerRadius = 16.dp,
                            fontSize = 16.sp,
                            showCameraBadge = onPickAvatarPhoto != null,
                            onClick = onPickAvatarPhoto
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            if (!profileCardName.isNullOrBlank()) {
                                Text(
                                    text = profileCardName,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!profileCardHandle.isNullOrBlank()) {
                                Text(
                                    text = profileCardHandle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else if (badgeIconName != null) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(VynceTheme.colors.surfaceContainer)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            RoundedCornerShape(18.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = vynceIcon(badgeIconName),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 27.sp,
                        lineHeight = 33.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Surface(
                shape = CircleShape,
                color = VynceTheme.colors.surfaceContainerLowest.copy(alpha = 0.90f),
                border = BorderStroke(
                    1.2.dp,
                    if (pinLength >= 4) GenZMint.copy(alpha = 0.7f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                ),
                shadowElevation = 2.dp,
                modifier = Modifier.offset { IntOffset(shakeOffsetPx.roundToInt(), 0) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(6) { idx ->
                        val filled = idx < pinLength
                        val dotScale by animateFloatAsState(
                            targetValue = if (filled) 1.25f else 0.85f,
                            animationSpec = spring(
                                dampingRatio = 0.50f,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "pinDotScale_$idx"
                        )
                        val dotColor by animateColorAsState(
                            targetValue = if (filled) MaterialTheme.colorScheme.primary
                            else VynceTheme.colors.surfaceContainerHighest,
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "pinDotColor_$idx"
                        )
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .graphicsLayer {
                                    scaleX = dotScale
                                    scaleY = dotScale
                                }
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }
            }

            if (errorText != null) {
                Text(
                    text = errorText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("pin_lock_error")
                )
            } else {
                Text(
                    text = when {
                        pinLength == 0 -> "4 to 6 digits"
                        pinLength < 4 -> "${4 - pinLength} more digit${if (4 - pinLength == 1) "" else "s"} needed"
                        else -> "$pinLength digits ready"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (pinLength >= 4) VynceTheme.colors.success
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
        ) {
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("clear", "0", "backspace")
            )
            rows.forEach { rowKeys ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowKeys.forEach { key ->
                        when (key) {
                            "clear" -> KeypadActionTextButton(
                                label = "Clear",
                                enabled = keypadEnabled && pinLength > 0,
                                onClick = onClear,
                                tag = "pin_key_clear"
                            )
                            "backspace" -> KeypadIconButton(
                                iconName = "backspace",
                                contentDescription = "Delete digit",
                                enabled = keypadEnabled && pinLength > 0,
                                onClick = onBackspace,
                                tag = "pin_key_backspace"
                            )
                            else -> KeypadDigitButton(
                                label = key,
                                enabled = keypadEnabled && pinLength < 6,
                                onClick = { onDigit(key) },
                                tag = "pin_key_$key"
                            )
                        }
                    }
                }
            }

            ModernPrimaryCta(
                text = actionLabel,
                enabled = actionEnabled,
                onClick = onAction,
                modifier = Modifier
                    .widthIn(max = 264.dp)
                    .padding(top = 6.dp)
                    .testTag(actionTag)
            )

            footer?.invoke()
        }
    }
}

@Composable
private fun KeypadDigitButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val interaction = remember { MutableInteractionSource() }
    val bgColor = if (VynceTheme.colors.isDark) {
        VynceTheme.colors.surfaceContainerLow.copy(alpha = 0.90f)
    } else {
        VynceTheme.colors.surfaceContainerLowest.copy(alpha = 0.92f)
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        modifier = Modifier
            .size(72.dp)
            .iosPressScale(interaction, 0.86f)
            .testTag(tag),
        shape = CircleShape,
        color = bgColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        tonalElevation = if (VynceTheme.colors.isDark) 0.dp else 1.dp,
        shadowElevation = if (VynceTheme.colors.isDark) 0.dp else 2.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
            )
        }
    }
}

@Composable
private fun KeypadActionTextButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        modifier = Modifier
            .size(72.dp)
            .iosPressScale(interaction, 0.90f)
            .testTag(tag),
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            )
        }
    }
}

@Composable
private fun KeypadIconButton(
    iconName: String,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        modifier = Modifier
            .size(72.dp)
            .iosPressScale(interaction, 0.90f)
            .testTag(tag),
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = vynceIcon(iconName),
                contentDescription = contentDescription,
                tint = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
