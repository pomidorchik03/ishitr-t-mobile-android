package com.example.ishitr_t_mobile_android.ui.addmember

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ishitr_t_mobile_android.data.model.InvitableUser
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.repository.GroupRepository
import com.example.ishitr_t_mobile_android.data.repository.invitationPhone
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class Candidate(val id: Int?, val phone: String, val name: String) {
    val key = invitationPhone(phone) ?: phone
}

internal data class AddMemberUiState(
    val groupName: String = "", val slots: Int = 0, val allowed: Boolean = false,
    val query: String = "", val contacts: List<Candidate> = emptyList(), val matches: List<Candidate> = emptyList(),
    val selected: List<Candidate> = emptyList(), val existing: Set<String> = emptySet(), val ids: Set<Int> = emptySet(),
    val searching: Boolean = false, val loadingContacts: Boolean = false, val sending: Boolean = false,
    val message: String? = null, val done: Boolean = false
) {
    val rows: List<Candidate> get() {
        val text = query.trim()
        val digits = text.filter(Char::isDigit)
        val known = (contacts + selected).filter { text.isEmpty() || it.name.contains(text, true) ||
            (digits.isNotEmpty() && it.key.contains(digits)) }
        val phone = invitationPhone(text)
        val manual = if (phone != null && !searching) listOf(Candidate(null, phone, "Добавить по номеру")) else emptyList()
        return (matches + known + manual).filter { it.id !in ids && it.key !in existing }.distinctBy { it.key }
    }
    val canSend get() = allowed && !sending && selected.size in 1..slots
}

internal class AddMemberViewModel(private val groupId: Int, private val groups: GroupRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(AddMemberUiState())
    val uiState = _uiState.asStateFlow()
    private val ownerId = groups.state.value.userId
    private fun ownedGroup() = groups.state.value.let { s -> s.group?.takeIf {
        s.userId == ownerId && s.role.isOwner && it.isActive && it.groupId == groupId
    } }
    private var search: Job? = null
    init {
        viewModelScope.launch {
            groups.state.collect {
                val group = ownedGroup()
                if (group == null) {
                    search?.cancel()
                    _uiState.value = AddMemberUiState(message = "Добавление недоступно")
                } else {
                    val phones = group.members.map { invitationPhone(it.phoneNumber) ?: it.phoneNumber }.toSet()
                    val ids = group.members.map { it.userId }.toSet()
                    _uiState.update { s -> s.copy(groupName = group.name, slots = (group.maxMembers - group.memberCount).coerceAtLeast(0),
                        allowed = true, existing = phones, ids = ids, selected = s.selected.filter { it.key !in phones && it.id !in ids }) }
                }
            }
        }
    }
    private fun List<InvitableUser>.candidates() = map { Candidate(it.userId, it.phoneNumber, it.name) }
    fun contacts() {
        if (ownedGroup() == null || uiState.value.loadingContacts) return
        _uiState.update { it.copy(loadingContacts = true) }
        viewModelScope.launch {
            val result = groups.getContacts()
            if (ownedGroup() != null) _uiState.update { s -> when (result) {
                is NetworkResult.Success -> s.copy(contacts = result.data.candidates(), loadingContacts = false)
                is NetworkResult.Error -> s.copy(message = result.error.userMessage, loadingContacts = false)
            } }
        }
    }
    fun query(value: String) {
        if (ownedGroup() == null || uiState.value.sending) return
        search?.cancel()
        val lookup = invitationPhone(value, partial = true) != null
        _uiState.update { it.copy(query = value, matches = emptyList(), searching = lookup, message = null) }
        if (lookup) search = viewModelScope.launch {
            delay(300)
            val result = groups.searchUsersByPhone(value)
            if (ownedGroup() != null && uiState.value.query == value) _uiState.update { s -> when (result) {
                is NetworkResult.Success -> s.copy(matches = result.data.candidates(), searching = false)
                is NetworkResult.Error -> s.copy(searching = false, message = result.error.userMessage)
            } }
        }
    }
    fun toggle(candidate: Candidate) {
        if (ownedGroup() == null) return
        _uiState.update { s -> when {
            s.sending || candidate.key in s.existing || candidate.id in s.ids -> s
            s.selected.any { it.key == candidate.key } -> s.copy(selected = s.selected.filterNot { it.key == candidate.key })
            s.selected.size >= s.slots -> s.copy(message = "Свободных мест: ${s.slots}")
            else -> s.copy(selected = s.selected + candidate, message = null)
        } }
    }
    fun submit() {
        val state = uiState.value
        if (ownedGroup() == null || !state.canSend) return
        _uiState.update { it.copy(sending = true, message = null) }
        viewModelScope.launch {
            var added = 0
            for (candidate in state.selected) {
                val group = ownedGroup() ?: return@launch
                if (group.members.any { it.userId == candidate.id || invitationPhone(it.phoneNumber) == candidate.key }) continue
                if (group.memberCount >= group.maxMembers) {
                    _uiState.update { it.copy(sending = false, message = "Добавлено: $added. Свободных мест больше нет.") }
                    return@launch
                }
                val result = candidate.id?.let { groups.addMemberByUserId(groupId, it) } ?: groups.addMemberByPhone(groupId, candidate.phone)
                when (result) {
                    is NetworkResult.Success -> {
                        added++
                        _uiState.update { s -> s.copy(selected = s.selected.filterNot { it.key == candidate.key }) }
                    }
                    is NetworkResult.Error -> {
                        _uiState.update { it.copy(sending = false, message = "Добавлено: $added. ${candidate.name}: ${result.error.userMessage}") }
                        return@launch
                    }
                }
            }
            _uiState.update { it.copy(sending = false, done = true) }
        }
    }
}