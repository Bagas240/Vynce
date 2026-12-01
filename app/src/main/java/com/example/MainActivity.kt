package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.security.AppIntegrityGuard
import com.example.model.AuthStage
import com.example.model.PageId
import com.example.model.ThemeMode
import com.example.nfc.rememberEmoneyNfcReaderSession
import com.example.ui.VynceUiState
import com.example.ui.VynceViewModel
import com.example.ui.components.AppShell
import com.example.ui.components.NfcEmoneyModal
import com.example.ui.components.NotificationsModal
import com.example.ui.components.QuickAddModal
import com.example.ui.components.StreakModal
import com.example.ui.components.TransferModal
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DebtsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.SavingsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.VynceAppTheme

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppIntegrityGuard.applyPrivacyWindowFlag(this)

        val app = application as VynceApplication
        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val viewModel: VynceViewModel = viewModel(
                factory = VynceViewModel.factory(
                    repository = app.repository,
                    appVersionName = BuildConfig.VERSION_NAME
                )
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val isDark = uiState.settings.theme == ThemeMode.DARK

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
            }

            VynceAppTheme(darkTheme = isDark) {
                VynceRoot(
                    uiState = uiState,
                    viewModel = viewModel,
                    widthSizeClass = windowSizeClass.widthSizeClass
                )
            }
        }
    }
}

private fun PageId.tabOrder(): Int = when (this) {
    PageId.DASHBOARD -> 0
    PageId.WALLET -> 1
    PageId.ANALYTICS -> 2
    PageId.DEBTS -> 3
    PageId.SAVINGS -> 4
    PageId.SETTINGS -> 5
}

