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
import androidx.compose.ui.platform.LocalContext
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
        "Düşük (5 sn)" -> listOf(5_000, 15_000, 1_500, 3_000)
        "Normal (15 sn)" -> listOf(15_000, 35_000, 2_500, 5_000)
        "Yüksek (30 sn)" -> listOf(30_000, 60_000, 4_000, 8_000)
        "Maksimum (50 sn)" -> listOf(50_000, 90_000, 5_000, 10_000)
        else -> listOf(12_000, 30_000, 2_000, 4_000)
    }

    val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(minBuf, maxBuf, playBuf, rebuf)
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

    val renderersFactory = androidx.media3.exoplayer.DefaultRenderersFactory(context)
        .setExtensionRendererMode(androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
        .setEnableDecoderFallback(true)

    val player = ExoPlayer.Builder(context, renderersFactory)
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
    contentId: String = "", // <-- Film/Bölüm benzersiz ID'si (örn: "movie_123" veya "series_456")
    isLiveTv: Boolean = false,
        hasCatchupSupport: Boolean = false,
    isCatchup: Boolean = false,
    catchupDurationMs: Long = 0L,
    onSeekCatchup: ((Long) -> Unit)? = null, // <-- 182. satır civarına ekleyin
    aspectRatioMode: String = "Doldur (kırp)",
    onChannelUp: () -> Unit = {},
    onChannelDown: () -> Unit = {},
    onPreviousProgram: () -> Unit = {},
    onNextProgram: () -> Unit = {},
    onReturnToLive: () -> Unit = {},
    onOpenCatchupGuide: () -> Unit = {},
    onOpenMenu: () -> Unit = {},
    onExitFullscreen: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("derin_iptv_prefs", Context.MODE_PRIVATE) }
    val aspectModes = listOf("Doldur (kırp)", "Sığdır", "Genişlet")
    var currentAspectMode by remember(aspectRatioMode) { mutableStateOf(aspectRatioMode) }

    var showControls by remember { mutableStateOf(true) }
    var activeDialog by remember { mutableStateOf<String?>(null) } // "QUALITY", "AUDIO", "SUBTITLE"
    var lastInteraction by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isPlaying by remember { mutableStateOf(exoPlayer.isPlaying) }
    var currentPos by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }

    val timelineFocus = remember { FocusRequester() }
    val playPauseFocus = remember { FocusRequester() }

    fun touchOsd() {
        showControls = true
        lastInteraction = System.currentTimeMillis()
    }

    fun performSeek(targetMs: Long, maxDur: Long) {
        val clamped = targetMs.coerceIn(0L, maxDur)
        currentPos = clamped
        if (isCatchup && onSeekCatchup != null) {
            onSeekCatchup(clamped)
        } else {
            exoPlayer.seekTo(clamped)
            if (exoPlayer.playbackState == androidx.media3.common.Player.STATE_IDLE ||
                exoPlayer.playbackState == androidx.media3.common.Player.STATE_ENDED
            ) {
                exoPlayer.prepare()
            }
            exoPlayer.playWhenReady = true
        }
        touchOsd()
    }
    
       LaunchedEffect(exoPlayer) {
        while (true) {
            isPlaying = exoPlayer.isPlaying
            currentPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val rawDur = exoPlayer.duration
            duration = if (rawDur > 0L && rawDur != C.TIME_UNSET) rawDur else 0L
            delay(400)
        }
    }

    // 1. Film veya dizi açıldığında kayıtlı süre varsa kaldığı yerden başlat
    LaunchedEffect(contentId, exoPlayer) {
        if (!isLiveTv && !isCatchup && contentId.isNotBlank()) {
            val savedPos = PlaybackProgressManager.getSavedPosition(context, contentId)
            if (savedPos > 5_000L) {
                delay(350) // Medya hazırlandıktan sonra hedef saniyeye atla
                exoPlayer.seekTo(savedPos)
                currentPos = savedPos
            }
        }
    }

    // 2. İzleme sırasında her 5 saniyede bir ilerlemeyi kaydet
    LaunchedEffect(contentId, isPlaying) {
        if (!isLiveTv && !isCatchup && contentId.isNotBlank()) {
            while (isPlaying) {
                delay(5_000L)
                val pos = exoPlayer.currentPosition
                val dur = exoPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
                PlaybackProgressManager.saveProgress(context, contentId, pos, dur)
            }
        }
    }

    // 3. Oynatıcı kapatıldığında veya geri tuşuyla çıkıldığında son konumu kaydet
    DisposableEffect(contentId) {
        onDispose {
            if (!isLiveTv && !isCatchup && contentId.isNotBlank()) {
                val pos = exoPlayer.currentPosition
                val dur = exoPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
                PlaybackProgressManager.saveProgress(context, contentId, pos, dur)
            }
        }
    }

    LaunchedEffect(showControls, lastInteraction, activeDialog) {
        if (showControls && activeDialog == null) {
            delay(5500)
            if (System.currentTimeMillis() - lastInteraction >= 5400) {
                showControls = false
            }
        }
    }

       // Kontroller açıldığında VOD ve Catchup yayınlarında odağı doğrudan zaman barına (Slider) ver
    LaunchedEffect(showControls) {
        if (showControls) {
            delay(80)
            try {
                if (!isLiveTv || isCatchup) {
                    timelineFocus.requestFocus()
                } else {
                    playPauseFocus.requestFocus()
                }
            } catch (_: Exception) {}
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
                            if (!showControls && isLiveTv && !isCatchup) { onChannelUp(); true } else { touchOsd(); false }
                        }
                        Key.DirectionDown, Key.ChannelDown -> {
                            if (!showControls && isLiveTv && !isCatchup) { onChannelDown(); true } else { touchOsd(); false }
                        }
                        Key.DirectionLeft -> {
                            if (!showControls && (!isLiveTv || isCatchup)) {
                                val target = (exoPlayer.currentPosition - 15_000L).coerceAtLeast(0L)
                                exoPlayer.seekTo(target)
                                currentPos = target
                                touchOsd()
                                true
                            } else if (!showControls && hasCatchupSupport) {
                                onPreviousProgram()
                                touchOsd()
                                true
                            } else {
                                touchOsd()
                                false
                            }
                        }
                        Key.DirectionRight -> {
                            if (!showControls && (!isLiveTv || isCatchup)) {
                                val maxDur = when {
                                    duration > 0L -> duration
                                    catchupDurationMs > 0L -> catchupDurationMs
                                    else -> 3 * 60 * 60_000L
                                }
                                val target = (exoPlayer.currentPosition + 15_000L).coerceIn(0L, maxDur)
                                exoPlayer.seekTo(target)
                                currentPos = target
                                touchOsd()
                                true
                            } else if (!showControls && isCatchup) {
                                onNextProgram()
                                touchOsd()
                                true
                            } else {
                                touchOsd()
                                false
                            }
                        }
                        Key.DirectionCenter, Key.Enter -> {
                            if (!showControls) { touchOsd(); true } else { touchOsd(); false }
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
                }
            },
            update = { view ->
                view.resizeMode = when (currentAspectMode) {
                    "Sığdır" -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    "Genişlet" -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    else -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (showControls) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color(0xCC0A1120))
                    .padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    if (subtitle.isNotBlank()) {
                        Text(subtitle, color = Color(0xFF00D2FF), fontSize = 13.sp)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .background(Color(0xD90A1120))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                val effectiveDuration = when {
                    duration > 0L -> duration
                    catchupDurationMs > 0L -> catchupDurationMs
                    isCatchup || !isLiveTv -> 3 * 60 * 60_000L // 0 - 3 saat tam aralık (10.800.000 ms)
                    else -> 0L
                }

                if (effectiveDuration > 0L || !isLiveTv || isCatchup) {
                    val totalDurationMs = effectiveDuration.coerceAtLeast(1L)
                    var isBarFocused by remember { mutableStateOf(false) }
                    var isDragging by remember { mutableStateOf(false) }
                    var scrubPosMs by remember { mutableLongStateOf(currentPos.coerceIn(0L, totalDurationMs)) }
                    var lastKeyStepTime by remember { mutableLongStateOf(0L) }

                    val activePosMs = if (isDragging) {
                        scrubPosMs.coerceIn(0L, totalDurationMs)
                    } else {
                        currentPos.coerceIn(0L, totalDurationMs)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatMillis(activePosMs),
                            color = if (isDragging || isBarFocused) Color(0xFF00D2FF) else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 10.dp)
                                .border(
                                    width = if (isBarFocused) 1.5.dp else 0.dp,
                                    color = if (isBarFocused) Color(0xFF00D2FF) else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                                                .focusRequester(timelineFocus)
                                .onFocusChanged { isBarFocused = it.isFocused }
                                .onPreviewKeyEvent { keyEvent ->
                                    if (keyEvent.type == KeyEventType.KeyDown) {
                                        val now = System.currentTimeMillis()
                                        // Tek basışta 10 sn, basılı tutuluyorsa 30 sn adımla 0 - 3 saat arasını akıcı tara
                                        val stepMs = if (now - lastKeyStepTime < 250L) 30_000L else 10_000L
                                        lastKeyStepTime = now

                                                                                when (keyEvent.key) {
                                            Key.DirectionRight, Key.MediaFastForward -> {
                                                val target = (exoPlayer.currentPosition + stepMs)
                                                    .coerceIn(0L, totalDurationMs)
                                                scrubPosMs = target
                                                performSeek(target, totalDurationMs)
                                                true
                                            }
                                            Key.DirectionLeft, Key.MediaRewind -> {
                                                val target = (exoPlayer.currentPosition - stepMs)
                                                    .coerceIn(0L, totalDurationMs)
                                                scrubPosMs = target
                                                performSeek(target, totalDurationMs)
                                                true
                                            }
                                            else -> false
                                        }
                                    } else {
                                        false
                                    }
                                }
                                .focusable()
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Slider(
                                value = activePosMs.toFloat(),
                                onValueChange = { newVal ->
                                    isDragging = true
                                    scrubPosMs = newVal.toLong().coerceIn(0L, totalDurationMs)
                                    touchOsd()
                                },
                                                                onValueChangeFinished = {
                                    val finalTarget = scrubPosMs.coerceIn(0L, totalDurationMs)
                                    isDragging = false
                                    performSeek(finalTarget, totalDurationMs)
                                },
                                valueRange = 0f..totalDurationMs.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = if (isBarFocused || isDragging) Color.White else Color(0xFF00D2FF),
                                    activeTrackColor = Color(0xFF00D2FF),
                                    inactiveTrackColor = Color(0xFF334155)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Text(
                            text = formatMillis(totalDurationMs),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isLiveTv && !isCatchup) {
                        OsdButton("▲ K+", onClick = { onChannelUp(); touchOsd() })
                        OsdButton("▼ K-", onClick = { onChannelDown(); touchOsd() })
                    }
                    if (hasCatchupSupport) {
                        OsdButton("⏮ Önceki", onClick = { onPreviousProgram(); touchOsd() })
                    }
                    if (!isLiveTv || isCatchup) {
                        OsdButton("⏪ -10s", onClick = {
                            val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                            exoPlayer.seekTo(target)
                            currentPos = target
                            touchOsd()
                        })
                    }

                                       OsdButton(
                        text = if (isPlaying) "⏸" else "▶",
                        modifier = Modifier.focusRequester(playPauseFocus),
                        onClick = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            touchOsd()
                        }
                    )

                    if (!isLiveTv || isCatchup) {
                        OsdButton("⏩ +10s", onClick = {
                            val maxDur = if (duration > 0L) duration else (if (catchupDurationMs > 0L) catchupDurationMs else 3 * 60 * 60_000L)
                            val target = (exoPlayer.currentPosition + 10_000L).coerceIn(0L, maxDur)
                            exoPlayer.seekTo(target)
                            currentPos = target
                            touchOsd()
                        })
                    }
                    if (isCatchup) {
                        OsdButton("⏭ Sonraki", onClick = { onNextProgram(); touchOsd() })
                        OsdButton("🔴 Canlı", isAccent = true, onClick = { onReturnToLive(); touchOsd() })
                    }
                    if (hasCatchupSupport) {
                        OsdButton("📅 Akış", onClick = { onOpenCatchupGuide(); touchOsd() })
                    }
                    OsdButton("⚙ Kalite", onClick = { activeDialog = "QUALITY" })
                    OsdButton("🔊 Ses", onClick = { activeDialog = "AUDIO" })
                    OsdButton("💬 Altyazı", onClick = { activeDialog = "SUBTITLE" })
                }
            }
        }

        if (activeDialog != null) {
            TrackSelectionDialog(
                exoPlayer = exoPlayer,
                mode = activeDialog!!,
                onDismiss = {
                    activeDialog = null
                    touchOsd()
                }
            )
        }
    }
}

