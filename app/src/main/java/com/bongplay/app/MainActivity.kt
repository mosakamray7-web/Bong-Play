package com.bongplay.app

import com.bongplay.app.downloads.DownloadsPage
import com.bongplay.app.streaming.ContentKind

import android.app.Activity
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.View
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.compose.ui.viewinterop.AndroidView

private val Bg = Color(0xFF08090D)
private val Panel = Color(0xFF171923)
private val Accent = Color(0xFFFF1744)
private val Muted = Color(0xFF9EA2B2)
private val BUILT_IN_TMDB_TOKEN = listOf("eyJhbGciOiJIUzI1NiJ9.eyJhdWQiOiJjNDkxNjM2OTU5OWI4YWM1NjBmMzBkNmQwYmJkZ", "DUwNyIsIm5iZiI6MTc5NTg0OTM0NC42MDE5OTk4LCJzdWIiOiI2YjBhN2M4MDJjOTE0MDF", "kMjA0ZWUyNWMiLCJzY29wZXMiOlsiYXBpX3JlYWQiXSwidmVyc2lvbiI6MX0.x1obu8X4nDC_WvIN07JaYHl7yLZCBteSGaTf67ZiET4").joinToString("")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { BongPlayApp() }
    }
}

@Composable
fun KidsChannelList(channels: List<KidsChannel>, onClick: (KidsChannel) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        Text("${channels.size} cartoon channels", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
        channels.forEach { channel ->
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(12.dp)).background(Panel)
                .clickable { onClick(channel) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF28233A)), contentAlignment = Alignment.Center) { Text("▶", color = Accent, fontSize = 20.sp) }
                Text(channel.name, modifier = Modifier.weight(1f).padding(start = 12.dp), fontWeight = FontWeight.SemiBold)
                Icon(Icons.Default.PlayCircle, null, tint = Accent, modifier = Modifier.size(26.dp))
            }
        }
    }
}

data class Tile(val title: String, val emoji: String, val detail: String)

