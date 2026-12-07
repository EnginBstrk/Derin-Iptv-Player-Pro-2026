package com.deriniptv.playerpro.ui.vod

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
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
import com.deriniptv.playerpro.data.repository.CategoryItem

data class VodItem(
    val id: Int = 0,
    val title: String = "",
    val posterUrl: String = "",
    val extension: String = "mp4",
    val categoryId: String = "",
    val isSeries: Boolean = false
)

private val BgDarkBlue = Color(0xFF0A1120)
private val CardDarkBlue = Color(0xFF131E36)
private val SidebarDarkBlue = Color(0xFF0F172A)
private val AquaAccent = Color(0xFF00D2FF)
private val TextSecondary = Color(0xFF94A3B8)

@Composable
fun VodScreen(
    title: String,
    serverUrl: String,
    username: String,
    password: String,
    items: List<VodItem>,
    categories: List<CategoryItem> = emptyList(),
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT

    var selectedCategoryId by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var playingItem by remember { mutableStateOf<VodItem?>(null) }

    val filteredItems = remember(items, selectedCategoryId, searchQuery) {
        items.filter { item ->
            val matchesCat = selectedCategoryId == "ALL" || item.categoryId == selectedCategoryId
            val matchesSearch = searchQuery.isBlank() || item.title.contains(searchQuery.trim(), ignoreCase = true)
            matchesCat && matchesSearch
        }
    }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply { playWhenReady = true }
    }

    LaunchedEffect(playingItem) {
        playingItem?.let { item ->
            val baseUrl = serverUrl.trimEnd('/')
            val typePath = if (item.isSeries) "series" else "movie"
            val streamUrl = "$baseUrl/$typePath/$username/$password/${item.id}.${item.extension}"
            exoPlayer.setMediaItem(MediaItem.fromUri(streamUrl))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }
    }

    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    BackHandler {
        if (playingItem != null) {
            exoPlayer.stop()
            playingItem = null
        } else {
            onBack()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(BgDarkBlue)) {
        if (playingItem != null) {
            AndroidView(
                factory = { ctx -> PlayerView(ctx).apply { player = exoPlayer; useController = true } },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                // Üst Başlık, Geri Butonu ve Arama Çubuğu
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .background(CardDarkBlue, RoundedCornerShape(8.dp))
                            .border(1.dp, Color(0xFF2B3F66), RoundedCornerShape(8.dp))
                            .clickable { onBack() }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("◄ Geri", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(12.dp))

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Ara...", color = TextSecondary, fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).height(50.dp),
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
                }

                // SOL TARAFTA KATEGORİLER, SAĞ TARAFTA FİLM / DİZİ KARTLARI
                Row(modifier = Modifier.fillMaxSize()) {
                    if (categories.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier
                                .weight(if (isPortrait) 0.34f else 0.24f)
                                .fillMaxHeight()
                                .background(SidebarDarkBlue, RoundedCornerShape(10.dp))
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
                                        .border(
                                            width = if (isFocused) 1.5.dp else 0.dp,
                                            color = if (isFocused) AquaAccent else Color.Transparent,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .onFocusChanged { isFocused = it.isFocused }
                                        .focusable()
                                        .clickable { selectedCategoryId = cat.id }
                                        .padding(horizontal = 10.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = cat.name,
                                        color = if (isSelected || isFocused) Color.White else TextSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(if (isPortrait) 2 else 4),
                        modifier = Modifier
                            .weight(if (categories.isNotEmpty()) (if (isPortrait) 0.66f else 0.76f) else 1f)
                            .fillMaxHeight(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredItems.take(500)) { item ->
                            var isFocused by remember { mutableStateOf(false) }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(CardDarkBlue, RoundedCornerShape(10.dp))
                                    .border(
                                        width = if (isFocused) 2.dp else 1.dp,
                                        color = if (isFocused) AquaAccent else Color(0xFF1E293B),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .onFocusChanged { isFocused = it.isFocused }
                                    .focusable()
                                    .clickable { playingItem = item }
                                    .padding(6.dp)
                            ) {
                                AsyncImage(
                                    model = item.posterUrl,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(145.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF090D16))
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = item.title,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
