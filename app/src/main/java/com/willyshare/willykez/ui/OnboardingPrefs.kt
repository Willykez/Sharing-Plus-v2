package com.willyshare.willykez.ui

import android.content.Context

/** Whether the person has already been through the first-launch explainer, and separately
 *  whether they've been through the upfront permissions ask - kept as two flags rather than
 *  one so an app update that adds the permissions screen after someone already onboarded on
 *  an older version still shows it to them once, instead of only ever reaching new installs.
 *  Deliberately plain SharedPreferences flags (mirrors
 *  [com.willyshare.willykez.util.RecentDevicesStore]'s reasoning) rather than a new Room table
 *  or DataStore file for two booleans. */
object OnboardingPrefs {
    private const val PREFS = "spark_onboarding"
    private const val KEY_DONE = "has_onboarded"
    private const val KEY_PERMISSIONS_DONE = "has_requested_permissions"

    fun hasOnboarded(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_DONE, false)

    fun setOnboarded(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_DONE, true).apply()
    }

    fun hasRequestedPermissions(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_PERMISSIONS_DONE, false)

    fun setRequestedPermissions(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_PERMISSIONS_DONE, true).apply()
    }
}
