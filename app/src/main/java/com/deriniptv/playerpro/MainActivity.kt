package com.deriniptv.playerpro

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.deriniptv.playerpro.data.repository.CategoryItem
import com.deriniptv.playerpro.data.repository.XtreamRepository
import com.deriniptv.playerpro.ui.home.HomeScreen
import com.deriniptv.playerpro.ui.livetv.ChannelItem
import com.deriniptv.playerpro.ui.livetv.LiveTvScreen
import com.deriniptv.playerpro.ui.login.LoginScreen
import com.deriniptv.playerpro.ui.settings.SettingsScreen
import com.deriniptv.playerpro.ui.splash.SplashScreen
import com.deriniptv.playerpro.ui.vod.VodItem
import com.deriniptv.playerpro.ui.vod.VodScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.parseColor("#0A1120")))
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val prefs = getSharedPreferences("derin_iptv_prefs", Context.MODE_PRIVATE)

        setContent {
            var serverUrl by remember { mutableStateOf(prefs.getString("server_url", "") ?: "") }
            var username by remember { mutableStateOf(prefs.getString("username", "") ?: "") }
            var password by remember { mutableStateOf(prefs.getString("password", "") ?: "") }

            var currentScreen by remember {
                mutableStateOf(if (serverUrl.isNotEmpty() && username.isNotEmpty()) "SPLASH" else "LOGIN")
            }

            var liveCategories by remember { mutableStateOf<List<CategoryItem>>(emptyList()) }
            var vodCategories by remember { mutableStateOf<List<CategoryItem>>(emptyList()) }
            var seriesCategories by remember { mutableStateOf<List<CategoryItem>>(emptyList()) }

            var liveChannels by remember { mutableStateOf<List<ChannelItem>>(emptyList()) }
            var movies by remember { mutableStateOf<List<VodItem>>(emptyList()) }
            var series by remember { mutableStateOf<List<VodItem>>(emptyList()) }

            LaunchedEffect(serverUrl, username, password) {
                if (serverUrl.isNotBlank() && username.isNotBlank()) {
                    delay(350)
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

                        withContext(Dispatchers.IO) { repo.fetchLiveChannels(u, p) }
                            .onSuccess {
                                liveChannels = it
                                android.widget.Toast.makeText(this@MainActivity, "Yüklendi: ${it.size} kanal", android.widget.Toast.LENGTH_SHORT).show()
                            }
                            .onFailure { err ->
                                android.widget.Toast.makeText(this@MainActivity, "HATA: ${err.message}", android.widget.Toast.LENGTH_LONG).show()
                            }

                        delay(400)
                        withContext(Dispatchers.IO) { repo.fetchLiveCategories(u, p) }
                            .onSuccess { liveCategories = it }

                        delay(400)
                        withContext(Dispatchers.IO) { repo.fetchMovies(u, p) }
                            .onSuccess { movies = it }
                        delay(400)
                        withContext(Dispatchers.IO) { repo.fetchVodCategories(u, p) }
                            .onSuccess { vodCategories = it }

                        delay(400)
                        withContext(Dispatchers.IO) { repo.fetchSeries(u, p) }
                            .onSuccess { series = it }
                        delay(400)
                        withContext(Dispatchers.IO) { repo.fetchSeriesCategories(u, p) }
                            .onSuccess { seriesCategories = it }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
            val hiddenGroupIds = remember(currentScreen) {
                prefs.getStringSet("hidden_group_ids", emptySet()) ?: emptySet()
            }
            val visibleLiveCategories = remember(liveCategories, hiddenGroupIds) {
                liveCategories.filter { !hiddenGroupIds.contains("LIVE_${it.id}") }
            }
            val visibleLiveChannels = remember(liveChannels, hiddenGroupIds) {
                liveChannels.filter { !hiddenGroupIds.contains("LIVE_${it.categoryId}") }
            }
            val visibleVodCategories = remember(vodCategories, hiddenGroupIds) {
                vodCategories.filter { !hiddenGroupIds.contains("VOD_${it.id}") }
            }
            val visibleMovies = remember(movies, hiddenGroupIds) {
                movies.filter { !hiddenGroupIds.contains("VOD_${it.categoryId}") }
            }
            val visibleSeriesCategories = remember(seriesCategories, hiddenGroupIds) {
                seriesCategories.filter { !hiddenGroupIds.contains("SERIES_${it.id}") }
            }
            val visibleSeries = remember(series, hiddenGroupIds) {
                series.filter { !hiddenGroupIds.contains("SERIES_${it.categoryId}") }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A1120))
            ) {
                when (currentScreen) {
                    "LOGIN" -> LoginScreen(
                        onLoginSuccess = { url, user, pass ->
                            serverUrl = url
                            username = user
                            password = pass
                            currentScreen = "SPLASH"
                        }
                    )
                    "SPLASH" -> SplashScreen(
                        onFinished = { currentScreen = "HOME" }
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
                        channels = visibleLiveChannels,
                        categories = visibleLiveCategories,
                        onlyCatchupChannels = false,
                        onBack = { currentScreen = "HOME" },
                        onNavigateHome = { currentScreen = "HOME" },
                        onNavigateMovies = { currentScreen = "MOVIES" },
                        onNavigateSeries = { currentScreen = "SERIES" },
                        onNavigateSettings = { currentScreen = "SETTINGS" }
                    )
                    "CATCHUP" -> LiveTvScreen(
                        serverUrl = serverUrl,
                        username = username,
                        password = password,
                        channels = visibleLiveChannels,
                        categories = visibleLiveCategories,
                        onlyCatchupChannels = true,
                        onBack = { currentScreen = "HOME" },
                        onNavigateHome = { currentScreen = "HOME" },
                        onNavigateMovies = { currentScreen = "MOVIES" },
                        onNavigateSeries = { currentScreen = "SERIES" },
                        onNavigateSettings = { currentScreen = "SETTINGS" }
                    )
                    "MOVIES" -> {
                        BackHandler { currentScreen = "LIVE_TV" }
                        VodScreen(
                            title = "Filmler",
                            serverUrl = serverUrl,
                            username = username,
                            password = password,
                            items = visibleMovies,
                            categories = visibleVodCategories,
                            onBack = { currentScreen = "LIVE_TV" }
                        )
                    }
                    "SERIES" -> {
                        BackHandler { currentScreen = "LIVE_TV" }
                        VodScreen(
                            title = "Diziler",
                            serverUrl = serverUrl,
                            username = username,
                            password = password,
                            items = visibleSeries,
                            categories = visibleSeriesCategories,
                            onBack = { currentScreen = "LIVE_TV" }
                        )
                    }
                    "SEARCH" -> {
                        BackHandler { currentScreen = "HOME" }
                        VodScreen(
                            title = "Genel Arama",
                            serverUrl = serverUrl,
                            username = username,
                            password = password,
                            items = movies + series,
                            categories = emptyList(),
                            onBack = { currentScreen = "HOME" }
                        )
                    }
                    "SETTINGS" -> {
                        BackHandler { currentScreen = "LIVE_TV" }
                        SettingsScreen(
                            liveCategories = liveCategories,
                            vodCategories = vodCategories,
                            seriesCategories = seriesCategories,
                            onEditLogin = { currentScreen = "LOGIN" },
                            onBack = { currentScreen = "LIVE_TV" }
                        )
                    }
                }
            }
        }
    }
}
