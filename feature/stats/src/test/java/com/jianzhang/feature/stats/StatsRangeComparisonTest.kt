package com.jianzhang.feature.stats

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import org.junit.Test

class StatsRangeComparisonTest {
    @Test
    fun `month comparison keeps the selected interval length`() {
        val start = LocalDate.of(2026, 3, 1)
        val end = LocalDate.of(2026, 3, 31)

        val (previousStart, previousEnd) = previousBounds(start, end)

        assertThat(previousStart).isEqualTo(LocalDate.of(2026, 1, 29))
        assertThat(previousEnd).isEqualTo(LocalDate.of(2026, 2, 28))
        assertThat(ChronoUnit.DAYS.between(previousStart, previousEnd))
            .isEqualTo(ChronoUnit.DAYS.between(start, end))
    }

    @Test
    fun `year comparison keeps a custom range length`() {
        val start = LocalDate.of(2026, 5, 10)
        val end = LocalDate.of(2026, 6, 20)

        val (yearStart, yearEnd) = yearAgoBounds(start, end)

        assertThat(yearStart).isEqualTo(LocalDate.of(2025, 5, 10))
        assertThat(yearEnd).isEqualTo(LocalDate.of(2025, 6, 20))
        assertThat(ChronoUnit.DAYS.between(yearStart, yearEnd))
            .isEqualTo(ChronoUnit.DAYS.between(start, end))
    }
}
