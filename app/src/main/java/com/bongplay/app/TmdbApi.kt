package com.bongplay.app

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class TmdbItem(val id: Int, val title: String, val posterUrl: String, val year: String, val rating: String)

object TmdbApi {
    private const val BASE = "https://api.themoviedb.org/3"
    private fun request(token: String, path: String): JSONObject {
        val c = URL(BASE + path).openConnection() as HttpURLConnection
        c.requestMethod = "GET"
        c.setRequestProperty("Authorization", "Bearer $token")
        c.setRequestProperty("Accept", "application/json")
        c.connectTimeout = 15000
        c.readTimeout = 20000
        try {
            val code = c.responseCode
            val body = (if (code in 200..299) c.inputStream else c.errorStream).bufferedReader().use { it.readText() }
            if (code !in 200..299) throw Exception("TMDB API error ($code): $body")
            return JSONObject(body)
        } finally { c.disconnect() }
    }
    private fun parse(json: JSONObject): List<TmdbItem> {
        val a = json.optJSONArray("results") ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val title = o.optString("title").ifBlank { o.optString("name") }
            if (title.isBlank()) return@mapNotNull null
            val date = o.optString("release_date").ifBlank { o.optString("first_air_date") }
            val p = o.optString("poster_path")
            TmdbItem(o.optInt("id"), title, if (p.isNotBlank() && p != "null") "https://image.tmdb.org/t/p/w500$p" else "", date.take(4), String.format("%.1f", o.optDouble("vote_average", 0.0)))
        }
    }
    fun load(token: String, type: String, query: String, page: Int = 1): List<TmdbItem> {
        val path = if (query.isBlank()) "/$type/popular?language=en-US&page=$page"
            else "/search/$type?language=en-US&page=$page&query=" + URLEncoder.encode(query, "UTF-8")
        return parse(request(token, path))
    }
    fun search(token: String, query: String): List<TmdbItem> {
        if (query.isBlank()) return load(token, "movie", "")
        val q = URLEncoder.encode(query, "UTF-8")
        return (parse(request(token, "/search/movie?query=$q&language=en-US&page=1")) +
            parse(request(token, "/search/tv?query=$q&language=en-US&page=1"))).take(40)
    }
    fun externalId(token: String, kind: String, id: Int, source: String = "imdb_id"): String? {
        val json = request(token, "/$kind/$id/external_ids")
        return json.optString(source).takeIf { it.isNotBlank() && it != "null" }
    }
    fun findAniListId(title: String): Int? {
        val query = """query (${"$"}search: String) { Media(search: ${"$"}search, type: ANIME) { id } }"""
        val body = JSONObject().put("query", query).put("variables", JSONObject().put("search", title))
        val c = URL("https://graphql.anilist.co").openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("Accept", "application/json")
        c.connectTimeout = 12000; c.readTimeout = 15000
        try {
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            if (c.responseCode !in 200..299) return null
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() }).optJSONObject("data")?.optJSONObject("Media")?.optInt("id")?.takeIf { it > 0 }
        } finally { c.disconnect() }
    }
    fun similar(token: String, type: String, id: Int): List<TmdbItem> = parse(request(token, "/$type/$id/similar?language=en-US&page=1"))
    fun loadAnime(token: String, query: String, page: Int = 1): List<TmdbItem> {
        val q = if (query.isBlank()) "" else "&with_text_query=" + URLEncoder.encode(query, "UTF-8")
        return parse(request(token, "/discover/tv?language=en-US&sort_by=popularity.desc&with_genres=16&with_original_language=ja&page=$page$q"))
    }
}
