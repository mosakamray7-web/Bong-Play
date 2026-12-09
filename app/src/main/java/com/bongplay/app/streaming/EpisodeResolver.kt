package com.bongplay.app.streaming

data class EpisodeGroup(val providerStart: Int, val tmdbStart: Int, val count: Int)

object EpisodeResolver {
    fun mapEpisode(tmdbEpisode: Int, groups: List<EpisodeGroup>): Int? {
        val group = groups.firstOrNull {
            tmdbEpisode >= it.tmdbStart && tmdbEpisode < it.tmdbStart + it.count
        } ?: return tmdbEpisode
        return group.providerStart + (tmdbEpisode - group.tmdbStart)
    }
}
