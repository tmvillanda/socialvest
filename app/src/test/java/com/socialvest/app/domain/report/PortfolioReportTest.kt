package com.socialvest.app.domain.report

import com.socialvest.app.data.model.Asset
import com.socialvest.app.data.model.AssetCategory
import com.socialvest.app.data.model.Transaction
import com.socialvest.app.data.model.TransactionType
import com.socialvest.app.domain.PortfolioSummary
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.util.Date

class PortfolioReportTest {

    private fun heldAsset() = Asset(
        id = "a",
        assetName = "Bank Central Asia",
        ticker = "bbca",
        category = AssetCategory.STOCK,
        quantity = 2_000_000L,
        totalCost = 200_000L,
        currentPrice = 150_000L
    )

    private fun soldAsset() = Asset(
        id = "b",
        assetName = "Emas Antam",
        category = AssetCategory.GOLD,
        quantity = 0L,
        totalCost = 0L,
        realizedPl = 25_000L,
        currentPrice = 150_000L
    )

    private fun buyTransaction() = Transaction(
        id = "t1",
        assetId = "a",
        type = TransactionType.BUY,
        quantity = 2_000_000L,
        pricePerUnit = 100_000L,
        fee = 0L,
        transactionDate = Timestamp(Date(1_000L))
    )

    private fun sellTransaction() = Transaction(
        id = "t2",
        assetId = "b",
        type = TransactionType.SELL,
        quantity = 1_000_000L,
        pricePerUnit = 150_000L,
        fee = 1_000L,
        transactionDate = Timestamp(Date(2_000L))
    )

    private fun report(
        assets: List<Asset> = listOf(heldAsset(), soldAsset()),
        transactions: List<Transaction> = listOf(buyTransaction(), sellTransaction()),
        includeTransactions: Boolean = true
    ) = PortfolioReportBuilder.build(
        assets = assets,
        ownerName = "Tri Mayluddin",
        ownerUsername = "@tmv",
        transactions = transactions,
        generatedAtMillis = 1_700_000_000_000L,
        includeTransactions = includeTransactions
    )

    @Test
    fun `summary matches the portfolio summary`() {
        val assets = listOf(heldAsset(), soldAsset())
        val expected = PortfolioSummary.of(assets)
        val actual = report(assets = assets)

        assertEquals(expected.totalValue, actual.totalValue)
        assertEquals(expected.totalCost, actual.totalCost)
        assertEquals(expected.totalUnrealized, actual.totalUnrealized)
        assertEquals(expected.totalRealized, actual.totalRealized)
        assertEquals(expected.returnPercent, actual.returnPercent)
        assertEquals(300_000L, actual.totalValue)
        assertEquals(25_000L, actual.totalRealized)
        assertEquals(BigDecimal("50.0000"), actual.returnPercent)
    }

    @Test
    fun `asset rows use the same calculator and are sorted by name`() {
        val actual = report()

        assertEquals(listOf("Bank Central Asia", "Emas Antam"), actual.assets.map { it.name })
        val bank = actual.assets.first()
        assertEquals("BBCA", bank.ticker)
        assertEquals(300_000L, bank.marketValue)
        assertEquals(100_000L, bank.unrealizedPl)
        assertEquals(BigDecimal("50.0000"), bank.returnPercent)
        assertEquals(100_000L, bank.averageBuyPrice)
    }

    @Test
    fun `fully sold asset keeps realised profit without adding value`() {
        val actual = report(assets = listOf(heldAsset(), soldAsset()))

        val sold = actual.assets.first { it.name == "Emas Antam" }
        assertEquals(0L, sold.marketValue)
        assertEquals(0L, sold.unrealizedPl)
        assertNull(sold.returnPercent)
    }

    @Test
    fun `transactions are newest first and resolve asset names`() {
        val actual = report()

        assertTrue(actual.includesTransactions)
        assertEquals("Emas Antam", actual.transactions.first().assetName)
        assertEquals(TransactionType.SELL, actual.transactions.first().type)
        assertEquals(151_000L, actual.transactions.first().totalCents)
        assertEquals("Bank Central Asia", actual.transactions.last().assetName)
        assertEquals(200_000L, actual.transactions.last().totalCents)
    }

    @Test
    fun `excluding transactions leaves the history empty`() {
        val actual = report(includeTransactions = false)

        assertFalse(actual.includesTransactions)
        assertTrue(actual.transactions.isEmpty())
    }

    @Test
    fun `unknown asset id falls back to a generic name`() {
        val orphan = Transaction(
            id = "t3",
            assetId = "missing",
            type = TransactionType.BUY,
            quantity = 1_000_000L,
            pricePerUnit = 10_000L
        )
        val actual = report(assets = listOf(heldAsset()), transactions = listOf(orphan))

        assertEquals("Aset", actual.transactions.single().assetName)
    }

    @Test
    fun `blank owner and asset names get readable fallbacks`() {
        val nameless = Asset(
            id = "c",
            assetName = " ",
            ticker = "gold",
            category = AssetCategory.GOLD,
            quantity = 1_000_000L,
            totalCost = 100_000L,
            currentPrice = 100_000L
        )
        val actual = PortfolioReportBuilder.build(
            assets = listOf(nameless),
            ownerName = "",
            ownerUsername = "  ",
            transactions = emptyList(),
            generatedAtMillis = 0L
        )

        assertEquals("GOLD", actual.assets.single().name)
        assertEquals("", actual.ownerUsername)
        assertEquals("Pengguna Socialvest", ReportTextRenderer.ownerLabel(actual))
    }
}
