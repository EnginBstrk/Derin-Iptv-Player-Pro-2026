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
        "Düşük (5 sn)" -> listOf(5_000, 15_000, 600, 2_000)
        "Normal (15 sn)" -> listOf(15_000, 35_000, 800, 3_000)
        "Yüksek (30 sn)" -> listOf(30_000, 60_000, 1_200, 4_000)
        "Maksimum (50 sn)" -> listOf(50_000, 90_000, 1_500, 5_000)
        else -> listOf(18_000, 45_000, 800, 3_000) 
    }

    // 1. Mi Stick 1 GB RAM korumalı ve dalgalanmaya dayanıklı tampon (Buffer)
    val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(minBuf, maxBuf, playBuf, rebuf)
        .setTargetBufferBytes(24 * 1024 * 1024)
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

    // 2. İSS Bant Daraltmasına Karşı HTTP Veri Kaynağı (Keep-Alive, Redirect & Yüksek Zaman Aşımı)
    val customHeaders = mapOf(
        "Connection" to "keep-alive",
        "Accept" to "*/*",
        "Accept-Encoding" to "identity", // Sıkıştırma kaynaklı gecikmeyi ve paket bozulmasını önler
        "Icy-MetaData" to "1"
    )
    val httpDataSourceFactory = androidx.media3.datasource.DefaultHttpDataSource.Factory()
        .setUserAgent("Mozilla/5.0 (Linux; Android 9; MiTV-MOOQ0) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
        .setConnectTimeoutMs(20_000) // Yavaş bağlantıda 20 sn bekle
        .setReadTimeoutMs(20_000)    // Paket daraltmasında 20 sn boyunca kopma
        .setAllowCrossProtocolRedirects(true) // HTTP <-> HTTPS yönlendirmelerine izin ver
        .setDefaultRequestProperties(customHeaders)

    // 3. Daraltma Anında Kopmayı Önleyen 6 Kademeli Otomatik Tekrar Deneme Politikası
    val resilientLoadErrorPolicy = object : androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy(6) {
        override fun getRetryDelayMsFor(
            loadErrorInfo: androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo
        ): Long {
            // 1. denemede 500ms, sonra 1sn, 2sn... şeklinde hızlı toparlanma
            return (loadErrorInfo.errorCount * 600L).coerceAtMost(4_000L)
        }
    }

    val mediaSourceFactory = androidx.media3.exoplayer.source.DefaultMediaSourceFactory(context)
        .setDataSourceFactory(httpDataSourceFactory)
        .setLoadErrorHandlingPolicy(resilientLoadErrorPolicy)

        // 4. Donanım Çözücü Öncelikli + Yazılım Yedekli (Mi Stick Android 9 için hızlı ilk kare)
    val renderersFactory = androidx.media3.exoplayer.DefaultRenderersFactory(context)
        .setExtensionRendererMode(androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
        .setEnableDecoderFallback(true)

    val player = ExoPlayer.Builder(context, renderersFactory)
        .setMediaSourceFactory(mediaSourceFactory)
        .setLoadControl(loadControl)
        .setAudioAttributes(
            androidx.media3.common.AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    // 5. Mi Stick 1080p donanımında bile 4K, QHD, FHD ve HD akışları reddetmeden oynatma
    val paramsBuilder = player.trackSelectionParameters.buildUpon()
    if (prefs.getBoolean("data_saver", false)) {
        paramsBuilder.setMaxVideoSize(1280, 720)
    } else {
        paramsBuilder
            .setMaxVideoSize(3840, 2160)
            .setMaxVideoFrameRate(60)
            .setForceHighestSupportedBitrate(false)
    }
    player.trackSelectionParameters = paramsBuilder.build()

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

    // Birleşik Zaman Çizelgesi: 6 saatlik (360 dk) geçmiş + canlı yayın penceresi
    val unifiedWindowMs = 6 * 60 * 60_000L
    var timelineAnchorMs by remember(title) { mutableLongStateOf(unifiedWindowMs) }
    var lastSeekWallClockMs by remember(title) { mutableLongStateOf(0L) }
    var pendingCatchupSeekMs by remember { mutableStateOf<Long?>(null) }

    fun performSeek(targetMs: Long, maxDur: Long) {
        val clamped = targetMs.coerceIn(0L, maxDur)
        if ((isCatchup || (isLiveTv && hasCatchupSupport)) && onSeekCatchup != null) {
            timelineAnchorMs = clamped
            lastSeekWallClockMs = System.currentTimeMillis()
            currentPos = clamped
            pendingCatchupSeekMs = clamped
        } else {
            currentPos = clamped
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

    LaunchedEffect(pendingCatchupSeekMs) {
        val target = pendingCatchupSeekMs ?: return@LaunchedEffect
        delay(550)
        onSeekCatchup?.invoke(target)
        pendingCatchupSeekMs = null
    }

    LaunchedEffect(exoPlayer, isCatchup, hasCatchupSupport) {
        while (true) {
            isPlaying = exoPlayer.isPlaying
            val playerPos = exoPlayer.currentPosition.coerceAtLeast(0L)
            currentPos = when {
                isLiveTv && hasCatchupSupport -> {
                    // Canlı yayındayken imleç her zaman en sağ uçta (Canlı) sabit kalır
                    timelineAnchorMs = unifiedWindowMs
                    unifiedWindowMs
                }
                isCatchup -> {
                    // Arşivde izlerken: Seçilen başlangıç noktası + geçen gerçek süre (en başa asla atlamaz!)
                    val elapsedSinceSeek = if (lastSeekWallClockMs > 0L) {
                        (System.currentTimeMillis() - lastSeekWallClockMs).coerceAtLeast(0L)
                    } else {
                        playerPos
                    }
                    (timelineAnchorMs + elapsedSinceSeek).coerceIn(0L, unifiedWindowMs)
                }
                else -> playerPos
            }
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
                delay(350)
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
       LaunchedEffect(showControls, activeDialog) {
        if (showControls && activeDialog == null) {
            delay(80)
            try {
                if (!isLiveTv || isCatchup || hasCatchupSupport) {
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
                    val maxDur = when {
                        duration > 0L -> duration
                        catchupDurationMs > 0L -> catchupDurationMs
                        else -> 3 * 60 * 60_000L
                    }
                    when (event.key) {
                        Key.DirectionUp, Key.ChannelUp -> {
                            if (!showControls && isLiveTv && !isCatchup) { onChannelUp(); true } else { touchOsd(); false }
                        }
                        Key.DirectionDown, Key.ChannelDown -> {
                            if (!showControls && isLiveTv && !isCatchup) { onChannelDown(); true } else { touchOsd(); false }
                        }
                        Key.DirectionLeft -> {
                            if (!showControls && (!isLiveTv || isCatchup)) {
                                val basePos = if (isCatchup) currentPos else currentPos
                                performSeek((basePos - 15_000L).coerceAtLeast(0L), maxDur)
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
                                val basePos = if (isCatchup) currentPos else currentPos
                                performSeek((basePos + 15_000L).coerceIn(0L, maxDur), maxDur)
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
            .clickable(enabled = activeDialog == null) { showControls = !showControls }
    ) {
        var isFirstFrameRendered by remember(exoPlayer) { mutableStateOf(false) }

        DisposableEffect(exoPlayer) {
            val frameListener = object : androidx.media3.common.Player.Listener {
                override fun onRenderedFirstFrame() {
                    isFirstFrameRendered = true
                }
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == androidx.media3.common.Player.STATE_IDLE ||
                        state == androidx.media3.common.Player.STATE_ENDED
                    ) {
                        isFirstFrameRendered = false
                    }
                }
            }
            exoPlayer.addListener(frameListener)
            onDispose { exoPlayer.removeListener(frameListener) }
        }

        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    setKeepContentOnPlayerReset(true)
                    setBackgroundColor(android.graphics.Color.BLACK)
                }
            },
                        update = { view ->
                if (view.player != exoPlayer) {
                    view.player = exoPlayer
                }
                view.resizeMode = when (currentAspectMode) {
                    "Sığdır" -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    "Genişlet" -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    else -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (!isFirstFrameRendered) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color(0xFF00D2FF))
            }
        }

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
                                val isUnifiedTimeshift = isCatchup || (isLiveTv && hasCatchupSupport)
                val effectiveDuration = when {
                    isUnifiedTimeshift -> unifiedWindowMs
                    duration > 0L -> duration
                    catchupDurationMs > 0L -> catchupDurationMs
                    !isLiveTv -> 3 * 60 * 60_000L
                    else -> 0L
                }

                if (effectiveDuration > 0L || !isLiveTv || isUnifiedTimeshift) {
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

                    // Birleşik zaman çubuğu için sol/sağ etiketleri (Örn: "-15 dk (14:15)" ve "CANLI (14:30)")
                    val leftLabelText = if (isUnifiedTimeshift) {
                        val behindMin = ((totalDurationMs - activePosMs) / 60_000L).toInt().coerceAtLeast(0)
                        val targetClock = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                            .format(java.util.Date(System.currentTimeMillis() - (behindMin * 60_000L)))
                        if (behindMin <= 1) "CANLI ($targetClock)" else "-${behindMin}dk ($targetClock)"
                    } else {
                        formatMillis(activePosMs)
                    }

                    val rightLabelText = if (isUnifiedTimeshift) {
                        val liveClock = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                            .format(java.util.Date())
                        "CANLI ($liveClock)"
                    } else {
                        formatMillis(totalDurationMs)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = leftLabelText,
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
                                        val stepMs = if (isUnifiedTimeshift) {
                                            5 * 60_000L // Canlı + Arşiv çubuğunda her basışta tam 5 dakika!
                                        } else {
                                            val now = System.currentTimeMillis()
                                            val s = if (now - lastKeyStepTime < 250L) 30_000L else 10_000L
                                            lastKeyStepTime = now
                                            s
                                        }

                                        when (keyEvent.key) {
                                            Key.DirectionDown -> {
                                                touchOsd()
                                                try { playPauseFocus.requestFocus() } catch (_: Exception) {}
                                                true
                                            }
                                            Key.DirectionRight, Key.MediaFastForward -> {
                                                val basePos = if (isUnifiedTimeshift) currentPos else exoPlayer.currentPosition
                                                val target = (basePos + stepMs).coerceIn(0L, totalDurationMs)
                                                scrubPosMs = target
                                                performSeek(target, totalDurationMs)
                                                true
                                            }
                                            Key.DirectionLeft, Key.MediaRewind -> {
                                                val basePos = if (isUnifiedTimeshift) currentPos else exoPlayer.currentPosition
                                                val target = (basePos - stepMs).coerceIn(0L, totalDurationMs)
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
                            text = rightLabelText,
                            color = Color(0xFF00D2FF),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                androidx.compose.foundation.lazy.LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp) {
                                touchOsd()
                                try { timelineFocus.requestFocus() } catch (_: Exception) {}
                                true
                            } else {
                                false
                            }
                        },
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        if (isLiveTv && !isCatchup) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OsdButton("▲ K+", onClick = { onChannelUp(); touchOsd() })
                                OsdButton("▼ K-", onClick = { onChannelDown(); touchOsd() })
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
            .onKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown &&
                    (keyEvent.key == Key.DirectionCenter || keyEvent.key == Key.Enter)
                ) {
                    onClick()
                    true
                } else {
                    false
                }
            }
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
private fun TrackSelectionDialog(
    exoPlayer: ExoPlayer,
    mode: String, // "QUALITY", "AUDIO", "SUBTITLE"
    onDismiss: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    val trackType = when (mode) {
        "QUALITY" -> C.TRACK_TYPE_VIDEO
        "AUDIO" -> C.TRACK_TYPE_AUDIO
        else -> C.TRACK_TYPE_TEXT
    }

    val tracks = remember(exoPlayer.currentTracks, mode) {
        val list = mutableListOf<Triple<String, androidx.media3.common.TrackGroup?, Int>>()
        list.add(Triple(if (mode == "SUBTITLE") "Kapalı" else "Otomatik", null, -1))
        exoPlayer.currentTracks.groups.filter { it.type == trackType }.forEach { group ->
            for (i in 0 until group.length) {
                val format = group.getTrackFormat(i)
                val label = when (mode) {
                    "QUALITY" -> "${format.width}x${format.height} (${format.bitrate / 1000} kbps)"
                    "AUDIO" -> format.label ?: format.language ?: "Ses Kanalı ${i + 1}"
                    else -> format.label ?: format.language ?: "Altyazı ${i + 1}"
                }
                list.add(Triple(label, group.mediaTrackGroup, i))
            }
        }
        list
    }

    LaunchedEffect(Unit) {
        delay(100)
        try { firstFocus.requestFocus() } catch (_: Exception) {}
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC000000))
            .onPreviewKeyEvent { event ->
                if (event.key == Key.Back && event.type == KeyEventType.KeyUp) {
                    onDismiss()
                    true
                } else false
            }
            .clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(360.dp)
                .background(Color(0xFF0F172A), RoundedCornerShape(14.dp))
                .border(1.5.dp, Color(0xFF00D2FF), RoundedCornerShape(14.dp))
                .padding(18.dp)
        ) {
            Text(
                text = when (mode) {
                    "QUALITY" -> "Görüntü Kalitesi"
                    "AUDIO" -> "Ses Dili Seçimi"
                    else -> "Altyazı Seçimi"
                },
                color = Color(0xFF00D2FF),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(tracks) { idx, (label, group, trackIndex) ->
                    var isFocused by remember { mutableStateOf(false) }
                    val mod = if (idx == 0) Modifier.focusRequester(firstFocus) else Modifier
                    Row(
                        modifier = mod
                            .fillMaxWidth()
                            .background(if (isFocused) Color(0xFF1E3A8A) else Color(0xFF131E36), RoundedCornerShape(8.dp))
                            .border(1.5.dp, if (isFocused) Color(0xFF00D2FF) else Color.Transparent, RoundedCornerShape(8.dp))
                            .onFocusChanged { isFocused = it.isFocused }
                            .focusable()
                            .onKeyEvent { ev ->
                                if (ev.type == KeyEventType.KeyUp && (ev.key == Key.DirectionCenter || ev.key == Key.Enter)) {
                                    applyTrackSelection(exoPlayer, trackType, group, trackIndex)
                                    onDismiss()
                                    true
                                } else false
                            }
                            .clickable {
                                applyTrackSelection(exoPlayer, trackType, group, trackIndex)
                                onDismiss()
                            }
                            .padding(12.dp)
                    ) {
                        Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
private fun applyTrackSelection(
    exoPlayer: ExoPlayer,
    trackType: Int,
    group: androidx.media3.common.TrackGroup?,
    trackIndex: Int
) {
    val builder = exoPlayer.trackSelectionParameters.buildUpon()
    if (group == null || trackIndex < 0) {
        builder.clearOverridesOfType(trackType)
        if (trackType == C.TRACK_TYPE_TEXT) builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
    } else {
        builder.setTrackTypeDisabled(trackType, false)
        builder.setOverrideForType(TrackSelectionOverride(group, trackIndex))
    }
    exoPlayer.trackSelectionParameters = builder.build()
}

private fun formatMillis(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) String.format("%02d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}
