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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ProfileAvatarStore
import com.example.data.rememberProfileAvatar
import com.example.model.UserProfile
import com.example.ui.components.MotionGraphicBackdrop
import com.example.ui.components.vynceIcon
import com.example.ui.theme.VynceTheme
import kotlinx.coroutines.launch

private enum class PinRecoveryStep {
    ENTER_PIN,
    VERIFY_USERNAME,
    SET_NEW_PIN,
    CONFIRM_NEW_PIN
}

private val SHAKE_KEYFRAMES = listOf(-18f, 18f, -12f, 12f, -6f, 0f)

@Composable
fun PinLockScreen(
    profile: UserProfile,
    hapticEnabled: Boolean,
    pinLockoutRemainingSec: Int = 0,
    onVerifyPin: suspend (String) -> Boolean,
    onVerifyUsername: suspend (String) -> Boolean,
    onResetPin: suspend (String, String) -> Boolean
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

    var mode by remember { mutableStateOf(PinRecoveryStep.ENTER_PIN) }
    var enteredPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }

    var recoveryUsername by remember { mutableStateOf("") }
    var verifiedUsername by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmNewPin by remember { mutableStateOf("") }
    var recoveryError by remember { mutableStateOf<String?>(null) }
    var isResetting by remember { mutableStateOf(false) }

    val shakeOffset = remember { Animatable(0f) }

    fun triggerHaptic() {
        if (hapticEnabled) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    suspend fun playErrorShake() {
        SHAKE_KEYFRAMES.forEach { target ->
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
        if (isVerifying || pinLockoutRemainingSec > 0 || pinToCheck.length < 4) return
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
        val candidate = recoveryUsername.trim().trimStart('@')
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
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        MotionGraphicBackdrop()

        AnimatedContent(
            targetState = mode,
            transitionSpec = {
                (scaleIn(
                    initialScale = 0.95f,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(spring(stiffness = Spring.StiffnessMediumLow))).togetherWith(
                    scaleOut(targetScale = 0.97f) + fadeOut(spring(stiffness = Spring.StiffnessMediumLow))
                )
            },
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .widthIn(max = 460.dp)
                .fillMaxSize(),
            label = "pinLockModeTransition"
        ) { currentMode ->
            when (currentMode) {
                PinRecoveryStep.ENTER_PIN -> {
                    val isLockedOut = pinLockoutRemainingSec > 0
                    val effectiveError = when {
                        isLockedOut -> "Too many failed attempts. Wait ${pinLockoutRemainingSec}s."
                        else -> pinError
                    }

                    PinEntryScaffold(
                        topBar = null,
                        profileCardName = profile.name.ifBlank { "Vynce Member" },
                        profileCardHandle = if (profile.username.isNotBlank()) "@${profile.username}" else null,
                        avatarInitials = profile.initials,
                        avatarBitmap = avatarBitmap,
                        onPickAvatarPhoto = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        badgeIconName = null,
                        title = "Welcome back",
                        subtitle = "Enter your PIN to unlock your vault",
                        pinLength = enteredPin.length,
                        shakeOffsetPx = { shakeOffset.value },
                        errorText = effectiveError,
                        actionLabel = when {
                            isLockedOut -> "Wait ${pinLockoutRemainingSec}s"
                            isVerifying -> "Checking..."
                            else -> "Unlock"
                        },
                        actionEnabled = !isLockedOut && enteredPin.length in 4..6 && !isVerifying,
                        keypadEnabled = !isLockedOut && !isVerifying,
                        onDigit = { digit ->
                            triggerHaptic()
                            if (!isVerifying && !isLockedOut && enteredPin.length < 6) {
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
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(VynceTheme.colors.surfaceContainerLowest.copy(alpha = 0.88f))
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
                                        fontSize = 32.sp,
                                        lineHeight = 38.sp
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
                                placeholder = "bagas",
                                leadingIcon = {
                                    Text(
                                        text = "@",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                },
                                isValid = recoveryUsername.trim().trimStart('@').length >= 3,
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
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(VynceTheme.colors.surfaceContainerLowest.copy(alpha = 0.88f))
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
                        profileCardName = profile.name.ifBlank { verifiedUsername },
                        profileCardHandle = "@$verifiedUsername",
                        avatarInitials = profile.initials,
                        avatarBitmap = avatarBitmap,
                        onPickAvatarPhoto = null,
                        badgeIconName = if (isConfirm) "verified_user" else "key",
                        title = if (isConfirm) "Confirm new PIN" else "Choose a new PIN",
                        subtitle = if (isConfirm) {
                            "Re-enter your new PIN to finish recovery."
                        } else {
                            "Choose 4 to 6 digits to secure your account."
                        },
                        pinLength = activePin.length,
                        shakeOffsetPx = { shakeOffset.value },
                        errorText = recoveryError,
                        actionLabel = if (isConfirm) "Save PIN & unlock" else "Continue",
                        actionEnabled = activePin.length in 4..6 && !isResetting,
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
                            } else if (!isResetting) {
                                scope.launch {
                                    isResetting = true
                                    val resetOk = onResetPin(verifiedUsername, newPin)
                                    isResetting = false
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
