package com.jianzhang.feature.planning

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jianzhang.core.common.Dates
import com.jianzhang.core.common.Money
import com.jianzhang.core.data.LedgerRepository
import com.jianzhang.core.data.NewRecurring
import com.jianzhang.core.data.ReminderRules
import com.jianzhang.core.data.SettingsStore
import com.jianzhang.core.model.Account
import com.jianzhang.core.model.AppSettings
import com.jianzhang.core.model.Category
import com.jianzhang.core.model.MonthSummary
import com.jianzhang.core.model.RecurrenceFrequency
import com.jianzhang.core.model.RecurringRule
import com.jianzhang.core.model.ReminderItem
import com.jianzhang.core.model.Tag
import com.jianzhang.core.model.TagUsage
import com.jianzhang.core.model.TxnType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class BudgetRow(
    val categoryId: Long?,
    val name: String,
    val budgetCents: Long,
    val spentCents: Long,
)

data class BudgetUiState(
    val month: YearMonth = YearMonth.now(),
    val totalBudgetCents: Long = 0,
    val expenseCents: Long = 0,
    val rows: List<BudgetRow> = emptyList(),
    val categories: List<Category> = emptyList(),
    val loading: Boolean = true,
) {
    val remaining: Long get() = totalBudgetCents - expenseCents
    val progress: Float get() = if (totalBudgetCents <= 0) 0f else expenseCents.toFloat() / totalBudgetCents
    val dailyAvailable: Long get() {
        val left = Dates.daysLeftInMonth()
        return if (left <= 0) 0 else (remaining / (left + 1)).coerceAtLeast(0)
    }
}

