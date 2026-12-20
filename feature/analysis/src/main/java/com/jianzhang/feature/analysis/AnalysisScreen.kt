package com.jianzhang.feature.analysis
import androidx.core.net.toUri

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jianzhang.core.designsystem.*
import com.jianzhang.core.model.AiRange
import java.time.YearMonth

@Composable
fun AnalysisScreen(onBack:()->Unit={},onOpenSettings:()->Unit={},viewModel:AnalysisViewModel=hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val ready=settings.aiApiKey.isNotBlank() && settings.aiModel.isNotBlank() && settings.aiEndpoint.isNotBlank()
    val c=Jz.colors
    val list=rememberLazyListState()
    val host=settings.aiEndpoint.toUri().host.orEmpty()
    LaunchedEffect(settings.aiEndpoint) { viewModel.bindEndpoint(settings.aiEndpoint) }
    LaunchedEffect(state.history,state.loading,state.error) {
        if(state.history.isNotEmpty() || state.loading || state.error!=null)
            list.scrollToItem((state.history.size*2+if(state.loading || state.error!=null) 1 else 0).coerceAtLeast(0))
    }
    val send:()->Unit={if(ready)viewModel.analyze() else onOpenSettings()}
    Column(Modifier.fillMaxSize().mist().safeDrawingPadding().imePadding().padding(horizontal=14.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            GlassBack(onBack)
            Column(Modifier.weight(1f)) {
                Text("小简",style=MaterialTheme.typography.titleLarge,color=c.ink)
                Text(if(ready) settings.aiModel else "尚未设置 API",fontSize=12.sp,color=c.ink2,maxLines=1)
            }
            IconButton({viewModel.clearResult()}){Icon(Icons.Filled.Add,"新对话")}
            IconButton(onOpenSettings,enabled=!state.loading){Icon(Icons.Filled.Settings,"设置 API")}
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(),state=list,verticalArrangement=Arrangement.spacedBy(12.dp),
            contentPadding=PaddingValues(vertical=12.dp)) {
            item {
                if(state.history.isEmpty() && !state.loading && state.error==null) {
                    Column(Modifier.fillMaxWidth().studioSurface(true).padding(20.dp)) {
                        AiChatMark(c.accent)
                        Spacer(Modifier.height(14.dp))
                        Text("你好，我是小简",style=MaterialTheme.typography.headlineMedium)
                        Text("直接输入问题。要分析消费，请先在下方开启账本汇总。",color=c.ink2)
                        if(!ready) Button(onOpenSettings,Modifier.padding(top=12.dp)){Text("设置 API")}
                    }
                    listOf("这个月哪类花得最多？","如何安排下个月的预算？","帮我制定一个储蓄计划").forEach { q->
                        TextButton({viewModel.setPrompt(q)}){Text(q)}
                    }
                } else Text(if(state.history.isEmpty()) "小简" else "小简 · 长按回答可复制",color=c.ink2,fontSize=12.sp)
            }
            items(state.history.size*2){ i ->
                val pair=state.history[i/2]
                Bubble(if(i%2==0) pair.first else pair.second,i%2==0)
            }
            if(state.loading) item {
                Bubble(state.pending,true)
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(top=14.dp))
                Text("小简正在回答…",color=c.ink2)
            }
            state.error?.let { message -> item {
                Text(message,color=c.expense)
                TextButton(send){Text("重试")}
            } }
        }
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("附带账本汇总",fontSize=13.sp,color=c.ink2,modifier=Modifier.weight(1f))
            Switch(state.includeLedger,{viewModel.scope(it)},enabled=!state.loading,modifier=Modifier.padding(horizontal=6.dp))
            if(state.includeLedger) MonthControl(state.month,{viewModel.scope(true,month=state.month.minusMonths(1))},
                {viewModel.scope(true,month=state.month.plusMonths(1))})
        }
        if(state.includeLedger) {
            StudioOptions(AiRange.entries.map {it.label},state.range.ordinal){ viewModel.scope(true,AiRange.entries[it]) }
        }
        Text((if(ready) "发送至 $host · " else "")+
            (if(state.includeLedger)"问题、近期对话、收支分类与预算汇总" else "仅发送问题和近期对话")+
            (if(state.history.isEmpty()) "" else " · 切换范围清空对话"),color=c.ink2,fontSize=11.sp)
        Row(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
            OutlinedTextField(state.prompt,viewModel::setPrompt,modifier=Modifier.weight(1f),
                enabled=!state.loading,placeholder={Text("输入问题…")},maxLines=4,
                shape=RoundedCornerShape(22.dp),keyboardOptions=KeyboardOptions(imeAction=ImeAction.Send),
                keyboardActions=KeyboardActions(onSend={send()}))
            Spacer(Modifier.width(8.dp))
            FilledIconButton(onClick={if(state.loading)viewModel.cancel() else send()},
                enabled=state.loading || state.prompt.isNotBlank()) {
                Icon(if(state.loading) Icons.Filled.Stop else Icons.Filled.ArrowUpward,if(state.loading)"停止" else "发送")
            }
        }
    }
}

@Composable private fun Bubble(text:String,user:Boolean) {
    val c=Jz.colors
    Row(Modifier.fillMaxWidth(),horizontalArrangement=if(user) Arrangement.End else Arrangement.Start) {
        SelectionContainer(Modifier.fillMaxWidth(if(user) .84f else .96f).clip(RoundedCornerShape(18.dp))
            .background(if(user)c.action else c.surface).padding(14.dp)) {
            Text(text,color=if(user)c.onAction else c.ink,lineHeight=24.sp)
        }
    }
}
