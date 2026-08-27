package com.willyshare.willykez.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** One GitHub release, trimmed to what the update banner/dialog actually needs. */
data class UpdateInfo(
    val versionName: String,
    val releaseUrl: String,
    val releaseNotes: String,
)

/**
 * Sideloaded apps distributed via GitHub (rather than the Play Store, which handles this
 * automatically) have to check for their own updates - this is the standard pattern for it:
 * hit the repo's "latest release" REST endpoint, compare its tag against the installed
 * version, and hand back the release info if there's something newer. No API key needed - the
 * public releases endpoint is unauthenticated and generously rate-limited (60 requests/hour
 * per IP, far more than a manual "Check for Updates" tap will ever hit).
 */
object UpdateChecker {

    private const val OWNER = "Willykez"
    private const val REPO = "Sharing-Plus"
    private const val API_URL = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"
    private const val TIMEOUT_MS = 8_000

    /**
     * Returns the latest release's info if it's newer than [currentVersionName], or null if
     * already up to date, the check failed (no network, GitHub down, no releases published
     * yet, etc.), or the version couldn't be compared. Never throws - a failed check should
     * be invisible to the person using the app, not an error dialog for what's ultimately an
     * optional convenience feature.
     */
    suspend fun checkForUpdate(currentVersionName: String): UpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val connection = URL(API_URL).openConnection() as HttpURLConnection
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.requestMethod = "GET"

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                connection.disconnect()
                return@withContext null
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            connection.disconnect()

            val json = JSONObject(body)
            val tagName = json.optString("tag_name").ifBlank { return@withContext null }
            val remoteVersion = tagName.removePrefix("v").removePrefix("V")
            val releaseUrl = json.optString("html_url").ifBlank {
                "https://github.com/$OWNER/$REPO/releases/latest"
            }
            val releaseNotes = json.optString("body")

            if (isNewer(remoteVersion, currentVersionName)) {
                UpdateInfo(versionName = remoteVersion, releaseUrl = releaseUrl, releaseNotes = releaseNotes)
            } else {
                null
            }
        } catch (_: Exception) {
            // Any failure here - offline, DNS, malformed JSON, GitHub rate limit, whatever -
            // is treated the same as "nothing to report", never surfaced as an error.
            null
        }
    }

    /**
     * Plain dotted-number comparison (2.10 > 2.9, not a string comparison where "2.10" < "2.9")
     * - covers ordinary semver-ish tags like "2.1" or "2.1.3" without needing a full semver
     * parser. A component that isn't a plain number (e.g. a "-beta" suffix) is treated as 0
     * for that position rather than throwing, so a pre-release tag doesn't crash the check -
     * it just won't compare precisely past that point.
     */
    private fun isNewer(remote: String, current: String): Boolean {
        val remoteParts = remote.split(".", "-", "+").map { it.toIntOrNull() ?: 0 }
        val currentParts = current.split(".", "-", "+").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }
}
