package com.willyshare.willykez.util

import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.os.Build
import android.provider.Settings

/**
 * A distinct thing from the ACCESS_FINE_LOCATION/NEARBY_WIFI_DEVICES *permission* the person
 * already grants (or was asked to, up front) - on API < 33, Wi-Fi Direct discovery and BLE
 * scanning additionally require the system-wide Location Services toggle to be on, entirely
 * independent of whether the app itself holds the permission. Nothing in the app surfaced this
 * before, so someone with Location off at the OS level would grant every permission the app
 * asked for and still see an empty Nearby Devices list forever, with no indication why -
 * the only way to fix it was knowing to go dig through system Settings unprompted.
 *
 * BLUETOOTH_SCAN is declared with usesPermissionFlags="neverForLocation" in the manifest, and
 * NEARBY_WIFI_DEVICES (the API 33+ replacement for ACCESS_FINE_LOCATION here) is exempt from
 * this requirement entirely - so this only actually matters, and this helper is only checked,
 * on API < 33.
 */
object LocationEnableHelper {

    fun isRelevant(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU

    fun isLocationEnabled(context: Context): Boolean {
        val lm = context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lm.isLocationEnabled
        } else {
            @Suppress("DEPRECATION")
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    fun requestEnable(): Intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
}
