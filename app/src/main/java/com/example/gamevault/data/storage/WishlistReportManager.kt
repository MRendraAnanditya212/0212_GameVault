package com.example.gamevault.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.example.gamevault.data.wishlist.WishlistItemDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class WishlistReportFile(val file: File, val modifiedAt: Long, val sizeBytes: Long)
data class PdfPagePreview(val bitmap: Bitmap, val pageIndex: Int, val pageCount: Int)

class WishlistReportManager(context: Context) {
    private val reportDirectory = File(context.applicationContext.filesDir, "reports")

    suspend fun export(items: List<WishlistItemDto>, gamerTag: String): WishlistReportFile = withContext(Dispatchers.IO) {
        check(reportDirectory.exists() || reportDirectory.mkdirs()) { "Folder laporan tidak dapat dibuat." }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val reportFile = File(reportDirectory, "GV_Wishlist_Report_$stamp.pdf")
        val pdf = PdfDocument()
        try {
            var pageNumber = 1
            var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            var canvas = page.canvas
            var y = drawHeader(canvas, gamerTag, items.size, continued = false)
            val titlePaint = paint(16f, Color.rgb(15, 23, 42), Typeface.BOLD)
            val bodyPaint = paint(11f, Color.rgb(51, 65, 85), Typeface.NORMAL)
            val metaPaint = paint(10f, Color.rgb(15, 118, 110), Typeface.BOLD)
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 232, 240); strokeWidth = 1f }

            items.forEachIndexed { index, item ->
                val titleLines = wrap("${index + 1}. ${item.gameTitle}", titlePaint, CONTENT_WIDTH)
                val noteLines = wrap("Catatan: ${item.notes?.takeIf(String::isNotBlank) ?: "—"}", bodyPaint, CONTENT_WIDTH)
                val blockHeight = titleLines.size * 21 + 36 + noteLines.size * 15 + 14
                if (y + blockHeight > PAGE_HEIGHT - MARGIN) {
                    pdf.finishPage(page)
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, ++pageNumber).create())
                    canvas = page.canvas
                    y = drawHeader(canvas, gamerTag, items.size, continued = true)
                }
                titleLines.forEach { line -> canvas.drawText(line, MARGIN, y, titlePaint); y += 21 }
                val metacritic = item.metacriticScore?.toString() ?: "TBD"
                canvas.drawText("${item.priority}   •   Rilis: ${item.releasedDate ?: "TBA"}   •   Metacritic: $metacritic", MARGIN, y, metaPaint)
                y += 18
                noteLines.forEach { line -> canvas.drawText(line, MARGIN, y, bodyPaint); y += 15 }
                y += 10
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
                y += 16
            }
            pdf.finishPage(page)
            FileOutputStream(reportFile).use(pdf::writeTo)
            WishlistReportFile(reportFile, reportFile.lastModified(), reportFile.length())
        } catch (error: Throwable) {
            reportFile.delete()
            throw error
        } finally {
            pdf.close()
        }
    }

    suspend fun listReports(): List<WishlistReportFile> = withContext(Dispatchers.IO) {
        reportDirectory.listFiles { file -> file.isFile && file.extension.equals("pdf", true) }
            .orEmpty()
            .sortedByDescending(File::lastModified)
            .map { WishlistReportFile(it, it.lastModified(), it.length()) }
    }

    suspend fun render(file: File, pageIndex: Int): PdfPagePreview = withContext(Dispatchers.IO) {
        val allowedPath = reportDirectory.canonicalPath + File.separator
        require(file.canonicalPath.startsWith(allowedPath) && file.isFile && file.extension.equals("pdf", true)) {
            "Berkas laporan tidak valid."
        }
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).let { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                require(pageIndex in 0 until renderer.pageCount) { "Halaman PDF tidak ditemukan." }
                renderer.openPage(pageIndex).use { page ->
                    val bitmap = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    PdfPagePreview(bitmap, pageIndex, renderer.pageCount)
                }
            }
        }
    }

    private fun drawHeader(canvas: android.graphics.Canvas, gamerTag: String, count: Int, continued: Boolean): Float {
        val title = paint(21f, Color.rgb(15, 118, 110), Typeface.BOLD)
        val body = paint(10f, Color.rgb(71, 85, 105), Typeface.NORMAL)
        canvas.drawText("LAPORAN WISHLIST GAMEVAULT", MARGIN, 54f, title)
        canvas.drawText("Gamer: $gamerTag   •   Cetak: ${SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date())}", MARGIN, 78f, body)
        canvas.drawText("Total backlog: $count game${if (continued) "   •   Lanjutan" else ""}", MARGIN, 97f, body)
        canvas.drawLine(MARGIN, 113f, PAGE_WIDTH - MARGIN, 113f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 118, 110); strokeWidth = 2f
        })
        return 139f
    }

    private fun wrap(text: String, paint: Paint, maxWidth: Int): List<String> {
        val result = mutableListOf<String>()
        var remaining = text.trim()
        while (remaining.isNotEmpty()) {
            val count = paint.breakText(remaining, true, maxWidth.toFloat(), null).coerceAtLeast(1)
            var end = count.coerceAtMost(remaining.length)
            if (end < remaining.length) {
                val space = remaining.lastIndexOf(' ', end)
                if (space > 0) end = space
            }
            result += remaining.substring(0, end).trim()
            remaining = remaining.substring(end).trimStart()
        }
        return result.ifEmpty { listOf("") }
    }

    private fun paint(size: Float, color: Int, style: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = Typeface.create("sans-serif", style)
    }

    companion object {
        private const val PAGE_WIDTH = 595
        private const val PAGE_HEIGHT = 842
        private const val MARGIN = 40f
        private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN.toInt() * 2
    }
}
