package com.socialvest.app.domain.report

import com.socialvest.app.utils.Money
import com.socialvest.app.utils.Quantity
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Plain-text report renderer. Pure Kotlin so it can be unit tested on the JVM
 * and shared to any app; no Android types are touched.
 */
object ReportTextRenderer {

    private val DISPLAY_LOCALE: Locale = Locale.forLanguageTag("id-ID")
    private val REPORT_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")

    fun render(report: PortfolioReport): String = buildString {
        appendLine("Socialvest — Laporan Portofolio")
        appendLine("Dibuat: ${dateTime(report.generatedAtMillis)} WIB")
        appendLine("Pemilik: ${ownerLabel(report)}")
        appendLine()

        appendLine("RINGKASAN")
        appendLine("Nilai pasar    : ${Money.format(report.totalValue)}")
        appendLine("Total modal    : ${Money.format(report.totalCost)}")
        appendLine("Unrealized P/L : ${plText(report.totalUnrealized, report.returnPercent)}")
        appendLine("Realisasi P/L  : ${Money.formatSigned(report.totalRealized)}")
        appendLine("Return         : ${Money.formatPercent(report.returnPercent) ?: "-"}")
        appendLine()

        appendLine("ASET (${report.assets.size})")
        if (report.assets.isEmpty()) {
            appendLine("Belum ada aset pada portofolio ini.")
        } else {
            report.assets.forEachIndexed { index, asset ->
                appendLine("${index + 1}. ${asset.name}${tickerSuffix(asset.ticker)}")
                appendLine(
                    "   ${asset.category.reportLabel()} · ${Quantity.format(asset.quantity)} unit"
                )
                appendLine("   Harga rata-rata : ${Money.format(asset.averageBuyPrice)}")
                appendLine("   Harga terakhir  : ${Money.format(asset.currentPrice)}")
                appendLine("   Nilai pasar     : ${Money.format(asset.marketValue)}")
                appendLine("   P/L             : ${plText(asset.unrealizedPl, asset.returnPercent)}")
                if (index != report.assets.lastIndex) appendLine()
            }
        }
        appendLine()

        if (report.includesTransactions) {
            appendLine("RIWAYAT TRANSAKSI (${report.transactions.size})")
            if (report.transactions.isEmpty()) {
                appendLine("Belum ada transaksi.")
            } else {
                report.transactions.forEachIndexed { index, transaction ->
                    appendLine(
                        "${index + 1}. ${date(transaction.dateMillis)} · ${transaction.type.name} · ${transaction.assetName}"
                    )
                    appendLine(
                        "   ${Quantity.format(transaction.quantity)} unit @ " +
                            "${Money.format(transaction.pricePerUnit)} · " +
                            "Fee ${Money.format(transaction.fee)} · " +
                            "Total ${Money.format(transaction.totalCents)}"
                    )
                }
            }
            appendLine()
        }

        appendLine("Catatan: Harga memakai data tersimpan terakhir, bukan real-time.")
        appendLine("Laporan ini bukan nasihat keuangan.")
    }

    fun ownerLabel(report: PortfolioReport): String {
        val name = report.ownerName.ifBlank { "Pengguna Socialvest" }
        return if (report.ownerUsername.isBlank()) name else "$name (@${report.ownerUsername})"
    }

    fun dateTime(millis: Long): String = formatter("d MMM yyyy, HH:mm").format(Date(millis))

    fun date(millis: Long): String = formatter("d MMM yyyy").format(Date(millis))

    private fun formatter(pattern: String): SimpleDateFormat =
        SimpleDateFormat(pattern, DISPLAY_LOCALE).apply { timeZone = REPORT_ZONE }

    private fun tickerSuffix(ticker: String): String =
        if (ticker.isBlank()) "" else " ($ticker)"

    private fun plText(value: Long, percent: BigDecimal?): String = buildString {
        append(Money.formatSigned(value))
        Money.formatPercent(percent)?.let { append(" (").append(it).append(")") }
    }
}
