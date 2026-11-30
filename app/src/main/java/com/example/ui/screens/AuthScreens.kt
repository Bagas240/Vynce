package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.UserProfile
import com.example.ui.components.iosPressScale
import com.example.ui.components.vynceIcon
import com.example.ui.theme.VynceTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SplashScreen() {
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        settled = true
    }

    val logoScale by animateFloatAsState(
        targetValue = if (settled) 1f else 0.88f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "splashLogoScale"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (settled) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "splashAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VynceTheme.backgroundBrush)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.graphicsLayer {
                scaleX = logoScale
                scaleY = logoScale
                alpha = contentAlpha
            },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Box(
                modifier = Modifier.size(112.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(112.dp)
                        .clip(RoundedCornerShape(34.dp))
                        .background(VynceTheme.colors.accent.copy(alpha = 0.08f))
                )
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(VynceTheme.colors.heroContainer)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(28.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(VynceTheme.colors.accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "V",
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = VynceTheme.colors.accent
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Vynce",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Personal wealth, simplified",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private enum class OnboardingStep(val order: Int) {
    IDENTITY(0),
    CREATE_PIN(1),
    CONFIRM_PIN(2)
}

@Composable
fun OnboardingScreen(
    hapticEnabled: Boolean = true,
    onComplete: (name: String, username: String, pin: String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current

    var step by remember { mutableStateOf(OnboardingStep.IDENTITY) }
    var name by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var identityError by remember { mutableStateOf<String?>(null) }

    var draftPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    val shakeOffset = remember { Animatable(0f) }
    val usernameFocusRequester = remember { FocusRequester() }

    val trimmedName = name.trim()
    val cleanedUsername = username.trim().removePrefix("@").replace(" ", "")
    val initials = remember(trimmedName) { computeInitials(trimmedName) }

    fun triggerHaptic() {
        if (hapticEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    suspend fun playErrorShake() {
        listOf(-18f, 18f, -12f, 12f, -6f, 0f).forEach { target ->
            shakeOffset.animateTo(
                targetValue = target,
                animationSpec = spring(stiffness = Spring.StiffnessHigh)
            )
        }
    }

    fun submitIdentity() {
        focusManager.clearFocus()
        when {
            trimmedName.isEmpty() -> {
                identityError = "Please enter your full name."
            }
            cleanedUsername.length < 3 -> {
                identityError = "Username must be at least 3 characters."
            }
            else -> {
                identityError = null
                draftPin = ""
                confirmPin = ""
                pinError = null
                step = OnboardingStep.CREATE_PIN
            }
        }
    }

    if (step != OnboardingStep.IDENTITY) {
        BackHandler {
            when (step) {
                OnboardingStep.CONFIRM_PIN -> {
                    confirmPin = ""
                    pinError = null
                    step = OnboardingStep.CREATE_PIN
                }
                OnboardingStep.CREATE_PIN -> {
                    draftPin = ""
                    pinError = null
                    step = OnboardingStep.IDENTITY
                }
                OnboardingStep.IDENTITY -> Unit
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VynceTheme.backgroundBrush)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        val slideSpec = spring<IntOffset>(
            dampingRatio = 0.86f,
            stiffness = Spring.StiffnessMediumLow
        )

        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val forward = targetState.order >= initialState.order
                (slideInHorizontally(animationSpec = slideSpec) { w ->
                    if (forward) w / 4 else -w / 4
                } + fadeIn(spring(stiffness = Spring.StiffnessMedium))).togetherWith(
                    slideOutHorizontally(animationSpec = slideSpec) { w ->
                        if (forward) -w / 5 else w / 5
                    } + fadeOut(spring(stiffness = Spring.StiffnessMedium))
                )
            },
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxSize(),
            label = "onboardingStepTransition"
        ) { currentStep ->
            when (currentStep) {
                OnboardingStep.IDENTITY -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OnboardingStepIndicator(
                                    activeIndex = 0,
                                    totalSteps = 3,
                                    modifier = Modifier.weight(1f)
                                )
                                StepCounterBadge(current = 1, total = 3)
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Set up your profile",
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontSize = 30.sp,
                                        lineHeight = 36.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tell us what to call you and pick a handle in case you ever need to reset your PIN.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Live interactive identity preview card
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = if (VynceTheme.colors.isDark) {
                                    VynceTheme.colors.surfaceContainerLow
                                } else {
                                    VynceTheme.colors.surfaceContainerLowest
                                },
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AnimatedContent(
                                            targetState = initials ?: "V",
                                            transitionSpec = {
                                                (scaleIn(spring(dampingRatio = 0.7f)) + fadeIn()) togetherWith
                                                    (scaleOut() + fadeOut())
                                            },
                                            label = "avatarInitialsPreview"
                                        ) { badgeText ->
                                            Text(
                                                text = badgeText,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = trimmedName.ifEmpty { "Your name" },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (trimmedName.isNotEmpty()) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (cleanedUsername.isNotEmpty()) "@$cleanedUsername" else "@username",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (cleanedUsername.length >= 3) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    AnimatedVisibility(
                                        visible = trimmedName.isNotEmpty() && cleanedUsername.length >= 3,
                                        enter = scaleIn(spring(dampingRatio = 0.65f)) + fadeIn(),
                                        exit = scaleOut() + fadeOut()
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(VynceTheme.colors.success.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = vynceIcon("check"),
                                                contentDescription = "Profile ready",
                                                tint = VynceTheme.colors.success,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                ModernAuthInput(
                                    value = name,
                                    onValueChange = {
                                        name = it
                                        identityError = null
                                    },
                                    label = "Full name",
                                    placeholder = "Nadia Rahman",
                                    leadingIcon = {
                                        Icon(
                                            imageVector = vynceIcon("person"),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    isValid = trimmedName.isNotEmpty(),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Words,
                                        imeAction = ImeAction.Next
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onNext = { usernameFocusRequester.requestFocus() }
                                    ),
                                    testTag = "onboarding_name_input"
                                )

                                ModernAuthInput(
                                    value = username,
                                    onValueChange = { next ->
                                        username = next.filter { !it.isWhitespace() }
                                        identityError = null
                                    },
                                    label = "Recovery username",
                                    placeholder = "nadia_r",
                                    helperText = "Used only if you forget your PIN and need to reset it.",
                                    leadingIcon = {
                                        Text(
                                            text = "@",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    isValid = cleanedUsername.length >= 3,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Ascii,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { submitIdentity() }
                                    ),
                                    modifier = Modifier.focusRequester(usernameFocusRequester),
                                    testTag = "onboarding_username_input"
                                )

                                AnimatedVisibility(visible = identityError != null) {
                                    identityError?.let { msg ->
                                        ErrorBanner(
                                            message = msg,
                                            modifier = Modifier.testTag("onboarding_error_text")
                                        )
                                    }
                                }
                            }
                        }

                        ModernPrimaryCta(
                            text = "Continue",
                            enabled = trimmedName.isNotEmpty() && cleanedUsername.length >= 3,
                            trailingIconName = "chevron_right",
                            onClick = ::submitIdentity,
                            modifier = Modifier
                                .padding(top = 24.dp, bottom = 8.dp)
                                .testTag("onboarding_continue_button")
                        )
                    }
                }

                OnboardingStep.CREATE_PIN, OnboardingStep.CONFIRM_PIN -> {
                    val isConfirm = currentStep == OnboardingStep.CONFIRM_PIN
                    val currentPin = if (isConfirm) confirmPin else draftPin

                    PinEntryScaffold(
                        topBar = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        if (isConfirm) {
                                            confirmPin = ""
                                            pinError = null
                                            step = OnboardingStep.CREATE_PIN
                                        } else {
                                            draftPin = ""
                                            pinError = null
                                            step = OnboardingStep.IDENTITY
                                        }
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (VynceTheme.colors.isDark) {
                                                VynceTheme.colors.surfaceContainerLow
                                            } else {
                                                VynceTheme.colors.surfaceContainerLowest
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                                            CircleShape
                                        )
                                        .testTag("onboarding_pin_back_button")
                                ) {
                                    Icon(
                                        imageVector = vynceIcon("arrow_back"),
                                        contentDescription = "Back",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                OnboardingStepIndicator(
                                    activeIndex = if (isConfirm) 2 else 1,
                                    totalSteps = 3,
                                    modifier = Modifier.weight(1f)
                                )
                                StepCounterBadge(
                                    current = if (isConfirm) 3 else 2,
                                    total = 3
                                )
                            }
                        },
                        avatarInitials = null,
                        badgeIconName = if (isConfirm) "verified_user" else "lock",
                        handleChip = if (cleanedUsername.isNotBlank()) "@$cleanedUsername" else null,
                        title = if (isConfirm) "Confirm your PIN" else "Create a PIN",
                        subtitle = if (isConfirm) {
                            "Re-enter the same PIN to finish setting up Vynce."
                        } else {
                            "Pick 4 to 6 digits to keep your wallet private."
                        },
                        pinLength = currentPin.length,
                        shakeOffsetPx = shakeOffset.value,
                        errorText = pinError,
                        actionLabel = if (isConfirm) "Finish setup" else "Continue",
                        actionEnabled = currentPin.length in 4..6,
                        onDigit = { digit ->
                            triggerHaptic()
                            pinError = null
                            if (isConfirm) {
                                if (confirmPin.length < 6) confirmPin += digit
                            } else {
                                if (draftPin.length < 6) draftPin += digit
                            }
                        },
                        onClear = {
                            triggerHaptic()
                            pinError = null
                            if (isConfirm) confirmPin = "" else draftPin = ""
                        },
                        onBackspace = {
                            triggerHaptic()
                            pinError = null
                            if (isConfirm) {
                                if (confirmPin.isNotEmpty()) confirmPin = confirmPin.dropLast(1)
                            } else {
                                if (draftPin.isNotEmpty()) draftPin = draftPin.dropLast(1)
                            }
                        },
                        onAction = {
                            if (!isConfirm) {
                                confirmPin = ""
                                pinError = null
                                step = OnboardingStep.CONFIRM_PIN
                            } else {
                                if (confirmPin == draftPin) {
                                    onComplete(trimmedName, cleanedUsername, draftPin)
                                } else {
                                    confirmPin = ""
                                    pinError = "PINs didn't match. Please try again."
                                    scope.launch { playErrorShake() }
                                }
                            }
                        },
                        actionTag = if (isConfirm) "onboarding_submit_button" else "onboarding_pin_next_button",
                        footer = null
                    )
                }
            }
        }
    }
}

@Composable
private fun ModernAuthInput(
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

    val borderColor by animateColorAsState(
        targetValue = when {
            focused -> MaterialTheme.colorScheme.primary
            isValid -> VynceTheme.colors.success.copy(alpha = 0.45f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "authInputBorder"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (focused) 1.75.dp else 1.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "authInputBorderWidth"
    )
    val containerColor by animateColorAsState(
        targetValue = if (focused) {
            VynceTheme.colors.surfaceContainerLowest
        } else if (VynceTheme.colors.isDark) {
            VynceTheme.colors.surfaceContainerLow
        } else {
            VynceTheme.colors.surfaceContainerLowest
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "authInputBg"
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (focused) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp)
        )

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = containerColor,
            border = BorderStroke(borderWidth, borderColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VynceTheme.colors.surfaceContainerLow),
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium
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
                modifier = Modifier.padding(start = 4.dp)
            )
        }
    }
}

@Composable
private fun ErrorBanner(
    message: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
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
private fun StepCounterBadge(current: Int, total: Int) {
    Surface(
        shape = CircleShape,
        color = VynceTheme.colors.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Text(
            text = "$current / $total",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun OnboardingStepIndicator(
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
                    .weight(if (index == activeIndex) 1.4f else 1f)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun ModernPrimaryCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailingIconName: String? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val containerColor by animateColorAsState(
        targetValue = if (enabled) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "ctaContainerColor"
    )
    val contentColor by animateColorAsState(
        targetValue = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.65f),
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "ctaContentColor"
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .iosPressScale(interaction, 0.97f),
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold
                )
            )
            if (trailingIconName != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = vynceIcon(trailingIconName),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private enum class PinRecoveryStep {
    ENTER_PIN,
    VERIFY_USERNAME,
    SET_NEW_PIN,
    CONFIRM_NEW_PIN
}

@Composable
fun PinLockScreen(
    profile: UserProfile,
    hapticEnabled: Boolean,
    onVerifyPin: suspend (String) -> Boolean,
    onVerifyUsername: suspend (String) -> Boolean,
    onResetPin: suspend (String, String) -> Boolean
) {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current

    var mode by remember { mutableStateOf(PinRecoveryStep.ENTER_PIN) }
    var enteredPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }

    var recoveryUsername by remember { mutableStateOf("") }
    var verifiedUsername by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmNewPin by remember { mutableStateOf("") }
    var recoveryError by remember { mutableStateOf<String?>(null) }

    val shakeOffset = remember { Animatable(0f) }

    fun triggerHaptic() {
        if (hapticEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    suspend fun playErrorShake() {
        listOf(-18f, 18f, -12f, 12f, -6f, 0f).forEach { target ->
            shakeOffset.animateTo(
                targetValue = target,
                animationSpec = spring(stiffness = Spring.StiffnessHigh)
            )
        }
    }

    if (mode != PinRecoveryStep.ENTER_PIN) {
        BackHandler {
            when (mode) {
                PinRecoveryStep.CONFIRM_NEW_PIN -> {
                    confirmNewPin = ""
                    recoveryError = null
                    mode = PinRecoveryStep.SET_NEW_PIN
                }
                PinRecoveryStep.SET_NEW_PIN -> {
                    newPin = ""
                    recoveryError = null
                    mode = PinRecoveryStep.VERIFY_USERNAME
                }
                PinRecoveryStep.VERIFY_USERNAME -> {
                    recoveryError = null
                    mode = PinRecoveryStep.ENTER_PIN
                }
                PinRecoveryStep.ENTER_PIN -> Unit
            }
        }
    }

    fun submitPin(pinToCheck: String) {
        if (isVerifying || pinToCheck.length < 4) return
        scope.launch {
            isVerifying = true
            val ok = onVerifyPin(pinToCheck)
            isVerifying = false
            if (!ok) {
                enteredPin = ""
                pinError = "Incorrect PIN. Try again or tap Forgot PIN."
                playErrorShake()
            }
        }
    }

    fun submitRecoveryUsername() {
        val candidate = recoveryUsername.trim().removePrefix("@")
        if (candidate.isEmpty()) return
        focusManager.clearFocus()
        scope.launch {
            val matched = onVerifyUsername(candidate)
            if (matched) {
                verifiedUsername = candidate
                newPin = ""
                confirmNewPin = ""
                recoveryError = null
                mode = PinRecoveryStep.SET_NEW_PIN
            } else {
                recoveryError = "No account matches @$candidate."
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VynceTheme.backgroundBrush)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                    fadeOut(spring(stiffness = Spring.StiffnessMediumLow))
            },
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxSize(),
            label = "pinLockModeTransition"
        ) { currentMode ->
            when (currentMode) {
                PinRecoveryStep.ENTER_PIN -> {
                    PinEntryScaffold(
                        topBar = null,
                        avatarInitials = profile.initials,
                        badgeIconName = null,
                        handleChip = if (profile.username.isNotBlank()) "@${profile.username}" else null,
                        title = profile.name.ifBlank { "Unlock Vynce" },
                        subtitle = "Enter your PIN to continue",
                        pinLength = enteredPin.length,
                        shakeOffsetPx = shakeOffset.value,
                        errorText = pinError,
                        actionLabel = if (isVerifying) "Checking..." else "Unlock",
                        actionEnabled = enteredPin.length in 4..6 && !isVerifying,
                        onDigit = { digit ->
                            triggerHaptic()
                            if (!isVerifying && enteredPin.length < 6) {
                                enteredPin += digit
                                pinError = null
                            }
                        },
                        onClear = {
                            triggerHaptic()
                            enteredPin = ""
                            pinError = null
                        },
                        onBackspace = {
                            triggerHaptic()
                            if (enteredPin.isNotEmpty()) {
                                enteredPin = enteredPin.dropLast(1)
                                pinError = null
                            }
                        },
                        onAction = { submitPin(enteredPin) },
                        actionTag = "pin_unlock_button",
                        footer = {
                            TextButton(
                                onClick = {
                                    recoveryUsername = ""
                                    recoveryError = null
                                    mode = PinRecoveryStep.VERIFY_USERNAME
                                },
                                modifier = Modifier.testTag("pin_forgot_button")
                            ) {
                                Text(
                                    text = "Forgot PIN?",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    )
                }

                PinRecoveryStep.VERIFY_USERNAME -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                            IconButton(
                                onClick = {
                                    recoveryError = null
                                    mode = PinRecoveryStep.ENTER_PIN
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (VynceTheme.colors.isDark) {
                                            VynceTheme.colors.surfaceContainerLow
                                        } else {
                                            VynceTheme.colors.surfaceContainerLowest
                                        }
                                    )
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                                        CircleShape
                                    )
                            ) {
                                Icon(
                                    imageVector = vynceIcon("arrow_back"),
                                    contentDescription = "Back to PIN",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Recover your PIN",
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontSize = 30.sp,
                                        lineHeight = 36.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Enter the username you chose during setup to verify your profile and set a new PIN.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            ModernAuthInput(
                                value = recoveryUsername,
                                onValueChange = { next ->
                                    recoveryUsername = next.filter { !it.isWhitespace() }
                                    recoveryError = null
                                },
                                label = "Username",
                                placeholder = "your_username",
                                leadingIcon = {
                                    Text(
                                        text = "@",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                },
                                isValid = recoveryUsername.trim().removePrefix("@").length >= 3,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Ascii,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { submitRecoveryUsername() }
                                ),
                                testTag = "recovery_username_input"
                            )

                            AnimatedVisibility(visible = recoveryError != null) {
                                recoveryError?.let { msg ->
                                    ErrorBanner(
                                        message = msg,
                                        modifier = Modifier.testTag("recovery_username_error")
                                    )
                                }
                            }
                        }

                        ModernPrimaryCta(
                            text = "Continue",
                            enabled = recoveryUsername.trim().isNotEmpty(),
                            trailingIconName = "chevron_right",
                            onClick = ::submitRecoveryUsername,
                            modifier = Modifier
                                .padding(top = 24.dp, bottom = 8.dp)
                                .testTag("recovery_verify_username_button")
                        )
                    }
                }

                PinRecoveryStep.SET_NEW_PIN, PinRecoveryStep.CONFIRM_NEW_PIN -> {
                    val isConfirm = currentMode == PinRecoveryStep.CONFIRM_NEW_PIN
                    val activePin = if (isConfirm) confirmNewPin else newPin

                    PinEntryScaffold(
                        topBar = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Start
                            ) {
                                IconButton(
                                    onClick = {
                                        if (isConfirm) {
                                            confirmNewPin = ""
                                            recoveryError = null
                                            mode = PinRecoveryStep.SET_NEW_PIN
                                        } else {
                                            newPin = ""
                                            recoveryError = null
                                            mode = PinRecoveryStep.VERIFY_USERNAME
                                        }
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (VynceTheme.colors.isDark) {
                                                VynceTheme.colors.surfaceContainerLow
                                            } else {
                                                VynceTheme.colors.surfaceContainerLowest
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                                            CircleShape
                                        )
                                ) {
                                    Icon(
                                        imageVector = vynceIcon("arrow_back"),
                                        contentDescription = "Back",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        avatarInitials = null,
                        badgeIconName = if (isConfirm) "verified_user" else "key",
                        handleChip = "@$verifiedUsername",
                        title = if (isConfirm) "Confirm new PIN" else "Choose a new PIN",
                        subtitle = if (isConfirm) {
                            "Re-enter your new PIN to finish recovery."
                        } else {
                            "Choose 4 to 6 digits to secure your account."
                        },
                        pinLength = activePin.length,
                        shakeOffsetPx = shakeOffset.value,
                        errorText = recoveryError,
                        actionLabel = if (isConfirm) "Save PIN & unlock" else "Continue",
                        actionEnabled = activePin.length in 4..6,
                        onDigit = { digit ->
                            triggerHaptic()
                            recoveryError = null
                            if (isConfirm) {
                                if (confirmNewPin.length < 6) confirmNewPin += digit
                            } else {
                                if (newPin.length < 6) newPin += digit
                            }
                        },
                        onClear = {
                            triggerHaptic()
                            recoveryError = null
                            if (isConfirm) confirmNewPin = "" else newPin = ""
                        },
                        onBackspace = {
                            triggerHaptic()
                            recoveryError = null
                            if (isConfirm) {
                                if (confirmNewPin.isNotEmpty()) confirmNewPin = confirmNewPin.dropLast(1)
                            } else {
                                if (newPin.isNotEmpty()) newPin = newPin.dropLast(1)
                            }
                        },
                        onAction = {
                            if (!isConfirm) {
                                confirmNewPin = ""
                                recoveryError = null
                                mode = PinRecoveryStep.CONFIRM_NEW_PIN
                            } else if (confirmNewPin != newPin) {
                                confirmNewPin = ""
                                recoveryError = "PINs did not match. Try again."
                                scope.launch { playErrorShake() }
                            } else {
                                scope.launch {
                                    val resetOk = onResetPin(verifiedUsername, newPin)
                                    if (!resetOk) {
                                        recoveryError = "Could not reset PIN. Verify your username again."
                                    }
                                }
                            }
                        },
                        actionTag = "recovery_save_pin_button",
                        footer = {
                            TextButton(
                                onClick = {
                                    recoveryError = null
                                    mode = PinRecoveryStep.ENTER_PIN
                                }
                            ) {
                                Text(
                                    text = "Cancel",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PinEntryScaffold(
    topBar: (@Composable () -> Unit)?,
    avatarInitials: String?,
    badgeIconName: String?,
    handleChip: String?,
    title: String,
    subtitle: String,
    pinLength: Int,
    shakeOffsetPx: Float,
    errorText: String?,
    actionLabel: String,
    actionEnabled: Boolean,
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (topBar != null) {
                topBar()
                Spacer(modifier = Modifier.height(6.dp))
            } else {
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (avatarInitials != null) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = avatarInitials,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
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

            if (handleChip != null) {
                Surface(
                    shape = CircleShape,
                    color = VynceTheme.colors.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )
                ) {
                    Text(
                        text = handleChip,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 26.sp,
                    lineHeight = 32.sp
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

            Spacer(modifier = Modifier.height(6.dp))

            // Modern spring-animated PIN dot capsule
            Surface(
                shape = CircleShape,
                color = if (VynceTheme.colors.isDark) {
                    VynceTheme.colors.surfaceContainerLow
                } else {
                    VynceTheme.colors.surfaceContainerLowest
                },
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                ),
                modifier = Modifier.offset { IntOffset(shakeOffsetPx.roundToInt(), 0) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(6) { idx ->
                        val filled = idx < pinLength
                        val dotScale by animateFloatAsState(
                            targetValue = if (filled) 1.15f else 0.85f,
                            animationSpec = spring(
                                dampingRatio = 0.55f,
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
                        else -> "$pinLength digits entered"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (pinLength >= 4) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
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
                                enabled = pinLength > 0,
                                onClick = onClear,
                                tag = "pin_key_clear"
                            )
                            "backspace" -> KeypadIconButton(
                                iconName = "backspace",
                                contentDescription = "Delete digit",
                                enabled = pinLength > 0,
                                onClick = onBackspace,
                                tag = "pin_key_backspace"
                            )
                            else -> KeypadDigitButton(
                                label = key,
                                enabled = pinLength < 6,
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
        VynceTheme.colors.surfaceContainerLow
    } else {
        VynceTheme.colors.surfaceContainerLowest
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        modifier = Modifier
            .size(72.dp)
            .iosPressScale(interaction, 0.88f)
            .testTag(tag),
        shape = CircleShape,
        color = bgColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = if (VynceTheme.colors.isDark) 0.dp else 1.dp,
        shadowElevation = if (VynceTheme.colors.isDark) 0.dp else 1.dp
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

private val WHITESPACE_REGEX = Regex("\\s+")

private fun computeInitials(rawName: String): String? {
    val parts = rawName.trim().split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
    if (parts.isEmpty()) return null
    return if (parts.size == 1) {
        parts[0].take(2).uppercase()
    } else {
        "${parts.first().first()}${parts.last().first()}".uppercase()
    }
}
