package com.socialvest.app.domain.report

import com.socialvest.app.data.model.AssetCategory
import com.socialvest.app.data.model.TransactionType
import com.socialvest.app.utils.Quantity
import java.math.BigDecimal

/**
 * A self-contained snapshot of the signed-in user's portfolio, ready to be
 * rendered as text, PDF or an image.
 *
 * All monetary values are in sen and all quantities are scaled by 1_000_000,
 * exactly like the rest of the app. The report is built from the same
 * [com.socialvest.app.domain.PortfolioSummary] math as the Invest tab, so the
 * numbers can never disagree with what the user sees on screen.
 */
data class PortfolioReport(
    val generatedAtMillis: Long,
    val ownerName: String,
    val ownerUsername: String,
    val totalValue: Long,
    val totalCost: Long,
    val totalUnrealized: Long,
    val totalRealized: Long,
    val returnPercent: BigDecimal?,
    val assets: List<AssetLine>,
    val transactions: List<TransactionLine>,
    val includesTransactions: Boolean
) {
    /** One row of the asset section. */
    data class AssetLine(
        val name: String,
        val ticker: String,
        val category: AssetCategory,
        val quantity: Long,
        val averageBuyPrice: Long,
        val currentPrice: Long,
        val marketValue: Long,
        val unrealizedPl: Long,
        val returnPercent: BigDecimal?
    )

    /** One row of the optional transaction history. */
    data class TransactionLine(
        val dateMillis: Long,
        val type: TransactionType,
        val assetName: String,
        val quantity: Long,
        val pricePerUnit: Long,
        val fee: Long
    ) {
        /** Quantity × price + fee, in sen. */
        val totalCents: Long
            get() = Quantity.multiplyToCents(quantity, pricePerUnit) + fee
    }

    val isEmpty: Boolean get() = assets.isEmpty()
}

/** Indonesian label used by the text/PDF renderers, which cannot read resources. */
fun AssetCategory.reportLabel(): String = when (this) {
    AssetCategory.STOCK -> "Saham"
    AssetCategory.CRYPTO -> "Kripto"
    AssetCategory.MUTUAL_FUND -> "Reksa Dana"
    AssetCategory.GOLD -> "Emas"
    AssetCategory.BOND -> "Obligasi"
    AssetCategory.OTHER -> "Lainnya"
}

/** Formats that can be exported. */
enum class ReportFormat(val extension: String, val mimeType: String) {
    TEXT("txt", "text/plain"),
    PDF("pdf", "application/pdf"),
    IMAGE("png", "image/png")
}
