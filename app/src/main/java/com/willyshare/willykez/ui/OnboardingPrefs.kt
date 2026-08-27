package com.willyshare.willykez.ui

import android.content.Context

/** Whether the person has already been through the first-launch explainer. Deliberately a
 *  plain SharedPreferences flag (mirrors [com.willyshare.willykez.util.RecentDevicesStore]'s
 *  reasoning) rather than a new Room table or DataStore file for a single boolean. */
object OnboardingPrefs {
    private const val PREFS = "spark_onboarding"
    private const val KEY_DONE = "has_onboarded"

    fun hasOnboarded(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_DONE, false)

    fun setOnboarded(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_DONE, true).apply()
    }
}
