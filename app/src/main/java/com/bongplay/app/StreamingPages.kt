package com.bongplay.app

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.bongplay.app.streaming.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val StreamBg = Color(0xFF08090D)
private val StreamPanel = Color(0xFF171923)
private val StreamAccent = Color(0xFFFF1744)

@Composable
fun StreamingDetailPage(item: TmdbItem, kind: ContentKind, token: String, onBack: () -> Unit, onOpenRecommendation: (TmdbItem) -> Unit) {
    var season by remember(item.id) { mutableIntStateOf(1) }
    var episode by remember(item.id) { mutableIntStateOf(1) }
    var animeLanguage by remember(item.id) { mutableStateOf(AnimeLanguage.SUB) }
    var imdbId by remember(item.id) { mutableStateOf<String?>(null) }
    var anilistId by remember(item.id) { mutableStateOf<Int?>(null) }
    var resolving by remember(item.id) { mutableStateOf(true) }
    var selectedUrl by remember(item.id) { mutableStateOf<String?>(null) }
    var selectedServer by remember(item.id) { mutableStateOf(-1) }
    var failedServers by remember(item.id) { mutableStateOf(setOf<String>()) }
    var resolveMessage by remember(item.id) { mutableStateOf("") }
    var recommendations by remember(item.id) { mutableStateOf<List<TmdbItem>>(emptyList()) }
    val providers = remember(kind) { ProviderCatalog.forKind(kind) }
    var activeWebView by remember(item.id) { mutableStateOf<WebView?>(null) }

    fun handlePlayerBack() {
        val web = activeWebView
        if (web != null && web.canGoBack()) web.goBack() else onBack()
    }
    BackHandler(enabled = true) { handlePlayerBack() }

    DisposableEffect(item.id) {
        onDispose {
            activeWebView?.let { web ->
                web.stopLoading()
                web.loadUrl("about:blank")
                web.removeAllViews()
                web.destroy()
            }
            activeWebView = null
        }
    }

    fun makeUrl(index: Int): String? {
        val p = providers.getOrNull(index) ?: return null
        if (!p.enabled) return null
        return when (kind) {
            ContentKind.MOVIE -> ProviderCatalog.buildMovie(p.id, tmdbId=item.id, imdbId=imdbId).getOrNull()
            ContentKind.SERIES -> ProviderCatalog.buildSeries(p.id, tmdbId=item.id, imdbId=imdbId, season=season, episode=episode).getOrNull()
            ContentKind.ANIME -> anilistId?.let { ProviderCatalog.buildAnime(p.id, it, episode, animeLanguage).getOrNull() }
        }
    }

    fun startServer(index: Int) {
        val url = makeUrl(index)
        if (url != null) {
            selectedServer = index
            selectedUrl = url
            resolveMessage = ""
        } else {
            failedServers = failedServers + providers.getOrNull(index)?.id.orEmpty()
            resolveMessage = "এই সার্ভারের জন্য প্রয়োজনীয় ID বা প্লে রুট পাওয়া যায়নি। অন্য সার্ভার চেষ্টা করুন।"
        }
    }

    LaunchedEffect(item.id, kind) {
        resolving = true
        try {
            if (kind != ContentKind.ANIME) {
                imdbId = withContext(Dispatchers.IO) { TmdbApi.externalId(token, if (kind == ContentKind.MOVIE) "movie" else "tv", item.id) }
            } else {
                anilistId = withContext(Dispatchers.IO) { TmdbApi.findAniListId(item.title) }
            }
        } catch (_: Exception) { }
        try {
            recommendations = withContext(Dispatchers.IO) {
                TmdbApi.similar(token, if (kind == ContentKind.MOVIE) "movie" else "tv", item.id)
                    .filter { it.id != item.id }.take(15)
            }
        } catch (_: Exception) { }
        resolving = false
        // Start the first configured server automatically; no server-picking screen first.
        val first = providers.indices.firstOrNull { makeUrl(it) != null }
        if (first != null) startServer(first)
        else resolveMessage = if (kind == ContentKind.ANIME) "এই অ্যানিমের AniList ID বা উপযুক্ত সার্ভার পাওয়া যায়নি।" else "প্রথম সার্ভার প্রস্তুত নয়; নিচের সার্ভার থেকে বেছে নিন।"
    }

    LaunchedEffect(season, episode, animeLanguage) {
        if (!resolving && selectedServer >= 0) startServer(selectedServer)
    }

    Column(Modifier.fillMaxSize().background(StreamBg).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal=6.dp), verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick={ handlePlayerBack() }) { Icon(Icons.Default.ArrowBack, null, tint=Color.White) }
            Text(item.title, color=Color.White, fontSize=16.sp, maxLines=1)
        }

        // Keep the complete 16:9 video viewport visible; the rest of the page scrolls below it.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val playerHeight = maxWidth * 9f / 16f
            Box(
                Modifier.fillMaxWidth().padding(horizontal=10.dp).height((maxWidth - 20.dp) * 9f / 16f)
                    .background(Color.Black)
            ) {
                if (selectedUrl != null) {
                    key(item.id) {
                        ProviderWebPlayer(url=selectedUrl!!, modifier=Modifier.fillMaxSize(), onWebViewCreated={ activeWebView = it })
                    }
                } else {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment=Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color=StreamAccent, modifier=Modifier.size(28.dp))
                        Text(if (resolving) "প্রথম সার্ভার চালু হচ্ছে..." else resolveMessage,
                            color=Color.White, fontSize=12.sp, modifier=Modifier.padding(top=10.dp))
                    }
                }
            }
        }

        if (kind == ContentKind.SERIES || kind == ContentKind.ANIME) {
            Row(Modifier.fillMaxWidth().padding(horizontal=12.dp, vertical=5.dp), horizontalArrangement=Arrangement.spacedBy(8.dp), verticalAlignment=Alignment.CenterVertically) {
                if (kind == ContentKind.SERIES) {
                    CompactNumberField("Season", season) { season=it }
                } else {
                    FilterChip(selected=animeLanguage==AnimeLanguage.SUB,onClick={animeLanguage=AnimeLanguage.SUB},label={Text("Sub")})
                    FilterChip(selected=animeLanguage==AnimeLanguage.DUB,onClick={animeLanguage=AnimeLanguage.DUB},label={Text("Dub")})
                }
                CompactNumberField("Episode", episode) { episode=it }
            }
        }

        Text("SELECT SERVER", color=StreamAccent, fontSize=11.sp, modifier=Modifier.padding(start=14.dp, top=8.dp, bottom=6.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=12.dp), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            providers.forEachIndexed { index, provider ->
                val urlReady = makeUrl(index) != null
                val active = selectedServer == index
                Surface(
                    modifier=Modifier.widthIn(min=104.dp).clip(RoundedCornerShape(10.dp)).clickable(enabled=urlReady) { startServer(index) },
                    color=if (active) StreamAccent.copy(alpha=0.20f) else StreamPanel,
                    shape=RoundedCornerShape(10.dp),
                    border=if (active) androidx.compose.foundation.BorderStroke(1.dp,StreamAccent) else null
                ) {
                    Column(Modifier.padding(horizontal=12.dp, vertical=9.dp)) {
                        Text("Server ${index+1}",color=Color.White,fontSize=13.sp)
                        Text(provider.name,color=Color.LightGray,fontSize=10.sp,maxLines=1)
                        if (!urlReady) Text("Unavailable",color=Color.Gray,fontSize=9.sp)
                    }
                }
            }
        }
        if (resolveMessage.isNotBlank() && !resolving) {
            Text(resolveMessage,color=Color(0xFFFFC36A),fontSize=11.sp,modifier=Modifier.padding(horizontal=14.dp,vertical=4.dp))
        }

        Row(Modifier.fillMaxWidth().padding(start=14.dp,end=14.dp,top=12.dp,bottom=6.dp), verticalAlignment=Alignment.CenterVertically) {
            Text("You can also watch",color=Color.White,fontSize=16.sp)
            Spacer(Modifier.weight(1f))
            Text("MORE",color=StreamAccent,fontSize=10.sp)
        }
        LazyRow(contentPadding=PaddingValues(horizontal=12.dp, vertical=4.dp), horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            items(recommendations) { rec ->
                Column(Modifier.width(104.dp).clickable { onOpenRecommendation(rec) }) {
                    AsyncImage(model=rec.posterUrl,contentDescription=rec.title,modifier=Modifier.fillMaxWidth().height(142.dp).clip(RoundedCornerShape(9.dp)))
                    Text(rec.title,color=Color.White,fontSize=11.sp,maxLines=2,modifier=Modifier.padding(top=5.dp))
                }
            }
        }
    }
}

