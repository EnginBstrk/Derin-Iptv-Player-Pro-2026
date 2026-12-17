package com.deriniptv.playerpro.ui.livetv

import android.content.Context
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.deriniptv.playerpro.data.repository.CatchupProgram
import com.deriniptv.playerpro.data.repository.CategoryItem
import com.deriniptv.playerpro.data.repository.XtreamRepository
import com.deriniptv.playerpro.ui.components.DrawerMenuItem
import com.deriniptv.playerpro.ui.components.FullScreenMediaPlayer
import com.deriniptv.playerpro.ui.components.PlayerRightDrawer
import com.deriniptv.playerpro.ui.components.buildConfiguredExoPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class ChannelItem(
    val streamId: Int = 0,
    val number: Int = 0,
    val name: String = "",
    val logoUrl: String = "",
    val categoryId: String = "",
    val hasCatchup: Boolean = false,
    val catchupDays: Int = 0,
    val currentProgram: String = "Canlı Yayın",
    val nextProgram: String = "Sonraki Program"
)

private val BgDarkBlue = Color(0xFF0A1120)
private val CardDarkBlue = Color(0xFF131E36)
private val SidebarDarkBlue = Color(0xFF0F172A)
private val NavRailDarkBlue = Color(0xFF070C18)
private val AquaAccent = Color(0xFF00D2FF)
private val TextSecondary = Color(0xFF94A3B8)

