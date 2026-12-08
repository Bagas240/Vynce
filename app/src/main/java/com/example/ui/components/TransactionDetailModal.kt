package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CurrencyCode
import com.example.model.CustomCategory
import com.example.model.SpendingCategory
import com.example.model.TransactionItem
import com.example.model.TransactionKind
import com.example.model.WalletCard
import com.example.model.parseMoneyInput
import com.example.ui.VynceUiState
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.VynceTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

private val ID_LOCALE = Locale.forLanguageTag("id-ID")
private val DAY_DATE_FORMATTER = DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy", ID_LOCALE)
private val TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm", ID_LOCALE)

private fun formatTxDateLabel(tx: TransactionItem): String {
    if (tx.createdAtMillis <= 0L) return tx.timestamp.ifBlank { "-" }
    return runCatching {
        Instant.ofEpochMilli(tx.createdAtMillis)
            .atZone(ZoneId.systemDefault())
            .format(DAY_DATE_FORMATTER)
    }.getOrElse { tx.timestamp }
}

private fun formatTxTimeLabel(tx: TransactionItem): String {
    if (tx.createdAtMillis <= 0L) return "-"
    return runCatching {
        Instant.ofEpochMilli(tx.createdAtMillis)
            .atZone(ZoneId.systemDefault())
            .format(TIME_FORMATTER) + " WIB"
    }.getOrElse { "-" }
}

private fun formatAmountForInput(amountUsd: Double, currency: CurrencyCode): String {
    val converted = currency.fromUsdBase(amountUsd)
    if (!converted.isFinite()) return ""
    return if (currency == CurrencyCode.IDR) {
        val rounded = round(converted)
        if (abs(converted - rounded) < 0.01) {
            String.format(Locale.US, "%.0f", rounded)
        } else {
            String.format(Locale.US, "%.2f", converted)
        }
    } else {
        String.format(Locale.US, "%.2f", converted)
    }
}