@Composable
private fun CompactNumberField(label: String, value: Int, onChange: (Int)->Unit) {
    OutlinedTextField(value=value.toString(),onValueChange={it.toIntOrNull()?.takeIf { n -> n in 1..999 }?.let(onChange)},
        label={Text(label,fontSize=10.sp)},singleLine=true,modifier=Modifier.width(112.dp),textStyle=androidx.compose.ui.text.TextStyle(fontSize=13.sp))
}

private val blockedAdHosts = setOf(
    "doubleclick.net", "googlesyndication.com", "googleadservices.com",
    "adservice.google.com", "adnxs.com", "popads.net", "popcash.net",
    "exoclick.com", "trafficjunky.net", "taboola.com", "outbrain.com",
    "criteo.com", "zedo.com", "propellerads.com", "adsterra.com",
    "onclickalgo.com", "onclickperformance.com"
)

private fun isBlockedAdUrl(rawUrl: String?): Boolean {
    val host = runCatching { android.net.Uri.parse(rawUrl ?: return false).host?.lowercase() }.getOrNull()
        ?: return false
    return blockedAdHosts.any { host == it || host.endsWith(".$it") }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun ProviderWebPlayer(url: String, modifier: Modifier = Modifier, onWebViewCreated: (WebView) -> Unit) {
    val context = LocalContext.current
    AndroidView(modifier=modifier.background(Color.Black),factory={
        WebView(context).apply {
            onWebViewCreated(this)
            // Keep the WebView video surface on the hardware-accelerated rendering path.
            setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.javaScriptEnabled=true
            settings.domStorageEnabled=true
            settings.useWideViewPort=true
            settings.loadWithOverviewMode=true
            settings.setSupportMultipleWindows(false)
            settings.javaScriptCanOpenWindowsAutomatically=false
            settings.mediaPlaybackRequiresUserGesture=false
            settings.loadsImagesAutomatically=true
            settings.allowFileAccess=false
            settings.allowContentAccess=false
            settings.mixedContentMode=android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            webChromeClient=object : WebChromeClient() {
                override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message?): Boolean = false
            }
            webViewClient=object: WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val target = request.url.toString()
                    val scheme=request.url.scheme?.lowercase()
                    return isBlockedAdUrl(target) || (scheme!="https" && scheme!="http")
                }

                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): android.webkit.WebResourceResponse? {
                    if (isBlockedAdUrl(request.url.toString())) {
                        return android.webkit.WebResourceResponse(
                            "text/plain", "utf-8", 204, "No Content",
                            emptyMap(), java.io.ByteArrayInputStream(ByteArray(0))
                        )
                    }
                    return super.shouldInterceptRequest(view, request)
                }
            }
            loadUrl(url)
        }
    },update={view->if(view.url!=url)view.loadUrl(url)})
}
