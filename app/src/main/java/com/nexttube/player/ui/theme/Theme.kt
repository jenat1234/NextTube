package com.nexttube.player.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.nexttube.player.domain.model.AccentColorOption
import com.nexttube.player.domain.model.ThemeMode

private val NextTubeTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun NextTubeTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentColor: AccentColorOption = AccentColorOption.CRIMSON,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val accent = Color(accentColor.hex)

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accent.copy(alpha = 0.22f),
            onPrimaryContainer = Color.White,
            secondary = accent.copy(alpha = 0.85f),
            background = Color(0xFF0B0C10),
            onBackground = Color(0xFFF3F4F6),
            surface = Color(0xFF13151C),
            onSurface = Color(0xFFF3F4F6),
            surfaceVariant = Color(0xFF1D202A),
            onSurfaceVariant = Color(0xFFA0A6B5),
            outline = Color(0xFF2D3140)
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accent.copy(alpha = 0.14f),
            onPrimaryContainer = Color(0xFF14151A),
            secondary = accent,
            background = Color(0xFFF8F9FB),
            onBackground = Color(0xFF111318),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF111318),
            surfaceVariant = Color(0xFFEEF0F5),
            onSurfaceVariant = Color(0xFF5A6070),
            outline = Color(0xFFD9DDE6)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NextTubeTypography,
        content = content
    )
}
