package com.example.ishitr_t_mobile_android.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.cos
import kotlin.math.sin

enum class UserRole(val title: String) {
    OWNER(title = "Владелец"),
    CLIENT(title = "Участник");

    val isOwner: Boolean
        get() = this == OWNER
}

data class StackedBarSegment(
    val color: Color,
    val fraction: Float
)

data class PeriodStackedBarItem(
    val id: String,
    val label: String,
    val totalRatio: Float,
    val segments: List<StackedBarSegment>
)

@Composable
fun TMobileRoleSwitcherBar(
    currentRole: UserRole,
    onRoleSelected: (UserRole) -> Unit,
    modifier: Modifier = Modifier
) {
    val roles = UserRole.entries
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = AppTheme.dimensions.screenPaddingHorizontal,
                vertical = 6.dp
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "РЕЖИМ ПРОСМОТРА (РОЛЬ):",
            style = AppTheme.typography.cardOverline,
            color = AppTheme.colorScheme.onSurfaceVariant
        )
        TMobileSegmentedPillToggle(
            options = roles.map { it.title },
            selectedIndex = roles.indexOf(currentRole),
            onOptionSelected = { index -> onRoleSelected(roles[index]) },
            height = 32.dp,
            useEqualWeight = false
        )
    }
}

/**
 * 1. Универсальный TMobileTopBar с поддержкой аватарок и кнопки действия (для главного экрана).
 */
@Composable
fun TMobileTopBar(
    title: String,
    avatarLetter: String,
    onProfileClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = AppTheme.colorScheme.surface,
    accentColor: Color = AppTheme.colorScheme.primary,
    titleColor: Color = AppTheme.colorScheme.onBackground,
    actionIcon: ImageVector = Icons.Default.Notifications
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(AppTheme.dimensions.topBarHeight)
            .padding(horizontal = AppTheme.dimensions.screenPaddingHorizontal),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(AppTheme.dimensions.topBarActionSize)
                .clip(AppTheme.shapes.pillShape)
                .background(containerColor)
                .clickable(onClick = onProfileClick),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = avatarLetter,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
        }

        Text(
            text = title,
            style = AppTheme.typography.topBarTitle,
            color = titleColor
        )

        Box(
            modifier = Modifier
                .size(AppTheme.dimensions.topBarActionSize)
                .clip(AppTheme.shapes.pillShape)
                .background(containerColor)
                .clickable(onClick = onNotificationsClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = actionIcon,
                contentDescription = "Обновить данные",
                tint = accentColor,
                modifier = Modifier.size(AppTheme.dimensions.topBarIconSize)
            )
        }
    }
}

/**
 * 1b. Навигационный TopBar со стрелкой «Назад» слева и центрированным заголовком.
 */
@Composable
fun TMobileBackTopBar(
    title: String = "",
    modifier: Modifier = Modifier,
    titleColor: Color = AppTheme.colorScheme.onBackground,
    iconColor: Color = AppTheme.colorScheme.onSurfaceVariant,
    onBackClick: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(AppTheme.dimensions.topBarHeight)
            .padding(horizontal = AppTheme.dimensions.screenPaddingHorizontal)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .align(Alignment.CenterStart)
                .clip(AppTheme.shapes.pillShape)
                .clickable(onClick = onBackClick),
            contentAlignment = Alignment.CenterStart
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Назад",
                tint = iconColor,
                modifier = Modifier.size(22.dp)
            )
        }

        if (title.isNotEmpty()) {
            Text(
                text = title,
                style = AppTheme.typography.topBarTitle,
                color = titleColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

/**
 * 2. Базовая карточка приложения (RoundedCornerShape 20.dp, внутренний отступ 16.dp).
 */
@Composable
fun TMobileSurfaceCard(
    modifier: Modifier = Modifier,
    containerColor: Color = AppTheme.colorScheme.surface,
    innerPadding: Dp = AppTheme.dimensions.cardInnerPadding,
    border: BorderStroke? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardModifier = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .clip(AppTheme.shapes.cardShape)
            .clickable(onClick = onClick)
    } else {
        modifier.fillMaxWidth()
    }

    Card(
        modifier = cardModifier,
        shape = AppTheme.shapes.cardShape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = border
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(innerPadding),
            content = content
        )
    }
}

/**
 * 3. Акцентная кнопка-таблетка (Primary Pill Button, высота 52.dp или компактная 36.dp).
 */
@Composable
fun TMobilePrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = AppTheme.colorScheme.primary,
    contentColor: Color = AppTheme.colorScheme.onPrimary,
    shape: androidx.compose.ui.graphics.Shape = AppTheme.shapes.pillShape,
    isCompact: Boolean = false,
    onClick: () -> Unit
) {
    val buttonHeight = if (isCompact) {
        AppTheme.dimensions.smallButtonHeight
    } else {
        AppTheme.dimensions.primaryButtonHeight
    }

    val textStyle = if (isCompact) {
        AppTheme.typography.buttonSmall
    } else {
        AppTheme.typography.buttonPrimary
    }

    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(buttonHeight),
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = if (isCompact) {
            PaddingValues(horizontal = 16.dp, vertical = 0.dp)
        } else {
            ButtonDefaults.ContentPadding
        }
    ) {
        Text(
            text = text,
            style = textStyle
        )
    }
}

/**
 * 4. Вторичная кнопка-таблетка (Secondary Pill Button).
 */