private fun formatRemainingEditWindow(remainingMs: Long): String {
    val totalMinutes = (remainingMs / 60_000L).coerceAtLeast(1L)
    val hours = totalMinutes / 60L
    val mins = totalMinutes % 60L
    return when {
        hours > 0L && mins > 0L -> "${hours}j ${mins}m"
        hours > 0L -> "${hours} jam"
        else -> "${mins} menit"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailModal(
    transaction: TransactionItem?,
    uiState: VynceUiState,
    onDismiss: () -> Unit,
    onUpdateTransaction: (
        txId: String,
        kind: TransactionKind,
        amountUsd: Double,
        title: String,
        category: SpendingCategory,
        cardId: String,
        toCardId: String?,
        customCategory: String?
    ) -> Unit,
    onDeleteTransaction: (String) -> Unit
) {
    if (transaction == null) return

    val cards = uiState.cards
    val primaryCurrency = uiState.settings.primaryCurrency
    val sourceCard = remember(transaction.cardId, cards) {
        cards.firstOrNull { it.id == transaction.cardId }
    }
    val destCard = remember(transaction.toCardId, cards) {
        transaction.toCardId?.let { id -> cards.firstOrNull { it.id == id } }
    }
    val linkedCardFrozen = sourceCard?.frozen == true || destCard?.frozen == true
    val nowMs = remember(transaction.id) { System.currentTimeMillis() }
    val canEdit = transaction.isEditableAt(nowMs) && cards.isNotEmpty() && !linkedCardFrozen
    val remainingLabel = remember(transaction.id, nowMs) {
        formatRemainingEditWindow(transaction.remainingEditMillisAt(nowMs))
    }

    var isEditing by remember(transaction.id) { mutableStateOf(false) }
    var deleteConfirmOpen by remember(transaction.id) { mutableStateOf(false) }
    val dateLabel = remember(transaction.id, transaction.createdAtMillis, transaction.timestamp) {
        formatTxDateLabel(transaction)
    }
    val timeLabel = remember(transaction.id, transaction.createdAtMillis) {
        formatTxTimeLabel(transaction)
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
                .verticalScroll(rememberScrollState())
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            VynceModalHeader(
                title = if (isEditing) "Edit transaksi" else "Detail transaksi",
                onClose = onDismiss,
                closeTag = "tx_detail_close_button"
            )

            if (!isEditing) {
                TransactionStatementContent(
                    tx = transaction,
                    uiState = uiState,
                    sourceCard = sourceCard,
                    destCard = destCard,
                    dateLabel = dateLabel,
                    timeLabel = timeLabel,
                    canEdit = canEdit,
                    linkedCardFrozen = linkedCardFrozen,
                    remainingLabel = remainingLabel,
                    onStartEdit = { if (canEdit) isEditing = true },
                    onRequestDelete = { if (!linkedCardFrozen) deleteConfirmOpen = true }
                )
            } else {
                TransactionEditForm(
                    tx = transaction,
                    cards = cards,
                    customCategories = uiState.customCategories,
                    primaryCurrency = primaryCurrency,
                    lockedDateLabel = dateLabel,
                    lockedTimeLabel = timeLabel,
                    onCancel = { isEditing = false },
                    onSave = { kind, amountUsd, title, category, cardId, toCardId, customCategory ->
                        onUpdateTransaction(
                            transaction.id,
                            kind,
                            amountUsd,
                            title,
                            category,
                            cardId,
                            toCardId,
                            customCategory
                        )
                        isEditing = false
                    }
                )
            }
        }
    }

    if (deleteConfirmOpen) {
        AlertDialog(
            onDismissRequest = { deleteConfirmOpen = false },
            containerColor = VynceTheme.colors.surfaceContainerLowest,
            title = {
                Text(
                    text = "Hapus riwayat transaksi?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "Transaksi \"${transaction.title}\" akan dihapus dan saldo kartu/dompet terkait akan disesuaikan otomatis.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteConfirmOpen = false
                        onDeleteTransaction(transaction.id)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("tx_detail_delete_confirm_button")
                ) {
                    Text(
                        text = "Hapus",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteConfirmOpen = false },
                    modifier = Modifier.testTag("tx_detail_delete_cancel_button")
                ) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun TransactionStatementContent(
    tx: TransactionItem,
    uiState: VynceUiState,
    sourceCard: WalletCard?,
    destCard: WalletCard?,
    dateLabel: String,
    timeLabel: String,
    canEdit: Boolean,
    linkedCardFrozen: Boolean,
    remainingLabel: String,
    onStartEdit: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val isIncome = tx.kind == TransactionKind.INCOME
    val isTransfer = tx.kind == TransactionKind.TRANSFER

    val kindLabel = when (tx.kind) {
        TransactionKind.INCOME -> "Pemasukan"
        TransactionKind.EXPENSE -> "Pengeluaran"
        TransactionKind.TRANSFER -> "Transfer Saldo"
    }

    val nominalText = if (isTransfer) {
        uiState.formatMoney(tx.amount)
    } else {
        uiState.formatMoney(if (isIncome) tx.amount else -tx.amount, signed = true)
    }

    val nominalColor = when {
        isIncome -> VynceTheme.colors.success
        isTransfer -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }

    VynceSurfaceCard(
        containerColor = VynceTheme.colors.surfaceContainerLow,
        cornerRadius = 20
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = when {
                        isIncome -> MaterialTheme.colorScheme.secondaryContainer
                        isTransfer -> MaterialTheme.colorScheme.primaryContainer
                        else -> VynceTheme.colors.surfaceContainerLowest
                    },
                    border = if (!isIncome && !isTransfer) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    } else null
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon(tx.icon),
                            contentDescription = null,
                            tint = when {
                                isIncome -> MaterialTheme.colorScheme.onSecondaryContainer
                                isTransfer -> MaterialTheme.colorScheme.onPrimaryContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = kindLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                isIncome -> MaterialTheme.colorScheme.onSecondaryContainer
                                isTransfer -> MaterialTheme.colorScheme.onPrimaryContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = VynceTheme.colors.success.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("check_circle"),
                            contentDescription = null,
                            tint = VynceTheme.colors.success,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Berhasil",
                            style = MaterialTheme.typography.labelSmall,
                            color = VynceTheme.colors.success
                        )
                    }
                }
            }

            Text(
                text = nominalText,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = nominalColor,
                modifier = Modifier.testTag("tx_detail_amount")
            )

            Text(
                text = tx.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    VynceSurfaceCard(
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        cornerRadius = 20
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            StatementRow(
                label = "Hari & Tanggal",
                value = dateLabel,
                tag = "tx_detail_date"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            StatementRow(
                label = "Jam Transaksi",
                value = timeLabel,
                tag = "tx_detail_time"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            when (tx.kind) {
                TransactionKind.TRANSFER -> {
                    StatementRow(
                        label = "Sumber Dana",
                        value = formatCardSummary(sourceCard, fallback = "Dompet asal"),
                        tag = "tx_detail_source"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    StatementRow(
                        label = "Tujuan Dana",
                        value = formatCardSummary(destCard, fallback = "Dompet tujuan"),
                        tag = "tx_detail_destination"
                    )
                }
                TransactionKind.INCOME -> {
                    StatementRow(
                        label = "Tujuan Dana",
                        value = formatCardSummary(sourceCard, fallback = tx.subtitle),
                        tag = "tx_detail_destination"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    StatementRow(
                        label = "Kategori Pemasukan",
                        value = tx.effectiveCategoryName,
                        tag = "tx_detail_category"
                    )
                }
                TransactionKind.EXPENSE -> {
                    StatementRow(
                        label = "Sumber Dana",
                        value = formatCardSummary(sourceCard, fallback = tx.subtitle),
                        tag = "tx_detail_source"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    StatementRow(
                        label = "Kategori Pengeluaran",
                        value = tx.effectiveCategoryName,
                        tag = "tx_detail_category"
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            StatementRow(
                label = "Keterangan / Item",
                value = tx.title,
                tag = "tx_detail_note"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            StatementRow(
                label = "No. Referensi",
                value = tx.id.takeLast(12).uppercase(Locale.US),
                tag = "tx_detail_ref"
            )
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = VynceTheme.colors.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = vynceIcon(if (canEdit) "edit" else "lock"),
                contentDescription = null,
                tint = if (canEdit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = when {
                    linkedCardFrozen -> "Transaksi ini terhubung ke kartu yang dibekukan (Frozen). Edit dan hapus dikunci sampai kartu dibuka."
                    canEdit -> "Edit tersedia $remainingLabel lagi (batas 24 jam). Hari & tanggal terkunci."
                    else -> "Edit transaksi terkunci karena sudah melewati batas waktu 24 jam."
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (linkedCardFrozen) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (canEdit) {
            VyncePrimaryButton(
                text = "Edit transaksi",
                containerColor = VynceTheme.colors.accent,
                contentColor = VynceTheme.colors.onAccent,
                onClick = onStartEdit,
                modifier = Modifier
                    .weight(1.2f)
                    .testTag("tx_detail_edit_button")
            )
        }

        Surface(
            onClick = onRequestDelete,
            enabled = !linkedCardFrozen,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("tx_detail_delete_button"),
            shape = CircleShape,
            color = if (linkedCardFrozen) VynceTheme.colors.surfaceContainerHigh else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
            contentColor = if (linkedCardFrozen) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
            border = BorderStroke(
                1.dp,
                if (linkedCardFrozen) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
            )
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = vynceIcon(if (linkedCardFrozen) "lock" else "delete_outline"),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (linkedCardFrozen) "Terkunci (Frozen)" else "Hapus",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun StatementRow(
    label: String,
    value: String,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatCardSummary(card: WalletCard?, fallback: String): String {
    if (card == null) return fallback.ifBlank { "Akun terhapus" }
    return if (card.number.isNotBlank()) "${card.title} · ${card.number}" else card.title
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionEditForm(
    tx: TransactionItem,
    cards: List<WalletCard>,
    customCategories: List<CustomCategory>,
    primaryCurrency: CurrencyCode,
    lockedDateLabel: String,
    lockedTimeLabel: String,
    onCancel: () -> Unit,
    onSave: (
        kind: TransactionKind,
        amountUsd: Double,
        title: String,
        category: SpendingCategory,
        cardId: String,
        toCardId: String?,
        customCategory: String?
    ) -> Unit
) {
    var kind by remember(tx.id) { mutableStateOf(tx.kind) }
    var amountText by remember(tx.id, primaryCurrency) {
        mutableStateOf(formatAmountForInput(tx.amount, primaryCurrency))
    }
    var titleText by remember(tx.id) { mutableStateOf(tx.title) }
    var cardId by remember(tx.id) {
        mutableStateOf(cards.firstOrNull { it.id == tx.cardId }?.id ?: cards.first().id)
    }
    var toCardId by remember(tx.id) {
        mutableStateOf(
            tx.toCardId?.takeIf { id -> cards.any { it.id == id && it.id != cardId } }
                ?: cards.firstOrNull { it.id != cardId }?.id
                ?: ""
        )
    }
    var category by remember(tx.id) { mutableStateOf(tx.category) }
    var selectedCustomCategory by remember(tx.id) { mutableStateOf(tx.customCategory) }

    var sourceExpanded by remember { mutableStateOf(false) }
    var destExpanded by remember { mutableStateOf(false) }
    var catExpanded by remember { mutableStateOf(false) }

    val availableKinds = remember(cards.size) {
        if (cards.size >= 2) {
            listOf(
                TransactionKind.INCOME to "Income",
                TransactionKind.EXPENSE to "Expense",
                TransactionKind.TRANSFER to "Transfer"
            )
        } else {
            listOf(
                TransactionKind.INCOME to "Income",
                TransactionKind.EXPENSE to "Expense"
            )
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
    val selectedSourceCard = cards.firstOrNull { it.id == cardId } ?: cards.first()
    val selectedDestCard = cards.firstOrNull { it.id == toCardId && it.id != selectedSourceCard.id }
        ?: cards.firstOrNull { it.id != selectedSourceCard.id }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = VynceTheme.colors.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = vynceIcon("lock"),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Hari & Tanggal (Terkunci): $lockedDateLabel · $lockedTimeLabel",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        availableKinds.forEach { (optionKind, label) ->
            val selected = kind == optionKind
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .clickable {
                        kind = optionKind
                        if (optionKind != TransactionKind.TRANSFER) {
                            selectedCustomCategory = null
                            category = if (optionKind == TransactionKind.INCOME) {
                                SpendingCategory.SALARY_TRANSFERS
                            } else {
                                SpendingCategory.GROCERIES_DINING
                            }
                        } else if (toCardId.isBlank() || toCardId == cardId) {
                            toCardId = cards.firstOrNull { it.id != cardId }?.id.orEmpty()
                        }
                    }
                    .testTag("tx_edit_kind_${optionKind.value}"),
                shape = CircleShape,
                color = if (selected) VynceTheme.colors.accent else VynceTheme.colors.surfaceContainerLow,
                border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) VynceTheme.colors.onAccent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    OutlinedTextField(
        value = amountText,
        onValueChange = { amountText = it },
        label = { Text("Nominal (${primaryCurrency.name})") },
        singleLine = true,
        textStyle = MonoTextStyle,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tx_edit_amount_input")
    )

    OutlinedTextField(
        value = titleText,
        onValueChange = { titleText = it },
        label = { Text("Keterangan / Item") },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tx_edit_title_input")
    )

    ExposedDropdownMenuBox(
        expanded = sourceExpanded,
        onExpandedChange = { sourceExpanded = it },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selectedSourceCard.title,
            onValueChange = {},
            readOnly = true,
            label = { Text(if (kind == TransactionKind.INCOME) "Tujuan Dana (Dompet/Kartu)" else "Sumber Dana (Dompet/Kartu)") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sourceExpanded) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
                .testTag("tx_edit_source_select")
        )
        ExposedDropdownMenu(
            expanded = sourceExpanded,
            onDismissRequest = { sourceExpanded = false }
        ) {
            cards.forEach { card ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (card.frozen) "${card.title} (Frozen)" else card.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    enabled = !card.frozen,
                    onClick = {
                        cardId = card.id
                        if (toCardId == card.id) {
                            toCardId = cards.firstOrNull { it.id != card.id && !it.frozen }?.id
                                ?: cards.firstOrNull { it.id != card.id }?.id.orEmpty()
                        }
                        sourceExpanded = false
                    }
                )
            }
        }
    }

    if (kind == TransactionKind.TRANSFER) {
        ExposedDropdownMenuBox(
            expanded = destExpanded,
            onExpandedChange = { destExpanded = it },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = selectedDestCard?.title.orEmpty(),
                onValueChange = {},
                readOnly = true,
                label = { Text("Tujuan Dana (Dompet/Kartu)") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = destExpanded) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("tx_edit_dest_select")
            )
            ExposedDropdownMenu(
                expanded = destExpanded,
                onDismissRequest = { destExpanded = false }
            ) {
                cards.filter { it.id != selectedSourceCard.id }.forEach { card ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (card.frozen) "${card.title} (Frozen)" else card.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        enabled = !card.frozen,
                        onClick = {
                            toCardId = card.id
                            destExpanded = false
                        }
                    )
                }
            }
        }
    } else {
        val activeCategoryLabel = selectedCustomCategory ?: category.displayName
        ExposedDropdownMenuBox(
            expanded = catExpanded,
            onExpandedChange = { catExpanded = it },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = activeCategoryLabel,
                onValueChange = {},
                readOnly = true,
                label = { Text("Kategori") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .testTag("tx_edit_category_select")
            )
            ExposedDropdownMenu(
                expanded = catExpanded,
                onDismissRequest = { catExpanded = false }
            ) {
                availableCategories.forEach { cat ->
                    DropdownMenuItem(
                        text = { Text(cat.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        onClick = {
                            category = cat
                            selectedCustomCategory = null
                            catExpanded = false
                        }
                    )
                }
                if (matchingCustomCategories.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    matchingCustomCategories.forEach { custom ->
                        DropdownMenuItem(
                            text = { Text(custom.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            onClick = {
                                selectedCustomCategory = custom.name
                                catExpanded = false
                            }
                        )
                    }
                }
            }
        }
    }

    val parsedAmount = remember(amountText, primaryCurrency) {
        parseMoneyInput(amountText, primaryCurrency)
    }
    val selectedFrozen = selectedSourceCard.frozen || (kind == TransactionKind.TRANSFER && selectedDestCard?.frozen == true)
    val validDestination = kind != TransactionKind.TRANSFER || (selectedDestCard != null && selectedDestCard.id != selectedSourceCard.id)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            onClick = onCancel,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("tx_edit_cancel_button"),
            shape = CircleShape,
            color = VynceTheme.colors.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "Batal",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        VyncePrimaryButton(
            text = if (selectedFrozen) "Kartu Frozen" else "Simpan perubahan",
            containerColor = VynceTheme.colors.accent,
            contentColor = VynceTheme.colors.onAccent,
            enabled = !selectedFrozen && parsedAmount != null && parsedAmount > 0.0 && validDestination,
            onClick = {
                val amountNum = parsedAmount ?: return@VyncePrimaryButton
                val amountUsd = primaryCurrency.toUsdBase(amountNum)
                onSave(
                    kind,
                    amountUsd,
                    titleText.trim().ifEmpty { tx.title },
                    category,
                    selectedSourceCard.id,
                    if (kind == TransactionKind.TRANSFER) selectedDestCard?.id else null,
                    if (kind == TransactionKind.TRANSFER) null else selectedCustomCategory
                )
            },
            modifier = Modifier
                .weight(1.3f)
                .testTag("tx_edit_save_button")
        )
    }
}
