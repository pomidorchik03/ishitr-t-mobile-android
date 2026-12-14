package com.example.ishitr_t_mobile_android.ui.addmember

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ishitr_t_mobile_android.ui.common.InvitationContactsButton
import com.example.ishitr_t_mobile_android.ui.common.displayPhone
import com.example.ishitr_t_mobile_android.ui.common.memberInitials
import com.example.ishitr_t_mobile_android.ui.theme.AppTheme
import com.example.ishitr_t_mobile_android.ui.theme.TMobileMemberAvatar
import com.example.ishitr_t_mobile_android.ui.theme.TMobileMemberPage
import com.example.ishitr_t_mobile_android.ui.theme.TMobileSectionTitle
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
internal fun AddMemberScreen(groupId: Int, onBack: () -> Unit, modifier: Modifier = Modifier,
    model: AddMemberViewModel = koinViewModel { parametersOf(groupId) }) {
    val state by model.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var permitted by remember { mutableStateOf(context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) }
    LaunchedEffect(permitted, state.allowed) { if (permitted && state.allowed) model.contacts() }
    LaunchedEffect(state.done) { if (state.done) onBack() }
    BackHandler(state.sending) { }
    AddMemberContent(state, onBack = { if (!state.sending) onBack() }, model::query, model::toggle, model::submit, modifier) {
        if (!permitted) InvitationContactsButton(onGranted = { permitted = true })
    }
}

@Composable
internal fun AddMemberContent(state: AddMemberUiState, onBack: () -> Unit, onQuery: (String) -> Unit,
    onToggle: (Candidate) -> Unit, onSubmit: () -> Unit, modifier: Modifier = Modifier, permission: @Composable () -> Unit = {}) {
    val colors = AppTheme.colorScheme
    val avatar = AppTheme.extendedColors
    val rows = state.rows
    TMobileMemberPage("ДОБАВЛЕНИЕ УЧАСТНИКА", if (state.sending) "ДОБАВЛЕНИЕ…" else "ДОБАВИТЬ В ГРУППУ (${state.selected.size})",
        state.canSend, onBack, onSubmit, modifier) { area ->
        LazyColumn(area, contentPadding = PaddingValues(vertical = 8.dp)) {
            item {
                TextField(state.query, onQuery, Modifier.fillMaxWidth(), enabled = state.allowed && !state.sending,
                    singleLine = true, shape = RoundedCornerShape(14.dp),
                    placeholder = { Text("Поиск по имени или телефону", style = AppTheme.typography.memberSubtitle) },
                    leadingIcon = { Icon(Icons.Default.Search, null) }, colors = TextFieldDefaults.colors(
                        focusedContainerColor = colors.surface, unfocusedContainerColor = colors.surface,
                        focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent, unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent))
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    TMobileSectionTitle("ДОСТУПНЫЕ ПОЛЬЗОВАТЕЛИ")
                    TMobileSectionTitle("ВЫБРАНО: ${state.selected.size}", color = colors.primary)
                }
                if (state.allowed && state.query.isBlank()) permission()
                if (state.searching || state.loadingContacts) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            itemsIndexed(rows, key = { _, c -> c.key }) { index, c ->
                val checked = state.selected.any { it.key == c.key }
                val top = if (index == 0) 16.dp else 0.dp
                val bottom = if (index == rows.lastIndex) 16.dp else 0.dp
                Column(Modifier.clip(RoundedCornerShape(top, top, bottom, bottom)).background(colors.surface)) {
                    Row(Modifier.fillMaxWidth().toggleable(checked, enabled = !state.sending && state.allowed && (checked || state.selected.size < state.slots),
                        role = Role.Checkbox, onValueChange = { onToggle(c) }).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        val palette = listOf(avatar.memberRed, avatar.memberGreen, avatar.memberPurple, avatar.memberOrange)
                        TMobileMemberAvatar(memberInitials(c.name), palette[Math.floorMod(c.key.hashCode(), palette.size)], 40.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(c.name, style = AppTheme.typography.memberName, color = colors.onSurface)
                            Text(displayPhone(c.phone), style = AppTheme.typography.memberSubtitle, color = colors.onSurfaceVariant)
                        }
                        Box(Modifier.size(34.dp).background(if (checked) colors.primary else colors.outline, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(if (checked) Icons.Default.Check else Icons.Default.Add, null, tint = if (checked) colors.onPrimary else colors.onSurface)
                        }
                    }
                    if (index < rows.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 10.dp), color = colors.outline)
                }
            }
            item {
                if (rows.isEmpty() && !state.searching && !state.loadingContacts && state.allowed) Text(
                    if (state.query.isBlank()) "Введите номер или выберите из контактов" else "Пользователи не найдены", color = colors.onSurfaceVariant)
                Text(if (state.slots == 0 && state.allowed) "В группе нет свободных мест" else
                    "Выбранные пользователи будут добавлены в группу «${state.groupName}».",
                    Modifier.padding(vertical = 14.dp), color = colors.onSurfaceVariant, style = AppTheme.typography.memberSubtitle)
                state.message?.let { Text(it, color = colors.error) }
            }
        }
    }
}