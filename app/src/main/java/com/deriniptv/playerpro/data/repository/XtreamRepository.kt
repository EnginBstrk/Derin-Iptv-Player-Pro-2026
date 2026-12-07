package com.deriniptv.playerpro.data.repository

import com.deriniptv.playerpro.data.api.XtreamApi
import com.deriniptv.playerpro.ui.livetv.ChannelItem
import com.deriniptv.playerpro.ui.vod.VodItem
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Retrofit
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

data class CategoryItem(
    val id: String,
    val name: String
)

class XtreamRepository(baseUrl: String) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "IPTVSmartersPro")
                .header("Accept", "*/*")
                .build()
            chain.proceed(request)
        }
        .build()

    private val api: XtreamApi = Retrofit.Builder()
        .baseUrl(if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/")
        .client(client)
        .build()
        .create(XtreamApi::class.java)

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
                            reader.beginObject()
                            while (reader.hasNext()) {
                                when (reader.nextName()) {
                                    "stream_id" -> id = reader.nextIntSafe(index)
                                    "num" -> num = reader.nextIntSafe(index)
                                    "name" -> name = reader.nextStringSafe()
                                    "stream_icon" -> logo = reader.nextStringSafe()
                                    "category_id" -> catId = reader.nextStringSafe()
                                    else -> reader.skipValue()
                                }
                            }
                            reader.endObject()
                            if (name.isBlank()) name = "Kanal $index"
                            list.add(ChannelItem(streamId = id, number = num, name = name, logoUrl = logo, categoryId = catId))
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
                            var poster = ""
                            var catId = ""
                            reader.beginObject()
                            while (reader.hasNext()) {
                                when (reader.nextName()) {
                                    "series_id" -> id = reader.nextIntSafe(index)
                                    "name" -> name = reader.nextStringSafe()
                                    "cover" -> poster = reader.nextStringSafe()
                                    "category_id" -> catId = reader.nextStringSafe()
                                    else -> reader.skipValue()
                                }
                            }
                            reader.endObject()
                            if (name.isBlank()) name = "Dizi $index"
                            list.add(VodItem(id = id, title = name, posterUrl = poster, categoryId = catId, isSeries = true))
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
}
