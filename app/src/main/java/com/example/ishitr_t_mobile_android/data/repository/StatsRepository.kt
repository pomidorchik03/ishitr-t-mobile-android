package com.example.ishitr_t_mobile_android.data.repository

import com.example.ishitr_t_mobile_android.data.model.AuditActionType
import com.example.ishitr_t_mobile_android.data.model.AuditLogEntry
import com.example.ishitr_t_mobile_android.data.model.BillingPeriod
import com.example.ishitr_t_mobile_android.data.model.DailyUsage
import com.example.ishitr_t_mobile_android.data.model.GroupForecast
import com.example.ishitr_t_mobile_android.data.model.GroupStatistics
import com.example.ishitr_t_mobile_android.data.model.HistoryPage
import com.example.ishitr_t_mobile_android.data.model.MemberForecast
import com.example.ishitr_t_mobile_android.data.model.MemberUsageStat
import com.example.ishitr_t_mobile_android.data.model.ResourceType
import com.example.ishitr_t_mobile_android.data.model.StatisticsBundle
import com.example.ishitr_t_mobile_android.data.network.NetworkError
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.network.api.StatsService
import com.example.ishitr_t_mobile_android.data.network.dto.AuditLogEntryDto
import com.example.ishitr_t_mobile_android.data.network.dto.DailyUsageEntryDto
import com.example.ishitr_t_mobile_android.data.network.dto.ForecastResponse
import com.example.ishitr_t_mobile_android.data.network.dto.HistoryResponse
import com.example.ishitr_t_mobile_android.data.network.dto.MemberForecastDto
import com.example.ishitr_t_mobile_android.data.network.dto.MemberUsageStatDto
import com.example.ishitr_t_mobile_android.data.network.dto.PeriodInfoDto
import com.example.ishitr_t_mobile_android.data.network.dto.StatisticsResponse
import com.example.ishitr_t_mobile_android.data.network.safeApiCall
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Размер страницы истории по умолчанию и максимум из контракта GET /history. */
private const val HISTORY_PAGE_SIZE = 20
private const val HISTORY_MAX_PAGE_SIZE = 50

class StatsRepository(
    private val statsService: StatsService
) {
    suspend fun getPeriods(groupId: Int): NetworkResult<List<BillingPeriod>> {
        return when (val result = safeApiCall { statsService.getPeriods(groupId) }) {
            is NetworkResult.Success -> NetworkResult.Success(
                result.data.periods.map { it.toDomain() }
            )
            is NetworkResult.Error -> result
        }
    }

    suspend fun getStatistics(
        groupId: Int,
        periodId: Int? = null,
        resourceType: ResourceType? = null
    ): NetworkResult<GroupStatistics> {
        return when (
            val result = safeApiCall {
                statsService.getStatistics(
                    groupId = groupId,
                    periodId = periodId,
                    resourceType = resourceType?.apiValue
                )
            }
        ) {
            is NetworkResult.Success -> NetworkResult.Success(result.data.toDomain())
            is NetworkResult.Error -> result
        }
    }

    suspend fun getForecast(
        groupId: Int,
        resourceType: ResourceType
    ): NetworkResult<GroupForecast> {
        return when (
            val result = safeApiCall {
                statsService.getForecast(
                    groupId = groupId,
                    resourceType = resourceType.apiValue
                ).also {
                    require(it.groupId == groupId && it.resourceType == resourceType.apiValue)
                    require(it.remaining.isFinite() && it.remaining >= 0.0)
                }
            }
        ) {
            is NetworkResult.Success -> NetworkResult.Success(result.data.toDomain())
            is NetworkResult.Error -> result
        }
    }

    suspend fun loadStatisticsBundle(
        groupId: Int,
        periodId: Int?,
        resourceType: ResourceType,
        includeForecast: Boolean = true
    ): NetworkResult<StatisticsBundle> = coroutineScope {
        val statsDeferred = async {
            getStatistics(
                groupId = groupId,
                periodId = periodId,
                resourceType = resourceType
            )
        }
        val forecastDeferred = if (includeForecast) {
            async { getForecast(groupId = groupId, resourceType = resourceType) }
        } else {
            null
        }

        val statsResult = statsDeferred.await()
        if (statsResult is NetworkResult.Error) {
            forecastDeferred?.cancel()
            return@coroutineScope statsResult
        }

        val forecastResult = forecastDeferred?.await()
        if (forecastResult is NetworkResult.Error && forecastResult.error is NetworkError.Unauthorized) {
            return@coroutineScope forecastResult
        }

        NetworkResult.Success(
            StatisticsBundle(
                statistics = (statsResult as NetworkResult.Success).data,
                forecast = (forecastResult as? NetworkResult.Success)?.data
            )
        )
    }

    /**
     * GET /groups/{group_id}/history — журнал аудита группы с пагинацией.
     * Сервер сам фильтрует события по роли: OWNER видит всю историю,
     * MEMBER — только события изменения собственных лимитов.
     */
    suspend fun getHistory(
        groupId: Int,
        limit: Int = HISTORY_PAGE_SIZE,
        offset: Int = 0
    ): NetworkResult<HistoryPage> {
        val safeLimit = limit.coerceIn(1, HISTORY_MAX_PAGE_SIZE)
        val safeOffset = offset.coerceAtLeast(0)
        return when (
            val result = safeApiCall {
                statsService.getHistory(
                    groupId = groupId,
                    limit = safeLimit,
                    offset = safeOffset
                )
            }
        ) {
            is NetworkResult.Success -> NetworkResult.Success(
                result.data.toDomain(requestedOffset = safeOffset)
            )
            is NetworkResult.Error -> result
        }
    }
}

