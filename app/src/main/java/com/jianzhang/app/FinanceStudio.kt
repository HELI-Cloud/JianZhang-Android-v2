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


@HiltViewModel
class StudioModel @Inject constructor(@com.jianzhang.core.data.ForegroundLedger val repo: LedgerRepository, val books: SeparateBooks) : ViewModel()

internal fun yuan(cents: Long) = "¥" + Money.format(cents)

@Composable
internal fun Panel(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().studioSurface().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Jz.colors.ink)
        content()
    }
}

@Composable
internal fun Field(label: String, text: String, change: (String) -> Unit) {
    OutlinedTextField(text, { change(it.take(80)) }, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth())
}

@Composable
internal fun FinanceStudio(initial: String, back: () -> Unit, navigate: (Any) -> Unit, vm: StudioModel = hiltViewModel()) {
    val repo = vm.repo
    val activeBook by vm.books.current.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(initial) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    fun runTask(task: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                task()
                android.widget.Toast.makeText(context, "已保存", android.widget.Toast.LENGTH_SHORT).show()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                android.widget.Toast.makeText(context, "未完成，请检查输入和重复名称", android.widget.Toast.LENGTH_LONG).show()
            } finally { busy = false }
        }
    }
    Column(Modifier.fillMaxSize().mist().safeDrawingPadding().imePadding().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassBack(back)
            Text("财务中心", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
            TextButton(onClick = { navigate(AnalysisRoute) }) { Text("小简分析") }
        }
        val routes=listOf("计划","订阅","项目","录入","外币","报告","结算")
        var open by rememberSaveable { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Text(listOf("资金规划","固定支出","账本管理","智能记账","外币换算","财务报告","退款与报销")
                [routes.indexOf(tab).coerceAtLeast(0)],Modifier.weight(1f),color=Jz.colors.ink,style=MaterialTheme.typography.headlineSmall)
            TextButton({open=!open}) { Text(if(open) "收起" else "全部工具  ⌄") }
        }
        if(open) StudioOptions(routes,routes.indexOf(tab)) { if(!busy){tab=routes[it];open=false} }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        key(tab) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (tab) {
                    "订阅" -> Subscriptions(repo) { navigate(RecurringRoute) }
                    "项目" -> if(activeBook!=null) {
                        Panel("当前独立账本") {
                            Text(activeBook?.second.orEmpty())
                            Text("返回总账后在独立账本列表中备份、恢复及切换账本。")
                        }
                    } else BookWorkspace(vm.books, ::runTask) { Projects(repo, ::runTask) }
                    "录入", "外币" -> SmartInput(repo, tab == "外币", ::runTask)
                    "报告" -> Reports(repo)
                    "结算" -> Reconciliation(repo, ::runTask)
                    else -> Plan(repo, ::runTask) { navigate(BudgetRoute) }
                }
            }
        }
    }
}

internal typealias Submit = (suspend () -> Unit) -> Unit

