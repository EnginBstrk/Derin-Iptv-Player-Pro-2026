package com.deriniptv.playerpro.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay

@Composable
fun FullScreenMediaPlayer(
    exoPlayer: ExoPlayer,
    title: String,
    subtitle: String = "",
    isLiveTv: Boolean = false,
    hasCatchupSupport: Boolean = false,
    isCatchup: Boolean = false,
    catchupDurationMs: Long = 0L,
    aspectRatioMode: Int = 0,
    onChannelUp: () -> Unit = {},
    onChannelDown: () -> Unit = {},
    onPreviousProgram: () -> Unit = {},
    onNextProgram: () -> Unit = {},
    onReturnToLive: () -> Unit = {},
    onOpenCatchupGuide: () -> Unit = {},
    onOpenMenu: () -> Unit = {},
    onExitFullscreen: () -> Unit
) {
    var showControls by remember { mutableStateOf(true) }
    var lastInteractionTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var isPlaying by remember { mutableStateOf(exoPlayer.isPlaying) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isSliderFocused by remember { mutableStateOf(false) }

    val sliderFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }

    val aquaAccent = Color(0xFF38BDF8)

    fun registerInteraction() {
        showControls = true
        lastInteractionTime = System.currentTimeMillis()
    }

    fun seekBy(deltaMs: Long) {
        val total = if (catchupDurationMs > 0L) catchupDurationMs else exoPlayer.duration.coerceAtLeast(0L)
        if (total > 0L) {
            val target = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, total)
            exoPlayer.seekTo(target)
            currentPosMs = target
        }
        registerInteraction()
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            isPlaying = exoPlayer.isPlaying
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = if (catchupDurationMs > 0L) catchupDurationMs else exoPlayer.duration.coerceAtLeast(0L)
            delay(400)
        }
    }

    LaunchedEffect(showControls, lastInteractionTime) {
        if (showControls) {
            delay(5000)
            if (System.currentTimeMillis() - lastInteractionTime >= 4900) {
                showControls = false
            }
        }
    }

    LaunchedEffect(showControls) {
        if (showControls) {
            delay(60)
            try {
                if (!isLiveTv || isCatchup) {
                    sliderFocusRequester.requestFocus()
                } else {
                    playPauseFocusRequester.requestFocus()
                }
            } catch (_: Exception) {}
        }
    }

    BackHandler {
        if (showControls) {
            showControls = false
        } else {
            onExitFullscreen()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable {
                if (showControls) showControls = false else registerInteraction()
            }
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown) {
                    when (keyEvent.key) {
                        Key.Menu -> {
                            onOpenMenu()
                            true
                        }
                        Key.MediaPlayPause -> {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            isPlaying = exoPlayer.isPlaying
                            registerInteraction()
                            true
                        }
                        Key.MediaFastForward -> {
                            if (!isLiveTv || isCatchup) seekBy(15_000L)
                            true
                        }
                        Key.MediaRewind -> {
                            if (!isLiveTv || isCatchup) seekBy(-15_000L)
                            true
                        }
                        Key.DirectionRight -> {
                            if (!showControls) {
                                if (!isLiveTv || isCatchup) seekBy(10_000L) else registerInteraction()
                                true
                            } else {
                                registerInteraction()
                                false
                            }
                        }
                        Key.DirectionLeft -> {
                            if (!showControls) {
                                if (!isLiveTv || isCatchup) seekBy(-10_000L) else registerInteraction()
                                true
                            } else {
                                registerInteraction()
                                false
                            }
                        }
                        Key.DirectionUp -> {
                            if (!showControls && isLiveTv && !isCatchup) {
                                onChannelUp()
                                true
                            } else {
                                registerInteraction()
                                false
                            }
                        }
                        Key.DirectionDown -> {
                            if (!showControls && isLiveTv && !isCatchup) {
                                onChannelDown()
                                true
                            } else {
                                registerInteraction()
                                false
                            }
                        }
                        Key.DirectionCenter, Key.Enter -> {
                            if (!showControls) {
                                registerInteraction()
                                true
                            } else {
                                registerInteraction()
                                false
                            }
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = when (aspectRatioMode) {
                        1 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        2 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                }
            },
            update = { view ->
                view.resizeMode = when (aspectRatioMode) {
                    1 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    2 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (showControls) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerActionButton(
                    icon = Icons.Default.ArrowBack,
                    contentDescription = "Geri",
                    accentColor = aquaAccent,
                    onClick = onExitFullscreen
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            color = aquaAccent,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            color = aquaAccent,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                PlayerActionButton(
                    icon = Icons.Default.MoreVert,
                    contentDescription = "Menü",
                    accentColor = aquaAccent,
                    onClick = onOpenMenu
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))
                        )
                    )
                    .padding(horizontal = 24.dp, vertical = 20.dp)
            ) {
                if (!isLiveTv || isCatchup) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatDurationMs(currentPosMs),
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    width = if (isSliderFocused) 2.dp else 0.dp,
                                    color = if (isSliderFocused) aquaAccent else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .padding(horizontal = 6.dp)
                        ) {
                            Slider(
                                value = currentPosMs.toFloat().coerceIn(0f, durationMs.coerceAtLeast(1L).toFloat()),
                                onValueChange = { newPos ->
                                    currentPosMs = newPos.toLong()
                                    exoPlayer.seekTo(newPos.toLong())
                                    registerInteraction()
                                },
                                valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = aquaAccent,
                                    activeTrackColor = aquaAccent,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(sliderFocusRequester)
                                    .onFocusChanged { isSliderFocused = it.isFocused }
                                    .onPreviewKeyEvent { keyEvent ->
                                        if (keyEvent.type == KeyEventType.KeyDown) {
                                            when (keyEvent.key) {
                                                Key.DirectionRight -> {
                                                    seekBy(10_000L)
                                                    true
                                                }
                                                Key.DirectionLeft -> {
                                                    seekBy(-10_000L)
                                                    true
                                                }
                                                else -> false
                                            }
                                        } else {
                                            false
                                        }
                                    }
                                    .focusable()
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = formatDurationMs(durationMs),
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 13.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isLiveTv || isCatchup) {
                        PlayerActionButton(
                            icon = Icons.Default.Replay10,
                            contentDescription = "10 Saniye Geri",
                            accentColor = aquaAccent,
                            onClick = { seekBy(-10_000L) }
                        )
                        Spacer(modifier = Modifier.width(20.dp))
                    } else {
                        PlayerActionButton(
                            icon = Icons.Default.SkipPrevious,
                            contentDescription = "Önceki Kanal",
                            accentColor = aquaAccent,
                            onClick = {
                                onChannelUp()
                                registerInteraction()
                            }
                        )
                        Spacer(modifier = Modifier.width(20.dp))
                    }

                    PlayerActionButton(
                        icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Duraklat" else "Oynat",
                        accentColor = aquaAccent,
                        size = 54.dp,
                        focusRequester = playPauseFocusRequester,
                        onClick = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            isPlaying = exoPlayer.isPlaying
                            registerInteraction()
                        }
                    )

                    Spacer(modifier = Modifier.width(20.dp))

                    if (!isLiveTv || isCatchup) {
                        PlayerActionButton(
                            icon = Icons.Default.Forward10,
                            contentDescription = "10 Saniye İleri",
                            accentColor = aquaAccent,
                            onClick = { seekBy(10_000L) }
                        )
                    } else {
                        PlayerActionButton(
                            icon = Icons.Default.SkipNext,
                            contentDescription = "Sonraki Kanal",
                            accentColor = aquaAccent,
                            onClick = {
                                onChannelDown()
                                registerInteraction()
                            }
                        )
                    }

                    if (isLiveTv && hasCatchupSupport) {
                        Spacer(modifier = Modifier.width(20.dp))
                        PlayerActionButton(
                            icon = Icons.Default.History,
                            contentDescription = "Geçmiş Yayınlar",
                            accentColor = aquaAccent,
                            onClick = onOpenCatchupGuide
                        )
                    }

                                       if (isCatchup) {
                        Spacer(modifier = Modifier.width(16.dp))
                        TextButton(onClick = onReturnToLive) {
                            Text("● CANLIYA DÖN", color = Color(0xFFEF4444), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
} // <--- Eksik olan bu kapanış parantezini ekleyin

@Composable
private fun PlayerActionButton(
    icon: ImageVector,
    contentDescription: String,
    accentColor: Color,
    size: Dp = 44.dp,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val mod = if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier

    Box(
        contentAlignment = Alignment.Center,
        modifier = mod
            .size(size)
            .background(
                color = if (isFocused) accentColor.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.14f),
                shape = CircleShape
            )
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) accentColor else Color.White.copy(alpha = 0.25f),
                shape = CircleShape
            )
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable { onClick() }
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(size * 0.55f)
        )
    }
}

private fun formatDurationMs(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0) {
        String.format("%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}
