package com.example.ishitr_t_mobile_android.ui.family

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import com.example.ishitr_t_mobile_android.ui.main.MemberAvatarColor
import com.example.ishitr_t_mobile_android.ui.main.MetricAccentType
import com.example.ishitr_t_mobile_android.ui.theme.IshitrtmobileandroidTheme
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import org.junit.Rule
import org.junit.Test

class FamilyVisibilityTest {
    @get:Rule val compose = createComposeRule()

    private fun show(role: UserRole, dialog: AddMemberDialogState? = null) {
        val owner = FamilyMemberUiModel(
            userId = 1, initials = "А", name = "Анна", avatarColor = MemberAvatarColor.RED,
            phoneNumber = "+79001112233", role = FamilyMemberRole.OWNER, limitText = "Трафик: 15 ГБ",
            usageText = "Использовано: 7 ГБ", usageAccent = MetricAccentType.SECONDARY_MINT,
            isCurrentUser = role.isOwner
        )
        val member = owner.copy(userId = 2, name = "Иван", role = FamilyMemberRole.MEMBER,
            limitText = "Минуты: 125 мин", usageText = "Использовано: 9 мин", isCurrentUser = !role.isOwner)
        compose.setContent {
            IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
                FamilyGroupScreenContent(
                    state = FamilyGroupUiState(groupId = 7, userRole = role, isLoading = false,
                        members = listOf(owner, member), addMemberDialog = dialog),
                    onEvent = {}
                )
            }
        }
    }

    @Test fun memberSeesOwnLimitsAndRosterOnly() {
        show(UserRole.CLIENT)
        compose.onNodeWithText("Анна").assertExists()
        compose.onNodeWithText("Минуты: 125 мин", substring = true).assertExists()
        compose.onNodeWithText("15 ГБ", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Использовано: 7 ГБ").assertDoesNotExist()
        compose.onNodeWithContentDescription("Изменить лимит").assertDoesNotExist()
    }

    @Test fun ownerCanEditAndSeesBothLimits() {
        show(UserRole.OWNER)
        compose.onNodeWithText("Трафик: 15 ГБ").assertExists()
        compose.onNodeWithText("Минуты: 125 мин").assertExists()
        compose.onNodeWithContentDescription("Изменить лимит").assertExists()
    }

    @Test fun phoneEntryIsAvailableBeforeContactsPermission() {
        show(UserRole.OWNER, AddMemberDialogState())
        compose.onNodeWithText("Показать доступных из контактов").assertIsEnabled()
        compose.onNodeWithText("Телефон (+7900...)").performTextInput("+79001112233")
    }
}