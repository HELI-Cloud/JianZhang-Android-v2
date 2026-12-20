package com.jianzhang.core.designsystem

import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Stable hues identified by the glyph key, not the user's current sort order. */
enum class CategoryTone(val lightInk: Color, val darkInk: Color) {
    Orange(Color(0xFFD75800), Color(0xFFFFBA8D)),
    Rose(Color(0xFFDF2471), Color(0xFFFFADD2)),
    Blue(Color(0xFF0066ED), Color(0xFF9CC9FF)),
    Violet(Color(0xFF7D40E8), Color(0xFFD2BBFF)),
    Green(Color(0xFF008948), Color(0xFF9EE0AA)),
    Teal(Color(0xFF007F98), Color(0xFF88E1E3)),
    Red(Color(0xFFD52940), Color(0xFFFFAFB5)),
    Gold(Color(0xFFA76900), Color(0xFFFFD67D)),
    Slate(Color(0xFF495A72), Color(0xFFBCCBE0)),
    ;

    fun ink(dark: Boolean): Color = if (dark) darkInk else lightInk

    fun tint(dark: Boolean): Color = ink(dark).copy(alpha = if (dark) .18f else .10f)
}

/** Android translation of DESIGN.md. The selected PingFang face is applied in JzTheme. */
object AtlasTokens {
    val blue = Color(0xFF007AFF)
    // Reserve the exact map/chart blue; use a darker tone for small text on a light sheet.
    val linkLight = Color(0xFF005FD7)
    val linkDark = Color(0xFF64B4FF)
    val live = Color(0xFF30B45A)
    val navy = listOf(Color(0xFF1A1F6E), Color(0xFF2A1E8C))
    val crimson = listOf(Color(0xFFB3122E), Color(0xFF7E0C22))
    val teal = listOf(Color(0xFF0E6B6B), Color(0xFF0A4C57))
    val avatar = listOf(Color(0xFFC9CDD3), Color(0xFF9EA4AC))
    val avatarInk = Color(0xFF2B303B)
    val documentInk = Color.White
    val documentLabel = Color.White.copy(alpha = .72f)
    val documentCaption = Color.White.copy(alpha = .62f)
    val documentInset = Color.White.copy(alpha = .10f)
    val documentHairline = Color.White.copy(alpha = .16f)

    data class Terrain(
        val sea: Color, val deep: Color, val shelf: Color, val shore: Color,
        val land: Color, val river: Color, val grain: List<Color>,
    )

    val lightTerrain = Terrain(
        Color(0xFF2B5868), Color(0xFF1E4251), Color(0xFF4F8C8E), Color(0xFF6FA6A0),
        Color(0xFF5C7A3C), Color(0xFF2F5F73), listOf(Color(0xFF6E8B47), Color(0xFF4B6532),
            Color(0xFF7F8A52), Color(0xFF3F5A2E), Color(0xFF8C8A5E), Color(0xFF9A9168)),
    )
    val darkTerrain = Terrain(
        Color(0xFF183A47), Color(0xFF0F2731), Color(0xFF2F6668), Color(0xFF4D827E),
        Color(0xFF3E5629), Color(0xFF254D5F), listOf(Color(0xFF4D6337), Color(0xFF374727),
            Color(0xFF5A6640), Color(0xFF303F25), Color(0xFF606044), Color(0xFF6B664C)),
    )

    val light = JzColors(
        bg = Color(0xFFF2F3FA), surface = Color.White, surfaceRaised = Color(0xFFF1F1F4),
        track = Color(0xFFE6E6EB), ink = Color(0xFF0B0B0F), ink2 = Color(0xFF565D70),
        ink3 = Color(0xFF62697C), line = Color(0xFFE6E6EB), lineHard = Color(0xFFA2A2AA),
        accent = linkLight, onAccent = Color.White, income = teal.first(), expense = crimson.first(),
        action = Color(0xFF0069F5), onAction = Color.White, selection = Color(0xFFE2ECFF),
        ruler = blue, isDark = false,
    )
    val dark = JzColors(
        bg = Color(0xFF111114), surface = Color(0xFF1C1C21), surfaceRaised = Color(0xFF222228),
        track = Color(0xFF2C2C33), ink = Color(0xFFF5F5F7), ink2 = Color(0xFF9A9AA3),
        ink3 = Color(0xFF85858F), line = Color(0xFF2C2C33), lineHard = Color(0xFF62626B),
        accent = linkDark, onAccent = Color(0xFF111114), income = Color(0xFF78CFC6),
        expense = Color(0xFFFF99A9), action = linkDark, onAction = Color(0xFF111114),
        selection = Color(0xFF303039), ruler = blue, isDark = true,
    )
    val tabLight = Color(0xFFFBFCFF)
    val tabDark = Color(0xFF1E1E24)
    val controlLight = Color.White
    val controlDark = Color(0xFF2A2A30)
    const val tabOpacity = .85f
    const val controlLightOpacity = .55f
    const val controlDarkOpacity = .70f
    const val condensed = 1f

