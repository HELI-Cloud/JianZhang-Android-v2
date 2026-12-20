package com.jianzhang.feature.record

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jianzhang.core.common.Money

@Composable
internal fun TemplateChooser(vm: RecordViewModel, state: RecordUiState, close: () -> Unit) {
    val options by vm.options.collectAsStateWithLifecycle()
    var label by remember { mutableStateOf(state.note.take(20)) }
    var fixed by remember { mutableStateOf(state.amountCents > 0) }
    var removing by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = close, title = { Text("快捷模板") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            options.filterKeys { it.startsWith("template:") }.forEach { (key, value) ->
                val item = runCatching { org.json.JSONObject(value) }.getOrNull()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { vm.applyTemplate(key); close() }, modifier = Modifier.weight(1f)) {
                        Text(item?.optString("label").orEmpty() + (item?.optLong("amount")?.takeIf { it > 0 }
                            ?.let { "  ¥" + Money.format(it) } ?: "  自填金额"))
                    }
                    TextButton(onClick = {
                        if (removing == key) { vm.removeTemplate(key); removing = null } else removing = key
                    }) { Text(if (removing == key) "确认移除" else "移除") }
                }
            }
            Text("将当前分类、账户、备注和标签存为模板")
            OutlinedTextField(label,{ label = it.take(20) },label = { Text("模板名称") })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(fixed, { fixed = it }, enabled = state.amountCents > 0)
                Text("固定金额")
            }
        }
    }, confirmButton = { TextButton(enabled = label.isNotBlank() && (!fixed || state.amountCents > 0), onClick = {
        vm.template(label,fixed); label = ""
    }) { Text("保存模板") } }, dismissButton = { TextButton(onClick = close) { Text("返回") } })
}
