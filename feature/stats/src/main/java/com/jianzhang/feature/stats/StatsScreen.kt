package com.jianzhang.feature.stats
import androidx.compose.foundation.gestures.detectHorizontalDragGestures

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.jianzhang.core.designsystem.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jianzhang.core.common.Money
import com.jianzhang.core.designsystem.AtlasHeaderActions
import com.jianzhang.core.designsystem.AtlasChip
import com.jianzhang.core.designsystem.AtlasLazyScreen
import com.jianzhang.core.designsystem.AtlasPassport
import com.jianzhang.core.designsystem.AtlasPassportFigure
import com.jianzhang.core.designsystem.AtlasPrimaryAction
import com.jianzhang.core.designsystem.AtlasPassportTone
import com.jianzhang.core.designsystem.EmptyState
import com.jianzhang.core.designsystem.Jz
import com.jianzhang.core.designsystem.MoneyLabel
import com.jianzhang.core.designsystem.PageHeader
import com.jianzhang.core.designsystem.SectionTitle
import com.jianzhang.core.model.CategoryTotal
import com.jianzhang.core.model.DailyTotal
import com.jianzhang.core.model.MonthAggregate
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun StatsScreen(
    onReport: () -> Unit,
    onOpenMine: () -> Unit,
    onShare: () -> Unit,
    onRecord: () -> Unit,
    translucent: Boolean,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var customDialog by remember { mutableStateOf(false) }
    if (customDialog) {
        CustomRangeDialog(
            initialStart = state.start,
            initialEnd = state.end,
            onDismiss = { customDialog = false },
            onApply = { start, end ->
                viewModel.setCustom(start, end)
                customDialog = false
            },
        )
    }
    AtlasLazyScreen(translucent = translucent, onRecord = onRecord) {
        item {
            Column(Modifier.padding(horizontal = Jz.space.page)) {
                PageHeader("洞察", trailing = {
                    TextButton(onClick={customDialog=true}) {
                        Icon(Icons.Filled.CalendarToday,null,Modifier.size(17.dp))
                        Text("  ${state.end.monthValue}月 ⌄")
                    }
                    AtlasHeaderActions(onOpenMine,onShare)
                })
                TextButton(onClick = onReport) { Text("月报与年报  ·  导出 PDF  ›") }
                RangeSelector(
                    selected = state.range,
                    onSelect = viewModel::selectRange,
                    onCustom = { customDialog = true },
                )
                if (state.range == StatsRange.CUSTOM) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${state.start} → ${state.end}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Jz.colors.ink3,
                        fontFamily = Jz.fontFamily,
                    )
                }
                Spacer(Modifier.height(12.dp))
                if(state.tags.isNotEmpty()) TagSelector(state.tags.map { it.id to it.name }, state.selectedTagId, viewModel::selectTag)

                Spacer(Modifier.height(6.dp))
            }
        }
        if (state.loading) {
            item { Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) { Text("正在汇总…", color = Jz.colors.ink2) } }
        } else {
            item {
                Column(Modifier.padding(horizontal = Jz.space.page)) {
                    val years = if (state.start.year == state.end.year) {
                        "${state.start.year} 年"
                    } else {
                        "${state.start.year}–${state.end.year} 年"
                    }
                    val unfiltered = state.selectedTagId == null
                    StudioSummary("区间结余","¥"+Money.format(state.summary.netCents),
                        "收入 ¥"+Money.format(state.summary.incomeCents)+"    支出 ¥"+Money.format(state.summary.expenseCents))
                    Spacer(Modifier.height(12.dp))
                    if(unfiltered && state.daily.isNotEmpty()) {
                        SpendingGrid(state.daily,state.start,state.end)
                        Spacer(Modifier.height(12.dp))
                    }
                    Column(Modifier.fillMaxWidth().studioSurface(true).padding(16.dp)) {
                        Text(if(state.range==StatsRange.MONTH) "本月支出" else "区间支出",color=Jz.colors.ink2)
                        MoneyLabel("¥"+Money.format(state.summary.expenseCents),style=MaterialTheme.typography.displayMedium)
                        if(!unfiltered) Text("日支出 · 全部标签",color=Jz.colors.ink2)
                        DailyBars(state.daily, state.start, state.end)
                    }
                    Spacer(Modifier.height(14.dp))
                    Column(Modifier.fillMaxWidth().studioSurface(true).padding(horizontal=16.dp,vertical=6.dp)) {
                    SectionTitle("支出分类")
                    if (state.categories.isEmpty()) {
                        EmptyState("暂无支出", "记录几笔之后，这里会出现结构。")
                    } else {
                        CategoryBars(state.categories)
                    }
                    }
                    SectionTitle("区间走势", right = if (unfiltered) years else "全部标签")
                    AnnualBars(state.months)
                    Spacer(Modifier.height(24.dp))
                }
            }
            item {
                Column(Modifier.padding(horizontal = Jz.space.page)) {
                    SummaryPanel(
                        income = state.summary.incomeCents,
                        expense = state.summary.expenseCents,
                        net = state.summary.netCents,
                        days = ChronoUnit.DAYS.between(state.start, state.end) + 1,
                        categories = state.categories.size,
                        mom = state.expenseMom.takeIf { state.selectedTagId == null },
                        yoy = state.expenseYoy.takeIf { state.selectedTagId == null },
                    )
                }
            }
        }
    }
}