private fun PeriodInfoDto.toDomain(): BillingPeriod = BillingPeriod(
    periodId = periodId,
    periodStart = periodStart,
    periodEnd = periodEnd,
    isActive = status.equals("ACTIVE", ignoreCase = true),
    isCurrent = isCurrent,
    packageId = packageId,
    packageName = packageName,
    totalTrafficGb = totalTrafficGb,
    totalMinutes = totalMinutes
)

private fun StatisticsResponse.toDomain(): GroupStatistics = GroupStatistics(
    groupId = groupId,
    periodId = periodId,
    periodStart = periodStart,
    periodEnd = periodEnd,
    isArchived = isArchived,
    members = members.map { it.toDomain() }
)

private fun MemberUsageStatDto.toDomain(): MemberUsageStat = MemberUsageStat(
    userId = userId,
    phoneNumber = phoneNumber,
    name = name?.takeIf { it.isNotBlank() } ?: phoneNumber,
    totalTrafficGb = totalTrafficGb,
    totalMinutes = totalMinutes,
    daily = daily.map { it.toDomain() }
)

private fun DailyUsageEntryDto.toDomain(): DailyUsage = DailyUsage(
    date = date,
    trafficGb = trafficGb,
    minutes = minutes
)

private fun ForecastResponse.toDomain(): GroupForecast = GroupForecast(
    groupId = groupId,
    resourceType = ResourceType.fromApi(resourceType),
    remaining = remaining,
    avgDailyConsumption = avgDailyConsumption,
    predictedExhaustionDate = predictedExhaustionDate.orEmpty(),
    isReliable = isReliable,
    periodEnd = periodEnd,
    members = members.map { it.toDomain() }
)

private fun MemberForecastDto.toDomain(): MemberForecast = MemberForecast(
    userId = userId,
    phoneNumber = phoneNumber,
    name = name?.takeIf { it.isNotBlank() } ?: phoneNumber,
    avgDailyConsumption = avgDailyConsumption,
    predictedExhaustionDate = predictedExhaustionDate.orEmpty(),
    isReliable = isReliable
)

private fun HistoryResponse.toDomain(requestedOffset: Int): HistoryPage {
    val mappedItems = items.map { it.toDomain() }
    val pageInfo = pagination
    return HistoryPage(
        items = mappedItems,
        total = pageInfo?.total ?: (requestedOffset + mappedItems.size),
        limit = pageInfo?.limit ?: mappedItems.size,
        offset = pageInfo?.offset ?: requestedOffset
    )
}

private fun AuditLogEntryDto.toDomain(): AuditLogEntry = AuditLogEntry(
    id = id,
    groupId = groupId,
    actorUserId = actorUserId,
    actionType = AuditActionType.fromApi(actionType),
    targetUserId = targetUserId,
    resourceType = details.stringField(DETAIL_RESOURCE_TYPE)?.let { ResourceType.fromApi(it) },
    oldLimit = details.doubleField(DETAIL_OLD_LIMIT),
    newLimit = details.doubleField(DETAIL_NEW_LIMIT),
    createdAt = createdAt
)

/** details — свободная JSON-структура из контракта: читаем только известные ключи. */
private fun JsonObject?.stringField(key: String): String? =
    (this?.get(key) as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }

private fun JsonObject?.doubleField(key: String): Double? =
    (this?.get(key) as? JsonPrimitive)?.content?.toDoubleOrNull()

private const val DETAIL_RESOURCE_TYPE = "resource_type"
private const val DETAIL_OLD_LIMIT = "old_limit"
private const val DETAIL_NEW_LIMIT = "new_limit"