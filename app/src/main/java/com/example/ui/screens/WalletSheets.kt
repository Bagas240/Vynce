package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BankCardPreset
import com.example.data.CardArtworkStore
import com.example.data.rememberCardArtwork
import com.example.model.AllocationGroup
import com.example.model.CardColorKey
import com.example.model.CurrencyCode
import com.example.model.TransactionKind
import com.example.model.WalletCard
import com.example.model.WalletItemType
import com.example.model.parseMoneyInput
import com.example.ui.VynceUiState
import com.example.ui.components.CardPhotoCropModal
import com.example.ui.components.VynceModalHeader
import com.example.ui.components.VyncePrimaryButton
import com.example.ui.components.VynceSurfaceCard
import com.example.ui.components.iosPressScale
import com.example.ui.components.vynceIcon
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.VynceTheme
import com.example.ui.theme.containerAndContentColors
import com.example.ui.theme.contrastForegroundFor
import com.example.ui.theme.parseHexColorOrNull
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.round

private val WALLET_KIND_ROWS = listOf(
    listOf("card" to "Bank / E-Wallet", "emoney" to "E-Money", "cash" to "Cash"),
    listOf("asset" to "Stocks / ETF", "crypto" to "Crypto")
)

private val EXTENDED_HEX_SWATCHES = listOf(
    "#0E9F6E" to "Emerald",
    "#E05638" to "Coral",
    "#7C3AED" to "Violet",
    "#182230" to "Midnight",
    "#D9468F" to "Rose",
    "#C98A1A" to "Gold"
)

private val WALLET_CURRENCY_OPTIONS = listOf(
    CurrencyCode.IDR to "Rupiah (IDR)",
    CurrencyCode.USD to "Dollar (USD)"
)