@Composable
fun LiveTvScreen(
    channels: List<ChannelItem>,
    categories: List<CategoryItem> = emptyList(),
    serverUrl: String = "",
    username: String = "",
    password: String = "",
    onlyCatchupChannels: Boolean = false,
    onBack: () -> Unit = {},
    onNavigateHome: () -> Unit = onBack,
    onNavigateMovies: () -> Unit = {},
    onNavigateSeries: () -> Unit = {},
    onNavigateSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("derin_iptv_prefs", Context.MODE_PRIVATE) }
    val catchupEnabled = remember { prefs.getBoolean("catchup_enabled", true) }
    val showCatchupBadge = remember { prefs.getBoolean("catchup_badge", true) }
    val epgEnabled = remember { prefs.getBoolean("epg_enabled", true) }
    val epgCacheMode = remember { prefs.getString("epg_cache", "Normal") ?: "Normal" }
    val autoReconnect = remember { prefs.getBoolean("auto_reconnect", true) }
    val showChannelNumbers = remember { prefs.getBoolean("channel_numbers", true) }
    val aspectRatioMode = remember { prefs.getString("aspect_ratio", "Doldur (kırp)") ?: "Doldur (kırp)" }

    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val scope = rememberCoroutineScope()

        // Sütun Odakları: 0 = Sol Navigasyon, 1 = Kategori Grupları, 2 = Kanal Listesi, 3 = Sağ Önizleme
    var focusedColumn by remember { mutableIntStateOf(1) }
    var pendingFocusColumn by remember { mutableStateOf<Int?>(null) }
    val navColumnFocus = remember { FocusRequester() }
    val categoryColumnFocus = remember { FocusRequester() }
    val channelColumnFocus = remember { FocusRequester() }
    val previewColumnFocus = remember { FocusRequester() }

    fun focusColumn(col: Int) {
        val targetCol = when {
            col <= 0 -> 0
            col == 1 && categories.isEmpty() -> 2
            col >= 3 && isPortrait -> 2
            col >= 3 -> 3
            else -> col
        }
        focusedColumn = targetCol
        pendingFocusColumn = targetCol
        try {
            when (targetCol) {
                0 -> navColumnFocus.requestFocus()
                1 -> categoryColumnFocus.requestFocus()
                2 -> channelColumnFocus.requestFocus()
                3 -> previewColumnFocus.requestFocus()
            }
        } catch (_: Exception) {}
    }

    var activeNavTab by remember(onlyCatchupChannels) {
        mutableStateOf(if (onlyCatchupChannels) "CATCHUP" else "LIVE_TV")
    }
    var favoriteIds by remember {
        mutableStateOf(prefs.getStringSet("favorite_channel_ids", emptySet()) ?: emptySet())
    }
    var selectedCategoryId by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }

    val baseChannels = remember(channels, activeNavTab, favoriteIds) {
        when (activeNavTab) {
            "CATCHUP" -> channels.filter { it.hasCatchup }
            "FAVORITES" -> channels.filter { favoriteIds.contains(it.streamId.toString()) }
            else -> channels
        }
    }

    val filteredChannels = remember(baseChannels, selectedCategoryId, searchQuery) {
        baseChannels.filter { ch ->
            val matchesCat = selectedCategoryId == "ALL" || ch.categoryId == selectedCategoryId
            val matchesSearch = searchQuery.isBlank() || ch.name.contains(searchQuery.trim(), ignoreCase = true)
            matchesCat && matchesSearch
        }
    }

    var selectedChannel by remember { mutableStateOf(baseChannels.firstOrNull()) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showRightDrawer by remember { mutableStateOf(false) }
    var showCatchupPanel by remember { mutableStateOf(false) }
    var catchupPrograms by remember { mutableStateOf<List<CatchupProgram>>(emptyList()) }
    var isLoadingCatchup by remember { mutableStateOf(false) }
    var activeCatchupTitle by remember { mutableStateOf<String?>(null) }
    var activeCatchupDurationMs by remember { mutableLongStateOf(0L) }
    var activeCatchupStartMillis by remember { mutableLongStateOf(0L) }
    var liveTimeshiftOffsetMin by remember { mutableIntStateOf(0) }
    var liveNowProgram by remember { mutableStateOf("Canlı Yayın") }
    var liveNextProgram by remember { mutableStateOf("Sonraki Program") }

        LaunchedEffect(channels, baseChannels) {
        if (selectedChannel == null && baseChannels.isNotEmpty()) {
            selectedChannel = baseChannels.first()
        }
    }

    LaunchedEffect(pendingFocusColumn, filteredChannels, selectedCategoryId) {
        val target = pendingFocusColumn ?: return@LaunchedEffect
        delay(80)
        try {
            when (target) {
                0 -> navColumnFocus.requestFocus()
                1 -> categoryColumnFocus.requestFocus()
                2 -> channelColumnFocus.requestFocus()
                3 -> previewColumnFocus.requestFocus()
            }
            focusedColumn = target
        } catch (_: Exception) {}
        pendingFocusColumn = null
    }

    val bufferPref = prefs.getString("buffer", "Otomatik")
    val reloadPref = prefs.getString("reload_sec", "10 sn")

    val exoPlayer = remember(bufferPref, reloadPref) {
        buildConfiguredExoPlayer(context, prefs).apply {
            playWhenReady = true
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED && activeCatchupTitle != null) {
                        val resumePos = currentPosition
                        if (activeCatchupDurationMs > 0L && resumePos < activeCatchupDurationMs - 10_000L) {
                            scope.launch {
                                delay(1000)
                                seekTo(resumePos)
                                prepare()
                                play()
                            }
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (autoReconnect) {
                        val lastPos = currentPosition
                        scope.launch {
                            delay(1500)
                            prepare()
                            if (activeCatchupTitle != null && lastPos > 0L) {
                                seekTo(lastPos)
                            }
                            play()
                        }
                    }
                }
            })
        }
    }

    LaunchedEffect(selectedChannel, serverUrl, username, password) {
        selectedChannel?.let { ch ->
            liveNowProgram = ch.currentProgram
            liveNextProgram = ch.nextProgram
            if (serverUrl.isNotBlank() && ch.streamId > 0) {
                activeCatchupTitle = null
                activeCatchupStartMillis = 0L
                var cleanUrl = serverUrl.trim()
                if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) cleanUrl = "http://$cleanUrl"
                val baseUrl = cleanUrl.trimEnd('/')
                val streamUrl = "$baseUrl/live/$username/$password/${ch.streamId}.m3u8"
                                exoPlayer.setMediaItem(MediaItem.fromUri(streamUrl))
                exoPlayer.volume = 1f
                exoPlayer.prepare()
                exoPlayer.playWhenReady = true
                exoPlayer.play()

                if (epgEnabled) {
                    launch {
                        val repo = XtreamRepository("$baseUrl/")
                        repo.fetchShortEpg(username.trim(), password.trim(), ch.streamId, epgCacheMode)
                            .onSuccess { (nowP, nextP) ->
                                liveNowProgram = nowP
                                liveNextProgram = nextP
                            }
                    }
                }
            }
        }
    }

    fun toggleFavorite(channel: ChannelItem?) {
        val ch = channel ?: return
        val idStr = ch.streamId.toString()
        val updated = favoriteIds.toMutableSet().apply {
            if (contains(idStr)) remove(idStr) else add(idStr)
        }
        favoriteIds = updated
        prefs.edit().putStringSet("favorite_channel_ids", updated).apply()
    }

    fun switchChannel(delta: Int) {
        if (filteredChannels.isEmpty()) return
        val currentIdx = filteredChannels.indexOfFirst { it.streamId == selectedChannel?.streamId }
        val nextIdx = if (currentIdx == -1) 0 else (currentIdx + delta + filteredChannels.size) % filteredChannels.size
        selectedChannel = filteredChannels[nextIdx]
    }

    var activeCatchupIndex by remember { mutableIntStateOf(-1) }

    fun loadCatchupForSelected() {
        val ch = selectedChannel ?: return
        if (serverUrl.isBlank() || ch.streamId <= 0) return
        showCatchupPanel = true
        isLoadingCatchup = true
        scope.launch {
            var cleanUrl = serverUrl.trim()
            if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) cleanUrl = "http://$cleanUrl"
            if (!cleanUrl.endsWith("/")) cleanUrl = "$cleanUrl/"
            val repo = XtreamRepository(cleanUrl)
            repo.fetchCatchupPrograms(username.trim(), password.trim(), ch.streamId)
                .onSuccess { catchupPrograms = it }
                .onFailure { catchupPrograms = emptyList() }
            isLoadingCatchup = false
        }
    }

    fun openCatchupForSelectedChannel() {
        loadCatchupForSelected()
    }

    fun playCatchupAtIndex(index: Int, list: List<CatchupProgram> = catchupPrograms) {
        val ch = selectedChannel ?: return
        if (index !in list.indices) return
        val prog = list[index]
        activeCatchupIndex = index

        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd:HH-mm", java.util.Locale.US)
        activeCatchupStartMillis = try {
            sdf.parse(prog.timeshiftStart)?.time ?: System.currentTimeMillis()
        } catch (_: Exception) {
            System.currentTimeMillis()
        }

        var cleanUrl = serverUrl.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) cleanUrl = "http://$cleanUrl"
        val baseUrl = cleanUrl.trimEnd('/')
        val ext = prefs.getString("catchup_format", "ts") ?: "ts"
        val timeshiftUrl = "$baseUrl/timeshift/${username.trim()}/${password.trim()}/${prog.durationMinutes}/${prog.timeshiftStart}/${ch.streamId}.m3u8"
        activeCatchupTitle = "⏪ ARŞİV: ${prog.title} (${prog.startFormatted})"
        activeCatchupDurationMs = prog.durationMinutes.toLong() * 60_000L
        exoPlayer.setMediaItem(MediaItem.fromUri(timeshiftUrl))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
        showCatchupPanel = false
        isFullscreen = true
    }

    fun returnToLiveStream() {
        val ch = selectedChannel ?: return
        activeCatchupIndex = -1
        activeCatchupTitle = null
        activeCatchupDurationMs = 0L
        activeCatchupStartMillis = 0L
        var cleanUrl = serverUrl.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) cleanUrl = "http://$cleanUrl"
        val liveUrl = "${cleanUrl.trimEnd('/')}/live/${username.trim()}/${password.trim()}/${ch.streamId}.ts"
        exoPlayer.setMediaItem(MediaItem.fromUri(liveUrl))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }
        val liveTimeshiftWindowMs = 6 * 60 * 60_000L // 6 saatlik birleşik geçmiş + canlı penceresi

    fun seekTimeshiftFromSlider(targetMs: Long) {
        val ch = selectedChannel ?: return
        if (!ch.hasCatchup || serverUrl.isBlank() || ch.streamId <= 0) return

        val nowMillis = System.currentTimeMillis()
        // Çubuğun sağ ucu (liveTimeshiftWindowMs) = ŞU AN (Canlı)
        // Sol tarafa gidildikçe doğrudan kaç dakika geriye gidildiği hesaplanır (5 dk, 10 dk, 15 dk...)
        val behindMs = (liveTimeshiftWindowMs - targetMs).coerceIn(0L, liveTimeshiftWindowMs)

        // Kullanıcı çubuğu en sağa (son 2 dakikanın içine) getirdiyse Canlı Yayına dön
        if (behindMs <= 2 * 60_000L) {
            returnToLiveStream()
            return
        }

        val targetEpochMs = nowMillis - behindMs
        // Seçilen dakikadan şu ana kadar kesintisiz akış süresi (önceki program + canlıya geçiş birleşik)
        val durationMinutes = (behindMs / 60_000L).toInt().coerceIn(5, 360)

        val timeshiftFormat = java.text.SimpleDateFormat("yyyy-MM-dd:HH-mm", java.util.Locale.US)
        val displayFormat = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
        val startParam = timeshiftFormat.format(java.util.Date(targetEpochMs))

        var cleanUrl = serverUrl.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) cleanUrl = "http://$cleanUrl"
        val baseUrl = cleanUrl.trimEnd('/')
        val ext = prefs.getString("catchup_format", "ts") ?: "ts"

        val timeshiftUrl = "$baseUrl/timeshift/${username.trim()}/${password.trim()}/$durationMinutes/$startParam/${ch.streamId}.$ext"
        activeCatchupStartMillis = targetEpochMs
        activeCatchupDurationMs = liveTimeshiftWindowMs
        activeCatchupTitle = "⏪ ${displayFormat.format(java.util.Date(targetEpochMs))} (-${durationMinutes} dk geriden)"

        exoPlayer.setMediaItem(MediaItem.fromUri(timeshiftUrl))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    fun playPreviousCatchupProgram() {
        val ch = selectedChannel ?: return
        if (!ch.hasCatchup || serverUrl.isBlank() || ch.streamId <= 0) return
        scope.launch {
            var cleanUrl = serverUrl.trim()
            if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) cleanUrl = "http://$cleanUrl"
            if (!cleanUrl.endsWith("/")) cleanUrl = "$cleanUrl/"

            val list = if (catchupPrograms.isNotEmpty()) {
                catchupPrograms
            } else {
                val loaded = XtreamRepository(cleanUrl)
                    .fetchCatchupPrograms(username.trim(), password.trim(), ch.streamId)
                    .getOrDefault(emptyList())
                catchupPrograms = loaded
                loaded
            }

            if (list.isNotEmpty()) {
                val nextIdx = if (activeCatchupIndex == -1) 0 else (activeCatchupIndex + 1).coerceAtMost(list.lastIndex)
                playCatchupAtIndex(nextIdx, list)
            } else {
                // EPG listesi boşsa otomatik 60 dakikalık bloklar halinde geri sar
                val stepBack = if (activeCatchupIndex == -1) 1 else (activeCatchupIndex + 1).coerceAtMost(168)
                activeCatchupIndex = stepBack
                val targetMillis = System.currentTimeMillis() - (stepBack * 60 * 60_000L)
                activeCatchupStartMillis = targetMillis
                val timeshiftFormat = java.text.SimpleDateFormat("yyyy-MM-dd:HH-mm", java.util.Locale.US)
                val displayFormat = java.text.SimpleDateFormat("dd.MM HH:mm", java.util.Locale.getDefault())
                val startParam = timeshiftFormat.format(java.util.Date(targetMillis))
                               val baseUrl = cleanUrl.trimEnd('/')
                val ext = prefs.getString("catchup_format", "ts") ?: "ts"
                val timeshiftUrl = "$baseUrl/timeshift/${username.trim()}/${password.trim()}/60/$startParam/${ch.streamId}.$ext"
                activeCatchupTitle = "⏪ ÖNCEKİ YAYIN (${displayFormat.format(java.util.Date(targetMillis))})"
                activeCatchupDurationMs = 60 * 60_000L
                exoPlayer.setMediaItem(MediaItem.fromUri(timeshiftUrl))
                exoPlayer.prepare()
                exoPlayer.playWhenReady = true
            }
        }
    }

    fun playNextCatchupProgram() {

        if (catchupPrograms.isEmpty() || activeCatchupIndex <= 0) {
            returnToLiveStream()
        } else {
            playCatchupAtIndex(activeCatchupIndex - 1, catchupPrograms)
        }
    }

    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    BackHandler {
        when {
            showCatchupPanel -> showCatchupPanel = false
            showRightDrawer -> showRightDrawer = false
            isFullscreen -> {
                isFullscreen = false
                focusColumn(2)
            }
            focusedColumn == 3 -> focusColumn(2)
            focusedColumn == 2 -> focusColumn(if (categories.isNotEmpty()) 1 else 0)
            focusedColumn == 1 -> focusColumn(0)
            else -> onBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDarkBlue)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown && !showRightDrawer && !showCatchupPanel && !isFullscreen) {
                    when (keyEvent.key) {
                        Key.Menu -> {
                            showRightDrawer = true
                            true
                        }
                        Key.DirectionLeft -> {
                            if (focusedColumn > 0) {
                                val prevCol = if (focusedColumn == 2 && categories.isEmpty()) 0 else focusedColumn - 1
                                focusColumn(prevCol)
                                true
                            } else false
                        }
                        Key.DirectionRight -> {
                            val maxCol = if (isPortrait) 2 else 3
                            if (focusedColumn < maxCol) {
                                val nextCol = if (focusedColumn == 0 && categories.isEmpty()) 2 else focusedColumn + 1
                                if (nextCol == 2 && filteredChannels.isNotEmpty() && filteredChannels.none { it.streamId == selectedChannel?.streamId }) {
                                    selectedChannel = filteredChannels.first()
                                }
                                focusColumn(nextCol)
                                true
                            } else false
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
    ) {
        when {
                       isFullscreen -> {
                FullScreenMediaPlayer(
                    exoPlayer = exoPlayer,
                    title = selectedChannel?.name ?: "Canlı Yayın",
                    subtitle = activeCatchupTitle ?: liveNowProgram,
                    isLiveTv = activeCatchupTitle == null,
                    hasCatchupSupport = catchupEnabled && selectedChannel?.hasCatchup == true,
                    isCatchup = activeCatchupTitle != null,
                    catchupDurationMs = if (activeCatchupDurationMs > 0L) activeCatchupDurationMs else liveTimeshiftWindowMs,
                    onSeekCatchup = { targetMs -> seekTimeshiftFromSlider(targetMs) },
                    aspectRatioMode = aspectRatioMode,
                    onChannelUp = { switchChannel(-1) },
                    onChannelDown = { switchChannel(1) },
                    onPreviousProgram = { playPreviousCatchupProgram() },
                    onNextProgram = { playNextCatchupProgram() },
                    onReturnToLive = { returnToLiveStream() },
                    onOpenCatchupGuide = {
                        isFullscreen = false
                        openCatchupForSelectedChannel()
                    },
                    onOpenMenu = { showRightDrawer = true },
                    onExitFullscreen = {
                        isFullscreen = false
                        exoPlayer.playWhenReady = true
                        focusColumn(2)
                    }
                )
            }

            isPortrait -> {
                PortraitLiveTvBody(
                    exoPlayer = exoPlayer,
                    activeNavTab = activeNavTab,
                    onSelectNavTab = { tab ->
                        when (tab) {
                            "HOME" -> onNavigateHome()
                            "MOVIES" -> onNavigateMovies()
                            "SERIES" -> onNavigateSeries()
                            "SETTINGS" -> onNavigateSettings()
                            else -> {
                                activeNavTab = tab
                                selectedCategoryId = "ALL"
                                focusColumn(if (categories.isNotEmpty()) 1 else 2)
                            }
                        }
                    },
                    navColumnFocus = navColumnFocus,
                    categoryColumnFocus = categoryColumnFocus,
                    channelColumnFocus = channelColumnFocus,
                    onColumnFocused = { focusedColumn = it },
                    categories = categories,
                    selectedCategoryId = selectedCategoryId,
                    onSelectCategory = { catId ->
                        selectedCategoryId = catId
                        val firstInCat = baseChannels.firstOrNull { catId == "ALL" || it.categoryId == catId }
                        if (firstInCat != null) {
                            selectedChannel = firstInCat
                        }
                        focusColumn(2)
                    },
                    channels = filteredChannels,
                    selectedChannel = selectedChannel,
                    onSelectChannel = { ch ->
                        if (selectedChannel == ch) isFullscreen = true else selectedChannel = ch
                    },
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    showBadge = catchupEnabled && showCatchupBadge,
                    showChannelNumbers = showChannelNumbers,
                    onToggleFullscreen = { isFullscreen = true }
                )
            }
            else -> {
                LandscapeLiveTvBody(
                    exoPlayer = exoPlayer,
                    activeNavTab = activeNavTab,
                    onSelectNavTab = { tab ->
                        when (tab) {
                            "HOME" -> onNavigateHome()
                            "MOVIES" -> onNavigateMovies()
                            "SERIES" -> onNavigateSeries()
                            "SETTINGS" -> onNavigateSettings()
                            else -> {
                                activeNavTab = tab
                                selectedCategoryId = "ALL"
                                focusColumn(if (categories.isNotEmpty()) 1 else 2)
                            }
                        }
                    },
                                       navColumnFocus = navColumnFocus,
                    categoryColumnFocus = categoryColumnFocus,
                    channelColumnFocus = channelColumnFocus,
                    previewColumnFocus = previewColumnFocus,
                    onColumnFocused = { focusedColumn = it },
                    categories = categories,
                    selectedCategoryId = selectedCategoryId,
                    onSelectCategory = { catId ->
                        selectedCategoryId = catId
                        val firstInCat = baseChannels.firstOrNull { catId == "ALL" || it.categoryId == catId }
                        if (firstInCat != null) {
                            selectedChannel = firstInCat
                        }
                        focusColumn(2)
                    },
                    channels = filteredChannels,
                    selectedChannel = selectedChannel,
                    isFavorite = selectedChannel != null && favoriteIds.contains(selectedChannel?.streamId.toString()),
                    onToggleFavorite = { toggleFavorite(selectedChannel) },
                    onSelectChannel = { ch ->
                        if (selectedChannel == ch) {
                            if (activeNavTab == "CATCHUP") loadCatchupForSelected() else isFullscreen = true
                        } else {
                            selectedChannel = ch
                            if (activeNavTab == "CATCHUP") loadCatchupForSelected()
                        }
                    },
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    nowProgramText = activeCatchupTitle ?: liveNowProgram,
                    nextProgramText = liveNextProgram,
                    showBadge = catchupEnabled && showCatchupBadge,
                    showChannelNumbers = showChannelNumbers,
                    onToggleFullscreen = {
                        isFullscreen = true
                        exoPlayer.playWhenReady = true
                    }
                )
            }
        }

                if (showCatchupPanel) {
            CatchupOverlayDialog(
                isPortrait = isPortrait,
                channelName = selectedChannel?.name ?: "",
                isLoading = isLoadingCatchup,
                programs = catchupPrograms,
                onPlay = { prog -> playCatchupAtIndex(catchupPrograms.indexOf(prog).coerceAtLeast(0)) },
                onClose = { showCatchupPanel = false }
            )
        }

        if (showRightDrawer) {
            val drawerItems = buildList {
                add(DrawerMenuItem.FULLSCREEN)
                add(DrawerMenuItem.RELOAD_STREAM)
                if (catchupEnabled && selectedChannel?.hasCatchup == true) {
                    add(DrawerMenuItem.CATCHUP_GUIDE)
                }
                add(DrawerMenuItem.EXIT_PLAYER)
            }
            PlayerRightDrawer(
                headerTitle = selectedChannel?.name ?: "Kanal Seçenekleri",
                headerSubtitle = "Kanal ${selectedChannel?.number ?: 0} • Derin İptv Pro",
                items = drawerItems,
                onSelect = { item ->
                    when (item) {
                        DrawerMenuItem.FULLSCREEN -> {
                            isFullscreen = !isFullscreen
                            showRightDrawer = false
                        }
                        DrawerMenuItem.RELOAD_STREAM -> {
                            exoPlayer.prepare()
                            exoPlayer.play()
                            showRightDrawer = false
                        }
                        DrawerMenuItem.CATCHUP_GUIDE -> {
                            showRightDrawer = false
                            loadCatchupForSelected()
                        }
                        DrawerMenuItem.EXIT_PLAYER -> {
                            showRightDrawer = false
                            if (isFullscreen) isFullscreen = false else onBack()
                        }
                        else -> showRightDrawer = false
                    }
                },
                onDismiss = { showRightDrawer = false }
            )
        }
    }
}

private data class NavTabItem(val id: String, val label: String, val icon: ImageVector)

private val LeftNavTabs = listOf(
    NavTabItem("HOME", "Ana Sayfa", Icons.Default.Home),
    NavTabItem("LIVE_TV", "Canlı TV", Icons.Default.LiveTv),
    NavTabItem("MOVIES", "Film", Icons.Default.Movie),
    NavTabItem("SERIES", "Dizi", Icons.Default.VideoLibrary),
    NavTabItem("CATCHUP", "Catch-Up", Icons.Default.History),
    NavTabItem("SETTINGS", "Ayarlar", Icons.Default.Settings)
)

@Composable
private fun LeftNavigationSidebar(
    activeTab: String,
    navColumnFocus: FocusRequester,
    onFocused: () -> Unit,
    onSelectTab: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .width(96.dp)
            .fillMaxHeight()
            .background(NavRailDarkBlue, RoundedCornerShape(12.dp))
            .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(12.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items(LeftNavTabs) { tab ->
            var isFocused by remember { mutableStateOf(false) }
            val isSelected = activeTab == tab.id
            val itemFocusMod = if (isSelected) Modifier.focusRequester(navColumnFocus) else Modifier

            Column(
                modifier = itemFocusMod
                    .fillMaxWidth()
                    .background(
                        when {
                            isFocused -> AquaAccent.copy(alpha = 0.28f)
                            isSelected -> Color(0xFF1E3A8A)
                            else -> Color.Transparent
                        },
                        RoundedCornerShape(10.dp)
                    )
                    .border(
                        if (isFocused) 1.5.dp else if (isSelected) 1.dp else 0.dp,
                        if (isFocused || isSelected) AquaAccent else Color.Transparent,
                        RoundedCornerShape(10.dp)
                    )
                    .onFocusChanged {
                        isFocused = it.isFocused
                        if (it.isFocused) onFocused()
                    }
                    .focusable()
                    .clickable { onSelectTab(tab.id) }
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = if (isSelected || isFocused) AquaAccent else TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = tab.label,
                    color = if (isSelected || isFocused) Color.White else TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PortraitLiveTvBody(
    exoPlayer: ExoPlayer,
    activeNavTab: String,
    onSelectNavTab: (String) -> Unit,
    navColumnFocus: FocusRequester,
    categoryColumnFocus: FocusRequester,
    channelColumnFocus: FocusRequester,
    onColumnFocused: (Int) -> Unit,
    categories: List<CategoryItem>,
    selectedCategoryId: String,
    onSelectCategory: (String) -> Unit,
    channels: List<ChannelItem>,
    selectedChannel: ChannelItem?,
    onSelectChannel: (ChannelItem) -> Unit,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    showBadge: Boolean,
    showChannelNumbers: Boolean,
    onToggleFullscreen: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .background(Color.Black, RoundedCornerShape(12.dp))
                .border(1.5.dp, AquaAccent, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .clickable { onToggleFullscreen() }
        ) {
                                 key(selectedChannel?.streamId) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = false
                            keepScreenOn = true
                            setShutterBackgroundColor(android.graphics.Color.BLACK)
                            setBackgroundColor(android.graphics.Color.BLACK)
                        }
                    },
                    update = { view ->
                        view.player = null
                        view.player = exoPlayer
                        view.resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                        exoPlayer.volume = 1f
                        if (exoPlayer.playbackState == Player.STATE_IDLE) {
                            exoPlayer.prepare()
                        }
                        exoPlayer.playWhenReady = true
                        exoPlayer.play()
                    },
                        modifier = Modifier.fillMaxSize()
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LeftNavigationSidebar(
                activeTab = activeNavTab,
                navColumnFocus = navColumnFocus,
                onFocused = { onColumnFocused(0) },
                onSelectTab = onSelectNavTab
            )
            if (categories.isNotEmpty()) {
                val hasSelectedCategory = remember(categories, selectedCategoryId) {
                    categories.any { it.id == selectedCategoryId }
                }
                LazyColumn(
                    modifier = Modifier
                        .weight(0.35f)
                        .fillMaxHeight()
                        .background(SidebarDarkBlue, RoundedCornerShape(10.dp))
                        .padding(4.dp)
                ) {
                    itemsIndexed(categories, key = { _, cat -> cat.id }) { index, cat ->
                        var isFocused by remember { mutableStateOf(false) }
                        val isSelected = selectedCategoryId == cat.id
                        val shouldAttachFocus = isSelected || (!hasSelectedCategory && index == 0)
                        val catFocusMod = if (shouldAttachFocus) Modifier.focusRequester(categoryColumnFocus) else Modifier
                        Box(
                            modifier = catFocusMod
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .background(
                                    when {
                                        isFocused -> AquaAccent.copy(alpha = 0.28f)
                                        isSelected -> Color(0xFF1E3A8A)
                                        else -> Color.Transparent
                                    },
                                    RoundedCornerShape(6.dp)
                                )
                                .border(if (isFocused) 1.5.dp else 0.dp, if (isFocused) AquaAccent else Color.Transparent, RoundedCornerShape(6.dp))
                                .onFocusChanged {
                                    isFocused = it.isFocused
                                    if (it.isFocused) onColumnFocused(1)
                                }
                                .focusable()
                                .clickable { onSelectCategory(cat.id) }
                                .padding(8.dp)
                        ) {
                            Text(
                                text = cat.name,
                                color = if (isSelected || isFocused) Color.White else TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            val hasSelectedInList = remember(channels, selectedChannel) {
                channels.any { it.streamId == selectedChannel?.streamId }
            }
            LazyColumn(modifier = Modifier.weight(0.65f).fillMaxHeight()) {
                itemsIndexed(channels, key = { _, ch -> ch.streamId }) { index, channel ->
                    var isFocused by remember { mutableStateOf(false) }
                    val isSelected = selectedChannel?.streamId == channel.streamId
                    val shouldAttachFocus = isSelected || (!hasSelectedInList && index == 0)
                    val chFocusMod = if (shouldAttachFocus) Modifier.focusRequester(channelColumnFocus) else Modifier
                    Row(
                        modifier = chFocusMod
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .background(
                                when {
                                    isFocused -> AquaAccent.copy(alpha = 0.28f)
                                    isSelected -> Color(0xFF1E3A8A)
                                    else -> CardDarkBlue
                                },
                                RoundedCornerShape(8.dp)
                            )
                            .border(if (isFocused) 1.5.dp else 0.dp, if (isFocused) AquaAccent else Color.Transparent, RoundedCornerShape(8.dp))
                            .onFocusChanged {
                                isFocused = it.isFocused
                                if (it.isFocused) onColumnFocused(2)
                            }
                            .focusable()
                            .clickable { onSelectChannel(channel) }
                            .padding(horizontal = 8.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showChannelNumbers) {
                            Text(channel.number.toString(), color = TextSecondary, fontSize = 11.sp, modifier = Modifier.width(28.dp))
                        }
                        AsyncImage(model = channel.logoUrl, contentDescription = channel.name, modifier = Modifier.size(24.dp).padding(end = 6.dp))
                        Text(
                            text = channel.name,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (showBadge && channel.hasCatchup) {
                            Text("⏪", fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LandscapeLiveTvBody(
    exoPlayer: ExoPlayer,
    activeNavTab: String,
    onSelectNavTab: (String) -> Unit,
    navColumnFocus: FocusRequester,
    categoryColumnFocus: FocusRequester,
    channelColumnFocus: FocusRequester,
    previewColumnFocus: FocusRequester,
    onColumnFocused: (Int) -> Unit,
    categories: List<CategoryItem>,
    selectedCategoryId: String,
    onSelectCategory: (String) -> Unit,
    channels: List<ChannelItem>,
    selectedChannel: ChannelItem?,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onSelectChannel: (ChannelItem) -> Unit,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    nowProgramText: String,
    nextProgramText: String,
    showBadge: Boolean,
    showChannelNumbers: Boolean,
    onOpenCatchup: () -> Unit = {},
    onToggleFullscreen: () -> Unit
) {
    val categoryListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val channelListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(selectedCategoryId, activeNavTab) {
        channelListState.scrollToItem(0)
    }

    Row(modifier = Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        LeftNavigationSidebar(
            activeTab = activeNavTab,
            navColumnFocus = navColumnFocus,
            onFocused = { onColumnFocused(0) },
            onSelectTab = onSelectNavTab
        )

        if (categories.isNotEmpty()) {
            val hasSelectedCategory = remember(categories, selectedCategoryId) {
                categories.any { it.id == selectedCategoryId }
            }
            LazyColumn(
                state = categoryListState,
                modifier = Modifier
                    .weight(0.20f)
                    .fillMaxHeight()
                    .background(SidebarDarkBlue, RoundedCornerShape(12.dp))
                    .padding(6.dp)
            ) {
                itemsIndexed(categories, key = { index, cat -> "${cat.id}_$index" }) { index, cat ->
                    var isFocused by remember { mutableStateOf(false) }
                    val isSelected = selectedCategoryId == cat.id
                    val shouldAttachFocus = isSelected || (!hasSelectedCategory && index == 0)
                    val catFocusMod = if (shouldAttachFocus) Modifier.focusRequester(categoryColumnFocus) else Modifier
                    Box(
                        modifier = catFocusMod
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
                            .border(if (isFocused) 1.5.dp else 0.dp, if (isFocused) AquaAccent else Color.Transparent, RoundedCornerShape(8.dp))
                            .onFocusChanged {
                                isFocused = it.isFocused
                                if (it.isFocused) {
                                    onColumnFocused(1)
                                    coroutineScope.launch {
                                        categoryListState.animateScrollToItem(index)
                                    }
                                }
                            }
                            .onKeyEvent { keyEvent ->
                                if (keyEvent.type == KeyEventType.KeyDown && keyEvent.key == Key.DirectionRight) {
                                    if (channels.isNotEmpty()) {
                                        coroutineScope.launch {
                                            channelListState.scrollToItem(0)
                                            delay(40)
                                            try { channelColumnFocus.requestFocus() } catch (_: Exception) {}
                                        }
                                        true
                                    } else {
                                        false
                                    }
                                } else {
                                    false
                                }
                            }
                            .focusable()
                            .clickable { onSelectCategory(cat.id) }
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
        }

        Column(modifier = Modifier.weight(0.36f).fillMaxHeight()) {
            val selectedIndex = remember(channels, selectedChannel) {
                channels.indexOfFirst { it.streamId == selectedChannel?.streamId }
            }
            val targetFocusIndex = if (selectedIndex in 0..7) selectedIndex else 0

            LazyColumn(
                state = channelListState,
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(channels, key = { index, ch -> "${ch.streamId}_$index" }) { index, channel ->
                    var isFocused by remember { mutableStateOf(false) }
                    val isSelected = selectedChannel?.streamId == channel.streamId
                    val shouldAttachFocus = (index == targetFocusIndex)
                    val chFocusMod = if (shouldAttachFocus) Modifier.focusRequester(channelColumnFocus) else Modifier
                    Row(
                        modifier = chFocusMod
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .background(
                                when {
                                    isFocused -> AquaAccent.copy(alpha = 0.28f)
                                    isSelected -> Color(0xFF1E3A8A)
                                    else -> CardDarkBlue
                                },
                                RoundedCornerShape(8.dp)
                            )
                            .border(if (isFocused) 1.5.dp else 0.dp, if (isFocused) AquaAccent else Color.Transparent, RoundedCornerShape(8.dp))
                            .onFocusChanged {
                                isFocused = it.isFocused
                                if (it.isFocused) {
                                    onColumnFocused(2)
                                    coroutineScope.launch {
                                        channelListState.animateScrollToItem(index)
                                    }
                                }
                            }
                            .onKeyEvent { keyEvent ->
                                if (keyEvent.type == KeyEventType.KeyDown &&
                                    (keyEvent.key == Key.DirectionCenter || keyEvent.key == Key.Enter)
                                ) {
                                    onSelectChannel(channel)
                                    true
                                } else {
                                    false
                                }
                            }
                            .focusable()
                            .clickable { onSelectChannel(channel) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showChannelNumbers) {
                            Text(channel.number.toString(), color = TextSecondary, fontSize = 12.sp, modifier = Modifier.width(32.dp))
                        }
                        AsyncImage(model = channel.logoUrl, contentDescription = channel.name, modifier = Modifier.size(28.dp).padding(end = 8.dp))
                        Text(
                            text = channel.name,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (showBadge && channel.hasCatchup) {
                            Text("⏪", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(0.44f)
                .fillMaxHeight()
                .background(SidebarDarkBlue, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            var previewFocused by remember { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .focusRequester(previewColumnFocus)
                    .fillMaxWidth()
                    .weight(0.68f)
                    .background(Color.Black, RoundedCornerShape(10.dp))
                    .border(if (previewFocused) 2.dp else 1.5.dp, AquaAccent, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .onFocusChanged {
                        previewFocused = it.isFocused
                        if (it.isFocused) onColumnFocused(3)
                    }
                    .onKeyEvent { keyEvent ->
                        if (keyEvent.type == KeyEventType.KeyDown &&
                            (keyEvent.key == Key.DirectionCenter || keyEvent.key == Key.Enter)
                        ) {
                            onToggleFullscreen()
                            true
                        } else {
                            false
                        }
                    }
                                        .focusable()
                    .clickable { onToggleFullscreen() }
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = false
                            keepScreenOn = true
                        }
                    },
                    update = { view ->
                        if (view.player != exoPlayer) {
                            view.player = exoPlayer
                        }
                        view.resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                        exoPlayer.volume = 1f
                        if (exoPlayer.playbackState == Player.STATE_IDLE) {
                            exoPlayer.prepare()
                        }
                        exoPlayer.playWhenReady = true
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.32f)
                    .background(CardDarkBlue, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = selectedChannel?.name ?: "Kanal Seçilmedi",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Şu An: $nowProgramText",
                    color = AquaAccent,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Sonraki: $nextProgramText",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CatchupOverlayDialog(
    channelName: String,
    isPortrait: Boolean,
    isLoading: Boolean,
    programs: List<CatchupProgram>,
    onPlay: (CatchupProgram) -> Unit,
    onClose: () -> Unit
) {
    val firstItemFocus = remember { FocusRequester() }
    val closeBtnFocus = remember { FocusRequester() }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    // Kumandadan Geri (Back) tuşuna basıldığında sadece bu pencereyi kapat
    BackHandler {
        onClose()
    }

    LaunchedEffect(isLoading, programs) {
        delay(150)
        try {
            if (!isLoading && programs.isNotEmpty()) {
                firstItemFocus.requestFocus()
            } else {
                closeBtnFocus.requestFocus()
            }
        } catch (_: Exception) {}
    }

    // Dialog kullanarak odağı (focus) arka plandaki kanal listesinden tamamen izole ediyoruz
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xD9000000)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(if (isPortrait) 0.92f else 0.62f)
                    .fillMaxHeight(0.84f)
                    .background(CardDarkBlue, RoundedCornerShape(16.dp))
                    .border(1.5.dp, AquaAccent, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "⏪ $channelName - Geçmiş Yayınlar",
                        color = AquaAccent,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    var closeFocused by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .focusRequester(closeBtnFocus)
                            .background(if (closeFocused) AquaAccent else SidebarDarkBlue, RoundedCornerShape(6.dp))
                            .border(1.5.dp, if (closeFocused) Color.White else Color.Transparent, RoundedCornerShape(6.dp))
                            .onFocusChanged { closeFocused = it.isFocused }
                            .focusable()
                            .clickable { onClose() }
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
                Spacer(modifier = Modifier.height(12.dp))
                when {
                    isLoading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = AquaAccent)
                        }
                    }
                    programs.isEmpty() -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Bu kanal için geçmiş yayın bulunamadı.", color = TextSecondary, fontSize = 14.sp)
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(programs) { index, prog ->
                                var isFocused by remember { mutableStateOf(false) }
                                val focusMod = if (index == 0) Modifier.focusRequester(firstItemFocus) else Modifier
                                Row(
                                    modifier = focusMod
                                        .fillMaxWidth()
                                        .background(
                                            if (isFocused) Color(0xFF1E3A8A) else SidebarDarkBlue,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .border(
                                            1.5.dp,
                                            if (isFocused) AquaAccent else Color.Transparent,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .onFocusChanged {
                                            isFocused = it.isFocused
                                            if (it.isFocused) {
                                                coroutineScope.launch {
                                                    listState.animateScrollToItem(index)
                                                }
                                            }
                                        }
                                        .onKeyEvent { keyEvent ->
                                            if (keyEvent.type == KeyEventType.KeyDown &&
                                                (keyEvent.key == Key.DirectionCenter || keyEvent.key == Key.Enter)
                                            ) {
                                                onPlay(prog)
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                        .focusable()
                                        .clickable { onPlay(prog) }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = prog.startFormatted,
                                        color = AquaAccent,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.width(105.dp)
                                    )
                                    Text(
                                        text = prog.title,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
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
