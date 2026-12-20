package com.jianzhang.feature.overview

import com.jianzhang.core.model.MonthAggregate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class CashFlowWindowTest {
    @Test
    fun fillsMissingMonthsAcrossYearBoundaryWithoutShiftingData() {
        val december = MonthAggregate(YearMonth.of(2025, 12), 120_000L, 20_000L)
        val february = MonthAggregate(YearMonth.of(2026, 2), 0L, 3_500L)
        val outOfRange = MonthAggregate(YearMonth.of(2026, 3), 1L, 1L)
        val series = cashFlowWindow(february.month, listOf(outOfRange, february, december))

        assertEquals((5L downTo 0L).map { february.month.minusMonths(it) }, series.map { it.month })
        assertEquals(december, series[3])
        assertEquals(MonthAggregate(YearMonth.of(2026, 1), 0L, 0L), series[4])
        assertEquals(february, series.last())
    }

    @Test
    fun anEmptyLedgerContainsSixZeroMonths() {
        val end = YearMonth.of(2026, 12)
        val series = cashFlowWindow(end, emptyList())
        assertEquals(6, series.size)
        assertEquals(end, series.last().month)
        assertEquals(0L, series.sumOf { it.incomeCents + it.expenseCents })
    }
}
