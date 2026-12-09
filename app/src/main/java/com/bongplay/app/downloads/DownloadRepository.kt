package com.bongplay.app.downloads

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.database.Cursor
import java.util.UUID

data class DownloadRecord(
    val id: Long,
    val title: String,
    val status: Int,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val localUri: String?
)

class DownloadRepository(private val context: Context) {
    private val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    /** Android's system DownloadManager persists jobs across app restarts. Direct HTTPS MP4 only. */
    fun enqueue(title: String, url: String): Long {
        val uri = Uri.parse(url)
        require(uri.scheme == "https" || uri.scheme == "http") { "Only HTTP(S) media URLs are supported" }
        require(uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase() == "mp4") {
            "Only direct MP4 files can be downloaded. Embedded pages and HLS playlists are not direct files."
        }
        val request = DownloadManager.Request(uri)
            .setTitle(title.take(180))
            .setDescription("Bong Play download")
            .setMimeType("video/mp4")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "BongPlay/${UUID.randomUUID()}.mp4")
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
        return manager.enqueue(request)
    }

    fun queryAll(): List<DownloadRecord> {
        val cursor = manager.query(DownloadManager.Query())
        return cursor.use { c ->
            val rows = mutableListOf<DownloadRecord>()
            while (c.moveToNext()) rows += c.toRecord()
            rows
        }
    }

    fun cancel(id: Long) { manager.remove(id) }

    private fun Cursor.toRecord(): DownloadRecord {
        fun long(name: String) = getLong(getColumnIndexOrThrow(name))
        fun string(name: String): String? {
            val index = getColumnIndex(name)
            return if (index >= 0 && !isNull(index)) getString(index) else null
        }
        return DownloadRecord(
            id = long(DownloadManager.COLUMN_ID),
            title = string(DownloadManager.COLUMN_TITLE).orEmpty(),
            status = long(DownloadManager.COLUMN_STATUS).toInt(),
            downloadedBytes = long(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR),
            totalBytes = long(DownloadManager.COLUMN_TOTAL_SIZE_BYTES),
            localUri = string(DownloadManager.COLUMN_LOCAL_URI)
        )
    }
}
