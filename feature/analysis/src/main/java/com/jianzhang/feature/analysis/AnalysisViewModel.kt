package com.jianzhang.feature.analysis

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jianzhang.core.data.SettingsStore
import com.jianzhang.core.model.AiFocus
import com.jianzhang.core.model.AiRange
import com.jianzhang.core.model.AppSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

data class AnalysisUiState(
    val month: YearMonth = YearMonth.now(),
    val focus: AiFocus = AiFocus.SPENDING,
    val range: AiRange = AiRange.CURRENT_MONTH,
    val prompt: String = "",
    val pending:String="",
    val includeLedger:Boolean=false,
    val history: List<Pair<String,String>> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class AnalysisViewModel @Inject constructor(
    private val analyzer: AiAnalysisService,
    @com.jianzhang.core.data.ForegroundLedger private val ledger: com.jianzhang.core.data.LedgerRepository,
    settingsStore: SettingsStore,
) : ViewModel() {
    val settings = settingsStore.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AppSettings(),
    )

    private val _state = MutableStateFlow(AnalysisUiState())
    val state = _state

    private var job: Job? = null

    private var endpoint: String? = null
    fun bindEndpoint(value: String) {
        if (endpoint != null && endpoint != value && (state.value.loading || state.value.history.isNotEmpty())) {
            clearResult()
        }
        endpoint = value
    }

    private var requestId=0L
    fun setPrompt(value:String){_state.value=state.value.copy(prompt=value.take(2000),error=null)}
    fun scope(enabled:Boolean,range:AiRange=state.value.range,month:YearMonth=state.value.month){
        if(state.value.loading || month>YearMonth.now() || month.year<1) return
        if(enabled==state.value.includeLedger && range==state.value.range && month==state.value.month) return
        _state.value=state.value.copy(includeLedger=enabled,range=range,month=month,history=emptyList(),pending="",error=null)
    }
    fun clearResult(){
        cancel()
        _state.value=AnalysisUiState()
    }
    fun analyze(){
        val snap=state.value
        val text=snap.prompt.trim()
        if(snap.loading || text.isEmpty()) return
        val id=++requestId
        _state.value=snap.copy(pending=text,prompt="",loading=true,error=null)
        job=viewModelScope.launch {
            try {
                val answer=analyzer.analyze(snap.focus,snap.range,snap.month,text,snap.history,snap.includeLedger)
                if(id==requestId) _state.value=state.value.copy(history=(snap.history+(text to answer)).takeLast(60),
                    loading=false,pending="")
            } catch(e:CancellationException){throw e}
            catch(e:Exception) {
                if(id==requestId) _state.value=state.value.copy(prompt=text,pending="",loading=false,error=AiRequestPolicy.friendlyError(e))
            }
        }
    }
    fun cancel(){
        requestId++
        job?.cancel()
        job=null
        _state.value=state.value.copy(loading=false,prompt=state.value.pending.ifEmpty {state.value.prompt},pending="")
    }
}