@Composable
fun BongPlayApp() {
    val context = LocalContext.current
    var page by remember { mutableStateOf("Home") }
    var selected by remember { mutableStateOf("Featured Demo") }
    var selectedItem by remember { mutableStateOf<TmdbItem?>(null) }
    var selectedKind by remember { mutableStateOf(ContentKind.MOVIE) }
    var playerUrl by remember { mutableStateOf("") }
    var showPlayer by remember { mutableStateOf(false) }
    val token = BUILT_IN_TMDB_TOKEN
    var searchText by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var pageNumber by remember { mutableIntStateOf(1) }
    var loadingMore by remember { mutableStateOf(false) }
    var featuredMovies by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }
    var featuredSeries by remember { mutableStateOf<List<TmdbItem>>(emptyList()) }
    var showSplash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(1500); showSplash = false }

    LaunchedEffect(page, token, searchText) {
        pageNumber = 1
        loadingMore = false
        if (page in listOf("Movies", "Series", "Anime", "Search") && token.isNotBlank()) {
            loading = true; error = ""
            try {
                items = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    when (page) {
                        "Movies" -> TmdbApi.load(token, "movie", searchText, 1)
                        "Series" -> TmdbApi.load(token, "tv", searchText, 1)
                        "Anime" -> TmdbApi.loadAnime(token, searchText, 1)
                        else -> TmdbApi.search(token, searchText)
                    }
                }
            } catch (ex: Exception) { error = ex.message ?: "TMDB error"; items = emptyList() }
            loading = false
        } else { items = emptyList() }
    }
    LaunchedEffect(token) {
        try {
            val pair = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                TmdbApi.load(token, "movie", "") to TmdbApi.load(token, "tv", "")
            }
            featuredMovies = pair.first
            featuredSeries = pair.second
        } catch (_: Exception) { }
    }
    val loadMore: () -> Unit = {
        if (!loading && !loadingMore && page in listOf("Movies", "Series", "Anime") && items.isNotEmpty()) loadingMore = true
    }
    LaunchedEffect(loadingMore, page, searchText) {
        if (loadingMore) {
            val next = pageNumber + 1
            try {
                val more = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    when (page) {
                        "Movies" -> TmdbApi.load(token, "movie", searchText, next)
                        "Series" -> TmdbApi.load(token, "tv", searchText, next)
                        "Anime" -> TmdbApi.loadAnime(token, searchText, next)
                        else -> emptyList()
                    }
                }
                if (more.isNotEmpty()) { items = items + more; pageNumber = next }
            } catch (ex: Exception) { error = ex.message ?: "আরও লোড করা যায়নি" }
            loadingMore = false
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(background = Bg, surface = Panel, primary = Accent, onBackground = Color.White, onSurface = Color.White)) {
        Surface(Modifier.fillMaxSize(), color = Bg) {
            if (showSplash) {
                SplashScreen()
            } else if (showPlayer) {
                PlayerScreen(title = selected, url = playerUrl, onUrlChange = { playerUrl = it }, onBack = { showPlayer = false })
            } else if (selectedItem != null) {
                StreamingDetailPage(item = selectedItem!!, kind = selectedKind, token = token,
                    onBack = { selectedItem = null },
                    onOpenRecommendation = { selectedItem = it })
            } else {
                Column(Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 18.dp)) {
                        item {
                            Header(onSearch = { page = "Search" })
                            when (page) {
                                "Home" -> {
                                    Hero(onWatch = { selected = "Featured Demo"; playerUrl = ""; showPlayer = true })
                                    SectionTitle("Featured Movies")
                                    TmdbPosterRow(featuredMovies) { selectedItem = it; selectedKind = ContentKind.MOVIE }
                                    SectionTitle("Featured Series")
                                    TmdbPosterRow(featuredSeries) { selectedItem = it; selectedKind = ContentKind.SERIES }
                                    SectionTitle("Categories")
                                    CategoryGrid(listOf(
                                        Tile("Movies", "🎬", "Films"), Tile("Series", "📺", "Shows"), Tile("Anime", "🌸", "Anime"),
                                        Tile("Kids", "🧸", "Cartoon channels"), Tile("Cricket", "🏏", "Cricket"),
                                        Tile("WWE", "🤼", "Wrestling"), Tile("Sports", "⚽", "Sports")
                                    )) { page = it.title }
                                    if (featuredMovies.isEmpty() && featuredSeries.isEmpty()) {
                                        Text("TMDB থেকে কনটেন্ট লোড হচ্ছে...", color = Muted, modifier = Modifier.padding(16.dp))
                                    }
                                }
                                else -> {
                                    SectionTitle(page)
                                    if (page == "Downloads") {
                                        DownloadsPage()
                                    } else if (page == "Kids") {
                                        KidsChannelList(KidsChannels.all) { channel ->
                                            selected = channel.name
                                            playerUrl = channel.url
                                            showPlayer = true
                                        }
                                    } else if (page in listOf("Movies", "Series", "Anime", "Search")) {
                                        if (page == "Search") {
                                            OutlinedTextField(value = searchText, onValueChange = { searchText = it },
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), label = { Text("Search movies, series, anime...") }, singleLine = true)
                                            val suggestions = if (searchText.length >= 2) items.filter { it.title.startsWith(searchText, ignoreCase = true) }.take(6) else emptyList()
                                            if (suggestions.isNotEmpty()) {
                                                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(12.dp)).background(Panel)) {
                                                    suggestions.forEach { suggestion ->
                                                        Row(Modifier.fillMaxWidth().clickable { searchText = suggestion.title }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                            Icon(Icons.Default.Search, null, tint = Muted, modifier = Modifier.size(18.dp))
                                                            Text(suggestion.title, modifier = Modifier.padding(start = 10.dp), fontSize = 14.sp)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        if (token.isBlank()) Text("TMDB সংযোগ পাওয়া যাচ্ছে না। পরে আবার চেষ্টা করুন।", color = Muted, modifier = Modifier.padding(18.dp))
                                        else if (loading) Text("লোড হচ্ছে...", color = Muted, modifier = Modifier.padding(18.dp))
                                        else if (items.isEmpty()) Text(error.ifBlank { "কোনো কনটেন্ট পাওয়া যায়নি।" }, color = Muted, modifier = Modifier.padding(18.dp))
                                        else TmdbGrid(items, onClick = { selectedItem = it; selectedKind = when (page) { "Series" -> ContentKind.SERIES; "Anime" -> ContentKind.ANIME; else -> ContentKind.MOVIE } }, onLoadMore = loadMore, loadingMore = loadingMore)
                                    } else Text("এখানে চ্যানেল ও স্ট্রিম পরে যোগ করা হবে।", color = Muted, modifier = Modifier.padding(18.dp))
                                }
                            }
                        }
                    }
                    BottomNav(page) { page = it }
                }
            }
        }
    }
}

@Composable
fun TmdbPosterRow(items: List<TmdbItem>, onClick: (TmdbItem) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        items.take(15).forEach { item ->
            Column(Modifier.padding(end = 10.dp).width(124.dp).clickable { onClick(item) }) {
                coil.compose.AsyncImage(model = item.posterUrl, contentDescription = item.title,
                    modifier = Modifier.fillMaxWidth().height(165.dp).clip(RoundedCornerShape(10.dp)))
                Text(item.title, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 2, modifier = Modifier.padding(top = 6.dp))
                Text(item.year + "  ★ " + item.rating, color = Muted, fontSize = 10.sp)
            }
        }
    }
}

