package com.example.ishitr_t_mobile_android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class ExtendedColors(
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,

    val memberRed: Color,
    val onMemberRed: Color,
    val memberGreen: Color,
    val onMemberGreen: Color,
    val memberBlue: Color,
    val onMemberBlue: Color,
    val memberYellow: Color,
    val onMemberYellow: Color,
    val memberPurple: Color,
    val onMemberPurple: Color,
    val memberPink: Color,
    val onMemberPink: Color,
    val memberOrange: Color,
    val onMemberOrange: Color,
    val memberBrown: Color,
    val onMemberBrown: Color,
    val memberGrey: Color,
    val onMemberGrey: Color,
    val memberBlack: Color,
    val onMemberBlack: Color,
    val memberWhite: Color,
    val onMemberWhite: Color,
)

val DarkExtendedColors = ExtendedColors(
    warning = Color(0xFFFFDD2D),
    warningContainer = Color(0xFF3A2A1A),
    onWarningContainer = Color(0xFF888888),

    memberRed = Color(0xFFFF6B6B),
    onMemberRed = Color(0xFFFFFFFF),
    memberGreen = Color(0xFF4ECDC4),
    onMemberGreen = Color(0xFFFFFFFF),
    memberBlue = Color(0xFF42A5F5),
    onMemberBlue = Color(0xFFFFFFFF),
    memberYellow = Color(0xFFFFDD2D),
    onMemberYellow = Color(0xFFFFFFFF),
    memberPurple = Color(0xFF8338EC),
    onMemberPurple = Color(0xFFFFFFFF),
    memberPink = Color(0xFFFF80AB),
    onMemberPink = Color(0xFFFFFFFF),
    memberOrange = Color(0xFFFFB74D),
    onMemberOrange = Color(0xFFFFFFFF),
    memberBrown = Color(0xFF795548),
    onMemberBrown = Color(0xFFFFFFFF),
    memberGrey = Color(0xFF616161),
    onMemberGrey = Color(0xFFFFFFFF),
    memberBlack = Color(0xFF000000),
    onMemberBlack = Color(0xFFFFFFFF),
    memberWhite = Color(0xFFFFFFFF),
    onMemberWhite = Color(0xFF000000),
)

val LightExtendedColors = ExtendedColors(
    warning = Color(0xFFFFDD2D),
    warningContainer = Color(0xFF3A2A1A),
    onWarningContainer = Color(0xFF888888),

    memberRed = Color(0xFFFF6B6B),
    onMemberRed = Color(0xFFFFFFFF),
    memberGreen = Color(0xFF4ECDC4),
    onMemberGreen = Color(0xFFFFFFFF),
    memberBlue = Color(0xFF42A5F5),
    onMemberBlue = Color(0xFFFFFFFF),
    memberYellow = Color(0xFFFFDD2D),
    onMemberYellow = Color(0xFFFFFFFF),
    memberPurple = Color(0xFF8338EC),
    onMemberPurple = Color(0xFFFFFFFF),
    memberPink = Color(0xFFFF80AB),
    onMemberPink = Color(0xFFFFFFFF),
    memberOrange = Color(0xFFFFB74D),
    onMemberOrange = Color(0xFFFFFFFF),
    memberBrown = Color(0xFF795548),
    onMemberBrown = Color(0xFFFFFFFF),
    memberGrey = Color(0xFF616161),
    onMemberGrey = Color(0xFFFFFFFF),
    memberBlack = Color(0xFF000000),
    onMemberBlack = Color(0xFFFFFFFF),
    memberWhite = Color(0xFFFFFFFF),
    onMemberWhite = Color(0xFF000000),
)

val LocalExtendedColors = staticCompositionLocalOf {
    DarkExtendedColors
    LightExtendedColors
}

val MaterialTheme.extendedColors: ExtendedColors
    @ReadOnlyComposable
    @androidx.compose.runtime.Composable
    get() = LocalExtendedColors.current