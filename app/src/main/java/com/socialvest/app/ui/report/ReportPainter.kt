package com.socialvest.app.ui.report

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import com.socialvest.app.data.model.TransactionType
import com.socialvest.app.domain.report.PortfolioReport
import com.socialvest.app.domain.report.ReportTextRenderer
import com.socialvest.app.domain.report.reportLabel
import com.socialvest.app.utils.Money
import com.socialvest.app.utils.Quantity
import kotlin.math.max

/**
 * Draws a [PortfolioReport] onto one or more page bitmaps using only the
 * platform Canvas. The same pages feed both the PDF exporter (drawn into
 * [android.graphics.pdf.PdfDocument]) and the PNG exporter, so the layout is
 * defined exactly once and no chart/PDF library is needed.
 *
 * The document always uses a light palette so it is ready to print even when
 * the app itself is in dark mode.
 */
class ReportPainter {

    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = REGULAR
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }

    /**
     * Renders [report] into as many pages as needed.
     *
     * @param pageWidth width in pixels; all sizes scale from this.
     * @param pageHeight page height in pixels. A page break is inserted before
     *   a row that would overflow the printable area.
     */
    fun renderPages(
        report: PortfolioReport,
        pageWidth: Int,
        pageHeight: Int,
        baseWidth: Float = BASE_WIDTH
    ): List<Bitmap> {
        require(pageWidth > 0 && pageHeight > 0) { "Ukuran halaman tidak valid." }
        require(baseWidth > 0f) { "Lebar dasar tidak valid." }

        val unit = pageWidth / baseWidth
        val margin = MARGIN * unit
        val contentWidth = pageWidth - margin * 2f
        val footerSpace = FOOTER_SPACE * unit
        val contentBottom = pageHeight - margin - footerSpace

        val pages = mutableListOf<Bitmap>()
        var bitmap = newPage(pageWidth, pageHeight)
        var canvas = Canvas(bitmap)
        var y = margin
        var pageNumber = 1
        var activeSection: String? = null
        var activeSectionCount: String? = null

        fun finishPage() {
            drawFooter(canvas, pageNumber, pageWidth, pageHeight, margin, unit)
            pages.add(bitmap)
        }

        fun startPage(continuation: Boolean) {
            bitmap = newPage(pageWidth, pageHeight)
            canvas = Canvas(bitmap)
            y = margin
            if (continuation) {
                drawContinuationHeader(canvas, margin, y, contentWidth, unit)
                y += CONTINUATION_HEADER * unit
                activeSection?.let { title ->
                    y = drawSectionTitle(canvas, title, activeSectionCount, margin, y, contentWidth, unit)
                }
            }
        }

        fun ensure(height: Float) {
            if (y + height > contentBottom) {
                finishPage()
                pageNumber++
                startPage(true)
            }
        }

        y = drawTitleBlock(canvas, report, margin, y, contentWidth, unit)
        y += 14f * unit
        y = drawSummaryCard(canvas, report, margin, y, contentWidth, unit)
        y += 16f * unit

        activeSection = "ASET"
        activeSectionCount = "${report.assets.size} aset"
        ensure(SECTION_TITLE * unit + ASSET_ROW * unit)
        y = drawSectionTitle(canvas, "ASET", activeSectionCount, margin, y, contentWidth, unit)
        if (report.assets.isEmpty()) {
            y = drawEmptyLine(canvas, "Belum ada aset pada portofolio ini.", margin, y, unit)
        } else {
            report.assets.forEach { asset ->
                ensure(ASSET_ROW * unit)
                y = drawAssetRow(canvas, asset, margin, y, contentWidth, unit)
            }
        }
        y += 10f * unit

        if (report.includesTransactions) {
            activeSection = "RIWAYAT TRANSAKSI"
            activeSectionCount = "${report.transactions.size} transaksi"
            ensure(SECTION_TITLE * unit + TRANSACTION_ROW * unit)
            y = drawSectionTitle(
                canvas,
                "RIWAYAT TRANSAKSI",
                activeSectionCount,
                margin,
                y,
                contentWidth,
                unit
            )
            if (report.transactions.isEmpty()) {
                y = drawEmptyLine(canvas, "Belum ada transaksi.", margin, y, unit)
            } else {
                report.transactions.forEach { transaction ->
                    ensure(TRANSACTION_ROW * unit)
                    y = drawTransactionRow(canvas, transaction, margin, y, contentWidth, unit)
                }
            }
        }

        finishPage()
        return pages
    }

    /**
     * Height needed to draw [report] as one continuous image, in pixels.
     * Used by the PNG exporter so a short report does not become a mostly
     * blank page. Every block has a fixed height, so no drawing pass is needed.
     */
    fun measureHeight(
        report: PortfolioReport,
        pageWidth: Int,
        baseWidth: Float = BASE_WIDTH
    ): Int {
        require(pageWidth > 0) { "Lebar halaman tidak valid." }
        require(baseWidth > 0f) { "Lebar dasar tidak valid." }

        val unit = pageWidth / baseWidth
        var height = MARGIN
        height += TITLE_BLOCK
        height += 14f
        height += SUMMARY_CARD
        height += 16f
        height += SECTION_TITLE
        height += if (report.assets.isEmpty()) {
            EMPTY_LINE
        } else {
            report.assets.size * ASSET_ROW
        }
        height += 10f
        if (report.includesTransactions) {
            height += SECTION_TITLE
            height += if (report.transactions.isEmpty()) {
                EMPTY_LINE
            } else {
                report.transactions.size * TRANSACTION_ROW
            }
        }
        height += FOOTER_SPACE
        height += MARGIN
        return kotlin.math.ceil(height * unit).toInt()
    }

    // ---------------- blocks ----------------

    private fun drawTitleBlock(
        canvas: Canvas,
        report: PortfolioReport,
        x: Float,
        top: Float,
        width: Float,
        unit: Float
    ): Float {
        var y = drawText(canvas, "SOCIALVEST", x, top, 9f * unit, BRAND, bold = true)
        y = drawText(canvas, "Laporan Portofolio", x, y + 2f * unit, 24f * unit, TEXT, bold = true)
        y = drawText(
            canvas,
            "Dibuat ${ReportTextRenderer.dateTime(report.generatedAtMillis)} WIB",
            x,
            y + 3f * unit,
            9.5f * unit,
            SECONDARY
        )
        y = drawText(
            canvas,
            ReportTextRenderer.ownerLabel(report),
            x,
            y + 1f * unit,
            9.5f * unit,
            SECONDARY
        )
        y += 8f * unit
        drawDivider(canvas, x, y, width)
        return y + 2f * unit
    }

    private fun drawSummaryCard(
        canvas: Canvas,
        report: PortfolioReport,
        x: Float,
        top: Float,
        width: Float,
        unit: Float
    ): Float {
        val height = SUMMARY_CARD * unit
        fillPaint.color = CARD
        canvas.drawRoundRect(
            RectF(x, top, x + width, top + height),
            14f * unit,
            14f * unit,
            fillPaint
        )

        val pad = 14f * unit
        var y = top + pad
        y = drawText(canvas, "NILAI PASAR", x + pad, y, 8.5f * unit, SECONDARY, bold = true)
        y = drawText(
            canvas,
            Money.format(report.totalValue),
            x + pad,
            y + 1f * unit,
            22f * unit,
            TEXT,
            bold = true
        )
        y += 5f * unit

        val gap = 10f * unit
        val columnWidth = (width - pad * 2f - gap) / 2f
        val leftX = x + pad
        val rightX = x + pad + columnWidth + gap

        val firstRowBottom = max(
            drawKeyValue(
                canvas,
                "Total modal",
                Money.format(report.totalCost),
                leftX,
                y,
                columnWidth,
                unit,
                TEXT
            ),
            drawKeyValue(
                canvas,
                "Unrealized P/L",
                plText(report.totalUnrealized, report.returnPercent),
                rightX,
                y,
                columnWidth,
                unit,
                plColor(report.totalUnrealized)
            )
        )

        val secondRowTop = firstRowBottom + 2f * unit
        drawKeyValue(
            canvas,
            "Return",
            Money.formatPercent(report.returnPercent) ?: "-",
            leftX,
            secondRowTop,
            columnWidth,
            unit,
            plColor(report.totalUnrealized)
        )
        drawKeyValue(
            canvas,
            "Realisasi P/L",
            Money.formatSigned(report.totalRealized),
            rightX,
            secondRowTop,
            columnWidth,
            unit,
            plColor(report.totalRealized)
        )

        return top + height
    }

    private fun drawSectionTitle(
        canvas: Canvas,
        title: String,
        countLabel: String?,
        x: Float,
        top: Float,
        width: Float,
        unit: Float
    ): Float {
        val bottom = drawText(canvas, title, x, top, 12f * unit, TEXT, bold = true)
        if (countLabel != null) {
            drawText(
                canvas,
                countLabel,
                x + width,
                top + 2f * unit,
                9f * unit,
                SECONDARY,
                align = Paint.Align.RIGHT
            )
        }
        val dividerY = bottom + 3f * unit
        drawDivider(canvas, x, dividerY, width)
        return dividerY + 5f * unit
    }

    private fun drawAssetRow(
        canvas: Canvas,
        asset: PortfolioReport.AssetLine,
        x: Float,
        top: Float,
        width: Float,
        unit: Float
    ): Float {
        val right = x + width
        val leftWidth = width * 0.58f
        val nameSize = 11.5f * unit
        val metaSize = 8.5f * unit

        drawText(
            canvas,
            ellipsize(asset.name, leftWidth, nameSize, bold = true),
            x,
            top,
            nameSize,
            TEXT,
            bold = true
        )
        drawText(
            canvas,
            Money.format(asset.marketValue),
            right,
            top,
            nameSize,
            TEXT,
            bold = true,
            align = Paint.Align.RIGHT
        )

        val meta = buildString {
            if (asset.ticker.isNotBlank()) append(asset.ticker).append(" · ")
            append(asset.category.reportLabel())
            append(" · ")
            append(Quantity.format(asset.quantity))
            append(" unit")
        }
        drawText(
            canvas,
            ellipsize(meta, leftWidth, metaSize),
            x,
            top + 14f * unit,
            metaSize,
            SECONDARY
        )
        drawText(
            canvas,
            plText(asset.unrealizedPl, asset.returnPercent),
            right,
            top + 14f * unit,
            metaSize,
            plColor(asset.unrealizedPl),
            align = Paint.Align.RIGHT
        )

        drawDivider(canvas, x, top + 27f * unit, width)
        return top + ASSET_ROW * unit
    }

    private fun drawTransactionRow(
        canvas: Canvas,
        transaction: PortfolioReport.TransactionLine,
        x: Float,
        top: Float,
        width: Float,
        unit: Float
    ): Float {
        val right = x + width
        val titleSize = 10f * unit
        val metaSize = 8.5f * unit

        val typeColor = when (transaction.type) {
            TransactionType.BUY -> GAIN
            TransactionType.SELL -> LOSS
        }
        drawText(
            canvas,
            "${ReportTextRenderer.date(transaction.dateMillis)} · ${transaction.type.name}",
            x,
            top,
            titleSize,
            typeColor,
            bold = true
        )
        drawText(
            canvas,
            Money.format(transaction.totalCents),
            right,
            top,
            titleSize,
            TEXT,
            bold = true,
            align = Paint.Align.RIGHT
        )

        val meta = "${transaction.assetName} · ${Quantity.format(transaction.quantity)} @ " +
            "${Money.format(transaction.pricePerUnit)} · Fee ${Money.format(transaction.fee)}"
        drawText(
            canvas,
            ellipsize(meta, width, metaSize),
            x,
            top + 13f * unit,
            metaSize,
            SECONDARY
        )

        drawDivider(canvas, x, top + 25f * unit, width)
        return top + TRANSACTION_ROW * unit
    }

    private fun drawEmptyLine(
        canvas: Canvas,
        text: String,
        x: Float,
        top: Float,
        unit: Float
    ): Float = drawText(canvas, text, x, top, 9.5f * unit, SECONDARY) + 6f * unit

    private fun drawFooter(
        canvas: Canvas,
        pageNumber: Int,
        pageWidth: Int,
        pageHeight: Int,
        margin: Float,
        unit: Float
    ) {
        val y = pageHeight - margin - 30f * unit
        drawDivider(canvas, margin, y, pageWidth - margin * 2f)
        drawText(
            canvas,
            "Harga memakai data tersimpan terakhir, bukan real-time.",
            margin,
            y + 5f * unit,
            8f * unit,
            SECONDARY
        )
        drawText(
            canvas,
            "Bukan nasihat keuangan.",
            margin,
            y + 15f * unit,
            8f * unit,
            SECONDARY
        )
        drawText(
            canvas,
            "Halaman $pageNumber",
            pageWidth - margin,
            y + 15f * unit,
            8f * unit,
            SECONDARY,
            align = Paint.Align.RIGHT
        )
    }

    private fun drawContinuationHeader(
        canvas: Canvas,
        x: Float,
        top: Float,
        width: Float,
        unit: Float
    ) {
        drawText(
            canvas,
            "Socialvest — Laporan Portofolio",
            x,
            top,
            9f * unit,
            SECONDARY,
            bold = true
        )
        drawDivider(canvas, x, top + 13f * unit, width)
    }

    // ---------------- helpers ----------------

    private fun drawKeyValue(
        canvas: Canvas,
        label: String,
        value: String,
        x: Float,
        top: Float,
        maxWidth: Float,
        unit: Float,
        valueColor: Int
    ): Float {
        val labelBottom = drawText(canvas, label, x, top, 8.5f * unit, SECONDARY)
        val valueSize = 11.5f * unit
        return drawText(
            canvas,
            ellipsize(value, maxWidth, valueSize, bold = true),
            x,
            labelBottom + 1f * unit,
            valueSize,
            valueColor,
            bold = true
        )
    }

    private fun drawText(
        canvas: Canvas,
        text: String,
        x: Float,
        top: Float,
        size: Float,
        color: Int,
        bold: Boolean = false,
        align: Paint.Align = Paint.Align.LEFT
    ): Float {
        textPaint.textSize = size
        textPaint.color = color
        textPaint.typeface = if (bold) BOLD else REGULAR
        textPaint.textAlign = align
        val metrics = textPaint.fontMetrics
        val baseline = top - metrics.ascent
        canvas.drawText(text, x, baseline, textPaint)
        return top + (metrics.descent - metrics.ascent)
    }

    private fun ellipsize(
        text: String,
        maxWidth: Float,
        size: Float,
        bold: Boolean = false
    ): String {
        textPaint.textSize = size
        textPaint.typeface = if (bold) BOLD else REGULAR
        return TextUtils.ellipsize(text, textPaint, maxWidth, TextUtils.TruncateAt.END).toString()
    }

    private fun drawDivider(canvas: Canvas, x: Float, y: Float, width: Float) {
        dividerPaint.color = DIVIDER
        canvas.drawLine(x, y, x + width, y, dividerPaint)
    }

    private fun newPage(width: Int, height: Int): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
            Canvas(bitmap).drawColor(Color.WHITE)
        }

    private fun plColor(value: Long): Int = when {
        value > 0L -> GAIN
        value < 0L -> LOSS
        else -> SECONDARY
    }

    private fun plText(value: Long, percent: java.math.BigDecimal?): String = buildString {
        append(Money.formatSigned(value))
        Money.formatPercent(percent)?.let { append(" (").append(it).append(")") }
    }

    private companion object {
        /** Width the layout was designed for; all dp values scale from here. */
        const val BASE_WIDTH = 360f

        const val MARGIN = 18f
        const val FOOTER_SPACE = 42f
        const val CONTINUATION_HEADER = 22f
        const val TITLE_BLOCK = 78f
        const val SUMMARY_CARD = 124f
        const val SECTION_TITLE = 22f
        const val ASSET_ROW = 33f
        const val TRANSACTION_ROW = 29f
        const val EMPTY_LINE = 18f

        val REGULAR: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        val BOLD: Typeface = Typeface.create("sans-serif", Typeface.BOLD)

        val TEXT = 0xFF101828.toInt()
        val SECONDARY = 0xFF5A6675.toInt()
        val DIVIDER = 0xFFE4E7EC.toInt()
        val CARD = 0xFFF2F6FA.toInt()
        val BRAND = 0xFF0F2C59.toInt()
        val GAIN = 0xFF12B76A.toInt()
        val LOSS = 0xFFF04438.toInt()
    }
}
