package com.pranshulgg.weather_master_app.core.network.sources.search.openmeteo

import com.pranshulgg.weather_master_app.core.network.sources.search.openmeteo.json.OpenMeteoSearchJson
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface OpenMeteoSearchApi {

    @GET("search")
    suspend fun search(
        @Query("name") query: String,
        @Query("count") count: Int = 10,
        /**
         * The geocoding index is language-partitioned: a Chinese query only
         * matches when "zh" is requested (with "en" it returns nothing at all).
         * Callers pass the language explicitly so they can fall back.
         */
        @Query("language") language: String = "zh",
        @Query("format") format: String = "json"
    ): Response<OpenMeteoSearchJson>

    companion object {

        private const val BASE_URL = "https://geocoding-api.open-meteo.com/v1/"

        fun create(): OpenMeteoSearchApi {

            val client = OkHttpClient.Builder()
                .callTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .build()

            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .client(client)
                .build()
                .create(OpenMeteoSearchApi::class.java)

        }

    }

}