package com.deriniptv.playerpro.data.repository

import android.util.Base64
import com.deriniptv.playerpro.ui.livetv.ChannelItem
import com.deriniptv.playerpro.ui.vod.VodItem
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import okhttp3.dnsoverhttps.DnsOverHttps
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Streaming
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class CategoryItem(val id: String, val name: String)
data class EpisodeItem(
    val id: Int,
    val title: String,
    val season: Int,
    val episodeNum: Int,
    val extension: String = "mp4"
)
data class CatchupProgram(
    val id: String,
    val title: String,
    val startFormatted: String,
    val timeshiftStart: String,
    val durationMinutes: Int
)

interface XtreamApiService {
    @GET("player_api.php")
    suspend fun authenticate(
        @Query("username") username: String,
        @Query("password") password: String
    ): ResponseBody

    @GET("player_api.php?action=get_live_categories")
    suspend fun getLiveCategories(
        @Query("username") username: String,
        @Query("password") password: String
    ): ResponseBody

    @GET("player_api.php?action=get_vod_categories")
    suspend fun getVodCategories(
        @Query("username") username: String,
        @Query("password") password: String
    ): ResponseBody

    @GET("player_api.php?action=get_series_categories")
    suspend fun getSeriesCategories(
        @Query("username") username: String,
        @Query("password") password: String
    ): ResponseBody

    @Streaming
    @GET("player_api.php?action=get_live_streams")
    suspend fun getLiveStreams(
        @Query("username") username: String,
        @Query("password") password: String
    ): ResponseBody

    @Streaming
    @GET("player_api.php?action=get_vod_streams")
    suspend fun getVodStreams(
        @Query("username") username: String,
        @Query("password") password: String
    ): ResponseBody

    @Streaming
    @GET("player_api.php?action=get_series")
    suspend fun getSeries(
        @Query("username") username: String,
        @Query("password") password: String
    ): ResponseBody

    @GET("player_api.php?action=get_series_info")
    suspend fun getSeriesInfo(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("series_id") seriesId: Int
    ): ResponseBody

    @GET("player_api.php?action=get_short_epg&limit=20")
    suspend fun getSimpleEpg(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("stream_id") streamId: Int
    ): ResponseBody
}

private fun buildResilientOkHttpClient(): OkHttpClient {
    val bootstrapClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    val dohDns = DnsOverHttps.Builder()
        .client(bootstrapClient)
        .url("https://cloudflare-dns.com".toHttpUrl())
        .bootstrapDnsHosts(
            InetAddress.getByName("1.1.1.1"),
            InetAddress.getByName("1.0.0.1"),
            InetAddress.getByName("8.8.8.8"),
            InetAddress.getByName("8.8.4.4")
        )
        .build()

    val fallbackDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            return try {
                Dns.SYSTEM.lookup(hostname)
            } catch (_: UnknownHostException) {
                dohDns.lookup(hostname)
            }
        }
    }

    return bootstrapClient.newBuilder()
        .dns(fallbackDns)
        .retryOnConnectionFailure(true)
        .build()
}

class XtreamRepository(rawBaseUrl: String) {
        companion object {
        private val sharedClient: OkHttpClient by lazy { buildResilientOkHttpClient() }
        val shortEpgCache = ConcurrentHashMap<Int, Pair<Long, Pair<String, String>>>()
        fun clearEpgCache() {
            shortEpgCache.clear()
        }
    }

    private val baseUrl = if (rawBaseUrl.trim().endsWith("/")) rawBaseUrl.trim() else "${rawBaseUrl.trim()}/"

