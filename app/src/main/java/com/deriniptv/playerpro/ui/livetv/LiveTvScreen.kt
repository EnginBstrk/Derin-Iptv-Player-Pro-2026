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
    val id: String,
    val number: Int,
    val name: String,
    val category: String,
    val logoUrl: String,
    val streamUrl: String,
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
    onBackToDashboard: () -> Unit = {}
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

    LaunchedEffect(selectedChannel) {
        selectedChannel?.streamUrl?.takeIf { it.isNotBlank() }?.let { url ->
            exoPlayer.setMediaItem(MediaItem.fromUri(url))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }
    }

    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    BackHandler {
        when {
            showRightDrawer -> showRightDrawer = false
            isFullscreen -> isFullscreen = false
            else -> onBackToDashboard()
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
        } else {
            if (isPortrait) {
                // TELEFON DİKEY MOD (Üstte Oynatıcı, Altta Kanal Listesi)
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
                // MI STICK / TV & TELEFON YATAY MOD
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
