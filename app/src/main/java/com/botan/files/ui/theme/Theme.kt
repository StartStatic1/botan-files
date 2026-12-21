package com.botan.files.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.botan.files.model.AppThemeMode

data class BotanPalette(
    val isLight: Boolean,
    val bgGraphite: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val borderSubtle: Color,
    val dividerSubtle: Color,
    val accentBlue: Color,
    val accentBlueLight: Color,
    val accentBlueTint: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val dangerRed: Color,
    val dangerRedTint: Color,
    val classicListBg: Color,
    /** Cor de texto/ícone sobre o acento principal (botões, pílulas ativas, seleção). */
    val onAccent: Color = Color.White,
    /** Acento secundário (rosa). Por padrão acompanha o acento principal. */
    val accentPink: Color = accentBlue,
    /** Toque dourado (lua) para destaques. */
    val accentGold: Color = Color(0xFFFBBF24)
)

val DarkBotanPalette = BotanPalette(
    isLight = false,
    bgGraphite = Color(0xFF0B0F17),
    surfaceCard = Color(0xFF141923),
    surfaceElevated = Color(0xFF1B2230),
    borderSubtle = Color(0xFF1F2736),
    dividerSubtle = Color(0xFF232C3D),
    accentBlue = Color(0xFF3B82F6),
    accentBlueLight = Color(0xFF60A5FA),
    accentBlueTint = Color(0x1F3B82F6),
    textPrimary = Color(0xFFF1F5F9),
    textSecondary = Color(0xFF94A3B8),
    textMuted = Color(0xFF64748B),
    dangerRed = Color(0xFFEF4444),
    dangerRedTint = Color(0x1FEF4444),
    classicListBg = Color(0xFF0E131D)
)

val LightBotanPalette = BotanPalette(
    isLight = true,
    bgGraphite = Color(0xFFF5F7FA),
    surfaceCard = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFECEFF4),
    borderSubtle = Color(0xFFDDE3EC),
    dividerSubtle = Color(0xFFE5E7EB),
    accentBlue = Color(0xFF2563EB),
    accentBlueLight = Color(0xFF1D4ED8),
    accentBlueTint = Color(0x182563EB),
    textPrimary = Color(0xFF111827),
    textSecondary = Color(0xFF4B5563),
    textMuted = Color(0xFF6B7280),
    dangerRed = Color(0xFFDC2626),
    dangerRedTint = Color(0x18DC2626),
    classicListBg = Color(0xFFFFFFFF)
)

/**
 * Tema "Botan": paleta noturna índigo/roxo inspirada na mascote chibi da Botan
 * e no banner do Botan Drive (ciano turquesa, rosa e dourado da lua).
 */
val BotanNightPalette = BotanPalette(
    isLight = false,
    bgGraphite = Color(0xFF0E102B),
    surfaceCard = Color(0xFF181A3F),
    surfaceElevated = Color(0xFF212454),
    borderSubtle = Color(0xFF343875),
    dividerSubtle = Color(0xFF2C2F66),
    accentBlue = Color(0xFF22D3EE),
    accentBlueLight = Color(0xFF67E8F9),
    accentBlueTint = Color(0x2922D3EE),
    textPrimary = Color(0xFFF8FAFF),
    textSecondary = Color(0xFFB8BCE3),
    textMuted = Color(0xFF8C90C4),
    dangerRed = Color(0xFFFB7185),
    dangerRedTint = Color(0x24FB7185),
    classicListBg = Color(0xFF12143A),
    onAccent = Color(0xFF0B0D26),
    accentPink = Color(0xFFF472B6),
    accentGold = Color(0xFFFDE68A)
)

val LocalBotanPalette = staticCompositionLocalOf { DarkBotanPalette }

object BotanColors {
    val isLight: Boolean
        @Composable @ReadOnlyComposable get() = LocalBotanPalette.current.isLight
    val BgGraphite: Color
        @Composable @ReadOnlyComposable get() = LocalBotanPalette.current.bgGraphite
    val SurfaceCard: Color
        @Composable @ReadOnlyComposable get() = LocalBotanPalette.current.surfaceCard
    val SurfaceElevated: Color
        @Composable @ReadOnlyComposable get() = LocalBotanPalette.current.surfaceElevated
    val BorderSubtle: Color
        @Composable @ReadOnlyComposable get() = LocalBotanPalette.current.borderSubtle
    val DividerSubtle: Color
        @Composable @ReadOnlyComposable get() = LocalBotanPalette.current.dividerSubtle
    val AccentBlue: Color
        @Composable @ReadOnlyComposable get() = LocalBotanPalette.current.accentBlue
    val AccentBlueLight: Color
        @Composable @ReadOnlyComposable get() = LocalBotanPalette.current.accentBlueLight
    val AccentBlueTint: Color
        @Composable @ReadOnlyComposable get() = LocalBotanPalette.current.accentBlueTint
    val TextPrimary: Color
        @Composable @ReadOnlyComposable get() = LocalBotanPalette.current.textPrimary
    val TextSecondary: Color
        @Composable @ReadOnlyComposable get() = LocalBotanPalette.current.textSecondary
    val TextMuted: Color
        @Composable @ReadOnlyComposable get() = LocalBotanPalette.current.textMuted
    val DangerRed: Color
        @Composable @ReadOnlyComposable get() = LocalBotanPalette.current.dangerRed
    val DangerRedTint: Color
        @Composable @ReadOnlyComposable get() = LocalBotanPalette.current.dangerRedTint
    val ClassicListBg: Color
        @Composable @ReadOnlyComposable get() = LocalBotanPalette.current.classicListBg
    val OnAccent: Color
        @Composable @ReadOnlyComposable get() = LocalBotanPalette.current.onAccent
    val AccentPink: Color
        @Composable @ReadOnlyComposable get() = LocalBotanPalette.current.accentPink
    val AccentGold: Color
        @Composable @ReadOnlyComposable get() = LocalBotanPalette.current.accentGold

