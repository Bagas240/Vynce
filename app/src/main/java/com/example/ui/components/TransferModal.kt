package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.CurrencyCode
import com.example.model.WalletCard
import com.example.model.parseMoneyInput
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.VynceTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferModal(
    open: Boolean,
    cards: List<WalletCard>,
    primaryCurrency: CurrencyCode = CurrencyCode.IDR,
    onDismiss: () -> Unit,
    onTransfer: (fromCardId: String, toCardId: String, amount: Double, note: String) -> Unit
) {
    if (!open || cards.size < 2) return

    val activeCards = remember(cards) { cards.filter { !it.frozen } }
    var fromCardId by remember(open) {
        mutableStateOf((activeCards.firstOrNull() ?: cards.first()).id)
    }
    var toCardId by remember(open) {
        val second = activeCards.firstOrNull { it.id != fromCardId } ?: cards.firstOrNull { it.id != fromCardId }
        mutableStateOf(second?.id ?: cards.first().id)
    }
    var amountText by remember(open) { mutableStateOf("") }
    var noteText by remember(open) { mutableStateOf("") }

    var fromExpanded by remember { mutableStateOf(false) }
    var toExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(open, cards) {
        if (open && cards.size >= 2) {
            val fromCardCurrent = cards.firstOrNull { it.id == fromCardId }
            if (fromCardCurrent == null || (fromCardCurrent.frozen && activeCards.isNotEmpty())) {
                fromCardId = (activeCards.firstOrNull() ?: cards.first()).id
            }
            val toCardCurrent = cards.firstOrNull { it.id == toCardId }
            if (toCardCurrent == null || toCardId == fromCardId || (toCardCurrent.frozen && activeCards.any { it.id != fromCardId })) {
                toCardId = activeCards.firstOrNull { it.id != fromCardId }?.id
                    ?: cards.firstOrNull { it.id != fromCardId }?.id
                    ?: cards.first().id
            }
        }
    }

    val fromCard = cards.firstOrNull { it.id == fromCardId } ?: cards.first()
    val toCard = cards.firstOrNull { it.id == toCardId } ?: cards.last()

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
                title = "Transfer between wallets",
                onClose = onDismiss,
                closeTag = "transfer_close_button"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = fromExpanded,
                    onExpandedChange = { fromExpanded = it },
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = if (fromCard.frozen) "${fromCard.title} (Frozen)" else fromCard.title,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("From wallet") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = fromExpanded) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("transfer_from_select")
                    )
                    ExposedDropdownMenu(
                        expanded = fromExpanded,
                        onDismissRequest = { fromExpanded = false }
                    ) {
                        cards.forEach { card ->
                            DropdownMenuItem(
                                text = {
                                    Text(if (card.frozen) "${card.title} (Frozen)" else card.title)
                                },
                                enabled = !card.frozen,
                                onClick = {
                                    fromCardId = card.id
                                    if (toCardId == card.id) {
                                        toCardId = activeCards.firstOrNull { it.id != card.id }?.id
                                            ?: cards.firstOrNull { it.id != card.id }?.id
                                            ?: card.id
                                    }
                                    fromExpanded = false
                                }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = toExpanded,
                    onExpandedChange = { toExpanded = it },
                    modifier = Modifier.weight(1f)
                ) {
                    OutlinedTextField(
                        value = if (toCard.frozen) "${toCard.title} (Frozen)" else toCard.title,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("To wallet") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = toExpanded) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("transfer_to_select")
                    )
                    ExposedDropdownMenu(
                        expanded = toExpanded,
                        onDismissRequest = { toExpanded = false }
                    ) {
                        cards.filter { it.id != fromCardId }.forEach { card ->
                            DropdownMenuItem(
                                text = {
                                    Text(if (card.frozen) "${card.title} (Frozen)" else card.title)
                                },
                                enabled = !card.frozen,
                                onClick = {
                                    toCardId = card.id
                                    toExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Amount (${primaryCurrency.name})") },
                placeholder = { Text(if (primaryCurrency == CurrencyCode.IDR) "100.000" else "0.00") },
                singleLine = true,
                textStyle = MonoTextStyle,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("transfer_amount_input")
            )

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Note (optional)") },
                placeholder = { Text("e.g. Monthly rebalancing") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("transfer_note_input")
            )

            val parsedAmount = remember(amountText, primaryCurrency) {
                parseMoneyInput(amountText, primaryCurrency)
            }
            val frozenInvolved = fromCard.frozen || toCard.frozen
            val canSubmit = parsedAmount != null && parsedAmount > 0.0 && fromCardId != toCardId && !frozenInvolved
            if (frozenInvolved) {
                val frozenName = if (fromCard.frozen) fromCard.title else toCard.title
                Text(
                    text = "Kartu $frozenName sedang dibekukan (Frozen). Transfer tidak tersedia.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            } else if (fromCardId == toCardId) {
                Text(
                    text = "Select two different wallets to transfer.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            VyncePrimaryButton(
                text = if (frozenInvolved) "Kartu dibekukan (Frozen)" else "Confirm transfer",
                enabled = canSubmit,
                onClick = {
                    val amt = parsedAmount ?: return@VyncePrimaryButton
                    onTransfer(fromCardId, toCardId, primaryCurrency.toUsdBase(amt), noteText)
                    onDismiss()
                },
                modifier = Modifier
                    .padding(top = 4.dp)
                    .testTag("transfer_submit_button")
            )
        }
    }
}
