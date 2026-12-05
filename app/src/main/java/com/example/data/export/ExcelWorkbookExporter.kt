package com.example.data.export

import com.example.model.DebtStatus
import com.example.model.VyncePersistedState
import java.io.ByteArrayOutputStream
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure-Kotlin OpenXML (.xlsx) workbook generator with zero third-party dependencies.
 * Escapes XML entities and neutralizes spreadsheet formula injection on untrusted text cells.
 */
object ExcelWorkbookExporter {

    private sealed class CellValue {
        data class Text(val value: String) : CellValue()
        data class Number(val value: Double) : CellValue()
    }

    private data class SheetSpec(
        val name: String,
        val rows: List<List<CellValue>>
    )

    fun generateWorkbookBytes(state: VyncePersistedState): ByteArray {
        val currency = state.settings.primaryCurrency
        val netWorth = state.cards.sumOf { it.balance } * currency.rateFromUSD
        val totalSaved = state.savingsPots.sumOf { it.saved } * currency.rateFromUSD
        val openReceivable = state.debts
            .filter { it.kind.value == "receivable" && it.status != DebtStatus.SETTLED }
            .sumOf { it.remainingAmount } * currency.rateFromUSD
        val openPayable = state.debts
            .filter { it.kind.value == "payable" && it.status != DebtStatus.SETTLED }
            .sumOf { it.remainingAmount } * currency.rateFromUSD

        val summaryRows = listOf(
            listOf(CellValue.Text("Metric"), CellValue.Text("Value")),
            listOf(CellValue.Text("Owner"), CellValue.Text(state.profile.name.ifBlank { "Vynce User" })),
            listOf(CellValue.Text("Username"), CellValue.Text(if (state.profile.username.isNotBlank()) "@${state.profile.username}" else "-")),
            listOf(CellValue.Text("Primary Currency"), CellValue.Text(currency.name)),
            listOf(CellValue.Text("Total Net Worth (${currency.name})"), CellValue.Number(round2(netWorth))),
            listOf(CellValue.Text("Total Savings (${currency.name})"), CellValue.Number(round2(totalSaved))),
            listOf(CellValue.Text("Open Receivables (${currency.name})"), CellValue.Number(round2(openReceivable))),
            listOf(CellValue.Text("Open Payables (${currency.name})"), CellValue.Number(round2(openPayable))),
            listOf(CellValue.Text("Wallet Count"), CellValue.Number(state.cards.size.toDouble())),
            listOf(CellValue.Text("Transaction Count"), CellValue.Number(state.transactions.size.toDouble())),
            listOf(CellValue.Text("Export Date"), CellValue.Text(LocalDate.now().toString()))
        )

        val walletRows = buildList {
            add(
                listOf(
                    CellValue.Text("Title"),
                    CellValue.Text("Type"),
                    CellValue.Text("Category"),
                    CellValue.Text("Balance (USD)"),
                    CellValue.Text("Account / Ticker"),
                    CellValue.Text("Allocation Group"),
                    CellValue.Text("Status")
                )
            )
            state.cards.forEach { card ->
                add(
                    listOf(
                        CellValue.Text(card.title),
                        CellValue.Text(card.type.value),
                        CellValue.Text(card.category),
                        CellValue.Number(round2(card.balance)),
                        CellValue.Text(card.number),
                        CellValue.Text(card.allocationGroup.value),
                        CellValue.Text(if (card.frozen) "Frozen" else "Active")
                    )
                )
            }
        }

        val txRows = buildList {
            add(
                listOf(
                    CellValue.Text("ID"),
                    CellValue.Text("Kind"),
                    CellValue.Text("Title"),
                    CellValue.Text("Details"),
                    CellValue.Text("Amount (USD)"),
                    CellValue.Text("Category"),
                    CellValue.Text("Timestamp")
                )
            )
            state.transactions.forEach { tx ->
                add(
                    listOf(
                        CellValue.Text(tx.id),
                        CellValue.Text(tx.kind.value),
                        CellValue.Text(tx.title),
                        CellValue.Text(tx.subtitle),
                        CellValue.Number(round2(tx.amount)),
                        CellValue.Text(tx.effectiveCategoryName),
                        CellValue.Text(tx.timestamp)
                    )
                )
            }
        }

        val potRows = buildList {
            add(
                listOf(
                    CellValue.Text("Pot Name"),
                    CellValue.Text("Saved (USD)"),
                    CellValue.Text("Goal (USD)"),
                    CellValue.Text("Target Date"),
                    CellValue.Text("Auto-Save"),
                    CellValue.Text("Monthly Amount (USD)")
                )
            )
            state.savingsPots.forEach { pot ->
                add(
                    listOf(
                        CellValue.Text(pot.name),
                        CellValue.Number(round2(pot.saved)),
                        CellValue.Number(round2(pot.goal)),
                        CellValue.Text(pot.targetDate),
                        CellValue.Text(if (pot.autoSaveEnabled) "Enabled" else "Off"),
                        CellValue.Number(round2(pot.autoSaveMonthly))
                    )
                )
            }
        }

        val debtRows = buildList {
            add(
                listOf(
                    CellValue.Text("Kind"),
                    CellValue.Text("Person"),
                    CellValue.Text("Note"),
                    CellValue.Text("Total (USD)"),
                    CellValue.Text("Paid (USD)"),
                    CellValue.Text("Remaining (USD)"),
                    CellValue.Text("Due Date"),
                    CellValue.Text("Status")
                )
            )
            state.debts.forEach { debt ->
                add(
                    listOf(
                        CellValue.Text(debt.kind.value),
                        CellValue.Text(debt.name),
                        CellValue.Text(debt.note),
                        CellValue.Number(round2(debt.amount)),
                        CellValue.Number(round2(debt.paidAmount)),
                        CellValue.Number(round2(debt.remainingAmount)),
                        CellValue.Text(debt.dueDate),
                        CellValue.Text(debt.status.displayName)
                    )
                )
            }
        }

        val sheets = listOf(
            SheetSpec("Summary", summaryRows),
            SheetSpec("Wallets", walletRows),
            SheetSpec("Transactions", txRows),
            SheetSpec("Savings Pots", potRows),
            SheetSpec("Debts", debtRows)
        )

        val baos = ByteArrayOutputStream(8192)
        ZipOutputStream(baos).use { zip ->
            writeEntry(zip, "[Content_Types].xml", buildContentTypesXml(sheets.size))
            writeEntry(zip, "_rels/.rels", ROOT_RELS_XML)
            writeEntry(zip, "xl/workbook.xml", buildWorkbookXml(sheets))
            writeEntry(zip, "xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(sheets.size))
            writeEntry(zip, "xl/styles.xml", STYLES_XML)
            sheets.forEachIndexed { index, sheet ->
                writeEntry(zip, "xl/worksheets/sheet${index + 1}.xml", buildWorksheetXml(sheet.rows))
            }
        }
        return baos.toByteArray()
    }

    private fun writeEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun buildContentTypesXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("</Types>")
    }

