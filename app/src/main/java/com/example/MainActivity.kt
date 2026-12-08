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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import com.example.ui.components.AppUpdatePopup
import com.example.ui.components.NfcEmoneyModal
import com.example.ui.components.NotificationsModal
import com.example.ui.components.QuickAddModal
import com.example.ui.components.StreakCelebrationPopup
import com.example.ui.components.StreakModal
import com.example.ui.components.TransactionDetailModal
import com.example.ui.components.TransferModal
import com.example.ui.components.launchApkInstallerOrPermission
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DebtsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.SavingsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.SubscriptionsScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.VynceAppTheme

private val IOS_PAGE_OFFSET_SPRING = spring<IntOffset>(
    dampingRatio = 0.86f,
    stiffness = 380f
)

private val IOS_PAGE_SCALE_SPRING = spring<Float>(
    dampingRatio = 0.86f,
    stiffness = 380f
)

private val IOS_PAGE_FADE_SPRING = spring<Float>(
    dampingRatio = 1.0f,
    stiffness = 440f
)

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
    PageId.SUBSCRIPTIONS -> 5
    PageId.SETTINGS -> 6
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
                animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(IOS_PAGE_FADE_SPRING)).togetherWith(
                scaleOut(
                    targetScale = 1.03f,
                    animationSpec = IOS_PAGE_SCALE_SPRING
                ) + fadeOut(IOS_PAGE_FADE_SPRING)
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
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded
    val bottomPopupMargin = if (isExpanded) 24.dp else 90.dp
    var inspectedTransactionId by remember { mutableStateOf<String?>(null) }
    val inspectedTransaction = remember(inspectedTransactionId, uiState.transactions) {
        inspectedTransactionId?.let { id -> uiState.transactions.firstOrNull { it.id == id } }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val nfcReaderSession = rememberEmoneyNfcReaderSession(
        active = !uiState.quickAddOpen &&
            !uiState.transferOpen &&
            !uiState.notificationsOpen &&
            !uiState.streakOpen &&
            inspectedTransaction == null &&
            (uiState.nfcScannerOpen ||
                (uiState.activePage == PageId.WALLET &&
                    uiState.lastSyncedEmoneyOutcome == null &&
                    uiState.nfcScanErrorResult == null)),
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

    Box(modifier = Modifier.fillMaxSize()) {
        AppShell(
            uiState = uiState,
            toastMessageFlow = viewModel.toastMessage,
            widthSizeClass = widthSizeClass,
            onSelectPage = viewModel::setActivePage,
            onOpenQuickAdd = { kind -> viewModel.openQuickAdd(kind) },
            onOpenNotifications = { viewModel.setNotificationsOpen(true) },
            onOpenStreak = { viewModel.setStreakOpen(true) },
            onToggleTheme = viewModel::toggleTheme
        ) {
            AnimatedContent(
                targetState = uiState.activePage,
                transitionSpec = {
                    val forward = targetState.tabOrder() >= initialState.tabOrder()
                    (slideInHorizontally(animationSpec = IOS_PAGE_OFFSET_SPRING) { width ->
                        if (forward) width / 3 else -width / 3
                    } + scaleIn(
                        initialScale = 0.95f,
                        animationSpec = IOS_PAGE_SCALE_SPRING
                    ) + fadeIn(animationSpec = IOS_PAGE_FADE_SPRING)).togetherWith(
                        slideOutHorizontally(animationSpec = IOS_PAGE_OFFSET_SPRING) { width ->
                            if (forward) -width / 4 else width / 4
                        } + scaleOut(
                            targetScale = 0.96f,
                            animationSpec = IOS_PAGE_SCALE_SPRING
                        ) + fadeOut(animationSpec = IOS_PAGE_FADE_SPRING)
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
                        },
                        onTogglePrivacy = viewModel::togglePrivacyMode,
                        onSelectTransaction = { tx -> inspectedTransactionId = tx.id }
                    )
                    PageId.WALLET -> WalletScreen(
                        uiState = uiState,
                        widthSizeClass = widthSizeClass,
                        onOpenQuickAdd = viewModel::openQuickAdd,
                        onAddWalletCard = { type, category, title, balance, number, color, icon, group, currency, customImagePath, customColorHex ->
                            viewModel.addWalletCard(
                                type = type,
                                category = category,
                                title = title,
                                balance = balance,
                                number = number,
                                color = color,
                                icon = icon,
                                allocationGroup = group,
                                currency = currency,
                                customImagePath = customImagePath,
                                customColorHex = customColorHex
                            )
                        },
                        onUpdateWalletCard = viewModel::updateWalletCard,
                        onDeleteWalletCard = viewModel::deleteWalletCard,
                        onUpdateCardArtwork = viewModel::updateWalletCardArtwork,
                        onOpenNfcScan = {
                            nfcReaderSession.resetDebounce()
                            viewModel.openNfcScanner()
                        },
                        onSelectPrimaryCurrency = viewModel::setPrimaryCurrency,
                        onToggleFreezeCard = viewModel::toggleFreezeCard,
                        onReorderCards = viewModel::reorderCards,
                        onSelectTransaction = { tx -> inspectedTransactionId = tx.id },
                        onShowToast = viewModel::showToast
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
                        onUpdatePot = viewModel::updatePot,
                        onDeletePot = viewModel::deletePot,
                        onReorderPots = viewModel::reorderPots,
                        onUpdatePotAutoSave = viewModel::updatePotAutoSave,
                        onRunAutoSaveNow = viewModel::runAutoSaveForPot
                    )
                    PageId.SUBSCRIPTIONS -> SubscriptionsScreen(
                        uiState = uiState,
                        widthSizeClass = widthSizeClass,
                        onAddSubscription = viewModel::addSubscription,
                        onUpdateSubscription = viewModel::updateSubscription,
                        onDeleteSubscription = viewModel::deleteSubscription,
                        onToggleSubscriptionActive = viewModel::toggleSubscriptionActive,
                        onReorderSubscriptions = viewModel::reorderSubscriptions,
                        onRenewSubscription = viewModel::renewSubscription
                    )
                    PageId.SETTINGS -> SettingsScreen(
                        uiState = uiState,
                        appVersionName = viewModel.appVersionName,
                        widthSizeClass = widthSizeClass,
                        onUpdateProfile = viewModel::updateProfile,
                        onChangePin = viewModel::changePin,
                        onSelectCurrency = viewModel::setPrimaryCurrency,
                        onSelectTheme = viewModel::setTheme,
                        onToggleTransactionAlerts = viewModel::toggleTransactionAlerts,
                        onToggleWeeklyDigest = viewModel::toggleWeeklyDigest,
                        onToggleDebtSavingsReminders = viewModel::toggleDebtSavingsReminders,
                        onToggleHapticFeedback = viewModel::toggleHapticFeedback,
                        onToggleAutoRecordReceiptScan = viewModel::toggleAutoRecordReceiptScan,
                        onAddCustomCategory = viewModel::addCustomCategory,
                        onUpdateCustomCategory = viewModel::updateCustomCategory,
                        onDeleteCustomCategory = viewModel::deleteCustomCategory,
                        onSetAutoCheckUpdates = viewModel::setAutoCheckUpdates,
                        onSetGithubRepo = viewModel::setGithubRepo,
                        onCheckUpdatesManual = viewModel::checkForUpdatesManual,
                        onOpenAvailableUpdate = viewModel::reopenAvailableUpdatePopup,
                        onNavigate = viewModel::setActivePage,
                        onRequestExportExcelBytes = viewModel::getExportExcelBytes,
                        onRequestExportJson = viewModel::getExportJson,
                        onRequestImportJson = viewModel::importBackupJson,
                        onShowToast = viewModel::showToast,
                        onLockSession = viewModel::lockSession,
                        onEraseAllData = viewModel::eraseAllData
                    )
                }
            }
        }

        // Bottom in-app celebratory flame mascot milestone pop-up (hidden while APK update prompt is focused)
        StreakCelebrationPopup(
            celebrationDays = if (uiState.activeUpdateRelease == null) uiState.streakCelebrationDays else null,
            onDismiss = viewModel::dismissStreakCelebration,
            onOpenStreakModal = { viewModel.setStreakOpen(true) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp)
                .padding(bottom = bottomPopupMargin)
        )

        // Bottom in-app GitHub release updater pop-up with live APK download progress
        AppUpdatePopup(
            release = uiState.activeUpdateRelease,
            downloadState = uiState.updateDownloadState,
            onStartInstall = {
                viewModel.startInAppUpdateInstall(context.cacheDir) { apkFile ->
                    val launched = launchApkInstallerOrPermission(context, apkFile.absolutePath)
                    if (!launched) {
                        viewModel.showToast("Izinkan pemasangan aplikasi lalu ketuk Pasang sekarang.")
                    }
                }
            },
            onInstallReadyFile = { path ->
                val launched = launchApkInstallerOrPermission(context, path)
                if (!launched) {
                    viewModel.showToast("Izinkan pemasangan aplikasi lalu ketuk Pasang sekarang.")
                }
            },
            onDismiss = viewModel::dismissUpdatePopup,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp)
                .padding(bottom = bottomPopupMargin)
        )
    }

    QuickAddModal(
        open = uiState.quickAddOpen,
        initialKind = uiState.quickAddInitialKind,
        initialCardId = uiState.quickAddInitialCardId,
        cards = uiState.cards,
        customCategories = uiState.customCategories,
        primaryCurrency = uiState.settings.primaryCurrency,
        autoRecordReceiptScan = uiState.settings.autoRecordReceiptScan,
        onDismiss = viewModel::closeQuickAdd,
        onAddCustomCategory = viewModel::addCustomCategory,
        onUpdateCustomCategory = viewModel::updateCustomCategory,
        onDeleteCustomCategory = viewModel::deleteCustomCategory,
        onSave = viewModel::addTransaction,
        onShowToast = viewModel::showToast,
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
        lastActiveDate = uiState.profile.lastActiveDate,
        lastStreakTxAtMillis = uiState.profile.lastStreakTxAtMillis,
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

    TransactionDetailModal(
        transaction = inspectedTransaction,
        uiState = uiState,
        onDismiss = { inspectedTransactionId = null },
        onUpdateTransaction = viewModel::updateTransaction,
        onDeleteTransaction = viewModel::deleteTransaction
    )
}
