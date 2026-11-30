package com.example.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.EmoneySyncOutcome
import com.example.nfc.EmoneyIssuer
import com.example.nfc.EmoneyScanResult
import com.example.nfc.NfcHardwareStatus
import com.example.nfc.rememberEmoneyNfcReaderSession
import com.example.ui.theme.MonoTextStyle
import com.example.ui.theme.VynceTheme
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NfcEmoneyModal(
    open: Boolean,
    detectedOutcome: EmoneySyncOutcome? = null,
    onDismiss: () -> Unit,
    onCardDetectedSync: (EmoneyScanResult) -> Unit
) {
    if (!open && detectedOutcome == null) return

    val context = LocalContext.current
    var forceManualRescan by remember(open) { mutableStateOf(false) }
    var localScanResult by remember(open) { mutableStateOf<EmoneyScanResult?>(null) }

    val activeOutcome = if (forceManualRescan) null else detectedOutcome
    val activeScanResult = activeOutcome?.scanResult ?: localScanResult

    val (hardwareStatus, isReading) = rememberEmoneyNfcReaderSession(
        active = (open || detectedOutcome != null) && activeScanResult == null,
        onCardDetected = { result ->
            forceManualRescan = false
            localScanResult = result
            onCardDetectedSync(result)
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
                title = if (activeScanResult != null) "Kartu NFC Terdeteksi" else "Tap E-Money (NFC)",
                onClose = onDismiss,
                closeTag = "nfc_emoney_close_button"
            )

            AnimatedContent(
                targetState = Triple(hardwareStatus, isReading, activeScanResult),
                transitionSpec = {
                    (slideInVertically(
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                    ) { it / 6 } + scaleIn(
                        initialScale = 0.94f,
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                    ) + fadeIn()).togetherWith(fadeOut())
                },
                label = "nfcScanContentTransition"
            ) { (status, reading, result) ->
                when {
                    result != null -> {
                        EmoneyResultContent(
                            result = result,
                            createdNew = activeOutcome?.createdNew,
                            onRescan = {
                                forceManualRescan = true
                                localScanResult = null
                            },
                            onDone = onDismiss
                        )
                    }

                    status == NfcHardwareStatus.UNSUPPORTED -> {
                        NfcStatusCard(
                            iconName = "nfc",
                            title = "NFC tidak tersedia",
                            detail = "Perangkat ini tidak memiliki sensor NFC bawaan untuk membaca kartu e-Money secara langsung.",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }

                    status == NfcHardwareStatus.DISABLED -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            NfcStatusCard(
                                iconName = "nfc",
                                title = "NFC belum aktif",
                                detail = "Aktifkan NFC di pengaturan perangkat agar dapat mengetap kartu Mandiri e-Money, BCA Flazz, BNI TapCash, BRI Brizzi, atau KMT.",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            VyncePrimaryButton(
                                text = "Buka Pengaturan NFC",
                                containerColor = VynceTheme.colors.accent,
                                contentColor = VynceTheme.colors.onAccent,
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Settings.ACTION_NFC_SETTINGS))
                                    }
                                },
                                modifier = Modifier.testTag("nfc_open_settings_button")
                            )
                        }
                    }

                    else -> {
                        NfcReadyCard(isReading = reading)
                    }
                }
            }
        }
    }
}

