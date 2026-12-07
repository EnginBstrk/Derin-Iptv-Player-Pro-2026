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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.deriniptv.playerpro.data.repository.CatchupProgram
import com.deriniptv.playerpro.data.repository.CategoryItem
import com.deriniptv.playerpro.data.repository.XtreamRepository
import com.deriniptv.playerpro.ui.components.DrawerMenuItem
import com.deriniptv.playerpro.ui.components.PlayerRightDrawer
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

    // Catch-Up Arşiv Paneli Durumları
    var showCatchupPanel by remember { mutableStateOf(onlyCatchupChannels) }
    var catchupPrograms by remember { mutableStateOf<List<CatchupProgram>>(emptyList()) }
    var isLoadingCatchup by remember { mutableStateOf(false) }
    var activeCatchupTitle by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(baseChannels) {
        if (selectedChannel == null && baseChannels.isNotEmpty()) {
            selectedChannel = baseChannels.first()
        }
    }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }

    // Canlı Yayın Başlatma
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

    // Catch-Up Program Listesini Yükleme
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

    // Seçilen Geçmiş Programı Oynatma (Timeshift)
    fun playCatchupProgram(prog: CatchupProgram) {
        val ch = selectedChannel ?: return
        val baseUrl = serverUrl.trimEnd('/')
        val timeshiftUrl = "$baseUrl/timeshift/$username/$password/${prog.durationMinutes}/${prog.timeshiftStart}/${ch.streamId}.m3u8"
        activeCatchupTitle = "⏪ ARŞİV: ${prog.title} (${prog.startFormatted})"
        exoPlayer.setMediaItem(MediaItem.fromUri(timeshiftUrl))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
        showCatchupPanel = false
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
                if (keyEvent.type == KeyEventType.KeyDown) {
                    when (keyEvent.key) {
                        Key.DirectionRight -> {
                            if (!showRightDrawer && !showCatchupPanel) {
                                showRightDrawer = true
                                true
                            } else false
                        }
                        Key.DirectionLeft -> {
                            if (showRightDrawer) {
                                showRightDrawer = false
                                true
                            } else false
                        }
                        else -> false
                    }
                } else false
            }
    ) {
        if (isFullscreen) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = true
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else if (isPortrait) {
            Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .background(Color.Black, RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0xFF2B3F66), RoundedCornerShape(12.dp))
                ) {
                    AndroidView(
                        factory = { ctx -> PlayerView(ctx).apply { player = exoPlayer; useController = true } },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(if (onlyCatchupChannels) "Catch-Up kanalı ara..." else "Kanal ara...", color = TextSecondary, fontSize = 13.sp) },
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
                                        .clickable { selectedCategoryId = cat.id }
                                        .padding(8.dp)
                                ) {
                                    Text(cat.name, color = if (isSelected) Color.White else TextSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    LazyColumn(modifier = Modifier.weight(0.64f).fillMaxHeight()) {
                        items(filteredChannels) { channel ->
                            val isSelected = selectedChannel == channel
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .background(if (isSelected) Color(0xFF1E3A8A) else CardDarkBlue, RoundedCornerShape(8.dp))
                                    .clickable {
                                        selectedChannel = channel
                                        if (onlyCatchupChannels || channel.hasCatchup) loadCatchupForSelected()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(channel.number.toString(), color = TextSecondary, fontSize = 12.sp, modifier = Modifier.width(30.dp))
                                AsyncImage(model = channel.logoUrl, contentDescription = channel.name, modifier = Modifier.size(26.dp).padding(end = 6.dp))
                                Text(channel.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                if (catchupEnabled && showCatchupBadge && channel.hasCatchup) {
                                    Text("⏪", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                if (categories.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .weight(0.22f)
                            .fillMaxHeight()
                            .background(SidebarDarkBlue, RoundedCornerShape(12.dp))
                            .padding(6.dp)
                    ) {
                        items(categories) { cat ->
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
                                    .border(if (isFocused) 1.5.dp else 0.dp, if (isFocused) AquaAccent else Color.Transparent, RoundedCornerShape(8.dp))
                                    .onFocusChanged { isFocused = it.isFocused }
                                    .focusable()
                                    .clickable { selectedCategoryId = cat.id }
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Text(cat.name, color = if (isSelected || isFocused) Color.White else TextSecondary, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                }

                Column(
                    modifier = Modifier
                        .weight(0.34f)
                        .fillMaxHeight()
                        .background(CardDarkBlue, RoundedCornerShape(12.dp))
                        .padding(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(if (onlyCatchupChannels) "Catch-Up kanalı ara..." else "Kanal ara...", color = TextSecondary, fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AquaAccent,
                            unfocusedBorderColor = Color(0xFF2B3F66),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = SidebarDarkBlue,
                            unfocusedContainerColor = SidebarDarkBlue
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(filteredChannels) { channel ->
                            var isFocused by remember { mutableStateOf(false) }
