package com.bongplay.app.streaming

import android.os.SystemClock
import java.util.concurrent.ConcurrentHashMap

/** In-memory health cache; entries expire after 15 minutes. */
object SourceHealth {
    private data class Entry(val healthy: Boolean, val checkedAt: Long)
    private val entries = ConcurrentHashMap<String, Entry>()
    private const val TTL_MS = 15 * 60 * 1000L

    fun mark(sourceId: String, healthy: Boolean) {
        entries[sourceId] = Entry(healthy, SystemClock.elapsedRealtime())
    }

    fun isRecentlyHealthy(sourceId: String): Boolean? {
        val entry = entries[sourceId] ?: return null
        if (SystemClock.elapsedRealtime() - entry.checkedAt > TTL_MS) {
            entries.remove(sourceId)
            return null
        }
        return entry.healthy
    }
}