@Composable
private fun NfcReadyCard(isReading: Boolean) {
    VynceSurfaceCard(
        containerColor = VynceTheme.colors.surfaceContainerLow,
        cornerRadius = 20
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(GenZMint.copy(alpha = 0.20f), GenZSky.copy(alpha = 0.22f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = vynceIcon("contactless"),
                    contentDescription = "Tempelkan kartu NFC",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }

            Text(
                text = if (isReading) "Membaca data kartu..." else "Tempelkan kartu e-Money",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "Dekatkan kartu fisik ke sensor NFC di bagian belakang HP. Kartu otomatis tersimpan atau diperbarui di Wallet sesuai ID uniknya.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun NfcStatusCard(
    iconName: String,
    title: String,
    detail: String,
    tint: Color
) {
    VynceSurfaceCard(
        containerColor = VynceTheme.colors.surfaceContainerLow,
        cornerRadius = 20
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = vynceIcon(iconName),
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmoneyResultContent(
    result: EmoneyScanResult,
    createdNew: Boolean?,
    onRescan: () -> Unit,
    onDone: () -> Unit
) {
    val badgePop = remember(result.uidHex, result.cardNumber) { Animatable(0.84f) }
    LaunchedEffect(result.uidHex, result.cardNumber) {
        badgePop.snapTo(0.84f)
        badgePop.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMedium)
        )
    }

    val cardGradient = when (result.issuer) {
        EmoneyIssuer.MANDIRI_EMONEY -> listOf(Color(0xFF0C3659), Color(0xFF155E95))
        EmoneyIssuer.BCA_FLAZZ -> listOf(Color(0xFF0E4DA4), Color(0xFF0D7C9E))
        EmoneyIssuer.BNI_TAPCASH -> listOf(Color(0xFF0A4D5C), Color(0xFFD96B27))
        EmoneyIssuer.BRI_BRIZZI -> listOf(Color(0xFF0B3C78), Color(0xFF2872C6))
        EmoneyIssuer.DKI_JAKCARD -> listOf(Color(0xFF9C2D19), Color(0xFFD1542C))
        EmoneyIssuer.KMT_FELICA -> listOf(Color(0xFF2A2F45), Color(0xFF53618C))
        EmoneyIssuer.UNKNOWN_NFC -> listOf(Color(0xFF1E293B), Color(0xFF334155))
    }

    val statusBadgeText = when (createdNew) {
        true -> "Kartu baru otomatis ditambahkan ke Wallet"
        false -> "Saldo & data kartu di Wallet diperbarui"
        null -> "Tersinkron ke Wallet"
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            shape = CircleShape,
            color = VynceTheme.colors.success.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, VynceTheme.colors.success.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = badgePop.value
                    scaleY = badgePop.value
                }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = vynceIcon("check_circle", filled = true),
                    contentDescription = null,
                    tint = VynceTheme.colors.success,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = statusBadgeText,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = VynceTheme.colors.success,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Detected physical card summary card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("nfc_scan_result_card")
        ) {
            Column(
                modifier = Modifier
                    .background(Brush.linearGradient(cardGradient))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = result.issuer.bankLabel.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                        Text(
                            text = result.issuer.displayName,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                    Icon(
                        imageVector = vynceIcon("contactless"),
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(28.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (result.balanceIdr != null) {
                            formatIdr(result.balanceIdr)
                        } else {
                            "Saldo terenkripsi chip"
                        },
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = Color.White
                    )
                    Text(
                        text = "ID Kartu: ${result.cardNumber}",
                        style = MonoTextStyle,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "UID ${result.uidHex} · ${result.techSummary}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Text(
            text = result.statusNote,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Last transactions parsed from card
        VynceSurfaceCard(
            containerColor = VynceTheme.colors.surfaceContainerLow,
            cornerRadius = 18
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .testTag("nfc_last_tx_highlight"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Transaksi terakhir di kartu",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (result.lastTransactions.isEmpty()) {
                    Text(
                        text = "Belum ada riwayat transaksi publik yang terbaca dari kartu ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    result.lastTransactions.forEachIndexed { idx, tx ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.typeLabel,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${tx.dateLabel} · ${tx.detail}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = formatIdr(tx.amountIdr),
                                style = MonoTextStyle.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (idx < result.lastTransactions.lastIndex) {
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
            Surface(
                onClick = onRescan,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("nfc_rescan_button"),
                shape = CircleShape,
                color = VynceTheme.colors.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Tap kartu lain",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            VyncePrimaryButton(
                text = "Selesai",
                containerColor = VynceTheme.colors.accent,
                contentColor = VynceTheme.colors.onAccent,
                onClick = onDone,
                modifier = Modifier
                    .weight(1f)
                    .testTag("nfc_done_button")
            )
        }
    }
}

private fun formatIdr(amountIdr: Long): String {
    val nf = NumberFormat.getNumberInstance(Locale.US)
    return "Rp${nf.format(amountIdr)}"
}
