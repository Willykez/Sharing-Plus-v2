package com.willyshare.willykez.net

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.willyshare.willykez.data.FileItemEntity
import java.io.File
import java.io.FileOutputStream

/**
 * Queries the real device (MediaStore + PackageManager) for shareable files.
 * Nothing here is seeded/simulated - if the device has no photos, none are returned.
 */
object DeviceFiles {

    /** Every collection query below goes through this instead of the single legacy
     *  "external"/EXTERNAL_CONTENT_URI authority. That legacy authority is *supposed* to merge
     *  every storage volume (internal + any SD card) into one view, but real-world reports on
     *  several OEM skins/Android versions show it silently reflecting primary storage only.
     *  Querying each volume from [MediaStore.getExternalVolumeNames] individually - which is
     *  what Apps' standalone-.apk scan already did - is the version Google's own docs recommend
     *  for guaranteed multi-volume coverage, so every category now does it the same way. */
    private fun volumesOrLegacy(context: Context, legacy: Uri, perVolume: (String) -> Uri): List<Uri> =
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.getExternalVolumeNames(context).map { perVolume(it) }
            } else {
                listOf(legacy)
            }
        } catch (_: Exception) {
            listOf(legacy)
        }

    fun queryPhotos(context: Context): List<FileItemEntity> =
        volumesOrLegacy(context, MediaStore.Images.Media.EXTERNAL_CONTENT_URI) { MediaStore.Images.Media.getContentUri(it) }
            .flatMap { queryMedia(context, it, "Photos", "\uD83D\uDDBC\uFE0F") }

    fun queryVideos(context: Context): List<FileItemEntity> =
        volumesOrLegacy(context, MediaStore.Video.Media.EXTERNAL_CONTENT_URI) { MediaStore.Video.Media.getContentUri(it) }
            .flatMap { queryMedia(context, it, "Videos", "\uD83C\uDFAC") }

    fun queryAudio(context: Context): List<FileItemEntity> =
        volumesOrLegacy(context, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI) { MediaStore.Audio.Media.getContentUri(it) }
            .flatMap { queryMedia(context, it, "Audio", "\uD83C\uDFB5") }

    /** Non-media files (pdf, docx, zip, etc.) indexed by MediaStore's generic Files collection. */
    fun queryDocuments(context: Context): List<FileItemEntity> {
        val results = mutableListOf<FileItemEntity>()
        val docMimePrefixes = listOf(
            "application/pdf", "application/msword", "application/vnd.",
            "text/", "application/zip", "application/x-", "application/json"
        )
        val collections = volumesOrLegacy(context, MediaStore.Files.getContentUri("external")) { MediaStore.Files.getContentUri(it) }
        for ((volumeIndex, collection) in collections.withIndex()) {
            val projection = arrayOf(
                MediaStore.Files.FileColumns._ID,
                MediaStore.Files.FileColumns.DISPLAY_NAME,
                MediaStore.Files.FileColumns.SIZE,
                MediaStore.Files.FileColumns.MIME_TYPE,
                MediaStore.Files.FileColumns.DATE_MODIFIED
            )
            val selection = MediaStore.Files.FileColumns.MEDIA_TYPE + "=?"
            val selectionArgs = arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_DOCUMENT.toString())
            try {
                context.contentResolver.query(
                    collection, projection, selection, selectionArgs,
                    "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                    val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
                    val dateCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                    while (cursor.moveToNext()) {
                        val mime = cursor.getString(mimeCol) ?: ""
                        if (docMimePrefixes.none { mime.startsWith(it) } && mime.isNotBlank()) continue
                        val id = cursor.getLong(idCol)
                        val name = cursor.getString(nameCol) ?: continue
                        val size = cursor.getLong(sizeCol)
                        if (size <= 0) continue
                        val dateModified = if (dateCol >= 0) cursor.getLong(dateCol) * 1000L else 0L
                        val uri = Uri.withAppendedPath(collection, id.toString())
                        results.add(
                            FileItemEntity(
                                id = "doc_${volumeIndex}_$id", name = name, category = "Documents",
                                sizeBytes = size, iconEmoji = iconForDoc(name), uri = uri.toString(),
                                dateModifiedMs = dateModified
                            )
                        )
                    }
                }
            } catch (_: SecurityException) {
            }
        }
        return results
    }

    /**
     * Every app worth sharing: installed apps (system or user, as long as they're
     * launchable - that's what keeps this from turning into a 300-entry dump of background
     * services and permission holders) PLUS standalone .apk files sitting anywhere on
     * storage - internal, Downloads, an SD card - that aren't just the on-disk copy of
     * something already listed above. Each entry also gets its real icon extracted and cached
     * to disk (see [cachedIconUri]) - installed and system apps use PackageManager's normal
     * icon lookup; a standalone/sideloaded apk gets the same treatment once its manifest is
     * parsed. A malformed or unparseable .apk simply ends up with no icon (thumbnailUri stays
     * null) and falls back to the generic Apps icon in the UI - there's no reliable way to draw
     * an icon PackageManager itself couldn't extract.
     */
    fun queryApps(context: Context): List<FileItemEntity> {
        val pm = context.packageManager
        val results = mutableListOf<FileItemEntity>()
        val installedPackages = mutableSetOf<String>()

        try {
            @Suppress("DEPRECATION")
            val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            for (app in apps) {
                // A launcher entry is what makes an app something the user would actually
                // recognize and want to share - Camera, Chrome, WhatsApp, games, etc. -
                // rather than every background system service and permission holder.
                if (pm.getLaunchIntentForPackage(app.packageName) == null) continue
                installedPackages += app.packageName
                val apkPath = app.publicSourceDir ?: continue
                val apkFile = File(apkPath)
                if (!apkFile.exists() || !apkFile.canRead()) continue
                val label = pm.getApplicationLabel(app).toString()
                val iconUri = cachedIconUri(context, "pkg_${app.packageName}", apkFile.lastModified()) {
                    try { pm.getApplicationIcon(app) } catch (_: Exception) { null }
                }
                results.add(
                    FileItemEntity(
                        id = "app_${app.packageName}",
                        name = "$label.apk",
                        category = "Apps",
                        sizeBytes = apkFile.length(),
                        iconEmoji = "\uD83D\uDCE6",
                        uri = Uri.fromFile(apkFile).toString(),
                        dateModifiedMs = apkFile.lastModified(),
                        thumbnailUri = iconUri
                    )
                )
            }
        } catch (_: Exception) {
        }

        // Standalone .apk files - Downloads, a chat app's media folder, an SD card - that
        // aren't necessarily installed right now. Each storage volume (internal + any SD
        // card) is queried separately so removable storage isn't silently skipped.
        val volumeUris: List<Uri> = volumesOrLegacy(context, MediaStore.Files.getContentUri("external")) { MediaStore.Files.getContentUri(it) }

        val seenApkIds = mutableSetOf<String>()
        for (collection in volumeUris) {
            try {
                val projection = arrayOf(
                    MediaStore.Files.FileColumns._ID,
                    MediaStore.Files.FileColumns.DISPLAY_NAME,
                    MediaStore.Files.FileColumns.SIZE,
                    MediaStore.Files.FileColumns.DATA,
                    MediaStore.Files.FileColumns.DATE_MODIFIED
                )
                context.contentResolver.query(
                    collection, projection,
                    "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?", arrayOf("%.apk"),
                    "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                    val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                    val dateCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                    while (cursor.moveToNext()) {
                        val name = cursor.getString(nameCol) ?: continue
                        if (!name.endsWith(".apk", ignoreCase = true)) continue
                        val size = cursor.getLong(sizeCol)
                        if (size <= 0) continue
                        val id = cursor.getLong(idCol)
                        val dedupeKey = "${collection}_$id"
                        if (!seenApkIds.add(dedupeKey)) continue
                        val path = if (dataCol >= 0) cursor.getString(dataCol) else null
                        val dateModified = if (dateCol >= 0) cursor.getLong(dateCol) * 1000L else 0L

                        var displayLabel = name.removeSuffix(".apk")
                        var alreadyInstalled = false
                        var iconUri: String? = null
                        if (path != null) {
                            try {
                                @Suppress("DEPRECATION")
                                val info = pm.getPackageArchiveInfo(path, 0)
                                if (info != null) {
                                    if (installedPackages.contains(info.packageName)) alreadyInstalled = true
                                    info.applicationInfo?.let { appInfo ->
                                        appInfo.sourceDir = path
                                        appInfo.publicSourceDir = path
                                        displayLabel = pm.getApplicationLabel(appInfo).toString()
                                        val iconKey = "apk_" + (info.packageName ?: dedupeKey)
                                            .replace(Regex("[^A-Za-z0-9_.-]"), "_")
                                        iconUri = cachedIconUri(context, iconKey, dateModified) {
                                            try { pm.getApplicationIcon(appInfo) } catch (_: Exception) { null }
                                        }
                                    }
                                }
                            } catch (_: Exception) {
                            }
                        }
                        if (alreadyInstalled) continue

                        val uri = if (path != null) Uri.fromFile(File(path)) else Uri.withAppendedPath(collection, id.toString())
                        results.add(
                            FileItemEntity(
                                id = "apk_$dedupeKey",
                                name = "$displayLabel.apk",
                                category = "Apps",
                                sizeBytes = size,
                                iconEmoji = "\uD83D\uDCE6",
                                uri = uri.toString(),
                                dateModifiedMs = dateModified,
                                thumbnailUri = iconUri
                            )
                        )
                    }
                }
            } catch (_: Exception) {
            }
        }

        return results
    }

    fun queryAll(context: Context): List<FileItemEntity> =
        queryPhotos(context) + queryVideos(context) + queryAudio(context) +
            queryDocuments(context) + queryApps(context)

    private fun queryMedia(
        context: Context,
        collection: Uri,
        category: String,
        emoji: String
    ): List<FileItemEntity> {
        val results = mutableListOf<FileItemEntity>()
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED
        )
        try {
            context.contentResolver.query(
                collection, projection, null, null,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val dateCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    val size = cursor.getLong(sizeCol)
                    if (size <= 0) continue
                    val dateModified = if (dateCol >= 0) cursor.getLong(dateCol) * 1000L else 0L
                    val uri = Uri.withAppendedPath(collection, id.toString())
                    results.add(
                        FileItemEntity(
                            // collection.toString() namespaces the id per-volume - MediaStore's
                            // row ids are already globally unique across volumes in practice,
                            // but this costs nothing and removes any doubt of a Room primary-key
                            // collision between two volumes' rows.
                            id = "${category}_${collection.hashCode()}_$id", name = name, category = category,
                            sizeBytes = size, iconEmoji = emoji, uri = uri.toString(),
                            dateModifiedMs = dateModified
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
        }
        return results
    }

    /** Extracts [drawableProvider]'s icon to a cached PNG once per (key, lastModified) pair -
     *  re-scanning the picker doesn't re-extract every app's icon from scratch every time,
     *  only when that specific app's APK has actually changed since the cached copy. */
    private fun cachedIconUri(context: Context, key: String, sourceLastModified: Long, drawableProvider: () -> Drawable?): String? {
        val iconsDir = File(context.cacheDir, "app_icons").apply { mkdirs() }
        val safeKey = key.replace(Regex("[^A-Za-z0-9_.-]"), "_")
        val file = File(iconsDir, "$safeKey.png")
        if (file.exists() && file.lastModified() >= sourceLastModified) {
            return Uri.fromFile(file).toString()
        }
        val drawable = drawableProvider() ?: return null
        return try {
            val bitmap = drawableToBitmap(drawable)
            FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
            Uri.fromFile(file).toString()
        } catch (_: Exception) {
            null
        }
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) return drawable.bitmap
        val width = drawable.intrinsicWidth.coerceAtLeast(1)
        val height = drawable.intrinsicHeight.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    private fun iconForDoc(name: String): String = when {
        name.endsWith(".pdf", true) -> "\uD83D\uDCC4"
        name.endsWith(".zip", true) || name.endsWith(".rar", true) -> "\uD83D\uDDDC\uFE0F"
        name.endsWith(".doc", true) || name.endsWith(".docx", true) -> "\uD83D\uDCDD"
        else -> "\uD83D\uDCC4"
    }
}
