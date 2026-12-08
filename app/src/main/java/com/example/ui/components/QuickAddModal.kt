package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.receipt.ReceiptScanResult
import com.example.data.receipt.ReceiptScanner
import com.example.model.CurrencyCode
import com.example.model.CustomCategory
import com.example.model.SpendingCategory
import com.example.model.TransactionKind
import com.example.model.WalletCard
import com.example.model.parseMoneyInput
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.VynceTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

private val TRANSACTION_KIND_OPTIONS = listOf(
    TransactionKind.INCOME to "Income",
    TransactionKind.EXPENSE to "Expense"
)

private val CATEGORY_ICON_CHOICES = listOf(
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
fun QuickAddModal(
    open: Boolean,
    initialKind: TransactionKind,
    initialCardId: String,
    cards: List<WalletCard>,
    customCategories: List<CustomCategory> = emptyList(),
    primaryCurrency: CurrencyCode = CurrencyCode.IDR,
    autoRecordReceiptScan: Boolean = true,
    onDismiss: () -> Unit,
    onAddCustomCategory: (TransactionKind, String, String) -> Unit = { _, _, _ -> },
    onUpdateCustomCategory: (String, TransactionKind, String, String) -> Unit = { _, _, _, _ -> },
    onDeleteCustomCategory: (String) -> Unit = {},
    onSave: (TransactionKind, Double, String, SpendingCategory, String, String?) -> Unit,
    onShowToast: (String) -> Unit = {},
    onNavigateToWallet: () -> Unit = {}
) {
    if (!open) return

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var kind by remember(open, initialKind) { mutableStateOf(initialKind) }
    var amountText by remember(open) { mutableStateOf("") }
    var titleText by remember(open) { mutableStateOf("") }
    var cardId by remember(open, initialCardId) {
        val defaultId = initialCardId.takeIf { id ->
            id.isNotEmpty() && cards.any { it.id == id && !it.frozen }
        } ?: cards.firstOrNull { !it.frozen }?.id ?: cards.firstOrNull()?.id.orEmpty()
        mutableStateOf(defaultId)
    }
    var category by remember(open, initialKind) {
        mutableStateOf(
            if (initialKind == TransactionKind.INCOME) SpendingCategory.SALARY_TRANSFERS
            else SpendingCategory.GROCERIES_DINING
        )
    }
    var selectedCustomCategory by remember(open, initialKind) { mutableStateOf<String?>(null) }
    var addingCustomCategory by remember(open) { mutableStateOf(false) }
    var editingCustomCategoryId by remember(open) { mutableStateOf<String?>(null) }
    var newCategoryInput by remember(open) { mutableStateOf("") }
    var newCategoryIcon by remember(open) { mutableStateOf("label") }

    var isScanningReceipt by remember(open) { mutableStateOf(false) }
    var scanStatusMessage by remember(open) { mutableStateOf<String?>(null) }
    var scanStatusIsError by remember(open) { mutableStateOf(false) }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }

    DisposableEffect(open) {
        onDispose {
            ReceiptScanner.cleanupStaleTempFiles(context)
        }
    }

    LaunchedEffect(open, cards) {
        if (open && cards.isNotEmpty()) {
            val current = cards.firstOrNull { it.id == cardId }
            if (current == null || current.frozen) {
                cardId = cards.firstOrNull { !it.frozen }?.id ?: cards.first().id
            }
        }
    }

    fun handleReceiptUri(uri: Uri, tempFile: File? = null) {
        if (isScanningReceipt) {
            tempFile?.let { runCatching { it.delete() } }
            return
        }
        isScanningReceipt = true
        scanStatusMessage = null
        scanStatusIsError = false
        coroutineScope.launch {
            try {
                when (
                    val result = ReceiptScanner.scanFromUri(
                        context = context,
                        uri = uri,
                        cards = cards,
                        customCategories = customCategories,
                        primaryCurrency = primaryCurrency,
                        fallbackCardId = cardId.ifEmpty { cards.firstOrNull()?.id }
                    )
                ) {
                    is ReceiptScanResult.Error -> {
                        scanStatusIsError = true
                        scanStatusMessage = result.message
                    }
                    is ReceiptScanResult.Success -> {
                        val parsed = result.receipt
                        kind = parsed.kind
                        titleText = parsed.title
                        category = parsed.category
                        selectedCustomCategory = parsed.customCategoryName
                        addingCustomCategory = false
                        val suggestedCard = parsed.suggestedCardId?.let { id -> cards.firstOrNull { it.id == id } }
                        val resolvedCard = when {
                            suggestedCard != null && !suggestedCard.frozen -> suggestedCard
                            else -> cards.firstOrNull { it.id == cardId && !it.frozen }
                                ?: cards.firstOrNull { !it.frozen }
                                ?: suggestedCard
                                ?: cards.firstOrNull()
                        }
                        val targetCardId = resolvedCard?.id.orEmpty()
                        if (targetCardId.isNotEmpty()) {
                            cardId = targetCardId
                        }

                        if (parsed.amountPrimary > 0.0) {
                            amountText = if (primaryCurrency == CurrencyCode.IDR) {
                                parsed.amountPrimary.roundToLong().toString()
                            } else {
                                String.format(Locale.US, "%.2f", parsed.amountPrimary)
                            }
                        }

                        if (autoRecordReceiptScan && parsed.amountUsdBase > 0.0 && targetCardId.isNotEmpty()) {
                            if (resolvedCard?.frozen == true) {
                                scanStatusIsError = true
                                scanStatusMessage = "Kartu ${resolvedCard.title} sedang dibekukan (Frozen). Buka freeze di Wallet atau gunakan kartu aktif."
                            } else {
                                onSave(
                                    parsed.kind,
                                    parsed.amountUsdBase,
                                    parsed.title,
                                    parsed.category,
                                    targetCardId,
                                    parsed.customCategoryName
                                )
                                val kindTag = if (parsed.kind == TransactionKind.INCOME) "+" else "-"
                                val formattedVal = formatReceiptPreviewAmount(parsed.amountPrimary, primaryCurrency)
                                val catLabel = parsed.customCategoryName ?: parsed.category.displayName
                                onShowToast("Struk tercatat: ${parsed.title} ($kindTag$formattedVal · $catLabel)")
                                onDismiss()
                            }
                        } else if (parsed.amountUsdBase <= 0.0) {
                            scanStatusIsError = false
                            scanStatusMessage =
                                "Keterangan terbaca (${parsed.title}), tetapi nominal total belum jelas. Lengkapi nominal lalu simpan."
                        } else {
                            scanStatusIsError = false
                            val catLabel = parsed.customCategoryName ?: parsed.category.displayName
                            scanStatusMessage = "Detail struk terisi otomatis ($catLabel). Periksa lalu ketuk Save entry."
                        }
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                scanStatusIsError = true
                scanStatusMessage = "Gagal memproses foto struk. Coba ulangi atau gunakan Pilih Gambar."
            } finally {
                tempFile?.let { runCatching { it.delete() } }
                isScanningReceipt = false
            }
        }
    }

    val receiptGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            handleReceiptUri(uri)
        }
    }

    val receiptCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        val path = pendingCameraFilePath
        pendingCameraFilePath = null
        val file = path?.let(::File)
        if (saved && file != null && file.exists() && file.length() > 0L) {
            handleReceiptUri(Uri.fromFile(file), file)
        } else {
            file?.let { runCatching { it.delete() } }
            if (saved) {
                scanStatusIsError = true
                scanStatusMessage = "Foto struk tidak terbaca dari kamera. Coba ulangi atau gunakan Pilih Gambar."
            }
        }
    }

    val availableCategories = if (kind == TransactionKind.INCOME) {
        SpendingCategory.incomeCategories
    } else {
        SpendingCategory.expenseCategories
    }
    val matchingCustomCategories = remember(customCategories, kind) {
        customCategories.filter { it.kind == kind }
    }

    val selectedCard = cards.firstOrNull { it.id == cardId } ?: cards.firstOrNull()
    var accountExpanded by remember { mutableStateOf(false) }
    var categoryExpanded by remember { mutableStateOf(false) }
    val activeCategoryLabel = selectedCustomCategory ?: category.displayName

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
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            VynceModalHeader(
                title = "Log transaction",
                onClose = onDismiss,
                closeTag = "quick_add_close_button"
            )

            Surface(
                onClick = {
                    onDismiss()
                    onNavigateToWallet()
                },
                shape = RoundedCornerShape(12.dp),
                color = VynceTheme.colors.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_add_wallet_shortcut")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ingin tambah kartu / wallet baru?",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Buka Wallet →",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (cards.isEmpty()) {
                VynceSurfaceCard(
                    containerColor = VynceTheme.colors.surfaceContainerLow,
                    cornerRadius = 16
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No wallets yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Add a wallet card or asset first so your income and expenses update a real balance.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                VyncePrimaryButton(
                    text = "Open Wallet",
                    onClick = {
                        onDismiss()
                        onNavigateToWallet()
                    },
                    modifier = Modifier.testTag("quick_add_open_wallet_button")
                )
            } else {
                VynceSurfaceCard(
                    containerColor = VynceTheme.colors.surfaceContainerLow,
                    cornerRadius = 16,
                    modifier = Modifier.testTag("quick_add_receipt_scan_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = vynceIcon("receipt_long"),
                                        contentDescription = "Scan struk",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Scan struk transaksi",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (autoRecordReceiptScan) {
                                        "Otomatis baca isi & langsung catat"
                                    } else {
                                        "Isi form otomatis untuk ditinjau dulu"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = {
                                    if (!isScanningReceipt) {
                                        runCatching {
                                            val appContext = context.applicationContext
                                            val tempFile = ReceiptScanner.createTempCaptureFile(appContext)
                                            pendingCameraFilePath?.let { oldPath ->
                                                runCatching { File(oldPath).delete() }
                                            }
                                            pendingCameraFilePath = tempFile.absolutePath
                                            val captureUri = FileProvider.getUriForFile(
                                                appContext,
                                                "${appContext.packageName}.fileprovider",
                                                tempFile
                                            )
                                            receiptCameraLauncher.launch(captureUri)
                                        }.onFailure {
                                            pendingCameraFilePath?.let { oldPath ->
                                                runCatching { File(oldPath).delete() }
                                            }
                                            pendingCameraFilePath = null
                                            scanStatusIsError = true
                                            scanStatusMessage =
                                                "Kamera tidak tersedia. Gunakan Pilih Gambar struk."
                                        }
                                    }
                                },
                                enabled = !isScanningReceipt,
                                shape = RoundedCornerShape(12.dp),
                                color = VynceTheme.colors.surfaceContainerLowest,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("quick_add_receipt_camera_button")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = vynceIcon("photo_camera"),
                                        contentDescription = "Foto Struk",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Foto Struk",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 6.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    if (!isScanningReceipt) {
                                        receiptGalleryLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                },
                                enabled = !isScanningReceipt,
                                shape = RoundedCornerShape(12.dp),
                                color = VynceTheme.colors.surfaceContainerLowest,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("quick_add_receipt_gallery_button")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = vynceIcon("image"),
                                        contentDescription = "Pilih Gambar",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Pilih Gambar",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 6.dp)
                                    )
                                }
                            }
                        }

                        if (isScanningReceipt) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "Membaca detail struk secara offline...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (!scanStatusMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (scanStatusIsError) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = scanStatusMessage!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (scanStatusIsError) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TRANSACTION_KIND_OPTIONS.forEach { (optionKind, label) ->
                        val selected = kind == optionKind
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable {
                                    kind = optionKind
                                    selectedCustomCategory = null
                                    addingCustomCategory = false
                                    category = if (optionKind == TransactionKind.INCOME) {
                                        SpendingCategory.SALARY_TRANSFERS
                                    } else {
                                        SpendingCategory.GROCERIES_DINING
                                    }
                                }
                                .testTag("quick_add_kind_${optionKind.value}"),
                            shape = CircleShape,
                            color = if (selected) VynceTheme.colors.accent
                            else VynceTheme.colors.surfaceContainerLow,
                            border = if (selected) null
                            else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) VynceTheme.colors.onAccent
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (${primaryCurrency.name})") },
                    placeholder = { Text(if (primaryCurrency == CurrencyCode.IDR) "50.000" else "0.00") },
                    singleLine = true,
                    textStyle = MonoTextStyle,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_add_amount_input")
                )

                OutlinedTextField(
                    value = titleText,
                    onValueChange = { titleText = it },
                    label = { Text("Transaction title / note") },
                    placeholder = {
                        Text(if (kind == TransactionKind.INCOME) "e.g. Gaji / Top up" else "e.g. Makan / Tol / Belanja")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_add_title_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ExposedDropdownMenuBox(
                        expanded = accountExpanded,
                        onExpandedChange = { accountExpanded = it },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = selectedCard?.title ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Wallet / Card") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = accountExpanded) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("quick_add_account_select")
                        )
                        ExposedDropdownMenu(
                            expanded = accountExpanded,
                            onDismissRequest = { accountExpanded = false }
                        ) {
                            cards.forEach { card ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (card.frozen) "${card.title} (Frozen)" else card.title,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = if (card.frozen) MaterialTheme.colorScheme.onSurfaceVariant
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                    },
                                    enabled = !card.frozen,
                                    leadingIcon = if (card.frozen) {
                                        {
                                            Icon(
                                                imageVector = vynceIcon("lock"),
                                                contentDescription = "Frozen",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        cardId = card.id
                                        accountExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = categoryExpanded,
                        onExpandedChange = { categoryExpanded = it },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = activeCategoryLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Category") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("quick_add_category_select")
                        )
                        ExposedDropdownMenu(
                            expanded = categoryExpanded,
                            onDismissRequest = { categoryExpanded = false }
                        ) {
                            availableCategories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    onClick = {
                                        category = cat
                                        selectedCustomCategory = null
                                        categoryExpanded = false
                                    }
                                )
                            }
                            if (matchingCustomCategories.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                matchingCustomCategories.forEach { custom ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = custom.name,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = vynceIcon(custom.icon),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        trailingIcon = {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = {
                                                        categoryExpanded = false
                                                        editingCustomCategoryId = custom.id
                                                        newCategoryInput = custom.name
                                                        newCategoryIcon = custom.icon
                                                        addingCustomCategory = true
                                                    },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = vynceIcon("edit"),
                                                        contentDescription = "Edit ${custom.name}",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        if (selectedCustomCategory == custom.name) {
                                                            selectedCustomCategory = null
                                                        }
                                                        if (editingCustomCategoryId == custom.id) {
                                                            editingCustomCategoryId = null
                                                            addingCustomCategory = false
                                                            newCategoryInput = ""
                                                        }
                                                        onDeleteCustomCategory(custom.id)
                                                    },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = vynceIcon("delete_outline"),
                                                        contentDescription = "Delete ${custom.name}",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        },
                                        onClick = {
                                            selectedCustomCategory = custom.name
                                            categoryExpanded = false
                                        }
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Add custom category",
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = vynceIcon("add"),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    categoryExpanded = false
                                    editingCustomCategoryId = null
                                    newCategoryInput = ""
                                    newCategoryIcon = "label"
                                    addingCustomCategory = true
                                },
                                modifier = Modifier.testTag("quick_add_new_category_item")
                            )
                        }
                    }
                }

                if (addingCustomCategory) {
                    VynceSurfaceCard(
                        containerColor = VynceTheme.colors.surfaceContainerLow,
                        cornerRadius = 16
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = newCategoryInput,
                                onValueChange = { newCategoryInput = it },
                                label = {
                                    Text(
                                        when {
                                            editingCustomCategoryId != null -> "Edit kategori"
                                            kind == TransactionKind.INCOME -> "New income category"
                                            else -> "New expense category"
                                        }
                                    )
                                },
                                placeholder = {
                                    Text(
                                        if (kind == TransactionKind.INCOME) "e.g. Freelance, Bonus"
                                        else "e.g. Kesehatan, Hobi"
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quick_add_custom_cat_input")
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CATEGORY_ICON_CHOICES.forEach { iconKey ->
                                    val selected = newCategoryIcon == iconKey
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                                else VynceTheme.colors.surfaceContainerLowest
                                            )
                                            .border(
                                                width = 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outlineVariant,
                                                shape = CircleShape
                                            )
                                            .clickable { newCategoryIcon = iconKey },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = vynceIcon(iconKey),
                                            contentDescription = iconKey,
                                            tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                            else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = {
                                        addingCustomCategory = false
                                        editingCustomCategoryId = null
                                        newCategoryInput = ""
                                    }
                                ) {
                                    Text("Cancel")
                                }
                                Surface(
                                    onClick = {
                                        val trimmed = newCategoryInput.trim()
                                        if (trimmed.isNotEmpty()) {
                                            val editId = editingCustomCategoryId
                                            if (editId != null) {
                                                onUpdateCustomCategory(editId, kind, trimmed, newCategoryIcon)
                                            } else {
                                                onAddCustomCategory(kind, trimmed, newCategoryIcon)
                                            }
                                            selectedCustomCategory = trimmed
                                            newCategoryInput = ""
                                            newCategoryIcon = "label"
                                            editingCustomCategoryId = null
                                            addingCustomCategory = false
                                        }
                                    },
                                    enabled = newCategoryInput.isNotBlank(),
                                    shape = CircleShape,
                                    color = if (newCategoryInput.isNotBlank()) VynceTheme.colors.accent
                                    else VynceTheme.colors.surfaceContainerHigh,
                                    contentColor = if (newCategoryInput.isNotBlank()) VynceTheme.colors.onAccent
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("quick_add_custom_cat_save")
                                ) {
                                    Text(
                                        text = if (editingCustomCategoryId != null) "Simpan" else "Add category",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                val parsedAmount = remember(amountText, primaryCurrency) {
                    parseMoneyInput(amountText, primaryCurrency)
                }
                val targetCardId = selectedCard?.id ?: ""
                val isSelectedFrozen = selectedCard?.frozen == true
                if (isSelectedFrozen && selectedCard != null) {
                    Text(
                        text = "Kartu ${selectedCard.title} sedang dibekukan (Frozen). Tidak bisa mencatat transaksi pada kartu ini.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                VyncePrimaryButton(
                    text = if (isSelectedFrozen) "Kartu dibekukan (Frozen)" else "Save entry",
                    enabled = targetCardId.isNotEmpty() && !isSelectedFrozen && parsedAmount != null && parsedAmount > 0.0,
                    onClick = {
                        val num = parsedAmount ?: return@VyncePrimaryButton
                        val amountUsdBase = primaryCurrency.toUsdBase(num)
                        val fallbackTitle = selectedCustomCategory ?: if (kind == TransactionKind.INCOME) {
                            "Income"
                        } else {
                            category.displayName
                        }
                        val finalTitle = titleText.trim().ifEmpty { fallbackTitle }
                        onSave(kind, amountUsdBase, finalTitle, category, targetCardId, selectedCustomCategory)
                        onDismiss()
                    },
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .testTag("quick_add_save_button")
                )
            }
        }
    }
}

private val previewFormatterIdr = ThreadLocal.withInitial {
    NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = 0
        maximumFractionDigits = 0
    }
}

private val previewFormatterDecimal = ThreadLocal.withInitial {
    NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
}

private fun formatReceiptPreviewAmount(amount: Double, currency: CurrencyCode): String {
    val formatter = if (currency == CurrencyCode.IDR) {
        previewFormatterIdr.get()
    } else {
        previewFormatterDecimal.get()
    }
    val formatted = formatter?.format(amount) ?: amount.toString()
    return "${currency.symbol}$formatted"
}
