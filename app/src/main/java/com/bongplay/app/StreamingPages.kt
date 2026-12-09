package com.bongplay.app

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.bongplay.app.streaming.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val StreamBg = Color(0xFF08090D)
private val StreamPanel = Color(0xFF171923)
private val StreamAccent = Color(0xFFFF1744)

@Composable
fun StreamingDetailPage(item: TmdbItem, kind: ContentKind, token: String, onBack: () -> Unit) {
    var season by remember(item.id) { mutableIntStateOf(1) }
    var episode by remember(item.id) { mutableIntStateOf(1) }
    var animeLanguage by remember(item.id) { mutableStateOf(AnimeLanguage.SUB) }
    var imdbId by remember(item.id) { mutableStateOf<String?>(null) }
    var anilistId by remember(item.id) { mutableStateOf<Int?>(null) }
    var resolving by remember(item.id) { mutableStateOf(false) }
    var selectedUrl by remember(item.id) { mutableStateOf<String?>(null) }
    var selectedServer by remember(item.id) { mutableStateOf("") }
    var resolveMessage by remember(item.id) { mutableStateOf("") }
    val providers = remember(kind) { ProviderCatalog.forKind(kind) }

    LaunchedEffect(item.id, kind) {
        resolving = true
        resolveMessage = ""
        try {
            if (kind != ContentKind.ANIME) {
                imdbId = withContext(Dispatchers.IO) {
                    TmdbApi.externalId(token, if (kind == ContentKind.MOVIE) "movie" else "tv", item.id)
                }
            } else {
                anilistId = withContext(Dispatchers.IO) { TmdbApi.findAniListId(item.title) }
            }
        } catch (_: Exception) { }
        resolving = false
    }

    Column(Modifier.fillMaxSize().background(StreamBg)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (selectedUrl != null) { selectedUrl = null; selectedServer = "" } else onBack() }) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text(item.title, color = Color.White, fontSize = 17.sp, maxLines = 1)
                Text(when (kind) { ContentKind.MOVIE -> "MOVIE SERVERS"; ContentKind.SERIES -> "SERIES SERVERS"; ContentKind.ANIME -> "ANIME SERVERS" },
                    color = StreamAccent, fontSize = 10.sp)
            }
        }
        if (selectedUrl != null) {
            Text(selectedServer, color = Color.White, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            ProviderWebPlayer(url = selectedUrl!!, modifier = Modifier.fillMaxWidth().weight(1f))
            TextButton(onClick = { selectedUrl = null; selectedServer = "" }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("অন্য সার্ভার বেছে নিন", color = StreamAccent)
            }
        } else {
            if (kind == ContentKind.SERIES) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = season.toString(), onValueChange = { it.toIntOrNull()?.takeIf { n -> n in 1..99 }?.let { n -> season = n } },
                        label = { Text("Season") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = episode.toString(), onValueChange = { it.toIntOrNull()?.takeIf { n -> n in 1..999 }?.let { n -> episode = n } },
                        label = { Text("Episode") }, modifier = Modifier.weight(1f), singleLine = true)
                }
            }
            if (kind == ContentKind.ANIME) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = animeLanguage == AnimeLanguage.SUB, onClick = { animeLanguage = AnimeLanguage.SUB }, label = { Text("Sub") })
                    FilterChip(selected = animeLanguage == AnimeLanguage.DUB, onClick = { animeLanguage = AnimeLanguage.DUB }, label = { Text("Dub") })
                    OutlinedTextField(value = episode.toString(), onValueChange = { it.toIntOrNull()?.takeIf { n -> n in 1..999 }?.let { n -> episode = n } },
                        label = { Text("Episode") }, modifier = Modifier.weight(1f), singleLine = true)
                }
            }
            Text("একটি সার্ভার কাজ না করলে অন্যটি চেষ্টা করুন", color = Color.LightGray, fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
            if (resolving) LinearProgressIndicator(Modifier.fillMaxWidth(), color = StreamAccent)
            LazyColumn(contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                items(providers) { provider ->
                    val routeAvailable = when (kind) {
                        ContentKind.MOVIE -> provider.movieRoute != null && (provider.requiredIdType != ProviderIdType.IMDB || !imdbId.isNullOrBlank())
                        ContentKind.SERIES -> provider.seriesRoute != null && (provider.requiredIdType != ProviderIdType.IMDB || !imdbId.isNullOrBlank())
                        ContentKind.ANIME -> provider.animeRoute != null && anilistId != null
                    }
                    val canPlay = provider.enabled && routeAvailable && !resolving
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(StreamPanel)
                        .clickable(enabled = canPlay) {
                            val urlResult = when (kind) {
                                ContentKind.MOVIE -> ProviderCatalog.buildMovie(provider.id, tmdbId = item.id, imdbId = imdbId)
                                ContentKind.SERIES -> ProviderCatalog.buildSeries(provider.id, tmdbId = item.id, imdbId = imdbId, season = season, episode = episode)
                                ContentKind.ANIME -> ProviderCatalog.buildAnime(provider.id, anilistId!!, episode, animeLanguage)
                            }
                            urlResult.onSuccess { selectedUrl = it; selectedServer = "Server ${providers.indexOf(provider)+1} • ${provider.name}" }
                                .onFailure { resolveMessage = it.message ?: "সার্ভার লোড করা যায়নি" }
                        }.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF292334)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.PlayArrow, null, tint = StreamAccent)
                        }
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text("Server ${providers.indexOf(provider)+1}", color = Color.White, fontSize = 15.sp)
                            Text(provider.name, color = Color.LightGray, fontSize = 11.sp)
                        }
                        Text(if (canPlay) "PLAY  ›" else if (!provider.enabled) "UNAVAILABLE" else if (resolving) "CHECKING" else "ID NEEDED",
                            color = if (canPlay) StreamAccent else Color.Gray, fontSize = 10.sp)
                    }
                }
            }
            if (resolveMessage.isNotBlank()) Text(resolveMessage, color = Color(0xFFFF8080), modifier = Modifier.padding(12.dp))
            if (kind == ContentKind.ANIME && anilistId == null && !resolving) {
                Text("এই শিরোনামের AniList ID পাওয়া যায়নি; ভুল ID দিয়ে প্লেয়ার চালানো হয়নি।",
                    color = Color(0xFFFFC36A), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun ProviderWebPlayer(url: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    AndroidView(modifier = modifier.background(Color.Black), factory = {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadsImagesAutomatically = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val scheme = request.url.scheme?.lowercase()
                    return scheme != "https" && scheme != "http"
                }
            }
            loadUrl(url)
        }
    }, update = { view -> if (view.url != url) view.loadUrl(url) })
}
