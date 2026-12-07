package com.deriniptv.playerpro.ui.livetv

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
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
import com.deriniptv.playerpro.ui.theme.*

data class ChannelItem(
    val streamId: Int,
    val number: Int,
    val name: String,
    val logoUrl: String,
    val currentProgram: String = "Canlı Yayın Akışı",
    val nextProgram: String = "Sonraki Program"
)

@Composable
fun LiveTvScreen(
    serverUrl: String,
    username: String,
    password: String,
    channels: List<ChannelItem>,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var selectedChannel by remember { mutableStateOf(channels.firstOrNull()) }
    var isFullscreen by remember { mutableStateOf(false) }
    var showRightDrawer by remember { mutableStateOf(false) }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply { playWhenReady = true }
    }

    LaunchedEffect(selectedChannel) {
        selectedChannel?.let { ch ->
            val streamUrl = "$serverUrl/live/$username/$password/${ch.streamId}.ts"
            exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(streamUrl)))
            exoPlayer.prepare()
            exoPlayer.play()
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
            .background(DeepNavyBg)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight && !isFullscreen) {
                    showRightDrawer = true
                    true
                } else false
            }
    ) {
        if (isFullscreen) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Row(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Column(modifier = Modifier.weight(0.42f).fillMaxHeight()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("TÜM KANALLAR", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("Derin İptv Pro 2026", color = AquaAccent, fontSize = 12.sp)
                        }
                        Text("${selectedChannel?.number ?: 0} / ${channels.size}", color = TextSecondary, fontSize = 14.sp)
                    }

                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(channels) { _, channel ->
                            var isFocused by remember { mutableStateOf(false) }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isFocused) FocusedBlue else CardDarkBlue.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                                    .border(if (isFocused) 1.5.dp else 0.dp, if (isFocused) Color.White else Color.Transparent, RoundedCornerShape(8.dp))
                                    .onFocusChanged {
                                        isFocused = it.isFocused
                                        if (it.isFocused) selectedChannel = channel
                                    }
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
                        Text("Kanal menüsü için SAĞ OK tuşuna basın ►", color = TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }

        if (showRightDrawer) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
                PlayerRightDrawer(
                    headerTitle = selectedChannel?.name ?: "Kanal Seçenekleri",
                    headerSubtitle = "Kanal ${selectedChannel?.number ?: 0} • Derin İptv Pro",
                    items = listOf(
                        DrawerMenuItem.FULLSCREEN, DrawerMenuItem.RELOAD_STREAM, DrawerMenuItem.AUDIO_TRACK,
                        DrawerMenuItem.SUBTITLES, DrawerMenuItem.CATCHUP_GUIDE, DrawerMenuItem.ADD_FAVORITE,
                        DrawerMenuItem.CHANGE_CHANNEL_NO, DrawerMenuItem.LOCK_PIN
                    ),
                                        onSelect = { item ->
                        when (item) {
                            DrawerMenuItem.FULLSCREEN -> {
                                isFullscreen = true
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
                    },
                    onDismiss = { showRightDrawer = false }
                )
            }
        }
    }
}

