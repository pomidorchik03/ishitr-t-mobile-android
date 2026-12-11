package com.example.ishitr_t_mobile_android.data.model

import androidx.compose.runtime.Immutable

/**
 * Тип события журнала аудита по контракту GET /groups/{group_id}/history.
 * В контракте встречаются и актуальные (MEMBER_ADDED, LIMIT_CHANGED, ...),
 * и устаревшие (ADD_MEMBER, CHANGE_LIMIT, ...) значения — поддерживаем оба набора.
 */
enum class AuditActionType(val apiValue: String) {
    MEMBER_ADDED("MEMBER_ADDED"),
    MEMBER_EXCLUDED("MEMBER_EXCLUDED"),
    MEMBER_LEFT("MEMBER_LEFT"),
    LIMIT_CHANGED("LIMIT_CHANGED"),
    OWNERSHIP_TRANSFERRED("OWNERSHIP_TRANSFERRED"),
    GROUP_CREATED("GROUP_CREATED"),
    GROUP_DISBANDED("GROUP_DISBANDED"),

    // Устаревшие значения из контракта (deprecated-набор action_type).
    ADD_MEMBER("ADD_MEMBER"),
    REMOVE_MEMBER("REMOVE_MEMBER"),
    CHANGE_LIMIT("CHANGE_LIMIT"),
    TRANSFER_OWNERSHIP("TRANSFER_OWNERSHIP"),
    DISBAND_GROUP("DISBAND_GROUP"),

    UNKNOWN("UNKNOWN");

    /** Приводит устаревшие значения к актуальному набору для UI-логики. */
    val canonical: AuditActionType
        get() = when (this) {
            ADD_MEMBER -> MEMBER_ADDED
            REMOVE_MEMBER -> MEMBER_EXCLUDED
            CHANGE_LIMIT -> LIMIT_CHANGED
            TRANSFER_OWNERSHIP -> OWNERSHIP_TRANSFERRED
            DISBAND_GROUP -> GROUP_DISBANDED
            else -> this
        }

    companion object {
        fun fromApi(value: String): AuditActionType =
            entries.find { it.apiValue.equals(value, ignoreCase = true) } ?: UNKNOWN
    }
}

@Immutable
data class AuditLogEntry(
    val id: Int,
    val groupId: Int,
    val actorUserId: Int,
    val actionType: AuditActionType,
    val targetUserId: Int?,
    val resourceType: ResourceType?,
    val oldLimit: Double?,
    val newLimit: Double?,
    val createdAt: String
)

@Immutable
data class HistoryPage(
    val items: List<AuditLogEntry>,
    val total: Int,
    val limit: Int,
    val offset: Int
) {
    val hasMore: Boolean
        get() = offset + items.size < total
}