    private fun buildWorkbookXml(sheets: List<SheetSpec>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("<sheets>")
        sheets.forEachIndexed { idx, sheet ->
            append("""<sheet name="${escapeXml(sheet.name)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
        }
        append("</sheets></workbook>")
    }

    private fun buildWorkbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("</Relationships>")
    }

    private fun buildWorksheetXml(rows: List<List<CellValue>>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rowIdx, cells ->
            val rowNum = rowIdx + 1
            val styleIdx = if (rowIdx == 0) 1 else 0
            append("""<row r="$rowNum">""")
            cells.forEachIndexed { colIdx, cell ->
                val ref = "${colName(colIdx)}$rowNum"
                when (cell) {
                    is CellValue.Number -> {
                        val safeNum = if (cell.value.isFinite()) cell.value else 0.0
                        val formattedNum = decimalFormatter.get()?.format(safeNum) ?: "0.00"
                        append("""<c r="$ref" s="$styleIdx" t="n"><v>$formattedNum</v></c>""")
                    }
                    is CellValue.Text -> {
                        val safeText = escapeXml(neutralizeFormula(cell.value))
                        append("""<c r="$ref" s="$styleIdx" t="inlineStr"><is><t xml:space="preserve">$safeText</t></is></c>""")
                    }
                }
            }
            append("</row>")
        }
        append("</sheetData></worksheet>")
    }

    internal fun neutralizeFormula(raw: String): String {
        if (raw.isEmpty()) return raw
        val first = raw[0]
        return if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            "'$raw"
        } else {
            raw
        }
    }

    private fun escapeXml(input: String): String = buildString(input.length) {
        input.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    private fun colName(index: Int): String {
        if (index in 0..25) {
            return ('A' + index).toString()
        }
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    private val decimalFormatter: ThreadLocal<DecimalFormat> = ThreadLocal.withInitial {
        DecimalFormat("0.00", DecimalFormatSymbols(Locale.US))
    }

    private fun round2(value: Double): Double =
        if (value.isFinite()) Math.round(value * 100.0) / 100.0 else 0.0

    private const val ROOT_RELS_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>"""

    private const val STYLES_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts><fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills><borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="2"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0"/></cellXfs></styleSheet>"""
}
