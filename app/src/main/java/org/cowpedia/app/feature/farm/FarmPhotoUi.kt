package org.cowpedia.app.feature.farm

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.cowpedia.app.R
import org.cowpedia.app.data.farm.FarmStorageException

@Composable
internal fun StoredFarmPhoto(id: String, photo: suspend (String) -> ByteArray?, modifier: Modifier, maxDimension: Int = 1200) {
    val bytes by produceState<ByteArray?>(null, id) {
        value = try { photo(id) } catch (_: FarmStorageException) { null }
    }
    FarmImage(bytes, modifier, maxDimension = maxDimension)
}

@Composable
internal fun FarmImage(bytes: ByteArray?, modifier: Modifier, scale: ContentScale = ContentScale.Fit, maxDimension: Int = 1200) {
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, bytes, maxDimension) {
        value = withContext(Dispatchers.Default) {
            bytes?.let {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(it, 0, it.size, bounds)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxDimension * 2) sample *= 2
                BitmapFactory.decodeByteArray(it, 0, it.size, BitmapFactory.Options().apply { inSampleSize = sample })
                    ?.asImageBitmap()
            }
        }
    }
    bitmap?.let {
        Image(it, stringResource(R.string.farm_photo), modifier.clip(RoundedCornerShape(12.dp)), contentScale = scale)
    }
}

@Composable
internal fun PhotoAttachment(
    draft: ByteArray?, saved: String? = null, photo: suspend (String) -> ByteArray?,
    reading: Boolean, failed: Boolean, enabled: Boolean, select: (Uri) -> Unit, remove: () -> Unit
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) select(uri)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val preview = Modifier.fillMaxWidth().height(110.dp)
        if (draft != null) FarmImage(draft, preview)
        else if (saved != null) StoredFarmPhoto(saved, photo, preview)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }, enabled = enabled && !reading) {
                Text(stringResource(if (draft == null && saved == null) R.string.add_farm_photo else R.string.change_farm_photo))
            }
            if (draft != null || saved != null) TextButton(remove, enabled = enabled && !reading) {
                Text(stringResource(R.string.remove_farm_photo))
            }
        }
        if (reading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (failed) Text(stringResource(R.string.farm_photo_error), color = MaterialTheme.colorScheme.error)
    }
}
