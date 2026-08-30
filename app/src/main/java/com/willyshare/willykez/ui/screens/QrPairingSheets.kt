@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.willyshare.willykez.ui.screens

import android.graphics.ImageFormat
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.accompanist.permissions.rememberPermissionState
import com.google.zxing.BinaryBitmap
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.common.HybridBinarizer
import com.willyshare.willykez.net.QrPairing
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.cameraPermission
import com.willyshare.willykez.ui.discoveryPermissions
import com.willyshare.willykez.ui.theme.ReadoutStyle
import com.willyshare.willykez.ui.theme.SparkShapes
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun MyQrBottomSheet(viewModel: PulseViewModel, onDismiss: () -> Unit) {
    val payload by viewModel.myQrPayload.collectAsState()
    val highSpeedMode by viewModel.highSpeedMode.collectAsState()
    val fastConnectStatus by viewModel.fastConnectStatus.collectAsState()
    val isFastConnectSupported = viewModel.isFastConnectSupported

    // Wi-Fi Direct group creation (what actually backs this QR code) needs the same
    // permissions Send's discovery does. PulseViewModel builds the very first QR at ViewModel
    // init, well before the person has ever seen a permission prompt - so that first attempt
    // reliably fails permission-less and the failure just sits there, since nothing else was
    // re-triggering it. Requesting here and refreshing once granted actually retries it with
    // permission this time, instead of leaving that stale first failure on screen forever.
    val permState = rememberMultiplePermissionsState(discoveryPermissions)
    androidx.compose.runtime.LaunchedEffect(permState.allPermissionsGranted) {
        if (permState.allPermissionsGranted) viewModel.refreshMyQrPayload()
    }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (!permState.allPermissionsGranted) permState.launchMultiplePermissionRequest()
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Scan to receive", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Have them open Sharing Plus and scan this",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            androidx.compose.foundation.layout.Spacer(Modifier.height(20.dp))

            Box(
                modifier = Modifier
                    .size(240.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, SparkShapes.large),
                contentAlignment = Alignment.Center,
            ) {
                val code = payload
                if (code != null) {
                    val bitmap = remember(code) { QrPairing.generateQrBitmap(code, 512) }
                    Image(
                        bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                        contentDescription = "QR code",
                        modifier = Modifier.size(200.dp),
                    )
                } else {
                    CircularProgressIndicator()
                }
            }

            androidx.compose.foundation.layout.Spacer(Modifier.height(20.dp))

            if (isFastConnectSupported) {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.foundation.layout.Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("High-speed mode", style = MaterialTheme.typography.bodyMedium)
                    }
                    Switch(checked = highSpeedMode, onCheckedChange = { viewModel.setHighSpeedMode(it) })
                }
            }
            when {
                !permState.allPermissionsGranted -> Text(
                    "Nearby-device permission is needed for fast pairing - the plain QR code above still works without it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                else -> fastConnectStatus?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Presented as a centered dialog rather than a bottom sheet - unlike [MyQrBottomSheet] (a
 *  passive code to glance at, which suits a sheet), this screen is an active camera viewfinder
 *  the person is actively pointing and watching, so a focused floating dialog with a clear
 *  close affordance reads better than something anchored to the bottom edge. */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun ScanQrDialog(viewModel: PulseViewModel, onDismiss: () -> Unit, onScanned: () -> Unit) {
    val cameraPerm = rememberPermissionState(cameraPermission.first())
    var error by remember { mutableStateOf<String?>(null) }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        androidx.compose.material3.Surface(
            modifier = Modifier.fillMaxWidth(0.94f).padding(vertical = 40.dp),
            shape = SparkShapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Scan their code", style = MaterialTheme.typography.headlineSmall)
                    androidx.compose.material3.IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }
                androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))

                if (!cameraPerm.status.isGranted) {
                    Text(
                        "Camera access is needed to scan",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                    androidx.compose.material3.Button(onClick = { cameraPerm.launchPermissionRequest() }) {
                        Text("Allow camera")
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(SparkShapes.large)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest, SparkShapes.large),
                    ) {
                        QrScannerView(
                            onDecoded = { raw ->
                                if (viewModel.applyScannedPayload(raw)) {
                                    onScanned()
                                } else {
                                    error = "That code isn't a Sharing Plus code"
                                }
                            },
                        )
                    }
                    error?.let {
                        androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
                androidx.compose.foundation.layout.Spacer(Modifier.height(4.dp))
            }
        }
    }
}

/** CameraX preview + an ImageAnalysis pass that decodes each luminance frame with zxing's
 *  bare QRCodeReader - there's no ML Kit / CameraX-barcode helper in this project's
 *  dependencies, only raw zxing-core, so the YUV -> luminance -> BinaryBitmap plumbing is
 *  done by hand here rather than assuming a higher-level scanning API exists. */
@Composable
private fun QrScannerView(onDecoded: (String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasDecoded by remember { mutableStateOf(false) }

    AndroidView(
        modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(SparkShapes.large),
        factory = { ctx ->
            // SurfaceView (PreviewView's default backing) punches through the normal View
            // hierarchy and ignores Compose's clip/rounded-corner modifiers entirely - that's
            // why the feed was bleeding past the dialog's rounded corners. TextureView-based
            // COMPATIBLE mode draws like a regular View and respects the clip on the Box below.
            val previewView = PreviewView(ctx).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            }
            val executor = Executors.newSingleThreadExecutor()
            val reader = QRCodeReader()

            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            providerFuture.addListener({
                val provider = providerFuture.get()
                val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                    .build()
                analysis.setAnalyzer(executor) { imageProxy ->
                    if (!hasDecoded) decodeFrame(imageProxy, reader) { text ->
                        hasDecoded = true
                        previewView.post { onDecoded(text) }
                    }
                    imageProxy.close()
                }
                try {
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                } catch (_: Exception) {
                }
            }, androidx.core.content.ContextCompat.getMainExecutor(ctx))

            previewView
        },
    )
}

private fun decodeFrame(imageProxy: ImageProxy, reader: QRCodeReader, onText: (String) -> Unit) {
    if (imageProxy.format != ImageFormat.YUV_420_888) return
    val buffer = imageProxy.planes[0].buffer
    val data = ByteArray(buffer.remaining())
    buffer.get(data)
    val source = PlanarYUVLuminanceSource(
        data, imageProxy.width, imageProxy.height, 0, 0, imageProxy.width, imageProxy.height, false
    )
    val bitmap = BinaryBitmap(HybridBinarizer(source))
    try {
        val result = reader.decode(bitmap)
        onText(result.text)
    } catch (_: NotFoundException) {
        // No code in this frame - normal, just try the next one.
    } catch (_: Exception) {
    } finally {
        reader.reset()
    }
}