@Composable
fun TMobileSecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = AppTheme.colorScheme.surface,
    contentColor: Color = AppTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(AppTheme.dimensions.primaryButtonHeight),
        shape = AppTheme.shapes.pillShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        )
    ) {
        Text(
            text = text,
            style = AppTheme.typography.buttonPrimary
        )
    }
}

/**
 * 4b. Деструктивная кнопка («Расформировать группу» для Владельца / «Покинуть группу» для Участника).
 */
@Composable
fun TMobileDangerButton(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = AppTheme.colorScheme.errorContainer,
    contentColor: Color = AppTheme.colorScheme.tertiary,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(AppTheme.dimensions.primaryButtonHeight),
        shape = AppTheme.shapes.alertCardShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        )
    ) {
        Text(
            text = text,
            style = AppTheme.typography.buttonPrimary
        )
    }
}

/**
 * 5. Скругленный непрерывный прогресс-бар высотой 6.dp (без разрыва и без точки в конце).
 */
@Composable
fun TMobileProgressBar(
    progress: Float,
    accentColor: Color,
    modifier: Modifier = Modifier,
    trackColor: Color = AppTheme.colorScheme.outline
) {
    val clampedProgress = progress.coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(AppTheme.dimensions.progressBarHeight)
            .clip(AppTheme.shapes.pillShape)
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction = clampedProgress)
                .fillMaxHeight()
                .clip(AppTheme.shapes.pillShape)
                .background(accentColor)
        )
    }
}

/**
 * 6. Информационная карточка TMobileMetricCard для отображения прогресса и лимитов (ГБ, минуты).
 */
@Composable
fun TMobileMetricCard(
    label: String,
    mainValue: String,
    suffix: String,
    progress: Float?,
    accentColor: Color,
    statusText: String,
    modifier: Modifier = Modifier,
    statusPrefixEmoji: String? = null,
    containerColor: Color = AppTheme.colorScheme.surface,
    primaryTextColor: Color = AppTheme.colorScheme.onSurface,
    secondaryTextColor: Color = AppTheme.colorScheme.onSurfaceVariant,
    trackColor: Color = AppTheme.colorScheme.outline,
    onClick: (() -> Unit)? = null
) {
    TMobileSurfaceCard(
        modifier = modifier,
        containerColor = containerColor,
        innerPadding = AppTheme.dimensions.cardInnerPadding,
        onClick = onClick
    ) {
        Text(
            text = label,
            style = AppTheme.typography.greetingOverline.copy(fontWeight = FontWeight.Medium),
            color = secondaryTextColor
        )

        Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingSmall))

        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = mainValue,
                style = AppTheme.typography.metricCounterMain,
                color = primaryTextColor,
                modifier = Modifier.alignByBaseline()
            )
            Spacer(modifier = Modifier.width(AppTheme.dimensions.spacingSmall))
            Text(
                text = suffix,
                style = AppTheme.typography.metricCounterSuffix,
                color = secondaryTextColor,
                modifier = Modifier.alignByBaseline()
            )
        }

        Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingLarge))

        if (progress != null) {
            TMobileProgressBar(
                progress = progress,
                accentColor = accentColor,
                trackColor = trackColor
            )
            Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingMedium))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!statusPrefixEmoji.isNullOrEmpty()) {
                Text(
                    text = statusPrefixEmoji,
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.width(AppTheme.dimensions.spacingTiny))
            }
            Text(
                text = statusText,
                style = AppTheme.typography.metricStatusSubtitle,
                color = accentColor
            )
        }
    }
}

/**
 * 7. Компонент накладывающихся аватаров (TMobileOverlappingAvatars).
 * Кнопка "+" (`showAddButton`) отображается только если роль пользователя = OWNER и в группе < 4 участников.
 */
@Composable
fun TMobileOverlappingAvatars(
    modifier: Modifier = Modifier,
    avatarColors: List<Color> = listOf(
        AppTheme.extendedColors.memberRed,
        AppTheme.extendedColors.memberGreen,
        AppTheme.extendedColors.memberYellow
    ),
    showAddButton: Boolean = true,
    addButtonContainerColor: Color = AppTheme.colorScheme.background,
    addButtonIconColor: Color = AppTheme.colorScheme.onBackground,
    onAddClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(AppTheme.dimensions.avatarOverlapOffset),
        verticalAlignment = Alignment.CenterVertically
    ) {
        avatarColors.forEachIndexed { index, color ->
            Box(
                modifier = Modifier
                    .size(AppTheme.dimensions.avatarSize)
                    .zIndex(index.toFloat())
                    .clip(AppTheme.shapes.pillShape)
                    .background(color)
            )
        }

        if (showAddButton) {
            Box(
                modifier = Modifier
                    .size(AppTheme.dimensions.avatarSize)
                    .zIndex(avatarColors.size.toFloat())
                    .clip(AppTheme.shapes.pillShape)
                    .background(addButtonContainerColor)
                    .then(
                        if (onAddClick != null) Modifier.clickable(onClick = onAddClick)
                        else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Добавить",
                    tint = addButtonIconColor,
                    modifier = Modifier.size(10.dp)
                )
            }
        }
    }
}

