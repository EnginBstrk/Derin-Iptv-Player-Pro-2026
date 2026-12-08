package com.deriniptv.playerpro.ui.components

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay

enum class DrawerMenuItem(val title: String, val icon: ImageVector) {
    FULLSCREEN("Tam Ekran / Küçült", Icons.Default.Fullscreen),
    QUALITY("Görüntü Kalitesi", Icons.Default.HighQuality),
    AUDIO_TRACK("Ses Dili Seçimi", Icons.Default.Audiotrack),
    SUBTITLES("Altyazı Seçimi", Icons.Default.Subtitles),
    RELOAD_STREAM("Yayını Yenile", Icons.Default.Refresh),
    CATCHUP_GUIDE("Geçmiş Yayınlar (Catch-Up)", Icons.Default.History),
    EXIT_PLAYER("Oynatıcıdan Çık", Icons.Default.ExitToApp)
}

@OptIn(UnstableApi::class)
fun buildConfiguredExoPlayer(context: Context, prefs: SharedPreferences): ExoPlayer {
    val bufferSetting = prefs.getString("buffer", "Otomatik") ?: "Otomatik"
    val (minBuf, maxBuf, playBuf, rebuf) = when (bufferSetting) {
        "Düşük (5 sn)" -> listOf(5_000, 10_000, 1_500, 3_000)
        "Normal (15 sn)" -> listOf(15_000, 30_000, 2_500, 5_000)
        "Yüksek (30 sn)" -> listOf(30_000, 60_000, 4_000, 8_000)
        "Maksimum (50 sn)" -> listOf(50_000, 90_000, 5_000, 10_000)
        else -> listOf(15_000, 35_000, 2_500, 5_000)
    }

    val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(minBuf, maxBuf, playBuf, rebuf)
        .build()

    val player = ExoPlayer.Builder(context)
        .setLoadControl(loadControl)
        .build()

    if (prefs.getBoolean("data_saver", false)) {
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setMaxVideoSize(1280, 720)
            .build()
    }

    return player
}

@Composable
fun PlayerRightDrawer(
    headerTitle: String,
    headerSubtitle: String,
    items: List<DrawerMenuItem>,
    onSelect: (DrawerMenuItem) -> Unit,
    onDismiss: () -> Unit
) {
    val firstFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        try { firstFocusRequester.requestFocus() } catch (_: Exception) {}
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .onPreviewKeyEvent { event ->
                if (event.key == Key.Back && event.type == KeyEventType.KeyUp) {
                    onDismiss()
                    true
                } else {
                    false
                }
            }
            .clickable { onDismiss() },
        contentAlignment = Alignment.CenterEnd
    ) {
        Column(
            modifier = Modifier
                .width(310.dp)
                .fillMaxHeight()
                .background(Color(0xFF0F172A))
                .border(1.dp, Color(0xFF1E3A8A))
                .clickable(enabled = false) {}
                .padding(18.dp)
        ) {
            Text(headerTitle, color = Color(0xFF00D2FF), fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(headerSubtitle, color = Color(0xFF94A3B8), fontSize = 12.sp)
            Spacer(modifier = Modifier.height(16.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(items) { index, item ->
                    var isFocused by remember { mutableStateOf(false) }
                    val itemModifier = if (index == 0) Modifier.focusRequester(firstFocusRequester) else Modifier

                    Row(
                        modifier = itemModifier
                            .fillMaxWidth()
                            .background(
                                if (isFocused) Color(0xFF1E3A8A) else Color(0xFF131E36),
                                RoundedCornerShape(10.dp)
                            )
                            .border(
                                if (isFocused) 2.dp else 1.dp,
                                if (isFocused) Color(0xFF00D2FF) else Color(0xFF2B3F66),
                                RoundedCornerShape(10.dp)
                            )
                            .onFocusChanged { isFocused = it.isFocused }
                            .focusable()
                            .onKeyEvent { keyEvent ->
                                if (keyEvent.type == KeyEventType.KeyUp &&
                                    (keyEvent.key == Key.DirectionCenter || keyEvent.key == Key.Enter)
                                ) {
                                    onSelect(item)
                                    true
                                } else {
                                    false
                                }
                            }
                            .clickable { onSelect(item) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(item.icon, contentDescription = item.title, tint = Color(0xFF00D2FF), modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(item.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun FullScreenMediaPlayer(
    exoPlayer: ExoPlayer,
    title: String,
    subtitle: String = "",
    isLiveTv: Boolean = false,
    aspectRatioMode: String = "Doldur (kırp)",
    onChannelUp: () -> Unit = {},
    onChannelDown: () -> Unit = {},
    onOpenMenu: () -> Unit = {},
    onExitFullscreen: () -> Unit = {}
) {
    var showControls by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(exoPlayer.isPlaying) }
    var currentPos by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var activeDialog by remember { mutableStateOf<String?>(null) }

    val playPauseFocus = remember { FocusRequester() }

    LaunchedEffect(exoPlayer) {
        while (true) {
            isPlaying = exoPlayer.isPlaying
            currentPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            duration = exoPlayer.duration.coerceAtLeast(0L)
            delay(500)
        }
    }

    LaunchedEffect(showControls, activeDialog) {
        if (showControls && activeDialog == null) {
            try { playPauseFocus.requestFocus() } catch (_: Exception) {}
            delay(6000)
            showControls = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.DirectionUp, Key.ChannelUp -> {
                            if (!showControls && isLiveTv) { onChannelUp(); true } else false
                        }
                        Key.DirectionDown, Key.ChannelDown -> {
                            if (!showControls && isLiveTv) { onChannelDown(); true } else false
                        }
                        Key.DirectionLeft -> {
                            if (!showControls) {
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000).coerceAtLeast(0L))
                                showControls = true
                                true
                            } else false
                        }
                        Key.DirectionRight -> {
                            if (!showControls) {
                                exoPlayer.seekTo(exoPlayer.currentPosition + 10_000)
                                showControls = true
                                true
                            } else false
                        }
                        Key.DirectionCenter, Key.Enter -> {
                            if (!showControls) { showControls = true; true } else false
                        }
                        Key.Menu -> {
                            onOpenMenu(); true
                        }
                                                Key.Back -> {
                            when {
                                activeDialog != null -> { activeDialog = null; true }
                                showControls -> { showControls = false; true }
                                else -> { onExitFullscreen(); true }
                            }
                        }
                                              else -> false
                    }
                } else {
                    false
                }
            }
            .clickable { showControls = !showControls }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
