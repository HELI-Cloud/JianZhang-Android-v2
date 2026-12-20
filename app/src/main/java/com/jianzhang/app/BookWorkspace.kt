package com.jianzhang.app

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

import java.util.UUID
import androidx.compose.ui.text.input.PasswordVisualTransformation

@Composable
internal fun BookWorkspace(store: SeparateBooks, submit: Submit, shared: @Composable () -> Unit) {
    var personal by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<UUID?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    var month by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val period = YearMonth.parse(month)
    val id = selected
    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        FilterChip(!personal,{personal=false},{Text("共享项目")})
        FilterChip(personal,{personal=true},{Text("独立账本")})
    }
    if(!personal) { shared(); return }
    val resolver = LocalContext.current.contentResolver
    var title by remember { mutableStateOf("") }
    var password by remember(id) { mutableStateOf("") }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if(uri!=null && id!=null) submit {
            val raw = store.export(id,password)
            withContext(Dispatchers.IO) {
                requireNotNull(resolver.openOutputStream(uri,"wt")).bufferedWriter().use { it.write(raw) }
            }
            password=""
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null && id==null) submit {
            val raw = withContext(Dispatchers.IO) {
                requireNotNull(resolver.openInputStream(uri)).bufferedReader().use { reader ->
                    val block=CharArray(8192)
                    buildString {
                        while(true) {
                            val n=reader.read(block)
                            if(n<0) break
                            require(length+n<=128*1024*1024) { "备份超过 128 MiB" }
                            append(block,0,n)
                        }
                    }
                }
            }
            selected=store.create(title,raw,password)
            title=""; password=""; revision++
        }
    }
    if(id==null) {
        var names by remember { mutableStateOf<Map<UUID,String>?>(null) }
        var failed by remember { mutableStateOf(false) }
        LaunchedEffect(revision) {
            failed=false
            try { names=store.titles() }
            catch(e:CancellationException) { throw e }
            catch(_:Exception) { failed=true }
        }
        StudioSummary("本机独立账本",names?.size?.let{"$it 本"} ?: "正在载入","独立账户与预算 · 每本单独备份")
        Panel("独立账本") {
            Text("独立账户、预算与流水，不计入首页总账。每本单独加密备份；总账备份不包含这里的数据。")
            if(failed) TextButton({revision++}) { Text("读取失败，重试") }
            names?.forEach { (key,name) ->
                TextButton({ selected=key; month=YearMonth.now().toString() }) { Text("$name  ·  ${key.toString().take(6)}  ›") }
            }
            Field("新账本名称",title) {title=it.take(24)}
            Button({submit {selected=store.create(title);title="";revision++}},enabled=title.isNotBlank()) {Text("新建独立账本")}
            HorizontalDivider()
            Text("恢复到新账本，不替换已有数据。支持不超过 16 Mi 字符的 v3 加密备份。")
            PasswordField(password) {password=it}
            OutlinedButton({restore.launch(arrayOf("*/*"))},enabled=title.isNotBlank() && password.length>=8) {Text("选择备份并恢复为新账本")}
        }
        return
    }
    key(id,month) {
        var data by remember { mutableStateOf<BookPage?>(null) }
        var failed by remember { mutableStateOf(false) }
        LaunchedEffect(revision) {
            failed=false
            try { data=store.page(id,period) }
            catch(e:CancellationException) { throw e }
            catch(_:Exception) { failed=true; data=null }
        }
        TextButton({selected=null}) { Text("‹  全部独立账本") }
        if(failed) TextButton({revision++}) { Text("账本读取失败，重试") }
        val page=data
        if(page!=null) {
        Panel(page.title) {
            Button({submit { store.select(id) }}) {Text("进入本账本 · 首页 / 钱包 / 洞察")}
            Text("切换后，前台记账只写入本账本。后台按账本分别运行，设置里的备份只包含总账。",color=Jz.colors.ink2)
            MonthControl(period,{month=period.minusMonths(1).toString()},{month=period.plusMonths(1).toString()})
            Text("支出 ${yuan(page.summary.expenseCents)}   收入 ${yuan(page.summary.incomeCents)}")
            if(page.limit>0) Text("预算剩余 "+yuan(page.limit-page.summary.expenseCents))
            var tab by remember { mutableIntStateOf(0) }
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                listOf("支出","收入","账户","预算","备份").forEachIndexed { i,s ->
                    FilterChip(tab==i,{tab=i},{Text(s)})
                }
            }
            key(tab) {
                var amount by remember { mutableStateOf("") }
                var note by remember { mutableStateOf("") }
                var day by remember { mutableStateOf(if(period==YearMonth.now()) LocalDate.now().dayOfMonth.toString() else "1") }
                val cents=Money.parseToCents(amount)
                if(tab==4) {
                    PasswordField(password) {password=it}
                    Button({create.launch("简账-独立账本-${id.toString().take(6)}.json")},enabled=BackupCrypto.validateExportPassword(password)==null) {Text("导出本账本加密备份")}
                } else {
                    val type=if(tab==1) TxnType.INCOME else TxnType.EXPENSE
                    val cats=page.categories.filter {it.type==type}
                    var account by remember {mutableStateOf(page.accounts.firstOrNull()?.account?.id)}
                    var category by remember {mutableStateOf(cats.firstOrNull()?.id)}
                    if(tab<=1) {
                        Row(Modifier.horizontalScroll(rememberScrollState())) {
                            page.accounts.forEach { a -> FilterChip(account==a.account.id,{account=a.account.id},{Text(a.account.name+" "+yuan(a.balanceCents))}) }
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState())) {
                            cats.forEach { c -> FilterChip(category==c.id,{category=c.id},{Text(c.name)}) }
                        }
                        Field("本月日期（1–${period.lengthOfMonth()}）",day) {day=it.take(2)}
                    }
                    if(tab!=3) Field(if(tab==2) "现金账户名称" else "备注",note) {note=it.take(40)}
                    Field(when(tab){2->"初始余额";3->"本月总预算";else->"金额"},amount){amount=it}
                    val d=day.toIntOrNull() ?: 0
                    val valid=cents!=null && when(tab) {
                        2 -> note.isNotBlank() && note.trim().length<=24
                        3 -> cents>0
                        else -> cents>0 && account!=null && category!=null && d in 1..period.lengthOfMonth()
                    }
                    Button({submit {
                        val value=requireNotNull(cents)
                        when(tab) {
                            2->store.account(id,note,value)
                            3->store.budget(id,period,value)
                            else->store.record(id,NewTransaction(type,value,category,account,note,date=period.atDay(d)))
                        }
                        amount="";note="";revision++
                    }},enabled=valid) {Text("保存到「${page.title}」")}
                }
            }
        }
        Panel("$period · ${page.rows.size} 笔") {
            var count by remember { mutableIntStateOf(15) }
            page.rows.take(count).forEach { row ->
                Text("${row.txn.date.dayOfMonth}日  ${row.txn.note.ifBlank {row.categoryName}} · ${row.accountName.orEmpty()}")
                AmountText(row.txn.amountCents,type = row.txn.type)
            }
            if(count<page.rows.size) TextButton({count+=15}) {Text("更多流水")}
        }
        }
    }
}

@Composable
private fun PasswordField(value:String, update:(String)->Unit) {
    OutlinedTextField(value,update,label={Text("备份密码 · 至少8位")},singleLine=true,visualTransformation=PasswordVisualTransformation())
}
