package com.jianzhang.app

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jianzhang.core.data.BootstrapState
import com.jianzhang.core.data.DatabaseBootstrap
import com.jianzhang.core.data.LedgerRepository
import com.jianzhang.core.data.LockSession
import com.jianzhang.core.data.LocalTypefaceStore
import com.jianzhang.core.data.SettingsStore
import com.jianzhang.core.model.Account
import com.jianzhang.core.model.AppSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsStore: SettingsStore,
    private val bootstrap: DatabaseBootstrap,
    private val repository: LedgerRepository,
    val books: com.jianzhang.core.data.SeparateBooks,
    lockSession: LockSession,
    localFonts: LocalTypefaceStore,
) : ViewModel() {
    /**
     * Settings are only exposed after bootstrap finishes legacy settings
     * migration. Restarting the DataStore flow at that point guarantees the
     * first emitted value is the migrated one, so an upgraded install with a
     * lock enabled can never render the ledger for a frame.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val settings = bootstrap.state
        .flatMapLatest { state ->
            if (state is BootstrapState.Ready) {
                settingsStore.settings.map<AppSettings, AppSettings?> { it }
            } else {
                flowOf(null)
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            null,
        )
    val lockUnlocked = lockSession.unlocked.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        false,
    )
    val bootstrapState = bootstrap.state.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        BootstrapState.Loading,
    )
    val onboardingAccounts = repository.activeAccounts.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList<Account>(),
    )
    val localTypeface = localFonts.typeface

    val onboardingBusy = MutableStateFlow(false)
    val onboardingError = MutableStateFlow<String?>(null)

    init {
        bootstrap.start()
        viewModelScope.launch { localFonts.load() }
        viewModelScope.launch {
            settingsStore.settings.distinctUntilChanged().collect { settings ->
                runCatching { ReminderScheduler.sync(context, settings) }
                    .onFailure { Log.w("JianZhangReminder", "Unable to sync reminder schedule", it) }
            }
        }
    }

    fun retry() = bootstrap.retry()

    fun completeOnboarding(
        createStarterAccounts: Boolean,
        includeSamples: Boolean,
        selectedDefaultAccountId: Long?,
    ) {
        if (onboardingBusy.value) return
        viewModelScope.launch {
            onboardingBusy.value = true
            onboardingError.value = null
            runCatching {
                val starterAccounts = if (createStarterAccounts) {
                    repository.ensureStarterAccounts()
                } else {
                    emptyMap()
                }
                val activeAccounts = repository.activeAccounts.first()
                val defaultAccountId = selectedDefaultAccountId
                    ?.takeIf { selected -> activeAccounts.any { it.id == selected } }
                    ?: starterAccounts.values.firstOrNull()
                    ?: activeAccounts.firstOrNull()?.id
                settingsStore.setDefaultAccount(defaultAccountId)
                if (includeSamples) repository.addSampleEntriesIfEmpty(defaultAccountId)
                settingsStore.setOnboardingCompleted(true)
            }.onFailure {
                onboardingError.value = it.message ?: "初始化设置失败，请重试"
            }
            onboardingBusy.value = false
        }
    }
}



