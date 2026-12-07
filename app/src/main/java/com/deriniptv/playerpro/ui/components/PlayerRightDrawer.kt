package com.deriniptv.playerpro.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deriniptv.playerpro.ui.theme.FocusedBlue
import com.deriniptv.playerpro.ui.theme.TextSecondary

enum class DrawerMenuItem(val label: String, val icon: ImageVector) {
    FULLSCREEN("Tam ekrana geç", Icons.Default.Fullscreen),
    RELOAD_STREAM("Kanalı yeniden yükle", Icons.Default.Refresh),
    AUDIO_TRACK("Ses", Icons.Default.Audiotrack),
    SUBTITLES("Altyazılar", Icons.Default.Subtitles),
    NEXT_EPISODE("Sonraki bölüm", Icons.Default.SkipNext),
    RESTART("Tekrar başla", Icons.Default.Replay),
    MARK_WATCHED("İzlendi olarak işaretle", Icons.Default.CheckCircleOutline),
    ASPECT_RATIO("Görüntü boyutu", Icons.Default.AspectRatio),
    SLEEP_TIMER("Uyku zamanlayıcısı", Icons.Default.Bedtime),
    CHANGE_EPISODE("Bölümü değiştir", Icons.Default.VideoLibrary),
    CATCHUP_GUIDE("Kaçırılan yayın rehberi", Icons.Default.History),
    ADD_FAVORITE("Favorilere ekle", Icons.Default.StarBorder),
    ADD_GROUP("Gruba ekle", Icons.Default.CreateNewFolder),
    HIDE_CHANNEL("Kanalı gizle", Icons.Default.VisibilityOff),
    CHANGE_CHANNEL_NO("Kanal numarasını değiştir", Icons.Default.Dialpad),
    LOCK_PIN("PIN ile kilitle", Icons.Default.Lock)
}

@Composable
fun PlayerRightDrawer(
    headerTitle: String,
    headerSubtitle: String,
    items: List<DrawerMenuItem>,
    onSelect: (DrawerMenuItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(350.dp)
            .background(Color(0xF00B1324))
            .padding(20.dp)
    ) {
        Text(text = headerTitle, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = headerSubtitle, color = TextSecondary, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(items) { menuItem ->
                var isFocused by remember { mutableStateOf(false) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = if (isFocused) FocusedBlue else Color.Transparent,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .border(
                            width = if (isFocused) 1.5.dp else 0.dp,
                            color = if (isFocused) Color.White else Color.Transparent,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .onFocusChanged { isFocused = it.isFocused }
                        .focusable()
                        .clickable { onSelect(menuItem) }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(menuItem.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(text = menuItem.label, color = Color.White, fontSize = 15.sp)
                }
            }
        }
    }
}