@Composable
fun TMobileAddAvatarButton(
    modifier: Modifier = Modifier,
    containerColor: Color = AppTheme.colorScheme.background,
    iconColor: Color = AppTheme.colorScheme.onBackground,
    onAddClick: (() -> Unit)? = null
) {
    Box(
        modifier = modifier
            .size(AppTheme.dimensions.avatarSize)
            .clip(AppTheme.shapes.pillShape)
            .background(containerColor)
            .then(
                if (onAddClick != null) Modifier.clickable(onClick = onAddClick)
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = "Добавить",
            tint = iconColor,
            modifier = Modifier.size(16.dp)
        )
    }
}

/**
 * 8. Баннер предупреждения / прогноза (TMobileAlertBanner).
 */
@Composable
fun TMobileAlertBanner(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    leadingEmoji: String? = null,
    containerColor: Color = AppTheme.extendedColors.warningContainer,
    borderColor: Color = AppTheme.extendedColors.warning.copy(alpha = 0.5f),
    accentColor: Color = AppTheme.extendedColors.warning,
    subtitleColor: Color = AppTheme.extendedColors.onWarningContainer,
    icon: ImageVector = Icons.Default.Warning,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(AppTheme.shapes.alertCardShape)
            .clickable(onClick = onClick),
        shape = AppTheme.shapes.alertCardShape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppTheme.dimensions.cardInnerPadding)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!leadingEmoji.isNullOrEmpty()) {
                    Text(
                        text = leadingEmoji,
                        fontSize = 15.sp
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(AppTheme.dimensions.spacingSmall))
                Text(
                    text = title,
                    style = AppTheme.typography.warningTitle,
                    color = accentColor
                )
            }

            Spacer(modifier = Modifier.height(AppTheme.dimensions.spacingTiny))

            Text(
                text = subtitle,
                style = AppTheme.typography.warningSubtitle,
                color = subtitleColor,
                modifier = Modifier.padding(start = if (!leadingEmoji.isNullOrEmpty()) 0.dp else 26.dp)
            )
        }
    }
}

/**
 * 9. Бейдж роли участника («Владелец» на желтом фоне или «Участник» на сером фоне).
 */
@Composable
fun TMobileRoleBadge(
    text: String,
    isOwner: Boolean,
    modifier: Modifier = Modifier
) {
    val containerColor = if (isOwner) {
        AppTheme.colorScheme.primary
    } else {
        AppTheme.colorScheme.outline
    }
    val contentColor = if (isOwner) {
        AppTheme.colorScheme.onPrimary
    } else {
        AppTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = modifier
            .clip(AppTheme.shapes.pillShape)
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = AppTheme.typography.badgeLabel,
            color = contentColor
        )
    }
}

/**
 * 10. Квадратная иконка-кнопка со скруглением (редактирование лимита ✏️ или удаление участника ✕).
 */
@Composable
fun TMobileActionIconButton(
    icon: ImageVector,
    containerColor: Color,
    iconColor: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .size(AppTheme.dimensions.actionSquareButtonSize)
            .clip(AppTheme.shapes.actionIconShape)
            .background(containerColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconColor,
            modifier = Modifier.size(16.dp)
        )
    }
}

/**
 * 11. Пунктирная карточка свободного слота («+ Свободное место для участника»).
 */
@Composable
fun TMobileDashedEmptySlotCard(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = AppTheme.colorScheme.surface.copy(alpha = 0.6f),
    borderColor: Color = AppTheme.colorScheme.outline,
    textColor: Color = AppTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit
) {
    val cornerRadius = AppTheme.dimensions.cardCornerRadius

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(AppTheme.dimensions.emptySlotHeight)
            .clip(AppTheme.shapes.cardShape)
            .background(containerColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radiusPx = cornerRadius.toPx()
            drawRoundRect(
                color = borderColor,
                cornerRadius = CornerRadius(radiusPx, radiusPx),
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                )
            )
        }
        Text(
            text = text,
            style = AppTheme.typography.greetingOverline.copy(fontWeight = FontWeight.Medium),
            color = textColor
        )
    }
}

/**
 * 12. Пункт меню в виде карточки со стрелкой вправо («📋 История изменений», «Настройки группы»).
 */
@Composable
fun TMobileMenuRowCard(
    title: String,
    modifier: Modifier = Modifier,
    leadingEmoji: String? = null,
    height: Dp = AppTheme.dimensions.menuRowHeight,
    containerColor: Color = AppTheme.colorScheme.surface,
    titleColor: Color = AppTheme.colorScheme.onSurface,
    chevronColor: Color = AppTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(AppTheme.shapes.alertCardShape)
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = AppTheme.dimensions.cardInnerPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!leadingEmoji.isNullOrEmpty()) {
            Text(
                text = leadingEmoji,
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.width(AppTheme.dimensions.spacingSmall))
        }
        Text(
            text = title,
            style = AppTheme.typography.menuRowTitle,
            color = titleColor,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = chevronColor,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * 13. Кнопка-фильтр выбора месяца со стрелкой-треугольником вниз («Сентябрь ▼»).
 */
@Composable
fun TMobileDropdownPill(
    text: String,
    modifier: Modifier = Modifier,
    height: Dp = AppTheme.dimensions.switcherHeight,
    containerColor: Color = AppTheme.colorScheme.surface,
    contentColor: Color = AppTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(height)
            .clip(AppTheme.shapes.pillShape)
            .background(containerColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = AppTheme.typography.filterPillText.copy(
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp
            ),
            color = contentColor.copy(alpha = 0.85f)
        )
        Spacer(modifier = Modifier.width(18.dp))
        Canvas(modifier = Modifier.size(width = 10.dp, height = 8.dp)) {
            val trianglePath = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width / 2f, size.height)
                close()
            }
            drawPath(
                path = trianglePath,
                color = contentColor.copy(alpha = 0.85f)
            )
        }
    }
}