@Composable
fun TmdbGrid(items: List<TmdbItem>, onClick: (TmdbItem) -> Unit, onLoadMore: () -> Unit, loadingMore: Boolean) {
    val scroll = rememberScrollState()
    LaunchedEffect(scroll.value, scroll.maxValue, items.size) {
        if (scroll.maxValue > 0 && scroll.value >= scroll.maxValue - 260) onLoadMore()
    }
    Column(Modifier.fillMaxWidth().heightIn(max = 680.dp).verticalScroll(scroll).padding(horizontal = 12.dp)) {
        items.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                row.forEach { item ->
                    Column(Modifier.weight(1f).padding(bottom = 14.dp).clickable { onClick(item) }) {
                        coil.compose.AsyncImage(model = item.posterUrl, contentDescription = item.title,
                            modifier = Modifier.fillMaxWidth().height(165.dp).clip(RoundedCornerShape(9.dp)))
                        Text(item.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        Text(item.year + "  ★ " + item.rating, color = Muted, fontSize = 10.sp)
                    }
                }
                repeat(3-row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (loadingMore) {
            Row(Modifier.fillMaxWidth().padding(18.dp), horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(color = Accent, modifier = Modifier.size(22.dp))
                Text("  আরও কনটেন্ট লোড হচ্ছে...", color = Muted)
            }
        }
    }
}

@Composable
fun SplashScreen() {
    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(104.dp).clip(RoundedCornerShape(28.dp)).background(Color(0xFF111318)),
                contentAlignment = Alignment.Center) {
                Text("B.P", color = Color.White, fontSize = 37.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(18.dp))
            Text("Bong Play", color = Color(0xFF151515), fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(24.dp))
            CircularProgressIndicator(color = Color(0xFFE91E45), strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(10.dp))
            Text("Your entertainment starts here", color = Color.Gray, fontSize = 12.sp)
        }
    }
}

@Composable
fun Header(onSearch: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Bg).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("▶", color = Color(0xFFB13BFF), fontSize = 30.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.width(8.dp))
        Text("Bong ", fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
        Text("Play", color = Accent, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onSearch) { Icon(Icons.Default.Search, "Search", tint = Color.White) }
        Icon(Icons.Default.NotificationsNone, null, tint = Color.White, modifier = Modifier.size(25.dp))
    }
}

@Composable
fun Hero(onWatch: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(255.dp)
            .background(Brush.linearGradient(listOf(Color(0xFF32134D), Color(0xFF102C45), Color(0xFF090A10))))
            .padding(20.dp),
        contentAlignment = Alignment.BottomStart
    ) {
        Column {
            Text("BONG PLAY ORIGINAL", color = Color(0xFFFF8AAB), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("FEATURED", fontSize = 34.sp, fontWeight = FontWeight.Black)
            Text("Action  •  Drama  •  Adventure", color = Color.LightGray, fontSize = 13.sp)
            Spacer(Modifier.height(14.dp))
            Button(onClick = onWatch, colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
                Icon(Icons.Default.PlayArrow, null); Text("  Watch Now")
            }
        }
    }
}

@Composable
fun SectionTitle(title: String) {
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(22.dp).background(Accent, RoundedCornerShape(4.dp)))
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp))
        Spacer(Modifier.weight(1f))
        Text("See all  ›", color = Muted, fontSize = 12.sp)
    }
}

@Composable
fun ContinueCard(onClick: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 18.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(Panel).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(76.dp, 56.dp).clip(RoundedCornerShape(8.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF123A55), Color(0xFF34213D)))),
            contentAlignment = Alignment.Center) { Text("▶", fontSize = 25.sp) }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text("Continue Watching", fontWeight = FontWeight.SemiBold)
            Text("Demo title  •  Resume playback", color = Muted, fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress = { 0.42f }, color = Accent, trackColor = Color.DarkGray)
        }
        Icon(Icons.Default.PlayCircle, null, tint = Color.White, modifier = Modifier.size(30.dp))
    }
}

