package com.jianzhang.feature.ledger

import com.jianzhang.core.common.Dates
import java.time.LocalDate
import java.time.YearMonth

internal data class LedgerPeriod(val month: YearMonth, val day: LocalDate? = null) {
    init { require(day == null || YearMonth.from(day) == month) }

    fun bounds(): Pair<String, String> = if (day == null) Dates.monthRange(month)
        else Dates.iso(day) to Dates.iso(day.plusDays(1))

    fun weeks(): List<List<LocalDate?>> {
        val offset = month.atDay(1).dayOfWeek.value - 1
        val cells = (offset + month.lengthOfMonth() + 6) / 7 * 7
        return List(cells) { i ->
            (i - offset + 1).takeIf { it in 1..month.lengthOfMonth() }?.let(month::atDay)
        }.chunked(7)
    }
}
