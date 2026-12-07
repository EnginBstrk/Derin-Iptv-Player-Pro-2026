package com.deriniptv.playerpro.data.repository

import com.deriniptv.playerpro.data.api.XtreamApi
import com.deriniptv.playerpro.ui.livetv.ChannelItem
import com.deriniptv.playerpro.ui.vod.VodItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class XtreamRepository(baseUrl: String) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val api: XtreamApi = Retrofit.Builder()
        .baseUrl(if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/")
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(XtreamApi::class.java)

    suspend fun fetchLiveChannels(username: String, password: String): Result<List<ChannelItem>> =
        withContext(Dispatchers.IO) {
            try {
                val rawList = api.getLiveStreams(username, password)
                val mapped = rawList.mapIndexed { index, item ->
                    val id = (item["stream_id"] as? Double)?.toInt() ?: (index + 1)
                    val num = (item["num"] as? Double)?.toInt() ?: (index + 1)
                    val name = item["name"]?.toString() ?: "Kanal ${index + 1}"
                    val logo = item["stream_icon"]?.toString() ?: ""
                    ChannelItem(streamId = id, number = num, name = name, logoUrl = logo)
                }
                Result.success(mapped)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun fetchMovies(username: String, password: String): Result<List<VodItem>> =
        withContext(Dispatchers.IO) {
            try {
                val rawList = api.getVodStreams(username, password)
                val mapped = rawList.mapIndexed { index, item ->
                    val id = (item["stream_id"] as? Double)?.toInt() ?: (index + 1)
                    val name = item["name"]?.toString() ?: "Film ${index + 1}"
                    val poster = item["stream_icon"]?.toString() ?: ""
                    val ext = item["container_extension"]?.toString() ?: "mp4"
                    VodItem(id = id, title = name, posterUrl = poster, extension = ext, isSeries = false)
                }
                Result.success(mapped)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun fetchSeries(username: String, password: String): Result<List<VodItem>> =
        withContext(Dispatchers.IO) {
            try {
                val rawList = api.getSeries(username, password)
                val mapped = rawList.mapIndexed { index, item ->
                    val id = (item["series_id"] as? Double)?.toInt() ?: (index + 1)
                    val name = item["name"]?.toString() ?: "Dizi ${index + 1}"
                    val poster = item["cover"]?.toString() ?: ""
                    VodItem(id = id, title = name, posterUrl = poster, isSeries = true)
                }
                Result.success(mapped)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