@Composable
private fun ColumnScope.Plan(repo: LedgerRepository, submit: Submit, budget: () -> Unit) {
    val now = LocalDate.now()
    val month = YearMonth.from(now)
    val rules by repo.recurring.collectAsStateWithLifecycle(emptyList())
    val settings by repo.suite.collectAsStateWithLifecycle(null)
    val limits by remember(month) { repo.observeBudgets(month) }.collectAsStateWithLifecycle(emptyList())
    val sums by remember(month) { repo.observeSums(month) }.collectAsStateWithLifecycle(null)
    val cap = limits.firstOrNull { it.categoryId == null }?.amountCents ?: limits.sumOf { it.amountCents }
    val due = upcoming(rules, now, month.atEndOfMonth()).sumOf { it.rule.amountCents }
    val opts = settings ?: return
    val reserve = opts["reserve:${month.year * 100 + month.monthValue}"]?.toLongOrNull() ?: 0L
    val plan = spendingPlan(cap, sums?.expenseCents ?: 0, due, reserve, month.lengthOfMonth() - now.dayOfMonth + 1)
    Panel("本月自由预算") {
        StudioSummary("扣除固定支出与预留后",if(cap==0L) "尚未设置月预算" else yuan(plan.allowed),
            "今日可用参考  "+yuan(plan.daily),progress = if(cap>0) 1f-plan.allowed.toFloat()/cap else null)
        Text("未到期固定支出  ${yuan(due)}\n本月储蓄预留  ${yuan(reserve)}\n日均可用  ${yuan(plan.daily)}")
        var amount by remember { mutableStateOf(Money.format(reserve)) }
        Field("本月尚未划出的预留（元）", amount) { amount = it }
        Row {
            TextButton(onClick = budget) { Text("设置预算") }
            TextButton(onClick = { submit {
                val cents = requireNotNull(Money.parseToCents(amount))
                require(cents in 0..99999999999L)
                repo.putOption("reserve:${month.year * 100 + month.monthValue}", cents.toString())
            } }) { Text("保存预留") }
        }
    }
    Panel("储蓄目标") {
        val accounts by repo.activeAccounts.collectAsStateWithLifecycle(emptyList())
        Text("手动进度不动余额。自动储蓄只生成账本内转账，不操作银行账户。恢复备份后需重启规则。",color=Jz.colors.ink2)
        opts.filterKeys { it.startsWith("goal:") }.forEach { (key,value) ->
            val parts = value.split('|')
            val target = parts.getOrNull(1)?.toLongOrNull() ?: return@forEach
            val saved = parts.getOrNull(2)?.toLongOrNull() ?: return@forEach
            if (target <= 0) return@forEach
            StudioSummary(parts.first(),yuan(saved),"目标 "+yuan(target)+" · 还差 "+yuan((target-saved).coerceAtLeast(0)),progress = saved.toFloat()/target)
            var add by remember(key, saved) { mutableStateOf("") }
            Field("存入或取出（负数）", add) { add = it }
            Row {
                TextButton(onClick = { submit {
                    repo.changeGoal(key.substringAfter(':').toLong(),requireNotNull(Money.parseToCents(add)))
                } }) { Text("更新进度") }
                if (saved >= target) Text("已达成", color = Jz.colors.income)
            }
            val id=key.substringAfter(':').toLongOrNull() ?: return@forEach
            androidx.compose.runtime.key(id) {
                GoalControls(repo,id,parts.first(),target,submit)
                SavingRule(repo,accounts,id,opts,submit)
                HorizontalDivider(Modifier.padding(vertical=8.dp))
            }
        }
        var name by rememberSaveable { mutableStateOf("") }
        var target by rememberSaveable { mutableStateOf("") }
        Field("新目标名称", name) { name = it.take(32) }
        Field("目标金额", target) { target = it }
        Button(onClick = { submit {
            val cents = requireNotNull(Money.parseToCents(target))
            require(cents in 1..99999999999L && name.trim().length in 1..32 && '|' !in name)
            repo.putOption("goal:${System.currentTimeMillis()}", "$name|$cents|0")
            name = ""; target = ""
        } }) { Text("创建目标") }
    }
}

@Composable
private fun Subscriptions(repo: LedgerRepository, manage: () -> Unit) {
    val rules by repo.recurring.collectAsStateWithLifecycle(emptyList())
    val balances by repo.accountBalances.collectAsStateWithLifecycle(emptyList())
    val now = LocalDate.now()
    val year = remember(now, rules) { upcoming(rules, now, now.plusYears(1).minusDays(1)) }
    val cost = year.sumOf { it.rule.amountCents }
    Panel("订阅与固定支出") {
        StudioSummary("未来一年预计扣款",yuan(cost),"共 ${year.size} 次 · 点柱形查看每月金额")
        val months=List(12){YearMonth.from(now).plusMonths(it.toLong())}
        FlowRibbon(months.map { m -> m.monthValue.toString()+"月" to year.filter {YearMonth.from(it.date)==m}.sumOf {it.rule.amountCents} },"未来十二个自然月 · 本月从今天起")
        Text("月均 " + yuan(cost / 12) + "  ·  按已启用的周期支出估算")
        Button(onClick = manage) { Text("新增、暂停或调整周期") }
    }
    Panel("未来 30 天") {
        val left = balances.associate { it.account.id to it.balanceCents }.toMutableMap()
        val soon = year.filter { it.date < now.plusDays(30) }
        if (soon.isEmpty()) Text("没有计划中的固定支出")
        soon.forEach { (date, rule) ->
            val balance = rule.accountId?.let { left[it]?.minus(rule.amountCents) }
            if (balance != null) left[requireNotNull(rule.accountId)] = balance
            Text("$date   " + rule.note.ifBlank { "固定支出" } + "  " + yuan(rule.amountCents))
            if (balance != null && balance < 0) Text("按当前余额预计缺口 " + yuan(-balance), color = Jz.colors.expense)
        }
    }
}

