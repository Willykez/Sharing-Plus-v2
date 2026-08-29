package com.willyshare.willykez.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Represents a real file discovered on the device via MediaStore/PackageManager.
 * [uri] is the real content:// (or file path) location used to open an InputStream
 * for the actual transfer - there is no mock data behind this entity.
 */
@Entity(tableName = "available_files")
data class FileItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String, // Photos, Videos, Documents, Apps
    val sizeBytes: Long,
    val iconEmoji: String,
    val uri: String,
    val isSelected: Boolean = false,
    /** Last-modified time in epoch milliseconds, used for "Newest first" sorting. 0 if unknown. */
    val dateModifiedMs: Long = 0L,
    /** Display-only alternate image source, distinct from [uri] (the real payload that gets
     *  transferred). Currently only populated for Apps: [uri] points at the actual .apk to
     *  send, while this points at a small extracted-icon PNG cached on disk, so the picker can
     *  show the app's real icon without ever risking sending the icon instead of the app. Null
     *  for every other category (they use [uri] itself as their own thumbnail). */
    val thumbnailUri: String? = null
) {
    /** What a thumbnail/preview should actually load: the extracted icon for Apps, [uri]
     *  itself for anything else (a photo/video/audio file is its own thumbnail source). */
    fun displaySource(): String? = if (category.equals("Apps", ignoreCase = true)) thumbnailUri else uri
}