    val gutter = 16.dp
    val textInset = 20.dp
    val chipRadius = 12.dp
    val tileRadius = 14.dp
    val controlRadius = 16.dp
    val passportRadius = 18.dp
    val sheetRadius = 22.dp
    val sheetOverlap = 62.dp
    val passportPadding = 20.dp
    val cardPadding = 16.dp
    val rowPadding = 11.dp
    val sectionGap = 18.dp
    val tabHeight = 62.dp
    val tabClearance = 130.dp
    val touchTarget = 48.dp
    val avatarSize = 46.dp
    val glassShadow = 12.dp
    val sheetShadow = 10.dp
    val pill = RoundedCornerShape(50)
    val chipShape = RoundedCornerShape(chipRadius)
    val tileShape = RoundedCornerShape(tileRadius)
    val cardShape = RoundedCornerShape(controlRadius)
    val passportShape = RoundedCornerShape(passportRadius)
    val sheetShape = RoundedCornerShape(topStart = sheetRadius, topEnd = sheetRadius)

    fun canopy(width: Dp, detail: Boolean): Dp = when {
        detail && width <= 375.dp -> 294.dp
        detail -> 330.dp
        width <= 375.dp -> 320.dp
        width >= 440.dp -> 400.dp
        else -> 372.dp
    }

    /** Keep a useful sheet area in landscape or above an open keyboard. */
    fun canopy(width: Dp, height: Dp, detail: Boolean): Dp =
        canopy(width, detail).coerceAtMost(height * .75f)

    fun sheetLead(canopy: Dp, statusBar: Dp): Dp =
        (canopy - sheetOverlap - statusBar).coerceAtLeast(0.dp)

    fun figure(style: TextStyle): TextStyle = style.copy(
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
        textGeometricTransform = TextGeometricTransform(scaleX = condensed),
    )

    private fun style(
        size: TextUnit,
        line: TextUnit,
        weight: FontWeight = FontWeight.Normal,
        tracking: TextUnit = 0.sp,
    ) = TextStyle(fontSize = size, lineHeight = line, fontWeight = weight, letterSpacing = tracking)

    val rootTitle = style(34.sp, 38.sp, FontWeight.Bold, (-.4).sp)
    val compactTitle = style(31.sp, 35.sp, FontWeight.Bold, (-.4).sp)
    val detailTitle = style(19.sp, 25.sp, FontWeight.Bold, (-.4).sp)
    val passportTitle = style(23.sp, 26.sp, FontWeight.Medium, 1.1.sp)
        .copy(textGeometricTransform = TextGeometricTransform(scaleX = condensed))
    val passportFigure = figure(style(36.sp, 38.sp))
    val compactFigure = figure(style(32.sp, 35.sp))
    val microCaps = style(13.sp, 16.sp, FontWeight.Medium, 1.3.sp)
        .copy(textGeometricTransform = TextGeometricTransform(scaleX = condensed))
    val mapLabel = style(12.5.sp, 14.sp, FontWeight.SemiBold)
    val mapRegion = style(10.sp, 12.sp, FontWeight.SemiBold, 2.sp)
    val tabLabel = style(11.5.sp, 14.sp, FontWeight.Medium)
    val chipText = style(16.sp, 20.sp)
    val typography = Typography(
        displayLarge = figure(style(44.sp, 52.sp)),
        displayMedium = passportFigure,
        displaySmall = figure(style(28.sp, 32.sp)),
        headlineLarge = rootTitle,
        headlineMedium = style(20.sp, 24.sp, FontWeight.Bold),
        headlineSmall = detailTitle,
        titleLarge = style(17.sp, 21.sp, FontWeight.SemiBold),
        titleMedium = style(16.sp, 20.sp, FontWeight.SemiBold),
        titleSmall = style(14.5.sp, 19.sp, FontWeight.Medium),
        bodyLarge = style(16.sp, 22.sp),
        bodyMedium = style(14.5.sp, 19.sp),
        bodySmall = style(13.5.sp, 18.sp),
        labelLarge = style(14.sp, 18.sp, FontWeight.Medium),
        labelMedium = tabLabel,
        labelSmall = style(12.sp, 16.sp, FontWeight.Medium),
    )
    val shapes = Shapes(
        extraSmall = chipShape, small = chipShape, medium = tileShape,
        large = cardShape, extraLarge = passportShape,
    )
}
