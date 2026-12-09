package com.bongplay.app.downloads

import android.app.DownloadManager
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DownloadBg = Color(0xFF08090D)
private val DownloadPanel = Color(0xFF171923)
private val DownloadAccent = Color(0xFFFF1744)

@Composable
fun DownloadsPage() {
    val context = LocalContext.current
    val repository = remember { DownloadRepository(context) }
    var records by remember { mutableStateOf(repository.queryAll()) }

    LaunchedEffect(Unit) {
        while (true) {
            records = repository.queryAll()
            kotlinx.coroutines.delay(1200)
        }
    }

    Column(Modifier.fillMaxSize().background(DownloadBg).padding(16.dp)) {
        Text("Downloads", fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
        Text("Downloads remain available after app restart.", color = Color(0xFF9EA2B2), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
        if (records.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Download, null, tint = Color(0xFF777B8B), modifier = Modifier.size(52.dp))
                    Text("No downloads yet", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                    Text("Direct authorized MP4 downloads will appear here.", color = Color(0xFF9EA2B2), fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(records, key = { it.id }) { record ->
                    val total = record.totalBytes
                    val progress = if (total > 0) (record.downloadedBytes.toFloat() / total).coerceIn(0f, 1f) else 0f
                    val status = when (record.status) {
                        DownloadManager.STATUS_PENDING -> "Queued"
                        DownloadManager.STATUS_RUNNING -> "Downloading"
                        DownloadManager.STATUS_PAUSED -> "Paused"
                        DownloadManager.STATUS_SUCCESSFUL -> "Completed"
                        DownloadManager.STATUS_FAILED -> "Failed"
                        else -> "Unknown"
                    }
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(DownloadPanel).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(record.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 2)
                            Text(status, color = Color(0xFF9EA2B2), fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                            if (record.status == DownloadManager.STATUS_RUNNING || record.status == DownloadManager.STATUS_PAUSED) {
                                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 9.dp), color = DownloadAccent, trackColor = Color.DarkGray)
                                Text("${(progress * 100).toInt()}%  •  ${formatBytes(record.downloadedBytes)} / ${if (total > 0) formatBytes(total) else "—"}", color = Color(0xFF9EA2B2), fontSize = 10.sp)
                            }
                            if (record.status == DownloadManager.STATUS_SUCCESSFUL && record.localUri != null) {
                                TextButton(onClick = {
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(android.net.Uri.parse(record.localUri), "video/mp4")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    runCatching { context.startActivity(intent) }
                                }) { Icon(Icons.Default.PlayArrow, null); Text("Open file") }
                            }
                        }
                        IconButton(onClick = { repository.cancel(record.id); records = repository.queryAll() }) {
                            Icon(Icons.Default.Cancel, "Cancel or remove", tint = DownloadAccent)
                        }
                    }
                }
            }
        }
    }
}

private fun formatBytes(value: Long): String {
    if (value < 1024) return "$value B"
    val kb = value / 1024.0
    if (kb < 1024) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format("%.1f MB", mb)
    return String.format("%.2f GB", mb / 1024.0)
}