/**
 * 14. Сегментированный переключатель Pill-формы с равными долями (`Modifier.weight(1f)`).
 */
@Composable
fun TMobileSegmentedPillToggle(
    options: List<String>,
    selectedIndex: Int,
    onOptionSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = AppTheme.dimensions.switcherHeight,
    useEqualWeight: Boolean = true,
    containerColor: Color = AppTheme.colorScheme.surface,
    selectedContainerColor: Color = AppTheme.colorScheme.primary,
    selectedContentColor: Color = AppTheme.colorScheme.onPrimary,
    unselectedContentColor: Color = AppTheme.colorScheme.onSurface.copy(alpha = 0.8f)
) {
    Row(
        modifier = modifier
            .height(height)
            .clip(AppTheme.shapes.pillShape)
            .background(containerColor)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { index, label ->
            val isSelected = index == selectedIndex
            val tabModifier = if (useEqualWeight) {
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
            } else {
                Modifier.fillMaxHeight()
            }

            Box(
                modifier = tabModifier
                    .clip(AppTheme.shapes.pillShape)
                    .background(if (isSelected) selectedContainerColor else Color.Transparent)
                    .clickable { onOptionSelected(index) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = AppTheme.typography.filterPillText.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 14.sp
                    ),
                    color = if (isSelected) selectedContentColor else unselectedContentColor
                )
            }
        }
    }
}

/**
 * 15. Фирменный жёлтый логотип «Т» со скругленными углами (для экрана Входа).
 */
@Composable
fun TMobileBrandLogo(
    modifier: Modifier = Modifier,
    letter: String = "T",
    containerColor: Color = AppTheme.colorScheme.primary,
    contentColor: Color = AppTheme.colorScheme.onPrimary
) {
    Box(
        modifier = modifier
            .size(AppTheme.dimensions.brandLogoSize)
            .clip(AppTheme.shapes.brandLogoShape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter,
            style = AppTheme.typography.brandLogoLetter,
            color = contentColor
        )
    }
}

/**
 * 16. Круглая иконка СМС-сообщения в тёмном круге (для экрана Верификации).
 */
