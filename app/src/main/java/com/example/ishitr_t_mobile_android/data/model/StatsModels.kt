package com.example.ishitr_t_mobile_android.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class BillingPeriod(
    val periodId: Int,
    val periodStart: String,
    val periodEnd: String,
    val isActive: Boolean,
    val isCurrent: Boolean,
    val packageId: Int,
    val packageName: String,
    val totalTrafficGb: Double,
    val totalMinutes: Int
)

@Immutable
data class DailyUsage(
    val date: String,
    val trafficGb: Double,
    val minutes: Int
)

@Immutable
data class MemberUsageStat(
    val userId: Int,
    val phoneNumber: String,
    val name: String,
    val totalTrafficGb: Double,
    val totalMinutes: Int,
    val daily: List<DailyUsage>
)

@Immutable
data class GroupStatistics(
    val groupId: Int,
    val periodId: Int,
    val periodStart: String,
    val periodEnd: String,
    val isArchived: Boolean,
    val members: List<MemberUsageStat>
)

@Immutable
data class MemberForecast(
    val userId: Int,
    val phoneNumber: String,
    val name: String,
    val avgDailyConsumption: Double,
    val predictedExhaustionDate: String,
    val isReliable: Boolean
)

@Immutable
data class GroupForecast(
    val groupId: Int,
    val resourceType: ResourceType,
    val remaining: Double,
    val avgDailyConsumption: Double,
    val predictedExhaustionDate: String,
    val isReliable: Boolean,
    val periodEnd: String,
    val members: List<MemberForecast>
)

@Immutable
data class StatisticsBundle(
    val statistics: GroupStatistics,
    val forecast: GroupForecast?
)