@Composable
private fun RangeSelector(
    selected: StatsRange,
    onSelect: (StatsRange) -> Unit,
    onCustom: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val primary=listOf(StatsRange.WEEK,StatsRange.MONTH,StatsRange.YEAR)
    Row(Modifier.fillMaxWidth().background(Jz.colors.track,AtlasTokens.tileShape).padding(3.dp)) {
        (primary+StatsRange.CUSTOM).forEach { range ->
            val menu=range==StatsRange.CUSTOM
            val active=if(menu) selected !in primary else range==selected
            Box(Modifier.weight(1f).heightIn(min=39.dp).clip(AtlasTokens.chipShape)
                .background(if(active) Jz.colors.surface else Color.Transparent)
                .clickable { if(menu) open=true else onSelect(range) },contentAlignment=Alignment.Center) {
                Text(if(menu) (if(active) selected.label else "更多") else range.label.takeLast(1),
                    color=Jz.colors.ink, style=MaterialTheme.typography.titleMedium)
                if(menu) DropdownMenu(expanded=open,onDismissRequest={open=false}) {
                    StatsRange.entries.filterNot { it in primary }.forEach { option ->
                        DropdownMenuItem(text={Text(option.label)},onClick={open=false;if(option==StatsRange.CUSTOM) onCustom() else onSelect(option)})
                    }
                }
            }
        }
    }
}

