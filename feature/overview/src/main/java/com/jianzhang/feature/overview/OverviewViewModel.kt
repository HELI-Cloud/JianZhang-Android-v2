package com.jianzhang.feature.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jianzhang.core.common.Dates
import com.jianzhang.core.data.LedgerRepository
import com.jianzhang.core.model.Budget
import com.jianzhang.core.model.Category
import com.jianzhang.core.model.CategoryTotal
import com.jianzhang.core.model.MonthAggregate
import com.jianzhang.core.model.MonthSummary
import com.jianzhang.core.model.AccountBalance
import com.jianzhang.core.model.TxnWithCategory
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth
import java.time.LocalDate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject

data class BudgetRow(
    val categoryId: Long?,
    val name: String,
    val amountCents: Long,
    val spentCents: Long,
)

data class OverviewUiState(
    val month: YearMonth = YearMonth.now(),
    val accounts: List<AccountBalance> = emptyList(),
    val summary: MonthSummary = MonthSummary(YearMonth.now(), 0, 0),
    val budgetRows: List<BudgetRow> = emptyList(),
    val totalBudgetCents: Long = 0,
    val categoryTotals: List<CategoryTotal> = emptyList(),
    val monthlyTrend: List<MonthAggregate> = emptyList(),
    val monthlyCount: Int = 0,
    val recent: List<TxnWithCategory> = emptyList(),
    val loading: Boolean = true,
) {
    val budgetProgress: Float
        get() = if (totalBudgetCents <= 0) 0f else summary.expenseCents.toFloat() / totalBudgetCents
    val budgetRemaining: Long get() = totalBudgetCents - summary.expenseCents
    val dailyAvailable: Long
        get() = (budgetRemaining / (Dates.daysLeftInMonth() + 1)).coerceAtLeast(0)
}

private data class OverviewCore(
    val accounts: List<AccountBalance>,
    val sums: MonthSummary,
    val budgets: List<Budget>,
    val transactions: List<TxnWithCategory>,
    val categories: List<Category>,
    val categoryTotals: List<CategoryTotal>,
)

private data class OverviewBase(
    val accounts: List<AccountBalance>,
    val sums: MonthSummary,
    val budgets: List<Budget>,
    val transactions: List<TxnWithCategory>,
    val categories: List<Category>,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class OverviewViewModel @Inject constructor(
    @com.jianzhang.core.data.ForegroundLedger private val repository: LedgerRepository,
) : ViewModel() {
    val options = repository.suite.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    val schedule = repository.recurring.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun mode(value: Int) {
        viewModelScope.launch { repository.putOption("home", value.toString()) }
    }

    private val day = MutableStateFlow(LocalDate.now())
    private val monthFlow = day.map { YearMonth.from(it) }.distinctUntilChanged()
    fun selectDay(date: LocalDate) { day.value = date }
    fun refreshCurrentMonth() = selectDay(LocalDate.now())

    // A seven-row recent list cannot describe a busy day. Query the day independently.
    val ticket = day.flatMapLatest { date ->
        repository.observeTransactions(Dates.iso(date), Dates.iso(date.plusDays(1)))
            .map { rows -> date to rows }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val state = monthFlow.flatMapLatest { month ->
        val trendStart = Dates.iso(month.minusMonths(5).atDay(1))
        val trendEnd = Dates.iso(month.plusMonths(1).atDay(1))
        val base = combine(
            repository.accountBalances,
            repository.observeSums(month),
            repository.observeBudgets(month),
            repository.observeRecent(month, limit = 7),
            repository.categories,
        ) { accounts, sums, budgets, transactions, categories ->
            OverviewBase(accounts, sums, budgets, transactions, categories)
        }
        combine(
            base,
            repository.observeCategoryTotals(month),
        ) { core, categoryTotals ->
            OverviewCore(
                core.accounts,
                core.sums,
                core.budgets,
                core.transactions,
                core.categories,
                categoryTotals,
            )
        }.combine(repository.observeMonthlyAggregates(trendStart, trendEnd)) { core, trendRows ->
            val accounts = core.accounts
            val sums = core.sums
            val budgets = core.budgets
            val transactions = core.transactions
            val categories = core.categories
            val categoryTotals = core.categoryTotals
            val categoryNames = categories.associate { it.id to it.name }
            val totalBudget = budgets.firstOrNull { it.categoryId == null }?.amountCents
                ?: budgets.sumOf { it.amountCents }
            val expenseByCategory = categoryTotals.map {
                it.copy(name = categoryNames[it.categoryId] ?: it.name)
            }.sortedByDescending { it.amountCents }
            val budgetRows = budgets.mapNotNull { budget ->
                if (budget.categoryId == null) null else BudgetRow(
                    categoryId = budget.categoryId,
                    name = categoryNames[budget.categoryId] ?: "未分类",
                    amountCents = budget.amountCents,
                    spentCents = expenseByCategory.firstOrNull { it.categoryId == budget.categoryId }?.amountCents ?: 0,
                )
            }
            OverviewUiState(
                month = month,
                accounts = accounts,
                summary = MonthSummary(month, sums.incomeCents, sums.expenseCents),
                budgetRows = budgetRows,
                totalBudgetCents = totalBudget,
                categoryTotals = expenseByCategory,
                monthlyTrend = cashFlowWindow(month, trendRows),
                recent = transactions.take(7),
                loading = false,
            )
        }.combine(repository.observeFilteredCount(Dates.iso(month.atDay(1)), trendEnd)) { state, count ->
            state.copy(monthlyCount = count)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OverviewUiState())

    fun previousMonth() {
        selectDay(day.value.minusMonths(1))
    }

    fun nextMonth() {
        selectDay(day.value.plusMonths(1).coerceAtMost(LocalDate.now()))
    }
}
