package com.jianzhang.feature.record

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jianzhang.core.common.Money
import com.jianzhang.core.data.LedgerRepository
import com.jianzhang.core.data.NewTransaction
import com.jianzhang.core.data.SettingsStore
import com.jianzhang.core.model.Account
import com.jianzhang.core.model.Category
import com.jianzhang.core.model.Tag
import com.jianzhang.core.model.TxnType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class RecordUiState(
    val attaching:Boolean = false,
    val attachment:String? = null,
    val editing: Boolean = false,
    val quickExpense: Boolean = false,
    val ready: Boolean = false,
    val type: TxnType = TxnType.EXPENSE,
    val amountText: String = "",
    val categoryId: Long? = null,
    val accountId: Long? = null,
    val date: LocalDate = LocalDate.now(),
    val note: String = "",
    val categories: List<Category> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val selectedTagIds: Set<Long> = emptySet(),
    val saving: Boolean = false,
    val error: String? = null,
) {
    val amountCents: Long get() = Money.parseToCents(amountText) ?: 0L
    val visibleCategories: List<Category> get() = categories.filter { it.type == type }
    val canSave: Boolean get() = amountCents > 0 && ready && !saving && !attaching &&
        (!quickExpense || accounts.any { !it.archived && it.id == accountId })
}

sealed interface RecordEvent {
    data object Continued : RecordEvent
    data class Saved(val id: Long) : RecordEvent
    data class Failed(val message: String) : RecordEvent
}

