package com.deriniptv.playerpro.ui.home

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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deriniptv.playerpro.ui.theme.*

@Composable
fun HomeScreen(
    onNavigateLiveTv: () -> Unit,
    onNavigateMovies: () -> Unit,
    onNavigateSeries: () -> Unit,
    onNavigateSearch: () -> Unit,
    onNavigateSettings: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().background(MainBackgroundGradient).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("DERİN IPTV", color = AquaAccent, fontSize = 42.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 4.sp)
        Text("PLAYER PRO 2026", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium, letterSpacing = 6.sp)
        Spacer(modifier = Modifier.height(48.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            MainCategoryCard("Canlı TV", Icons.Default.LiveTv, 250.dp, onNavigateLiveTv)
            MainCategoryCard("Filmler", Icons.Default.Movie, 190.dp, onNavigateMovies)
            MainCategoryCard("Diziler", Icons.Default.VideoLibrary, 190.dp, onNavigateSeries)
        }
        Spacer(modifier = Modifier.height(36.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            BottomPillButton("Ara", Icons.Default.Search, onNavigateSearch)
            BottomPillButton("Ayarlar", Icons.Default.Settings, onNavigateSettings)
        }
    }
}

@Composable
fun MainCategoryCard(title: String, icon: ImageVector, width: Dp, onClick: () -> Unit) {
    var isFocused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(width = width, height = 175.dp)
            .scale(if (isFocused) 1.07f else 1.0f)
            .background(if (isFocused) FocusedBlue else CardDarkBlue, RoundedCornerShape(18.dp))
            .border(if (isFocused) 2.5.dp else 1.dp, if (isFocused) Color.White else Color(0xFF2B3F66), RoundedCornerShape(18.dp))
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(54.dp))
            Spacer(modifier = Modifier.height(14.dp))
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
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
