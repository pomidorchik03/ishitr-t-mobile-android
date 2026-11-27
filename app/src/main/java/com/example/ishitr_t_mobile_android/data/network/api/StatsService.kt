package com.example.ishitr_t_mobile_android.data.network.api

import com.example.ishitr_t_mobile_android.data.network.dto.ForecastResponse
import com.example.ishitr_t_mobile_android.data.network.dto.HistoryResponse
import com.example.ishitr_t_mobile_android.data.network.dto.StatsResponse
import retrofit2.http.GET
import retrofit2.http.Query

interface StatsService {

    @GET("api/v1/stats")
    suspend fun getStats(
        @Query("metric") metric: String,
        @Query("period") period: String,
        @Query("month") month: String? = null
    ): StatsResponse

    @GET("api/v1/stats/forecast")
    suspend fun getForecast(
        @Query("metric") metric: String
    ): ForecastResponse

    @GET("api/v1/stats/history")
    suspend fun getHistory(
        @Query("metric") metric: String,
        @Query("period") period: String
    ): HistoryResponse
}