package com.jianzhang.feature.overview

import com.jianzhang.core.model.MonthAggregate
import java.time.YearMonth

/** Chronological fixed-width series, ending at the selected (possibly historical) month. */
internal fun cashFlowWindow(end: YearMonth, rows: List<MonthAggregate>): List<MonthAggregate> {
    val byMonth = rows.associateBy { it.month }
    return (5L downTo 0L).map { offset ->
        val month = end.minusMonths(offset)
        byMonth[month] ?: MonthAggregate(month, 0, 0)
    }
}
