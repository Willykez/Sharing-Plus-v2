package com.willyshare.willykez.ui

import android.Manifest
import android.os.Build

/** Wi-Fi Direct discovery + BLE bootstrap - what the Send screen needs before it can scan. */
val discoveryPermissions: List<String> = buildList {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.NEARBY_WIFI_DEVICES)
    } else {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        add(Manifest.permission.BLUETOOTH_SCAN)
        add(Manifest.permission.BLUETOOTH_ADVERTISE)
        add(Manifest.permission.BLUETOOTH_CONNECT)
    }
}

/** MediaStore access for the Select Files picker. */
val mediaPermissions: List<String> = buildList {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.READ_MEDIA_IMAGES)
        add(Manifest.permission.READ_MEDIA_VIDEO)
        add(Manifest.permission.READ_MEDIA_AUDIO)
    } else {
        add(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
}

val cameraPermission: List<String> = listOf(Manifest.permission.CAMERA)

val notificationPermission: List<String> = buildList {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
}

/** Everything the app could plausibly ask the OS for across every screen, deduplicated - used
 *  to front-load all of it in one combined prompt at first launch (see PermissionsScreen)
 *  instead of drip-feeding separate prompts the first time someone happens to visit Send, then
 *  Select Files, then the QR scanner. Each screen still requests its own subset contextually
 *  too (this is a proactive upfront ask, not a replacement for those - if someone skips this
 *  screen, or denies something here, the per-screen prompts remain the fallback). */
val allRuntimePermissions: List<String> =
    (discoveryPermissions + mediaPermissions + cameraPermission + notificationPermission).distinct()

/** MANAGE_EXTERNAL_STORAGE ("All files access") backs the full-device folder browser - it
 *  isn't a normal runtime permission (no system dialog exists for it at all), it can only be
 *  granted by sending the person to a dedicated Settings screen, so it's handled entirely
 *  separately from the [allRuntimePermissions] dialog-based list above. */
fun hasAllFilesAccess(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.R || android.os.Environment.isExternalStorageManager()

fun allFilesAccessIntent(context: android.content.Context): android.content.Intent =
    android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
        .setData(android.net.Uri.fromParts("package", context.packageName, null))
