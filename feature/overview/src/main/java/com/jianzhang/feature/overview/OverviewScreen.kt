package com.jianzhang.feature.overview

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clip
import com.jianzhang.core.designsystem.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.sp
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jianzhang.core.common.Dates
import com.jianzhang.core.common.Money
import com.jianzhang.core.designsystem.AtlasHeaderActions
import com.jianzhang.core.designsystem.AtlasLazyScreen
import com.jianzhang.core.designsystem.AtlasPrimaryAction
import com.jianzhang.core.designsystem.AtlasTokens
import com.jianzhang.core.designsystem.MoneyLabel
import com.jianzhang.core.designsystem.MonthControl
import com.jianzhang.core.designsystem.EmptyState
import com.jianzhang.core.designsystem.GaugeBar
import com.jianzhang.core.designsystem.GaugeScale
import com.jianzhang.core.designsystem.Jz
import com.jianzhang.core.designsystem.PageHeader
import com.jianzhang.core.designsystem.SectionTitle
import com.jianzhang.core.model.CategoryTotal
import com.jianzhang.core.model.TxnType

@Composable
fun OverviewScreen(
    onStudio: (String) -> Unit,
    onOpenRecord: () -> Unit,
    onRepeat: (Long) -> Unit,
    onRecordDay: (java.time.LocalDate) -> Unit,
    onChat: () -> Unit,
    onSearchLedger: () -> Unit,
    onOpenLedger: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenBudget: () -> Unit,
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onOpenMine: () -> Unit,
    onShare: () -> Unit,
    viewModel: OverviewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val ticket by viewModel.ticket.collectAsStateWithLifecycle()
    val options by viewModel.options.collectAsStateWithLifecycle()
    val rules by viewModel.schedule.collectAsStateWithLifecycle()
    var stop by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(1) }
    val page = Jz.space.page
    val currentMonth = state.month == java.time.YearMonth.now()
    AtlasLazyScreen(modifier = modifier, showCanopy = false) {
        item(key = "overview-heading") {
            DailyStage(ticket, state, onSearchLedger, viewModel::selectDay, onOpenMine, onShare, onEdit, onRecordDay, onOpenBudget, onRepeat,
                options, rules, viewModel::mode, onStudio, onOpenAccounts, stop, { stop = it },onChat)
        }
        if (stop != 2) return@AtlasLazyScreen
        item(key = "overview-balances") {
            HomeBalancePanel(state.accounts, state.summary, state.loading, onOpenAccounts, state.monthlyTrend.map { it.incomeCents - it.expenseCents },
                { MonthControl(state.month, viewModel::previousMonth, viewModel::nextMonth) },
                modifier = Modifier.padding(horizontal = page))
        }
        homeRecentTransactions(state, onOpenRecord, onOpenLedger, onEdit)
        item(key = "overview-six-month-cash-flow") {
            SixMonthCashFlow(state.monthlyTrend, Modifier.padding(horizontal = page, vertical = 12.dp))
        }
        item {
            Column(Modifier.padding(horizontal = Jz.space.page, vertical = 12.dp)
                .background(Jz.colors.surface, AtlasTokens.cardShape).padding(AtlasTokens.cardPadding)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (currentMonth) "本月预算" else "所选月预算", style = MaterialTheme.typography.headlineMedium,
                        color = Jz.colors.ink, modifier = Modifier.weight(1f))
                    if (state.totalBudgetCents > 0) TextButton(onClick = onOpenBudget) { Text("预算详情") }
                }
                if (state.loading) {
                    Text("正在读取预算…", color = Jz.colors.ink2, style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(vertical = 12.dp))
                } else if (state.totalBudgetCents <= 0) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("还没有预算", color = Jz.colors.ink2, modifier = Modifier.weight(1f))
                        TextButton(onClick = onOpenBudget) { Text("去设置") }
                    }
                } else {
                    val over = state.budgetProgress > 1f
                    Text(if (over) "已超支" else "剩余预算", style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink2)
                    MoneyLabel("¥ " + Money.format(if (over) -state.budgetRemaining else state.budgetRemaining),
                        Modifier.padding(top = 4.dp, bottom = 11.dp),
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (over) Jz.colors.expense else Jz.colors.ink)
                    GaugeBar(progress = state.budgetProgress, over = over, height = 26.dp, ticks = 24)
                    Spacer(Modifier.height(5.dp))
                    GaugeScale(
                        listOf(
                            "0",
                            Money.formatAxis(state.totalBudgetCents / 2),
                            Money.formatAxis(state.totalBudgetCents),
                        ),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = if (!currentMonth) {
                                "预算使用率 " + (state.budgetProgress * 100).roundToInt() + "%"
                            } else if (state.budgetProgress > 1f) {
                                "已超支 ${Money.format(-state.budgetRemaining)}"
                            } else {
                                "已用 ${(state.budgetProgress * 100).roundToInt().coerceAtLeast(0)}%"
                            },
                            color = if (state.budgetProgress > 1f) Jz.colors.expense else Jz.colors.ink2,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (!currentMonth) "" else "日均可用 ${Money.format(state.dailyAvailable)}",
                            color = Jz.colors.ink2,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (state.budgetRows.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        state.budgetRows.take(4).forEach { row ->
                            val progress = if (row.amountCents <= 0) 0f else row.spentCents.toFloat() / row.amountCents
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = row.name,
                                    color = Jz.colors.ink2,
                                    modifier = Modifier.weight(0.30f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Box(Modifier.weight(0.42f).padding(horizontal = 8.dp)) {
                                    GaugeBar(progress, height = 10.dp, ticks = 8, over = progress > 1f)
                                }
                                Text(
                                    text = Money.formatCompact(row.spentCents),
                                    color = if (progress > 1f) Jz.colors.expense else Jz.colors.ink,
                                    modifier = Modifier.weight(0.28f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontFamily = Jz.fontFamily,
                                    textAlign = TextAlign.End,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = Jz.space.page)) {
                SectionTitle("分类占比", right = "点按扇区读数")
            }
        }
        if (state.categoryTotals.isNotEmpty()) {
            item { CategoryDonut(state.categoryTotals) }
        }
        item {
            Column(Modifier.padding(horizontal = Jz.space.page)) {
                SectionTitle("分类明细", right = "按金额排序")
            }
        }
        if (state.categoryTotals.isEmpty()) {
            item {
                EmptyState(
                    if (currentMonth) "本月还没有支出" else "所选月没有支出",
                    "分类占比会随账本支出更新。",
                    modifier = Modifier.padding(horizontal = Jz.space.page),
                )
            }
        } else {
            items(state.categoryTotals.take(8), key = { it.categoryId ?: -1L }) { total ->
                val max = state.categoryTotals.maxOfOrNull { it.amountCents }?.coerceAtLeast(1) ?: 1
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Jz.space.page, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = total.name,
                        color = Jz.colors.ink2,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(0.30f),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Box(Modifier.weight(0.42f).padding(horizontal = 8.dp)) {
                        GaugeBar(total.amountCents.toFloat() / max, height = 12.dp, ticks = 16)
                    }
                    Text(
                        text = Money.formatCompact(total.amountCents),
                        color = Jz.colors.ink,
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = Jz.fontFamily,
                        modifier = Modifier.weight(0.28f),
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color) {
    Box(Modifier.size(7.dp).background(color))
}

@Composable
private fun CategoryDonut(items: List<CategoryTotal>, modifier: Modifier = Modifier) {
    if (items.isEmpty()) return
    val total = items.sumOf { it.amountCents }.coerceAtLeast(1L)
    var selected by remember(items) { mutableIntStateOf(0) }
    val palette = listOf(
        Jz.colors.accent,
        Jz.colors.income,
        Jz.colors.expense,
        Jz.colors.accent.copy(alpha = 0.62f),
        Jz.colors.income.copy(alpha = 0.55f),
        Jz.colors.expense.copy(alpha = 0.55f),
        Jz.colors.ink2,
        Jz.colors.ink3,
    )
    Column(modifier.padding(horizontal = Jz.space.page)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(140.dp)) {
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(items) {
                            detectTapGestures { offset ->
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val dx = offset.x - center.x
                                val dy = offset.y - center.y
                                val radius = minOf(size.width, size.height) / 2f
                                val distance = hypot(dx, dy)
                                if (distance in radius * 0.46f..radius) {
                                    var degrees = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                                    if (degrees < 0f) degrees += 360f
                                    var start = 0f
                                    items.forEachIndexed { index, item ->
                                        val sweep = item.amountCents.toFloat() / total * 360f
                                        if (degrees >= start && degrees < start + sweep) selected = index
                                        start += sweep
                                    }
                                }
                            }
                        },
                ) {
                    val stroke = 15.dp.toPx()
                    var start = -90f
                    items.forEachIndexed { index, item ->
                        val sweep = item.amountCents.toFloat() / total * 360f
                        val color = palette[index % palette.size]
                        drawArc(
                            color = if (index == selected) color else color.copy(alpha = 0.50f),
                            startAngle = start + 1.2f,
                            sweepAngle = (sweep - 2.4f).coerceAtLeast(0.6f),
                            useCenter = false,
                            style = Stroke(width = if (index == selected) stroke + 3.dp.toPx() else stroke),
                        )
                        start += sweep
                    }
                }
                val current = items[selected.coerceIn(items.indices)]
                Column(
                    Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        current.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = Jz.colors.ink3,
                        maxLines = 1,
                    )
                    Text(
                        Money.format(current.amountCents),
                        style = MaterialTheme.typography.titleMedium,
                        color = Jz.colors.ink,
                        fontFamily = Jz.fontFamily,
                    )
                    Text(
                        "${current.amountCents * 100 / total}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = Jz.colors.accent,
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                items.take(5).forEachIndexed { index, item ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { selected = index }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(7.dp).background(palette[index % palette.size]))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            item.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (index == selected) Jz.colors.ink else Jz.colors.ink2,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            Money.format(item.amountCents),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Jz.colors.ink2,
                            fontFamily = Jz.fontFamily,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}
