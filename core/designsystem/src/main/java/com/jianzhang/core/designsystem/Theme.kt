package com.jianzhang.core.designsystem

import android.graphics.Typeface
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

@Immutable
data class JzColors(
    val bg: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val track: Color,
    val ink: Color,
    val ink2: Color,
    val ink3: Color,
    val line: Color,
    val lineHard: Color,
    val accent: Color,
    val onAccent: Color,
    val income: Color,
    val expense: Color,
    val action: Color,
    val onAction: Color,
    val selection: Color,
    val ruler: Color,
    val isDark: Boolean,
)

val DarkJzColors = AtlasTokens.dark
val LightJzColors = AtlasTokens.light

val PaperColors = LightJzColors.copy(
    bg = Color(0xFFF8EEDC), surface = Color(0xFFFFF8EB), surfaceRaised = Color(0xFFFBF2E0),
    ink = Color(0xFF382516), ink2 = Color(0xFF695337), ink3 = Color(0xFF806849),
    accent = Color(0xFF626327), action = Color(0xFF65652B), selection = Color(0xFFEAE3BD),
    line = Color(0xFFDCCEB1), lineHard = Color(0xFFBCA77E), track = Color(0xFFEEE1C8),
    income = Color(0xFF44602B), expense = Color(0xFFAB4129), ruler = Color(0xFF826743),
)
val LocalJzColors = staticCompositionLocalOf { DarkJzColors }
private val LocalJzFont = staticCompositionLocalOf<FontFamily> { FontFamily.Default }

@Immutable
data class JzSpacing(
    val xs: androidx.compose.ui.unit.Dp = 4.dp,
    val sm: androidx.compose.ui.unit.Dp = 8.dp,
    val md: androidx.compose.ui.unit.Dp = 12.dp,
    val lg: androidx.compose.ui.unit.Dp = 16.dp,
    val xl: androidx.compose.ui.unit.Dp = 24.dp,
    val xxl: androidx.compose.ui.unit.Dp = 32.dp,
    val page: androidx.compose.ui.unit.Dp = AtlasTokens.gutter,
)

val LocalJzSpacing = staticCompositionLocalOf { JzSpacing() }

private fun Typography.withTypeface(family: FontFamily): Typography = copy(
    displayLarge = displayLarge.copy(fontFamily = family),
    displayMedium = displayMedium.copy(fontFamily = family),
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineLarge = headlineLarge.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = family),
    labelMedium = labelMedium.copy(fontFamily = family),
    labelSmall = labelSmall.copy(fontFamily = family),
)

@Composable
fun JzTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    typeface: Typeface? = null,
    paper: Boolean = false,
    content: @Composable () -> Unit,
) {
    val family = remember(typeface, paper) { typeface?.let { FontFamily(it) } ?: if (paper) FontFamily.Serif else FontFamily.Default }
    val typography = remember(family) { AtlasTokens.typography.withTypeface(family) }
    val colors = if (paper) PaperColors else if (darkTheme) DarkJzColors else LightJzColors
    val material = if (darkTheme) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            background = colors.bg,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.selection,
            onSurfaceVariant = colors.ink2,
            primaryContainer = colors.action,
            onPrimaryContainer = colors.onAction,
            outline = colors.lineHard,
            outlineVariant = colors.line,
            error = colors.expense,
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            background = colors.bg,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.selection,
            onSurfaceVariant = colors.ink2,
            primaryContainer = colors.action,
            onPrimaryContainer = colors.onAction,
            outline = colors.lineHard,
            outlineVariant = colors.line,
            error = colors.expense,
        )
    }
    CompositionLocalProvider(
        LocalJzColors provides colors,
        androidx.compose.material3.LocalContentColor provides colors.ink,
        LocalJzFont provides family,
        LocalJzSpacing provides JzSpacing(),
    ) {
        MaterialTheme(
            colorScheme = material,
            typography = typography,
            shapes = AtlasTokens.shapes.copy(
                extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(
                    when { paper -> 10.dp; darkTheme -> 20.dp; else -> 30.dp }
                )
            ),
            content = content,
        )
    }
}

object Jz {
    val fontFamily: FontFamily @Composable get() = LocalJzFont.current
    val colors: JzColors @Composable get() = LocalJzColors.current
    val space: JzSpacing @Composable get() = LocalJzSpacing.current
}
