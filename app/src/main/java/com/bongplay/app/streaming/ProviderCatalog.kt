package com.bongplay.app.streaming

import android.net.Uri

enum class ProviderIdType { TMDB, IMDB, ANILIST, KINOPOISK }
enum class ProviderAvailability { CONFIGURED_NOT_TESTED, UNAVAILABLE_NO_DOCUMENTED_ROUTE }
enum class AnimeLanguage(val routeValue: String) { SUB("sub"), DUB("dub") }

data class ProviderConfig(
    val id: String,
    val name: String,
    val domain: String,
    val supportedKinds: Set<ContentKind>,
    val requiredIdType: ProviderIdType,
    val movieRoute: String? = null,
    val seriesRoute: String? = null,
    val animeRoute: String? = null,
    val supportsSubDub: Boolean = false,
    val movieOnly: Boolean = false,
    val enabled: Boolean = false,
    val availability: ProviderAvailability = ProviderAvailability.CONFIGURED_NOT_TESTED
)

/** Routes transcribed from the user's supplied provider list; not verified playable streams. */
object ProviderCatalog {
    val movies: List<ProviderConfig> = listOf(
        ProviderConfig("vidsrc", "VidSrc", "vsembed.su", setOf(ContentKind.MOVIE, ContentKind.SERIES), ProviderIdType.TMDB, movieRoute="/embed/movie/{id}", seriesRoute="/embed/tv/{id}/{season}/{episode}", enabled=true),
        ProviderConfig("vidfast", "Vidfast", "vidfast.vc", setOf(ContentKind.MOVIE, ContentKind.SERIES), ProviderIdType.TMDB, movieRoute="/movie/{id}", seriesRoute="/tv/{id}/{season}/{episode}", enabled=true),
        ProviderConfig("vidlove", "Vidlove", "player.vidlove.cc", setOf(ContentKind.MOVIE, ContentKind.SERIES), ProviderIdType.TMDB, movieRoute="/embed/movie/{id}", seriesRoute="/embed/tv/{id}/{season}/{episode}", enabled=true),
        ProviderConfig("aether", "Aether", "aether.ist", setOf(ContentKind.MOVIE, ContentKind.SERIES), ProviderIdType.TMDB, movieRoute="/media/tmdb-movie-{id}", seriesRoute="/media/tmdb-tv-{id}/{season}/{episode}", enabled=true),
        ProviderConfig("vidrift", "Vidrift", "embed.vidrift.net", setOf(ContentKind.MOVIE, ContentKind.SERIES, ContentKind.ANIME), ProviderIdType.TMDB, movieRoute="/embed/movie/{id}", seriesRoute="/embed/tv/{id}/{season}/{episode}", enabled=true),
        ProviderConfig("vidnest", "Vidnest", "vidnest.fun", setOf(ContentKind.MOVIE, ContentKind.SERIES, ContentKind.ANIME), ProviderIdType.TMDB, movieRoute="/movie/{id}", seriesRoute="/tv/{id}/{season}/{episode}", enabled=true),
        ProviderConfig("devideosrc", "DeVideoSrc", "devideosrc.co", setOf(ContentKind.MOVIE, ContentKind.SERIES), ProviderIdType.IMDB, movieRoute="/custom/movie/{id}", seriesRoute="/custom/serial/{id}/{season}/{episode}", enabled=true),
        ProviderConfig("frembed", "Frembed", "frembed.uno", setOf(ContentKind.MOVIE, ContentKind.SERIES, ContentKind.ANIME), ProviderIdType.TMDB, movieRoute="/embed/movie/{id}", seriesRoute="/embed/serie/{id}?sa={season}&epi={episode}", enabled=true),
        ProviderConfig("kinohub", "KinoHub", "on.kinohub.vip", setOf(ContentKind.MOVIE), ProviderIdType.KINOPOISK, movieRoute="/movie/{id}", movieOnly=true, enabled=false)
    )

