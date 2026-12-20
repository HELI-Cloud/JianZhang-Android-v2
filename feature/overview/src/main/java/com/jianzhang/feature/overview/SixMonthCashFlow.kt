package com.jianzhang.feature.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jianzhang.core.common.Dates
import com.jianzhang.core.common.Money
import com.jianzhang.core.designsystem.AtlasChip
import com.jianzhang.core.designsystem.AtlasTokens
import com.jianzhang.core.designsystem.Jz
import com.jianzhang.core.designsystem.MoneyLabel
import com.jianzhang.core.model.MonthAggregate

private enum class CashFlowChart(val label: String) { Bars("柱状图"), Lines("折线图") }

/** Data and hit targets are shared by both plots. There is no per-frame animation or query. */
@Composable
fun SixMonthCashFlow(months: List<MonthAggregate>, modifier: Modifier = Modifier) {
    if (months.isEmpty()) return
    var chart by rememberSaveable { mutableStateOf(CashFlowChart.Bars) }
    val selected = rememberSaveable(months.last().month.toString()) { mutableIntStateOf(months.lastIndex) }
    val peak = months.maxOf { maxOf(it.incomeCents, it.expenseCents) }
    val colors = Jz.colors
    val axisWidth = 51.dp
    val active = months[selected.intValue.coerceIn(months.indices)]

    Column(
        modifier.fillMaxWidth().background(colors.surface, AtlasTokens.cardShape).padding(AtlasTokens.cardPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("近 6 月收支", style = MaterialTheme.typography.headlineMedium, color = colors.ink,
            modifier = Modifier.semantics { heading() })
        Text("${Dates.cnMonth(months.first().month)} – ${Dates.cnMonth(months.last().month)}",
            style = MaterialTheme.typography.labelSmall, color = colors.ink2)
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CashFlowChart.entries.forEach { mode ->
                AtlasChip(mode.label, chart == mode, onClick = { chart = mode }, compact = true)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SeriesLegend("收入", colors.income)
            SeriesLegend("支出", colors.expense)
        }
        if (peak == 0L) {
            Text("这 6 个月没有记入收入或支出", style = MaterialTheme.typography.bodyMedium, color = colors.ink2,
                modifier = Modifier.padding(vertical = 14.dp))
        } else {
            Row(Modifier.fillMaxWidth().height(132.dp)) {
                Column(Modifier.width(axisWidth).height(132.dp).padding(end = 4.dp, bottom = 3.dp),
                    verticalArrangement = Arrangement.SpaceBetween) {
                    val axisLabel = (if (peak >= 1_000_000) "约 ¥ " else "¥ ") + Money.formatCompact(peak)
                    Text(axisLabel, style = MaterialTheme.typography.labelSmall, color = colors.ink2)
                    Text("0", style = MaterialTheme.typography.labelSmall, color = colors.ink2)
                }
                CashFlowPlot(months, peak, chart, selected = { selected.intValue },
                    onSelect = { selected.intValue = it }, modifier = Modifier.weight(1f).height(132.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = if (peak > 0) axisWidth else 0.dp).selectableGroup()) {
            months.forEachIndexed { i, row ->
                val isSelected = selected.intValue == i
                Box(Modifier.weight(1f).heightIn(min = AtlasTokens.touchTarget).clip(AtlasTokens.chipShape)
                    .selectable(isSelected, role = Role.Tab, onClick = { selected.intValue = i })
                    .semantics { contentDescription = Dates.cnMonth(row.month) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${row.month.monthValue}月", style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) colors.accent else colors.ink2)
                }
            }
        }
        Column(Modifier.fillMaxWidth().background(colors.bg, AtlasTokens.chipShape).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(Dates.cnMonth(active.month), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = colors.ink)
                IconButton(onClick = { selected.intValue-- }, enabled = selected.intValue > 0,
                    modifier = Modifier.size(AtlasTokens.touchTarget)) {
                    Icon(Icons.Outlined.ChevronLeft, "上一个月的读数")
                }
                IconButton(onClick = { selected.intValue++ }, enabled = selected.intValue < months.lastIndex,
                    modifier = Modifier.size(AtlasTokens.touchTarget)) {
                    Icon(Icons.Outlined.ChevronRight, "下一个月的读数")
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ExactValue("收入", active.incomeCents, colors.income, Modifier.weight(1f))
                ExactValue("支出", active.expenseCents, colors.expense, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CashFlowPlot(
    months: List<MonthAggregate>,
    peak: Long,
    chart: CashFlowChart,
    selected: () -> Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
) {
    val colors = Jz.colors
    val selectMonth by rememberUpdatedState(onSelect)
    Box(
        modifier.pointerInput(months.size) {
            detectTapGestures { tap ->
                if (size.width > 0) {
                    selectMonth((tap.x / size.width * months.size).toInt().coerceIn(months.indices))
                }
            }
        }.drawWithCache {
            val top = 6.dp.toPx()
            val bottom = (size.height - 6.dp.toPx()).coerceAtLeast(top)
            val step = size.width / months.size
            val barWidth = minOf(12.dp.toPx(), step * .26f)
            val barGap = minOf(2.dp.toPx(), step * .06f)
            val stroke = 2.dp.toPx()
            val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx()))
            fun point(index: Int, amount: Long): Offset = Offset(step * (index + .5f),
                bottom - (amount.toDouble() / peak).toFloat() * (bottom - top))
            val income = months.mapIndexed { index, month -> point(index, month.incomeCents) }
            val expense = months.mapIndexed { index, month -> point(index, month.expenseCents) }
            fun line(points: List<Offset>) = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            val incomeLine = if (chart == CashFlowChart.Lines) line(income) else null
            val expenseLine = if (chart == CashFlowChart.Lines) line(expense) else null
            val guides = List(4) { top + (bottom - top) * it / 3 }
            onDrawBehind {
                val index = selected().coerceIn(months.indices)
                drawRect(colors.selection.copy(alpha = .54f), Offset(step * index, top), Size(step, bottom - top))
                guides.forEach { y -> drawLine(colors.line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx()) }
                if (chart == CashFlowChart.Bars) {
                    income.forEachIndexed { i, a ->
                        val b = expense[i]
                        if (a.y < bottom) drawRoundRect(colors.income, Offset(a.x - barWidth - barGap, a.y),
                            Size(barWidth, bottom - a.y), CornerRadius(2.dp.toPx()))
                        if (b.y < bottom) drawRoundRect(colors.expense, Offset(b.x + barGap, b.y),
                            Size(barWidth, bottom - b.y), CornerRadius(2.dp.toPx()))
                    }
                } else {
                    if (incomeLine != null) drawPath(incomeLine, colors.income, style = Stroke(stroke, cap = StrokeCap.Round))
                    if (expenseLine != null) drawPath(expenseLine, colors.expense, style = Stroke(stroke, cap = StrokeCap.Round, pathEffect = dash))
                    drawCircle(colors.income, 3.dp.toPx(), income[index])
                    drawCircle(colors.expense, 4.5.dp.toPx(), expense[index], style = Stroke(stroke))
                }
            }
        },
    )
}

@Composable
private fun SeriesLegend(label: String, tone: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(tone, AtlasTokens.pill))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Jz.colors.ink2)
    }
}

@Composable
private fun ExactValue(label: String, amount: Long, tone: Color, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Jz.colors.ink2)
        MoneyLabel("¥ " + Money.format(amount), style = MaterialTheme.typography.titleMedium, color = tone)
    }
}
