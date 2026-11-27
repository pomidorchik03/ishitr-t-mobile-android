package com.example.ishitr_t_mobile_android.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MemberShareDto(
    @SerialName("member_id") val memberId: String,
    val name: String,
    val percentage: Int,
    @SerialName("used_value") val usedValue: Double,
    @SerialName("daily_average") val dailyAverage: Double
)

@Serializable
data class StatsResponse(
    val metric: String, // "GB" | "MINUTES"
    val period: String, // "WEEK" | "MONTH" | "YEAR"
    val shares: List<MemberShareDto>
)

@Serializable
data class ForecastResponse(
    val title: String,
    val subtitle: String,
    @SerialName("estimated_depletion_date") val estimatedDepletionDate: String? = null
)

@Serializable
data class HistoryItemDto(
    val date: String,
    val total: Double,
    val breakdown: String
)

@Serializable
data class HistoryResponse(
    val items: List<HistoryItemDto>
)