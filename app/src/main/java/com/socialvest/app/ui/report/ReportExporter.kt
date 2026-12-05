package com.socialvest.app.ui.report

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.socialvest.app.R
import com.socialvest.app.domain.report.PortfolioReport
import com.socialvest.app.domain.report.ReportFileName
import com.socialvest.app.domain.report.ReportFormat
import com.socialvest.app.domain.report.ReportTextRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Writes reports into `cacheDir/reports/` and exposes them through a
 * [FileProvider], so sharing and "save as" work on every supported Android
 * version without asking for a storage permission.
 */
class ReportExporter(private val context: Context) {

    suspend fun export(report: PortfolioReport, format: ReportFormat): List<File> =
        withContext(Dispatchers.Default) {
            val directory = reportDirectory()
            // A previous export is never needed once a new one starts.
            directory.listFiles()?.forEach { it.delete() }

            when (format) {
                ReportFormat.TEXT -> listOf(writeText(report, directory))
                ReportFormat.PDF -> listOf(writePdf(report, directory))
                ReportFormat.IMAGE -> writeImages(report, directory)
            }
        }

    /** Intent that opens the system share sheet with every generated file. */
    fun shareIntent(files: List<File>, format: ReportFormat): Intent {
        val uris = ArrayList(files.map(::uriFor))
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = format.mimeType
                putExtra(Intent.EXTRA_STREAM, uris.first())
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = format.mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            }
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(intent, context.getString(R.string.report_share_chooser))
    }

    /** Writes a cached report to a destination chosen through the SAF dialog. */
    suspend fun copyTo(file: File, destination: Uri) = withContext(Dispatchers.IO) {
        val output = context.contentResolver.openOutputStream(destination)
            ?: throw IllegalStateException(context.getString(R.string.report_save_error))
        output.use { stream ->
            file.inputStream().use { input -> input.copyTo(stream) }
        }
    }

    private fun writeText(report: PortfolioReport, directory: File): File {
        val file = File(directory, ReportFileName.build(report, ReportFormat.TEXT))
        file.writeText(ReportTextRenderer.render(report), Charsets.UTF_8)
        return file
    }

    private fun writePdf(report: PortfolioReport, directory: File): File {
        val file = File(directory, ReportFileName.build(report, ReportFormat.PDF))
        val painter = ReportPainter()
        val pages = painter.renderPages(
            report = report,
            pageWidth = PDF_WIDTH * PDF_SCALE,
            pageHeight = PDF_HEIGHT * PDF_SCALE,
            baseWidth = PDF_BASE_WIDTH
        )

        val document = PdfDocument()
        try {
            pages.forEachIndexed { index, bitmap ->
                val info = PdfDocument.PageInfo.Builder(PDF_WIDTH, PDF_HEIGHT, index + 1).create()
                val page = document.startPage(info)
                page.canvas.drawBitmap(
                    bitmap,
                    null,
                    Rect(0, 0, PDF_WIDTH, PDF_HEIGHT),
                    Paint(Paint.FILTER_BITMAP_FLAG)
                )
                document.finishPage(page)
                bitmap.recycle()
            }
            FileOutputStream(file).use { document.writeTo(it) }
        } finally {
            document.close()
        }
        return file
    }

    private fun writeImages(report: PortfolioReport, directory: File): List<File> {
        val painter = ReportPainter()
        val measured = painter.measureHeight(report, PNG_WIDTH)
        val pageHeight = if (measured <= PNG_MAX_HEIGHT) measured else PNG_HEIGHT
        val pages = painter.renderPages(report, PNG_WIDTH, pageHeight)
        return pages.mapIndexed { index, bitmap ->
            val file = File(
                directory,
                ReportFileName.build(report, ReportFormat.IMAGE, index, pages.size)
            )
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            file
        }
    }

    private fun reportDirectory(): File =
        File(context.cacheDir, REPORT_DIRECTORY).apply { mkdirs() }

    private fun uriFor(file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    private companion object {
        const val REPORT_DIRECTORY = "reports"

        // A4 at 72 dpi, rendered at 2x for crisp text before being placed on the page.
        const val PDF_WIDTH = 595
        const val PDF_HEIGHT = 842
        const val PDF_SCALE = 2

        // A4 is much wider than a phone, so text is laid out against a wider
        // logical canvas; otherwise 12sp body text would print at ~19pt.
        const val PDF_BASE_WIDTH = 720f

        // Taller than A4 so a normal portfolio fits on a single shareable image.
        const val PNG_WIDTH = 1080
        const val PNG_HEIGHT = 2200
        const val PNG_MAX_HEIGHT = 6000
    }
}
