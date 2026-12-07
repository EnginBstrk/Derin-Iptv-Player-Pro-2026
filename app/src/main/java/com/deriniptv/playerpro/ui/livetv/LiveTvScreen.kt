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
                factory = { ctx -> PlayerView(ctx).apply { player = exoPlayer; useController = true } },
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
                            val isSelected = selectedChannel == channel
                            Row(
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
                                    .clickable {
                                        if (selectedChannel == channel) {
                                            if (onlyCatchupChannels) loadCatchupForSelected() else isFullscreen = true
                                        } else {
                                            selectedChannel = channel
                                            if (onlyCatchupChannels) loadCatchupForSelected()
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(channel.number.toString(), color = if (isFocused) Color.White else TextSecondary, fontSize = 14.sp, modifier = Modifier.width(34.dp))
                                AsyncImage(model = channel.logoUrl, contentDescription = channel.name, modifier = Modifier.size(30.dp).padding(end = 8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(channel.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = if (channel.hasCatchup) "⏪ Catch-Up (${channel.catchupDays} Gün Arşiv)" else channel.currentProgram,
                                        color = if (channel.hasCatchup) AquaAccent else TextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(0.44f).fillMaxHeight()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.54f)
                            .background(Color.Black, RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0xFF2B3F66), RoundedCornerShape(12.dp))
                    ) {
                        AndroidView(
                            factory = { ctx -> PlayerView(ctx).apply { player = exoPlayer; useController = false } },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.46f)
                            .background(CardDarkBlue, RoundedCornerShape(12.dp))
                            .padding(14.dp)
                    ) {
                        Text(selectedChannel?.name ?: "", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(progress = { 0.45f }, modifier = Modifier.fillMaxWidth().height(4.dp), color = AquaAccent, trackColor = Color(0xFF1E293B))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(activeCatchupTitle ?: "REHBER", color = AquaAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Şimdi: ${selectedChannel?.currentProgram}", color = Color.White, fontSize = 13.sp, maxLines = 1)
                        Text("Sonra: ${selectedChannel?.nextProgram}", color = TextSecondary, fontSize = 13.sp, maxLines = 1)
                        Spacer(modifier = Modifier.weight(1f))
                        if (catchupEnabled && selectedChannel?.hasCatchup == true) {
                            Box(
                                modifier = Modifier
                                    .background(Color(0xFF1E3A8A), RoundedCornerShape(8.dp))
                                    .border(1.dp, AquaAccent, RoundedCornerShape(8.dp))
                                    .clickable { loadCatchupForSelected() }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("⏪ Geçmiş Yayınları İzle (Catch-Up)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

              if (!showRightDrawer && !showCatchupPanel) {
            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (catchupEnabled && selectedChannel?.hasCatchup == true) {
                    Box(
                        modifier = Modifier
                            .background(Color(0xCC1E3A8A), RoundedCornerShape(8.dp))
                            .border(1.dp, AquaAccent, RoundedCornerShape(8.dp))
                            .clickable { loadCatchupForSelected() }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("⏪ Catch-Up", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Box(
                    modifier = Modifier
                        .background(Color(0xCC0F172A), RoundedCornerShape(8.dp))
                        .border(1.dp, Color(0xFF2B3F66), RoundedCornerShape(8.dp))
                        .clickable { showRightDrawer = true }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(if (isFullscreen) "☰ Menü / Çıkış" else "☰ Seçenekler", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (showCatchupPanel) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xCC000000))
                    .clickable { showCatchupPanel = false },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(if (isPortrait) 0.92f else 0.55f)
                        .fillMaxHeight(0.82f)
                        .background(CardDarkBlue, RoundedCornerShape(16.dp))
                        .border(1.5.dp, AquaAccent, RoundedCornerShape(16.dp))
                        .clickable(enabled = false) {}
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "⏪ ${selectedChannel?.name ?: ""} - Geçmiş Yayınlar",
                            color = AquaAccent,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .background(SidebarDarkBlue, RoundedCornerShape(6.dp))
                                .clickable { showCatchupPanel = false }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("✕ Kapat", color = Color.White, fontSize = 13.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    if (isLoadingCatchup) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = AquaAccent)
                        }
                    } else if (catchupPrograms.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Bu kanal için kayıtlı geçmiş yayın bulunamadı.", color = TextSecondary, fontSize = 14.sp)
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(catchupPrograms) { prog ->
                                var isFocused by remember { mutableStateOf(false) }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isFocused) Color(0xFF1E3A8A) else SidebarDarkBlue, RoundedCornerShape(8.dp))
                                        .border(if (isFocused) 1.dp else 0.dp, AquaAccent, RoundedCornerShape(8.dp))
                                        .onFocusChanged { isFocused = it.isFocused }
                                        .focusable()
                                        .clickable { playCatchupProgram(prog) }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(prog.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                        Text("${prog.startFormatted} • ${prog.durationMinutes} dk", color = AquaAccent, fontSize = 12.sp)
                                    }
                                    Text("▶ İzle", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showRightDrawer) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x88000000))
                    .clickable { showRightDrawer = false },
                contentAlignment = Alignment.CenterEnd
            ) {
                PlayerRightDrawer(
                    headerTitle = selectedChannel?.name ?: "Kanal Seçenekleri",
                    headerSubtitle = "Kanal ${selectedChannel?.number ?: 0} • Derin İptv Pro",
                    items = listOf(
                        DrawerMenuItem.FULLSCREEN, DrawerMenuItem.RELOAD_STREAM, DrawerMenuItem.AUDIO_TRACK,
                        DrawerMenuItem.SUBTITLES, DrawerMenuItem.CATCHUP_GUIDE, DrawerMenuItem.ADD_FAVORITE,
                        DrawerMenuItem.CHANGE_CHANNEL_NO, DrawerMenuItem.LOCK_PIN
                    ),
                    onSelect = { item: DrawerMenuItem ->
                        when (item) {
                            DrawerMenuItem.FULLSCREEN -> {
                                isFullscreen = !isFullscreen
                                showRightDrawer = false
                            }
                            DrawerMenuItem.RELOAD_STREAM -> {
                                exoPlayer.prepare()
                                showRightDrawer = false
                            }
                            DrawerMenuItem.CATCHUP_GUIDE -> {
                                showRightDrawer = false
                                loadCatchupForSelected()
                            }
                            else -> {
                                showRightDrawer = false
                            }
                        }
                    }
                )
            }
        }
    }
}
