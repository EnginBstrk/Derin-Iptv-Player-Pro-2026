package com.deriniptv.playerpro

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deriniptv.playerpro.data.repository.CategoryItem
import com.deriniptv.playerpro.data.repository.XtreamRepository
import com.deriniptv.playerpro.ui.home.HomeScreen
import com.deriniptv.playerpro.ui.livetv.ChannelItem
import com.deriniptv.playerpro.ui.livetv.LiveTvScreen
import com.deriniptv.playerpro.ui.login.LoginScreen
import com.deriniptv.playerpro.ui.settings.SettingsScreen
import com.deriniptv.playerpro.ui.theme.AquaAccent
import com.deriniptv.playerpro.ui.theme.MainBackgroundGradient
import com.deriniptv.playerpro.ui.vod.VodItem
import com.deriniptv.playerpro.ui.vod.VodScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("derin_iptv_prefs", Context.MODE_PRIVATE)

        setContent {
            var serverUrl by remember { mutableStateOf(prefs.getString("server_url", "") ?: "") }
            var username by remember { mutableStateOf(prefs.getString("username", "") ?: "") }
            var password by remember { mutableStateOf(prefs.getString("password", "") ?: "") }

            var currentScreen by remember {
                mutableStateOf(if (serverUrl.isNotEmpty() && username.isNotEmpty()) "HOME" else "LOGIN")
            }

            var liveCategories by remember { mutableStateOf<List<CategoryItem>>(emptyList()) }
            var vodCategories by remember { mutableStateOf<List<CategoryItem>>(emptyList()) }
            var seriesCategories by remember { mutableStateOf<List<CategoryItem>>(emptyList()) }

            var liveChannels by remember { mutableStateOf<List<ChannelItem>>(emptyList()) }
            var movies by remember { mutableStateOf<List<VodItem>>(emptyList()) }
            var series by remember { mutableStateOf<List<VodItem>>(emptyList()) }

            var isLoading by remember { mutableStateOf(false) }
            var statusMessage by remember { mutableStateOf("") }

            LaunchedEffect(serverUrl, username, password) {
                if (serverUrl.isNotBlank() && username.isNotBlank()) {
                    isLoading = true
                    statusMessage = "Sunucuya bağlanılıyor..."
                    try {
                        var cleanUrl = serverUrl.trim()
                        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
                            cleanUrl = "http://$cleanUrl"
                        }
                        if (!cleanUrl.endsWith("/")) {
                            cleanUrl = "$cleanUrl/"
                        }

                        val repo = XtreamRepository(cleanUrl)
                        val u = username.trim()
                        val p = password.trim()

                        // 1. Önce Canlı TV Kategorileri ve Kanalları
                        withContext(Dispatchers.IO) { repo.fetchLiveCategories(u, p) }
                            .onSuccess { liveCategories = it }
                            .onFailure { statusMessage = "Kategori Hatası: ${it.message}" }

                        delay(300) // Sunucu hız sınırına takılmamak için kısa bekleme

                        withContext(Dispatchers.IO) { repo.fetchLiveChannels(u, p) }
                            .onSuccess {
                                liveChannels = it
                                statusMessage = "${it.size} kanal yüklendi"
                            }
                            .onFailure { statusMessage = "Kanal Hatası: ${it.message}" }

                        delay(300)
                        // 2. Filmler ve Kategorileri
                        withContext(Dispatchers.IO) { repo.fetchVodCategories(u, p) }
                            .onSuccess { vodCategories = it }
                        delay(300)
                        withContext(Dispatchers.IO) { repo.fetchMovies(u, p) }
                            .onSuccess { movies = it }

                        delay(300)

                        // 3. Diziler ve Kategorileri
                        withContext(Dispatchers.IO) { repo.fetchSeriesCategories(u, p) }
                            .onSuccess { seriesCategories = it }
                        delay(300)
                        withContext(Dispatchers.IO) { repo.fetchSeries(u, p) }
                            .onSuccess { series = it }

                        if (liveChannels.isNotEmpty()) {
                            statusMessage = "Hazır: ${liveChannels.size} Kanal • ${movies.size} Film • ${series.size} Dizi"
                        }
                    } catch (e: Exception) {
                        statusMessage = "Bağlantı Hatası: ${e.localizedMessage ?: e.message}"
                    } finally {
                        isLoading = false
                    }
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                when (currentScreen) {
                    "LOGIN" -> LoginScreen(
                        onLoginSuccess = { url, user, pass ->
                            serverUrl = url
                            username = user
                            password = pass
                            currentScreen = "HOME"
                        }
                    )
                    "HOME" -> HomeScreen(
                        onNavigateLiveTv = { currentScreen = "LIVE_TV" },
                        onNavigateMovies = { currentScreen = "MOVIES" },
                        onNavigateSeries = { currentScreen = "SERIES" },
                        onNavigateCatchup = { currentScreen = "CATCHUP" },
                        onNavigateSearch = { currentScreen = "SEARCH" },
                        onNavigateSettings = { currentScreen = "SETTINGS" }
                    )
                    "LIVE_TV" -> LiveTvScreen(
                        serverUrl = serverUrl,
                        username = username,
                        password = password,
                        channels = liveChannels,
                        categories = liveCategories,
                        onlyCatchupChannels = false,
                        onBack = { currentScreen = "HOME" }
                    )
                    "CATCHUP" -> LiveTvScreen(
                        serverUrl = serverUrl,
                        username = username,
                        password = password,
                        channels = liveChannels,
                        categories = liveCategories,
                        onlyCatchupChannels = true,
                        onBack = { currentScreen = "HOME" }
                    )
                    "MOVIES" -> VodScreen(
                        title = "Filmler",
                        serverUrl = serverUrl,
                        username = username,
                        password = password,
                        items = movies,
                        categories = vodCategories,
                        onBack = { currentScreen = "HOME" }
                    )
                    "SERIES" -> VodScreen(
                        title = "Diziler",
                        serverUrl = serverUrl,
                        username = username,
                        password = password,
                        items = series,
                        categories = seriesCategories,
                        onBack = { currentScreen = "HOME" }
                    )
                    "SEARCH" -> VodScreen(
                        title = "Genel Arama",
                        serverUrl = serverUrl,
                        username = username,
                        password = password,
                        items = movies + series,
                        categories = emptyList(),
                        onBack = { currentScreen = "HOME" }
                    )
                    "SETTINGS" -> {
                        BackHandler { currentScreen = "HOME" }
                        SettingsScreen(
                            onEditLogin = { currentScreen = "LOGIN" },
                            onBack = { currentScreen = "HOME" }
                        )
                    }
                }
            }
        }
    }
}
                    "HOME" -> HomeScreen(
                        onNavigateLiveTv = { currentScreen = "LIVE_TV" },
                        onNavigateMovies = { currentScreen = "MOVIES" },
                        onNavigateSeries = { currentScreen = "SERIES" },
                        onNavigateSearch = { currentScreen = "SEARCH" },
                        onNavigateSettings = { currentScreen = "SETTINGS" }
                    )
                    "LIVE_TV" -> LiveTvScreen(
                        serverUrl = serverUrl,
                        username = username,
                        password = password,
                        channels = liveChannels,
                        categories = liveCategories,
                        onBack = { currentScreen = "HOME" }
                    )
                    "MOVIES" -> VodScreen(
                        title = "Filmler",
                        serverUrl = serverUrl,
                        username = username,
                        password = password,
                        items = movies,
                        categories = vodCategories,
                        onBack = { currentScreen = "HOME" }
                    )
                    "SERIES" -> VodScreen(
                        title = "Diziler",
                        serverUrl = serverUrl,
                        username = username,
                        password = password,
                        items = series,
                        categories = seriesCategories,
                        onBack = { currentScreen = "HOME" }
                    )
                                       "SEARCH" -> VodScreen(
                        title = "Genel Arama",
                        serverUrl = serverUrl,
                        username = username,
                        password = password,
                        items = movies + series,
                        categories = emptyList(),
                        onBack = { currentScreen = "HOME" }
                    )
                                       "SETTINGS" -> {
                        BackHandler { currentScreen = "HOME" }
                        SettingsScreen(
                            onEditLogin = { currentScreen = "LOGIN" },
                            onBack = { currentScreen = "HOME" }
                        )
                    }
                }
            }
        }
    }
}
