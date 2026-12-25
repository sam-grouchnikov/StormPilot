package com.example.stormpilot.features.ai.ui.chat

import android.content.Context
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal fun createChatCameraPhoto(context: Context): Uri {
    val folder = File(context.cacheDir, "chat-photos").apply { mkdirs() }
    val photo = File.createTempFile("capture-", ".jpg", folder)
    return FileProvider.getUriForFile(context, "${context.packageName}.chatphotos", photo)
}

internal fun deleteChatCameraPhotos(context: Context, photos: List<Uri>) {
    val authority = "${context.packageName}.chatphotos"
    photos.forEach { photo ->
        // Picked images belong to the user's library. Only delete files created by our camera flow.
        if (photo.authority == authority) context.contentResolver.delete(photo, null, null)
    }
}

@Composable
internal fun ChatPhotoStrip(
    photos: List<Uri>,
    modifier: Modifier = Modifier,
    onRemove: ((Uri) -> Unit)? = null,
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        photos.forEach { photo ->
            val context = LocalContext.current
            val bitmap by produceState<ImageBitmap?>(null, photo) {
                value = withContext(Dispatchers.IO) {
                    runCatching {
                        val source = ImageDecoder.createSource(context.contentResolver, photo)
                        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                            val sample = (maxOf(info.size.width, info.size.height) / 256).coerceAtLeast(1)
                            decoder.setTargetSampleSize(sample)
                        }.asImageBitmap()
                    }.getOrNull()
                }
            }
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center,
            ) {
                val preview = bitmap
                if (preview == null) {
                    Icon(Icons.Outlined.Image, contentDescription = "Attached photo")
                } else {
                    Image(
                        bitmap = preview,
                        contentDescription = "Attached photo",
                        modifier = Modifier.matchParentSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
                if (onRemove != null) {
                    FilledIconButton(
                        onClick = { onRemove(photo) },
                        modifier = Modifier.padding(end = 4.dp, top = 4.dp).align(Alignment.TopEnd).size(16.dp),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove photo", modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}
