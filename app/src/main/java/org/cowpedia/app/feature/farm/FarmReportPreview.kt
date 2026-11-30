package org.cowpedia.app.feature.farm

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentResolver
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.cowpedia.app.R

private data class RenderedReportPage(val bitmap: Bitmap, val count: Int)

private suspend fun renderPage(resolver: ContentResolver, uri: Uri, index: Int) =
    withContext(Dispatchers.IO) {
        val file = resolver.openFileDescriptor(uri, "r") ?: throw IOException("Report unavailable")
        val renderer = try {
            PdfRenderer(file)
        } catch (failure: Exception) {
            file.close()
            throw failure
        }
        renderer.use { pdf ->
            pdf.openPage(index).use { page ->
                val width = 900
                val height = width * page.height / page.width
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                RenderedReportPage(bitmap, pdf.pageCount)
            }
        }
    }

@Composable
internal fun FarmReportPreview(uri: Uri, close: () -> Unit) {
    val context = LocalContext.current
    var index by rememberSaveable(uri) { mutableIntStateOf(0) }
    var shareFailed by rememberSaveable(uri) { mutableStateOf(false) }
    var zoomed by rememberSaveable(uri) { mutableStateOf(false) }
    val shareLabel = stringResource(R.string.share_farm_report)
    val preview by produceState<Result<RenderedReportPage>?>(null, uri, index) {
        value = null
        value = try {
            Result.success(renderPage(context.contentResolver, uri, index))
        } catch (failure: IOException) {
            Result.failure(failure)
        } catch (failure: SecurityException) {
            Result.failure(failure)
        } catch (failure: IllegalArgumentException) {
            Result.failure(failure)
        }
    }
    val page = preview?.getOrNull()
    Dialog(onDismissRequest = close) {
        Surface(shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.farm_report_preview), Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge)
                    TextButton({ zoomed = !zoomed }, enabled = page != null) {
                        Text(stringResource(if (zoomed) R.string.farm_report_fit else R.string.farm_report_zoom))
                    }
                }
                Box(
                    Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 410.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        page != null -> key(index, zoomed) {
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                val pageWidth = if (zoomed) maxWidth * 2f else maxWidth
                                Row(Modifier.horizontalScroll(rememberScrollState())) {
                                    Column(Modifier.width(pageWidth).verticalScroll(rememberScrollState())) {
                                        Image(
                                            page.bitmap.asImageBitmap(),
                                            stringResource(R.string.farm_report_page, index + 1, page.count),
                                            modifier = Modifier.fillMaxWidth()
                                                .aspectRatio(page.bitmap.width.toFloat() / page.bitmap.height)
                                        )
                                    }
                                }
                            }
                        }
                        preview == null -> CircularProgressIndicator(Modifier.padding(24.dp))
                        else -> Text(stringResource(R.string.farm_report_preview_failed))
                    }
                }
                if (page != null && page.count > 1) Row(
                    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton({ index-- }, enabled = index > 0) { Text(stringResource(R.string.farm_report_previous)) }
                    Text(stringResource(R.string.farm_report_page, index + 1, page.count))
                    TextButton({ index++ }, enabled = index + 1 < page.count) { Text(stringResource(R.string.farm_report_next)) }
                }
                if (shareFailed) Text(stringResource(R.string.farm_report_share_failed), color = MaterialTheme.colorScheme.error)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(close) { Text(stringResource(R.string.close)) }
                    TextButton(onClick = {
                        val share = Intent(Intent.ACTION_SEND).setType("application/pdf")
                            .putExtra(Intent.EXTRA_STREAM, uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        share.clipData = ClipData.newUri(context.contentResolver, "CowPedia", uri)
                        try {
                            context.startActivity(Intent.createChooser(share, shareLabel))
                            shareFailed = false
                        } catch (_: ActivityNotFoundException) {
                            shareFailed = true
                        }
                    }, enabled = page != null) { Text(shareLabel) }
                }
            }
        }
    }
}
