package com.jianzhang.app
import androidx.compose.ui.graphics.toArgb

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


@Composable
internal fun Reconciliation(repo: LedgerRepository, submit: Submit) {
    var monthText by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val month = YearMonth.parse(monthText)
    val rows by remember(month) { repo.observeTransactions(month) }.collectAsStateWithLifecycle(emptyList())
    val links by repo.suite.collectAsStateWithLifecycle(emptyMap())
    var id by remember(month) { mutableStateOf<Long?>(null) }
    var amount by remember(id) { mutableStateOf("") }
    var repayment by remember { mutableStateOf(false) }
    Panel("退款与报销") {
        MonthControl(month, { monthText = month.minusMonths(1).toString() }, { monthText = month.plusMonths(1).toString() })
        Text("选择原支出。实际到账时计入原账户的收入，报告另列回款，不冲改历史支出。")
        var query by remember { mutableStateOf("") }
        Field("按备注或分类查找", query) { query = it }
        val expenses = rows.filter { it.txn.type == TxnType.EXPENSE && (it.txn.note + it.categoryName).contains(query) }
        if (expenses.isEmpty()) Text("没有匹配的支出")
        LazyExpenseList(expenses) { id = it }
        val source = rows.find { it.txn.id == id } ?: return@Panel
        val received by produceState(0L, id, links) {
            value = links.filter { it.key.startsWith("return:") && it.value == id.toString() }.keys
                .sumOf { repo.transaction(it.substringAfter(':').toLong())?.amountCents ?: 0L }
        }
        StudioSummary(source.txn.note.ifBlank {source.categoryName},"待结算 "+yuan(source.txn.amountCents-received),
            "已到账 "+yuan(received)+" / "+yuan(source.txn.amountCents),progress = received.toFloat()/source.txn.amountCents.coerceAtLeast(1))
        Row {
            FilterChip(!repayment,{ repayment = false },{ Text("退款") })
            FilterChip(repayment,{ repayment = true },{ Text("报销") })
        }
        Field("实际到账金额",amount) { amount = it }
        val cents = Money.parseToCents(amount) ?: 0
        Button(enabled = cents > 0 && cents <= source.txn.amountCents - received, onClick = {
            submit { repo.receiveReturn(source.txn.id,cents,repayment); amount = ""; id = null }
        }) { Text("确认已到账") }
    }
}

@Composable
private fun LazyExpenseList(rows: List<TxnWithCategory>, pick: (Long) -> Unit) {
    androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxWidth().heightIn(max = 200.dp)) {
        items(rows.size) { i ->
            val row = rows[i]
            TextButton(onClick = { pick(row.txn.id) }) {
                Text("${row.txn.date}  ${row.txn.note.ifBlank { row.categoryName }}  ${yuan(row.txn.amountCents)}")
            }
        }
    }
}

