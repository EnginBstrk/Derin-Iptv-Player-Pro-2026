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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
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
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("derin_iptv_prefs", Context.MODE_PRIVATE) }
    val catchupEnabled = remember { prefs.getBoolean("catchup_enabled", true) }
    val showCatchupBadge = remember { prefs.getBoolean("catchup_badge", true) }
    val autoReconnect = remember { prefs.getBoolean("auto_reconnect", true) }
    val showChannelNumbers = remember { prefs.getBoolean("channel_numbers", true) }
    val aspectRatioMode = remember { prefs.getString("aspect_ratio", "Doldur (kırp)") ?: "Doldur (kırp)" }

    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val scope = rememberCoroutineScope()

    var selectedCategoryId by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }

    val baseChannels = remember(channels, onlyCatchupChannels) {
        if (onlyCatchupChannels) channels.filter { it.hasCatchup } else channels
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

    LaunchedEffect(baseChannels) {
        if (baseChannels.isNotEmpty() && (selectedChannel == null || !baseChannels.contains(selectedChannel))) {
            selectedChannel = baseChannels.first()
        }
    }

    val exoPlayer = remember {
        buildConfiguredExoPlayer(context, prefs).apply {
            playWhenReady = true
            addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    if (autoReconnect) {
                        scope.launch {
                            delay(2000)
                            prepare()
                            play()
                        }
                    }
                }
            })
        }
    }

    LaunchedEffect(selectedChannel, serverUrl, username, password) {
        selectedChannel?.let { ch ->
            if (serverUrl.isNotBlank() && ch.streamId > 0) {
                activeCatchupTitle = null
                val baseUrl = serverUrl.trimEnd('/')
                val streamUrl = "$baseUrl/live/$username/$password/${ch.streamId}.m3u8"
                exoPlayer.setMediaItem(MediaItem.fromUri(streamUrl))
                exoPlayer.prepare()
                exoPlayer.playWhenReady = true
            }
        }
    }

    fun switchChannel(delta: Int) {
        if (filteredChannels.isEmpty()) return
        val currentIdx = filteredChannels.indexOfFirst { it.streamId == selectedChannel?.streamId }
        val nextIdx = if (currentIdx == -1) 0 else (currentIdx + delta + filteredChannels.size) % filteredChannels.size
        selectedChannel = filteredChannels[nextIdx]
    }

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

    fun playCatchupProgram(prog: CatchupProgram) {
        val ch = selectedChannel ?: return
        val baseUrl = serverUrl.trimEnd('/')
        val timeshiftUrl = "$baseUrl/timeshift/$username/$password/${prog.durationMinutes}/${prog.timeshiftStart}/${ch.streamId}.ts"
        activeCatchupTitle = "⏪ ARŞİV: ${prog.title} (${prog.startFormatted})"
        exoPlayer.setMediaItem(MediaItem.fromUri(timeshiftUrl))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
        showCatchupPanel = false
        isFullscreen = true
    }

    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    BackHandler {
        when {
            showCatchupPanel -> showCatchupPanel = false
            showRightDrawer -> showRightDrawer = false
            isFullscreen -> isFullscreen = false
            else -> onBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDarkBlue)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown && !showRightDrawer && !showCatchupPanel) {
                    when (keyEvent.key) {
                        Key.Menu -> {
                            showRightDrawer = true
                            true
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
                    subtitle = activeCatchupTitle ?: (selectedChannel?.currentProgram ?: ""),
                    isLiveTv = true,
                    aspectRatioMode = aspectRatioMode,
                    onChannelUp = { switchChannel(-1) },
                    onChannelDown = { switchChannel(1) },
                    onOpenMenu = { showRightDrawer = true },
                    onExitFullscreen = { isFullscreen = false }
                )
            } isPortrait -> {
                PortraitLiveTvBody(
                    exoPlayer = exoPlayer,
                    categories = categories,
                    selectedCategoryId = selectedCategoryId,
                    onSelectCategory = { selectedCategoryId = it },
                    channels = filteredChannels,
                    selectedChannel = selectedChannel,
                    onSelectChannel = { ch ->
                        if (selectedChannel == ch) isFullscreen = true else selectedChannel = ch
                    },
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    onlyCatchup = onlyCatchupChannels,
                    showBadge = catchupEnabled && showCatchupBadge,
                    showChannelNumbers = showChannelNumbers,
                    onToggleFullscreen = { isFullscreen = true }
                )
            }
            else -> {
                LandscapeLiveTvBody(
                    exoPlayer = exoPlayer,
                    categories = categories,
                    selectedCategoryId = selectedCategoryId,
                    onSelectCategory = { selectedCategoryId = it },
                    channels = filteredChannels,
                    selectedChannel = selectedChannel,
                    onSelectChannel = { ch ->
                        if (selectedChannel == ch) {
                            if (onlyCatchupChannels) loadCatchupForSelected() else isFullscreen = true
                        } else {
                            selectedChannel = ch
                            if (onlyCatchupChannels) loadCatchupForSelected()
                        }
                    },
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    onlyCatchup = onlyCatchupChannels,
                    activeCatchupTitle = activeCatchupTitle,
                    showBadge = catchupEnabled && showCatchupBadge,
                    showChannelNumbers = showChannelNumbers,
                    onToggleFullscreen = { isFullscreen = true },
                    onOpenOptions = { showRightDrawer = true }
                )
            }
        }

        if (showCatchupPanel) {
            CatchupOverlayDialog(
                channelName = selectedChannel?.name ?: "",
                isPortrait = isPortrait,
                isLoading = isLoadingCatchup,
                programs = catchupPrograms,
                onPlay = { playCatchupProgram(it) },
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

@Composable
private fun PortraitLiveTvBody(
    exoPlayer: ExoPlayer,
    categories: List<CategoryItem>,
    selectedCategoryId: String,
    onSelectCategory: (String) -> Unit,
    channels: List<ChannelItem>,
    selectedChannel: ChannelItem?,
    onSelectChannel: (ChannelItem) -> Unit,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onlyCatchup: Boolean,
    showBadge: Boolean,
    showChannelNumbers: Boolean,
    onToggleFullscreen: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .background(Color.Black, RoundedCornerShape(12.dp))
                .border(1.5.dp, AquaAccent, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .clickable { onToggleFullscreen() }
        ) {
            AndroidView(
                factory = { ctx -> PlayerView(ctx).apply { player = exoPlayer; useController = false } },
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text(if (onlyCatchup) "Catch-Up kanalı ara..." else "Kanal ara...", color = TextSecondary, fontSize = 13.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().height(50.dp),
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
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxSize()) {
            if (categories.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .weight(0.36f)
                        .fillMaxHeight()
                        .background(SidebarDarkBlue, RoundedCornerShape(10.dp))
                        .padding(4.dp)
                ) {
                    items(categories) { cat ->
                        val isSelected = selectedCategoryId == cat.id
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .background(if (isSelected) Color(0xFF1E3A8A) else Color.Transparent, RoundedCornerShape(6.dp))
                                .clickable { onSelectCategory(cat.id) }
                                .padding(8.dp)
                        ) {
                            Text(
                                text = cat.name,
                                color = if (isSelected) Color.White else TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
            LazyColumn(modifier = Modifier.weight(0.64f).fillMaxHeight()) {
                items(channels) { channel ->
                    val isSelected = selectedChannel == channel
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .background(if (isSelected) Color(0xFF1E3A8A) else CardDarkBlue, RoundedCornerShape(8.dp))
                            .clickable { onSelectChannel(channel) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showChannelNumbers) {
                            Text(channel.number.toString(), color = TextSecondary, fontSize = 12.sp, modifier = Modifier.width(30.dp))
                        }
                        AsyncImage(model = channel.logoUrl, contentDescription = channel.name, modifier = Modifier.size(26.dp).padding(end = 6.dp))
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
    }
}

@Composable
private fun LandscapeLiveTvBody(
    exoPlayer: ExoPlayer,
    categories: List<CategoryItem>,
    selectedCategoryId: String,
    onSelectCategory: (String) -> Unit,
    channels: List<ChannelItem>,
    selectedChannel: ChannelItem?,
    onSelectChannel: (ChannelItem) -> Unit,
    searchQuery: String,
