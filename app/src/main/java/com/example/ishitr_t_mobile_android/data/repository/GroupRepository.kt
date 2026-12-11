package com.example.ishitr_t_mobile_android.data.repository

import com.example.ishitr_t_mobile_android.data.model.GroupDetail
import com.example.ishitr_t_mobile_android.data.model.GroupUsage
import com.example.ishitr_t_mobile_android.data.model.GroupMember
import com.example.ishitr_t_mobile_android.data.model.InvitableUser
import com.example.ishitr_t_mobile_android.data.model.LimitChange
import com.example.ishitr_t_mobile_android.data.model.LimitStatus
import com.example.ishitr_t_mobile_android.data.model.OwnershipTransfer
import com.example.ishitr_t_mobile_android.data.model.OwnershipTransferStatus
import com.example.ishitr_t_mobile_android.data.model.ResourceLimit
import com.example.ishitr_t_mobile_android.data.model.ResourceType
import com.example.ishitr_t_mobile_android.data.model.TariffPackage
import com.example.ishitr_t_mobile_android.data.network.NetworkError
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.network.api.GroupService
import com.example.ishitr_t_mobile_android.data.network.dto.AddMemberRequest
import com.example.ishitr_t_mobile_android.data.network.dto.BatchUpdateLimitsRequest
import com.example.ishitr_t_mobile_android.data.network.dto.ContactDto
import com.example.ishitr_t_mobile_android.data.network.dto.CreateGroupRequest
import com.example.ishitr_t_mobile_android.data.network.dto.ErrorCodes
import com.example.ishitr_t_mobile_android.data.network.dto.GroupDetailResponse
import com.example.ishitr_t_mobile_android.data.network.dto.GroupMemberDetailDto
import com.example.ishitr_t_mobile_android.data.network.dto.LimitUpdateItemDto
import com.example.ishitr_t_mobile_android.data.network.dto.OwnershipTransferInfoDto
import com.example.ishitr_t_mobile_android.data.network.dto.PackageInfoDto
import com.example.ishitr_t_mobile_android.data.network.dto.SetLimitRequest
import com.example.ishitr_t_mobile_android.data.network.dto.TransferOwnershipRequest
import com.example.ishitr_t_mobile_android.data.network.dto.UserLimitDetailDto
import com.example.ishitr_t_mobile_android.data.network.dto.UserSearchResultDto
import com.example.ishitr_t_mobile_android.data.network.dto.errorMessageFor
import com.example.ishitr_t_mobile_android.data.network.safeApiCall
import com.example.ishitr_t_mobile_android.data.network.safeApiCallNoContent
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Согласованный снимок для экранов, которым кроме группы нужны аккаунт и статус загрузки. */
data class CurrentGroupState(
    val userId: Int? = null,
    val group: GroupDetail? = null,
    val isLoading: Boolean = false,
    val error: NetworkError? = null,
    // Одинаковый ответ /groups/me не означает, что баланс пакета не изменился.
    val snapshotId: Long = 0L
) {
    val role: UserRole get() = group?.roleForUser(userId) ?: UserRole.CLIENT
}

