package com.example.ishitr_t_mobile_android.data.network.api

import com.example.ishitr_t_mobile_android.data.network.dto.ForecastResponse
import com.example.ishitr_t_mobile_android.data.network.dto.HistoryResponse
import com.example.ishitr_t_mobile_android.data.network.dto.PeriodListResponse
import com.example.ishitr_t_mobile_android.data.network.dto.StatisticsResponse
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface StatsService {

    @GET("api/v1/groups/{group_id}/periods")
    suspend fun getPeriods(
        @Path("group_id") groupId: Int
    ): PeriodListResponse

    @GET("api/v1/groups/{group_id}/statistics")
    suspend fun getStatistics(
        @Path("group_id") groupId: Int,
        @Query("period_id") periodId: Int? = null,
        @Query("resource_type") resourceType: String? = null
    ): StatisticsResponse

    @GET("api/v1/groups/{group_id}/forecast")
    suspend fun getForecast(
        @Path("group_id") groupId: Int,
        @Query("resource_type") resourceType: String? = null
    ): ForecastResponse

    @GET("api/v1/groups/{group_id}/history")
    suspend fun getHistory(
        @Path("group_id") groupId: Int,
        @Query("limit") limit: Int = 20,
        @Query("offset") offset: Int = 0
    ): HistoryResponse
}