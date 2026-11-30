package com.example

import com.example.data.VynceDefaults
import com.example.data.export.ExcelWorkbookExporter
import com.example.data.security.VaultCrypto
import com.example.data.update.GitHubReleaseChecker
import com.example.model.AllocationGroup
import com.example.model.CardColorKey
import com.example.model.CurrencyCode
import com.example.model.DebtKind
import com.example.model.DebtRecord
import com.example.model.DebtStatus
import com.example.model.PotBadgeColor
import com.example.model.SavingPot
import com.example.model.SpendingCategory
import com.example.model.TransactionItem
import com.example.model.TransactionKind
import com.example.model.VyncePersistedState
import com.example.model.WalletCard
import com.example.model.WalletItemType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class VynceCoreTests {

    @Test
    fun pinHashingAndVerificationWorksWithSalt() {
        val salt = VaultCrypto.generateSaltBase64()
        val hash = VaultCrypto.hashPin("482910", salt)

        assertTrue(VaultCrypto.verifyPin("482910", hash, salt))
        assertFalse(VaultCrypto.verifyPin("482911", hash, salt))
        assertFalse(VaultCrypto.verifyPin("482910", hash, ""))
    }

    @Test
    fun excelExportGeneratesValidFiveSheetXlsxAndNeutralizesFormulas() {
        val state = VyncePersistedState(
            cards = listOf(
                WalletCard(
                    id = "c1",
                    type = WalletItemType.CARD,
                    category = "Bank Card",
                    title = "=CMD|' /C calc'!A0 & <Main>",
                    balance = 1250.50,
                    currency = "USD",
                    number = "•••• 4242",
                    change = "+4.2%",
                    color = CardColorKey.CARD_MINT,
                    icon = "credit_card",
                    allocationGroup = AllocationGroup.CASH,
                    frozen = false
                )
            ),
            transactions = listOf(
                TransactionItem(
                    id = "tx1",
                    kind = TransactionKind.INCOME,
                    title = "Salary",
                    subtitle = "Direct deposit",
                    amount = 2000.0,
                    category = SpendingCategory.SALARY_TRANSFERS,
                    timestamp = "2026-11-28",
                    icon = "arrow_downward",
                    cardId = "c1"
                )
            ),
            savingsPots = listOf(
                SavingPot(
                    id = "p1",
                    name = "Emergency",
                    saved = 500.0,
                    goal = 1000.0,
                    targetDate = "2027-06-01",
                    badgeColor = PotBadgeColor.MINT,
                    accentColor = CardColorKey.CARD_FOREST,
                    icon = "shield",
                    autoSaveEnabled = true,
                    autoSaveMonthly = 100.0
                )
            ),
            debts = listOf(
                DebtRecord(
                    id = "d1",
                    kind = DebtKind.PAYABLE,
                    name = "Budi",
                    initials = "BD",
                    note = "+SUM(1,2)",
                    amount = 300.0,
                    paidAmount = 100.0,
                    dueDate = "2026-12-30",
                    status = DebtStatus.PENDING
                )
            ),
            profile = VynceDefaults.initialProfile.copy(name = "Bagas", username = "bagas240", onboarded = true),
            settings = VynceDefaults.initialSettings.copy(primaryCurrency = CurrencyCode.IDR),
            notifications = emptyList()
        )

        val bytes = ExcelWorkbookExporter.generateWorkbookBytes(state)
        assertTrue(bytes.isNotEmpty())

        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                entry = zis.nextEntry
            }
        }

        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("_rels/.rels"))
        assertTrue(entries.containsKey("xl/workbook.xml"))
        assertTrue(entries.containsKey("xl/_rels/workbook.xml.rels"))
        assertTrue(entries.containsKey("xl/styles.xml"))
        for (i in 1..5) {
            assertTrue("Missing sheet$i.xml", entries.containsKey("xl/worksheets/sheet$i.xml"))
        }

        val walletsXml = entries["xl/worksheets/sheet2.xml"].orEmpty()
        assertTrue(walletsXml.contains("&apos;=CMD|&apos; /C calc&apos;!A0 &amp; &lt;Main&gt;"))

        val debtsXml = entries["xl/worksheets/sheet5.xml"].orEmpty()
        assertTrue(debtsXml.contains("&apos;+SUM(1,2)"))
    }

    @Test
    fun githubReleaseCheckerValidatesVersionsAndUrlsStrictly() {
        assertTrue(GitHubReleaseChecker.isNewerVersion("v1.1.1.2", "1.1.1.1"))
        assertTrue(GitHubReleaseChecker.isNewerVersion("1.2.0.0", "1.1.1.1"))
        assertFalse(GitHubReleaseChecker.isNewerVersion("v1.1.1.1", "1.1.1.1"))
        assertFalse(GitHubReleaseChecker.isNewerVersion("v1.1.0.9", "1.1.1.1"))

        val repo = "Bagas240/hhhhhhhhhhhhhhh"
        assertNotNull(
            GitHubReleaseChecker.sanitizeGitHubReleaseUrl(
                "https://github.com/Bagas240/hhhhhhhhhhhhhhh/releases/tag/v1.1.1.2",
                repo
            )
        )
        assertNull(
            GitHubReleaseChecker.sanitizeGitHubReleaseUrl(
                "http://github.com/Bagas240/hhhhhhhhhhhhhhh/releases/tag/v1.1.1.2",
                repo
            )
        )
        assertNull(
            GitHubReleaseChecker.sanitizeGitHubReleaseUrl(
                "https://evil.example.com/Bagas240/hhhhhhhhhhhhhhh/releases/tag/v1.1.1.2",
                repo
            )
        )
        assertEquals(
            "'=1+1",
            ExcelWorkbookExporter.neutralizeFormula("=1+1")
        )
    }
}
