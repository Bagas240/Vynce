package com.example.nfc

import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.NfcA
import android.nfc.tech.NfcF
import java.io.IOException
import java.util.Locale

enum class EmoneyIssuer(val displayName: String, val bankLabel: String) {
    MANDIRI_EMONEY("Mandiri e-Money", "Bank Mandiri"),
    BCA_FLAZZ("BCA Flazz", "Bank BCA"),
    BNI_TAPCASH("BNI TapCash", "Bank BNI"),
    BRI_BRIZZI("BRI Brizzi", "Bank BRI"),
    DKI_JAKCARD("JakCard", "Bank DKI"),
    KMT_FELICA("Kartu Multi Trip (KMT)", "KAI Commuter"),
    UNKNOWN_NFC("Kartu NFC", "Contactless Card")
}

data class EmoneyTxRecord(
    val typeLabel: String,
    val amountIdr: Long,
    val dateLabel: String,
    val detail: String
)

data class EmoneyScanResult(
    val issuer: EmoneyIssuer,
    val cardNumber: String,
    val uidHex: String,
    val techSummary: String,
    val balanceIdr: Long?,
    val lastTransactions: List<EmoneyTxRecord>,
    val statusNote: String,
    val connectionLost: Boolean = false
)

object EmoneyNfcReader {

    fun readTag(tag: Tag): EmoneyScanResult {
        val uidHex = EmoneyApduParser.formatHex(tag.id, separator = ":")
        val techNames = tag.techList.map { it.substringAfterLast('.') }
        val techSummary = techNames.joinToString(" · ")

        val nfcA = NfcA.get(tag)
        val sak = nfcA?.sak?.toInt()
        val atqa = nfcA?.atqa

        val isoDep = IsoDep.get(tag)
        if (isoDep != null) {
            return readIsoDepCard(
                isoDep = isoDep,
                uidHex = uidHex,
                techSummary = techSummary,
                sak = sak,
                atqa = atqa
            )
        }

        val nfcF = NfcF.get(tag)
        if (nfcF != null) {
            return readFeliCaCard(nfcF, tag.id, uidHex, techSummary)
        }

        val probableIssuer = EmoneyApduParser.guessIssuerFromNfcA(sak, atqa)
        return EmoneyScanResult(
            issuer = probableIssuer,
            cardNumber = uidHex,
            uidHex = uidHex,
            techSummary = techSummary,
            balanceIdr = null,
            lastTransactions = emptyList(),
            statusNote = "Kartu ${probableIssuer.displayName} terdeteksi (UID $uidHex). Tipe kartu ini tidak membuka baca saldo ISO-DEP publik tanpa autentikasi penerbit."
        )
    }

