@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.willyshare.willykez.ui.screens

import android.graphics.ImageFormat
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.accompanist.permissions.rememberPermissionState
import com.google.zxing.BinaryBitmap
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.willyshare.willykez.net.QrPairing
import com.willyshare.willykez.ui.PulseViewModel
import com.willyshare.willykez.ui.PulseViewModel.QrGroupState
import com.willyshare.willykez.ui.cameraPermission
import com.willyshare.willykez.ui.components.StatusPill
import com.willyshare.willykez.ui.discoveryPermissions
import com.willyshare.willykez.ui.theme.BeaconColors
import com.willyshare.willykez.ui.theme.SparkShapes
import com.willyshare.willykez.util.WifiEnableHelper
import java.util.concurrent.Executors

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun MyQrBottomSheet(viewModel: PulseViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val payload by viewModel.myQrPayload.collectAsState()
    val qrState by viewModel.qrGroupState.collectAsState()
    val thisDeviceName by viewModel.thisDeviceName.collectAsState()
    val highSpeedMode by viewModel.highSpeedMode.collectAsState()
    val isFastConnectSupported = viewModel.isFastConnectSupported

    val permState = rememberMultiplePermissionsState(discoveryPermissions)
    LaunchedEffect(permState.allPermissionsGranted) {
        viewModel.refreshMyQrPayload()
    }
    LaunchedEffect(Unit) {
        if (!permState.allPermissionsGranted) permState.launchMultiplePermissionRequest()
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Direct Pairing Code", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        thisDeviceName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { viewModel.refreshMyQrPayload() },
                    modifier = Modifier.testTag("qr_retry_icon_button"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Retry pairing group setup")
                }
            }

            Spacer(Modifier.height(14.dp))

            // Color-coded status pill matching actual group state
            when (val st = qrState) {
                is QrGroupState.Idle, QrGroupState.Creating -> {
                    StatusPill(
                        label = "Setting up direct link…",
                        color = BeaconColors.verify,
                        showDot = true,
                    )
                }
                is QrGroupState.Ready -> {
                    StatusPill(
                        label = st.label,
                        color = if (st.is5Ghz) BeaconColors.peerDevice else BeaconColors.success,
                        icon = if (st.is5Ghz) Icons.Filled.Bolt else null,
                        showDot = !st.is5Ghz,
                    )
                }
                is QrGroupState.Fallback -> {
                    StatusPill(
                        label = st.message,
                        color = BeaconColors.peerDevice,
                        icon = Icons.Filled.WarningAmber,
                    )
                }
                is QrGroupState.Failed -> {
                    StatusPill(
                        label = st.message,
                        color = BeaconColors.danger,
                        icon = if (st.needsWifi) Icons.Filled.WifiOff else Icons.Filled.ErrorOutline,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Always render QR on a crisp white card for reliable camera scanning in dark mode
            Surface(
                modifier = Modifier.size(248.dp),
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                tonalElevation = 0.dp,
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(16.dp)) {
                    val code = payload
                    when {
                        code != null -> {
                            val bitmap = remember(code) { QrPairing.generateQrBitmap(code, 512) }
                            Image(
                                bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                                contentDescription = "QR pairing code",
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        qrState is QrGroupState.Failed -> {
                            val failed = qrState as QrGroupState.Failed
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = if (failed.needsWifi) Icons.Filled.WifiOff else Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = BeaconColors.danger,
                                    modifier = Modifier.size(36.dp),
                                )
                                Text(
                                    text = failed.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF1F2937),
                                    textAlign = TextAlign.Center,
                                )
                                if (failed.needsWifi) {
                                    Button(
                                        onClick = { context.startActivity(WifiEnableHelper.requestEnable(context)) },
                                        colors = ButtonDefaults.buttonColors(containerColor = BeaconColors.thisDevice),
                                        modifier = Modifier.testTag("qr_enable_wifi_button"),
                                    ) {
                                        Text("Enable Wi-Fi")
                                    }
                                } else {
                                    FilledTonalButton(
                                        onClick = {
                                            if (failed.needsPermission && !permState.allPermissionsGranted) {
                                                permState.launchMultiplePermissionRequest()
                                            } else {
                                                viewModel.refreshMyQrPayload()
                                            }
                                        },
                                        modifier = Modifier.testTag("qr_retry_setup_button"),
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (failed.needsPermission) "Grant access" else "Retry")
                                    }
                                }
                            }
                        }
                        else -> {
                            CircularProgressIndicator(color = BeaconColors.thisDevice)
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                "Have the other device scan this code with Sharing Plus to connect directly at full Wi-Fi speed.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            if (isFastConnectSupported) {
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = BeaconColors.peerDevice)
                            Column {
                                Text("5 GHz Fast Band", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Auto-falls back to 2.4 GHz when unsupported",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = highSpeedMode,
                            onCheckedChange = { viewModel.setHighSpeedMode(it) },
                            modifier = Modifier.testTag("qr_highspeed_switch"),
                        )
                    }
                }
            }

            if (!permState.allPermissionsGranted) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Nearby-device permission is needed for Wi-Fi Direct pairing — same-Wi-Fi fallback still works without it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun ScanQrDialog(viewModel: PulseViewModel, onDismiss: () -> Unit, onScanned: () -> Unit) {
    val cameraPerm = rememberPermissionState(cameraPermission.first())
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).padding(vertical = 40.dp),
            shape = SparkShapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Scan pairing code", style = MaterialTheme.typography.headlineSmall)
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("qr_scan_close_button")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close")
                    }
                }
                Spacer(Modifier.height(12.dp))

                if (!cameraPerm.status.isGranted) {
                    Text(
                        "Camera access is needed to scan the receiver's QR code.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                    Button(
                        onClick = { cameraPerm.launchPermissionRequest() },
                        modifier = Modifier.testTag("qr_allow_camera_button"),
                    ) {
                        Text("Allow camera")
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(SparkShapes.large)
                            .background(Color.Black, SparkShapes.large),
                    ) {
                        QrScannerView(
                            onDecoded = { raw ->
                                if (viewModel.applyScannedPayload(raw)) {
                                    onScanned()
                                } else {
                                    error = "That code isn't a Sharing Plus pairing code"
                                }
                            },
                        )
                        ViewfinderOverlay(modifier = Modifier.fillMaxSize())
                    }
                    error?.let {
                        Spacer(Modifier.height(10.dp))
                        Text(it, color = BeaconColors.danger, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewfinderOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.padding(32.dp)) {
        val len = size.minDimension * 0.16f
        val stroke = 4.dp.toPx()
        val color = BeaconColors.thisDevice
        val w = size.width
        val h = size.height
        // Top-left
        drawLine(color, Offset(0f, 0f), Offset(len, 0f), stroke, StrokeCap.Round)
        drawLine(color, Offset(0f, 0f), Offset(0f, len), stroke, StrokeCap.Round)
        // Top-right
        drawLine(color, Offset(w, 0f), Offset(w - len, 0f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w, 0f), Offset(w, len), stroke, StrokeCap.Round)
        // Bottom-left
        drawLine(color, Offset(0f, h), Offset(len, h), stroke, StrokeCap.Round)
        drawLine(color, Offset(0f, h), Offset(0f, h - len), stroke, StrokeCap.Round)
        // Bottom-right
        drawLine(color, Offset(w, h), Offset(w - len, h), stroke, StrokeCap.Round)
        drawLine(color, Offset(w, h), Offset(w, h - len), stroke, StrokeCap.Round)
    }
}

@Composable
private fun QrScannerView(onDecoded: (String) -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasDecoded by remember { mutableStateOf(false) }

    AndroidView(
        modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(SparkShapes.large),
        factory = { ctx ->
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
            }, ContextCompat.getMainExecutor(ctx))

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
        data, imageProxy.width, imageProxy.height, 0, 0, imageProxy.width, imageProxy.height, false,
    )
    val bitmap = BinaryBitmap(HybridBinarizer(source))
    try {
        val result = reader.decode(bitmap)
        onText(result.text)
    } catch (_: NotFoundException) {
    } catch (_: Exception) {
    } finally {
        reader.reset()
    }
}