@Composable
private fun OsdButton(
    text: String,
    isAccent: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .background(
                when {
                    isFocused -> Color(0xFF00D2FF)
                    isAccent -> Color(0xFF1E3A8A)
                    else -> Color(0xFF131E36)
                },
                RoundedCornerShape(8.dp)
            )

            .border(1.5.dp, if (isFocused) Color.White else Color(0xFF2B3F66), RoundedCornerShape(8.dp))
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = if (isFocused) Color.Black else Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun PlayerActionButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .background(if (isFocused) Color(0xFF00D2FF) else Color(0xFF131E36), RoundedCornerShape(8.dp))
            .border(1.5.dp, if (isFocused) Color.White else Color(0xFF2B3F66), RoundedCornerShape(8.dp))
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            color = if (isFocused) Color.Black else Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TrackSelectionDialog(exoPlayer: ExoPlayer, mode: String, onDismiss: () -> Unit) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { try { firstFocus.requestFocus() } catch (_: Exception) {} }

    val options: List<Pair<String, () -> Unit>> = when (mode) {
        "QUALITY" -> listOf(
            "Otomatik (En İyi)" to {
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon().clearVideoSizeConstraints().build()
            },
            "1080p Full HD" to {
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon().setMaxVideoSize(1920, 1080).build()
            },
            "720p HD" to {
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon().setMaxVideoSize(1280, 720).build()
            },
            "480p SD (Düşük Veri)" to {
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon().setMaxVideoSize(854, 480).build()
            }
        )
        "AUDIO" -> {
            val audioGroups = exoPlayer.currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
            if (audioGroups.isEmpty()) listOf("Varsayılan Ses İzi" to {})
            else audioGroups.mapIndexed { idx, group ->
                val lang = group.mediaTrackGroup.getFormat(0).language ?: "Ses #${idx + 1}"
                "Ses İzi: ${lang.uppercase()}" to {
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0)).build()
                }
            }
        }

        else -> {
            val textGroups = exoPlayer.currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
            val list = mutableListOf<Pair<String, () -> Unit>>("Altyazıyı Kapat" to {
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
            })
            textGroups.forEachIndexed { idx, group ->
                val lang = group.mediaTrackGroup.getFormat(0).language ?: "Altyazı #${idx + 1}"
                list.add("Altyazı: ${lang.uppercase()}" to {
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0)).build()
                })
            }
            list
        }
    }

           Box(
        modifier = Modifier.fillMaxSize().background(Color(0xAA000000)).clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(340.dp)
                .background(Color(0xFF0F172A), RoundedCornerShape(14.dp))
                .border(1.5.dp, Color(0xFF00D2FF), RoundedCornerShape(14.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = when (mode) {
                    "QUALITY" -> "Görüntü Kalitesi"
                    "AUDIO" -> "Ses Dili"
                    else -> "Altyazı Seçimi"
                },
                color = Color(0xFF00D2FF),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            options.forEachIndexed { index, (label, action) ->
                var isFocused by remember { mutableStateOf(false) }
                Box(
                    modifier = (if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                        .fillMaxWidth()
                        .background(if (isFocused) Color(0xFF1E3A8A) else Color(0xFF131E36), RoundedCornerShape(8.dp))
                        .border(1.dp, if (isFocused) Color.White else Color.Transparent, RoundedCornerShape(8.dp))
                        .onFocusChanged { isFocused = it.isFocused }
                        .focusable()
                        .clickable { action(); onDismiss() }
                        .padding(12.dp)
                ) {
                    Text(label, color = Color.White, fontSize = 14.sp)
                }
            }
        }
    }
}

private fun formatMillis(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0L) {
        String.format("%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
} // <--- Dosyanın mevcut en son satırı burasıdır; hemen altına yapıştırın:

object PlaybackProgressManager {
    private const val PREF_NAME = "derin_playback_progress"

    fun saveProgress(context: Context, contentId: String, positionMs: Long, durationMs: Long) {
        if (contentId.isBlank() || positionMs < 5_000L) return
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

        // Video %95'ten fazla izlendiyse (bitti sayılır) kaydı sıfırla
        if (durationMs > 0L && positionMs.toFloat() / durationMs.toFloat() >= 0.95f) {
            clearProgress(context, contentId)
            return
        }

        prefs.edit()
            .putLong("pos_$contentId", positionMs)
            .putLong("dur_$contentId", durationMs)
            .putLong("time_$contentId", System.currentTimeMillis())
            .apply()
    }

    fun getSavedPosition(context: Context, contentId: String): Long {
        if (contentId.isBlank()) return 0L
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getLong("pos_$contentId", 0L)
    }

    fun getProgressRatio(context: Context, contentId: String): Float {
        if (contentId.isBlank()) return 0f
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val pos = prefs.getLong("pos_$contentId", 0L)
        val dur = prefs.getLong("dur_$contentId", 0L)
        return if (pos > 0L && dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
    }

    fun clearProgress(context: Context, contentId: String) {
        if (contentId.isBlank()) return
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove("pos_$contentId")
            .remove("dur_$contentId")
            .remove("time_$contentId")
            .apply()
    }
}
