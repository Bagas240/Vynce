package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CardArtworkStore
import com.example.data.ProfileAvatarStore
import com.example.data.rememberProfileAvatar
import com.example.model.CurrencyCode
import com.example.model.CustomCategory
import com.example.model.PageId
import com.example.model.ThemeMode
import com.example.model.TransactionKind
import com.example.model.WalletCard
import com.example.model.WalletItemType
import com.example.ui.VynceUiState
import com.example.ui.components.ProfilePhotoCropModal
import com.example.ui.components.VynceAvatarBadge
import com.example.ui.components.VynceHeroCard
import com.example.ui.components.VynceModalHeader
import com.example.ui.components.VyncePillTabRow
import com.example.ui.components.VyncePrimaryButton
import com.example.ui.components.VynceSurfaceCard
import com.example.ui.components.VynceSwitch
import com.example.ui.components.iosPressScale
import com.example.ui.components.vynceIcon
import com.example.ui.components.vynceStaggeredReveal
import com.example.ui.theme.VynceTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private val THEME_MODE_OPTIONS = listOf(
    ThemeMode.LIGHT to "Light",
    ThemeMode.DARK to "Dark"
)

private enum class SettingsModalKind {
    PERSONAL,
    CHANGE_PIN,
    LINKED,
    CURRENCY,
    CATEGORIES,
    EXPORT,
    UPDATE_REPO,
    SIGNOUT
}

