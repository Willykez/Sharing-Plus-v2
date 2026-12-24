package com.willyshare.willykez.data

import android.content.Context
import com.willyshare.willykez.net.DeviceFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Single repository mediating Room transfer history and the local MediaStore file catalog.
 */
class TransferRepository(
    private val context: Context,
    private val dao: PulseDao = PulseDatabase.getDatabase(context).pulseDao(),
) {
    val transfers: Flow<List<TransferEntity>> = dao.getAllTransfers()
    val allFiles: Flow<List<FileItemEntity>> = dao.getAllFiles()

    suspend fun recordTransfer(entry: TransferEntity) = dao.insertTransfer(entry)

    suspend fun deleteTransfer(entry: TransferEntity) = dao.deleteTransfer(entry)

    suspend fun clearHistory() = dao.clearAllTransfers()

    suspend fun refreshFastMedia() {
        val fastFiles = withContext(Dispatchers.IO) {
            DeviceFiles.queryPhotos(context) +
                DeviceFiles.queryVideos(context) +
                DeviceFiles.queryAudio(context) +
                DeviceFiles.queryDocuments(context)
        }
        dao.clearAllFiles()
        if (fastFiles.isNotEmpty()) dao.insertAllFiles(fastFiles)
    }

    suspend fun refreshApps() {
        val apps = withContext(Dispatchers.IO) { DeviceFiles.queryApps(context) }
        if (apps.isNotEmpty()) dao.insertAllFiles(apps)
    }

    suspend fun toggleSelection(fileId: String, selected: Boolean) {
        dao.updateFileSelection(fileId, selected)
    }

    suspend fun setCategorySelection(category: String, selected: Boolean) {
        dao.setCategorySelection(category, selected)
    }

    suspend fun clearSelections() = dao.clearAllSelections()
}
