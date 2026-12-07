package com.deriniptv.playerpro.ui.vod

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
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

data class VodItem(
    val id: Int,
    val title: String,
    val posterUrl: String,
    val extension: String = "mp4",
    val isSeries: Boolean = false
)

@Composable
fun VodScreen(
    title: String,
    serverUrl: String,
    username: String,
    password: String,
    items: List<VodItem>,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var playingItem by remember { mutableStateOf<VodItem?>(null) }
    var showPlayerMenu by remember { mutableStateOf(false) }

    val filteredItems = remember(searchQuery, items) {
        if (searchQuery.isBlank()) items
        else items.filter { it.title.contains(searchQuery, ignoreCase = true) }
    }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply { playWhenReady = true }
    }

    LaunchedEffect(playingItem) {
        playingItem?.let { item ->
            val type = if (item.isSeries) "series" else "movie"
            val url = "$serverUrl/$type/$username/$password/${item.id}.${item.extension}"
            exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(url)))
            exoPlayer.prepare()
            exoPlayer.play()
        }
    }

    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    BackHandler {
        when {
            showPlayerMenu -> showPlayerMenu = false
            playingItem != null -> { exoPlayer.stop(); playingItem = null }
            else -> onBack()
        }
    }

    if (playingItem != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionRight) {
                        showPlayerMenu = !showPlayerMenu
                        true
                    } else false
                }
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = true
                        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (showPlayerMenu) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
                    PlayerRightDrawer(
                        headerTitle = playingItem?.title ?: "",
                        headerSubtitle = "Derin İptv Player Pro 2026",
                        items = listOf(
                            DrawerMenuItem.AUDIO_TRACK, DrawerMenuItem.SUBTITLES, DrawerMenuItem.NEXT_EPISODE,
                            DrawerMenuItem.RESTART, DrawerMenuItem.MARK_WATCHED, DrawerMenuItem.ASPECT_RATIO,
                            DrawerMenuItem.SLEEP_TIMER, DrawerMenuItem.CHANGE_EPISODE
                        ),
                        onSelect = { action ->
                            if (action == DrawerMenuItem.RESTART) { exoPlayer.seekTo(0); exoPlayer.play() }
                            showPlayerMenu = false
                        }
                    )
                }
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize().background(MainBackgroundGradient).padding(24.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("İçerik ara...", color = TextSecondary) },
                    singleLine = true,
                    modifier = Modifier.width(300.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = AquaAccent)
                )
            }
            Spacer(modifier = Modifier.height(20.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(filteredItems) { item ->
                    var isFocused by remember { mutableStateOf(false) }
                    Column(
                        modifier = Modifier
                            .scale(if (isFocused) 1.06f else 1.0f)
                            .background(CardDarkBlue, RoundedCornerShape(12.dp))
                            .border(if (isFocused) 2.dp else 1.dp, if (isFocused) Color.White else Color(0xFF2B3F66), RoundedCornerShape(12.dp))
                            .onFocusChanged { isFocused = it.isFocused }
                            .focusable()
                            .clickable { playingItem = item }
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AsyncImage(
                            model = item.posterUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(item.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
