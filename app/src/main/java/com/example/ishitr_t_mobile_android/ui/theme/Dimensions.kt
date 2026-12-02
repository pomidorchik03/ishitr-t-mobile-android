package com.example.ishitr_t_mobile_android.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class AppDimens(
    // Screen Padding
    val screenPaddingHorizontal: Dp = 16.dp,
    val screenPaddingVertical: Dp = 12.dp,
    val authContentHorizontalPadding: Dp = 24.dp,

    // Card Spacing & Inner Padding
    val cardSpacing: Dp = 14.dp,
    val cardInnerPadding: Dp = 20.dp,
    val familyCardInnerPadding: Dp = 20.dp,
    val familyCardMinHeight: Dp = 144.dp,
    val dayCardInnerPadding: Dp = 16.dp,

    // Radii
    val cardCornerRadius: Dp = 20.dp,
    val alertCornerRadius: Dp = 16.dp,
    val actionSquareCornerRadius: Dp = 12.dp,
    val inputCornerRadius: Dp = 18.dp,

    // Component Heights & Sizes
    val topBarHeight: Dp = 56.dp,
    val topBarActionSize: Dp = 40.dp,
    val topBarIconSize: Dp = 20.dp,

    val avatarSize: Dp = 32.dp,
    val avatarOverlapOffset: Dp = (-8).dp,
    val memberAvatarSize: Dp = 44.dp,

    val actionSquareButtonSize: Dp = 36.dp,
    val emptySlotHeight: Dp = 84.dp,
    val menuRowHeight: Dp = 52.dp,
    val historyButtonHeight: Dp = 48.dp,
    val statusPillHeight: Dp = 44.dp,

    // Login & Verification sizes
    val brandLogoSize: Dp = 68.dp,
    val verificationIconCircleSize: Dp = 80.dp,
    val otpCellWidth: Dp = 56.dp,
    val otpCellHeight: Dp = 68.dp,
    val otpCellSpacing: Dp = 12.dp,
    val phoneInputHeight: Dp = 58.dp,
    val authButtonHeight: Dp = 54.dp,

    // Statistics & Charts
    val filterPillHeight: Dp = 36.dp,
    val switcherHeight: Dp = 40.dp,
    val chartAreaHeight: Dp = 190.dp,
    val donutSize: Dp = 148.dp,
    val donutStrokeWidth: Dp = 24.dp,
    val barWidth: Dp = 28.dp,
    val barCornerRadius: Dp = 8.dp,
    val legendDotSize: Dp = 10.dp,

    val progressBarHeight: Dp = 6.dp,
    val smallButtonHeight: Dp = 36.dp,
    val primaryButtonHeight: Dp = 52.dp,

    // Micro-spacings
    val spacingTiny: Dp = 4.dp,
    val spacingExtraSmall: Dp = 6.dp,
    val spacingSmall: Dp = 8.dp,
    val spacingMedium: Dp = 10.dp,
    val spacingLarge: Dp = 16.dp,
    val spacingExtraLarge: Dp = 20.dp,
    val spacingSection: Dp = 28.dp
)

@Immutable
data class AppShapes(
    val cardShape: Shape = RoundedCornerShape(20.dp),
    val alertCardShape: Shape = RoundedCornerShape(16.dp),
    val inputFieldShape: Shape = RoundedCornerShape(18.dp),
    val actionButtonShape: Shape = RoundedCornerShape(18.dp),
    val brandLogoShape: Shape = RoundedCornerShape(20.dp),
    val actionIconShape: Shape = RoundedCornerShape(10.dp),
    val barChartShape: Shape = RoundedCornerShape(8.dp),
    val pillShape: Shape = CircleShape
)

val MaterialAppShapes = Shapes(
    small = CircleShape,
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

val LocalAppDimens = staticCompositionLocalOf { AppDimens() }
val LocalAppShapes = staticCompositionLocalOf { AppShapes() }

val MaterialTheme.dimens: AppDimens
    @ReadOnlyComposable
    @Composable
    get() = LocalAppDimens.current

val MaterialTheme.appShapes: AppShapes
    @ReadOnlyComposable
    @Composable
    get() = LocalAppShapes.current