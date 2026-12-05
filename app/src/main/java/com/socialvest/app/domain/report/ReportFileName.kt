package com.socialvest.app.domain.report

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Stable, filesystem-safe report name:
 * `Socialvest_Laporan_2026-12-05_1432.pdf`.
 *
 * The timestamp is always WIB so two users in different time zones still get
 * the same name for the same instant.
 */
object ReportFileName {

    private val FILE_LOCALE: Locale = Locale.US
    private val REPORT_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")

    fun build(
        report: PortfolioReport,
        format: ReportFormat,
        index: Int = 0,
        total: Int = 1
    ): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd_HHmm", FILE_LOCALE)
            .apply { timeZone = REPORT_ZONE }
            .format(Date(report.generatedAtMillis))
        val suffix = if (total > 1) "_${index + 1}" else ""
        return "Socialvest_Laporan_${stamp}${suffix}.${format.extension}"
    }
}