@Composable
fun CategoryGrid(items: List<Tile>, onClick: (Tile) -> Unit) {
    Column(Modifier.padding(horizontal = 14.dp)) {
        items.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                row.forEach { tile ->
                    Column(
                        Modifier.weight(1f).padding(vertical = 4.dp)
                            .height(94.dp).clip(RoundedCornerShape(12.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF28233A), Color(0xFF142B3C))))
                            .clickable { onClick(tile) }.padding(8.dp),
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(tile.emoji, fontSize = 26.sp)
                        Text(tile.title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun PosterRow(titles: List<String>, onClick: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        titles.forEachIndexed { index, title ->
            Column(Modifier.padding(end = 10.dp).width(124.dp).clickable { onClick(title) }) {
                Box(
                    Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(10.dp))
                        .background(Brush.linearGradient(
                            listOf(
                                listOf(Color(0xFF39233C), Color(0xFF132D42)),
                                listOf(Color(0xFF1E3B48), Color(0xFF4A1F32)),
                                listOf(Color(0xFF152B54), Color(0xFF39223C)),
                                listOf(Color(0xFF3A251D), Color(0xFF171B2D))
                            )[index % 4]
                        )),
                    contentAlignment = Alignment.Center
                ) { Text("▶", fontSize = 28.sp, color = Color.White) }
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
fun BottomNav(current: String, onSelect: (String) -> Unit) {
    val items = listOf("Home", "Movies", "Series", "Anime", "Kids", "Downloads")
    NavigationBar(containerColor = Color(0xFF101117), contentColor = Color.White) {
        items.forEachIndexed { index, item ->
            NavigationBarItem(
                selected = current == item,
                onClick = { onSelect(item) },
                icon = {
                    Icon(
                        when (index) {
                            0 -> Icons.Default.Home
                            1 -> Icons.Default.Movie
                            2 -> Icons.Default.VideoLibrary
                            3 -> Icons.Default.Pets
                            4 -> Icons.Default.Face
                            else -> Icons.Default.Download
                        }, contentDescription = item
                    )
                },
                label = { Text(item, fontSize = 10.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Accent, selectedTextColor = Accent,
                    indicatorColor = Color(0xFF35202A), unselectedIconColor = Muted,
                    unselectedTextColor = Muted
                )
            )
        }
    }
}

@Composable
fun PlayerScreen(title: String, url: String, onUrlChange: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? Activity
    var isLandscape by remember { mutableStateOf(false) }
    var playerStatus by remember { mutableStateOf("") }
    val player = remember { ExoPlayer.Builder(context).build() }

    LaunchedEffect(isLandscape) {
        activity?.requestedOrientation = if (isLandscape) ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        activity?.window?.decorView?.systemUiVisibility = if (isLandscape) {
            (View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
        } else {
            View.SYSTEM_UI_FLAG_VISIBLE
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                playerStatus = when (playbackState) {
                    Player.STATE_BUFFERING -> "লোড হচ্ছে..."
                    Player.STATE_READY -> ""
                    Player.STATE_ENDED -> "ভিডিও শেষ"
                    else -> playerStatus
                }
            }
            override fun onPlayerError(error: PlaybackException) {
                playerStatus = "এই চ্যানেলটি এখন চালানো যাচ্ছে না"
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
            activity?.window?.decorView?.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    LaunchedEffect(url) {
        if (url.isBlank()) {
            playerStatus = "এই কনটেন্টের প্লে লিংক এখনো যোগ করা হয়নি"
        } else {
            try {
                val uri = Uri.parse(url.trim())
                val path = (uri.path ?: "").lowercase()
                val itemBuilder = MediaItem.Builder().setUri(uri)
                if (path.endsWith(".m3u8")) itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
                else if (path.endsWith(".mp4")) itemBuilder.setMimeType(MimeTypes.VIDEO_MP4)
                playerStatus = "লোড হচ্ছে..."
                player.setMediaItem(itemBuilder.build())
                player.prepare()
                player.playWhenReady = true
            } catch (_: Exception) {
                playerStatus = "এই চ্যানেলটি এখন চালানো যাচ্ছে না"
            }
        }
    }

    if (isLandscape) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx -> PlayerView(ctx).apply {
                    this.player = player
                    useController = true
                    controllerAutoShow = true
                } }
            )
            Row(
                Modifier.align(Alignment.TopEnd).padding(12.dp)
                    .background(Color(0x99000000), RoundedCornerShape(24.dp))
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = {
                    isLandscape = false
                }) { Text("Portrait", color = Color.White) }
            }
            IconButton(
                onClick = { isLandscape = false; onBack() },
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                    .background(Color(0x99000000), RoundedCornerShape(50))
            ) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
            if (playerStatus.isNotBlank()) {
                Text(playerStatus, color = Color.White, fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp))
            }
        }
    } else {
        Column(Modifier.fillMaxSize().background(Bg)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) }
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Box(
                Modifier.fillMaxWidth().height(240.dp).background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx -> PlayerView(ctx).apply {
                        this.player = player
                        useController = true
                        controllerAutoShow = true
                    } }
                )
                TextButton(
                    onClick = { isLandscape = true },
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                        .background(Color(0x99000000), RoundedCornerShape(24.dp))
                ) { Text("Rotate", color = Color.White) }
                if (playerStatus.isNotBlank()) {
                    Text(playerStatus, color = Color.White, fontSize = 13.sp,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp))
                }
            }
            Spacer(Modifier.weight(1f))
        }
    }
}
