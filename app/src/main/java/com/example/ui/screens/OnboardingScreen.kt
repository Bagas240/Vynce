package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ProfileAvatarStore
import com.example.data.rememberProfileAvatar
import com.example.model.CurrencyCode
import com.example.ui.components.MotionGraphicBackdrop
import com.example.ui.components.VynceMint
import com.example.ui.components.vynceIcon
import com.example.ui.components.vynceStaggeredReveal
import com.example.ui.theme.VynceTheme
import kotlinx.coroutines.launch

private enum class OnboardingStep(val order: Int) {
    IDENTITY(0),
    CREATE_PIN(1),
    CONFIRM_PIN(2)
}

@Composable
fun OnboardingScreen(
    hapticEnabled: Boolean = true,
    onComplete: (name: String, username: String, pin: String, preferredCurrency: CurrencyCode) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val avatarBitmap = rememberProfileAvatar()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                ProfileAvatarStore.saveFromUri(context, uri)
            }
        }
    }

    var step by remember { mutableStateOf(OnboardingStep.IDENTITY) }
    var name by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var selectedCurrency by remember { mutableStateOf(CurrencyCode.IDR) }
    var identityError by remember { mutableStateOf<String?>(null) }

    var draftPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var isCompleting by remember { mutableStateOf(false) }

    val shakeOffset = remember { Animatable(0f) }
    val usernameFocusRequester = remember { FocusRequester() }

    val trimmedName = name.trim()
    val cleanedUsername = username.trim().trimStart('@').replace(" ", "")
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
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        MotionGraphicBackdrop()

        val slideSpec = spring<IntOffset>(
            dampingRatio = 0.80f,
            stiffness = Spring.StiffnessMediumLow
        )

        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val forward = targetState.order >= initialState.order
                (slideInHorizontally(animationSpec = slideSpec) { w ->
                    if (forward) w / 3 else -w / 3
                } + scaleIn(
                    initialScale = 0.94f,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(spring(stiffness = Spring.StiffnessMedium))).togetherWith(
                    slideOutHorizontally(animationSpec = slideSpec) { w ->
                        if (forward) -w / 4 else w / 4
                    } + scaleOut(
                        targetScale = 0.96f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium)
                    ) + fadeOut(spring(stiffness = Spring.StiffnessMedium))
                )
            },
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .widthIn(max = 460.dp)
                .fillMaxSize(),
            label = "onboardingStepTransition"
        ) { currentStep ->
            when (currentStep) {
                OnboardingStep.IDENTITY -> {
                    IdentitySetupContent(
                        name = name,
                        username = username,
                        trimmedName = trimmedName,
                        cleanedUsername = cleanedUsername,
                        selectedCurrency = selectedCurrency,
                        identityError = identityError,
                        usernameFocusRequester = usernameFocusRequester,
                        onNameChange = {
                            name = it
                            identityError = null
                        },
                        onUsernameChange = { next ->
                            username = next.filter { !it.isWhitespace() }
                            identityError = null
                        },
                        onSelectCurrency = { selectedCurrency = it },
                        onSubmit = ::submitIdentity
                    )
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
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(
                                            VynceTheme.colors.surfaceContainerLowest.copy(alpha = 0.88f)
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
                        profileCardName = trimmedName,
                        profileCardHandle = if (cleanedUsername.isNotBlank()) "@$cleanedUsername" else null,
                        avatarInitials = initials ?: "VN",
                        avatarBitmap = avatarBitmap,
                        onPickAvatarPhoto = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        badgeIconName = if (isConfirm) "verified_user" else "lock",
                        title = if (isConfirm) "Confirm your PIN" else "Lock your vault",
                        subtitle = if (isConfirm) {
                            "Re-enter the same PIN to launch Vynce."
                        } else {
                            "Pick 4 to 6 digits to protect your flow."
                        },
                        pinLength = currentPin.length,
                        shakeOffsetPx = { shakeOffset.value },
                        errorText = pinError,
                        actionLabel = if (isConfirm) "Finish setup" else "Continue",
                        actionEnabled = currentPin.length in 4..6 && !isCompleting,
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
                            } else if (!isCompleting) {
                                if (confirmPin == draftPin) {
                                    isCompleting = true
                                    onComplete(trimmedName, cleanedUsername, draftPin, selectedCurrency)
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
private fun IdentitySetupContent(
    name: String,
    username: String,
    trimmedName: String,
    cleanedUsername: String,
    selectedCurrency: CurrencyCode,
    identityError: String?,
    usernameFocusRequester: FocusRequester,
    onNameChange: (String) -> Unit,
    onUsernameChange: (String) -> Unit,
    onSelectCurrency: (CurrencyCode) -> Unit,
    onSubmit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(28.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .vynceStaggeredReveal(0),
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

            Column(
                modifier = Modifier.vynceStaggeredReveal(1),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val duotoneAccent = if (VynceTheme.colors.isDark) VynceMint else MaterialTheme.colorScheme.primary
                Text(
                    text = buildAnnotatedString {
                        append("Set up your\n")
                        withStyle(
                            SpanStyle(
                                color = duotoneAccent,
                                fontWeight = FontWeight.Bold
                            )
                        ) {
                            append("profile.")
                        }
                    },
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 40.sp,
                        lineHeight = 44.sp,
                        letterSpacing = (-1.2).sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "Enter your name and @handle to get started.",
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(
                modifier = Modifier.vynceStaggeredReveal(2),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ModernAuthInput(
                    value = name,
                    onValueChange = onNameChange,
                    label = "Full name",
                    placeholder = "Bagas",
                    leadingIcon = {
                        Icon(
                            imageVector = vynceIcon("person"),
                            contentDescription = null,
                            tint = if (trimmedName.isNotEmpty()) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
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
                    onValueChange = onUsernameChange,
                    label = "Username",
                    placeholder = "bagas",
                    helperText = "Shown on your vault card & used if you ever need to reset your PIN.",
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
                        onDone = { onSubmit() }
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

                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = "DEFAULT CURRENCY",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(
                            CurrencyCode.IDR to "Rupiah (IDR)",
                            CurrencyCode.USD to "Dollar (USD)"
                        ).forEach { (code, label) ->
                            val active = selectedCurrency == code
                            Surface(
                                onClick = { onSelectCurrency(code) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("onboarding_currency_${code.name.lowercase()}"),
                                shape = RoundedCornerShape(16.dp),
                                color = if (active) MaterialTheme.colorScheme.primaryContainer
                                else VynceTheme.colors.surfaceContainerLowest.copy(alpha = 0.88f),
                                border = BorderStroke(
                                    1.2.dp,
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
        ) {
            ModernPrimaryCta(
                text = "Continue to PIN",
                enabled = trimmedName.isNotEmpty() && cleanedUsername.length >= 3,
                trailingIconName = "chevron_right",
                onClick = onSubmit,
                modifier = Modifier.testTag("onboarding_continue_button")
            )
        }
    }
}
