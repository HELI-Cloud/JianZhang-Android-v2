package com.jianzhang.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AtlasTokensTest {
    @Test
    fun standardAndCompactPhonesKeepTheSpecifiedOverlap() {
        assertEquals(320.dp, AtlasTokens.canopy(360.dp, 780.dp, detail = false))
        assertEquals(372.dp, AtlasTokens.canopy(402.dp, 874.dp, detail = false))
        assertEquals(400.dp, AtlasTokens.canopy(440.dp, 956.dp, detail = false))
        assertEquals(330.dp, AtlasTokens.canopy(402.dp, 874.dp, detail = true))
        assertEquals(286.dp, AtlasTokens.sheetLead(372.dp, 24.dp))
    }

    @Test
    fun sheetNeverUsesANegativeLeadingSpacer() {
        val canopy = AtlasTokens.canopy(700.dp, 240.dp, detail = false)
        assertEquals(180.dp, canopy)
        assertEquals(94.dp, AtlasTokens.sheetLead(canopy, 24.dp))
        assertEquals(0.dp, AtlasTokens.sheetLead(40.dp, 24.dp))
    }

    @Test
    fun smallTextAndActionsAreLegibleOnSheetAndWells() {
        for (theme in listOf(AtlasTokens.light, AtlasTokens.dark)) {
            for (surface in listOf(theme.bg, theme.surface)) {
                assertTrue(contrast(theme.ink, surface) >= 4.5)
                assertTrue(contrast(theme.ink2, surface) >= 4.5)
                assertTrue(contrast(theme.accent, surface) >= 4.5)
            }
        }
        assertEquals(FontWeight.Bold, AtlasTokens.passportFigure.fontWeight)
        assertEquals(AtlasTokens.condensed, AtlasTokens.passportFigure.textGeometricTransform?.scaleX)
    }

    @Test
    fun categoryTonesDistinguishCommonExpensesAndKeepContrast() {
        val keys = listOf("utensils", "shopping-bag", "car", "home", "gamepad-2", "heart-pulse",
            "graduation-cap", "gift", "more-horizontal")
        assertEquals(keys.size, keys.map { categoryGlyph(it).tone }.toSet().size)
        assertEquals(CategoryTone.Slate, categoryGlyph("removed-icon").tone)
        for (colors in listOf(AtlasTokens.light, AtlasTokens.dark)) {
            for (tone in CategoryTone.entries) {
                val backdrop = tone.tint(colors.isDark).compositeOver(colors.surface)
                assertTrue(tone.name, contrast(tone.ink(colors.isDark), backdrop) >= 3f)
            }
        }
    }

    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance()
        val y = b.luminance()
        return (maxOf(x, y) + .05f) / (minOf(x, y) + .05f)
    }
}