    private fun readIsoDepCard(
        isoDep: IsoDep,
        uidHex: String,
        techSummary: String,
        sak: Int?,
        atqa: ByteArray?
    ): EmoneyScanResult {
        return try {
            isoDep.connect()
            isoDep.timeout = 2500

            val histBytes = isoDep.historicalBytes ?: isoDep.hiLayerResponse ?: ByteArray(0)

            // 1. Mandiri e-Money (ISO 7816-4 Applet)
            val mandiriSelect = transceiveSafe(isoDep, EmoneyApduParser.MANDIRI_SELECT_AID)
            if (EmoneyApduParser.isSuccess9000(mandiriSelect)) {
                return readMandiriEmoney(isoDep, uidHex, techSummary)
            }

            // 2. BCA Flazz (Gen 2 AIDs / FCI / Historical signature)
            for (flazzSelect in EmoneyApduParser.FLAZZ_SELECT_AIDS) {
                val res = transceiveSafe(isoDep, flazzSelect)
                if (EmoneyApduParser.isSuccess9000(res) || EmoneyApduParser.containsAscii(res, "FLAZZ")) {
                    return readBcaFlazz(isoDep, res, uidHex, techSummary)
                }
            }
            if (EmoneyApduParser.looksLikeFlazzHistorical(histBytes, sak, atqa)) {
                return readBcaFlazz(isoDep, histBytes, uidHex, techSummary)
            }

            // 3. BNI TapCash (ISO-wrapped DESFire balance command 90 32 03 00 00)
            val tapCashRes = transceiveSafe(isoDep, EmoneyApduParser.TAPCASH_GET_BALANCE)
            if (EmoneyApduParser.isDesfireOrIsoSuccess(tapCashRes) && tapCashRes.size >= 6) {
                val balance = EmoneyApduParser.parse4ByteLeUnsigned(tapCashRes, 0)
                val txList = tryReadTapCashLogs(isoDep)
                return EmoneyScanResult(
                    issuer = EmoneyIssuer.BNI_TAPCASH,
                    cardNumber = uidHex,
                    uidHex = uidHex,
                    techSummary = techSummary,
                    balanceIdr = balance,
                    lastTransactions = txList,
                    statusNote = if (txList.isNotEmpty()) {
                        "Kartu BNI TapCash terbaca lengkap melalui NFC."
                    } else {
                        "Saldo BNI TapCash terbaca. Log riwayat transaksi pada kartu ini tidak diekspos tanpa autentikasi."
                    }
                )
            }

            // 4. BRI Brizzi (DESFire / ISO-7816 probes)
            for (brizziAid in EmoneyApduParser.BRIZZI_SELECT_AIDS) {
                val res = transceiveSafe(isoDep, brizziAid)
                if (EmoneyApduParser.isDesfireOrIsoSuccess(res)) {
                    val info = transceiveSafe(isoDep, EmoneyApduParser.BRIZZI_READ_INFO)
                    val balance = if (EmoneyApduParser.isDesfireOrIsoSuccess(info) && info.size >= 6) {
                        EmoneyApduParser.parse4ByteLeUnsigned(info, 0)
                    } else null
                    return EmoneyScanResult(
                        issuer = EmoneyIssuer.BRI_BRIZZI,
                        cardNumber = uidHex,
                        uidHex = uidHex,
                        techSummary = techSummary,
                        balanceIdr = balance,
                        lastTransactions = emptyList(),
                        statusNote = if (balance != null) {
                            "Saldo BRI Brizzi terbaca melalui NFC."
                        } else {
                            "Kartu BRI Brizzi terdeteksi, namun saldo & log transaksi dilindungi enkripsi penerbit."
                        }
                    )
                }
            }

            // 5. Fallback: check historical bytes / ATR hints for JakCard / Flazz / generic ISO-DEP
            val guessed = EmoneyApduParser.guessIssuerFromHistorical(histBytes, sak, atqa)
            EmoneyScanResult(
                issuer = guessed,
                cardNumber = uidHex,
                uidHex = uidHex,
                techSummary = techSummary,
                balanceIdr = null,
                lastTransactions = emptyList(),
                statusNote = "Kartu ${guessed.displayName} terdeteksi ($techSummary). Saldo & riwayat transaksi dilindungi keamanan chip pada kartu ini."
            )
        } catch (e: IOException) {
            EmoneyScanResult(
                issuer = EmoneyIssuer.UNKNOWN_NFC,
                cardNumber = uidHex,
                uidHex = uidHex,
                techSummary = techSummary,
                balanceIdr = null,
                lastTransactions = emptyList(),
                statusNote = "Koneksi NFC terputus sebelum pembacaan selesai. Tempelkan kartu sedikit lebih lama di belakang HP.",
                connectionLost = true
            )
        } catch (_: SecurityException) {
            EmoneyScanResult(
                issuer = EmoneyIssuer.UNKNOWN_NFC,
                cardNumber = uidHex,
                uidHex = uidHex,
                techSummary = techSummary,
                balanceIdr = null,
                lastTransactions = emptyList(),
                statusNote = "Izin NFC dibatasi oleh sistem perangkat."
            )
        } finally {
            runCatching { isoDep.close() }
        }
    }

