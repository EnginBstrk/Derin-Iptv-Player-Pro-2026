package com.deriniptv.playerpro.ui.vod

import android.content.Context
import android.content.res.Configuration
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.deriniptv.playerpro.data.repository.CategoryItem
import com.deriniptv.playerpro.data.repository.EpisodeItem
import com.deriniptv.playerpro.data.repository.XtreamRepository
import com.deriniptv.playerpro.ui.components.DrawerMenuItem
import com.deriniptv.playerpro.ui.components.FullScreenMediaPlayer
import com.deriniptv.playerpro.ui.components.PlayerRightDrawer
import com.deriniptv.playerpro.ui.components.buildConfiguredExoPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class VodItem(
    val id: Int = 0,
    val title: String = "",
    val posterUrl: String = "",
    val extension: String = "mp4",
    val categoryId: String = "",
    val isSeries: Boolean = false,
    val addedTime: Long = 0L
)

private val BgDarkBlue = Color(0xFF0A1120)
private val CardDarkBlue = Color(0xFF131E36)
private val SidebarDarkBlue = Color(0xFF0F172A)
private val AquaAccent = Color(0xFF00D2FF)
private val TextSecondary = Color(0xFF94A3B8)

@Composable
fun VodScreen(
    title: String,
    serverUrl: String,
    username: String,
    password: String,
    items: List<VodItem>,
    categories: List<CategoryItem> = emptyList(),
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val prefs = remember { appContext.getSharedPreferences("derin_iptv_prefs", Context.MODE_PRIVATE) }
    val aspectRatioMode = remember { prefs.getString("aspect_ratio", "Doldur (kırp)") ?: "Doldur (kırp)" }

    val nextCountdownSec = remember {
        val raw = prefs.getString("next_countdown", "8 sn") ?: "8 sn"
        raw.filter { it.isDigit() }.toIntOrNull() ?: 8
    }

    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val scope = rememberCoroutineScope()

    val isSeriesSection = title.contains("Dizi", ignoreCase = true)
    val recentPrefKey = if (isSeriesSection) "recent_series_ids" else "recent_movie_ids"

    var recentIds by remember(recentPrefKey) {
        val raw = prefs.getString(recentPrefKey, "") ?: ""
        val parsed = raw.split(",").mapNotNull { it.trim().toIntOrNull() }
        mutableStateOf(parsed)
    }

    var watchedIds by remember {
        mutableStateOf<Set<String>>(
            HashSet(prefs.getStringSet("watched_ids", emptySet()) ?: emptySet())
        )
    }

    fun toggleWatched(contentKey: String, forceWatched: Boolean? = null) {
        if (contentKey.isBlank()) return
        val updated = HashSet<String>(watchedIds)
        val shouldBeWatched = forceWatched ?: !updated.contains(contentKey)
        if (shouldBeWatched) updated.add(contentKey) else updated.remove(contentKey)
        watchedIds = updated
        prefs.edit().putStringSet("watched_ids", HashSet<String>(updated)).commit()
    }

    fun recordRecentlyWatched(itemId: Int) {
        if (itemId <= 0) return
        val updated = (listOf(itemId) + recentIds.filter { it != itemId }).take(50)
        recentIds = updated
        prefs.edit().putString(recentPrefKey, updated.joinToString(",")).commit()
    }

       val effectiveCategories = remember(categories) {
        val cleaned = categories.filter { it.id != "RECENT" && it.id != "NEW_ADDED" }
        val topSpecials = listOf(
            CategoryItem(id = "RECENT", name = "🕒 Son İzlenenler"),
            CategoryItem(id = "NEW_ADDED", name = "🆕 Son Eklenenler")
        )
        if (cleaned.isEmpty()) {
            topSpecials + listOf(CategoryItem(id = "ALL", name = "Tümü"))
        } else {
            topSpecials + cleaned
        }
    }

    var selectedCategoryId by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var playingUrl by remember { mutableStateOf<String?>(null) }
    var playingTitle by remember { mutableStateOf("") }
    var playingContentId by remember { mutableStateOf("") }
    var showRightDrawer by remember { mutableStateOf(false) }

    var selectedSeriesForEpisodes by remember { mutableStateOf<VodItem?>(null) }
    var episodes by remember { mutableStateOf<List<EpisodeItem>>(emptyList()) }
    var currentEpisodeIndex by remember { mutableIntStateOf(-1) }
    var isLoadingEpisodes by remember { mutableStateOf(false) }
    var nextEpisodeCountdown by remember { mutableIntStateOf(-1) }

    val filteredItems = remember(items, selectedCategoryId, searchQuery, recentIds) {
        val baseList = when (selectedCategoryId) {
            "RECENT" -> {
                val itemMap = items.associateBy { it.id }
                recentIds.mapNotNull { id -> itemMap[id] }
            }
            "NEW_ADDED" -> {
                items.sortedWith(
                    compareByDescending<VodItem> { it.addedTime }
                        .thenByDescending { it.id }
                ).take(120)
            }
            else -> {
                items.filter { item ->
                    selectedCategoryId == "ALL" || item.categoryId == selectedCategoryId
                }
            }
        }

        if (searchQuery.isBlank()) {
            baseList
        } else {
            baseList.filter { it.title.contains(searchQuery.trim(), ignoreCase = true) }
        }
    }

    val exoPlayer = remember {
        buildConfiguredExoPlayer(context, prefs).apply { playWhenReady = true }
    }

    fun playEpisodeAt(index: Int) {
        val seriesItem = selectedSeriesForEpisodes ?: return
        val ep = episodes.getOrNull(index) ?: return
        currentEpisodeIndex = index
        nextEpisodeCountdown = -1
        recordRecentlyWatched(seriesItem.id)
        toggleWatched("ep_${ep.id}", forceWatched = true)

        var cleanUrl = serverUrl.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            cleanUrl = "http://$cleanUrl"
        }
        val baseUrl = cleanUrl.trimEnd('/')
        playingTitle = "${seriesItem.title} - ${ep.title}"
        playingContentId = "series_${ep.id}"
        playingUrl = "$baseUrl/series/$username/$password/${ep.id}.${ep.extension}"
    }

    DisposableEffect(exoPlayer, currentEpisodeIndex, episodes) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    val hasNext = selectedSeriesForEpisodes != null &&
                        currentEpisodeIndex >= 0 &&
                        (currentEpisodeIndex + 1) < episodes.size
                    if (hasNext) {
                        nextEpisodeCountdown = nextCountdownSec
                    }
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    LaunchedEffect(nextEpisodeCountdown) {
        if (nextEpisodeCountdown > 0) {
            delay(1000L)
            nextEpisodeCountdown -= 1
        } else if (nextEpisodeCountdown == 0) {
            nextEpisodeCountdown = -1
            if (currentEpisodeIndex >= 0 && (currentEpisodeIndex + 1) < episodes.size) {
                playEpisodeAt(currentEpisodeIndex + 1)
            }
        }
    }

    LaunchedEffect(playingUrl) {
        playingUrl?.let { url ->
            exoPlayer.setMediaItem(MediaItem.fromUri(url))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }
    }

    fun openVodOrSeries(item: VodItem) {
        var cleanUrl = serverUrl.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            cleanUrl = "http://$cleanUrl"
        }
        val baseUrl = cleanUrl.trimEnd('/')

        if (!item.isSeries) {
            recordRecentlyWatched(item.id)
            toggleWatched("movie_${item.id}", forceWatched = true)
            currentEpisodeIndex = -1
            playingTitle = item.title
            playingContentId = "movie_${item.id}"
            playingUrl = "$baseUrl/movie/$username/$password/${item.id}.${item.extension}"
        } else {
            selectedSeriesForEpisodes = item
            isLoadingEpisodes = true
            scope.launch {
                val repo = XtreamRepository("$baseUrl/")
                repo.fetchSeriesEpisodes(username.trim(), password.trim(), item.id)
                    .onSuccess { episodes = it }
                    .onFailure { episodes = emptyList() }
                isLoadingEpisodes = false
            }
        }
    }

               DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    BackHandler {
        when {
            nextEpisodeCountdown >= 0 -> nextEpisodeCountdown = -1
            showRightDrawer -> showRightDrawer = false
            playingUrl != null -> {
                exoPlayer.stop()
                playingUrl = null
            }
            selectedSeriesForEpisodes != null -> {
                selectedSeriesForEpisodes = null
                episodes = emptyList()
                currentEpisodeIndex = -1
            }
            else -> onBack()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(BgDarkBlue)) {
        if (playingUrl != null) {
            FullScreenMediaPlayer(
                exoPlayer = exoPlayer,
                title = playingTitle,
                subtitle = title,
                contentId = playingContentId,
                isLiveTv = false,
                aspectRatioMode = aspectRatioMode,
                onOpenMenu = { showRightDrawer = true },
                onExitFullscreen = {
                    nextEpisodeCountdown = -1
                    exoPlayer.stop()
                    playingUrl = null
                }
            )

            if (nextEpisodeCountdown > 0 && (currentEpisodeIndex + 1) < episodes.size) {
                val nextEp = episodes[currentEpisodeIndex + 1]
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(24.dp)
                        .background(Color(0xE60F172A), RoundedCornerShape(12.dp))
                        .border(1.5.dp, AquaAccent, RoundedCornerShape(12.dp))
                        .clickable { playEpisodeAt(currentEpisodeIndex + 1) }
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Column {
                        Text(
                            text = "Sonraki bölüm ${nextEpisodeCountdown} sn içinde başlıyor...",
                            color = AquaAccent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = nextEp.title,
                            color = Color.White,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Hemen Geç (OK) • İptal (Geri)",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            if (showRightDrawer) {
                PlayerRightDrawer(
                    headerTitle = playingTitle,
                    headerSubtitle = title,
                    items = listOf(DrawerMenuItem.RELOAD_STREAM, DrawerMenuItem.EXIT_PLAYER),
                    onSelect = { menu ->
                        when (menu) {
                            DrawerMenuItem.RELOAD_STREAM -> {
                                exoPlayer.prepare()
                                exoPlayer.play()
                                showRightDrawer = false
                            }
                            DrawerMenuItem.EXIT_PLAYER -> {
                                nextEpisodeCountdown = -1
                                showRightDrawer = false
                                exoPlayer.stop()
                                playingUrl = null
                            }
                            else -> showRightDrawer = false
                        }
                    },
                    onDismiss = { showRightDrawer = false }
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .background(CardDarkBlue, RoundedCornerShape(8.dp))
                            .border(1.dp, Color(0xFF2B3F66), RoundedCornerShape(8.dp))
                            .clickable { onBack() }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("◄ Geri", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(12.dp))

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Ara...", color = TextSecondary, fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AquaAccent,
                            unfocusedBorderColor = Color(0xFF2B3F66),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = CardDarkBlue,
                            unfocusedContainerColor = CardDarkBlue
                        )
                    )
                }

                Row(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier
                            .weight(if (isPortrait) 0.34f else 0.24f)
                            .fillMaxHeight()
                            .background(SidebarDarkBlue, RoundedCornerShape(10.dp))
                            .padding(6.dp)
                    ) {
                        items(effectiveCategories) { cat ->
                            var isFocused by remember { mutableStateOf(false) }
                            val isSelected = selectedCategoryId == cat.id
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .background(
                                        when {
                                            isFocused -> AquaAccent.copy(alpha = 0.25f)
                                            isSelected -> Color(0xFF1E3A8A)
                                            else -> Color.Transparent
                                        },
                                        RoundedCornerShape(8.dp)
                                    )
                                    .border(
                                        if (isFocused) 1.5.dp else 0.dp,
                                        if (isFocused) AquaAccent else Color.Transparent,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .onFocusChanged { isFocused = it.isFocused }
                                    .focusable()
                                    .clickable { selectedCategoryId = cat.id }
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = cat.name,
                                    color = if (isSelected || isFocused) Color.White else TextSecondary,
                                    fontSize = 13.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))

                    val gridWeight = if (isPortrait) 0.66f else 0.76f

                    if (selectedCategoryId == "RECENT" && filteredItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(gridWeight)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Henüz izlenen içerik yok.",
                                color = TextSecondary,
                                fontSize = 15.sp
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(if (isPortrait) 2 else 4),
                            modifier = Modifier
                                .weight(gridWeight)
                                .fillMaxHeight(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filteredItems.take(500)) { item ->
                                var isFocused by remember { mutableStateOf(false) }
                                val itemKey = if (item.isSeries) "series_root_${item.id}" else "movie_${item.id}"
                                val isWatched = watchedIds.contains(itemKey)

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(CardDarkBlue, RoundedCornerShape(10.dp))
                                        .border(
                                            if (isFocused) 2.dp else 1.dp,
                                            if (isFocused) AquaAccent else Color(0xFF1E293B),
                                            RoundedCornerShape(10.dp)
                                        )
                                        .onFocusChanged { isFocused = it.isFocused }
                                        .focusable()
                                        .clickable { openVodOrSeries(item) }
                                        .padding(6.dp)
                                ) {
                                    Box(modifier = Modifier.fillMaxWidth().height(145.dp)) {
                                        AsyncImage(
                                            model = item.posterUrl,
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFF090D16))
                                        )
                                        if (isWatched) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(6.dp)
                                                    .background(Color(0xCC0F172A), RoundedCornerShape(6.dp))
                                                    .border(1.dp, AquaAccent, RoundedCornerShape(6.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "✓ İzlendi",
                                                    color = AquaAccent,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = item.title,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (selectedSeriesForEpisodes != null && playingUrl == null) {
            val firstEpisodeFocus = remember { FocusRequester() }
            val closeButtonFocus = remember { FocusRequester() }

                        val seasonsMap = remember(episodes) {
                episodes.groupBy { ep ->
                    val match = Regex("(?:S|Sezon|Season)\\s*0*(\\d+)", RegexOption.IGNORE_CASE).find(ep.title)
                    match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1
                }.toSortedMap()
            }
            val seasonNumbers = remember(seasonsMap) { seasonsMap.keys.toList() }
            var selectedSeason by remember(seasonNumbers) {
                mutableIntStateOf(seasonNumbers.firstOrNull() ?: 1)
            }
            val visibleEpisodes = remember(seasonsMap, selectedSeason) {
                seasonsMap[selectedSeason] ?: episodes
            }

            LaunchedEffect(isLoadingEpisodes, selectedSeason, visibleEpisodes) {
                if (!isLoadingEpisodes) {
                    delay(100)
                    try {
                        if (visibleEpisodes.isNotEmpty()) {
                            firstEpisodeFocus.requestFocus()
                        } else {
                            closeButtonFocus.requestFocus()
                        }
                    } catch (_: Exception) {}
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xD9000000))
                    .onPreviewKeyEvent { ev ->
                        if (ev.key == Key.Back && ev.type == KeyEventType.KeyUp) {
                            selectedSeriesForEpisodes = null
                            episodes = emptyList()
                            true
                        } else false
                    }
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(if (isPortrait) 0.92f else 0.65f)
                        .fillMaxHeight(0.85f)
                        .background(CardDarkBlue, RoundedCornerShape(16.dp))
                        .border(1.5.dp, AquaAccent, RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = selectedSeriesForEpisodes?.title ?: "Bölümler",
                            color = AquaAccent,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        selectedSeriesForEpisodes?.let { seriesItem ->
                            val seriesWatched = watchedIds.contains("series_root_${seriesItem.id}")
                            var markFocused by remember { mutableStateOf(false) }
                            Box(
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .background(if (markFocused) AquaAccent else SidebarDarkBlue, RoundedCornerShape(6.dp))
                                    .border(1.dp, AquaAccent, RoundedCornerShape(6.dp))
                                    .onFocusChanged { markFocused = it.isFocused }
                                    .focusable()
                                    .clickable {
                                        toggleWatched("series_root_${seriesItem.id}")
                                        Toast.makeText(
                                            context,
                                            if (!seriesWatched) "Dizi izlendi olarak işaretlendi" else "İzlendi işareti kaldırıldı",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (seriesWatched) "✓ İzlendi" else "İzlendi İşaretle",
                                    color = if (markFocused) Color.Black else AquaAccent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        var closeFocused by remember { mutableStateOf(false) }
                        Box(
                            modifier = Modifier
                                .focusRequester(closeButtonFocus)
                                .background(if (closeFocused) AquaAccent else SidebarDarkBlue, RoundedCornerShape(6.dp))
                                .border(1.dp, if (closeFocused) Color.White else Color.Transparent, RoundedCornerShape(6.dp))
                                .onFocusChanged { closeFocused = it.isFocused }
                                .onKeyEvent { ev ->
                                    if (ev.type == KeyEventType.KeyUp && (ev.key == Key.DirectionCenter || ev.key == Key.Enter)) {
                                        selectedSeriesForEpisodes = null
                                        episodes = emptyList()
                                        true
                                    } else false
                                }
                                .focusable()
                                .clickable {
                                    selectedSeriesForEpisodes = null
                                    episodes = emptyList()
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "✕ Kapat",
                                color = if (closeFocused) Color.Black else Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (seasonNumbers.size > 1) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(seasonNumbers) { seasonNum ->
                                var sFocused by remember { mutableStateOf(false) }
                                val isSelected = selectedSeason == seasonNum
                                Box(
                                    modifier = Modifier
                                        .background(
                                            when {
                                                sFocused -> AquaAccent
                                                isSelected -> Color(0xFF1E3A8A)
                                                else -> SidebarDarkBlue
                                            },
                                            RoundedCornerShape(8.dp)
                                        )
                                        .border(
                                            1.5.dp,
                                            if (sFocused || isSelected) AquaAccent else Color(0xFF2B3F66),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .onFocusChanged { sFocused = it.isFocused }
                                        .onKeyEvent { ev ->
                                            if (ev.type == KeyEventType.KeyUp && (ev.key == Key.DirectionCenter || ev.key == Key.Enter)) {
                                                selectedSeason = seasonNum
                                                true
                                            } else false
                                        }
                                        .focusable()
                                        .clickable { selectedSeason = seasonNum }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "$seasonNum. Sezon",
                                        color = if (sFocused) Color.Black else Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    when {
                        isLoadingEpisodes -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = AquaAccent)
                            }
                        }
                        visibleEpisodes.isEmpty() -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Bu dizi için bölüm bulunamadı.", color = TextSecondary, fontSize = 14.sp)
                            }
                        }
                        else -> {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(visibleEpisodes.size) { index ->
                                    val ep = visibleEpisodes[index]
                                    val globalIndex = episodes.indexOfFirst { it.id == ep.id }.let { if (it >= 0) it else index }
                                    val isEpWatched = watchedIds.contains("ep_${ep.id}")
                                    var isFocused by remember { mutableStateOf(false) }
                                    val focusMod = if (index == 0) Modifier.focusRequester(firstEpisodeFocus) else Modifier

                                    Row(
                                        modifier = focusMod
                                            .fillMaxWidth()
                                            .background(
                                                if (isFocused) Color(0xFF1E3A8A) else SidebarDarkBlue,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .border(
                                                1.dp,
                                                if (isFocused) AquaAccent else Color.Transparent,
                                                RoundedCornerShape(8.dp)
                                            )
                                            .onFocusChanged { isFocused = it.isFocused }
                                            .focusable()
                                            .clickable { playEpisodeAt(globalIndex) }
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = ep.title,
                                            color = if (isEpWatched) TextSecondary else Color.White,
                                            fontSize = 14.sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isEpWatched) {
                                            Text(
                                                text = "✓ İzlendi  ",
                                                color = Color(0xFF4ADE80),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = "▶ İzle",
                                            color = AquaAccent,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