@Composable
internal fun SelectedCardDetailsCard(
    card: WalletCard,
    inflowUSD: Double,
    outflowUSD: Double,
    uiState: VynceUiState,
    onOpenQuickAdd: (TransactionKind, String) -> Unit,
    onToggleFreeze: (String) -> Unit,
    onOpenActivity: () -> Unit,
    onOpenNfcScan: () -> Unit
) {

    val displayBalance = if (card.currency == "EUR") {
        uiState.formatMoney(card.balance, currencyOverride = "EUR")
    } else {
        uiState.formatMoney(card.balance)
    }

    VynceSurfaceCard(
        containerColor = VynceTheme.colors.surfaceContainerLowest,
        cornerRadius = 20
    ) {
        Column(
            modifier = Modifier
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FRONT CARD · ${card.category.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = card.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = displayBalance,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = VynceTheme.colors.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Inflow",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = uiState.formatMoney(inflowUSD, signed = true),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = VynceTheme.colors.success,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = VynceTheme.colors.surfaceContainerLow
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Outflow",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = uiState.formatMoney(-outflowUSD, signed = true),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = card.frozen,
                enter = fadeIn(tween(240)) + expandVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut(tween(180)) + shrinkVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium))
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF0EA5E9).copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wallet_card_frozen_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("lock"),
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Kartu dibekukan (Frozen) — seluruh transaksi masuk/keluar, transfer, auto-pay, dan langganan diblokir.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val addIncInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onOpenQuickAdd(TransactionKind.INCOME, card.id) },
                    enabled = !card.frozen,
                    interactionSource = addIncInteraction,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .iosPressScale(addIncInteraction, 0.95f)
                        .testTag("wallet_card_add_income"),
                    shape = CircleShape,
                    color = if (card.frozen) VynceTheme.colors.surfaceContainerHigh else VynceTheme.colors.accent,
                    contentColor = if (card.frozen) MaterialTheme.colorScheme.onSurfaceVariant else VynceTheme.colors.onAccent
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon(if (card.frozen) "lock" else "arrow_downward"),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Add income",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                val addExpInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onOpenQuickAdd(TransactionKind.EXPENSE, card.id) },
                    enabled = !card.frozen,
                    interactionSource = addExpInteraction,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .iosPressScale(addExpInteraction, 0.95f)
                        .testTag("wallet_card_add_expense"),
                    shape = CircleShape,
                    color = if (card.frozen) VynceTheme.colors.surfaceContainerHigh else MaterialTheme.colorScheme.primaryContainer,
                    contentColor = if (card.frozen) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon(if (card.frozen) "lock" else "arrow_upward"),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Add expense",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onOpenActivity,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("wallet_details_activity_button"),
                    shape = CircleShape,
                    color = VynceTheme.colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("arrow_outward"),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Card activity",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                val freezeBtnBg by animateColorAsState(
                    targetValue = if (card.frozen) VynceTheme.colors.accent else VynceTheme.colors.surfaceContainerLow,
                    animationSpec = tween(260),
                    label = "freeze_btn_bg"
                )
                val freezeBtnFg by animateColorAsState(
                    targetValue = if (card.frozen) VynceTheme.colors.onAccent else MaterialTheme.colorScheme.onSurface,
                    animationSpec = tween(260),
                    label = "freeze_btn_fg"
                )
                val freezeInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onToggleFreeze(card.id) },
                    interactionSource = freezeInteraction,
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .iosPressScale(freezeInteraction, 0.95f)
                        .testTag("wallet_freeze_button"),
                    shape = CircleShape,
                    color = freezeBtnBg,
                    contentColor = freezeBtnFg,
                    border = if (card.frozen) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("lock"),
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (card.frozen) "Unfreeze card" else "Freeze card",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            val isEmoneyCard = card.icon == "contactless" || card.category.contains("E-Money", ignoreCase = true)
            if (isEmoneyCard) {
                Surface(
                    onClick = onOpenNfcScan,
                    enabled = !card.frozen,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("wallet_emoney_tap_nfc_button"),
                    shape = CircleShape,
                    color = if (card.frozen) VynceTheme.colors.surfaceContainerHigh else MaterialTheme.colorScheme.primaryContainer,
                    contentColor = if (card.frozen) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon(if (card.frozen) "lock" else "contactless"),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (card.frozen) "NFC E-Money dikunci (Frozen)" else "Tap kartu E-Money via NFC",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CardActivitySheet(
    card: WalletCard,
    summary: CardFlowSummary,
    uiState: VynceUiState,
    onDismiss: () -> Unit,
    onSelectTransaction: (com.example.model.TransactionItem) -> Unit,
    onAddIncome: () -> Unit,
    onAddExpense: () -> Unit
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            VynceModalHeader(
                title = "${card.title} activity",
                onClose = onDismiss,
                closeTag = "card_activity_close"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = VynceTheme.colors.surfaceContainerLow
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Total inflow",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = uiState.formatMoney(summary.inflow, signed = true),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = VynceTheme.colors.success
                        )
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = VynceTheme.colors.surfaceContainerLow
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Total outflow",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = uiState.formatMoney(-summary.outflow, signed = true),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (summary.transactions.isEmpty()) {
                VynceSurfaceCard(
                    containerColor = VynceTheme.colors.surfaceContainerLow,
                    cornerRadius = 16
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No transactions recorded for ${card.title} yet.",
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
                            .height(min(260, summary.transactions.size * 68).dp)
                    ) {
                        itemsIndexed(summary.transactions, key = { _, tx -> tx.id }) { index, tx ->
                            val isPositive = tx.kind == TransactionKind.INCOME ||
                                (tx.kind == TransactionKind.TRANSFER && tx.toCardId == card.id)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectTransaction(tx) }
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isPositive) MaterialTheme.colorScheme.secondaryContainer
                                            else VynceTheme.colors.surfaceContainerLow
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = vynceIcon(tx.icon),
                                        contentDescription = null,
                                        tint = if (isPositive) MaterialTheme.colorScheme.onSecondaryContainer
                                        else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = tx.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = uiState.formatMoney(if (isPositive) tx.amount else -tx.amount, signed = true),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isPositive) VynceTheme.colors.success
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (index < summary.transactions.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }

            if (card.frozen) {
                Text(
                    text = "Kartu dibekukan (Frozen) — tambah transaksi baru dikunci.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VyncePrimaryButton(
                    text = "Add income",
                    enabled = !card.frozen,
                    containerColor = VynceTheme.colors.accent,
                    contentColor = VynceTheme.colors.onAccent,
                    onClick = onAddIncome,
                    modifier = Modifier.weight(1f)
                )
                VyncePrimaryButton(
                    text = "Add expense",
                    enabled = !card.frozen,
                    onClick = onAddExpense,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private fun deriveAssetKind(card: WalletCard): String = when {
    card.category.contains("E-Money", ignoreCase = true) || card.icon == "contactless" -> "emoney"
    card.category.equals("Cash", ignoreCase = true) || card.icon == "payments" -> "cash"
    card.type == WalletItemType.ASSET && card.allocationGroup == AllocationGroup.CRYPTO -> "crypto"
    card.type == WalletItemType.ASSET -> "asset"
    else -> "card"
}

private fun formatEditableAmount(amount: Double, currency: CurrencyCode): String {
    if (!amount.isFinite()) return ""
    return if (currency == CurrencyCode.IDR) {
        val rounded = round(amount)
        if (abs(amount - rounded) < 0.01) {
            String.format(Locale.US, "%.0f", rounded)
        } else {
            String.format(Locale.US, "%.2f", amount)
        }
    } else {
        String.format(Locale.US, "%.2f", amount)
    }
}

@Composable
internal fun AddWalletCardSheet(
    primaryCurrency: CurrencyCode,
    onSelectPrimaryCurrency: (CurrencyCode) -> Unit,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit,
    onCreate: (WalletItemType, String, String, Double, String, CardColorKey, String, AllocationGroup, String, String, String) -> Unit
) {
    WalletCardEditorSheet(
        initialCard = null,
        primaryCurrency = primaryCurrency,
        onSelectPrimaryCurrency = onSelectPrimaryCurrency,
        onShowToast = onShowToast,
        onDismiss = onDismiss,
        onSave = onCreate,
        onDelete = null
    )
}

@Composable
internal fun EditWalletCardSheet(
    card: WalletCard,
    primaryCurrency: CurrencyCode,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (WalletItemType, String, String, Double, String, CardColorKey, String, AllocationGroup, String, String, String) -> Unit,
    onDelete: () -> Unit
) {
    WalletCardEditorSheet(
        initialCard = card,
        primaryCurrency = primaryCurrency,
        onSelectPrimaryCurrency = null,
        onShowToast = onShowToast,
        onDismiss = onDismiss,
        onSave = onSave,
        onDelete = onDelete
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun WalletCardEditorSheet(
    initialCard: WalletCard?,
    primaryCurrency: CurrencyCode,
    onSelectPrimaryCurrency: ((CurrencyCode) -> Unit)?,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (WalletItemType, String, String, Double, String, CardColorKey, String, AllocationGroup, String, String, String) -> Unit,
    onDelete: (() -> Unit)?
) {
    val isEdit = initialCard != null
    val tagPrefix = if (isEdit) "edit_wallet" else "add_wallet"
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val defaultDisplayCurrency = remember(initialCard?.id, initialCard?.currency, primaryCurrency) {
        when {
            initialCard?.currency == "EUR" -> CurrencyCode.EUR
            primaryCurrency == CurrencyCode.USD -> CurrencyCode.USD
            primaryCurrency == CurrencyCode.GBP -> CurrencyCode.GBP
            else -> CurrencyCode.IDR
        }
    }
    val currencyOptions = remember(defaultDisplayCurrency) {
        if (defaultDisplayCurrency in listOf(CurrencyCode.IDR, CurrencyCode.USD)) {
            WALLET_CURRENCY_OPTIONS
        } else {
            WALLET_CURRENCY_OPTIONS + (defaultDisplayCurrency to defaultDisplayCurrency.label)
        }
    }

    var assetKind by remember(initialCard?.id) {
        mutableStateOf(initialCard?.let(::deriveAssetKind) ?: "card")
    }
    var nameText by remember(initialCard?.id) {
        mutableStateOf(initialCard?.title.orEmpty())
    }
    var numberText by remember(initialCard?.id) {
        mutableStateOf(initialCard?.number.orEmpty())
    }
    var inputCurrency by remember(initialCard?.id, defaultDisplayCurrency) {
        mutableStateOf(defaultDisplayCurrency)
    }
    var valueText by remember(initialCard?.id, defaultDisplayCurrency) {
        val initialText = if (initialCard != null) {
            val displayAmount = if (initialCard.currency == "EUR") {
                initialCard.balance
            } else {
                defaultDisplayCurrency.fromUsdBase(initialCard.balance)
            }
            formatEditableAmount(displayAmount, defaultDisplayCurrency)
        } else {
            ""
        }
        mutableStateOf(initialText)
    }
    var selectedColor by remember(initialCard?.id) {
        mutableStateOf(initialCard?.color ?: CardColorKey.CARD_MINT)
    }
    var selectedCustomHex by remember(initialCard?.id) {
        mutableStateOf(initialCard?.customColorHex.orEmpty())
    }
    val initialCustomColor = remember(initialCard?.id, initialCard?.customColorHex) {
        parseHexColorOrNull(initialCard?.customColorHex.orEmpty())
    }
    val initialHsv = remember(initialCustomColor) {
        if (initialCustomColor != null) {
            FloatArray(3).also { android.graphics.Color.colorToHSV(initialCustomColor.toArgb(), it) }
        } else {
            floatArrayOf(206f, 0.84f, 0.92f)
        }
    }
    var customPickerExpanded by remember(initialCard?.id) {
        mutableStateOf(
            initialCard != null &&
                initialCard.customColorHex.isNotBlank() &&
                EXTENDED_HEX_SWATCHES.none { it.first.equals(initialCard.customColorHex, ignoreCase = true) }
        )
    }
    var customHue by remember(initialCard?.id) { mutableFloatStateOf(initialHsv[0]) }
    var customSat by remember(initialCard?.id) { mutableFloatStateOf(initialHsv[1]) }
    var customVal by remember(initialCard?.id) { mutableFloatStateOf(initialHsv[2].coerceAtLeast(0.16f)) }
    var customHexInput by remember(initialCard?.id) {
        mutableStateOf(initialCard?.customColorHex?.takeIf { it.isNotBlank() } ?: "#1597FF")
    }
    var customImagePath by remember(initialCard?.id) {
        mutableStateOf(initialCard?.customImagePath.orEmpty())
    }
    var newlySavedTempPaths by remember(initialCard?.id) {
        mutableStateOf<List<String>>(emptyList())
    }
    var didSubmit by remember(initialCard?.id) { mutableStateOf(false) }
    var isProcessingPhoto by remember(initialCard?.id) { mutableStateOf(false) }
    var fetchingBankId by remember(initialCard?.id) { mutableStateOf<String?>(null) }
    var urlDialogOpen by remember(initialCard?.id) { mutableStateOf(false) }
    var urlInput by remember(initialCard?.id) { mutableStateOf("") }
    var pendingCropBitmap by remember(initialCard?.id) { mutableStateOf<Bitmap?>(null) }
    var deleteConfirmOpen by remember(initialCard?.id) { mutableStateOf(false) }

    DisposableEffect(initialCard?.id) {
        onDispose {
            newlySavedTempPaths.forEach { tempPath ->
                if (!didSubmit || tempPath != customImagePath) {
                    CardArtworkStore.deletePath(tempPath)
                }
            }
            val lingering = pendingCropBitmap
            pendingCropBitmap = null
            if (lingering != null && !lingering.isRecycled) {
                lingering.recycle()
            }
        }
    }

    fun updateHexFromHsv(h: Float, s: Float, v: Float) {
        val colorInt = android.graphics.Color.HSVToColor(floatArrayOf(h, s, v))
        val hex = String.format("#%06X", 0xFFFFFF and colorInt)
        customHexInput = hex
        selectedCustomHex = hex
    }

    val cardPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingPhoto = true
                val decoded = CardArtworkStore.decodePreviewFromUri(context, uri)
                isProcessingPhoto = false
                if (decoded != null) {
                    val prev = pendingCropBitmap
                    pendingCropBitmap = decoded
                    if (prev != null && prev !== decoded && !prev.isRecycled) {
                        prev.recycle()
                    }
                } else {
                    onShowToast("Foto kartu gagal dimuat. Coba pilih gambar lain.")
                }
            }
        }
    }
    val previewBitmap = rememberCardArtwork(customImagePath)

    CardPhotoCropModal(
        sourceBitmap = pendingCropBitmap,
        isSaving = isProcessingPhoto,
        onCancel = {
            val toRecycle = pendingCropBitmap
            pendingCropBitmap = null
            if (toRecycle != null && !toRecycle.isRecycled) {
                toRecycle.recycle()
            }
        },
        onConfirmCrop = { zoom, panX, panY, vw, vh ->
            val targetBitmap = pendingCropBitmap ?: return@CardPhotoCropModal
            scope.launch {
                isProcessingPhoto = true
                val savedPath = CardArtworkStore.saveCroppedBitmap(
                    context = context,
                    source = targetBitmap,
                    zoom = zoom,
                    panX = panX,
                    panY = panY,
                    viewportWidthPx = vw,
                    viewportHeightPx = vh
                )
                isProcessingPhoto = false
                pendingCropBitmap = null
                if (!targetBitmap.isRecycled) {
                    targetBitmap.recycle()
                }
                if (!savedPath.isNullOrBlank()) {
                    if (customImagePath in newlySavedTempPaths && customImagePath != savedPath) {
                        CardArtworkStore.deletePath(customImagePath)
                        newlySavedTempPaths = newlySavedTempPaths - customImagePath
                    }
                    customImagePath = savedPath
                    newlySavedTempPaths = newlySavedTempPaths + savedPath
                } else {
                    onShowToast("Foto kartu gagal disimpan. Coba pilih gambar lain.")
                }
            }
        }
    )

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            VynceModalHeader(
                title = if (isEdit) "Edit card or wallet" else "Add card or wallet",
                onClose = onDismiss,
                closeTag = "${tagPrefix}_close"
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Wallet / card category",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WALLET_KIND_ROWS.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { (id, label) ->
                                val active = assetKind == id
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .clickable { assetKind = id }
                                        .testTag("${tagPrefix}_kind_$id"),
                                    shape = CircleShape,
                                    color = if (active) MaterialTheme.colorScheme.primaryContainer
                                    else VynceTheme.colors.surfaceContainerLow,
                                    border = if (active) null
                                    else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = nameText,
                onValueChange = { nameText = it },
                label = { Text("Name or institution") },
                placeholder = {
                    Text(
                        when (assetKind) {
                            "emoney" -> "e.g. Mandiri e-Money / BCA Flazz"
                            "cash" -> "e.g. Cash Wallet, Petty Cash"
                            "asset" -> "e.g. Bibit / Fidelity"
                            "crypto" -> "e.g. Bitcoin Wallet"
                            else -> "e.g. BCA, Mandiri, GoPay"
                        }
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${tagPrefix}_name_input")
            )

            OutlinedTextField(
                value = numberText,
                onValueChange = { numberText = it },
                label = { Text("Card number or note (optional)") },
                placeholder = {
                    Text(
                        when (assetKind) {
                            "cash" -> "e.g. Dompet Harian"
                            "asset" -> "e.g. RDN / Ticker"
                            "crypto" -> "e.g. Cold Wallet"
                            else -> "e.g. •••• 4242"
                        }
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${tagPrefix}_number_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Balance currency",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    currencyOptions.forEach { (code, label) ->
                        val active = inputCurrency == code
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable {
                                    if (inputCurrency != code) {
                                        val parsedCurrent = parseMoneyInput(valueText, inputCurrency)
                                        if (parsedCurrent != null && valueText.isNotBlank()) {
                                            val converted = code.fromUsdBase(inputCurrency.toUsdBase(parsedCurrent))
                                            valueText = formatEditableAmount(converted, code)
                                        }
                                        inputCurrency = code
                                        onSelectPrimaryCurrency?.invoke(code)
                                    }
                                }
                                .testTag("${tagPrefix}_currency_${code.name.lowercase()}"),
                            shape = CircleShape,
                            color = if (active) VynceTheme.colors.accent
                            else VynceTheme.colors.surfaceContainerLow,
                            border = if (active) null
                            else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) VynceTheme.colors.onAccent
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            val parsedBalance = remember(valueText, inputCurrency) {
                parseMoneyInput(valueText, inputCurrency)
            }
            val isNegativeBalance = valueText.trimStart().startsWith("-")
            OutlinedTextField(
                value = valueText,
                onValueChange = { valueText = it },
                label = { Text("Balance (${inputCurrency.name})") },
                placeholder = { Text(if (inputCurrency == CurrencyCode.IDR) "500.000 atau -150.000" else "250.00 or -50.00") },
                singleLine = true,
                textStyle = MonoTextStyle,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                trailingIcon = {
                    Surface(
                        onClick = {
                            val trimmed = valueText.trimStart()
                            valueText = if (trimmed.startsWith("-")) {
                                trimmed.drop(1)
                            } else {
                                "-$trimmed"
                            }
                        },
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .testTag("${tagPrefix}_balance_sign_toggle"),
                        shape = CircleShape,
                        color = if (isNegativeBalance) MaterialTheme.colorScheme.errorContainer
                        else VynceTheme.colors.surfaceContainerHigh,
                        contentColor = if (isNegativeBalance) MaterialTheme.colorScheme.onErrorContainer
                        else MaterialTheme.colorScheme.onSurface
                    ) {
                        Text(
                            text = if (isNegativeBalance) "−" else "+/−",
                            style = MonoTextStyle.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                },
                supportingText = if (parsedBalance != null && parsedBalance < 0.0) {
                    {
                        Text(
                            text = "Saldo minus aktif (overdraft / tagihan berjalan)",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else null,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${tagPrefix}_value_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Card color",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        onClick = {
                            customPickerExpanded = !customPickerExpanded
                            if (customPickerExpanded && selectedCustomHex.isBlank()) {
                                updateHexFromHsv(customHue, customSat, customVal)
                            }
                        },
                        modifier = Modifier.testTag("${tagPrefix}_custom_color_toggle"),
                        shape = CircleShape,
                        color = if (customPickerExpanded || (selectedCustomHex.isNotBlank() && EXTENDED_HEX_SWATCHES.none { it.first.equals(selectedCustomHex, ignoreCase = true) }))
                            MaterialTheme.colorScheme.primaryContainer
                        else VynceTheme.colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = vynceIcon("palette"),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Custom color",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WALLET_SWATCHES.forEach { (colorKey, label) ->
                        val (bg, _) = colorKey.containerAndContentColors()
                        val selected = selectedCustomHex.isBlank() && selectedColor == colorKey
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(bg)
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape
                                )
                                .clickable {
                                    selectedColor = colorKey
                                    selectedCustomHex = ""
                                }
                                .testTag("${tagPrefix}_color_${label.lowercase()}")
                        )
                    }
                    EXTENDED_HEX_SWATCHES.forEach { (hex, label) ->
                        val bg = parseHexColorOrNull(hex) ?: Color(0xFF1597FF)
                        val selected = selectedCustomHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(bg)
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape
                                )
                                .clickable {
                                    selectedCustomHex = hex
                                    customHexInput = hex
                                    val hsv = FloatArray(3)
                                    android.graphics.Color.colorToHSV(bg.toArgb(), hsv)
                                    customHue = hsv[0]
                                    customSat = hsv[1]
                                    customVal = hsv[2]
                                }
                                .testTag("${tagPrefix}_hex_${label.lowercase()}")
                        )
                    }
                }

                if (customPickerExpanded) {
                    val previewBg = parseHexColorOrNull(selectedCustomHex)
                        ?: Color(android.graphics.Color.HSVToColor(floatArrayOf(customHue, customSat, customVal)))
                    val previewFg = contrastForegroundFor(previewBg)
                    VynceSurfaceCard(
                        containerColor = VynceTheme.colors.surfaceContainerLow,
                        cornerRadius = 16
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = previewBg,
                                contentColor = previewFg
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = nameText.ifBlank { "Preview Card" },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = previewFg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = customHexInput.uppercase(),
                                        style = MonoTextStyle,
                                        color = previewFg
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Hue (${customHue.toInt()}°)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    Color.Red,
                                                    Color.Yellow,
                                                    Color.Green,
                                                    Color.Cyan,
                                                    Color.Blue,
                                                    Color.Magenta,
                                                    Color.Red
                                                )
                                            )
                                        )
                                )
                                Slider(
                                    value = customHue,
                                    onValueChange = {
                                        customHue = it
                                        updateHexFromHsv(customHue, customSat, customVal)
                                    },
                                    valueRange = 0f..360f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = previewBg,
                                        activeTrackColor = previewBg
                                    )
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Saturation (${(customSat * 100).toInt()}%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Slider(
                                        value = customSat,
                                        onValueChange = {
                                            customSat = it
                                            updateHexFromHsv(customHue, customSat, customVal)
                                        },
                                        valueRange = 0f..1f
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Brightness (${(customVal * 100).toInt()}%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Slider(
                                        value = customVal,
                                        onValueChange = {
                                            customVal = it
                                            updateHexFromHsv(customHue, customSat, customVal)
                                        },
                                        valueRange = 0.16f..1f
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = customHexInput,
                                onValueChange = { raw ->
                                    val cleaned = raw.uppercase().take(7)
                                    customHexInput = cleaned
                                    val parsed = parseHexColorOrNull(cleaned)
                                    if (parsed != null) {
                                        selectedCustomHex = if (cleaned.startsWith("#")) cleaned else "#$cleaned"
                                        val hsv = FloatArray(3)
                                        android.graphics.Color.colorToHSV(parsed.toArgb(), hsv)
                                        customHue = hsv[0]
                                        customSat = hsv[1]
                                        customVal = hsv[2].coerceAtLeast(0.16f)
                                    }
                                },
                                label = { Text("Hex color (#RRGGBB)") },
                                singleLine = true,
                                textStyle = MonoTextStyle,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("${tagPrefix}_hex_input")
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ambil desain kartu bank (Internet)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(BankCardPreset.entries, key = { it.id }) { preset ->
                        val isFetchingThis = fetchingBankId == preset.id
                        val bgChip = Color(preset.bgStartHex)
                        Surface(
                            onClick = {
                                if (!isProcessingPhoto && fetchingBankId == null) {
                                    scope.launch {
                                        fetchingBankId = preset.id
                                        isProcessingPhoto = true
                                        val result = CardArtworkStore.fetchOrRenderBankCardPreset(context, preset)
                                        isProcessingPhoto = false
                                        fetchingBankId = null
                                        if (result != null) {
                                            if (customImagePath in newlySavedTempPaths && customImagePath != result.path) {
                                                CardArtworkStore.deletePath(customImagePath)
                                                newlySavedTempPaths = newlySavedTempPaths - customImagePath
                                            }
                                            customImagePath = result.path
                                            newlySavedTempPaths = newlySavedTempPaths + result.path
                                            selectedColor = preset.colorKey
                                            selectedCustomHex = preset.customColorHex
                                            if (nameText.isBlank()) {
                                                nameText = preset.defaultCardTitle
                                            }
                                            onShowToast(
                                                if (result.fromInternet) {
                                                    "Kartu ${preset.displayName} berhasil diambil dari internet."
                                                } else {
                                                    "Offline — kartu ${preset.displayName} memakai desain bawaan."
                                                }
                                            )
                                        } else {
                                            onShowToast("Gagal memuat kartu ${preset.displayName}.")
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.testTag("${tagPrefix}_bank_preset_${preset.id}"),
                            shape = RoundedCornerShape(14.dp),
                            color = bgChip.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, bgChip.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isFetchingThis) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = bgChip
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(bgChip)
                                    )
                                }
                                Text(
                                    text = preset.displayName,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Foto desain kartu kustom (galeri / URL)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (previewBitmap != null) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = "Preview foto kartu",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 66.dp, height = 42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                        )
                    }
                    Surface(
                        onClick = {
                            if (!isProcessingPhoto) {
                                cardPhotoLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("${tagPrefix}_photo_button"),
                        shape = CircleShape,
                        color = VynceTheme.colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = vynceIcon("image"),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = when {
                                    isProcessingPhoto && fetchingBankId == null -> "Menyesuaikan..."
                                    previewBitmap != null -> "Galeri"
                                    else -> "Pilih galeri"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            if (!isProcessingPhoto) {
                                urlDialogOpen = true
                            }
                        },
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("${tagPrefix}_photo_url_button"),
                        shape = CircleShape,
                        color = VynceTheme.colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = vynceIcon("language"),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = "URL",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    if (customImagePath.isNotBlank()) {
                        Surface(
                            onClick = {
                                if (customImagePath in newlySavedTempPaths) {
                                    CardArtworkStore.deletePath(customImagePath)
                                    newlySavedTempPaths = newlySavedTempPaths - customImagePath
                                }
                                customImagePath = ""
                            },
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("${tagPrefix}_photo_remove_button"),
                            shape = CircleShape,
                            color = VynceTheme.colors.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = vynceIcon("delete_outline"),
                                    contentDescription = "Hapus foto",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            VyncePrimaryButton(
                text = if (isEdit) "Save changes" else "Add to wallet stack",
                containerColor = VynceTheme.colors.accent,
                contentColor = VynceTheme.colors.onAccent,
                enabled = nameText.isNotBlank() && parsedBalance != null && parsedBalance.isFinite() && !isProcessingPhoto,
                onClick = {
                    val valNum = parsedBalance ?: return@VyncePrimaryButton
                    val storedBalance = if (inputCurrency == CurrencyCode.EUR) {
                        valNum
                    } else {
                        inputCurrency.toUsdBase(valNum)
                    }
                    val isCard = assetKind == "card" || assetKind == "emoney" || assetKind == "cash"
                    val type = if (isCard) WalletItemType.CARD else WalletItemType.ASSET
                    val category = when (assetKind) {
                        "emoney" -> "E-Money"
                        "cash" -> "Cash"
                        "card" -> "Bank Card"
                        "crypto" -> "Digital Asset"
                        else -> "Equities / ETF"
                    }
                    val icon = when (assetKind) {
                        "emoney" -> "contactless"
                        "cash" -> "payments"
                        "card" -> "credit_card"
                        "crypto" -> "token"
                        else -> "show_chart"
                    }
                    val group = when (assetKind) {
                        "card", "emoney", "cash" -> AllocationGroup.CASH
                        "crypto" -> AllocationGroup.CRYPTO
                        else -> AllocationGroup.STOCKS
                    }
                    didSubmit = true
                    onSave(
                        type,
                        category,
                        nameText.trim(),
                        storedBalance,
                        numberText.trim(),
                        selectedColor,
                        icon,
                        group,
                        inputCurrency.name,
                        customImagePath,
                        selectedCustomHex
                    )
                },
                modifier = Modifier.testTag("${tagPrefix}_submit_button")
            )

            if (isEdit && onDelete != null) {
                Surface(
                    onClick = { deleteConfirmOpen = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("edit_wallet_delete_button"),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    contentColor = MaterialTheme.colorScheme.error,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("delete_outline"),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Hapus kartu",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }

    if (urlDialogOpen) {
        AlertDialog(
            onDismissRequest = { urlDialogOpen = false },
            containerColor = VynceTheme.colors.surfaceContainerLowest,
            title = {
                Text(
                    text = "Ambil Foto Kartu dari URL",
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("URL gambar HTTPS") },
                    placeholder = { Text("https://...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${tagPrefix}_photo_url_input")
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isProcessingPhoto && CardArtworkStore.isSafeHttpsImageUrl(urlInput),
                    onClick = {
                        val targetUrl = urlInput.trim()
                        urlDialogOpen = false
                        scope.launch {
                            isProcessingPhoto = true
                            val decoded = CardArtworkStore.decodePreviewFromUrl(context, targetUrl)
                            isProcessingPhoto = false
                            if (decoded != null) {
                                val prev = pendingCropBitmap
                                pendingCropBitmap = decoded
                                if (prev != null && prev !== decoded && !prev.isRecycled) {
                                    prev.recycle()
                                }
                            } else {
                                onShowToast("Gagal mengunduh gambar dari URL. Periksa koneksi internet atau link gambar.")
                            }
                        }
                    },
                    modifier = Modifier.testTag("${tagPrefix}_photo_url_confirm")
                ) {
                    Text("Ambil")
                }
            },
            dismissButton = {
                TextButton(onClick = { urlDialogOpen = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (deleteConfirmOpen && isEdit && onDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteConfirmOpen = false },
            containerColor = VynceTheme.colors.surfaceContainerLowest,
            title = {
                Text(
                    text = "Hapus kartu \"${initialCard?.title.orEmpty()}\"?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "Kartu ini akan dihapus permanen dari wallet Anda. Riwayat transaksi sebelumnya tetap tersimpan di mutasi.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteConfirmOpen = false
                        onDelete()
                    },
                    modifier = Modifier.testTag("edit_wallet_delete_confirm_button")
                ) {
                    Text(
                        text = "Hapus kartu",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteConfirmOpen = false },
                    modifier = Modifier.testTag("edit_wallet_delete_cancel_button")
                ) {
                    Text("Batal")
                }
            }
        )
    }
}