    private fun readMandiriEmoney(
        isoDep: IsoDep,
        uidHex: String,
        techSummary: String
    ): EmoneyScanResult {
        val cardInfoRes = transceiveSafe(isoDep, EmoneyApduParser.MANDIRI_CARD_INFO)
        val cardNumber = EmoneyApduParser.parseMandiriCardNumber(cardInfoRes)
            ?: EmoneyApduParser.parseMandiriCardNumber(
                transceiveSafe(isoDep, EmoneyApduParser.MANDIRI_CARD_NUMBER_ALT)
            )
            ?: uidHex

        val balanceRes = transceiveSafe(isoDep, EmoneyApduParser.MANDIRI_GET_BALANCE)
        val balanceAlt = if (!EmoneyApduParser.isSuccess9000(balanceRes)) {
            transceiveSafe(isoDep, EmoneyApduParser.MANDIRI_GET_BALANCE_ALT)
        } else {
            ByteArray(0)
        }
        val activeBalanceBytes = if (EmoneyApduParser.isSuccess9000(balanceRes)) balanceRes else balanceAlt
        val balanceIdr = if (EmoneyApduParser.isSuccess9000(activeBalanceBytes) && activeBalanceBytes.size >= 6) {
            EmoneyApduParser.parse4ByteLeUnsigned(activeBalanceBytes, 0)
        } else {
            null
        }

        val logs = mutableListOf<EmoneyTxRecord>()
        for (p2 in byteArrayOf(0x5C, 0x0C, 0x04)) {
            for (rec in 1..5) {
                val cmd = byteArrayOf(0x00, 0xB2.toByte(), rec.toByte(), p2, 0x10)
                val logRes = transceiveSafe(isoDep, cmd)
                if (EmoneyApduParser.isSuccess9000(logRes) && logRes.size >= 18) {
                    EmoneyApduParser.parseMandiriTxRecord(logRes)?.let { logs.add(it) }
                } else {
                    break
                }
            }
            if (logs.isNotEmpty()) break
        }

        val note = when {
            balanceIdr != null && logs.isNotEmpty() ->
                "Mandiri e-Money terbaca lengkap (${logs.size} transaksi terakhir)."
            balanceIdr != null ->
                "Saldo Mandiri e-Money berhasil dibaca via NFC."
            else ->
                "Kartu Mandiri e-Money terdeteksi, namun data saldo terenkripsi."
        }

        return EmoneyScanResult(
            issuer = EmoneyIssuer.MANDIRI_EMONEY,
            cardNumber = cardNumber,
            uidHex = uidHex,
            techSummary = techSummary,
            balanceIdr = balanceIdr,
            lastTransactions = logs,
            statusNote = note
        )
    }

    private fun readBcaFlazz(
        isoDep: IsoDep,
        fciOrHist: ByteArray,
        uidHex: String,
        techSummary: String
    ): EmoneyScanResult {
        val publicRead = transceiveSafe(isoDep, EmoneyApduParser.FLAZZ_READ_PUBLIC)
        val balanceIdr = if (EmoneyApduParser.isSuccess9000(publicRead) && publicRead.size >= 6) {
            EmoneyApduParser.parse4ByteBeUnsigned(publicRead, 0).takeIf { it in 0L..20_000_000L }
        } else {
            null
        }
        val flazzNumber = EmoneyApduParser.extract16DigitAsciiOrBcd(fciOrHist)
            ?: EmoneyApduParser.extract16DigitAsciiOrBcd(publicRead)
            ?: uidHex

        val note = if (balanceIdr != null) {
            "Kartu BCA Flazz terbaca melalui NFC."
        } else {
            "Kartu terdeteksi sebagai BCA Flazz. Pada generasi kartu ini, saldo & riwayat transaksi memerlukan autentikasi SAM BCA."
        }

        return EmoneyScanResult(
            issuer = EmoneyIssuer.BCA_FLAZZ,
            cardNumber = flazzNumber,
            uidHex = uidHex,
            techSummary = techSummary,
            balanceIdr = balanceIdr,
            lastTransactions = emptyList(),
            statusNote = note
        )
    }

    private fun tryReadTapCashLogs(isoDep: IsoDep): List<EmoneyTxRecord> {
        val records = mutableListOf<EmoneyTxRecord>()
        val res = transceiveSafe(isoDep, byteArrayOf(0x90.toByte(), 0xBB.toByte(), 0x00, 0x00, 0x00))
        if (EmoneyApduParser.isDesfireOrIsoSuccess(res) && res.size >= 18) {
            EmoneyApduParser.parseMandiriTxRecord(res)?.let { records.add(it) }
        }
        return records
    }

