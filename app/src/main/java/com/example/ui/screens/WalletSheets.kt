package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import kotlin.math.min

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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val addIncInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onOpenQuickAdd(TransactionKind.INCOME, card.id) },
                    interactionSource = addIncInteraction,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .iosPressScale(addIncInteraction, 0.95f)
                        .testTag("wallet_card_add_income"),
                    shape = CircleShape,
                    color = VynceTheme.colors.accent,
                    contentColor = VynceTheme.colors.onAccent
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("arrow_downward"),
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
                    interactionSource = addExpInteraction,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .iosPressScale(addExpInteraction, 0.95f)
                        .testTag("wallet_card_add_expense"),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("arrow_upward"),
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

                if (card.type == WalletItemType.CARD) {
                    Surface(
                        onClick = { onToggleFreeze(card.id) },
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .testTag("wallet_freeze_button"),
                        shape = CircleShape,
                        color = VynceTheme.colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (card.frozen) "Unfreeze card" else "Freeze card",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            val isEmoneyCard = card.icon == "contactless" || card.category.contains("E-Money", ignoreCase = true)
            if (isEmoneyCard) {
                Surface(
                    onClick = onOpenNfcScan,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("wallet_emoney_tap_nfc_button"),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = vynceIcon("contactless"),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Tap kartu E-Money via NFC",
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VyncePrimaryButton(
                    text = "Add income",
                    containerColor = VynceTheme.colors.accent,
                    contentColor = VynceTheme.colors.onAccent,
                    onClick = onAddIncome,
                    modifier = Modifier.weight(1f)
                )
                VyncePrimaryButton(
                    text = "Add expense",
                    onClick = onAddExpense,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AddWalletCardSheet(
    primaryCurrency: CurrencyCode,
    onSelectPrimaryCurrency: (CurrencyCode) -> Unit,
    onDismiss: () -> Unit,
    onCreate: (WalletItemType, String, String, Double, String, CardColorKey, String, AllocationGroup, String, String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var assetKind by remember { mutableStateOf("card") }
    var nameText by remember { mutableStateOf("") }
    var valueText by remember { mutableStateOf("") }
    var inputCurrency by remember(primaryCurrency) {
        mutableStateOf(if (primaryCurrency == CurrencyCode.USD) CurrencyCode.USD else CurrencyCode.IDR)
    }
    var selectedColor by remember { mutableStateOf(CardColorKey.CARD_MINT) }
    var selectedCustomHex by remember { mutableStateOf("") }
    var customPickerExpanded by remember { mutableStateOf(false) }
    var customHue by remember { mutableFloatStateOf(206f) }
    var customSat by remember { mutableFloatStateOf(0.84f) }
    var customVal by remember { mutableFloatStateOf(0.92f) }
    var customHexInput by remember { mutableStateOf("#1597FF") }
    var customImagePath by remember { mutableStateOf("") }
    var isProcessingPhoto by remember { mutableStateOf(false) }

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
                val savedPath = CardArtworkStore.saveFromUri(context, uri)
                isProcessingPhoto = false
                if (!savedPath.isNullOrBlank()) {
                    if (customImagePath.isNotBlank() && customImagePath != savedPath) {
                        CardArtworkStore.deletePath(customImagePath)
                    }
                    customImagePath = savedPath
                }
            }
        }
    }
    val previewBitmap = rememberCardArtwork(customImagePath)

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
                title = "Add card or wallet",
                onClose = onDismiss,
                closeTag = "add_wallet_close"
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Wallet / card type",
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
                                        .testTag("add_wallet_kind_$id"),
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
                    .testTag("add_wallet_name_input")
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
                    WALLET_CURRENCY_OPTIONS.forEach { (code, label) ->
                        val active = inputCurrency == code
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable {
                                    inputCurrency = code
                                    onSelectPrimaryCurrency(code)
                                }
                                .testTag("add_wallet_currency_${code.name.lowercase()}"),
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
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = valueText,
                onValueChange = { valueText = it },
                label = { Text("Balance (${inputCurrency.name})") },
                placeholder = { Text(if (inputCurrency == CurrencyCode.IDR) "500.000" else "250.00") },
                singleLine = true,
                textStyle = MonoTextStyle,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_wallet_value_input")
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
                        modifier = Modifier.testTag("add_wallet_custom_color_toggle"),
                        shape = CircleShape,
                        color = if (customPickerExpanded || (selectedCustomHex.isNotBlank() && EXTENDED_HEX_SWATCHES.none { it.first == selectedCustomHex }))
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
                                .testTag("add_wallet_color_${label.lowercase()}")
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
                                .testTag("add_wallet_hex_${label.lowercase()}")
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
                                    .testTag("add_wallet_hex_input")
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Foto desain kartu (opsional)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (previewBitmap != null) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = "Preview foto kartu",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 72.dp, height = 46.dp)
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
                            .testTag("add_wallet_photo_button"),
                        shape = CircleShape,
                        color = VynceTheme.colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = vynceIcon("image"),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = when {
                                    isProcessingPhoto -> "Menyesuaikan..."
                                    previewBitmap != null -> "Ganti foto"
                                    else -> "Pilih foto dari galeri"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    if (customImagePath.isNotBlank()) {
                        Surface(
                            onClick = {
                                CardArtworkStore.deletePath(customImagePath)
                                customImagePath = ""
                            },
                            modifier = Modifier.height(44.dp),
                            shape = CircleShape,
                            color = VynceTheme.colors.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp),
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

            val parsedBalance = remember(valueText, inputCurrency) {
                parseMoneyInput(valueText, inputCurrency)
            }
            VyncePrimaryButton(
                text = "Add to wallet stack",
                containerColor = VynceTheme.colors.accent,
                contentColor = VynceTheme.colors.onAccent,
                enabled = nameText.isNotBlank() && parsedBalance != null && parsedBalance >= 0.0 && !isProcessingPhoto,
                onClick = {
                    val valNum = parsedBalance ?: return@VyncePrimaryButton
                    val balanceUsdBase = inputCurrency.toUsdBase(valNum)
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
                    onCreate(
                        type,
                        category,
                        nameText.trim(),
                        balanceUsdBase,
                        "",
                        selectedColor,
                        icon,
                        group,
                        inputCurrency.name,
                        customImagePath,
                        selectedCustomHex
                    )
                },
                modifier = Modifier.testTag("add_wallet_submit_button")
            )
        }
    }
}
