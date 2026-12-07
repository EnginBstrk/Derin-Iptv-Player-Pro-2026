package com.deriniptv.playerpro.ui.login

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deriniptv.playerpro.ui.theme.*

@Composable
fun LoginScreen(onLoginSuccess: (serverUrl: String, username: String, password: String) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("derin_iptv_prefs", Context.MODE_PRIVATE) }

    var playlistName by remember { mutableStateOf(prefs.getString("playlist_name", "derin") ?: "derin") }
    var serverUrl by remember { mutableStateOf(prefs.getString("server_url", "http://") ?: "http://") }
    var username by remember { mutableStateOf(prefs.getString("username", "") ?: "") }
    var password by remember { mutableStateOf(prefs.getString("password", "") ?: "") }
    var isBtnFocused by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize().background(MainBackgroundGradient),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(480.dp)
                .background(CardDarkBlue, RoundedCornerShape(16.dp))
                .border(1.dp, Color(0xFF2B3F66), RoundedCornerShape(16.dp))
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("DERİN IPTV PLAYER PRO 2026", color = AquaAccent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Xtream Codes API Girişi", color = TextSecondary, fontSize = 14.sp)
            Spacer(modifier = Modifier.height(20.dp))

            OutlinedTextField(
                value = playlistName,
                onValueChange = { playlistName = it },
                label = { Text("Oynatma Listesi Adı", color = TextSecondary) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = AquaAccent)
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = serverUrl,
                onValueChange = { serverUrl = it },
                label = { Text("Sunucu Adresi (http://ornek.com:8080)", color = TextSecondary) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = AquaAccent)
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("Kullanıcı Adı", color = TextSecondary) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = AquaAccent)
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Şifre", color = TextSecondary) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = AquaAccent)
            )
            Spacer(modifier = Modifier.height(24.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(if (isBtnFocused) FocusedBlue else Color(0xFF1976D2), RoundedCornerShape(10.dp))
                    .border(if (isBtnFocused) 2.dp else 0.dp, Color.White, RoundedCornerShape(10.dp))
                    .onFocusChanged { isBtnFocused = it.isFocused }
                    .focusable()
                    .clickable {
                        prefs.edit()
                            .putString("playlist_name", playlistName)
                            .putString("server_url", serverUrl.trimEnd('/'))
                            .putString("username", username.trim())
                            .putString("password", password.trim())
                            .apply()
                        onLoginSuccess(serverUrl.trimEnd('/'), username.trim(), password.trim())
                    },
                contentAlignment = Alignment.Center
            ) {
                Text("BAĞLAN VE KAYDET", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}