    private fun readFeliCaCard(
        nfcF: NfcF,
        idm: ByteArray,
        uidHex: String,
        techSummary: String
    ): EmoneyScanResult {
        return try {
            nfcF.connect()
            nfcF.timeout = 2000
            val sysCodeHex = EmoneyApduParser.formatHex(nfcF.systemCode, separator = "")
            val txs = mutableListOf<EmoneyTxRecord>()
            var detectedBalance: Long? = null

            // Attempt unencrypted FeliCa Read Without Encryption (command 0x06) on standard service 0x090F
            val readCmd = EmoneyApduParser.buildFelicaReadCmd(idm, serviceCode = 0x090F, blockCount = 2)
            val resp = runCatching { nfcF.transceive(readCmd) }.getOrNull()
            if (resp != null && resp.size >= 13 + 16 && resp[10].toInt() == 0 && resp[11].toInt() == 0) {
                val block0 = resp.copyOfRange(13, 29)
                val bal = ((block0[11].toInt() and 0xFF) shl 8) or (block0[10].toInt() and 0xFF)
                if (bal in 0..5_000_000) {
                    detectedBalance = bal.toLong()
                }
                val amt = ((block0[9].toInt() and 0xFF) shl 8) or (block0[8].toInt() and 0xFF)
                if (amt > 0) {
                    txs.add(
                        EmoneyTxRecord(
                            typeLabel = "Tap Transit",
                            amountIdr = amt.toLong(),
                            dateLabel = "Terakhir",
                            detail = "KRL / Gate Commuter"
                        )
                    )
                }
            }

            EmoneyScanResult(
                issuer = EmoneyIssuer.KMT_FELICA,
                cardNumber = uidHex,
                uidHex = uidHex,
                techSummary = "$techSummary · Sys $sysCodeHex",
                balanceIdr = detectedBalance,
                lastTransactions = txs,
                statusNote = if (detectedBalance != null) {
                    "Kartu Multi Trip (KMT) terbaca melalui NFC."
                } else {
                    "Kartu Multi Trip / FeliCa terdeteksi (Sys $sysCodeHex). Data saldo terenkripsi pada sektor kartu."
                }
            )
        } catch (_: IOException) {
            EmoneyScanResult(
                issuer = EmoneyIssuer.KMT_FELICA,
                cardNumber = uidHex,
                uidHex = uidHex,
                techSummary = techSummary,
                balanceIdr = null,
                lastTransactions = emptyList(),
                statusNote = "Koneksi NFC FeliCa terputus. Tempelkan kartu sedikit lebih lama.",
                connectionLost = true
            )
        } finally {
            runCatching { nfcF.close() }
        }
    }

    private fun transceiveSafe(isoDep: IsoDep, apdu: ByteArray): ByteArray {
        return runCatching { isoDep.transceive(apdu) }.getOrElse { ByteArray(0) }
    }
}

object EmoneyApduParser {
    val MANDIRI_SELECT_AID = byteArrayOf(
        0x00, 0xA4.toByte(), 0x04, 0x00, 0x08,
        0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x01
    )
    val MANDIRI_CARD_INFO = byteArrayOf(0x00, 0xB3.toByte(), 0x00, 0x00, 0x3F)
    val MANDIRI_CARD_NUMBER_ALT = byteArrayOf(0x00, 0xB0.toByte(), 0x00, 0x00, 0x08)
    val MANDIRI_GET_BALANCE = byteArrayOf(0x00, 0xB5.toByte(), 0x00, 0x00, 0x0A)
    val MANDIRI_GET_BALANCE_ALT = byteArrayOf(0x00, 0xB3.toByte(), 0x00, 0x00, 0x04)

