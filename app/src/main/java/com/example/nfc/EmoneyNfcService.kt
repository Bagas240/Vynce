package com.example.nfc

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.nfc.NfcAdapter
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class NfcHardwareStatus {
    UNSUPPORTED,
    DISABLED,
    READY
}

/**
 * Lifecycle-aware NFC card reader service active strictly inside Wallet / NFC scan UI.
 * Dispatches APDU/FeliCa parsing on Dispatchers.IO and debounces duplicate tag taps to save battery & CPU.
 */
object EmoneyNfcService {
    private const val READER_FLAGS = NfcAdapter.FLAG_READER_NFC_A or
        NfcAdapter.FLAG_READER_NFC_B or
        NfcAdapter.FLAG_READER_NFC_F or
        NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK

    private const val DUPLICATE_DEBOUNCE_MS = 1600L

    fun inspectHardwareStatus(context: Context): NfcHardwareStatus {
        val adapter = NfcAdapter.getDefaultAdapter(context) ?: return NfcHardwareStatus.UNSUPPORTED
        return if (adapter.isEnabled) NfcHardwareStatus.READY else NfcHardwareStatus.DISABLED
    }

    fun enableReader(
        activity: Activity,
        adapter: NfcAdapter,
        scope: CoroutineScope,
        debounceState: ScanDebounceState,
        onReadingChanged: (Boolean) -> Unit,
        onResult: suspend (EmoneyScanResult) -> Unit
    ): Boolean {
        return runCatching {
            adapter.enableReaderMode(
                activity,
                { tag ->
                    val uidHex = EmoneyApduParser.formatHex(tag.id, separator = ":")
                    val now = SystemClock.elapsedRealtime()
                    if (!debounceState.shouldAccept(uidHex, now)) {
                        return@enableReaderMode
                    }
                    debounceState.markSeen(uidHex, now)
                    scope.launch {
                        onReadingChanged(true)
                        val parsed = withContext(Dispatchers.IO) {
                            EmoneyNfcReader.readTag(tag)
                        }
                        onReadingChanged(false)
                        onResult(parsed)
                    }
                },
                READER_FLAGS,
                null
            )
            true
        }.getOrDefault(false)
    }

    fun disableReader(activity: Activity, adapter: NfcAdapter) {
        runCatching { adapter.disableReaderMode(activity) }
    }

    class ScanDebounceState {
        private var lastUid: String = ""
        private var lastReadAtMs: Long = 0L

        @Synchronized
        fun shouldAccept(uidHex: String, nowElapsedMs: Long): Boolean {
            if (uidHex.isBlank()) return true
            return !(uidHex == lastUid && (nowElapsedMs - lastReadAtMs) < DUPLICATE_DEBOUNCE_MS)
        }

        @Synchronized
        fun markSeen(uidHex: String, nowElapsedMs: Long) {
            lastUid = uidHex
            lastReadAtMs = nowElapsedMs
        }

        @Synchronized
        fun reset() {
            lastUid = ""
            lastReadAtMs = 0L
        }
    }
}

@Composable
fun rememberEmoneyNfcReaderSession(
    active: Boolean,
    onCardDetected: (EmoneyScanResult) -> Unit
): Pair<NfcHardwareStatus, Boolean> {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val nfcAdapter = remember(context) { NfcAdapter.getDefaultAdapter(context) }
    val debounceState = remember { EmoneyNfcService.ScanDebounceState() }
    val latestOnCardDetected by rememberUpdatedState(onCardDetected)

    var hardwareStatus by remember(nfcAdapter) {
        mutableStateOf(EmoneyNfcService.inspectHardwareStatus(context))
    }
    var isReading by remember { mutableStateOf(false) }

    DisposableEffect(active, activity, nfcAdapter, lifecycleOwner) {
        fun bindReader() {
            val status = EmoneyNfcService.inspectHardwareStatus(context)
            hardwareStatus = status
            if (!active || status != NfcHardwareStatus.READY || activity == null || nfcAdapter == null) {
                if (activity != null && nfcAdapter != null) {
                    EmoneyNfcService.disableReader(activity, nfcAdapter)
                }
                isReading = false
                return
            }
            EmoneyNfcService.enableReader(
                activity = activity,
                adapter = nfcAdapter,
                scope = scope,
                debounceState = debounceState,
                onReadingChanged = { reading -> isReading = reading },
                onResult = { result -> latestOnCardDetected(result) }
            )
        }

        fun unbindReader() {
            if (activity != null && nfcAdapter != null) {
                EmoneyNfcService.disableReader(activity, nfcAdapter)
            }
            isReading = false
        }

        bindReader()

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> bindReader()
                Lifecycle.Event.ON_PAUSE -> unbindReader()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unbindReader()
        }
    }

    return hardwareStatus to isReading
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
