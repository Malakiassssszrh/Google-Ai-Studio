package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class PortalExtendedColors(
    val inputBackground: Color,
    val surfaceElevated: Color,
    val primaryBorder: Color,
    val textMuted: Color,
    val outlineStrong: Color,
    val success: Color,
    val successContainer: Color,
    val successBorder: Color,
    val warning: Color,
    val warningContainer: Color,
    val warningBorder: Color,
    val danger: Color,
    val dangerContainer: Color,
    val dangerBorder: Color,
    val chatSentContainer: Color,
    val chatSentContent: Color,
    val chatReceivedContainer: Color,
    val chatReceivedContent: Color
)

private val LightExtendedColors = PortalExtendedColors(
    inputBackground = LightSurfaceVariant,
    surfaceElevated = LightSurfaceElevated,
    primaryBorder = LightPrimaryBorder,
    textMuted = LightTextMuted,
    outlineStrong = LightOutlineStrong,
    success = LightSuccess,
    successContainer = LightSuccessContainer,
    successBorder = LightSuccessBorder,
    warning = LightWarning,
    warningContainer = LightWarningContainer,
    warningBorder = LightWarningBorder,
    danger = LightDanger,
    dangerContainer = LightDangerContainer,
    dangerBorder = LightDangerBorder,
    chatSentContainer = LightChatSentContainer,
    chatSentContent = LightChatSentContent,
    chatReceivedContainer = LightChatReceivedContainer,
    chatReceivedContent = LightChatReceivedContent
)

private val DarkExtendedColors = PortalExtendedColors(
    inputBackground = DarkSurfaceVariant,
    surfaceElevated = DarkSurfaceElevated,
    primaryBorder = DarkPrimaryBorder,
    textMuted = DarkTextMuted,
    outlineStrong = DarkOutlineStrong,
    success = DarkSuccess,
    successContainer = DarkSuccessContainer,
    successBorder = DarkSuccessBorder,
    warning = DarkWarning,
    warningContainer = DarkWarningContainer,
    warningBorder = DarkWarningBorder,
    danger = DarkDanger,
    dangerContainer = DarkDangerContainer,
    dangerBorder = DarkDangerBorder,
    chatSentContainer = DarkChatSentContainer,
    chatSentContent = DarkChatSentContent,
    chatReceivedContainer = DarkChatReceivedContainer,
    chatReceivedContent = DarkChatReceivedContent
)

val LocalPortalColors = staticCompositionLocalOf { LightExtendedColors }

private val LightPortalColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightPrimary,
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightSecondary,
    tertiary = LightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightTertiary,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    outlineVariant = LightOutlineStrong,
    error = LightDanger,
    onError = Color.White,
    errorContainer = LightDangerContainer,
    onErrorContainer = LightDanger
)

private val DarkPortalColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = Color(0xFF0E1233),
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = DarkSecondary,
    onSecondary = Color(0xFF1F0C42),
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = DarkTertiary,
    onTertiary = Color(0xFF072336),
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = Color(0xFFBAE6FD),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = DarkOutlineStrong,
    error = DarkDanger,
    onError = Color(0xFF3B090C),
    errorContainer = DarkDangerContainer,
    onErrorContainer = Color(0xFFFECACA)
)

private val PortalShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun Portal6DTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkPortalColorScheme else LightPortalColorScheme
    val extended = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalPortalColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PortalTypography,
            shapes = PortalShapes,
            content = content
        )
    }
}