@Composable
internal fun Reports(repo: LedgerRepository) {
    var year by rememberSaveable { mutableStateOf(false) }
    var period by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val month = YearMonth.parse(period)
    val start = if (year) month.withMonth(1) else month
    val end = start.plusMonths(if (year) 12 else 1)
    val records by remember(start,end) { repo.observeTransactions(start.atDay(1).toString(),end.atDay(1).toString()) }
        .collectAsStateWithLifecycle(emptyList())
    val links by repo.suite.collectAsStateWithLifecycle(emptyMap())
    val title = if (year) "${start.year} 年度报告" else "$start 月度报告"
    val lines = remember(records,links,start,end) {
        val expenses = records.filter { it.txn.type == TxnType.EXPENSE }
        val paid = expenses.sumOf { it.txn.amountCents }
        val income = records.filter { it.txn.type == TxnType.INCOME }.sumOf { it.txn.amountCents }
        val returned = records.filter { links.containsKey("return:${it.txn.id}") }.sumOf { it.txn.amountCents }
        val days = expenses.map { it.txn.date }.distinct().count {it<=LocalDate.now()}
        val elapsed = java.time.temporal.ChronoUnit.DAYS.between(start.atDay(1), minOf(LocalDate.now().plusDays(1),end.atDay(1)))
        buildList {
            add("流水 ${records.size} 笔    消费 $days 天    无消费 ${(elapsed-days).coerceAtLeast(0)} 天")
            add("普通收入  " + yuan(income - returned))
            add("支出  " + yuan(paid))
            add("退款及报销到账  " + yuan(returned))
            add("期间结余  " + yuan(income-paid))
            expenses.maxByOrNull {it.txn.amountCents}?.let { add("最大单笔  "+it.txn.date+" · "+it.categoryName.take(12)+"  "+yuan(it.txn.amountCents)) }
            expenses.groupBy {it.txn.date}.mapValues {(_,rows)->rows.sumOf {it.txn.amountCents}}.maxByOrNull {it.value}?.let {
                add("支出最高日  "+it.key+"  "+yuan(it.value))
            }
            add("分类支出 · 从高到低")
            expenses.groupBy { it.categoryName }.mapValues { e -> e.value.sumOf { it.txn.amountCents } }
                .toList().sortedByDescending { it.second }.forEach { add(it.first.take(16) + "   " + yuan(it.second)) }
        }
    }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val color=Jz.colors.action.toArgb()
    val imageExport=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if(uri!=null) scope.launch {
            val ok=withContext(Dispatchers.IO) { runCatching {
                require(lines.size<=180)
                val bmp=androidx.core.graphics.createBitmap(1080,360+lines.size*83,android.graphics.Bitmap.Config.ARGB_8888)
                try {
                    val canvas=android.graphics.Canvas(bmp)
                    canvas.drawColor(android.graphics.Color.WHITE)
                    val p=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                    p.color=color
                    canvas.drawRoundRect(35f,35f,1045f,265f,32f,32f,p)
                    p.color=if(android.graphics.Color.luminance(color)<.38f) android.graphics.Color.WHITE else android.graphics.Color.BLACK
                    p.textSize=35f
                    canvas.drawText("简账    /    财务回顾",84f,108f,p)
                    p.textSize=61f
                    canvas.drawText(title,84f,203f,p)
                    lines.forEachIndexed { index,line ->
                        p.color=if(index==5) color else android.graphics.Color.rgb(26,36,54)
                        p.textSize=37f
                        if(p.measureText(line)>935f) p.textSize*=935f/p.measureText(line)
                        canvas.drawText(line,72f,353f+index*83f,p)
                    }
                    requireNotNull(ctx.contentResolver.openOutputStream(uri,"wt")).use { check(bmp.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)) }
                } finally {bmp.recycle()}
            }.isSuccess }
            android.widget.Toast.makeText(ctx,if(ok)"报告长图已保存" else "导出失败，分类过多时请使用 PDF",android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching {
                val pdf = android.graphics.pdf.PdfDocument()
                try {
                    lines.chunked(22).forEachIndexed { i, content ->
                        val page = pdf.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(595,842,i+1).create())
                        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                        paint.color=color
                        page.canvas.drawRect(0f,0f,595f,9f,paint)
                        paint.color=android.graphics.Color.rgb(22,36,59)
                        paint.textSize=12f
                        page.canvas.drawText("${i+1}  /  ${(lines.size+21)/22}",510f,800f,paint)
                        paint.textSize = 24f
                        page.canvas.drawText("简账  /  $title",40f,62f,paint)
                        paint.textSize = 16f
                        content.forEachIndexed { j, line -> page.canvas.drawText(line,40f,110f+j*30f,paint) }
                        pdf.finishPage(page)
                    }
                    requireNotNull(ctx.contentResolver.openOutputStream(uri)).use { pdf.writeTo(it) }
                } finally { pdf.close() }
            }.isSuccess }
            android.widget.Toast.makeText(ctx, if (ok) "报告已导出" else "导出失败", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    Panel(title) {
        Row {
            FilterChip(!year,{year = false},{ Text("月度") })
            FilterChip(year,{year = true},{ Text("年度") })
            MonthControl(month,{ period = month.minusMonths(if(year) 12 else 1).toString() },
                { period = minOf(YearMonth.now(),month.plusMonths(if(year) 12 else 1)).toString() })
        }
        val out=records.filter {it.txn.type==TxnType.EXPENSE}
        val earned=records.filter {it.txn.type==TxnType.INCOME}.sumOf {it.txn.amountCents}
        StudioSummary(title+" · 结余",yuan(earned-out.sumOf {it.txn.amountCents}),lines.first())
        val periods=if(year) List(12){ i->"${i+1}月" to out.filter {it.txn.date.monthValue==i+1}.sumOf {it.txn.amountCents} }
            else List(month.lengthOfMonth()){i->"${i+1}日" to out.filter {it.txn.date.dayOfMonth==i+1}.sumOf {it.txn.amountCents}}
        FlowRibbon(periods,if(year)"月度支出" else "每日支出")
        lines.drop(1).forEach { Text(it) }
        OutlinedButton(onClick={imageExport.launch("简账-$title.png")}) {Text("保存报告长图")}
        Button(onClick = { export.launch("简账-$title.pdf") }) { Text("导出汇总 PDF") }
    }
}