    val anime: List<ProviderConfig> = listOf(
        ProviderConfig("vidnest-anime", "Vidnest Anime", "vidnest.fun", setOf(ContentKind.ANIME), ProviderIdType.ANILIST, animeRoute="/anime/{id}/{episode}/{lang}", supportsSubDub=true, enabled=true),
        ProviderConfig("vidrift-anime", "Vidrift Anime", "vidrift.net", setOf(ContentKind.ANIME), ProviderIdType.TMDB, availability=ProviderAvailability.UNAVAILABLE_NO_DOCUMENTED_ROUTE),
        ProviderConfig("frembed-anime", "Frembed Anime", "frembed.uno", setOf(ContentKind.ANIME), ProviderIdType.TMDB, availability=ProviderAvailability.CONFIGURED_NOT_TESTED),
        ProviderConfig("hianime", "HiAnime", "hianime.at", setOf(ContentKind.ANIME), ProviderIdType.ANILIST, availability=ProviderAvailability.UNAVAILABLE_NO_DOCUMENTED_ROUTE)
    )

    fun forKind(kind: ContentKind): List<ProviderConfig> =
        if (kind == ContentKind.ANIME) anime else movies.filter { kind in it.supportedKinds }

    fun buildMovie(providerId: String, tmdbId: Int? = null, imdbId: String? = null, kinopoiskId: String? = null): Result<String> =
        build(providerId, ContentKind.MOVIE, tmdbId, imdbId, kinopoiskId, null, null, null, null)

    fun buildSeries(providerId: String, tmdbId: Int? = null, imdbId: String? = null, season: Int, episode: Int): Result<String> =
        build(providerId, ContentKind.SERIES, tmdbId, imdbId, null, season, episode, null, null)

    fun buildAnime(providerId: String, anilistId: Int, episode: Int, language: AnimeLanguage): Result<String> =
        build(providerId, ContentKind.ANIME, null, null, null, null, episode, anilistId, language)

    private fun build(
        providerId: String, kind: ContentKind, tmdbId: Int?, imdbId: String?, kinopoiskId: String?,
        season: Int?, episode: Int?, anilistId: Int?, language: AnimeLanguage?
    ): Result<String> = runCatching {
        val config = (movies + anime).firstOrNull { it.id == providerId } ?: error("Unknown provider")
        require(kind in config.supportedKinds) { "Provider does not support this category" }
        require(config.enabled) { "Provider is configured but disabled until playback validation is complete" }
        val route = when (kind) {
            ContentKind.MOVIE -> config.movieRoute
            ContentKind.SERIES -> config.seriesRoute
            ContentKind.ANIME -> config.animeRoute
        } ?: error("No documented route is available for this provider/category")
        val id = when (config.requiredIdType) {
            ProviderIdType.TMDB -> tmdbId?.takeIf { it > 0 }?.toString()
            ProviderIdType.IMDB -> imdbId?.takeIf { it.matches(Regex("tt[0-9]{5,12}")) }
            ProviderIdType.KINOPOISK -> kinopoiskId?.takeIf { it.matches(Regex("[0-9]{1,12}")) }
            ProviderIdType.ANILIST -> anilistId?.takeIf { it > 0 }?.toString()
        } ?: error("Required ID is missing or invalid")
        if (kind == ContentKind.SERIES) require(season != null && season > 0 && episode != null && episode > 0) { "Valid season and episode are required" }
        if (kind == ContentKind.ANIME) require(episode != null && episode > 0 && language != null) { "Anime episode and Sub/Dub language are required" }

        val path = route.replace("{id}", Uri.encode(id))
            .replace("{season}", season?.toString().orEmpty())
            .replace("{episode}", (episode ?: 0).toString())
            .replace("{lang}", language?.routeValue.orEmpty())
        val uri = Uri.Builder().scheme("https").encodedAuthority(config.domain).encodedPath(path.substringBefore("?"))
        path.substringAfter("?", "").takeIf { it.isNotBlank() }?.split("&")?.forEach { pair ->
            val parts = pair.split("=", limit=2)
            if (parts.size == 2) uri.appendQueryParameter(parts[0], parts[1])
        }
        val result = uri.build()
        require(result.scheme == "https" && result.host == config.domain) { "Unsafe provider URL" }
        result.toString()
    }
}