@Composable
private fun VynceRoot(
    uiState: VynceUiState,
    viewModel: VynceViewModel,
    widthSizeClass: WindowWidthSizeClass
) {

    AnimatedContent(
        targetState = uiState.authStage,
        transitionSpec = {
            (scaleIn(
                initialScale = 0.94f,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(spring(stiffness = Spring.StiffnessMediumLow))).togetherWith(
                scaleOut(
                    targetScale = 1.04f,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                ) + fadeOut(spring(stiffness = Spring.StiffnessMediumLow))
            )
        },
        label = "authStageTransition"
    ) { stage ->
        when (stage) {
            AuthStage.SPLASH -> SplashScreen()
            AuthStage.ONBOARDING -> OnboardingScreen(
                hapticEnabled = uiState.settings.hapticFeedback,
                onComplete = viewModel::completeOnboarding
            )
            AuthStage.PIN_LOCK -> PinLockScreen(
                profile = uiState.profile,
                hapticEnabled = uiState.settings.hapticFeedback,
                pinLockoutRemainingSec = uiState.pinLockoutRemainingSec,
                onVerifyPin = viewModel::verifyPinAndUnlock,
                onVerifyUsername = viewModel::verifyRecoveryUsername,
                onResetPin = viewModel::resetPinWithUsername
            )
            AuthStage.AUTHENTICATED -> {
                AuthenticatedAppContent(
                    viewModel = viewModel,
                    uiState = uiState,
                    widthSizeClass = widthSizeClass
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedAppContent(
    viewModel: VynceViewModel,
    uiState: VynceUiState,
    widthSizeClass: WindowWidthSizeClass
) {
    val haptics = LocalHapticFeedback.current
    val nfcReaderSession = rememberEmoneyNfcReaderSession(
        active = !uiState.quickAddOpen &&
            !uiState.transferOpen &&
            !uiState.notificationsOpen &&
            !uiState.streakOpen &&
            (uiState.nfcScannerOpen ||
                (uiState.lastSyncedEmoneyOutcome == null && uiState.nfcScanErrorResult == null)),
        onCardDetected = { result ->
            if (uiState.settings.hapticFeedback) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            if (result.connectionLost) {
                viewModel.reportNfcConnectionLost(result)
            } else {
                viewModel.syncNfcEmoneyScan(result, showDetectionSheet = true)
            }
        }
    )

    AppShell(
        uiState = uiState,
        toastMessageFlow = viewModel.toastMessage,
        widthSizeClass = widthSizeClass,
        onSelectPage = viewModel::setActivePage,
        onOpenQuickAdd = { kind -> viewModel.openQuickAdd(kind) },
        onOpenNotifications = { viewModel.setNotificationsOpen(true) },
        onOpenStreak = { viewModel.setStreakOpen(true) },
        onToggleTheme = viewModel::toggleTheme,
        onTogglePrivacy = viewModel::togglePrivacyMode
    ) {
        val springOffsetSpec = spring<IntOffset>(
            dampingRatio = 0.80f,
            stiffness = Spring.StiffnessMediumLow
        )
        AnimatedContent(
            targetState = uiState.activePage,
            transitionSpec = {
                val forward = targetState.tabOrder() >= initialState.tabOrder()
                (slideInHorizontally(animationSpec = springOffsetSpec) { width ->
                    if (forward) width / 3 else -width / 3
                } + scaleIn(
                    initialScale = 0.94f,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMedium))).togetherWith(
                    slideOutHorizontally(animationSpec = springOffsetSpec) { width ->
                        if (forward) -width / 4 else width / 4
                    } + scaleOut(
                        targetScale = 0.96f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium)
                    ) + fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium))
                )
            },
            label = "iosPageTransition"
        ) { page ->
            when (page) {
                PageId.DASHBOARD -> DashboardScreen(
                    uiState = uiState,
                    widthSizeClass = widthSizeClass,
                    onNavigate = viewModel::setActivePage,
                    onOpenQuickAdd = { kind -> viewModel.openQuickAdd(kind) },
                    onOpenTransfer = {
                        if (uiState.cards.size < 2) {
                            viewModel.showToast("Add at least 2 wallets to transfer funds.")
                        } else {
                            viewModel.setTransferOpen(true)
                        }
                    }
                )
                PageId.WALLET -> WalletScreen(
                    uiState = uiState,
                    widthSizeClass = widthSizeClass,
                    onOpenQuickAdd = viewModel::openQuickAdd,
                    onAddWalletCard = { type, category, title, balance, number, color, icon, group, currency ->
                        viewModel.addWalletCard(
                            type = type,
                            category = category,
                            title = title,
                            balance = balance,
                            number = number,
                            color = color,
                            icon = icon,
                            allocationGroup = group,
                            currency = currency
                        )
                    },
                    onOpenNfcScan = {
                        nfcReaderSession.resetDebounce()
                        viewModel.openNfcScanner()
                    },
                    onSelectPrimaryCurrency = viewModel::setPrimaryCurrency,
                    onToggleFreezeCard = viewModel::toggleFreezeCard,
                    onReorderCards = viewModel::reorderCards
                )
                PageId.ANALYTICS -> AnalyticsScreen(
                    uiState = uiState,
                    widthSizeClass = widthSizeClass
                )
                PageId.DEBTS -> DebtsScreen(
                    uiState = uiState,
                    widthSizeClass = widthSizeClass,
                    onAddDebt = viewModel::addDebt,
                    onPayInstallment = viewModel::payDebtInstallment,
                    onSettleDebt = viewModel::settleDebt,
                    onDeleteDebt = viewModel::deleteDebt
                )
                PageId.SAVINGS -> SavingsScreen(
                    uiState = uiState,
                    widthSizeClass = widthSizeClass,
                    onTopUpPot = viewModel::topUpPot,
                    onCreatePot = viewModel::createPot,
                    onUpdatePotAutoSave = viewModel::updatePotAutoSave
                )
                PageId.SETTINGS -> SettingsScreen(
                    uiState = uiState,
                    appVersionName = viewModel.appVersionName,
                    widthSizeClass = widthSizeClass,
                    onUpdateProfile = viewModel::updateProfile,
                    onSelectCurrency = viewModel::setPrimaryCurrency,
                    onSelectTheme = viewModel::setTheme,
                    onToggleTransactionAlerts = viewModel::toggleTransactionAlerts,
                    onToggleWeeklyDigest = viewModel::toggleWeeklyDigest,
                    onToggleDebtSavingsReminders = viewModel::toggleDebtSavingsReminders,
                    onTogglePrivacyMode = viewModel::togglePrivacyMode,
                    onToggleHapticFeedback = viewModel::toggleHapticFeedback,
                    onSetAutoCheckUpdates = viewModel::setAutoCheckUpdates,
                    onSetGithubRepo = viewModel::setGithubRepo,
                    onCheckUpdatesManual = viewModel::checkForUpdatesManual,
                    onNavigate = viewModel::setActivePage,
                    onRequestExportExcelBytes = viewModel::getExportExcelBytes,
                    onRequestExportJson = viewModel::getExportJson,
                    onShowToast = viewModel::showToast,
                    onLockSession = viewModel::lockSession,
                    onEraseAllData = viewModel::eraseAllData
                )
            }
        }
    }

    QuickAddModal(
        open = uiState.quickAddOpen,
        initialKind = uiState.quickAddInitialKind,
        initialCardId = uiState.quickAddInitialCardId,
        cards = uiState.cards,
        primaryCurrency = uiState.settings.primaryCurrency,
        onDismiss = viewModel::closeQuickAdd,
        onSave = viewModel::addTransaction,
        onNavigateToWallet = { viewModel.setActivePage(PageId.WALLET) }
    )

    TransferModal(
        open = uiState.transferOpen,
        cards = uiState.cards,
        primaryCurrency = uiState.settings.primaryCurrency,
        onDismiss = { viewModel.setTransferOpen(false) },
        onTransfer = viewModel::transferBetweenWallets
    )

    StreakModal(
        open = uiState.streakOpen,
        streakDays = uiState.profile.streakDays,
        onDismiss = { viewModel.setStreakOpen(false) }
    )

    NotificationsModal(
        open = uiState.notificationsOpen,
        notifications = uiState.notifications,
        onDismiss = { viewModel.setNotificationsOpen(false) },
        onMarkAllRead = viewModel::markAllNotificationsRead,
        onClickNotification = { id, targetPage ->
            viewModel.markNotificationRead(id)
            viewModel.setActivePage(targetPage)
        },
        onDismissNotification = viewModel::dismissNotification
    )

    NfcEmoneyModal(
        open = uiState.nfcScannerOpen ||
            uiState.lastSyncedEmoneyOutcome != null ||
            uiState.nfcScanErrorResult != null,
        hardwareStatus = nfcReaderSession.hardwareStatus,
        isReading = nfcReaderSession.isReading,
        detectedOutcome = uiState.lastSyncedEmoneyOutcome,
        errorResult = uiState.nfcScanErrorResult,
        onRescan = {
            nfcReaderSession.resetDebounce()
            viewModel.rescanNfc()
        },
        onDismiss = viewModel::closeNfcScanner
    )
}
