package org.cowpedia.app.data.farm

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class FarmReportLabels(val title: String, val tag: String, val recent: String, val empty: String)

internal class FarmReportService(private val context: Context) {
    suspend fun create(report: FarmReport, labels: FarmReportLabels, locale: Locale): Uri = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "farm-reports").apply { mkdirs() }
        directory.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000 }
            ?.forEach { it.delete() }
        val file = File.createTempFile("CowPedia-", ".pdf", directory)
        val formats = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
        val doc = PdfDocument()
        try {
            var index = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, index).create())
            var y = 42f
            fun nextPage() {
                doc.finishPage(page)
                index++
                page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, index).create())
                y = 42f
            }
            fun text(value: String, size: Float = 12f, strong: Boolean = false) {
                val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = size
                    color = if (strong) Color.rgb(30, 83, 62) else Color.rgb(20, 36, 28)
                    typeface = if (strong) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    textLocale = locale
                }
                val block = StaticLayout.Builder.obtain(value, 0, value.length, paint, 511)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
                var line = 0
                while (line < block.lineCount) {
                    val top = block.getLineTop(line)
                    if (y + block.getLineBottom(line) - top > 798f) nextPage()
                    var end = line + 1
                    while (end < block.lineCount && y + block.getLineBottom(end) - top <= 798f) end++
                    val height = block.getLineBottom(end - 1) - top
                    page.canvas.save()
                    page.canvas.clipRect(42f, y, 553f, y + height)
                    page.canvas.translate(42f, y - top)
                    block.draw(page.canvas)
                    page.canvas.restore()
                    y += height + 9f
                    line = end
                }
            }
            fun image(bytes: ByteArray?) {
                if (bytes == null) return
                val picture = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return
                try {
                    val scale = minOf(248f / picture.width, 150f / picture.height, 1f)
                    val height = picture.height * scale
                    if (y + height > 798f) nextPage()
                    page.canvas.drawBitmap(picture, null, RectF(42f, y, 42f + picture.width * scale, y + height),
                        Paint(Paint.FILTER_BITMAP_FLAG))
                    y += height + 12f
                } finally {
                    picture.recycle()
                }
            }
            text("CowPedia", 12f, true)
            text(labels.title, 25f, true)
            text(report.profile.title, 18f, true)
            text(labels.tag)
            image(report.profile.photoId?.let(report.photos::get))
            text(labels.recent, 15f, true)
            if (report.observations.isEmpty()) text(labels.empty)
            for (observation in report.observations) {
                if (y > 730f) nextPage()
                text(formats.format(Date(observation.createdAt)), 11f, true)
                text(observation.note)
                image(observation.photoId?.let(report.photos::get))
            }
            doc.finishPage(page)
            file.outputStream().use(doc::writeTo)
            FileProvider.getUriForFile(context, context.packageName + ".updates", file)
        } catch (failure: Exception) {
            file.delete()
            throw failure
        } finally {
            doc.close()
        }
    }
}