    // Subtle, harmonious category accents (clear on both Dark and Light)
    val CatImage = Color(0xFF3B82F6)
    val CatVideo = Color(0xFFA855F7)
    val CatAudio = Color(0xFFEC4899)
    val CatDocument = Color(0xFFD97706)
    val CatApk = Color(0xFF0D9488)
    val CatArchive = Color(0xFFEA580C)
    val CatFolder = Color(0xFF0284C7)
    val CatOther = Color(0xFF64748B)

    // Classic PC yellow/golden folder tones (inspired by desktop file managers)
    val ClassicFolderBack = Color(0xFFD49735)
    val ClassicFolderFront = Color(0xFFE7B355)
    val ClassicFolderHighlight = Color(0xFFF3C874)
}

private val BotanNightScheme = darkColorScheme(
    primary = BotanNightPalette.accentBlue,
    onPrimary = BotanNightPalette.onAccent,
    primaryContainer = Color(0xFF164E63),
    onPrimaryContainer = BotanNightPalette.accentBlueLight,
    secondary = BotanNightPalette.accentPink,
    onSecondary = BotanNightPalette.onAccent,
    tertiary = BotanNightPalette.accentGold,
    onTertiary = BotanNightPalette.onAccent,
    background = BotanNightPalette.bgGraphite,
    onBackground = BotanNightPalette.textPrimary,
    surface = BotanNightPalette.surfaceCard,
    onSurface = BotanNightPalette.textPrimary,
    surfaceVariant = BotanNightPalette.surfaceElevated,
    onSurfaceVariant = BotanNightPalette.textSecondary,
    outline = BotanNightPalette.borderSubtle,
    outlineVariant = BotanNightPalette.borderSubtle,
    error = BotanNightPalette.dangerRed,
    onError = BotanNightPalette.onAccent
)

private val BotanDarkScheme = darkColorScheme(
    primary = DarkBotanPalette.accentBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1E3A5F),
    onPrimaryContainer = DarkBotanPalette.accentBlueLight,
    secondary = DarkBotanPalette.accentBlueLight,
    onSecondary = DarkBotanPalette.bgGraphite,
    background = DarkBotanPalette.bgGraphite,
    onBackground = DarkBotanPalette.textPrimary,
    surface = DarkBotanPalette.surfaceCard,
    onSurface = DarkBotanPalette.textPrimary,
    surfaceVariant = DarkBotanPalette.surfaceElevated,
    onSurfaceVariant = DarkBotanPalette.textSecondary,
    outline = DarkBotanPalette.borderSubtle,
    outlineVariant = DarkBotanPalette.borderSubtle,
    error = DarkBotanPalette.dangerRed,
    onError = Color.White
)

private val BotanLightScheme = lightColorScheme(
    primary = LightBotanPalette.accentBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = LightBotanPalette.accentBlueLight,
    secondary = LightBotanPalette.accentBlueLight,
    onSecondary = Color.White,
    background = LightBotanPalette.bgGraphite,
    onBackground = LightBotanPalette.textPrimary,
    surface = LightBotanPalette.surfaceCard,
    onSurface = LightBotanPalette.textPrimary,
    surfaceVariant = LightBotanPalette.surfaceElevated,
    onSurfaceVariant = LightBotanPalette.textSecondary,
    outline = LightBotanPalette.borderSubtle,
    outlineVariant = LightBotanPalette.dividerSubtle,
    error = LightBotanPalette.dangerRed,
    onError = Color.White
)

private val BotanTypography = Typography(
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun resolveIsLightTheme(themeMode: AppThemeMode): Boolean = when (themeMode) {
    AppThemeMode.DARK -> false
    AppThemeMode.LIGHT -> true
    AppThemeMode.SYSTEM -> !isSystemInDarkTheme()
    AppThemeMode.BOTAN -> false
}

@Composable
fun BotanFilesTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isLight = resolveIsLightTheme(themeMode)
    val palette = when {
        themeMode == AppThemeMode.BOTAN -> BotanNightPalette
        isLight -> LightBotanPalette
        else -> DarkBotanPalette
    }
    val colorScheme = when {
        themeMode == AppThemeMode.BOTAN -> BotanNightScheme
        isLight -> BotanLightScheme
        else -> BotanDarkScheme
    }

    CompositionLocalProvider(LocalBotanPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BotanTypography,
            content = content
        )
    }
}
