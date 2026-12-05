package com.socialvest.app.domain.report

import org.junit.Assert.assertEquals
import org.junit.Test

class ReportFileNameTest {

    private fun report(millis: Long) = PortfolioReportBuilder.build(
        assets = emptyList(),
        ownerName = "",
        ownerUsername = "",
        generatedAtMillis = millis
    )

    @Test
    fun `pdf name uses the WIB timestamp`() {
        val name = ReportFileName.build(report(0L), ReportFormat.PDF)

        assertEquals("Socialvest_Laporan_1970-01-01_0700.pdf", name)
    }

    @Test
    fun `single image has no page suffix`() {
        val name = ReportFileName.build(report(0L), ReportFormat.IMAGE, index = 0, total = 1)

        assertEquals("Socialvest_Laporan_1970-01-01_0700.png", name)
    }

    @Test
    fun `multiple images are numbered from one`() {
        val name = ReportFileName.build(report(0L), ReportFormat.IMAGE, index = 1, total = 3)

        assertEquals("Socialvest_Laporan_1970-01-01_0700_2.png", name)
    }

    @Test
    fun `text name keeps the txt extension`() {
        val name = ReportFileName.build(report(0L), ReportFormat.TEXT)

        assertEquals("Socialvest_Laporan_1970-01-01_0700.txt", name)
    }
}