@Composable
fun TMobileSmsBadgeIcon(
    modifier: Modifier = Modifier,
    containerColor: Color = AppTheme.colorScheme.surface,
    iconColor: Color = AppTheme.colorScheme.primary
) {
    Box(
        modifier = modifier
            .size(AppTheme.dimensions.verificationIconCircleSize)
            .clip(AppTheme.shapes.pillShape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(28.dp)) {
            val strokePx = 1.8.dp.toPx()
            val w = size.width
            val h = size.height
            val bubbleBottom = h * 0.75f

            val bubblePath = Path().apply {
                moveTo(w * 0.12f, h * 0.18f)
                lineTo(w * 0.88f, h * 0.18f)
                lineTo(w * 0.88f, bubbleBottom)
                lineTo(w * 0.56f, bubbleBottom)
                lineTo(w * 0.38f, h * 0.92f)
                lineTo(w * 0.38f, bubbleBottom)
                lineTo(w * 0.12f, bubbleBottom)
                close()
            }

            drawPath(
                path = bubblePath,
                color = iconColor,
                style = Stroke(
                    width = strokePx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            drawLine(
                color = iconColor,
                start = Offset(w * 0.28f, h * 0.42f),
                end = Offset(w * 0.72f, h * 0.42f),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun TMobileOtpInputRow(
    code: String,
    onCodeChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    codeLength: Int = 4,
    enabled: Boolean = true
) {
    BasicTextField(
        value = code,
        enabled = enabled,
        onValueChange = { newValue ->
            val filtered = newValue.filter { it.isDigit() }.take(codeLength)
            onCodeChange(filtered)
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        cursorBrush = SolidColor(AppTheme.colorScheme.primary),
        decorationBox = {
            Row(
                modifier = modifier,
                horizontalArrangement = Arrangement.spacedBy(AppTheme.dimensions.otpCellSpacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 0 until codeLength) {
                    val char = code.getOrNull(i)?.toString() ?: ""
                    val isFilled = char.isNotEmpty()
                    val isFocused = enabled && code.length == i

                    val borderColor = when {
                        !enabled -> AppTheme.colorScheme.outline.copy(alpha = 0.5f)
                        isFilled -> AppTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                        isFocused -> AppTheme.colorScheme.primary.copy(alpha = 0.7f)
                        else -> AppTheme.colorScheme.outline
                    }
                    val borderWidth = if (isFilled || isFocused) 1.5.dp else 1.dp

                    Box(
                        modifier = Modifier
                            .size(
                                width = AppTheme.dimensions.otpCellWidth,
                                height = AppTheme.dimensions.otpCellHeight
                            )
                            .clip(AppTheme.shapes.inputFieldShape)
                            .background(AppTheme.colorScheme.surface)
                            .border(
                                width = borderWidth,
                                color = borderColor,
                                shape = AppTheme.shapes.inputFieldShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = char,
                            style = AppTheme.typography.otpDigitText,
                            color = if (enabled) AppTheme.colorScheme.onSurface else AppTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    )
}

@Composable
fun TMobileConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String = "Отмена",
    isDestructive: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.colorScheme.surface,
        titleContentColor = AppTheme.colorScheme.onSurface,
        textContentColor = AppTheme.colorScheme.onSurfaceVariant,
        shape = AppTheme.shapes.cardShape,
        title = {
            Text(
                text = title,
                style = AppTheme.typography.cardTitle,
                color = AppTheme.colorScheme.onSurface
            )
        },
        text = {
            Text(
                text = message,
                style = AppTheme.typography.authSubtitle,
                color = AppTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = confirmText,
                    style = AppTheme.typography.buttonSmall,
                    color = if (isDestructive) {
                        AppTheme.colorScheme.tertiary
                    } else {
                        AppTheme.colorScheme.primary
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = dismissText,
                    style = AppTheme.typography.buttonSmall,
                    color = AppTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

@Composable
fun TMobilePeriodStackedBarChart(
    bars: List<PeriodStackedBarItem>,
    selectedBarId: String,
    onBarClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    chartHeight: Dp = AppTheme.dimensions.chartAreaHeight,
    maxBarHeight: Dp = 148.dp,
    barWidth: Dp = 32.dp,
    unselectedBarColor: Color = AppTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(chartHeight),
        contentAlignment = Alignment.BottomCenter
    ) {
        if (bars.isEmpty()) return@BoxWithConstraints
        val minSlotWidth = (if (bars.size > 7) 20.dp else 42.dp) * LocalDensity.current.fontScale.coerceAtLeast(1f)
        val chartWidth = maxOf(maxWidth, minSlotWidth * bars.size + 16.dp)
        val scrollState = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState, reverseScrolling = true)
                .width(chartWidth)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            bars.forEach { bar ->
                val isSelected = bar.id == selectedBarId
                val barHeight = if (bar.totalRatio > 0f) maxBarHeight * bar.totalRatio.coerceIn(0.04f, 1f) else 0.dp

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(AppTheme.shapes.actionIconShape)
                        .clickable { onBarClick(bar.id) }
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    if (isSelected && bar.segments.isNotEmpty()) {
                        val totalSegmentFraction = bar.segments
                            .sumOf { it.fraction.toDouble() }
                            .toFloat()
                            .coerceAtLeast(0.01f)

                        Column(
                            modifier = Modifier
                                .width(barWidth)
                                .height(barHeight)
                        ) {
                            bar.segments.forEach { segment ->
                                val weight = (segment.fraction / totalSegmentFraction)
                                    .coerceAtLeast(0.02f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(weight)
                                        .background(segment.color)
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .width(barWidth)
                                .height(barHeight)
                                .background(unselectedBarColor)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = bar.label,
                        style = AppTheme.typography.chartPercentLabel,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        color = if (isSelected) {
                            AppTheme.colorScheme.onSurface
                        } else {
                            AppTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }
}

/**
 * 17. Однострочное поле авторизации с передаваемыми извне текстом и выделением.
 */
@Composable
fun TMobileAuthInput(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        singleLine = true,
        textStyle = AppTheme.typography.phoneInputText.copy(color = AppTheme.colorScheme.onSurface),
        keyboardOptions = keyboardOptions,
        cursorBrush = SolidColor(AppTheme.colorScheme.primary),
        decorationBox = { innerTextField ->
            AuthInputDecoration(value.text.isEmpty(), placeholder, isError, innerTextField)
        }
    )
}

/**
 * 17b. Однострочное поле авторизации, в котором редактор сам хранит выделение.
 */
@Composable
fun TMobileAuthInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        singleLine = true,
        textStyle = AppTheme.typography.phoneInputText.copy(color = AppTheme.colorScheme.onSurface),
        keyboardOptions = keyboardOptions,
        cursorBrush = SolidColor(AppTheme.colorScheme.primary),
        decorationBox = { innerTextField ->
            AuthInputDecoration(value.isEmpty(), placeholder, isError, innerTextField)
        }
    )
}

@Composable
private fun AuthInputDecoration(
    isEmpty: Boolean,
    placeholder: String,
    isError: Boolean,
    innerTextField: @Composable () -> Unit
) {
    val colors = AppTheme.colorScheme
    val shape = AppTheme.shapes.inputFieldShape
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(AppTheme.dimensions.phoneInputHeight)
            .clip(shape)
            .background(colors.surface)
            .border(1.5.dp, if (isError) colors.error else colors.onSurfaceVariant.copy(alpha = 0.75f), shape)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (isEmpty) {
            Text(placeholder, style = AppTheme.typography.phoneInputText, color = colors.onSurfaceVariant)
        }
        innerTextField()
    }
}

/**
 * 18. Страница участника с навигацией, областью содержимого и нижней кнопкой действия.
 */
@Composable
fun TMobileMemberPage(
    title: String,
    action: String,
    enabled: Boolean,
    onBack: () -> Unit,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding()
            .padding(horizontal = AppTheme.dimensions.spacingExtraLarge)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(AppTheme.dimensions.topBarHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Назад", tint = AppTheme.colorScheme.onBackground)
            }
            Text(title, style = AppTheme.typography.topBarTitle, color = AppTheme.colorScheme.onBackground)
        }
        content(Modifier.fillMaxWidth().weight(1f))
        TMobilePrimaryButton(
            text = action,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            enabled = enabled,
            shape = RoundedCornerShape(12.dp),
            onClick = onAction
        )
    }
}

/**
 * 19. Круглый аватар с готовыми инициалами.
 */
@Composable
fun TMobileMemberAvatar(
    initials: String,
    color: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Box(modifier.size(size).background(color, CircleShape), contentAlignment = Alignment.Center) {
        Text(initials, color = Color.White, style = AppTheme.typography.buttonSmall)
    }
}

/**
 * 20. Короткий заголовок раздела; регистр текста задаёт вызывающий экран.
 */
@Composable
fun TMobileSectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = AppTheme.colorScheme.onSurfaceVariant
) {
    Text(text, modifier = modifier, style = AppTheme.typography.cardOverline, color = color)
}

/**
 * 21. Центрированный индикатор загрузки содержимого экрана.
 */
@Composable
fun TMobileCenteredLoadingIndicator(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth().padding(vertical = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = AppTheme.colorScheme.primary)
    }
}

/**
 * 22. Диалог с прокручиваемой формой и кнопками подтверждения и отмены.
 */
@Composable
fun TMobileFormDialog(
    title: String,
    confirmText: String,
    confirmEnabled: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissText: String = "Отмена",
    content: @Composable ColumnScope.() -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        containerColor = AppTheme.colorScheme.surface,
        title = {
            Text(title, style = AppTheme.typography.cardTitle, color = AppTheme.colorScheme.onSurface)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = confirmEnabled) {
                Text(confirmText, color = AppTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(dismissText, color = AppTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

internal data class TMobileDonutSegment(val color: Color, val fraction: Float, val label: String)

internal data class TMobileLegendEntry(val color: Color, val title: String, val detail: String)

/** 23. Кольцевая диаграмма с подписями; порядок сегментов задаёт экран. */
@Composable
internal fun TMobileDonutChart(segments: List<TMobileDonutSegment>, modifier: Modifier = Modifier) {
    val strokeWidth = AppTheme.dimensions.donutStrokeWidth
    val donutDiameter = AppTheme.dimensions.donutSize
    val labelRadiusDp = 96.dp
    val initialStartAngle = 200f

    Box(
        modifier = modifier.fillMaxWidth().height(AppTheme.dimensions.chartAreaHeight),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(donutDiameter)) {
            val strokePx = strokeWidth.toPx()
            val arcDiameter = size.minDimension - strokePx
            val topLeftOffset = Offset(strokePx / 2f, strokePx / 2f)
            val style = Stroke(width = strokePx, cap = StrokeCap.Round)
            var angleCursor = initialStartAngle
            segments.forEach { segment ->
                val sweep = segment.fraction * 360f
                drawArc(segment.color, angleCursor, sweep, false, topLeftOffset,
                    Size(arcDiameter, arcDiameter), style = style)
                angleCursor += sweep
            }
            segments.firstOrNull()?.let { first ->
                val sweep = first.fraction * 360f
                if (sweep > 12f) {
                    drawArc(first.color, initialStartAngle + 8f, sweep - 8f, false, topLeftOffset,
                        Size(arcDiameter, arcDiameter), style = style)
                }
            }
        }

        var currentAngle = initialStartAngle
        segments.forEach { segment ->
            val fullSweep = segment.fraction * 360f
            val midAngleRad = Math.toRadians((currentAngle + fullSweep / 2f).toDouble())
            val offsetX = (cos(midAngleRad) * labelRadiusDp.value).dp
            val offsetY = (sin(midAngleRad) * labelRadiusDp.value).dp
            Text(
                text = segment.label,
                style = AppTheme.typography.chartPercentLabel,
                color = AppTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.offset { IntOffset(offsetX.roundToPx(), offsetY.roundToPx()) }
            )
            currentAngle += fullSweep
        }
    }
}

/** 24. Переключатель между кольцевой и столбчатой диаграммами. */
@Composable
internal fun TMobileChartModeToggle(
    isDonutSelected: Boolean,
    onDonutClick: () -> Unit,
    onBarClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.height(44.dp).clip(AppTheme.shapes.pillShape)
            .background(AppTheme.colorScheme.surface).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TMobileChartModeButton(isDonutSelected, onDonutClick) { color ->
            Canvas(Modifier.size(18.dp)) {
                val strokePx = 2.2.dp.toPx()
                val arcSize = size.minDimension - strokePx
                val topLeft = Offset(strokePx / 2f, strokePx / 2f)
                val segSweep = 64f
                val gap = 26f
                for (i in 0 until 4) {
                    drawArc(color, -77f + i * (segSweep + gap), segSweep, false, topLeft,
                        Size(arcSize, arcSize), style = Stroke(width = strokePx, cap = StrokeCap.Round))
                }
            }
        }
        TMobileChartModeButton(!isDonutSelected, onBarClick) { color ->
            Canvas(Modifier.size(18.dp)) {
                val barW = 2.2.dp.toPx()
                val gap = 2.2.dp.toPx()
                val totalW = barW * 4 + gap * 3
                val startX = (size.width - totalW) / 2f
                val corner = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                val ratios = floatArrayOf(0.35f, 0.56f, 0.76f, 0.96f)
                ratios.forEachIndexed { idx, ratio ->
                    val h = size.height * ratio
                    val x = startX + idx * (barW + gap)
                    drawRoundRect(color, Offset(x, size.height - h), Size(barW, h), corner)
                }
            }
        }
    }
}

@Composable
private fun TMobileChartModeButton(selected: Boolean, onClick: () -> Unit, icon: @Composable (Color) -> Unit) {
    val colors = AppTheme.colorScheme
    Box(
        modifier = Modifier.size(36.dp).clip(AppTheme.shapes.pillShape)
            .background(if (selected) colors.primary else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        icon(if (selected) colors.onPrimary else colors.onSurface.copy(alpha = 0.8f))
    }
}

/** 25. Легенда с цветными маркерами, основным и дополнительным текстом. */
@Composable
internal fun TMobileChartLegend(entries: List<TMobileLegendEntry>, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppTheme.dimensions.spacingSmall)
    ) {
        entries.forEach { entry ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(AppTheme.dimensions.legendDotSize).clip(AppTheme.shapes.pillShape).background(entry.color))
                Spacer(Modifier.width(AppTheme.dimensions.spacingMedium))
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = AppTheme.colorScheme.onSurface)) { append(entry.title) }
                        withStyle(SpanStyle(color = AppTheme.colorScheme.onSurfaceVariant)) { append(entry.detail) }
                    },
                    style = AppTheme.typography.legendItemText
                )
            }
        }
    }
}

/** 26. Сводка за день: дата, итог и разбивка расхода. */
@Composable
internal fun TMobileDaySummaryCard(
    dateText: String,
    totalText: String,
    breakdownText: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth().clip(AppTheme.shapes.alertCardShape)
            .background(AppTheme.colorScheme.surface).padding(AppTheme.dimensions.dayCardInnerPadding)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(dateText, style = AppTheme.typography.dayRowDate, color = AppTheme.colorScheme.onSurface)
            Text(totalText, style = AppTheme.typography.dayRowTotal, color = AppTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.height(AppTheme.dimensions.spacingTiny))
        Text(breakdownText, style = AppTheme.typography.dayRowBreakdown, color = AppTheme.colorScheme.onSurfaceVariant)
    }
}

/** 27. Фильтр периода: кнопка с текущей подписью и списком вариантов. */
@Composable
internal fun <T> TMobileMonthPicker(
    selectedLabel: String,
    options: List<Pair<T, String>>,
    onMonthSelected: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        TMobileDropdownPill(text = selectedLabel, onClick = { expanded = true })
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = AppTheme.colorScheme.surface
        ) {
            options.forEach { (key, label) ->
                DropdownMenuItem(
                    text = { Text(label, style = AppTheme.typography.memberSubtitle, color = AppTheme.colorScheme.onSurface) },
                    onClick = {
                        expanded = false
                        onMonthSelected(key)
                    }
                )
            }
        }
    }
}

internal data class TMobileSummaryMetric(val label: String, val value: String, val valueColor: Color)

/** 28. Карточка сводки с равными колонками показателей. */
@Composable
internal fun TMobileLimitSummaryCard(
    metrics: List<TMobileSummaryMetric>,
    modifier: Modifier = Modifier
) {
    TMobileSurfaceCard(modifier = modifier, innerPadding = AppTheme.dimensions.dayCardInnerPadding) {
        Row(Modifier.fillMaxWidth()) {
            metrics.forEach { metric ->
                Column(Modifier.weight(1f)) {
                    Text(metric.label, style = AppTheme.typography.cardOverline, color = AppTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(AppTheme.dimensions.spacingExtraSmall))
                    Text(metric.value, style = AppTheme.typography.cardTitle, color = metric.valueColor)
                }
            }
        }
    }
}

internal data class TMobileEventBadgeStyle(val glyph: String, val background: Color, val foreground: Color)

/** 29. Карточка события с бейджем, подписью, временем и изменением значения. */
@Composable
internal fun TMobileHistoryEventCard(
    badge: TMobileEventBadgeStyle,
    title: String,
    subtitle: String,
    timeText: String,
    deltaText: String,
    deltaColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().clip(AppTheme.shapes.alertCardShape)
            .background(AppTheme.colorScheme.surface)
            .padding(horizontal = AppTheme.dimensions.spacingLarge, vertical = AppTheme.dimensions.spacingMedium),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(AppTheme.shapes.pillShape).background(badge.background),
            contentAlignment = Alignment.Center
        ) {
            Text(badge.glyph, style = AppTheme.typography.buttonPrimary, color = badge.foreground)
        }
        Spacer(Modifier.width(AppTheme.dimensions.spacingMedium))
        Column(Modifier.weight(1f)) {
            Text(title, style = AppTheme.typography.dayRowDate, color = AppTheme.colorScheme.onSurface)
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(AppTheme.dimensions.spacingTiny))
                Text(
                    subtitle,
                    style = AppTheme.typography.dayRowBreakdown,
                    color = AppTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(AppTheme.dimensions.spacingSmall))
        Column(horizontalAlignment = Alignment.End) {
            if (timeText.isNotBlank()) {
                Text(timeText, style = AppTheme.typography.warningSubtitle, color = AppTheme.colorScheme.onSurfaceVariant)
            }
            if (deltaText.isNotBlank()) {
                Spacer(Modifier.height(AppTheme.dimensions.spacingTiny))
                Text(deltaText, style = AppTheme.typography.warningTitle, color = deltaColor)
            }
        }
    }
}

/** 30. Карточка пустого состояния с пояснением и основным действием. */
@Composable
internal fun TMobileEmptyStateCard(
    overline: String,
    title: String,
    description: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    TMobileSurfaceCard(modifier = modifier) {
        TMobileSectionTitle(overline)
        Spacer(Modifier.height(AppTheme.dimensions.spacingSmall))
        Text(title, style = AppTheme.typography.cardTitle, color = AppTheme.colorScheme.onSurface)
        Spacer(Modifier.height(AppTheme.dimensions.spacingSmall))
        Text(description, style = AppTheme.typography.authSubtitle, color = AppTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(AppTheme.dimensions.spacingLarge))
        TMobilePrimaryButton(text = actionLabel, modifier = Modifier.fillMaxWidth(), onClick = onAction)
    }
}

/** 31. Карточка группы с названием, аватарами и необязательным действием добавления. */
@Composable
internal fun TMobileGroupOverviewCard(
    overline: String,
    title: String,
    avatarColors: List<Color>,
    membersCountText: String,
    onOpenClick: () -> Unit,
    onAddMemberClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val dimensions = AppTheme.dimensions
    TMobileSurfaceCard(
        modifier = modifier.heightIn(min = dimensions.familyCardMinHeight),
        innerPadding = dimensions.familyCardInnerPadding,
        onClick = onOpenClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(min = dimensions.familyCardMinHeight - dimensions.familyCardInnerPadding * 2),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                TMobileSectionTitle(overline)
                Spacer(Modifier.height(dimensions.spacingExtraSmall))
                Text(title, style = AppTheme.typography.cardTitle, color = AppTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.height(dimensions.spacingLarge))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TMobileOverlappingAvatars(
                    avatarColors = avatarColors,
                    showAddButton = onAddMemberClick != null,
                    onAddClick = onAddMemberClick
                )
                Spacer(Modifier.width(dimensions.spacingMedium))
                Text(
                    membersCountText,
                    style = AppTheme.typography.greetingOverline.copy(fontWeight = FontWeight.Medium),
                    color = AppTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

internal data class TMobileMemberCardAvatar(val initials: String, val background: Color, val foreground: Color)

internal data class TMobileMemberUsage(val text: String, val color: Color)

/** 32. Карточка участника с аватаром, подписью и необязательными бейджем, расходом и действием. */
@Composable
internal fun TMobileFamilyMemberCard(
    name: String,
    avatar: TMobileMemberCardAvatar,
    ownerBadge: String?,
    subtitle: String,
    subtitleColor: Color,
    usage: TMobileMemberUsage?,
    onEditClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val dimensions = AppTheme.dimensions
    val colors = AppTheme.colorScheme
    TMobileSurfaceCard(modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(dimensions.memberAvatarSize).clip(AppTheme.shapes.pillShape).background(avatar.background),
                contentAlignment = Alignment.Center
            ) {
                Text(avatar.initials, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = avatar.foreground)
            }
            Spacer(Modifier.width(dimensions.cardSpacing))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = AppTheme.typography.memberName, color = colors.onSurface)
                    if (ownerBadge != null) {
                        Spacer(Modifier.width(dimensions.spacingSmall))
                        TMobileRoleBadge(text = ownerBadge, isOwner = true)
                    }
                }
                Spacer(Modifier.height(dimensions.spacingTiny))
                Text(subtitle, style = AppTheme.typography.memberSubtitle, color = subtitleColor)
                if (usage != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(usage.text, style = AppTheme.typography.memberUsage, color = usage.color)
                }
            }
            if (onEditClick != null) {
                Spacer(Modifier.width(dimensions.spacingSmall))
                TMobileActionIconButton(
                    icon = Icons.Default.Edit,
                    containerColor = colors.outline,
                    iconColor = colors.onSurfaceVariant,
                    contentDescription = "Изменить лимит",
                    onClick = onEditClick
                )
            }
        }
    }
}

