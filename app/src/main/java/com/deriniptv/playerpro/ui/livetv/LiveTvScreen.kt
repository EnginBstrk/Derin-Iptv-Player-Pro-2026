package com.deriniptv.playerpro.ui.livetv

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
import androidx.compose.material3.LinearProgressIndicator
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
import com.deriniptv.playerpro.ui.components.DrawerMenuItem
import com.deriniptv.playerpro.ui.components.PlayerRightDrawer

data class ChannelItem(
    val streamId: Int = 0,
    val number: Int = 0,
    val name: String = "",
    val logoUrl: String = "",
    val categoryId: String = "",
    val currentProgram: String = "Canlı Yayın",
    val nextProgram: String = "Sonraki Program"
)

private val BgDarkBlue = Color(0xFF0A1120)
private val CardDarkBlue = Color(0xFF131E36)
private val AquaAccent = Color(0xFF00D2FF)
private val TextSecondary = Color(0xFF94A3B8)

@Composable
fun LiveTvScreen(
    channels: List<ChannelItem>,
    serverUrl: String = "",
    username: String = "",
    password: String = "",
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT

    var selectedChannel by remember { mutableStateOf(channels.firstOrNull()) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showRightDrawer by remember { mutableStateOf(false) }

    LaunchedEffect(channels) {
        if (selectedChannel == null && channels.isNotEmpty()) {
            selectedChannel = channels.first()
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
                val baseUrl = serverUrl.trimEnd('/')
                val streamUrl = "$baseUrl/live/$username/$password/${ch.streamId}.m3u8"
                exoPlayer.setMediaItem(MediaItem.fromUri(streamUrl))
                exoPlayer.prepare()
                exoPlayer.playWhenReady = true
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    BackHandler {
        when {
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
                            if (!showRightDrawer) {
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
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .background(Color.Black, RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0xFF2B3F66), RoundedCornerShape(12.dp))
                ) {
                    AndroidView(
                        factory = { ctx -> PlayerView(ctx).apply { player = exoPlayer; useController = true } },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = selectedChannel?.name ?: "Kanal Seçin",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(channels) { channel ->
                        val isSelected = selectedChannel == channel
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(if (isSelected) Color(0xFF1E3A8A) else CardDarkBlue, RoundedCornerShape(8.dp))
                                .clickable { selectedChannel = channel }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(channel.number.toString(), color = TextSecondary, fontSize = 14.sp, modifier = Modifier.width(34.dp))
                            AsyncImage(model = channel.logoUrl, contentDescription = channel.name, modifier = Modifier.size(32.dp).padding(end = 8.dp))
                            Text(channel.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                LazyColumn(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                        .background(CardDarkBlue, RoundedCornerShape(12.dp))
                        .padding(8.dp)
                ) {
                    items(channels) { channel ->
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
                                .border(
                                    width = if (isFocused) 1.5.dp else 0.dp,
                                    color = if (isFocused) AquaAccent else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .onFocusChanged { isFocused = it.isFocused }
                                .focusable()
                                .clickable {
                                    if (selectedChannel == channel) isFullscreen = true
                                    else selectedChannel = channel
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(channel.number.toString(), color = if (isFocused) Color.White else TextSecondary, fontSize = 15.sp, modifier = Modifier.width(36.dp))
                            AsyncImage(model = channel.logoUrl, contentDescription = channel.name, modifier = Modifier.size(34.dp).padding(end = 8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(channel.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(channel.currentProgram, color = if (isFocused) Color(0xFFE0F2FE) else TextSecondary, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(0.58f).fillMaxHeight()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.52f)
                            .background(Color.Black, RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0xFF2B3F66), RoundedCornerShape(12.dp))
                    ) {
                        AndroidView(
                            factory = { ctx -> PlayerView(ctx).apply { player = exoPlayer; useController = false } },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.48f)
                            .background(CardDarkBlue, RoundedCornerShape(12.dp))
                            .padding(16.dp)
                    ) {
                        Text(selectedChannel?.name ?: "", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(progress = { 0.45f }, modifier = Modifier.fillMaxWidth().height(4.dp), color = AquaAccent, trackColor = Color(0xFF1E293B))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("REHBER", color = AquaAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Şimdi: ${selectedChannel?.currentProgram}", color = Color.White, fontSize = 14.sp)
                        Text("Sonra: ${selectedChannel?.nextProgram}", color = TextSecondary, fontSize = 14.sp)
                        Spacer(modifier = Modifier.weight(1f))
                        Text("Kanal menüsü için SAĞ OK tuşuna veya ☰ Seçenekler'e basın ►", color = TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }

        if (!showRightDrawer) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .background(Color(0xCC0F172A), RoundedCornerShape(8.dp))
                    .border(1.dp, Color(0xFF2B3F66), RoundedCornerShape(8.dp))
                    .clickable { showRightDrawer = true }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = if (isFullscreen) "☰ Menü / Çıkış" else "☰ Seçenekler",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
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
