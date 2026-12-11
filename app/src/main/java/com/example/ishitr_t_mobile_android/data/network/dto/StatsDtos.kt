package com.example.ishitr_t_mobile_android.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class PeriodInfoDto(
    @SerialName("period_id") val periodId: Int,
    @SerialName("period_start") val periodStart: String,
    @SerialName("period_end") val periodEnd: String,
    val status: String, // "ACTIVE" | "ARCHIVED"
    @SerialName("is_current") val isCurrent: Boolean = false,
    @SerialName("package_id") val packageId: Int,
    @SerialName("package_name") val packageName: String,
    @SerialName("total_traffic_gb") val totalTrafficGb: Double = 0.0,
    @SerialName("total_minutes") val totalMinutes: Int = 0
)

@Serializable
data class PeriodListResponse(
    @SerialName("group_id") val groupId: Int,
    val periods: List<PeriodInfoDto> = emptyList()
)

@Serializable
data class DailyUsageEntryDto(
    val date: String, // "YYYY-MM-DD"
    @SerialName("traffic_gb") val trafficGb: Double = 0.0,
    val minutes: Int = 0
)

@Serializable
data class MemberUsageStatDto(
    @SerialName("user_id") val userId: Int,
    @SerialName("phone_number") val phoneNumber: String,
    val name: String? = null,
    @SerialName("total_traffic_gb") val totalTrafficGb: Double = 0.0,
    @SerialName("total_minutes") val totalMinutes: Int = 0,
    val daily: List<DailyUsageEntryDto> = emptyList()
)

@Serializable
data class StatisticsResponse(
    @SerialName("group_id") val groupId: Int,
    @SerialName("period_id") val periodId: Int,
    @SerialName("period_start") val periodStart: String,
    @SerialName("period_end") val periodEnd: String,
    @SerialName("is_archived") val isArchived: Boolean = false,
    val members: List<MemberUsageStatDto> = emptyList()
)

@Serializable
data class MemberForecastDto(
    @SerialName("user_id") val userId: Int,
    @SerialName("phone_number") val phoneNumber: String,
    val name: String?,
    @SerialName("avg_daily_consumption") val avgDailyConsumption: Double,
    @SerialName("predicted_exhaustion_date") val predictedExhaustionDate: String,
    @SerialName("is_reliable") val isReliable: Boolean
)

@Serializable
data class ForecastResponse(
    @SerialName("group_id") val groupId: Int,
    @SerialName("resource_type") val resourceType: String, // "TRAFFIC" | "MINUTES"
    val remaining: Double,
    @SerialName("avg_daily_consumption") val avgDailyConsumption: Double,
    @SerialName("predicted_exhaustion_date") val predictedExhaustionDate: String,
    @SerialName("is_reliable") val isReliable: Boolean,
    @SerialName("period_end") val periodEnd: String,
    val members: List<MemberForecastDto>
)

@Serializable
data class AuditLogEntryDto(
    val id: Int,
    @SerialName("group_id") val groupId: Int,
    @SerialName("actor_user_id") val actorUserId: Int,
    @SerialName("action_type") val actionType: String,
    @SerialName("target_user_id") val targetUserId: Int? = null,
    val details: JsonObject? = null,
    @SerialName("created_at") val createdAt: String
)

@Serializable
data class PaginationInfoDto(
    val total: Int = 0,
    val limit: Int = 20,
    val offset: Int = 0
)

@Serializable
data class HistoryResponse(
    val items: List<AuditLogEntryDto> = emptyList(),
    val pagination: PaginationInfoDto? = null
)