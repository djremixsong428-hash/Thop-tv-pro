package com.example.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query
import retrofit2.http.Streaming
import retrofit2.http.Url

/**
 * Retrofit interface for Xtream Codes `/player_api.php` endpoints.
 * Uses dynamic @Url so each user's configured HTTP/HTTPS server is supported cleanly.
 */
interface XtreamApiService {

    @GET
    suspend fun authenticate(
        @Url apiUrl: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Header("User-Agent") userAgent: String = "IPTVSmartersPlayer"
    ): Response<ResponseBody>

    @Streaming
    @GET
    suspend fun getAction(
        @Url apiUrl: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String
    ): Response<ResponseBody>

    @Streaming
    @GET
    suspend fun getActionWithCategory(
        @Url apiUrl: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String,
        @Query("category_id") categoryId: String
    ): Response<ResponseBody>

    @GET
    suspend fun getVodInfo(
        @Url apiUrl: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_vod_info",
        @Query("vod_id") vodId: String
    ): Response<ResponseBody>

    @GET
    suspend fun getSeriesInfo(
        @Url apiUrl: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_series_info",
        @Query("series_id") seriesId: String
    ): Response<ResponseBody>

    @GET
    suspend fun getShortEpg(
        @Url apiUrl: String,
        @Query("username") username: String,
        @Query("password") password: String,
        @Query("action") action: String = "get_short_epg",
        @Query("stream_id") streamId: String,
        @Query("limit") limit: Int = 12
    ): Response<ResponseBody>
}
