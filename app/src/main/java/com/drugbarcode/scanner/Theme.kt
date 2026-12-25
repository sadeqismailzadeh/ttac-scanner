package com.drugbarcode.scanner

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class AppColors(
    val background: Color,
    val surface: Color,
    val textPrimary: Color,
    val textBody: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val border: Color,
    val imageBg: Color,
    val accent: Color,
    val teal: Color,
    val error: Color,
    val warning: Color,
    val successBg: Color,
    val successBorder: Color,
    val successText: Color,
    val successTextSoft: Color,
    val dangerBg: Color,
    val dangerBorder: Color,
    val isDark: Boolean
)

val LightAppColors = AppColors(
    background = Color(0xFFF1F5F9),
    surface = Color.White,
    textPrimary = Color(0xFF0F172A),
    textBody = Color(0xFF334155),
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
    border = Color(0xFFE2E8F0),
    imageBg = Color(0xFFFAFAFA),
    accent = Color(0xFF0284C7),
    teal = Color(0xFF0F766E),
    error = Color(0xFFB91C1C),
    warning = Color(0xFFB45309),
    successBg = Color(0xFFF0FDF4),
    successBorder = Color(0xFFBBF7D0),
    successText = Color(0xFF15803D),
    successTextSoft = Color(0xFF166534),
    dangerBg = Color(0xFFFEF2F2),
    dangerBorder = Color(0xFFFECACA),
    isDark = false
)

val DarkAppColors = AppColors(
    background = Color(0xFF0B1220),
    surface = Color(0xFF131E33),
    textPrimary = Color(0xFFF1F5F9),
    textBody = Color(0xFFCBD5E1),
    textSecondary = Color(0xFFA7B4C7),
    textMuted = Color(0xFF94A3B8),
    border = Color(0xFF2A3A52),
    imageBg = Color.White, // product photos usually have white backgrounds
    accent = Color(0xFF0284C7),
    teal = Color(0xFF0F766E),
    error = Color(0xFFF87171),
    warning = Color(0xFFFBBF24),
    successBg = Color(0xFF0F2A1D),
    successBorder = Color(0xFF166534),
    successText = Color(0xFF4ADE80),
    successTextSoft = Color(0xFF86EFAC),
    dangerBg = Color(0xFF2A1215),
    dangerBorder = Color(0xFF7F1D1D),
    isDark = true
)

val LocalAppColors = staticCompositionLocalOf { LightAppColors }

object AppTheme {
    val colors: AppColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAppColors.current
}

@Composable
fun TtacTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkAppColors else LightAppColors

    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = Color(0xFF38BDF8),
            onPrimary = Color(0xFF082F49),
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surface,
            onSurfaceVariant = colors.textMuted,
            outline = Color(0xFF475569),
            outlineVariant = colors.border,
            error = colors.error
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF0284C7),
            onPrimary = Color.White,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surface,
            onSurfaceVariant = colors.textMuted,
            outline = Color(0xFF94A3B8),
            outlineVariant = colors.border,
            error = colors.error
        )
    }

    CompositionLocalProvider(LocalAppColors provides colors) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