    val FLAZZ_SELECT_AIDS = listOf(
        byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00, 0x0B, 0xF0.toByte(), 0x46, 0x4C, 0x41, 0x5A, 0x5A, 0x2E, 0x41, 0x50, 0x50, 0x31),
        byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00, 0x07, 0xF0.toByte(), 0x00, 0x00, 0x00, 0x01, 0x00, 0x01),
        byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00, 0x08, 0xA0.toByte(), 0x00, 0x00, 0x06, 0x27, 0x01, 0x00, 0x01)
    )
    val FLAZZ_READ_PUBLIC = byteArrayOf(0x80.toByte(), 0x30, 0x00, 0x00, 0x00)

    val TAPCASH_GET_BALANCE = byteArrayOf(0x90.toByte(), 0x32, 0x03, 0x00, 0x00)

    val BRIZZI_SELECT_AIDS = listOf(
        byteArrayOf(0x90.toByte(), 0x5A, 0x00, 0x00, 0x03, 0x01, 0x42, 0x52, 0x00),
        byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00, 0x05, 0x42, 0x52, 0x49, 0x5A, 0x5A)
    )
    val BRIZZI_READ_INFO = byteArrayOf(0x90.toByte(), 0xBD.toByte(), 0x00, 0x00, 0x07, 0x00, 0x00, 0x00, 0x00, 0x04, 0x00, 0x00, 0x00)

    fun isSuccess9000(resp: ByteArray): Boolean {
        if (resp.size < 2) return false
        val sw1 = resp[resp.size - 2].toInt() and 0xFF
        val sw2 = resp[resp.size - 1].toInt() and 0xFF
        return sw1 == 0x90 && sw2 == 0x00
    }

    fun isDesfireOrIsoSuccess(resp: ByteArray): Boolean {
        if (resp.size < 2) return false
        val sw1 = resp[resp.size - 2].toInt() and 0xFF
        val sw2 = resp[resp.size - 1].toInt() and 0xFF
        return (sw1 == 0x90 || sw1 == 0x91) && sw2 == 0x00
    }

    fun parse4ByteLeUnsigned(bytes: ByteArray, offset: Int): Long {
        if (offset + 4 > bytes.size) return 0L
        return (bytes[offset].toLong() and 0xFF) or
            ((bytes[offset + 1].toLong() and 0xFF) shl 8) or
            ((bytes[offset + 2].toLong() and 0xFF) shl 16) or
            ((bytes[offset + 3].toLong() and 0xFF) shl 24)
    }

    fun parse4ByteBeUnsigned(bytes: ByteArray, offset: Int): Long {
        if (offset + 4 > bytes.size) return 0L
        return ((bytes[offset].toLong() and 0xFF) shl 24) or
            ((bytes[offset + 1].toLong() and 0xFF) shl 16) or
            ((bytes[offset + 2].toLong() and 0xFF) shl 8) or
            (bytes[offset + 3].toLong() and 0xFF)
    }

    fun parseMandiriCardNumber(resp: ByteArray): String? {
        if (!isSuccess9000(resp) || resp.size < 10) return null
        val payload = resp.copyOfRange(0, resp.size - 2)
        val digits = StringBuilder()
        for (i in 0 until minOf(8, payload.size)) {
            val b = payload[i].toInt() and 0xFF
            val hi = (b ushr 4) and 0x0F
            val lo = b and 0x0F
            if (hi > 9 || lo > 9) return null
            digits.append(hi).append(lo)
        }
        val raw = digits.toString()
        if (raw.length != 16) return null
        return raw.chunked(4).joinToString(" ")
    }

    fun parseMandiriTxRecord(resp: ByteArray): EmoneyTxRecord? {
        if (!isDesfireOrIsoSuccess(resp) || resp.size < 18) return null
        val data = resp.copyOfRange(0, resp.size - 2)
        if (data.all { it.toInt() == 0 }) return null

        val txTypeCode = data[0].toInt() and 0xFF
        val typeLabel = when (txTypeCode) {
            0x01, 0x10 -> "Top Up Saldo"
            0x02, 0x20, 0x21 -> "Pembayaran / Belanja"
            0x03, 0x30 -> "Tol / Transportasi"
            else -> "Transaksi E-Money"
        }

        // Amount usually in bytes 1..4 or 4..7 depending on EF layout
        val amountCandidate = parse4ByteLeUnsigned(data, 4).takeIf { it in 100L..10_000_000L }
            ?: parse4ByteBeUnsigned(data, 1).takeIf { it in 100L..10_000_000L }
            ?: parse4ByteLeUnsigned(data, 1).takeIf { it in 100L..10_000_000L }
            ?: return null

        val dateLabel = extractBcdTimestamp(data, 8) ?: "Tercatat di chip"
        val terminalHex = if (data.size >= 16) {
            "Terminal ${formatHex(data.copyOfRange(12, 16), separator = "")}"
        } else {
            "Reader NFC"
        }

        return EmoneyTxRecord(
            typeLabel = typeLabel,
            amountIdr = amountCandidate,
            dateLabel = dateLabel,
            detail = terminalHex
        )
    }

    private fun extractBcdTimestamp(data: ByteArray, offset: Int): String? {
        if (offset + 5 > data.size) return null
        val yy = bcdByte(data[offset]) ?: return null
        val mm = bcdByte(data[offset + 1]) ?: return null
        val dd = bcdByte(data[offset + 2]) ?: return null
        val hh = bcdByte(data[offset + 3]) ?: return null
        val min = bcdByte(data[offset + 4]) ?: return null
        if (mm !in 1..12 || dd !in 1..31 || hh !in 0..23 || min !in 0..59) return null
        return String.format(Locale.US, "%02d/%02d/20%02d %02d:%02d", dd, mm, yy, hh, min)
    }

    private fun bcdByte(byte: Byte): Int? {
        val v = byte.toInt() and 0xFF
        val hi = (v ushr 4) and 0x0F
        val lo = v and 0x0F
        if (hi > 9 || lo > 9) return null
        return hi * 10 + lo
    }

    fun containsAscii(bytes: ByteArray, token: String): Boolean {
        if (bytes.isEmpty() || token.isEmpty() || bytes.size < token.length) return false
        val limit = bytes.size - token.length
        for (start in 0..limit) {
            var matched = true
            for (offset in token.indices) {
                val raw = bytes[start + offset].toInt() and 0xFF
                val actual = if (raw in 32..126) raw.toChar() else ' '
                if (!actual.equals(token[offset], ignoreCase = true)) {
                    matched = false
                    break
                }
            }
            if (matched) return true
        }
        return false
    }

    fun extract16DigitAsciiOrBcd(bytes: ByteArray): String? {
        if (bytes.size < 8) return null
        val formatted = StringBuilder(19)
        var digitCount = 0
        for (b in bytes) {
            val code = b.toInt() and 0xFF
            if (code in '0'.code..'9'.code) {
                if (digitCount > 0 && digitCount % 4 == 0) {
                    formatted.append(' ')
                }
                formatted.append(code.toChar())
                digitCount++
                if (digitCount == 16) {
                    return formatted.toString()
                }
            }
        }
        return null
    }

    fun looksLikeFlazzHistorical(hist: ByteArray, sak: Int?, atqa: ByteArray?): Boolean {
        if (containsAscii(hist, "FLAZZ") || containsAscii(hist, "BCA")) return true
        val histHex = formatHex(hist, separator = "")
        return histHex.startsWith("7877") || histHex.contains("424341")
    }

    fun guessIssuerFromHistorical(hist: ByteArray, sak: Int?, atqa: ByteArray?): EmoneyIssuer {
        if (containsAscii(hist, "FLAZZ") || containsAscii(hist, "BCA")) return EmoneyIssuer.BCA_FLAZZ
        if (containsAscii(hist, "MANDIRI")) return EmoneyIssuer.MANDIRI_EMONEY
        if (containsAscii(hist, "TAPCASH") || containsAscii(hist, "BNI")) return EmoneyIssuer.BNI_TAPCASH
        if (containsAscii(hist, "BRIZZI") || containsAscii(hist, "BRI")) return EmoneyIssuer.BRI_BRIZZI
        if (containsAscii(hist, "JAKCARD") || containsAscii(hist, "DKI")) return EmoneyIssuer.DKI_JAKCARD
        return guessIssuerFromNfcA(sak, atqa)
    }

    fun guessIssuerFromNfcA(sak: Int?, atqa: ByteArray?): EmoneyIssuer {
        // MIFARE Classic 1K / 4K (SAK 0x08 / 0x18) is commonly used by Bank DKI JakCard & older transit cards
        return when (sak) {
            0x08, 0x18 -> EmoneyIssuer.DKI_JAKCARD
            else -> EmoneyIssuer.UNKNOWN_NFC
        }
    }

    fun buildFelicaReadCmd(idm: ByteArray, serviceCode: Int, blockCount: Int): ByteArray {
        val len = 1 + 1 + 8 + 1 + 2 + 1 + blockCount * 2
        val cmd = ByteArray(len)
        var idx = 0
        cmd[idx++] = len.toByte()
        cmd[idx++] = 0x06
        System.arraycopy(idm, 0, cmd, idx, minOf(8, idm.size))
        idx += 8
        cmd[idx++] = 0x01 // 1 service
        cmd[idx++] = (serviceCode and 0xFF).toByte()
        cmd[idx++] = ((serviceCode ushr 8) and 0xFF).toByte()
        cmd[idx++] = blockCount.toByte()
        for (b in 0 until blockCount) {
            cmd[idx++] = 0x80.toByte()
            cmd[idx++] = b.toByte()
        }
        return cmd
    }

    private val HEX_CHARS = "0123456789ABCDEF".toCharArray()

    fun formatHex(bytes: ByteArray?, separator: String = " "): String {
        if (bytes == null || bytes.isEmpty()) return ""
        val sb = StringBuilder(bytes.size * (2 + separator.length))
        for (i in bytes.indices) {
            if (i > 0 && separator.isNotEmpty()) {
                sb.append(separator)
            }
            val v = bytes[i].toInt() and 0xFF
            sb.append(HEX_CHARS[v ushr 4])
            sb.append(HEX_CHARS[v and 0x0F])
        }
        return sb.toString()
    }
}