@Composable
fun SettingsScreen(
    uiState: VynceUiState,
    appVersionName: String,
    widthSizeClass: WindowWidthSizeClass,
    onUpdateProfile: (String, String, String, String, String) -> Unit,
    onChangePin: (String, String, (Boolean) -> Unit) -> Unit,
    onSelectCurrency: (CurrencyCode) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleTransactionAlerts: () -> Unit,
    onToggleWeeklyDigest: () -> Unit,
    onToggleDebtSavingsReminders: () -> Unit,
    onToggleHapticFeedback: () -> Unit,
    onToggleAutoRecordReceiptScan: () -> Unit,
    onAddCustomCategory: (TransactionKind, String, String) -> Unit,
    onUpdateCustomCategory: (String, TransactionKind, String, String) -> Unit,
    onDeleteCustomCategory: (String) -> Unit,
    onSetAutoCheckUpdates: (Boolean) -> Unit,
    onSetGithubRepo: (String) -> Unit,
    onCheckUpdatesManual: () -> Unit,
    onOpenAvailableUpdate: () -> Unit,
    onNavigate: (PageId) -> Unit,
    onRequestExportExcelBytes: suspend () -> ByteArray,
    onRequestExportJson: suspend () -> String,
    onRequestImportJson: (String) -> Unit,
    onShowToast: (String) -> Unit,
    onLockSession: () -> Unit,
    onEraseAllData: () -> Unit
) {
    val isExpanded = widthSizeClass == WindowWidthSizeClass.Expanded
    val bottomPad = if (isExpanded) 24.dp else 112.dp
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeModal by remember { mutableStateOf<SettingsModalKind?>(null) }
    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isSavingAvatar by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            val leftover = pendingCropBitmap
            pendingCropBitmap = null
            if (leftover != null && !leftover.isRecycled) {
                leftover.recycle()
            }
        }
    }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val decoded = ProfileAvatarStore.decodePreviewFromUri(context, uri)
                if (decoded != null) {
                    val previous = pendingCropBitmap
                    pendingCropBitmap = decoded
                    if (previous != null && previous !== decoded && !previous.isRecycled) {
                        previous.recycle()
                    }
                } else {
                    onShowToast("Gagal memuat gambar profil. Coba pilih foto lain.")
                }
            }
        }
    }

    fun launchAvatarPicker() {
        avatarPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val exportExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val workbookBytes = onRequestExportExcelBytes()
                        val stream = context.contentResolver.openOutputStream(uri)
                            ?: error("Unable to open output stream")
                        stream.use { it.write(workbookBytes) }
                    }
                }
                if (result.isSuccess) {
                    activeModal = null
                    onShowToast("Excel workbook (.xlsx) exported.")
                } else {
                    onShowToast("Failed to export Excel workbook.")
                }
            }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val jsonPayload = onRequestExportJson()
                        val stream = context.contentResolver.openOutputStream(uri)
                            ?: error("Unable to open output stream")
                        stream.use { it.write(jsonPayload.toByteArray(Charsets.UTF_8)) }
                    }
                }
                if (result.isSuccess) {
                    activeModal = null
                    onShowToast("JSON backup exported.")
                } else {
                    onShowToast("Failed to export JSON backup.")
                }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val rawResult = withContext(Dispatchers.IO) {
                    runCatching {
                        val stream = context.contentResolver.openInputStream(uri)
                            ?: error("Unable to open backup file")
                        stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    }
                }
                rawResult.fold(
                    onSuccess = { payload ->
                        activeModal = null
                        onRequestImportJson(payload)
                    },
                    onFailure = {
                        onShowToast("Failed to read backup file.")
                    }
                )
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        if (isExpanded) {
            item {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        item {
            VynceHeroCard(
                modifier = Modifier
                    .vynceStaggeredReveal(0)
                    .clickable { activeModal = SettingsModalKind.PERSONAL }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val heroAvatar = rememberProfileAvatar()
                        VynceAvatarBadge(
                            initials = uiState.profile.initials,
                            avatarBitmap = heroAvatar,
                            size = 52.dp,
                            cornerRadius = 26.dp,
                            fontSize = 18.sp,
                            showCameraBadge = true,
                            onClick = ::launchAvatarPicker
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiState.profile.name,
                                style = MaterialTheme.typography.headlineSmall,
                                color = VynceTheme.colors.onHeroContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subIdentity = remember(
                                uiState.profile.username,
                                uiState.profile.email,
                                uiState.profile.initials
                            ) {
                                buildString {
                                    if (uiState.profile.username.isNotBlank()) {
                                        append("@${uiState.profile.username}")
                                    } else {
                                        append(uiState.profile.initials)
                                    }
                                    if (uiState.profile.email.isNotBlank()) {
                                        append(" · ${uiState.profile.email}")
                                    } else {
                                        append(" · Ketuk untuk lengkapi profil")
                                    }
                                }
                            }
                            Text(
                                text = subIdentity,
                                style = MaterialTheme.typography.bodyMedium,
                                color = VynceTheme.colors.heroSubtext,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = VynceTheme.colors.accent,
                        contentColor = VynceTheme.colors.onAccent
                    ) {
                        Text(
                            text = "v$appVersionName",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        if (isExpanded) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        AccountManagementSection(
                            uiState = uiState,
                            onOpenPersonal = { activeModal = SettingsModalKind.PERSONAL },
                            onOpenSubscriptions = { onNavigate(PageId.SUBSCRIPTIONS) },
                            onOpenChangePin = { activeModal = SettingsModalKind.CHANGE_PIN },
                            onOpenLinked = { activeModal = SettingsModalKind.LINKED },
                            onOpenCurrency = { activeModal = SettingsModalKind.CURRENCY }
                        )
                        DataPrivacySection(
                            onOpenExport = { activeModal = SettingsModalKind.EXPORT }
                        )
                        AppUpdatesSection(
                            uiState = uiState,
                            appVersionName = appVersionName,
                            onToggleAutoCheck = onSetAutoCheckUpdates,
                            onEditRepo = { activeModal = SettingsModalKind.UPDATE_REPO },
                            onCheckNow = onCheckUpdatesManual,
                            onOpenAvailableUpdate = onOpenAvailableUpdate
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        NotificationsSection(
                            uiState = uiState,
                            onToggleTransactionAlerts = onToggleTransactionAlerts,
                            onToggleWeeklyDigest = onToggleWeeklyDigest,
                            onToggleDebtSavingsReminders = onToggleDebtSavingsReminders
                        )
                        AppCustomizationSection(
                            uiState = uiState,
                            onSelectTheme = onSelectTheme,
                            onToggleHaptics = onToggleHapticFeedback,
                            onToggleAutoRecordReceiptScan = onToggleAutoRecordReceiptScan,
                            onOpenCategories = { activeModal = SettingsModalKind.CATEGORIES }
                        )
                    }
                }
            }
        } else {
            item {
                AccountManagementSection(
                    uiState = uiState,
                    onOpenPersonal = { activeModal = SettingsModalKind.PERSONAL },
                    onOpenSubscriptions = { onNavigate(PageId.SUBSCRIPTIONS) },
                    onOpenChangePin = { activeModal = SettingsModalKind.CHANGE_PIN },
                    onOpenLinked = { activeModal = SettingsModalKind.LINKED },
                    onOpenCurrency = { activeModal = SettingsModalKind.CURRENCY }
                )
            }
            item {
                NotificationsSection(
                    uiState = uiState,
                    onToggleTransactionAlerts = onToggleTransactionAlerts,
                    onToggleWeeklyDigest = onToggleWeeklyDigest,
                    onToggleDebtSavingsReminders = onToggleDebtSavingsReminders
                )
            }
            item {
                DataPrivacySection(
                    onOpenExport = { activeModal = SettingsModalKind.EXPORT }
                )
            }
            item {
                AppCustomizationSection(
                    uiState = uiState,
                    onSelectTheme = onSelectTheme,
                    onToggleHaptics = onToggleHapticFeedback,
                    onToggleAutoRecordReceiptScan = onToggleAutoRecordReceiptScan,
                    onOpenCategories = { activeModal = SettingsModalKind.CATEGORIES }
                )
            }
            item {
                AppUpdatesSection(
                    uiState = uiState,
                    appVersionName = appVersionName,
                    onToggleAutoCheck = onSetAutoCheckUpdates,
                    onEditRepo = { activeModal = SettingsModalKind.UPDATE_REPO },
                    onCheckNow = onCheckUpdatesManual,
                    onOpenAvailableUpdate = onOpenAvailableUpdate
                )
            }
        }

        item {
            val signoutInteraction = remember { MutableInteractionSource() }
            Surface(
                onClick = { activeModal = SettingsModalKind.SIGNOUT },
                interactionSource = signoutInteraction,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .height(48.dp)
                    .iosPressScale(signoutInteraction, 0.96f)
                    .testTag("settings_signout_button"),
                shape = CircleShape,
                color = VynceTheme.colors.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Lock or sign out",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }

    when (activeModal) {
        SettingsModalKind.PERSONAL -> PersonalDetailsSheet(
            uiState = uiState,
            onPickAvatarPhoto = ::launchAvatarPicker,
            onDismiss = { activeModal = null },
            onSave = { name, username, email, phone, taxResidency ->
                onUpdateProfile(name, username, email, phone, taxResidency)
                activeModal = null
            }
        )
        SettingsModalKind.CHANGE_PIN -> ChangePinSheet(
            onDismiss = { activeModal = null },
            onChangePin = { currentPin, newPin, onDone ->
                onChangePin(currentPin, newPin) { ok ->
                    onDone(ok)
                    if (ok) activeModal = null
                }
            }
        )
        SettingsModalKind.LINKED -> LinkedAccountsSheet(
            cards = uiState.cards,
            onDismiss = { activeModal = null },
            onManageInWallet = {
                activeModal = null
                onNavigate(PageId.WALLET)
            }
        )
        SettingsModalKind.CURRENCY -> CurrencyPickerSheet(
            currentCurrency = uiState.settings.primaryCurrency,
            onDismiss = { activeModal = null },
            onSelect = { code ->
                onSelectCurrency(code)
                activeModal = null
            }
        )
        SettingsModalKind.CATEGORIES -> CategoriesManagerSheet(
            customCategories = uiState.customCategories,
            onDismiss = { activeModal = null },
            onAddCategory = onAddCustomCategory,
            onUpdateCategory = onUpdateCustomCategory,
            onDeleteCategory = onDeleteCustomCategory
        )
        SettingsModalKind.EXPORT -> ExportArchiveSheet(
            onDismiss = { activeModal = null },
            onExportExcel = {
                val fileName = "vynce-ledger-${LocalDate.now()}.xlsx"
                exportExcelLauncher.launch(fileName)
            },
            onExportJson = {
                val fileName = "vynce-backup-${LocalDate.now()}.json"
                exportJsonLauncher.launch(fileName)
            },
            onImportJson = {
                importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            }
        )
        SettingsModalKind.UPDATE_REPO -> UpdateRepoSheet(
            currentRepo = uiState.settings.githubRepo,
            onDismiss = { activeModal = null },
            onSave = { repo ->
                onSetGithubRepo(repo)
                activeModal = null
            }
        )
        SettingsModalKind.SIGNOUT -> SignOutSheet(
            onDismiss = { activeModal = null },
            onLockSession = {
                activeModal = null
                onLockSession()
            },
            onEraseAllData = {
                activeModal = null
                ProfileAvatarStore.clear(context)
                CardArtworkStore.clearAll(context)
                onEraseAllData()
            }
        )
        null -> Unit
    }

    ProfilePhotoCropModal(
        sourceBitmap = pendingCropBitmap,
        isSaving = isSavingAvatar,
        onCancel = {
            val toRecycle = pendingCropBitmap
            pendingCropBitmap = null
            if (toRecycle != null && !toRecycle.isRecycled) {
                toRecycle.recycle()
            }
        },
        onConfirmCrop = { zoom, panX, panY, viewportPx ->
            val targetBitmap = pendingCropBitmap ?: return@ProfilePhotoCropModal
            scope.launch {
                isSavingAvatar = true
                val ok = ProfileAvatarStore.saveCroppedBitmap(
                    context = context,
                    source = targetBitmap,
                    zoom = zoom,
                    panX = panX,
                    panY = panY,
                    viewportSizePx = viewportPx
                )
                isSavingAvatar = false
                pendingCropBitmap = null
                if (!targetBitmap.isRecycled) {
                    targetBitmap.recycle()
                }
                onShowToast(
                    if (ok) "Foto profil berhasil diperbarui."
                    else "Gagal menyimpan foto profil."
                )
            }
        }
    )
}

@Composable
private fun AccountManagementSection(
    uiState: VynceUiState,
    onOpenPersonal: () -> Unit,
    onOpenSubscriptions: () -> Unit,
    onOpenChangePin: () -> Unit,
    onOpenLinked: () -> Unit,
    onOpenCurrency: () -> Unit
) {
    val bankCount = remember(uiState.cards) {
        uiState.cards.count { it.type == WalletItemType.CARD }
    }
    val portfolioCount = remember(uiState.cards) {
        uiState.cards.count { it.type == WalletItemType.ASSET }
    }
    val profileSummary = remember(uiState.profile) {
        listOf(uiState.profile.email, uiState.profile.phone, uiState.profile.taxResidency)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
            .ifBlank { "Lengkapi email, nomor HP & domisili" }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Account management",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        VynceSurfaceCard(
            containerColor = VynceTheme.colors.surfaceContainerLowest,
            cornerRadius = 20
        ) {
            SettingsActionRow(
                icon = "person",
                title = "Personal details",
                subtitle = profileSummary,
                onClick = onOpenPersonal,
                tag = "settings_personal_details"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsActionRow(
                icon = "subscriptions",
                title = "Langganan & Tagihan",
                subtitle = if (uiState.subscriptions.isEmpty()) {
                    "Kelola kartu langganan & masa expired"
                } else {
                    "${uiState.subscriptions.size} langganan tercatat"
                },
                onClick = onOpenSubscriptions,
                tag = "settings_subscriptions_row"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsActionRow(
                icon = "lock",
                title = "Ubah PIN Keamanan",
                subtitle = "Perbarui PIN 6-digit akses vault",
                onClick = onOpenChangePin,
                tag = "settings_change_pin_row"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsActionRow(
                icon = "account_balance",
                title = "Linked accounts",
                subtitle = "$bankCount banks · $portfolioCount portfolios",
                onClick = onOpenLinked,
                tag = "settings_linked_accounts"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsActionRow(
                icon = "currency_exchange",
                title = "Primary currency",
                subtitle = uiState.settings.primaryCurrency.label,
                onClick = onOpenCurrency,
                tag = "settings_primary_currency"
            )
        }
    }
}

@Composable
private fun NotificationsSection(
    uiState: VynceUiState,
    onToggleTransactionAlerts: () -> Unit,
    onToggleWeeklyDigest: () -> Unit,
    onToggleDebtSavingsReminders: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Notifications",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        VynceSurfaceCard(
            containerColor = VynceTheme.colors.surfaceContainerLowest,
            cornerRadius = 20
        ) {
            SettingsToggleRow(
                icon = "notifications_active",
                title = "Transaction alerts",
                checked = uiState.settings.transactionAlerts,
                onToggle = onToggleTransactionAlerts,
                tag = "settings_switch_tx_alerts"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsToggleRow(
                icon = "insights",
                title = "Weekly digest",
                checked = uiState.settings.weeklyDigest,
                onToggle = onToggleWeeklyDigest,
                tag = "settings_switch_weekly_digest"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsToggleRow(
                icon = "event_repeat",
                title = "Debt & savings reminders",
                checked = uiState.settings.debtSavingsReminders,
                onToggle = onToggleDebtSavingsReminders,
                tag = "settings_switch_reminders"
            )
        }
    }
}

@Composable
private fun DataPrivacySection(
    onOpenExport: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Security & backup",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        VynceSurfaceCard(
            containerColor = VynceTheme.colors.surfaceContainerLowest,
            cornerRadius = 20
        ) {
            SettingsActionRow(
                icon = "table_view",
                title = "Export & import backup",
                subtitle = "Excel (.xlsx) & JSON restore",
                onClick = onOpenExport,
                tag = "settings_export_row"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = vynceIcon("shield_lock"),
                    contentDescription = null,
                    tint = VynceTheme.colors.success,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Hardware vault encryption",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Active",
                    style = MaterialTheme.typography.labelSmall,
                    color = VynceTheme.colors.success
                )
            }
        }
    }
}

@Composable
private fun AppCustomizationSection(
    uiState: VynceUiState,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleHaptics: () -> Unit,
    onToggleAutoRecordReceiptScan: () -> Unit,
    onOpenCategories: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "App customization",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        VynceSurfaceCard(
            containerColor = VynceTheme.colors.surfaceContainerLowest,
            cornerRadius = 20
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = vynceIcon("palette"),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Theme mode",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(VynceTheme.colors.surfaceContainer)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    THEME_MODE_OPTIONS.forEach { (mode, label) ->
                        val active = uiState.settings.theme == mode
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent
                                )
                                .clickable { onSelectTheme(mode) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("settings_theme_${mode.value}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsToggleRow(
                icon = "vibration",
                title = "Haptic feedback",
                checked = uiState.settings.hapticFeedback,
                onToggle = onToggleHaptics,
                tag = "settings_switch_haptics"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsToggleRow(
                icon = "receipt_long",
                title = "Scan struk otomatis",
                subtitle = "Langsung catat transaksi setelah struk dipindai",
                checked = uiState.settings.autoRecordReceiptScan,
                onToggle = onToggleAutoRecordReceiptScan,
                tag = "settings_switch_auto_receipt_scan"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsActionRow(
                icon = "category",
                title = "Kategori transaksi",
                subtitle = if (uiState.customCategories.isEmpty()) {
                    "Tambah, ubah, atau hapus kategori kustom"
                } else {
                    "${uiState.customCategories.size} kategori kustom"
                },
                onClick = onOpenCategories,
                tag = "settings_categories_row"
            )
        }
    }
}

@Composable
private fun AppUpdatesSection(
    uiState: VynceUiState,
    appVersionName: String,
    onToggleAutoCheck: (Boolean) -> Unit,
    onEditRepo: () -> Unit,
    onCheckNow: () -> Unit,
    onOpenAvailableUpdate: () -> Unit
) {
    val availableRelease = uiState.latestAvailableRelease
    val statusText = uiState.lastUpdateCheckStatus

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "App updates",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        VynceSurfaceCard(
            containerColor = VynceTheme.colors.surfaceContainerLowest,
            cornerRadius = 20
        ) {
            SettingsToggleRow(
                icon = "system_update",
                title = "GitHub release alerts",
                checked = uiState.settings.autoCheckUpdates,
                onToggle = { onToggleAutoCheck(!uiState.settings.autoCheckUpdates) },
                tag = "settings_switch_auto_updates"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsActionRow(
                icon = "verified_user",
                title = "Release source",
                subtitle = "${uiState.settings.githubRepo} · v$appVersionName",
                onClick = onEditRepo,
                tag = "settings_update_repo_row"
            )
            if (availableRelease != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Surface(
                    onClick = onOpenAvailableUpdate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("settings_open_available_update_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Update tersedia: ${availableRelease.tagName}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "Ketuk untuk mengunduh & memasang pembaruan",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Icon(
                            imageVector = vynceIcon("download"),
                            contentDescription = "Buka popup pembaruan",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VyncePrimaryButton(
                    text = if (uiState.isCheckingUpdates) "Checking GitHub..." else "Check for updates now",
                    containerColor = VynceTheme.colors.accent,
                    contentColor = VynceTheme.colors.onAccent,
                    enabled = !uiState.isCheckingUpdates,
                    onClick = onCheckNow,
                    modifier = Modifier.testTag("settings_check_updates_button")
                )
                if (!statusText.isNullOrBlank()) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (availableRelease != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.testTag("settings_update_status_text")
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: String,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = vynceIcon(icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Icon(
            imageVector = vynceIcon("chevron_right"),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SettingsToggleRow(
    icon: String,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onToggle: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = vynceIcon(icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        VynceSwitch(
            checked = checked,
            onCheckedChange = { onToggle() },
            modifier = Modifier.testTag(tag)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonalDetailsSheet(
    uiState: VynceUiState,
    onPickAvatarPhoto: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(uiState.profile.name) }
    var username by remember { mutableStateOf(uiState.profile.username) }
    var email by remember { mutableStateOf(uiState.profile.email) }
    var phone by remember { mutableStateOf(uiState.profile.phone) }
    var taxResidency by remember { mutableStateOf(uiState.profile.taxResidency) }
    val cleanedUsername = remember(username) {
        username.trim().trimStart('@').replace(" ", "")
    }

    val context = LocalContext.current
    val avatarBitmap = rememberProfileAvatar()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            VynceModalHeader(
                title = "Personal details",
                onClose = onDismiss,
                closeTag = "personal_close_button"
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VynceAvatarBadge(
                    initials = uiState.profile.initials,
                    avatarBitmap = avatarBitmap,
                    size = 58.dp,
                    cornerRadius = 18.dp,
                    fontSize = 20.sp,
                    showCameraBadge = true,
                    onClick = onPickAvatarPhoto
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Profile photo",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (avatarBitmap != null) "Tap photo to change" else "Tap avatar to upload photo",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (avatarBitmap != null) {
                    TextButton(onClick = { ProfileAvatarStore.clear(context) }) {
                        Text(
                            text = "Remove",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama lengkap") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = username,
                onValueChange = { next -> username = next.filter { !it.isWhitespace() } },
                label = { Text("Username pemulihan") },
                prefix = { Text("@") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("personal_username_input")
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("personal_email_input")
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Nomor HP") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("personal_phone_input")
            )
            OutlinedTextField(
                value = taxResidency,
                onValueChange = { taxResidency = it },
                label = { Text("Domisili / Negara") },
                placeholder = { Text("Contoh: Indonesia") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("personal_residency_input")
            )
            VyncePrimaryButton(
                text = "Simpan profil",
                enabled = name.isNotBlank() && cleanedUsername.length >= 3,
                onClick = {
                    onSave(
                        name.trim(),
                        cleanedUsername,
                        email.trim(),
                        phone.trim(),
                        taxResidency.trim()
                    )
                },
                modifier = Modifier
                    .padding(top = 4.dp)
                    .testTag("personal_save_button")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChangePinSheet(
    onDismiss: () -> Unit,
    onChangePin: (String, String, (Boolean) -> Unit) -> Unit
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            VynceModalHeader(
                title = "Ubah PIN Keamanan",
                onClose = onDismiss,
                closeTag = "change_pin_close_button"
            )
            OutlinedTextField(
                value = currentPin,
                onValueChange = { next ->
                    currentPin = next.filter { it.isDigit() }.take(6)
                    errorText = null
                },
                label = { Text("PIN saat ini (6 digit)") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("change_pin_current_input")
            )
            OutlinedTextField(
                value = newPin,
                onValueChange = { next ->
                    newPin = next.filter { it.isDigit() }.take(6)
                    errorText = null
                },
                label = { Text("PIN baru (6 digit)") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("change_pin_new_input")
            )
            OutlinedTextField(
                value = confirmPin,
                onValueChange = { next ->
                    confirmPin = next.filter { it.isDigit() }.take(6)
                    errorText = null
                },
                label = { Text("Konfirmasi PIN baru") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("change_pin_confirm_input")
            )
            errorText?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            VyncePrimaryButton(
                text = if (isSubmitting) "Memverifikasi..." else "Simpan PIN baru",
                enabled = !isSubmitting,
                onClick = {
                    when {
                        currentPin.length != 6 -> errorText = "PIN saat ini harus 6 digit."
                        newPin.length != 6 -> errorText = "PIN baru harus 6 digit."
                        newPin != confirmPin -> errorText = "Konfirmasi PIN tidak cocok."
                        else -> {
                            isSubmitting = true
                            onChangePin(currentPin, newPin) { ok ->
                                isSubmitting = false
                                if (!ok) {
                                    errorText = "PIN saat ini salah atau PIN baru tidak valid."
                                }
                            }
                        }
                    }
                },
                modifier = Modifier
                    .padding(top = 4.dp)
                    .testTag("change_pin_save_button")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LinkedAccountsSheet(
    cards: List<WalletCard>,
    onDismiss: () -> Unit,
    onManageInWallet: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            VynceModalHeader(
                title = "Linked accounts",
                onClose = onDismiss,
                closeTag = "linked_close_button"
            )
            VynceSurfaceCard(
                containerColor = VynceTheme.colors.surfaceContainerLowest,
                cornerRadius = 16
            ) {
                if (cards.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No wallets connected yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                    ) {
                        itemsIndexed(cards, key = { _, card -> card.id }) { index, card ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = card.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${card.category} · ${card.number}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "Connected",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VynceTheme.colors.success
                                )
                            }
                            if (index < cards.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
            VyncePrimaryButton(
                text = "Manage in Wallet",
                containerColor = VynceTheme.colors.accent,
                contentColor = VynceTheme.colors.onAccent,
                onClick = onManageInWallet
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CurrencyPickerSheet(
    currentCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onSelect: (CurrencyCode) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            VynceModalHeader(
                title = "Primary currency",
                onClose = onDismiss,
                closeTag = "currency_close_button"
            )
            CurrencyCode.entries.forEach { code ->
                val active = currentCurrency == code
                Surface(
                    onClick = { onSelect(code) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("currency_option_${code.name}"),
                    shape = RoundedCornerShape(16.dp),
                    color = if (active) MaterialTheme.colorScheme.secondaryContainer
                    else Color.Transparent,
                    border = BorderStroke(
                        1.dp,
                        if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = code.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (active) {
                            Icon(
                                imageVector = vynceIcon("check"),
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportArchiveSheet(
    onDismiss: () -> Unit,
    onExportExcel: () -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            VynceModalHeader(
                title = "Export & import backup",
                onClose = onDismiss,
                closeTag = "export_close_button"
            )
            Text(
                text = "Generate a multi-sheet Excel workbook (.xlsx), save a portable JSON backup before updating Vynce, or restore an existing .json backup onto this device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            VyncePrimaryButton(
                text = "Export to Excel (.xlsx)",
                containerColor = VynceTheme.colors.accent,
                contentColor = VynceTheme.colors.onAccent,
                onClick = onExportExcel,
                modifier = Modifier.testTag("export_excel_button")
            )
            Surface(
                onClick = onExportJson,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("export_download_button"),
                shape = CircleShape,
                color = VynceTheme.colors.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = vynceIcon("download"),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Download JSON backup (.json)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Surface(
                onClick = onImportJson,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("export_import_button"),
                shape = CircleShape,
                color = VynceTheme.colors.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = vynceIcon("upload_file"),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Import JSON backup (.json)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UpdateRepoSheet(
    currentRepo: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var repoText by remember { mutableStateOf(currentRepo) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            VynceModalHeader(
                title = "Release repository",
                onClose = onDismiss,
                closeTag = "repo_close_button"
            )
            Text(
                text = "Enter the GitHub owner/repository used to check for newly tagged Vynce releases.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = repoText,
                onValueChange = { repoText = it.filter { ch -> !ch.isWhitespace() } },
                label = { Text("GitHub repository (owner/repo)") },
                placeholder = { Text("Bagas240/Vynce") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("update_repo_input")
            )
            val cleanedRepo = com.example.data.update.GitHubReleaseChecker.cleanRepoSlug(repoText)
            VyncePrimaryButton(
                text = "Save repository",
                enabled = cleanedRepo.contains("/") && !cleanedRepo.startsWith("/") && !cleanedRepo.endsWith("/"),
                onClick = { onSave(cleanedRepo) },
                modifier = Modifier.testTag("update_repo_save_button")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SignOutSheet(
    onDismiss: () -> Unit,
    onLockSession: () -> Unit,
    onEraseAllData: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            VynceModalHeader(
                title = "Lock or sign out",
                onClose = onDismiss,
                closeTag = "signout_close_button"
            )
            Text(
                text = "Locking returns you to the PIN screen while keeping all your wallets, transactions, and goals intact. Erasing permanently clears local data on this device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            VyncePrimaryButton(
                text = "Lock Vynce",
                onClick = onLockSession,
                modifier = Modifier.testTag("signout_lock_button")
            )
            VyncePrimaryButton(
                text = "Erase all local data",
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                onClick = onEraseAllData,
                modifier = Modifier.testTag("signout_confirm_reset_button")
            )
            Surface(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = CircleShape,
                color = VynceTheme.colors.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

private val SETTINGS_CATEGORY_ICON_OPTIONS = listOf(
    "label",
    "shopping_bag",
    "local_cafe",
    "train",
    "home_work",
    "credit_card",
    "payments",
    "laptop_mac",
    "school",
    "directions_car",
    "shield",
    "trending_up"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CategoriesManagerSheet(
    customCategories: List<CustomCategory>,
    onDismiss: () -> Unit,
    onAddCategory: (TransactionKind, String, String) -> Unit,
    onUpdateCategory: (String, TransactionKind, String, String) -> Unit,
    onDeleteCategory: (String) -> Unit
) {
    var selectedKind by remember { mutableStateOf(TransactionKind.EXPENSE) }
    var nameInput by remember { mutableStateOf("") }
    var selectedIcon by remember { mutableStateOf("label") }
    var editingCat by remember { mutableStateOf<CustomCategory?>(null) }
    var pendingDeleteCat by remember { mutableStateOf<CustomCategory?>(null) }

    val filtered = remember(customCategories, selectedKind) {
        customCategories.filter { it.kind == selectedKind }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            VynceModalHeader(
                title = "Kategori transaksi",
                onClose = onDismiss,
                closeTag = "categories_sheet_close"
            )

            VyncePillTabRow(
                items = listOf(
                    TransactionKind.EXPENSE.value to "Pengeluaran",
                    TransactionKind.INCOME.value to "Pemasukan"
                ),
                selectedId = selectedKind.value,
                onSelect = { nextId ->
                    selectedKind = TransactionKind.fromValue(nextId)
                    editingCat = null
                    nameInput = ""
                    selectedIcon = "label"
                },
                tagPrefix = "categories_kind"
            )

            VynceSurfaceCard(
                containerColor = VynceTheme.colors.surfaceContainerLow,
                cornerRadius = 16
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = {
                            Text(
                                if (editingCat != null) "Edit nama kategori"
                                else "Nama kategori baru"
                            )
                        },
                        placeholder = {
                            Text(
                                if (selectedKind == TransactionKind.INCOME) "cth. Freelance, Bonus"
                                else "cth. Kesehatan, Hobi"
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_category_name_input")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SETTINGS_CATEGORY_ICON_OPTIONS.forEach { iconKey ->
                            val active = selectedIcon == iconKey
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) MaterialTheme.colorScheme.primaryContainer
                                        else VynceTheme.colors.surfaceContainerLowest
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (active) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedIcon = iconKey },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = vynceIcon(iconKey),
                                    contentDescription = iconKey,
                                    tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (editingCat != null) {
                            TextButton(
                                onClick = {
                                    editingCat = null
                                    nameInput = ""
                                    selectedIcon = "label"
                                }
                            ) {
                                Text("Batal")
                            }
                        }
                        VyncePrimaryButton(
                            text = if (editingCat != null) "Simpan perubahan" else "Tambah kategori",
                            containerColor = VynceTheme.colors.accent,
                            contentColor = VynceTheme.colors.onAccent,
                            enabled = nameInput.isNotBlank(),
                            onClick = {
                                val trimmed = nameInput.trim()
                                if (trimmed.isNotEmpty()) {
                                    val target = editingCat
                                    if (target != null) {
                                        onUpdateCategory(target.id, selectedKind, trimmed, selectedIcon)
                                    } else {
                                        onAddCategory(selectedKind, trimmed, selectedIcon)
                                    }
                                    editingCat = null
                                    nameInput = ""
                                    selectedIcon = "label"
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_category_save_button")
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                VynceSurfaceCard(
                    containerColor = VynceTheme.colors.surfaceContainerLow,
                    cornerRadius = 16
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Belum ada kategori kustom untuk jenis ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                VynceSurfaceCard(
                    containerColor = VynceTheme.colors.surfaceContainerLowest,
                    cornerRadius = 16
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                    ) {
                        itemsIndexed(filtered, key = { _, cat -> cat.id }) { idx, cat ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(VynceTheme.colors.surfaceContainerLow),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = vynceIcon(cat.icon),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = cat.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            editingCat = cat
                                            nameInput = cat.name
                                            selectedIcon = cat.icon
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("settings_category_edit_${cat.id}")
                                    ) {
                                        Icon(
                                            imageVector = vynceIcon("edit"),
                                            contentDescription = "Edit ${cat.name}",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteCat = cat },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("settings_category_delete_${cat.id}")
                                    ) {
                                        Icon(
                                            imageVector = vynceIcon("delete_outline"),
                                            contentDescription = "Hapus ${cat.name}",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            if (idx < filtered.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteCat?.let { cat ->
        AlertDialog(
            onDismissRequest = { pendingDeleteCat = null },
            containerColor = VynceTheme.colors.surfaceContainerLowest,
            title = {
                Text(
                    text = "Hapus kategori \"${cat.name}\"?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "Kategori kustom ini akan dihapus dari pilihan pencatatan baru.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (editingCat?.id == cat.id) {
                            editingCat = null
                            nameInput = ""
                        }
                        onDeleteCategory(cat.id)
                        pendingDeleteCat = null
                    },
                    modifier = Modifier.testTag("settings_category_delete_confirm")
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteCat = null }) {
                    Text("Batal")
                }
            }
        )
    }
}