/** 33. Редактор лимита с пошаговыми кнопками и нажатием на значение для ручного ввода. */
@Composable
internal fun TMobileLimitStepper(
    label: String,
    displayValue: String,
    changed: Boolean,
    canDecrease: Boolean,
    canIncrease: Boolean,
    canEdit: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colorScheme
    Row(modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = AppTheme.typography.buttonSmall)
        IconButton(
            onClick = onDecrease,
            enabled = canDecrease,
            modifier = Modifier.semantics { contentDescription = "Уменьшить: $label" }
        ) { Text("−", style = AppTheme.typography.topBarTitle) }
        Surface(
            onClick = onEdit,
            enabled = canEdit,
            shape = RoundedCornerShape(10.dp),
            color = colors.outline.copy(alpha = 0.4f),
            border = if (changed) BorderStroke(1.dp, colors.primary) else null
        ) {
            Text(displayValue, Modifier.padding(8.dp), color = if (changed) colors.primary else colors.onSurface)
        }
        IconButton(
            onClick = onIncrease,
            enabled = canIncrease,
            modifier = Modifier.semantics { contentDescription = "Увеличить: $label" }
        ) { Text("+", style = AppTheme.typography.topBarTitle) }
    }
}

/** 34. Диалог ручного ввода лимита; значение и результат проверки задаёт экран. */
@Composable
internal fun TMobileLimitInputDialog(
    title: String,
    value: String,
    rangeLabel: String,
    keyboardType: KeyboardType,
    valid: Boolean,
    onValueChange: (String) -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                isError = !valid,
                label = { Text(rangeLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType)
            )
        },
        confirmButton = { TextButton(enabled = valid, onClick = onApply) { Text("Применить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}
