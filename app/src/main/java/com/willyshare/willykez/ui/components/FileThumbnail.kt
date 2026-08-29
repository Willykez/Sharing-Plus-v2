package com.willyshare.willykez.ui.components

import android.graphics.Bitmap
import android.media.MediaPlayer
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.willyshare.willykez.ui.theme.SparkShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
private fun isAudioLike(category: String) = category.equals("audio", true)
private fun isAppLike(category: String) = category.equals("apps", true) || category.equals("app", true)

/**
 * A square thumbnail: real image for photos, a decoded video frame for videos, an extracted
 * app icon for Apps, a plain category icon otherwise. [source] is whatever the caller's
 * [com.willyshare.willykez.data.FileItemEntity.displaySource]/`savedPath`/`sourceUri` holds -
 * for Apps specifically this is the cached icon PNG, not the .apk itself (see
 * `FileItemEntity.thumbnailUri`'s doc comment for why those are kept separate).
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
            source != null && isVideoLike(category) -> VideoFrameThumbnail(source)
            // Apps get a smaller, padded, Fit-scaled render rather than Crop - an app icon is
            // a single small square asset, cropping it edge-to-edge would zoom into it oddly
            // the way a photo never does. Also needs its own decode-failure fallback (unlike
            // Photos/Videos, source here isn't guaranteed to actually BE an image - the picker
            // passes an extracted icon PNG, but the raw folder browser has no icon to extract
            // and passes the .apk file itself, which Coil simply can't decode as an image).
            source != null && isAppLike(category) -> AppIconThumbnail(source, category)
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
private fun AppIconThumbnail(source: String, category: String) {
    var failed by remember(source) { mutableStateOf(false) }
    if (failed) {
        Icon(iconForCategory(category), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
    } else {
        AsyncImage(
            model = source, contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(6.dp),
            onError = { failed = true },
        )
    }
}

@Composable
private fun VideoFrameThumbnail(source: String) {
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
        Image(
            bitmap = remember(bmp) { bmp.asImageBitmap() },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        Icon(Icons.Filled.Movie, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
    }
}

/**
 * Preview triggered by a long-press - a compact windowed dialog, not a full black screen. A
 * [Dialog] already draws the platform's own dim scrim behind its content; the old version
 * additionally painted its own near-opaque full-screen black rectangle *inside* that, which is
 * what made it read as one giant black screen instead of a normal floating dialog. Photos show
 * the real image, videos and audio get a small transport (play/pause, seek) instead of a
 * static icon, everything else gets an icon, name, and an optional "Open with" action.
 */
@Composable
fun FilePreviewOverlay(
    source: String,
    category: String,
    name: String,
    onDismiss: () -> Unit,
    onOpenWith: (() -> Unit)? = null,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.9f).padding(vertical = 40.dp),
            shape = SparkShapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        name, style = MaterialTheme.typography.titleMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
                }
                Spacer(Modifier.height(8.dp))

                when {
                    isImageLike(category) -> AsyncImage(
                        model = source, contentDescription = name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).clip(SparkShapes.large),
                    )
                    isVideoLike(category) -> VideoMiniPlayer(
                        source, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(SparkShapes.large),
                    )
                    isAudioLike(category) -> AudioMiniPlayer(source, name)
                    else -> Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            iconForCategory(category), contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(64.dp),
                        )
                        if (onOpenWith != null) {
                            Spacer(Modifier.height(16.dp))
                            TextButton(onClick = onOpenWith) { Text("Open with\u2026") }
                        }
                    }
                }
            }
        }
    }
}

/** Built on the platform's own [VideoView] + [MediaController] rather than a new player
 *  dependency - free play/pause/seek transport with no added library. */
@Composable
private fun VideoMiniPlayer(source: String, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier.background(androidx.compose.ui.graphics.Color.Black),
        factory = { ctx ->
            VideoView(ctx).apply {
                val controller = MediaController(ctx)
                controller.setAnchorView(this)
                setMediaController(controller)
                setVideoURI(Uri.parse(source))
                setOnPreparedListener { player -> player.isLooping = false; start() }
            }
        },
    )
}

/** No platform widget equivalent to VideoView exists for audio, so this is a small hand-rolled
 *  transport: play/pause, a seek [Slider], and elapsed/total time - built on the plain SDK
 *  [MediaPlayer] rather than adding a new player dependency for one preview screen. */
@Composable
private fun AudioMiniPlayer(source: String, name: String) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }
    var isReady by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableFloatStateOf(0f) }

    val player = remember {
        MediaPlayer().apply {
            try {
                setDataSource(context, Uri.parse(source))
                setOnPreparedListener {
                    isReady = true
                    durationMs = it.duration
                    it.start()
                    isPlaying = true
                }
                setOnCompletionListener { isPlaying = false }
                prepareAsync()
            } catch (_: Exception) {
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose { try { player.release() } catch (_: Exception) {} }
    }
    LaunchedEffect(isPlaying, isReady) {
        while (isPlaying && isReady) {
            positionMs = try { player.currentPosition.toFloat() } catch (_: Exception) { positionMs }
            delay(300)
        }
    }

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(72.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), SparkShapes.large),
            contentAlignment = Alignment.Center,
        ) {
            if (!isReady) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Filled.Audiotrack, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Slider(
            value = if (durationMs > 0) positionMs.coerceIn(0f, durationMs.toFloat()) else 0f,
            onValueChange = { v ->
                positionMs = v
                try { player.seekTo(v.toInt()) } catch (_: Exception) {}
            },
            valueRange = 0f..(durationMs.takeIf { it > 0 } ?: 1).toFloat(),
            enabled = isReady,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween) {
            Text(formatMillis(positionMs.toInt()), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatMillis(durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
        IconButton(
            onClick = {
                if (!isReady) return@IconButton
                try {
                    if (isPlaying) player.pause() else player.start()
                    isPlaying = !isPlaying
                } catch (_: Exception) {}
            },
            modifier = Modifier
                .size(48.dp)
                .background(MaterialTheme.colorScheme.primary, androidx.compose.foundation.shape.CircleShape),
        ) {
            Icon(
                if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

private fun formatMillis(ms: Int): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