data class PlanningUiState(
    val settings: AppSettings = AppSettings(),
    val budgets: BudgetUiState = BudgetUiState(),
    val accounts: List<Account> = emptyList(),
    val recurring: List<RecurringRule> = emptyList(),
    val tags: List<TagUsage> = emptyList(),
    val reminders: List<ReminderItem> = emptyList(),
    val loading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlanningViewModel @Inject constructor(
    @com.jianzhang.core.data.ForegroundLedger private val repository: LedgerRepository,
    private val settingsStore: SettingsStore,
) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now())
    val error = MutableStateFlow<String?>(null)
    val busy = MutableStateFlow(false)
    private val _savedRecurring = MutableSharedFlow<Long>(extraBufferCapacity = 1)
    val savedRecurring = _savedRecurring.asSharedFlow()

    private val budgetState = month.flatMapLatest { m ->
        combine(
            repository.observeBudgets(m),
            repository.observeSums(m),
            repository.categories,
            repository.observeCategoryTotals(m),
        ) { budgets, summary, categories, categoryTotals ->
            val total = budgets.firstOrNull { it.categoryId == null }?.amountCents ?: budgets.sumOf { it.amountCents }
            val spent = categoryTotals.associate { it.categoryId to it.amountCents }
            val names = categories.associate { it.id to it.name }
            BudgetUiState(
                month = m,
                totalBudgetCents = total,
                expenseCents = summary.expenseCents,
                rows = budgets.filter { it.categoryId != null }.map {
                    BudgetRow(it.categoryId, names[it.categoryId] ?: "未分类", it.amountCents, spent[it.categoryId] ?: 0L)
                },
                categories = categories,
                loading = false,
            )
        }
    }

    private data class Partial(
        val settings: AppSettings,
        val recurring: List<RecurringRule>,
        val tags: List<TagUsage>,
    )

    private val partial = combine(
        repository.recurring,
        repository.tagUsage,
        settingsStore.settings,
    ) { recurring, tags, settings ->
        Partial(settings, recurring, tags)
    }

    val state = combine(partial, budgetState, repository.activeAccounts) { p, budgets, accounts ->
        Triple(p, budgets, accounts)
    }.mapLatest { (p, budgets, accounts) ->
        PlanningUiState(
            settings = p.settings,
            budgets = budgets,
            accounts = accounts,
            recurring = p.recurring,
            tags = p.tags,
            reminders = ReminderRules.build(repository, p.settings),
            loading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlanningUiState())

    fun previousMonth() { month.value = month.value.minusMonths(1) }
    fun nextMonth() { month.value = month.value.plusMonths(1) }

    fun saveBudget(categoryId: Long?, amountText: String) {
        val cents = Money.parseToCents(amountText)
        if(cents == null || cents < 0) { error.value = "预算金额无效"; return }
        val selectedMonth=month.value
        viewModelScope.launch {
            runCatching { repository.saveBudget(selectedMonth, categoryId, cents) }
                .onFailure { error.value = it.message ?: "预算保存失败" }
        }
    }

    fun saveRecurring(
        id: Long?,
        type: TxnType,
        amountText: String,
        categoryId: Long?,
        accountId: Long?,
        note: String,
        frequency: RecurrenceFrequency,
        interval: Int,
        start: LocalDate,
        endDate: LocalDate?,
        autoCreate: Boolean,
        enabled: Boolean,
    ) {
        val cents = Money.parseToCents(amountText) ?: 0L
        if (cents <= 0) {
            error.value = "请输入金额"
            return
        }
        if (endDate != null && endDate.isBefore(start)) {
            error.value = "结束日期不能早于起始日期"
            return
        }
        viewModelScope.launch {
            runCatching {
                repository.saveRecurring(
                    id,
                    NewRecurring(
                        type = type,
                        amountCents = cents,
                        categoryId = categoryId,
                        accountId = accountId,
                        note = note,
                        frequency = frequency,
                        intervalCount = interval,
                        weekday = start.dayOfWeek.value,
                        dayOfMonth = start.dayOfMonth,
                        monthOfYear = start.monthValue,
                        startDate = start,
                        endDate = endDate,
                        autoCreate = autoCreate,
                        enabled = enabled,
                    ),
                )
            }.onSuccess { savedId ->
                _savedRecurring.emit(savedId)
            }.onFailure { error.value = it.message ?: "周期规则保存失败" }
        }
    }

    fun toggleRecurring(rule: RecurringRule) {
        viewModelScope.launch {
            runCatching { repository.setRecurringEnabled(rule, !rule.enabled) }
                .onFailure { error.value = it.message ?: "周期规则更新失败" }
        }
    }

    fun deleteRecurring(id: Long) {
        viewModelScope.launch {
            runCatching { repository.deleteRecurring(id) }
                .onFailure { error.value = it.message ?: "周期规则删除失败" }
        }
    }

    fun runRecurring() {
        viewModelScope.launch {
            busy.value = true
            runCatching { repository.runRecurring(autoOnly = false) }
                .onFailure { error.value = it.message ?: "执行失败" }
            busy.value = false
        }
    }

    fun confirmRecurring(id: Long, expected: LocalDate) {
        viewModelScope.launch {
            runCatching { repository.confirmRecurring(id,expected) }
                .onFailure { error.value = it.message ?: "确认失败" }
        }
    }

    fun saveTag(id: Long?, name: String, color: String) {
        viewModelScope.launch {
            runCatching { repository.saveTag(id, name, color) }
                .onFailure { error.value = it.message ?: "标签保存失败" }
        }
    }

    fun deleteTag(id: Long) {
        viewModelScope.launch {
            runCatching { repository.deleteTag(id) }
                .onFailure { error.value = it.message ?: "标签删除失败" }
        }
    }

    fun dismiss(key: String) {
        viewModelScope.launch { repository.dismissReminder(key) }
    }

    fun clearDismissed() {
        viewModelScope.launch { repository.clearDismissedReminders() }
    }

    fun saveReminderSettings(settings: AppSettings) {
        viewModelScope.launch {
            runCatching {
                settingsStore.setReminderFlags(
                    budgetAlert = settings.budgetAlert,
                    billAlert = settings.billAlert,
                    dailyReminder = settings.dailyReminder,
                    weeklyReminder = settings.weeklyReminder,
                    weeklyWeekday = settings.weeklyReminderWeekday,
                    systemNotify = settings.systemNotify,
                    backupReminder = settings.backupReminder,
                )
            }.onFailure { error.value = it.message ?: "提醒设置保存失败" }
        }
    }

    fun saveReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            runCatching { settingsStore.setReminderTime(hour, minute) }
                .onFailure { error.value = it.message ?: "提醒时间保存失败" }
        }
    }
    fun clearError() { error.value = null }
}

