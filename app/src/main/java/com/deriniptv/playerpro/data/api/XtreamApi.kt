package com.deriniptv.playerpro.data.api

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Streaming

interface XtreamApi {
    @Streaming
        @GET("player_api.php?action=get_simple_data_table")
    suspend fun getSimpleEpg(
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("stream_id") streamId: Int
    ): ResponseBody

    @Streaming
    @GET("player_api.php")
    suspend fun getVodCategories(
        @Query("username") user: String,
        @Query("password") pass: String,
        @Query("action") action: String = "get_vod_categories"
    ): ResponseBody

    @Streaming
    @GET("player_api.php")
    suspend fun getSeriesCategories(
        @Query("username") user: String,
        @Query("password") pass: String,
        @Query("action") action: String = "get_series_categories"
    ): ResponseBody

    @Streaming
    @GET("player_api.php")
    suspend fun getLiveStreams(
        @Query("username") user: String,
        @Query("password") pass: String,
        @Query("action") action: String = "get_live_streams"
    ): ResponseBody

    @Streaming
    @GET("player_api.php")
    suspend fun getVodStreams(
        @Query("username") user: String,
        @Query("password") pass: String,
        @Query("action") action: String = "get_vod_streams"
    ): ResponseBody

    @Streaming
    @GET("player_api.php")
    suspend fun getSeries(
        @Query("username") user: String,
        @Query("password") pass: String,
        @Query("action") action: String = "get_series"
    ): ResponseBody

    @Streaming
    @GET("player_api.php")
    suspend fun getSimpleEpg(
        @Query("username") user: String,
        @Query("password") pass: String,
        @Query("stream_id") streamId: Int,
        @Query("action") action: String = "get_simple_data_table"
    ): ResponseBody

    @Streaming
    @GET("player_api.php")
    suspend fun getSeriesInfo(
        @Query("username") user: String,
        @Query("password") pass: String,
        @Query("series_id") seriesId: Int,
        @Query("action") action: String = "get_series_info"
    ): ResponseBody
}
