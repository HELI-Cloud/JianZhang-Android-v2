package com.jianzhang.app
import androidx.core.graphics.scale
import androidx.compose.ui.graphics.asImageBitmap

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.navigation.compose.hiltViewModel
import com.jianzhang.core.model.*
import com.jianzhang.core.data.*
import com.jianzhang.core.designsystem.*
import com.jianzhang.core.common.Money
import com.jianzhang.core.navigation.*
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import java.time.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*


import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions

@Composable
internal fun SmartInput(repo: LedgerRepository, foreign: Boolean, submit: Submit) {
    val ctx = LocalContext.current
    val accounts by repo.activeAccounts.collectAsStateWithLifecycle(emptyList())
    val cats by repo.categories.collectAsStateWithLifecycle(emptyList())
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }
    var raw by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf("USD") }
    var quoteDate by rememberSaveable {mutableStateOf("")}
    var rate by rememberSaveable { mutableStateOf("") }
    var preview by remember { mutableStateOf<List<NewTransaction>>(emptyList()) }
    var error by remember { mutableStateOf("") }
    var snapshot by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var reading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { raw = it.take(1200) }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            reading = true
            error = ""
            val recognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
            try {
                val image = withContext(Dispatchers.IO) { InputImage.fromFilePath(ctx, uri) }
                snapshot=withContext(Dispatchers.IO) {
                    val bmp=image.bitmapInternal
                    if(bmp==null) null else {
                        val scale=minOf(1f,900f/maxOf(bmp.width,bmp.height))
                        bmp.scale((bmp.width*scale).toInt().coerceAtLeast(1),(bmp.height*scale).toInt().coerceAtLeast(1),true)
                    }
                }
                val result = CompletableDeferred<String>()
                recognizer.process(image).addOnSuccessListener { result.complete(it.text) }
                    .addOnFailureListener { result.completeExceptionally(it) }
                val text = result.await()
                val amount = receiptAmount(text)
                raw = if (amount != null) "消费 $amount" else text.take(600)
                error = if (amount == null) "未能确定唯一金额，请编辑后再预览" else "已本机识别，请核对金额并补充用途"
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = "识别失败，请换一张清晰截图" }
            finally { reading = false; recognizer.close() }
        }
    }
    Panel(if (foreign) "外币支出" else "智能录入") {
        StudioSummary(if(foreign) "按记录时汇率换算" else "本地识别 · 保存前确认",
            if(foreign) unit else if(reading) "正在读取图片" else "文字 / 语音 / 截图",
            if(foreign) "按人民币记入支出，原币信息保存在备注" else "识别结果只进入草稿。确认账户和金额后才保存。")
        if (foreign) {
            Field("币种代码",unit) { unit = it.uppercase().take(3);rate="";quoteDate="" }
            Field("原币金额",raw) { raw = it }
            Field("每单位折合人民币",rate) { rate = it;quoteDate="" }
            OutlinedButton(enabled=!reading && unit.matches(Regex("[A-Z]{3}")),onClick={
                val code=unit
                val prior=rate
                reading=true
                error=""
                scope.launch {
                    try {
                        val fx=withContext(Dispatchers.IO){ latestQuote(code) }
                        if(unit==code && prior==rate){rate=fx.rate;quoteDate=fx.date.toString()}
                    } catch(e:CancellationException) {throw e}
                    catch(_:Exception){error="未查到该币种的最新汇率，请手动填写。"}
                    finally {reading=false}
                }
            }) {Text(if(reading)"查询中…" else "获取最新参考汇率")}
            Text(if(quoteDate.isEmpty()) "点击查询仅向 Frankfurter 发送币种，不发送金额。可手动改价。"
                else "Frankfurter · $quoteDate 参考价，不是银行成交价")
            runCatching { convertFx(raw,rate) }.getOrNull()?.let {Text("折合 "+yuan(it),style=MaterialTheme.typography.titleLarge)}
        } else {
            OutlinedTextField(raw, { raw = it.take(1200) }, minLines = 3, maxLines = 7,
                modifier = Modifier.fillMaxWidth(), label = { Text("昨天午餐15，打车12.5，收入工资3000") })
            Row {
                TextButton(enabled = !reading, onClick = { pick.launch("image/*") }) { Text("截图识别") }
                TextButton(onClick = {
                    runCatching {
                        speech.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN"))
                    }.onFailure { error = "设备未提供语音识别服务" }
                }) { Text("系统语音") }
            }
            snapshot?.let { bmp ->
                Image(bmp.asImageBitmap(),"票据校对",Modifier.fillMaxWidth().heightIn(max=260.dp))
                TextButton({snapshot=null}){Text("收起截图")}
            }
            Text("截图在本机处理。语音由系统服务识别，可能需要网络。每笔以数字结尾，用逗号或换行分开。",color = Jz.colors.ink2)
        }
        if (reading) LinearProgressIndicator(Modifier.fillMaxWidth())
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            accounts.forEach { a -> FilterChip(selected == a.id, { selected = a.id }, { Text(a.name) }) }
        }
        if (accounts.isEmpty()) Text("请先在钱包创建账户") else Text("选择入账账户后预览")
        if (error.isNotBlank()) Text(error,color = Jz.colors.expense)
        Button(enabled = !reading && accounts.any { it.id == selected }, onClick = {
            error = ""
            runCatching {
                if (foreign) {
                    require(unit.matches(Regex("[A-Z]{3}")))
                    listOf(NewTransaction(TxnType.EXPENSE, convertFx(raw, rate), null, selected, "$unit $raw × $rate"))
                } else parseDrafts(raw, LocalDate.now(), cats, selected)
            }.onSuccess { preview = it }.onFailure { error = "请检查每笔说明、金额和汇率，避免混入日期编号" }
        }) { Text("预览并核对") }
    }
    if (preview.isNotEmpty()) {
        val recent by remember { repo.observeTransactions(LocalDate.now().minusDays(2).toString(),LocalDate.now().plusDays(1).toString()) }
            .collectAsStateWithLifecycle(emptyList())
        AlertDialog(onDismissRequest = { preview = emptyList() }, title = { Text("核对 ${preview.size} 笔流水") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    preview.forEachIndexed { i,d ->
                        val duplicate = recent.any { it.txn.date == d.date && it.txn.amountCents == d.amountCents &&
                            it.txn.type == d.type && it.txn.accountId == d.accountId } || d in preview.take(i)
                        Text("${d.date}  ${d.note}\n" + (if (d.type == TxnType.EXPENSE) "支出 " else "收入 ") +
                            yuan(d.amountCents) + " · " + (cats.find { it.id == d.categoryId }?.name ?: "未分类"))
                        Text("入账账户 · " + (accounts.find { it.id==d.accountId }?.name ?: "账户不可用"),color=Jz.colors.ink2)
                        if (duplicate) Text("可能重复，请核对后再确认",color = Jz.colors.expense)
                    }
                }
            }, confirmButton = { TextButton(enabled=preview.all { d -> accounts.any { it.id==d.accountId } },onClick = {
                val rows = preview
                preview = emptyList()
                submit { repo.saveDrafts(rows); raw = "" }
            }) { Text("确认入账") } }, dismissButton = { TextButton(onClick = { preview = emptyList() }) { Text("返回编辑") } })
    }
}
