package com.deriniptv.playerpro.ui.home

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deriniptv.playerpro.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    onNavigateLiveTv: () -> Unit,
    onNavigateMovies: () -> Unit,
    onNavigateSeries: () -> Unit,
    onNavigateCatchup: () -> Unit = {},
    onNavigateSearch: () -> Unit,
    onNavigateSettings: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val firstCardFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(100)
        try { firstCardFocus.requestFocus() } catch (_: Exception) {}
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackgroundGradient)
            .padding(horizontal = if (isPortrait) 20.dp else 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "DERİN IPTV",
            color = AquaAccent,
            fontSize = if (isPortrait) 34.sp else 42.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 4.sp
        )
        Text(
            text = "PLAYER PRO 2026",
            color = Color.White,
            fontSize = if (isPortrait) 13.sp else 16.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 5.sp
        )
        Spacer(modifier = Modifier.height(if (isPortrait) 32.dp else 44.dp))

        if (isPortrait) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    MainCategoryCard("Canlı TV", Icons.Default.LiveTv, Modifier.weight(1f).focusRequester(firstCardFocus), onNavigateLiveTv)
                    MainCategoryCard("Filmler", Icons.Default.Movie, Modifier.weight(1f), onNavigateMovies)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    MainCategoryCard("Diziler", Icons.Default.VideoLibrary, Modifier.weight(1f), onNavigateSeries)
                    MainCategoryCard("Catch-Up", Icons.Default.History, Modifier.weight(1f), onNavigateCatchup)
                }
            }
        } else {
            // MI STICK (TV) & YATAY MOD: Sadece 4 Ana Kart (Favori sekmesi yok)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                MainCategoryCard("Canlı TV", Icons.Default.LiveTv, Modifier.weight(1.25f).focusRequester(firstCardFocus), onNavigateLiveTv)
                MainCategoryCard("Filmler", Icons.Default.Movie, Modifier.weight(1f), onNavigateMovies)
                MainCategoryCard("Diziler", Icons.Default.VideoLibrary, Modifier.weight(1f), onNavigateSeries)
                MainCategoryCard("Catch-Up", Icons.Default.History, Modifier.weight(1f), onNavigateCatchup)
            }
        }

        Spacer(modifier = Modifier.height(if (isPortrait) 28.dp else 36.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            BottomPillButton("Ara", Icons.Default.Search, onNavigateSearch)
            BottomPillButton("Ayarlar", Icons.Default.Settings, onNavigateSettings)
        }
    }
}

@Composable
fun MainCategoryCard(title: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var isFocused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .height(155.dp)
            .scale(if (isFocused) 1.05f else 1.0f)
            .background(if (isFocused) FocusedBlue else CardDarkBlue, RoundedCornerShape(18.dp))
            .border(if (isFocused) 2.5.dp else 1.dp, if (isFocused) Color.White else Color(0xFF2B3F66), RoundedCornerShape(18.dp))
            .onFocusChanged { isFocused = it.isFocused }
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp && (event.key == Key.DirectionCenter || event.key == Key.Enter)) {
                    onClick()
                    true
                } else false
            }
            .focusable()
            .clickable { onClick() }
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(48.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun BottomPillButton(title: String, icon: ImageVector, onClick: () -> Unit) {
    var isFocused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .background(if (isFocused) FocusedBlue else CardDarkBlue, CircleShape)
            .border(if (isFocused) 2.dp else 1.dp, if (isFocused) Color.White else Color(0xFF2B3F66), CircleShape)
            .onFocusChanged { isFocused = it.isFocused }
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp && (event.key == Key.DirectionCenter || event.key == Key.Enter)) {
                    onClick()
                    true
                } else false
            }
            .focusable()
            .clickable { onClick() }
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}