@Composable
private fun Projects(repo: LedgerRepository, submit: Submit) {
    val tags by repo.tags.collectAsStateWithLifecycle(emptyList())
    val books = tags.filter { it.name.startsWith("账本·") }
    var title by rememberSaveable { mutableStateOf("") }
    val m = YearMonth.now()
    Panel("共享项目账本") {
        Text("共享账户。记账时选择「账本·名称」标签，账本和洞察按标签筛选。未选择的流水留在总账。")
        Field("账本名称", title) { title = it }
        Button(onClick = { submit {
            require(title.isNotBlank() && title.length <= 24 && books.none { it.name == "账本·" + title.trim() })
            repo.saveTag(null, "账本·" + title.trim(), "#3478F6")
            title = ""
        } }) { Text("创建项目") }
    }
    books.forEach { book ->
        val summary by remember(m, book.id) { repo.observeTagSummary(m.atDay(1).toString(),m.plusMonths(1).atDay(1).toString(),book.id) }.collectAsStateWithLifecycle(null)
        Panel(book.name) {
            summary?.let { Text("本月成本  ${yuan(it.expenseCents)}    收入  ${yuan(it.incomeCents)}\n结余  ${yuan(it.netCents)}") }
        }
    }
}

@Composable
private fun SavingRule(repo:LedgerRepository,accounts:List<Account>,id:Long,opts:Map<String,String>,submit:Submit) {
    val rule=opts["saving:$id"]?.split('|')
    var open by remember {mutableStateOf(false)}
    var from by remember(rule){mutableStateOf(rule?.getOrNull(0)?.toLongOrNull())}
    var to by remember(rule){mutableStateOf(rule?.getOrNull(1)?.toLongOrNull())}
    var value by remember(rule){mutableStateOf(rule?.getOrNull(2)?.toLongOrNull()?.let {Money.format(it,false)} ?: "")}
    var day by remember(rule){mutableStateOf(rule?.getOrNull(3) ?: "1")}
    TextButton({open=!open}) {
        Text(if(rule==null)"设置自动储蓄" else "自动储蓄 · 每月 ${rule.getOrNull(3)} 日  ¥${Money.format(rule.getOrNull(2)?.toLongOrNull() ?: 0L,false)}")
    }
    opts["posted:$id"]?.let {Text("上次执行月份 $it",color=Jz.colors.ink2)}
    if(!open) return
    Text("归档相关账户会停用本规则。每月执行一次，月底自动缩短。余额不足时本月重试，达到目标即停。需两个有效账户。")
    for(i in 0..1) {
        Text(if(i==0)"转出账户" else "存入账户")
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            accounts.forEach { a ->
                FilterChip((if(i==0)from else to)==a.id,{if(i==0)from=a.id else to=a.id},{Text(a.name)})
            }
        }
    }
    Field("每月金额",value){value=it}
    Field("执行日 1–31",day){day=it.take(2)}
    Button(enabled=accounts.any { it.id==from } && accounts.any { it.id==to } && from!=to && (Money.parseToCents(value) ?: 0)>0 &&
        (day.toIntOrNull() ?: 0) in 1..31,onClick={submit {
        repo.configureSaving(id,requireNotNull(from),requireNotNull(to),requireNotNull(Money.parseToCents(value)),day.toInt())
        open=false
    }}){Text("确认启用月度转账")}
    if(rule!=null) TextButton({submit {repo.putOption("saving:$id",null);open=false}}){Text("停用自动储蓄")}
}

@Composable
private fun GoalControls(repo:LedgerRepository,id:Long,title:String,target:Long,submit:Submit) {
    var mode by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    Row {
        TextButton({
            name=title
            amount=Money.format(target,false).replace(",","")
            mode=1
        }) { Text("编辑目标") }
        TextButton({mode=2}) { Text("移除目标",color=Jz.colors.expense) }
    }
    if(mode==0) return
    val deleting=mode==2
    val cents=Money.parseToCents(amount) ?: 0L
    AlertDialog(
        onDismissRequest={mode=0},
        title={Text(if(deleting) "移除「$title」？" else "编辑储蓄目标")},
        text={
            if(deleting) Text("目标进度和自动储蓄规则将移除，已记转账和账户余额不变。")
            else Column(Modifier.verticalScroll(rememberScrollState())) {
                Field("目标名称",name){name=it.take(32)}
                Field("目标金额",amount){amount=it}
                Text("已存金额保持不变。",color=Jz.colors.ink2)
            }
        },
        dismissButton={TextButton({mode=0}) {Text("取消")}},
        confirmButton={
            TextButton(enabled=deleting || (name.isNotBlank() && '|' !in name && cents in 1..99999999999L),
                onClick={submit {
                    if(deleting) repo.removeGoal(id) else repo.editGoal(id,name,cents)
                    mode=0
                }}) {Text(if(deleting) "确认移除" else "保存")}
        }
    )
}
