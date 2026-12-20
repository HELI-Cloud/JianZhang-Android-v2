package com.jianzhang.feature.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jianzhang.core.common.Dates
import com.jianzhang.core.data.LedgerRepository
import com.jianzhang.core.model.CategoryTotal
import com.jianzhang.core.model.DailyTotal
import com.jianzhang.core.model.MonthAggregate
import com.jianzhang.core.model.MonthSummary
import com.jianzhang.core.model.Tag
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import javax.inject.Inject

enum class StatsRange(val label: String) {
    WEEK("本周"),
    MONTH("本月"),
    THREE_MONTHS("近 3 月"),
    TWELVE_MONTHS("近 12 月"),
    YEAR("本年"),
    CUSTOM("自定义"),
}

data class StatsUiState(
    val range: StatsRange = StatsRange.MONTH,
    val start: LocalDate = LocalDate.now().withDayOfMonth(1),
    val end: LocalDate = LocalDate.now(),
    val summary: MonthSummary = MonthSummary(YearMonth.now(), 0, 0),
    val categories: List<CategoryTotal> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val selectedTagId: Long? = null,
    val daily: List<DailyTotal> = emptyList(),
    val months: List<MonthAggregate> = emptyList(),
    val previousExpense: Long = 0,
    val yearAgoExpense: Long = 0,
    val loading: Boolean = true,
) {
    val expenseMom: Double? get() = if (previousExpense <= 0) null else (summary.expenseCents - previousExpense).toDouble() / previousExpense
    val expenseYoy: Double? get() = if (yearAgoExpense <= 0) null else (summary.expenseCents - yearAgoExpense).toDouble() / yearAgoExpense
}

private data class StatsQuery(val range: StatsRange, val tagId: Long?, val customStart: LocalDate, val customEnd: LocalDate)
private data class CoreStats(
    val summary: MonthSummary,
    val categories: List<CategoryTotal>,
    val tags: List<Tag>,
    val daily: List<DailyTotal>,
    val months: List<MonthAggregate>,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel @Inject constructor(
    @com.jianzhang.core.data.ForegroundLedger private val repository: LedgerRepository,
) : ViewModel() {
    private val range = MutableStateFlow(StatsRange.MONTH)
    private val tagId = MutableStateFlow<Long?>(null)
    private val customStart = MutableStateFlow(LocalDate.now().withDayOfMonth(1))
    private val customEnd = MutableStateFlow(LocalDate.now())

    val state = combine(range, tagId, customStart, customEnd) { r, t, s, e -> StatsQuery(r, t, s, e) }
        .flatMapLatest { query ->
            val (start, end) = bounds(query)
            val (prevStart, prevEnd) = previousBounds(start, end)
            val (yearStart, yearEnd) = yearAgoBounds(start, end)
            val summaryFlow = if (query.tagId == null) {
                repository.observeRangeSums(Dates.iso(start), Dates.iso(end.plusDays(1)))
            } else {
                repository.observeTagSummary(Dates.iso(start), Dates.iso(end.plusDays(1)), query.tagId)
            }
            val categoryFlow = if (query.tagId == null) {
                repository.observeCategoryTotals(Dates.iso(start), Dates.iso(end.plusDays(1)))
            } else {
                repository.observeTagCategoryTotals(Dates.iso(start), Dates.iso(end.plusDays(1)), tagId = query.tagId)
            }
            val core = combine(
                summaryFlow,
                categoryFlow,
                repository.tags,
                repository.observeDailySums(Dates.iso(start), Dates.iso(end.plusDays(1))),
                repository.observeMonthlyAggregates(
                    Dates.iso(start.withDayOfMonth(1)),
                    Dates.iso(end.withDayOfMonth(1).plusMonths(1)),
                ).map { values -> fillMonthlyRange(start, end, values) },
            ) { summary, categories, tags, daily, months ->
                CoreStats(summary, categories, tags, daily, months)
            }
            val previous = repository.observeRangeSums(Dates.iso(prevStart), Dates.iso(prevEnd.plusDays(1)))
            val yearAgo = repository.observeRangeSums(Dates.iso(yearStart), Dates.iso(yearEnd.plusDays(1)))
            combine(core, previous, yearAgo) { c, p, y ->
                StatsUiState(
                    range = query.range,
                    start = start,
                    end = end,
                    summary = c.summary,
                    categories = c.categories,
                    tags = c.tags,
                    selectedTagId = query.tagId,
                    daily = c.daily,
                    months = c.months,
                    previousExpense = p.expenseCents,
                    yearAgoExpense = y.expenseCents,
                    loading = false,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    fun selectRange(value: StatsRange) { range.value = value }

    fun selectTag(id: Long?) { tagId.value = id }

    fun setCustom(start: LocalDate, end: LocalDate) {
        if (start.isAfter(end)) return
        customStart.value = start
        customEnd.value = end
        range.value = StatsRange.CUSTOM
    }

    private fun bounds(query: StatsQuery): Pair<LocalDate, LocalDate> {
        val today = LocalDate.now()
        return when (query.range) {
            StatsRange.WEEK -> today.minusDays(today.dayOfWeek.value.toLong()-1) to today
            StatsRange.MONTH -> YearMonth.from(today).atDay(1) to today
            StatsRange.THREE_MONTHS -> YearMonth.from(today).minusMonths(2).atDay(1) to today
            StatsRange.TWELVE_MONTHS -> YearMonth.from(today).minusMonths(11).atDay(1) to today
            StatsRange.YEAR -> today.withDayOfYear(1) to today
            StatsRange.CUSTOM -> query.customStart to query.customEnd
        }
    }

}

internal fun previousBounds(start: LocalDate, end: LocalDate): Pair<LocalDate, LocalDate> =
    equalLengthShiftedBounds(start, end) { it.minusMonths(1) }

internal fun yearAgoBounds(start: LocalDate, end: LocalDate): Pair<LocalDate, LocalDate> =
    equalLengthShiftedBounds(start, end) { it.minusYears(1) }

private fun equalLengthShiftedBounds(
    start: LocalDate,
    end: LocalDate,
    shiftEnd: (LocalDate) -> LocalDate,
): Pair<LocalDate, LocalDate> {
    val length = ChronoUnit.DAYS.between(start, end) + 1
    val shiftedEnd = shiftEnd(end)
    return shiftedEnd.minusDays(length - 1) to shiftedEnd
}

private fun fillMonthlyRange(
    start: LocalDate,
    end: LocalDate,
    values: List<MonthAggregate>,
): List<MonthAggregate> {
    val byMonth = values.associateBy { it.month }
    val first = YearMonth.from(start)
    val last = YearMonth.from(end)
    val out = mutableListOf<MonthAggregate>()
    var month = first
    while (!month.isAfter(last)) {
        out += byMonth[month] ?: MonthAggregate(month, incomeCents = 0, expenseCents = 0)
        month = month.plusMonths(1)
    }
    return out
}
