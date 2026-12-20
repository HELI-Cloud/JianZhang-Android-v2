package com.jianzhang.core.data

import com.jianzhang.core.model.AppTypeface
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayOutputStream

class SfntFontImportTest {
    // Fake SFNT container; actual glyph parsing is handled separately by Android.
    private fun container() = ByteArray(96).apply { this[1] = 1; this[5] = 1 }

    @Test
    fun copiesFontExactlyAtTheLimit() {
        val input = container()
        val output = ByteArrayOutputStream()
        copySfntFont(input.inputStream(), output, maxBytes = input.size)
        assertArrayEquals(input, output.toByteArray())
    }

    @Test
    fun acceptsOpenTypeCffRegardlessOfFilename() {
        val input = container()
        "OTTO".toByteArray(Charsets.US_ASCII).copyInto(input)
        val output = ByteArrayOutputStream()
        copySfntFont(input.inputStream(), output)
        assertArrayEquals(input, output.toByteArray())
    }

    @Test
    fun rejectsOversizedBeforeWritingExcess() {
        val output = ByteArrayOutputStream()
        assertThrows(IllegalArgumentException::class.java) {
            copySfntFont(container().inputStream(), output, maxBytes = 40)
        }
        assertEquals(12, output.size())
    }

    @Test
    fun rejectsWrongFormatAndTruncatedTable() {
        for (bytes in listOf("not a TrueType font".toByteArray(), container().copyOf(7), container().copyOf(20))) {
            assertThrows(IllegalArgumentException::class.java) {
                copySfntFont(bytes.inputStream(), ByteArrayOutputStream())
            }
        }
    }

    @Test
    fun personalDefaultDoesNotOverrideExplicitSystemSelection() {
        assertEquals(AppTypeface.LOCAL, AppTypeface.fromPreference(null, AppTypeface.LOCAL))
        assertEquals(AppTypeface.LOCAL, AppTypeface.fromPreference("default", AppTypeface.LOCAL))
        assertEquals(AppTypeface.SYSTEM, AppTypeface.fromPreference(AppTypeface.SYSTEM.preference, AppTypeface.LOCAL))
    }

    @Test
    fun unknownOrLegacyPreferenceKeepsSystemFont() {
        assertEquals(AppTypeface.SYSTEM, AppTypeface.fromPreference(null))
        assertEquals(AppTypeface.SYSTEM, AppTypeface.fromPreference("default"))
        assertEquals(AppTypeface.SYSTEM, AppTypeface.fromPreference("mono"))
        assertEquals(AppTypeface.SYSTEM, AppTypeface.fromPreference(AppTypeface.SYSTEM.preference))
        assertEquals(AppTypeface.LOCAL, AppTypeface.fromPreference(AppTypeface.LOCAL.preference))
    }
}