    private val api: XtreamApiService = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(sharedClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(XtreamApiService::class.java)

    private fun JsonReader.nextStringSafe(): String {
        return when (peek()) {
            JsonToken.NULL -> { nextNull(); "" }
            JsonToken.NUMBER -> nextString()
            JsonToken.BOOLEAN -> nextBoolean().toString()
            JsonToken.STRING -> nextString()
            else -> { skipValue(); "" }
        }
    }

    private fun JsonReader.nextIntSafe(default: Int): Int {
        return when (peek()) {
            JsonToken.NULL -> { nextNull(); default }
            JsonToken.NUMBER -> try { nextInt() } catch (e: Exception) { nextDouble().toInt() }
            JsonToken.STRING -> nextString().trim().toDoubleOrNull()?.toInt() ?: default
            else -> { skipValue(); default }
        }
    }

    private fun decodeBase64Safe(raw: String): String {
        return try {
            val decoded = Base64.decode(raw, Base64.DEFAULT)
            String(decoded, Charsets.UTF_8)
        } catch (e: Exception) {
            raw
        }
    }

    private fun parseCategories(body: ResponseBody): List<CategoryItem> {
        val list = mutableListOf(CategoryItem(id = "ALL", name = "Tümü"))
        body.byteStream().use { stream ->
            val reader = JsonReader(InputStreamReader(stream, "UTF-8"))
            reader.isLenient = true
            if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                reader.beginArray()
                while (reader.hasNext()) {
                    var id = ""
                    var name = ""
                    reader.beginObject()
                    while (reader.hasNext()) {
                        when (reader.nextName()) {
                            "category_id" -> id = reader.nextStringSafe()
                            "category_name" -> name = reader.nextStringSafe()
                            else -> reader.skipValue()
                        }
                    }
                    reader.endObject()
                    if (id.isNotBlank() && name.isNotBlank()) {
                        list.add(CategoryItem(id = id, name = name))
                    }
                }
                reader.endArray()
            }
        }
        return list
    }

    suspend fun fetchLiveCategories(username: String, password: String): Result<List<CategoryItem>> =
        withContext(Dispatchers.IO) {
            try { Result.success(parseCategories(api.getLiveCategories(username, password))) }
            catch (e: Exception) { Result.failure(e) }
        }

    suspend fun fetchVodCategories(username: String, password: String): Result<List<CategoryItem>> =
        withContext(Dispatchers.IO) {
            try { Result.success(parseCategories(api.getVodCategories(username, password))) }
            catch (e: Exception) { Result.failure(e) }
        }

