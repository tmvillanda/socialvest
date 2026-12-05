package com.socialvest.app.domain.report

import com.socialvest.app.data.model.Asset
import com.socialvest.app.data.model.AssetCategory
import com.socialvest.app.data.model.Transaction
import com.socialvest.app.data.model.TransactionType
import com.google.firebase.Timestamp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class ReportTextRendererTest {

    private fun asset() = Asset(
        id = "a",
        assetName = "Bank Central Asia",
        ticker = "BBCA",
        category = AssetCategory.STOCK,
        quantity = 2_000_000L,
        totalCost = 200_000L,
        currentPrice = 150_000L
    )

    private fun report(includeTransactions: Boolean = true) = PortfolioReportBuilder.build(
        assets = listOf(asset()),
        ownerName = "Tri Mayluddin",
        ownerUsername = "tmv",
        transactions = listOf(
            Transaction(
                id = "t1",
                assetId = "a",
                type = TransactionType.BUY,
                quantity = 2_000_000L,
                pricePerUnit = 100_000L,
                fee = 1_000L,
                transactionDate = Timestamp(Date(1_000L))
            )
        ),
        generatedAtMillis = 0L,
        includeTransactions = includeTransactions
    )

    @Test
    fun `text report contains header summary and disclaimer`() {
        val text = ReportTextRenderer.render(report())

        assertTrue(text.contains("Socialvest — Laporan Portofolio"))
        assertTrue(text.contains("Dibuat: 1 Jan 1970, 07:00 WIB"))
        assertTrue(text.contains("Pemilik: Tri Mayluddin (@tmv)"))
        assertTrue(text.contains("Nilai pasar    : Rp3.000"))
        assertTrue(text.contains("Total modal    : Rp2.000"))
        assertTrue(text.contains("Unrealized P/L : +Rp1.000 (50,00%)"))
        assertTrue(text.contains("Return         : 50,00%"))
        assertTrue(text.contains("Catatan: Harga memakai data tersimpan terakhir, bukan real-time."))
        assertTrue(text.contains("Laporan ini bukan nasihat keuangan."))
    }

    @Test
    fun `text report describes every asset`() {
        val text = ReportTextRenderer.render(report())

        assertTrue(text.contains("ASET (1)"))
        assertTrue(text.contains("1. Bank Central Asia (BBCA)"))
        assertTrue(text.contains("Saham · 2 unit"))
        assertTrue(text.contains("Harga rata-rata : Rp1.000"))
        assertTrue(text.contains("Harga terakhir  : Rp1.500"))
        assertTrue(text.contains("Nilai pasar     : Rp3.000"))
        assertTrue(text.contains("P/L             : +Rp1.000 (50,00%)"))
    }

    @Test
    fun `transaction history is included only when requested`() {
        val withHistory = ReportTextRenderer.render(report(includeTransactions = true))
        val withoutHistory = ReportTextRenderer.render(report(includeTransactions = false))

        assertTrue(withHistory.contains("RIWAYAT TRANSAKSI (1)"))
        assertTrue(withHistory.contains("BUY · Bank Central Asia"))
        assertTrue(withHistory.contains("2 unit @ Rp1.000 · Fee Rp10 · Total Rp2.010"))

        assertFalse(withoutHistory.contains("RIWAYAT TRANSAKSI"))
        assertFalse(withoutHistory.contains("BUY · Bank Central Asia"))
    }

    @Test
    fun `empty portfolio gets an explicit message`() {
        val empty = PortfolioReportBuilder.build(
            assets = emptyList(),
            ownerName = "Tri",
            ownerUsername = "",
            generatedAtMillis = 0L
        )

        val text = ReportTextRenderer.render(empty)
        assertTrue(text.contains("ASET (0)"))
        assertTrue(text.contains("Belum ada aset pada portofolio ini."))
        assertTrue(text.contains("Pemilik: Tri"))
        assertFalse(text.contains("@"))
    }

    @Test
    fun `blank owner name gets a fallback`() {
        val empty = PortfolioReportBuilder.build(
            assets = emptyList(),
            ownerName = "",
            ownerUsername = "",
            generatedAtMillis = 0L
        )

        assertTrue(ReportTextRenderer.render(empty).contains("Pemilik: Pengguna Socialvest"))
    }
}