@Composable
private fun TagSelector(tags: List<Pair<Long, String>>, selected: Long?, onSelect: (Long?) -> Unit) {
    Column {
        Text("标签筛选", style = MaterialTheme.typography.labelSmall, color = Jz.colors.ink3)
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { Chip("全部", selected == null, { onSelect(null) }) }
            items(tags, key = { it.first }) { (id, name) ->
                Chip(name, selected == id, { onSelect(id) })
            }
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AtlasChip(text, selected, onClick, modifier)
}

@Composable
private fun SummaryPanel(income: Long, expense: Long, net: Long, days: Long, categories: Int, mom: Double?, yoy: Double?) {
    Column(Modifier.fillMaxWidth().studioSurface(true).padding(16.dp)) {
        Text("区间汇总",style=MaterialTheme.typography.headlineMedium,color=Jz.colors.ink)
        MetricRow("收入",Money.format(income))
        MetricRow("支出",Money.format(expense))
        MetricRow("结余",Money.format(net))
        MetricRow("统计天数",days.toString())
        MetricRow("支出分类",categories.toString())
        if(mom!=null || yoy!=null) {
            MetricRow("支出环比",mom?.let { percent(it) } ?: "—")
            MetricRow("支出同比",yoy?.let { percent(it) } ?: "—")
        }
    }
}

private fun percent(value: Double): String {
    val sign = if (value > 0) "+" else ""
    return "$sign${"%.1f".format(value * 100)}%"
}

@Composable
private fun AnnualBars(months: List<MonthAggregate>) {
    val values = (1..12).map { index ->
        months.firstOrNull { it.month.monthValue == index }?.expenseCents ?: 0L
    }
    val max = values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    val accent = Jz.colors.accent
    val lineHard = Jz.colors.lineHard
    var selected by remember(values) { mutableIntStateOf(LocalDate.now().monthValue - 1) }
    Column {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(120.dp)
                .pointerInput(values) {
                    detectTapGestures { offset ->
                        selected = ((offset.x / size.width) * 12).toInt().coerceIn(0, 11)
                    }
                },
        ) {
            val gap = 6.dp.toPx()
            val bar = (size.width - gap * 11) / 12f
            values.forEachIndexed { index, value ->
                val h = (value.toFloat() / max.toFloat()) * size.height
                drawRect(
                    color = if (index == selected) accent else lineHard,
                    topLeft = Offset(index * (bar + gap), size.height - h),
                    size = Size(bar, h.coerceAtLeast(2f)),
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("1", "3", "5", "7", "9", "11").forEach {
                Text(it, style = MaterialTheme.typography.labelSmall, color = Jz.colors.ink3)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "%d 月 · 支出 %s".format(selected + 1, Money.format(values[selected])),
            style = MaterialTheme.typography.bodyMedium,
            color = Jz.colors.ink2,
            fontFamily = Jz.fontFamily,
        )
    }
}

@Composable
fun DailyBars(daily: List<DailyTotal>, start: LocalDate, end: LocalDate) {
    if (daily.isEmpty() || start.isAfter(end)) {
        Text("所选区间没有支出", style = MaterialTheme.typography.bodyMedium,
            color = Jz.colors.ink2, modifier = Modifier.padding(vertical = 14.dp))
        return
    }
    var curve by remember {mutableStateOf(false)}
    val byDate = remember(daily) { daily.associate { it.date to it.amountCents } }
    var pageEnd by remember(start, end) { mutableStateOf(end) }
    val pageStart = maxOf(start, pageEnd.minusDays(30))
    val points = remember(pageStart, pageEnd, byDate) {
        List(ChronoUnit.DAYS.between(pageStart, pageEnd).toInt() + 1) { i ->
            val date = pageStart.plusDays(i.toLong())
            DailyTotal(date, byDate[date] ?: 0L)
        }
    }
    var selection by remember(pageStart, pageEnd) { mutableIntStateOf(points.lastIndex) }
    val active = points[selection]
    val max = points.maxOf { it.amountCents }.coerceAtLeast(1)
    val activeColor = Jz.colors.ruler
    val passive = activeColor.copy(.36f)
    val grid = Jz.colors.line
    val description = active.date.toString() + " · 支出 " + Money.format(active.amountCents) + " 元"
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.TextButton(onClick={curve=!curve}) {Text(if(curve) "柱形" else "曲线")}
        Text(pageStart.toString() + " 至 " + pageEnd.toString(), color = Jz.colors.ink2,
            style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        IconButton(onClick = { pageEnd = pageStart.minusDays(1) }, enabled = pageStart > start) {
            Icon(Icons.Outlined.ChevronLeft, contentDescription = "前一组日期")
        }
        IconButton(onClick = { pageEnd = minOf(end, pageEnd.plusDays(31)) }, enabled = pageEnd < end) {
            Icon(Icons.Outlined.ChevronRight, contentDescription = "后一组日期")
        }
    }
    Canvas(
        Modifier.fillMaxWidth().height(116.dp)
            .semantics {
                contentDescription = description
                customActions = listOf(
                    CustomAccessibilityAction("查看前一天") {
                        if (selection <= 0) false else { selection--; true }
                    },
                    CustomAccessibilityAction("查看后一天") {
                        if (selection >= points.lastIndex) false else { selection++; true }
                    },
                )
            }
            .pointerInput(points) {
                detectHorizontalDragGestures { change,_ ->
                    change.consume()
                    selection=(change.position.x/size.width.coerceAtLeast(1)*points.size).toInt().coerceIn(0,points.lastIndex)
                }
            }
            .pointerInput(points) {
                detectTapGestures { tap ->
                    selection = (tap.x / size.width.coerceAtLeast(1) * points.size).toInt().coerceIn(0, points.lastIndex)
                }
            },
    ) {
        (0..3).forEach { i ->
            val y = (size.height - 1.dp.toPx()) * i / 3f
            drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        }
        val slot = size.width / points.size
        val width = minOf(slot * 0.60f, 32.dp.toPx())
        if(curve) {
            fun point(i:Int)=Offset(slot*(i+.5f),size.height-3.dp.toPx()-
                ((size.height-8.dp.toPx())*points[i].amountCents.coerceAtLeast(0).toDouble()/max).toFloat())
            val path=androidx.compose.ui.graphics.Path()
            path.moveTo(point(0).x,point(0).y)
            for(i in 1..points.lastIndex) {
                val a=point(i-1);val b=point(i)
                val x=(a.x+b.x)/2f
                path.cubicTo(x,a.y,x,b.y,b.x,b.y)
            }
            drawPath(path,activeColor,style=androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            drawCircle(activeColor,5.dp.toPx(),point(selection))
        }
        points.forEachIndexed { i, item ->
            val height = (item.amountCents.coerceAtLeast(0).toDouble() / max * (size.height - 6.dp.toPx())).toFloat()
            if (!curve && height > 0f) drawRoundRect(
                color = if (i == selection) activeColor else passive,
                topLeft = Offset(slot * (i + 0.5f) - width / 2f, size.height - height),
                size = Size(width, height), cornerRadius = CornerRadius(4.dp.toPx()),
            )
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        points.forEachIndexed { i, item ->
            if(points.size<=10 || i%7==0 || i==points.lastIndex) Text(item.date.dayOfMonth.toString()+"日", style = MaterialTheme.typography.labelSmall,
                color = if (i == selection) Jz.colors.accent else Jz.colors.ink2,
                modifier = Modifier.weight(1f), textAlign = TextAlign.Center, maxLines=1,fontSize=10.sp)
        }
    }
    MoneyLabel(description, Modifier.padding(top = 9.dp), style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink2)
}

@Composable
fun CategoryBars(items: List<CategoryTotal>) {
    val total = remember(items) { items.sumOf { it.amountCents.toDouble().coerceAtLeast(0.0) }.coerceAtLeast(1.0) }
    val palette = if(Jz.colors==PaperColors) listOf(Color(0xFF676735),Color(0xFFAA5829),Color(0xFFB29545),Color(0xFF60777A))
        else if(Jz.colors.isDark) listOf(Color(0xFF59A9FF),Color(0xFF4DDFC2),Color(0xFFAC95FA),Color(0xFFFFBD78))
        else listOf(Color(0xFF087AFF),Color(0xFFFF983E),Color(0xFF9982FF),Color(0xFF29C9CC))
    val slices=items.take(3).map { it.name to it.amountCents.toDouble() } +
        if(items.size>3) listOf((if(items.size==4) items.last().name else "其余") to items.drop(3).sumOf { it.amountCents.toDouble() }) else emptyList()
    Row(Modifier.fillMaxWidth().padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
        Box(Modifier.weight(1f).aspectRatio(1f),contentAlignment=Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                var angle=-90f
                val stroke=size.minDimension*.135f
                slices.forEachIndexed { i,p ->
                    val sweep=(p.second/total*360).toFloat()
                    drawArc(palette[i],angle,(sweep-1).coerceAtLeast(0f),false,Offset(stroke/2,stroke/2),
                        Size(size.width-stroke,size.height-stroke),style=androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                    angle+=sweep
                }
            }
            Text("¥"+Money.formatCompact(items.sumOf{it.amountCents}),fontSize=12.sp,color=Jz.colors.ink,maxLines=1)
        }
        Column(Modifier.weight(1.05f)) {
            slices.forEachIndexed { i,p ->
                Row(Modifier.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(palette[i],AtlasTokens.pill))
                    Text(p.first,Modifier.weight(1f).padding(start=6.dp),maxLines=1,color=Jz.colors.ink)
                    Text("%.0f%%".format(p.second/total*100),color=Jz.colors.ink2)
                }
            }
        }
    }
    var expanded by remember { mutableStateOf(false) }
    TextButton(onClick={expanded=!expanded}) { Text(if(expanded) "收起明细" else "分类明细 ›") }
    if(expanded) Column {
        items.forEach { item ->
            Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(item.name, color = Jz.colors.ink, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    MoneyLabel("¥ " + Money.format(item.amountCents), style = MaterialTheme.typography.bodyMedium)
                }
                val shape = RoundedCornerShape(4.dp)
                Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(4.dp).clip(shape).background(Jz.colors.track)) {
                    Box(Modifier.fillMaxWidth((item.amountCents / total).toFloat().coerceIn(0f, 1f))
                        .height(4.dp).clip(shape).background(Jz.colors.ruler))
                }
            }
        }
    }
}

@Composable
private fun CustomRangeDialog(
    initialStart: LocalDate,
    initialEnd: LocalDate,
    onDismiss: () -> Unit,
    onApply: (LocalDate, LocalDate) -> Unit,
) {
    var start by remember { mutableStateOf(initialStart.toString()) }
    var end by remember { mutableStateOf(initialEnd.toString()) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义区间") },
        text = {
            Column {
                Text(
                    "格式 YYYY-MM-DD，包含首尾两天。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Jz.colors.ink2,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = start,
                    onValueChange = { start = it.take(10); error = null },
                    label = { Text("开始日期") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = end,
                    onValueChange = { end = it.take(10); error = null },
                    label = { Text("结束日期") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(error!!, color = Jz.colors.expense, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsedStart = runCatching { LocalDate.parse(start.trim()) }.getOrNull()
                val parsedEnd = runCatching { LocalDate.parse(end.trim()) }.getOrNull()
                when {
                    parsedStart == null || parsedEnd == null -> error = "日期格式应为 YYYY-MM-DD"
                    parsedStart.isAfter(parsedEnd) -> error = "开始日期不能晚于结束日期"
                    else -> onApply(parsedStart, parsedEnd)
                }
            }) { Text("应用") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}



@Composable
fun SpendingGrid(daily:List<DailyTotal>,start:LocalDate,end:LocalDate) {
    val data=remember(daily){daily.associate {it.date to it.amountCents}}
    val limit=maxOf(start,end.minusDays(365))
    if(limit>end) return
    val peak=(data.filterKeys {it>=limit && it<=end}.values.maxOrNull() ?: 0L).coerceAtLeast(1)
    var focus by remember(start,end,daily){mutableStateOf(data.filterKeys {it>=limit && it<=end}.maxByOrNull {it.value}?.key ?: end)}
    val days=remember(limit,end){ List(ChronoUnit.DAYS.between(limit,end).toInt()+1){limit.plusDays(it.toLong())} }
    val c=Jz.colors
    Column(Modifier.fillMaxWidth().studioSurface().padding(13.dp)) {
        Text("消费日历 · 最近 ${days.size} 天",color=c.ink2)
        Text("$focus   ¥"+Money.format(data[focus] ?: 0L),style=MaterialTheme.typography.titleMedium,color=c.ink)
        val width=if(days.size<=42) 7 else 21
        days.chunked(width).forEach { line ->
            Row(Modifier.fillMaxWidth()) {
                line.forEach { date ->
                    val v=data[date] ?: 0L
                    Box(Modifier.weight(1f).aspectRatio(if(width==7)1.65f else 1f).padding(1.dp)
                        .clip(AtlasTokens.chipShape).background(if(date==focus)c.action else if(v==0L)c.track else c.accent.copy(.17f+.65f*v/peak))
                        .clickable {focus=date},contentAlignment=Alignment.Center) {
                        if(width==7) Text(date.dayOfMonth.toString(),color=if(date==focus)c.onAction else c.ink,style=MaterialTheme.typography.labelSmall)
                    }
                }
                if(line.size<width) Spacer(Modifier.weight((width-line.size).toFloat()))
            }
        }
    }
}
