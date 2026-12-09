package com.bongplay.app.streaming

enum class ContentKind { MOVIE, SERIES, ANIME }

data class PlaybackRequest(
    val kind: ContentKind,
    val tmdbId: Int? = null,
    val imdbId: String? = null,
    val kinopoiskId: String? = null,
    val anilistId: Int? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val animeEpisode: Int? = null,
    val language: String? = null
)

data class ResolvedPlayback(
    val uri: String,
    val mimeType: String? = null,
    val headers: Map<String, String> = emptyMap(),
    val progressSupported: Boolean = false,
    val downloadable: Boolean = false
)

data class SourceDescriptor(
    val id: String,
    val displayName: String,
    val supportedKinds: Set<ContentKind>,
    val enabled: Boolean = false,
    val movieOnly: Boolean = false,
    val supportsProgress: Boolean = false,
    val supportsAnime: Boolean = false
)

interface StreamingSource {
    val descriptor: SourceDescriptor
    suspend fun resolve(request: PlaybackRequest): Result<ResolvedPlayback>
}