            suspend fun fetchMovies(username: String, password: String): Result<List<VodItem>> =
        withContext(Dispatchers.IO) {
            try {
                val body = api.getVodStreams(username, password)
                val list = ArrayList<VodItem>(2000)
                body.byteStream().use { stream ->
                    val reader = JsonReader(InputStreamReader(stream, "UTF-8"))
                    reader.isLenient = true
                    if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                        reader.beginArray()
                        var index = 1
                        while (reader.hasNext()) {
                            var id = index
                            var name = ""
                            var poster = ""
                            var ext = "mp4"
                            var catId = ""
                            reader.beginObject()
                            while (reader.hasNext()) {
                                when (reader.nextName()) {
                                    "stream_id" -> id = reader.nextIntSafe(index)
                                    "name" -> name = reader.nextStringSafe()
                                    "stream_icon" -> poster = reader.nextStringSafe()
                                    "container_extension" -> ext = reader.nextStringSafe().ifBlank { "mp4" }
                                    "category_id" -> catId = reader.nextStringSafe()
                                    else -> reader.skipValue()
                                }
                            }
                            reader.endObject()
                            if (name.isBlank()) name = "Film $index"
                            list.add(VodItem(id = id, title = name, posterUrl = poster, extension = ext, categoryId = catId, isSeries = false))
                            index++
                        }
                        reader.endArray()
                    }
                }
                Result.success(list)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun fetchSeriesCategories(username: String, password: String): Result<List<CategoryItem>> =
        withContext(Dispatchers.IO) {
            try { Result.success(parseCategories(api.getSeriesCategories(username, password))) }
            catch (e: Exception) { Result.failure(e) }
        }
    suspend fun fetchLiveChannels(username: String, password: String): Result<List<ChannelItem>> =
        withContext(Dispatchers.IO) {
            try {
                val body = api.getLiveStreams(username, password)
                val list = ArrayList<ChannelItem>(2000)
                body.byteStream().use { stream ->
                    val reader = JsonReader(InputStreamReader(stream, "UTF-8"))
                    reader.isLenient = true
                    if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                        reader.beginArray()
                        var index = 1
                        while (reader.hasNext()) {
                            var id = index
                            var num = index
                            var name = ""
                            var logo = ""
                            var catId = ""
                            var tvArchive = 0
                            var archiveDuration = 0
                            reader.beginObject()
                            while (reader.hasNext()) {
                                when (reader.nextName()) {
                                    "stream_id" -> id = reader.nextIntSafe(index)
                                    "num" -> num = reader.nextIntSafe(index)
                                    "name" -> name = reader.nextStringSafe()
                                    "stream_icon" -> logo = reader.nextStringSafe()
                                    "category_id" -> catId = reader.nextStringSafe()
                                    "tv_archive" -> tvArchive = reader.nextIntSafe(0)
                                    "tv_archive_duration" -> archiveDuration = reader.nextIntSafe(0)
                                    else -> reader.skipValue()
                                }
                            }
                            reader.endObject()
                            if (name.isBlank()) name = "Kanal $index"
                            list.add(
                                ChannelItem(
                                    streamId = id,
                                    number = num,
                                    name = name,
                                    logoUrl = logo,
                                    categoryId = catId,
                                    hasCatchup = (tvArchive == 1 || archiveDuration > 0),
                                    catchupDays = if (archiveDuration > 0) archiveDuration else 7
                                )
                            )
                            index++
                        }
                        reader.endArray()
                    }
                }
                Result.success(list)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

        suspend fun fetchCatchupPrograms(username: String, password: String, streamId: Int): Result<List<CatchupProgram>> =
        withContext(Dispatchers.IO) {
            try {
                val body = api.getSimpleEpg(username, password, streamId)
                val programs = mutableListOf<CatchupProgram>()
                val displayFmt = SimpleDateFormat("dd MMM HH:mm", Locale("tr"))
                val urlFmt = SimpleDateFormat("yyyy-MM-dd:HH-mm", Locale.US)
                val rawDateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                val nowSec = System.currentTimeMillis() / 1000

                body.byteStream().use { stream ->
                    val reader = JsonReader(InputStreamReader(stream, "UTF-8"))
                    reader.isLenient = true
                    if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                        reader.beginObject()
                        while (reader.hasNext()) {
                            if (reader.nextName() == "epg_listings" && reader.peek() == JsonToken.BEGIN_ARRAY) {
                                reader.beginArray()
                                while (reader.hasNext()) {
                                    var id = ""
                                    var title = ""
                                    var startStr = ""
                                    var stopStr = ""
                                    var startTs = 0L
                                    var stopTs = 0L
                                    reader.beginObject()
                                    while (reader.hasNext()) {
                                        when (reader.nextName()) {
                                            "id" -> id = reader.nextStringSafe()
                                            "title" -> title = decodeBase64Safe(reader.nextStringSafe())
                                            "start" -> startStr = reader.nextStringSafe()
                                            "end", "stop" -> stopStr = reader.nextStringSafe()
                                            "start_timestamp" -> startTs = reader.nextStringSafe().toLongOrNull() ?: 0L
                                            "stop_timestamp" -> stopTs = reader.nextStringSafe().toLongOrNull() ?: 0L
                                            else -> reader.skipValue()
                                        }
                                    }
                                    reader.endObject()
                                    if (startTs == 0L && startStr.isNotBlank()) {
                                        startTs = try { (rawDateFmt.parse(startStr)?.time ?: 0L) / 1000 } catch (e: Exception) { 0L }
                                    }
                                    if (stopTs == 0L && stopStr.isNotBlank()) {
                                        stopTs = try { (rawDateFmt.parse(stopStr)?.time ?: 0L) / 1000 } catch (e: Exception) { 0L }
                                    }
                                    if (startTs > 0 && startTs < nowSec) {
                                        val startDate = Date(startTs * 1000)
                                        val durationMin = if (stopTs > startTs) ((stopTs - startTs) / 60).toInt().coerceAtLeast(1) else 60
                                        programs.add(
                                            CatchupProgram(
                                                id = id,
                                                title = title.ifBlank { "Arşiv Yayını" },
                                                startFormatted = displayFmt.format(startDate),
                                                timeshiftStart = urlFmt.format(startDate),
                                                durationMinutes = durationMin
                                            )
                                        )
                                    }
                                }
                                reader.endArray()
                            } else {
                                reader.skipValue()
                            }
                        }
                        reader.endObject()
                    }
                }
                Result.success(programs.reversed())
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

       suspend fun fetchShortEpg(
        username: String,
        password: String,
        streamId: Int,
        cacheMode: String = "Normal"
    ): Result<Pair<String, String>> =
        withContext(Dispatchers.IO) {
            val maxEntries = when (cacheMode) {
                "Düşük" -> 50
                "Yüksek" -> 1000
                else -> 250
            }
            val nowMs = System.currentTimeMillis()
            synchronized(shortEpgCache) {
                val cached = shortEpgCache[streamId]
                if (cached != null && (nowMs - cached.first) < 5 * 60_000L) {
                    return@withContext Result.success(cached.second)
                }
            }

            try {
                val body = api.getSimpleEpg(username, password, streamId)
                val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
                val rawDateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                val nowSec = nowMs / 1000

                var nowProgram = "Canlı Yayın"
                var nextProgram = "Sonraki Program"
                var foundNow = false
                var foundNext = false

                body.byteStream().use { stream ->
                    val reader = JsonReader(InputStreamReader(stream, "UTF-8"))
                    reader.isLenient = true
                    if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                        reader.beginObject()
                        while (reader.hasNext()) {
                            if (reader.nextName() == "epg_listings" && reader.peek() == JsonToken.BEGIN_ARRAY) {
                                reader.beginArray()
                                while (reader.hasNext()) {
                                    var title = ""
                                    var startStr = ""
                                    var stopStr = ""
                                    var startTs = 0L
                                    var stopTs = 0L
                                    reader.beginObject()
                                    while (reader.hasNext()) {
                                        when (reader.nextName()) {
                                            "title" -> title = decodeBase64Safe(reader.nextStringSafe())
                                            "start" -> startStr = reader.nextStringSafe()
                                            "end", "stop" -> stopStr = reader.nextStringSafe()
                                            "start_timestamp" -> startTs = reader.nextStringSafe().toLongOrNull() ?: 0L
                                            "stop_timestamp" -> stopTs = reader.nextStringSafe().toLongOrNull() ?: 0L
                                            else -> reader.skipValue()
                                        }
                                    }
                                    reader.endObject()

                                    if (startTs == 0L && startStr.isNotBlank()) {
                                        startTs = try { (rawDateFmt.parse(startStr)?.time ?: 0L) / 1000 } catch (_: Exception) { 0L }
                                    }
                                    if (stopTs == 0L && stopStr.isNotBlank()) {
                                        stopTs = try { (rawDateFmt.parse(stopStr)?.time ?: 0L) / 1000 } catch (_: Exception) { 0L }
                                    }

                                    if (title.isNotBlank() && startTs > 0L) {
                                        val sTime = timeFmt.format(Date(startTs * 1000))
                                        val eTime = if (stopTs > 0L) timeFmt.format(Date(stopTs * 1000)) else ""
                                        val timeRange = if (eTime.isNotBlank()) "$sTime - $eTime" else sTime

                                        if (!foundNow && startTs <= nowSec && (stopTs == 0L || stopTs > nowSec)) {
                                            nowProgram = "▶ $timeRange  $title"
                                            foundNow = true
                                        } else if (foundNow && !foundNext && startTs >= nowSec) {
                                            nextProgram = "⏭ Sonraki ($sTime): $title"
                                            foundNext = true
                                        } else if (!foundNow && !foundNext && startTs > nowSec) {
                                            nextProgram = "⏭ Sonraki ($sTime): $title"
                                            foundNext = true
                                        }
                                    }
                                }
                                reader.endArray()
                            } else {
                                reader.skipValue()
                            }
                        }
                        reader.endObject()
                    }
                }
                val pair = nowProgram to nextProgram
                synchronized(shortEpgCache) {
                    if (shortEpgCache.size >= maxEntries) {
                        val oldestKey = shortEpgCache.keys.firstOrNull()
                        if (oldestKey != null) shortEpgCache.remove(oldestKey)
                    }
                    shortEpgCache[streamId] = nowMs to pair
                }
                Result.success(pair)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
        suspend fun fetchSeries(username: String, password: String): Result<List<VodItem>> =
        withContext(Dispatchers.IO) {
            try {
                val body = api.getSeries(username, password)
                val list = ArrayList<VodItem>(1000)
                body.byteStream().use { stream ->
                    val reader = JsonReader(InputStreamReader(stream, "UTF-8"))
                    reader.isLenient = true
                    if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                        reader.beginArray()
                        var index = 1
                        while (reader.hasNext()) {
                            var id = index
                            var name = ""
                            var cover = ""
                            var catId = ""
                            reader.beginObject()
                            while (reader.hasNext()) {
                                when (reader.nextName()) {
                                    "series_id" -> id = reader.nextIntSafe(index)
                                    "name" -> name = reader.nextStringSafe()
                                    "cover" -> cover = reader.nextStringSafe()
                                    "category_id" -> catId = reader.nextStringSafe()
                                    else -> reader.skipValue()
                                }
                            }
                            reader.endObject()
                            if (name.isBlank()) name = "Dizi $index"
                            list.add(
                                VodItem(
                                    id = id,
                                    title = name,
                                    posterUrl = cover,
                                    categoryId = catId,
                                    isSeries = true
                                )
                            )
                            index++
                        }
                        reader.endArray()
                    }
                }
                Result.success(list)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun fetchSeriesEpisodes(username: String, password: String, seriesId: Int): Result<List<EpisodeItem>> =
        withContext(Dispatchers.IO) {
            try {
                val body = api.getSeriesInfo(username, password, seriesId)
                val episodes = mutableListOf<EpisodeItem>()
                body.byteStream().use { stream ->
                    val reader = JsonReader(InputStreamReader(stream, "UTF-8"))
                    reader.isLenient = true
                    if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                        reader.beginObject()
                        while (reader.hasNext()) {
                            if (reader.nextName() == "episodes" && reader.peek() == JsonToken.BEGIN_OBJECT) {
                                reader.beginObject()
                                while (reader.hasNext()) {
                                    val seasonKey = reader.nextName()
                                    val seasonInt = seasonKey.toIntOrNull() ?: 1
                                    if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                                        reader.beginArray()
                                        var epCounter = 1
                                        while (reader.hasNext()) {
                                            var epId = 0
                                            var title = ""
                                            var ext = "mp4"
                                            var epNum = epCounter
                                            reader.beginObject()
                                            while (reader.hasNext()) {
                                                when (reader.nextName()) {
                                                    "id" -> epId = reader.nextIntSafe(0)
                                                    "title" -> title = reader.nextStringSafe()
                                                    "container_extension" -> ext = reader.nextStringSafe().ifBlank { "mp4" }
                                                    "episode_num" -> epNum = reader.nextIntSafe(epCounter)
                                                    else -> reader.skipValue()
                                                }
                                            }
                                            reader.endObject()
                                            if (epId > 0) {
                                                val displayTitle = title.ifBlank { "Sezon $seasonInt - Bölüm $epNum" }
                                                episodes.add(
                                                    EpisodeItem(
                                                        id = epId,
                                                        title = displayTitle,
                                                        season = seasonInt,
                                                        episodeNum = epNum,
                                                        extension = ext
                                                    )
                                                )
                                            }
                                            epCounter++
                                        }
                                        reader.endArray()
                                    } else {
                                        reader.skipValue()
                                    }
                                }
                                reader.endObject()
                            } else {
                                reader.skipValue()
                            }
                        }
                        reader.endObject()
                    }
                }
                Result.success(episodes)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
