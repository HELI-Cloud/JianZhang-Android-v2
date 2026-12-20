package com.jianzhang.app

import android.app.PendingIntent
import android.appwidget.*
import android.content.*
import androidx.core.net.toUri
import android.widget.RemoteViews
import com.jianzhang.core.data.*
import com.jianzhang.core.common.Money
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.time.*

open class FigureWidget:AppWidgetProvider() {
    override fun onUpdate(context:Context,manager:AppWidgetManager,ids:IntArray) {
        val token=goAsync()
        LedgerWidgets.refresh(context.applicationContext){token.finish()}
    }
}

class TodayWidget:FigureWidget()
class MonthWidget:FigureWidget()
class IncomeWidget:FigureWidget()
class NetWidget:FigureWidget()
class BudgetWidget:FigureWidget()
class WorthWidget:FigureWidget()
class DueWidget:FigureWidget()
class GoalsWidget:FigureWidget()

internal object LedgerWidgets {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private val serial=kotlinx.coroutines.sync.Mutex()
    private val types=listOf(TodayWidget::class.java,MonthWidget::class.java,IncomeWidget::class.java,NetWidget::class.java,BudgetWidget::class.java,WorthWidget::class.java,DueWidget::class.java,GoalsWidget::class.java)
    private val labels=listOf("今日支出","本月支出","本月收入","本月结余","预算剩余","净资产","七日待扣","储蓄进度")
    private val targets=listOf("ledger","ledger","stats","stats","budget","wallet","subscriptions","studio")
    private val inks=listOf(R.drawable.figure_today, R.drawable.figure_month, R.drawable.figure_income, R.drawable.figure_net, R.drawable.figure_budget, R.drawable.figure_worth, R.drawable.figure_due, R.drawable.figure_goals)
    internal fun widgetView(context:Context,i:Int,values:List<String>?):RemoteViews {
        val remote=RemoteViews(context.packageName,R.layout.figure_widget)
        remote.setTextViewText(R.id.figure_title,labels[i]+"  ·  总账")
        remote.setTextViewText(R.id.figure_value,values?.get(i) ?: "••••")
        remote.setTextViewText(R.id.figure_hint,if(values==null)"打开简账  ›" else "${LocalTime.now().toString().take(5)} 更新  ›")
        remote.setInt(R.id.figure_body,"setBackgroundResource",inks[i])
        val intent=Intent(context,MainActivity::class.java).apply {
            data=(context.getString(R.string.open_scheme)+"://open?target="+targets[i]).toUri()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        remote.setOnClickPendingIntent(R.id.figure_body,PendingIntent.getActivity(context,9030+i,intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        return remote
    }

    fun refresh(context:Context,finish:()->Unit={}) {
        scope.launch {
            try {
                serial.lock()
                try {
                    val mgr=AppWidgetManager.getInstance(context)
                    val ids=types.map {mgr.getAppWidgetIds(ComponentName(context,it))}
                    if(ids.none {it.isNotEmpty()}) return@launch
                    val entry=context.reminderEntryPoint()
                    fun render(values:List<String>?) {
                        ids.forEachIndexed { i,array ->
                            if(array.isNotEmpty()) {
                                val remote=widgetView(context,i,values)
                                mgr.updateAppWidget(array,remote)
                            }
                        }
                    }
                    val data=runCatching {withTimeout(6000) {
                        if(!entry.settingsStore().snapshot().showWidgetFigures) return@withTimeout null
                        val figures=values(entry.repository(),LocalDate.now())
                        if(entry.settingsStore().snapshot().showWidgetFigures) figures else null
                    }}.getOrNull()
                    render(data)
                } finally {serial.unlock()}
            } catch(_:Exception) { /* launcher unavailable */ } finally {finish()}
        }
    }

    suspend fun values(repo:LedgerRepository,now:LocalDate):List<String> {
        val m=YearMonth.from(now)
        val month=repo.observeSums(m).first()
        val today=repo.observeRangeSums(now.toString(),now.plusDays(1).toString()).first()
        val limits=repo.budgets(m)
        val cap=limits.firstOrNull {it.categoryId==null}?.amountCents ?: limits.sumOf {it.amountCents}
        val due=upcoming(repo.recurring.first(),now,now.plusDays(6)).sumOf {it.rule.amountCents}
        val goals=repo.suite.first().filterKeys {it.startsWith("goal:")}.values.map {it.split('|')}
        fun money(n:Long)="¥"+Money.format(n)
        return listOf(money(today.expenseCents),money(month.expenseCents),money(month.incomeCents),money(month.netCents),
            if(cap==0L)"未设置" else money(cap-month.expenseCents),money(repo.observeNetWorth().first().totalCents),money(due),
            if(goals.isEmpty())"暂无目标" else money(goals.sumOf {it.getOrNull(2)?.toLongOrNull() ?: 0L}))
    }
}
