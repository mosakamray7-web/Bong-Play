package com.bongplay.app.streaming

class SourceResolver {
    suspend fun resolve(request: PlaybackRequest): List<Pair<StreamingSource, ResolvedPlayback>> {
        val results = mutableListOf<Pair<StreamingSource, ResolvedPlayback>>()
        SourceRegistry.eligible(request).forEach { source ->
            source.resolve(request).getOrNull()?.let { results += source to it }
        }
        return results
    }
}