class GroupRepository(
    private val groupService: GroupService,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val readPhones: suspend () -> Set<String> = { emptySet() }
) {
    private val lock = Any()
    private var snapshotId = 0L
    private var session: Session? = null
    private val _group = MutableStateFlow<GroupDetail?>(null)
    val group: StateFlow<GroupDetail?> = _group.asStateFlow()
    private val _state = MutableStateFlow(CurrentGroupState())
    val state: StateFlow<CurrentGroupState> = _state.asStateFlow()

    private class Session(val userId: Int, val scope: CoroutineScope) {
        var inFlight: Deferred<NetworkResult<GroupDetail?>>? = null
        var revision = 0L
        var needsReload = false
    }

    fun startSession(userId: Int) {
        val (request, previous) = synchronized(lock) {
            // Сам факт открытия сессии отмечает первичную загрузку, даже если ответ — 404.
            if (session?.userId == userId) return
            val next = Session(userId, CoroutineScope(SupervisorJob() + dispatcher))
            val previous = session
            session = next
            publish(CurrentGroupState(userId = userId, isLoading = true))
            refreshLocked(next) to previous
        }
        previous?.scope?.cancel()
        request.start()
    }

    fun clearSession() {
        val previous = synchronized(lock) {
            val owner = session
            session = null
            publish(CurrentGroupState())
            owner
        }
        previous?.scope?.cancel()
    }

    suspend fun refresh(): NetworkResult<GroupDetail?> = synchronized(lock) {
        refreshLocked(requireSession())
    }.await()

    // Сам запрос принадлежит сессии, а не первому экрану, который ждёт его результат.
    private fun refreshLocked(owner: Session): Deferred<NetworkResult<GroupDetail?>> {
        owner.inFlight?.let { return it }
        val request = owner.scope.async(start = CoroutineStart.LAZY) { fetchForSession(owner) }
        owner.inFlight = request
        publish(_state.value.copy(isLoading = true, error = null))
        return request
    }

    private suspend fun fetchForSession(owner: Session): NetworkResult<GroupDetail?> {
        try {
            while (true) {
                val revision = synchronized(lock) {
                    checkSession(owner)
                    owner.revision
                }
                val result = fetchCurrentGroup(owner.userId)
                synchronized(lock) {
                    checkSession(owner)
                    if (revision == owner.revision) {
                        owner.needsReload = false
                        owner.inFlight = null
                        when (result) {
                            is NetworkResult.Success -> publish(CurrentGroupState(owner.userId, result.data, snapshotId = ++snapshotId))
                            is NetworkResult.Error -> publish(_state.value.copy(isLoading = false, error = result.error))
                        }
                        return result
                    }
                    // GET, начатый до записи, не может перезаписать её результат. Если ответ
                    // записи неполный, читаем ещё раз, уже после записи, в том же общем запросе.
                    if (!owner.needsReload) {
                        owner.inFlight = null
                        return NetworkResult.Success(_group.value)
                    }
                }
            }
        } catch (e: Exception) {
            synchronized(lock) {
                if (session === owner) {
                    owner.inFlight = null
                    publish(_state.value.copy(isLoading = false))
                }
            }
            throw e
        }
    }

    private fun requireSession(): Session = synchronized(lock) {
        session ?: throw CancellationException("No active group session")
    }

    private fun checkSession(owner: Session) {
        if (session !== owner) throw CancellationException("Group session changed")
    }

    // Все записи в оба потока происходят под lock; UI наблюдает атомарный снимок state.
    private fun publish(value: CurrentGroupState) {
        _group.value = value.group
        _state.value = value
    }

    private suspend fun <T> mutate(
        call: suspend () -> NetworkResult<T>,
        onSuccess: suspend (Session, T) -> Unit
    ): NetworkResult<T> {
        val owner = requireSession()
        val result = call()
        synchronized(lock) { checkSession(owner) }
        if (result is NetworkResult.Success) onSuccess(owner, result.data)
        return result
    }

    private fun replaceGroup(owner: Session, group: GroupDetail?) = synchronized(lock) {
        checkSession(owner)
        owner.revision++
        owner.needsReload = false
        publish(CurrentGroupState(owner.userId, group, snapshotId = ++snapshotId))
    }

    private suspend fun reloadAfterMutation(owner: Session): NetworkResult<GroupDetail?> = synchronized(lock) {
        checkSession(owner)
        owner.revision++
        owner.needsReload = true
        refreshLocked(owner)
    }.await()

    private suspend fun fetchCurrentGroup(userId: Int): NetworkResult<GroupDetail?> {
        return when (val result = safeApiCall { groupService.getMyGroup() }) {
            is NetworkResult.Success -> {
                val group = result.data
                val detail = group.toDomain()
                if (group.ownerId == userId) return NetworkResult.Success(detail)
                val limits = safeApiCall { groupService.getGroupLimits(group.groupId) }
                if (limits is NetworkResult.Error && limits.error is NetworkError.Unauthorized) return limits
                val own = (limits as? NetworkResult.Success)?.data
                    ?.takeIf { it.groupId == group.groupId }?.members?.singleOrNull { it.userId == userId }
                // Даже при недоступном /limits оставляем из /me только данные самого участника.
                val members = detail.members.map { member ->
                    member.copy(limits = if (member.userId == userId) own?.limits?.map { it.toDomain() } ?: member.limits else emptyList())
                }
                NetworkResult.Success(detail.copy(
                    members = members,
                    reportedGroupUsage = GroupUsage(detail.totalTrafficUsedGb, detail.totalMinutesUsed)
                ))
            }
            is NetworkResult.Error -> {
                val err = result.error
                if (err is NetworkError.ClientError &&
                    (err.code == 404 || err.errorCode == ErrorCodes.GROUP_NOT_FOUND)
                ) {
                    NetworkResult.Success(null)
                } else {
                    result
                }
            }
        }
    }

    suspend fun createGroup(
        name: String?,
        memberIds: List<Int>
    ): NetworkResult<GroupDetail> {
        return mutate(
            call = {
                safeApiCall {
                    groupService.createGroup(
                        CreateGroupRequest(
                            name = name?.trim()?.takeIf { it.isNotEmpty() },
                            memberIds = memberIds.distinct()
                        )
                    ).toDomain()
                }
            },
            onSuccess = ::replaceGroup
        )
    }

    suspend fun getContacts(): NetworkResult<List<InvitableUser>> {
        val owner = requireSession()
        val result = safeApiCall {
            val phones = readPhones()
            if (phones.isEmpty()) return@safeApiCall emptyList<InvitableUser>()
            synchronized(lock) { checkSession(owner) }
            groupService.getContacts().contacts.asSequence()
                .filter { it.userId != owner.userId && invitationPhone(it.phoneNumber) in phones }
                .distinctBy { it.userId }
                .map { it.toDomain() }.toList()
        }
        synchronized(lock) { checkSession(owner) }
        return result
    }

    suspend fun addMemberByUserId(
        groupId: Int,
        userId: Int
    ): NetworkResult<GroupDetail> = addMember(groupId, AddMemberRequest(userId = userId))

    suspend fun addMemberByPhone(
        groupId: Int,
        rawPhone: String
    ): NetworkResult<GroupDetail> = addMember(groupId, AddMemberRequest(phoneNumber = normalizePhoneToE164(rawPhone)))

    private suspend fun addMember(groupId: Int, request: AddMemberRequest): NetworkResult<GroupDetail> = mutate(
        call = { safeApiCall { groupService.addMember(groupId, request).toDomain() } },
        onSuccess = ::replaceGroup
    )

    suspend fun updateMemberLimits(
        groupId: Int,
        userId: Int,
        trafficLimitGb: Double?,
        minutesLimit: Int?
    ): NetworkResult<Map<ResourceType, LimitChange>> {
        val owner = requireSession()
        val requests = buildList {
            if (trafficLimitGb != null) {
                add(
                    SetLimitRequest(
                        resourceType = ResourceType.TRAFFIC.apiValue,
                        limitValue = trafficLimitGb
                    )
                )
            }
            if (minutesLimit != null) {
                add(
                    SetLimitRequest(
                        resourceType = ResourceType.MINUTES.apiValue,
                        limitValue = minutesLimit.toDouble()
                    )
                )
            }
        }
        if (requests.isEmpty()) return NetworkResult.Success(emptyMap())

        val batchResult = safeApiCall {
            groupService.batchUpdateLimits(
                groupId = groupId,
                request = BatchUpdateLimitsRequest(
                    updates = listOf(LimitUpdateItemDto(userId = userId, limits = requests))
                )
            )
        }
        synchronized(lock) { checkSession(owner) }
        if (batchResult is NetworkResult.Error) return batchResult

        val batch = (batchResult as NetworkResult.Success).data
        val confirmed = mutableMapOf<ResourceType, ResourceLimit>()
        val changes = requests.associate { request ->
            val type = ResourceType.fromApi(request.resourceType)
            val item = batch.results.singleOrNull {
                batch.groupId == groupId && it.userId == userId && it.resourceType == type.apiValue
            }
            val change = when (item?.status) {
                "APPLIED" -> {
                    item.limit?.takeIf { it.resourceType == type.apiValue }?.let { confirmed[type] = it.toDomain() }
                    LimitChange.Applied
                }
                "REJECTED" -> LimitChange.Rejected(item.errorCode, errorMessageFor(item.errorCode))
                else -> LimitChange.Unconfirmed
            }
            type to change
        }
        if (changes.values.any { it !is LimitChange.Rejected }) {
            // Сохраняем подтверждённые значения и при сбое следующего GET.
            synchronized(lock) {
                checkSession(owner)
                val current = group.value
                if (confirmed.isNotEmpty() && current?.groupId == groupId && current.ownerId == owner.userId) {
                    replaceGroup(owner, current.copy(members = current.members.map { member ->
                        if (member.userId != userId) member else member.copy(
                            limits = member.limits.filterNot { it.resourceType in confirmed } + confirmed.values
                        )
                    }))
                }
            }
            reloadAfterMutation(owner)
        }
        return NetworkResult.Success(changes)
    }

    suspend fun excludeMember(groupId: Int, userId: Int): NetworkResult<Unit> = mutate(
        call = { safeApiCallNoContent { groupService.excludeMember(groupId, userId) } },
        onSuccess = { owner, _ -> reloadAfterMutation(owner) }
    )

    suspend fun leaveGroup(groupId: Int): NetworkResult<Unit> = mutate(
        call = { safeApiCallNoContent { groupService.leaveGroup(groupId) } },
        onSuccess = { owner, _ -> replaceGroup(owner, null) }
    )

    suspend fun disbandGroup(groupId: Int): NetworkResult<Unit> = mutate(
        call = { safeApiCallNoContent { groupService.disbandGroup(groupId) } },
        onSuccess = { owner, _ -> replaceGroup(owner, null) }
    )

    suspend fun initiateOwnershipTransfer(
        groupId: Int,
        newOwnerId: Int
    ): NetworkResult<OwnershipTransfer> = mutate(
        call = {
            safeApiCall {
                groupService.initiateOwnershipTransfer(
                    groupId = groupId,
                    request = TransferOwnershipRequest(newOwnerId = newOwnerId)
                ).transfer.toDomain()
            }
        },
        onSuccess = { owner, _ -> reloadAfterMutation(owner) }
    )

    suspend fun acceptOwnershipTransfer(
        groupId: Int,
        transferId: Int
    ): NetworkResult<OwnershipTransfer> = mutate(
        call = {
            safeApiCall {
                groupService.acceptOwnershipTransfer(groupId, transferId).transfer.toDomain()
            }
        },
        onSuccess = { owner, _ -> reloadAfterMutation(owner) }
    )

    suspend fun declineOwnershipTransfer(groupId: Int, transferId: Int): NetworkResult<Unit> = mutate(
        call = { safeApiCallNoContent { groupService.declineOwnershipTransfer(groupId, transferId) } },
        onSuccess = { owner, _ -> reloadAfterMutation(owner) }
    )

    suspend fun cancelOwnershipTransfer(groupId: Int, transferId: Int): NetworkResult<Unit> = mutate(
        call = { safeApiCallNoContent { groupService.cancelOwnershipTransfer(groupId, transferId) } },
        onSuccess = { owner, _ -> reloadAfterMutation(owner) }
    )

    private fun normalizePhoneToE164(raw: String): String {
        val digits = raw.filter(Char::isDigit)
        return when {
            digits.length == 11 && digits.startsWith("8") -> "+7${digits.drop(1)}"
            digits.length == 11 && digits.startsWith("7") -> "+$digits"
            digits.length == 10 -> "+7$digits"
            raw.trim().startsWith("+") -> "+$digits"
            else -> raw.trim()
        }
    }

    suspend fun searchUsersByPhone(rawPhone: String): NetworkResult<List<InvitableUser>> {
        val normalized = invitationPhone(rawPhone, partial = true) ?: return NetworkResult.Success(emptyList())
        return when (val result = safeApiCall { groupService.searchUsers(normalized) }) {
            is NetworkResult.Success -> NetworkResult.Success(
                result.data.results.map { it.toDomain() }
            )
            is NetworkResult.Error -> result
        }
    }
}

