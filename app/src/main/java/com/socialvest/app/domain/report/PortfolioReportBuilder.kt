package com.socialvest.app.domain.report

import com.socialvest.app.data.model.Asset
import com.socialvest.app.data.model.Transaction
import com.socialvest.app.domain.PortfolioCalculator
import com.socialvest.app.domain.PortfolioSummary

/**
 * Turns the current asset list plus an optional transaction history into a
 * [PortfolioReport].
 *
 * The summary is produced by [PortfolioSummary.of] and every row reuses
 * [PortfolioCalculator], which is the same code path as the Invest tab. That
 * keeps the exported document identical to what the user sees in the app.
 */
object PortfolioReportBuilder {

    fun build(
        assets: List<Asset>,
        ownerName: String,
        ownerUsername: String,
        transactions: List<Transaction> = emptyList(),
        generatedAtMillis: Long = System.currentTimeMillis(),
        includeTransactions: Boolean = true
    ): PortfolioReport {
        val summary = PortfolioSummary.of(assets)
        val orderedAssets = assets.sortedBy { it.assetName.lowercase() }
        val namesById = assets.associate { it.id to displayName(it) }

        val assetLines = orderedAssets.map { asset ->
            val holding = PortfolioCalculator.Holding(
                quantity = asset.quantity,
                totalCost = asset.totalCost,
                realizedPl = asset.realizedPl
            )
            PortfolioReport.AssetLine(
                name = displayName(asset),
                ticker = asset.ticker.trim().uppercase(),
                category = asset.category,
                quantity = asset.quantity,
                averageBuyPrice = holding.averageBuyPrice,
                currentPrice = asset.currentPrice,
                marketValue = PortfolioCalculator.marketValue(holding, asset.currentPrice),
                unrealizedPl = PortfolioCalculator.unrealizedPl(holding, asset.currentPrice),
                returnPercent = PortfolioCalculator.returnPercent(holding, asset.currentPrice)
            )
        }

        val transactionLines = if (!includeTransactions) {
            emptyList()
        } else {
            transactions
                .sortedWith(compareByDescending<Transaction> { it.reportDateMillis() }.thenByDescending { it.id })
                .map { transaction ->
                    PortfolioReport.TransactionLine(
                        dateMillis = transaction.reportDateMillis(),
                        type = transaction.type,
                        assetName = namesById[transaction.assetId] ?: "Aset",
                        quantity = transaction.quantity,
                        pricePerUnit = transaction.pricePerUnit,
                        fee = transaction.fee
                    )
                }
        }

        return PortfolioReport(
            generatedAtMillis = generatedAtMillis,
            ownerName = ownerName.trim(),
            ownerUsername = ownerUsername.trim().removePrefix("@"),
            totalValue = summary.totalValue,
            totalCost = summary.totalCost,
            totalUnrealized = summary.totalUnrealized,
            totalRealized = summary.totalRealized,
            returnPercent = summary.returnPercent,
            assets = assetLines,
            transactions = transactionLines,
            includesTransactions = includeTransactions
        )
    }

    private fun displayName(asset: Asset): String = asset.assetName.trim()
        .ifBlank { asset.ticker.trim().uppercase() }
        .ifBlank { "Aset" }
}

private fun Transaction.reportDateMillis(): Long =
    transactionDate?.toDate()?.time ?: createdAt?.toDate()?.time ?: 0L
