package com.jianzhang.feature.ledger

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

class LedgerPeriodTest {
    @Test fun calendarHasNoLostOrDuplicatedDates() {
        for (i in 0L until 480L) {
            val month = YearMonth.of(2000, 1).plusMonths(i)
            val weeks = LedgerPeriod(month).weeks()
            weeks.forEach { assertEquals(7, it.size) }
            val grid = weeks.flatten()
            assertEquals(month.atDay(1).dayOfWeek.value - 1, grid.indexOf(month.atDay(1)))
            assertEquals((1..month.lengthOfMonth()).map(month::atDay), grid.filterNotNull())
        }
    }
    @Test fun leapDayEndsAtMarch() {
        val m = YearMonth.of(2024, 2)
        assertEquals("2024-02-29" to "2024-03-01", LedgerPeriod(m, m.atEndOfMonth()).bounds())
    }
    @Test fun decemberEndsAtJanuary() {
        val m = YearMonth.of(2026, 12)
        assertEquals("2026-12-01" to "2027-01-01", LedgerPeriod(m).bounds())
        assertEquals("2026-12-31" to "2027-01-01", LedgerPeriod(m, m.atEndOfMonth()).bounds())
    }
    @Test(expected = IllegalArgumentException::class) fun rejectStaleDay() {
        val m = YearMonth.of(2026, 12)
        LedgerPeriod(m, m.atDay(1).minusDays(1))
    }
}