private fun GroupDetailResponse.toDomain(): GroupDetail = GroupDetail(
    groupId = groupId,
    name = name?.takeIf { it.isNotBlank() } ?: "Семейная группа",
    ownerId = ownerId,
    isActive = status.equals("ACTIVE", ignoreCase = true),
    createdAt = createdAt,
    memberCount = memberCount,
    transferPending = transferPending?.toDomain(),
    members = members.map { it.toDomain() },
    tariffPackage = tariffPackage?.toDomain()
)

private fun GroupMemberDetailDto.toDomain(): GroupMember = GroupMember(
    userId = userId,
    phoneNumber = phoneNumber,
    name = name?.takeIf { it.isNotBlank() } ?: phoneNumber,
    role = if (role.equals("OWNER", ignoreCase = true)) UserRole.OWNER else UserRole.CLIENT,
    isActive = status.equals("ACTIVE", ignoreCase = true),
    joinedAt = joinedAt,
    limits = limits.map { it.toDomain() }
)

private fun UserLimitDetailDto.toDomain(): ResourceLimit = ResourceLimit(
    resourceType = ResourceType.fromApi(resourceType),
    limitValue = limitValue,
    usedValue = usedValue,
    status = LimitStatus.fromApi(status)
)

private fun PackageInfoDto.toDomain(): TariffPackage = TariffPackage(
    packageId = packageId,
    name = name,
    totalTrafficGb = totalTrafficGb,
    totalMinutes = totalMinutes,
    periodStart = periodStart,
    periodEnd = periodEnd
)

private fun OwnershipTransferInfoDto.toDomain(): OwnershipTransfer = OwnershipTransfer(
    transferId = transferId,
    groupId = groupId,
    fromUserId = fromUserId,
    toUserId = toUserId,
    status = OwnershipTransferStatus.fromApi(status),
    createdAt = createdAt,
    expiresAt = expiresAt,
    respondedAt = respondedAt
)

private fun ContactDto.toDomain(): InvitableUser = InvitableUser(
    userId = userId,
    phoneNumber = phoneNumber,
    name = name?.takeIf { it.isNotBlank() } ?: phoneNumber
)

private fun UserSearchResultDto.toDomain(): InvitableUser = InvitableUser(
    userId = userId,
    phoneNumber = phoneNumber,
    name = name?.takeIf { it.isNotBlank() } ?: phoneNumber
)