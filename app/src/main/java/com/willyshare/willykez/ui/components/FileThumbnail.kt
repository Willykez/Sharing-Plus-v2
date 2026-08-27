package com.willyshare.willykez.ui.components

import android.graphics.Bitmap
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.willyshare.willykez.ui.theme.SparkShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Category vocabularies differ between the media picker (plural) and history (singular) -
 *  this maps either into one icon so callers don't have to care which one they hold. */
fun iconForCategory(category: String): ImageVector = when (category.lowercase()) {
    "photos", "photo" -> Icons.Filled.Image
    "videos", "video" -> Icons.Filled.Movie
    "audio" -> Icons.Filled.Audiotrack
    "documents", "doc" -> Icons.Filled.Description
    "apps", "app" -> Icons.Filled.Apps
    "archive" -> Icons.Filled.FolderZip
    else -> Icons.Filled.InsertDriveFile
}

private fun isImageLike(category: String) = category.equals("photos", true) || category.equals("photo", true)
private fun isVideoLike(category: String) = category.equals("videos", true) || category.equals("video", true)

/**
 * A square thumbnail: real image for photos, a decoded video frame for videos, a plain
 * category icon otherwise. [source] is a content:// or file:// Uri string, or a plain path -
 * whatever [FileItemEntity.uri] / [TransferEntity.savedPath] / [TransferEntity.sourceUri] hold.
 * Tap selects; long-press previews (via [onPreview]) - mirrors the tap-vs-hold pattern from
 * Photos/Instagram the design brief calls out.
 */
@Composable
fun FileThumbnail(
    source: String?,
    category: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    selected: Boolean = false,
) {
    val shape = SparkShapes.small
    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
            .let {
                if (onClick != null || onLongClick != null) {
                    it.combinedClickable(onClick = { onClick?.invoke() }, onLongClick = onLongClick)
                } else it
            },
        contentAlignment = Alignment.Center,
    ) {
        when {
            source != null && isImageLike(category) -> AsyncImage(
                model = source, contentDescription = null,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
            source != null && isVideoLike(category) -> VideoThumbnail(source)
            else -> Icon(
                iconForCategory(category), contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp),
            )
        }
        if (selected) {
            Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), shape))
        }
    }
}

@Composable
private fun VideoThumbnail(source: String) {
    val context = LocalContext.current
    val bitmapState by produceState<Bitmap?>(initialValue = null, source) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(source)
                if (uri.scheme == "content" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    context.contentResolver.loadThumbnail(uri, android.util.Size(320, 320), null)
                } else {
                    val path = if (uri.scheme == "file") uri.path else source
                    path?.let { ThumbnailUtils.createVideoThumbnail(File(it), android.util.Size(320, 320), null) }
                }
            }.getOrNull()
        }
    }
    val bmp = bitmapState
    if (bmp != null) {
        androidx.compose.foundation.Image(
            bitmap = remember(bmp) { bmp.asImageBitmap() },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        Icon(Icons.Filled.Movie, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
    }
}

/** Full-screen preview sheet triggered by a long-press - photos/videos get the real media,
 *  everything else gets a large icon plus an "Open with…" affordance the caller wires up. */
@Composable
fun FilePreviewOverlay(
    source: String,
    category: String,
    name: String,
    onDismiss: () -> Unit,
    onOpenWith: (() -> Unit)? = null,
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        val noRipple = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.92f))
                .clickable(interactionSource = noRipple, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            when {
                isImageLike(category) -> AsyncImage(
                    model = source, contentDescription = name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                )
                isVideoLike(category) -> Box(modifier = Modifier.size(280.dp)) { VideoThumbnail(source) }
                else -> androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        iconForCategory(category), contentDescription = null,
                        tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(64.dp),
                    )
                    androidx.compose.foundation.layout.Spacer(Modifier.size(12.dp))
                    androidx.compose.material3.Text(name, color = androidx.compose.ui.graphics.Color.White)
                    if (onOpenWith != null) {
                        androidx.compose.foundation.layout.Spacer(Modifier.size(16.dp))
                        androidx.compose.material3.TextButton(onClick = onOpenWith) {
                            androidx.compose.material3.Text("Open with\u2026")
                        }
                    }
                }
            }
        }
    }
}