@HiltViewModel
class RecordViewModel @Inject constructor(
    @com.jianzhang.core.data.ForegroundLedger private val repository: LedgerRepository,
    private val settingsStore: SettingsStore,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val editId: Long? = savedStateHandle.get<Long>("id")?.takeIf { it > 0 }
    private val _state = MutableStateFlow(
        RecordUiState(
            editing = editId != null,
            date = savedStateHandle.get<String>("dayIso")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: LocalDate.now(),
            quickExpense = editId == null && savedStateHandle.get<Boolean>("quickExpense") == true,
            type = runCatching { TxnType.valueOf(savedStateHandle.get<String>("type") ?: "EXPENSE") }
                .getOrElse { TxnType.EXPENSE },
            amountText = savedStateHandle.get<Long>("amountCents")?.takeIf { it > 0 }
                ?.let { Money.format(it, false) } ?: "",
        ),
    )
    val state: StateFlow<RecordUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<RecordEvent>(extraBufferCapacity = 1)
    val events = _events.asSharedFlow()

    private val catalogue = combine(
        repository.categories,
        repository.accounts,
        repository.tags,
    ) { categories, accounts, tags -> Triple(categories, accounts, tags) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Triple(emptyList(), emptyList(), emptyList()))

    init {
        viewModelScope.launch {
            catalogue.collect { (categories, accounts, tags) ->
                _state.value = _state.value.copy(
                    categories = categories,
                    accounts = accounts,
                    tags = tags,
                )
            }
        }
        viewModelScope.launch {
            if (editId != null) {
                val txn = repository.transaction(editId)
                if (txn == null) {
                    _state.value = _state.value.copy(error = "这笔流水已不存在")
                    return@launch
                }
                val tagIds = repository.tagIds(editId)
                _state.value = _state.value.copy(
                    type = txn.type,
                    amountText = Money.format(txn.amountCents, false),
                    categoryId = txn.categoryId,
                    accountId = txn.accountId,
                    date = txn.date,
                    note = txn.note,
                    selectedTagIds = tagIds.toSet(),
                    ready = true,
                )
            } else {
                val settings = if(repository.independent) com.jianzhang.core.model.AppSettings() else settingsStore.snapshot()
                val categories = repository.categories.first()
                val accounts = repository.accounts.first()
                val source = savedStateHandle.get<Long>("repeatId")?.let { repository.transaction(it) }
                val current = _state.value
                val defaults = resolveRecordDefaults(settings, categories, accounts, current.quickExpense)
                _state.value = current.copy(
                    ready = true,
                    type = source?.type ?: defaults.type,
                    amountText = source?.let { Money.format(it.amountCents).replace(",", "") } ?: current.amountText,
                    note = source?.note.orEmpty(),
                    categoryId = if (source == null) defaults.categoryId else
                        categories.firstOrNull { it.id == source.categoryId && it.type == source.type }?.id,
                    accountId = source?.accountId?.takeIf { id -> accounts.any { it.id == id && !it.archived } }
                        ?: defaults.accountId,
                    categories = categories,
                    accounts = accounts,
                )
            }
        }
    }

    fun setType(type: TxnType) {
        if (!_state.value.ready || _state.value.type == type) return
        _state.value = _state.value.copy(
            type = type,
            categoryId = _state.value.categories
                .firstOrNull { it.type == type && it.id == _state.value.categoryId }?.id,
        )
    }

    fun chooseCategory(id: Long) {
        _state.value = _state.value.copy(categoryId = id)
    }

    fun chooseAccount(id: Long?) {
        _state.value = _state.value.copy(accountId = id)
    }

    fun chooseDate(date: LocalDate) {
        _state.value = _state.value.copy(date = date)
    }

    fun setNote(value: String) {
        _state.value = _state.value.copy(note = value.take(40), error = null)
    }

    fun toggleTag(id: Long) {
        val current = _state.value.selectedTagIds
        _state.value = _state.value.copy(
            selectedTagIds = if (id in current) current - id else {
                val books = _state.value.tags.filter { it.name.startsWith("账本·") }.map { it.id }
                if (id in books) (current - books.toSet()) + id else current + id
            },
        )
    }

    fun appendKey(key: String) {
        val current = _state.value.amountText
        if (key == "." && current.contains('.')) return
        if (key == "." && current.isEmpty()) return
        val decimal = current.substringAfter('.', "")
        if (current.contains('.') && decimal.length >= 2) return
        if (!current.contains('.') && current.replace(".", "").length >= 9) return
        val next = when {
            current == "0" && key != "." -> key
            else -> current + key
        }
        _state.value = _state.value.copy(amountText = next, error = null)
    }

    fun backspace() {
        val next = _state.value.amountText.dropLast(1)
        _state.value = _state.value.copy(amountText = next, error = null)
    }

    fun clearAmount() {
        _state.value = _state.value.copy(amountText = "", error = null)
    }

    val options = repository.suite.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    fun template(name: String, fixed: Boolean) {
        val current = _state.value
        if (!current.ready || name.isBlank() || fixed && current.amountCents <= 0) return
        val json = org.json.JSONObject().apply {
            put("label", name.trim().take(20))
            put("type", current.type.name)
            put("amount", if (fixed) current.amountCents else 0L)
            put("account", current.accountId ?: -1)
            put("category", current.categoryId ?: -1)
            put("note", current.note)
            put("tags", org.json.JSONArray(current.selectedTagIds.toList()))
        }
        viewModelScope.launch {
            runCatching { repository.putOption("template:${System.currentTimeMillis()}", json.toString()) }
                .onFailure { _state.value = _state.value.copy(error = "模板未能保存") }
        }
    }

    fun removeTemplate(key: String) {
        if (key.startsWith("template:")) viewModelScope.launch { repository.putOption(key, null) }
    }

    fun applyTemplate(key: String) {
        val current = _state.value
        if (current.editing || !current.ready || current.saving) return
        runCatching {
            val json = org.json.JSONObject(options.value.getValue(key))
            val type = TxnType.valueOf(json.getString("type"))
            val tags = json.getJSONArray("tags")
            val ids = (0 until tags.length()).map { tags.getLong(it) }.toSet()
            val cents = json.getLong("amount")
            require(cents in 0..99999999999L)
            _state.value = current.copy(type = type,
                categoryId = current.categories.find { it.id == json.getLong("category") && it.type == type }?.id,
                accountId = current.accounts.find { it.id == json.getLong("account") && !it.archived }?.id,
                amountText = if (cents == 0L) "" else Money.format(cents).replace(",", ""),
                note = json.optString("note").take(40),
                selectedTagIds = ids.intersect(current.tags.map { it.id }.toSet()), error = null)
        }.onFailure { _state.value = current.copy(error = "模板无效，请重新创建") }
    }

    fun useCalculation(value: Long) {
        _state.value = _state.value.copy(amountText = Money.format(value).replace(",", ""), error = null)
    }

    suspend fun existingReceipt()=editId?.let { repository.receipt(it) }
    fun setAttaching(active:Boolean) { _state.value=_state.value.copy(attaching=active) }
    fun attach(data:String) { if(!_state.value.saving) _state.value=_state.value.copy(attachment=data) }
    fun save() = commit(false)
    fun continueRecording() = commit(true)
    private fun commit(again: Boolean) {
        val current = _state.value
        if (current.amountCents <= 0) {
            _state.value = current.copy(error = "请输入金额")
            return
        }
        if (!current.canSave) return
        _state.value = current.copy(saving = true, error = null)
        viewModelScope.launch {
            runCatching {
                repository.saveWithReceipt(
                    editId,
                    NewTransaction(
                        type = current.type,
                        amountCents = current.amountCents,
                        categoryId = current.categoryId,
                        accountId = current.accountId,
                        note = current.note,
                        date = current.date,
                        tagIds = current.selectedTagIds.toList(),
                    ),current.attachment,
                )
            }.onSuccess { id ->
                if (editId == null) {
                    // Preferences must not turn a committed transaction into a failed save.
                    if(!repository.independent) runCatching { settingsStore.rememberNewRecord(current.type, current.categoryId, current.accountId) }
                }
                if (again && editId == null) {
                    _state.value = current.copy(saving = false, amountText = "", note = "", error = null, attachment=null)
                    _events.emit(RecordEvent.Continued)
                } else {
                    _state.value = _state.value.copy(saving = false)
                    _events.emit(RecordEvent.Saved(id))
                }
            }.onFailure { error ->
                val message = error.message ?: "保存失败"
                _state.value = _state.value.copy(saving = false, error = message)
                _events.emit(RecordEvent.Failed(message))
            }
        }
    }
}