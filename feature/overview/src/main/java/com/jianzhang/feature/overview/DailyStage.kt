package com.jianzhang.feature.overview

import androidx.compose.foundation.*
import kotlin.math.roundToInt
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import com.jianzhang.core.data.upcoming
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jianzhang.core.common.Dates
import com.jianzhang.core.common.Money
import com.jianzhang.core.designsystem.*
import com.jianzhang.core.model.*
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun DailyStage(
    ticket: Pair<LocalDate, List<TxnWithCategory>>?, state: OverviewUiState, search: () -> Unit,
    select: (LocalDate) -> Unit, mine: () -> Unit, share: () -> Unit,
    edit: (Long) -> Unit, record: (LocalDate) -> Unit, budget: () -> Unit, repeatExpense: (Long) -> Unit,
    options: Map<String,String>, rules: List<RecurringRule>, changeMode: (Int) -> Unit,
    studio: (String) -> Unit, wallet: () -> Unit, stop: Int, move: (Int) -> Unit, chat:()->Unit = {},
) {
    val c = Jz.colors
    val date = ticket?.first ?: LocalDate.now()
    val rows = ticket?.second.orEmpty()
    val today = LocalDate.now()
    val front = rows.firstOrNull()
    var detail by remember(date) { mutableStateOf(false) }
    val paper = c == PaperColors
    val mode = options["home"]?.toIntOrNull()?.coerceIn(0,3) ?: 0
    val motion = LocalJzMotionEnabled.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var menu by remember { mutableStateOf(false) }
    var hidden by rememberSaveable { mutableStateOf(false) }
    val face = if(paper) FontFamily.Serif else Jz.fontFamily
    val heading = if(paper) c.ink else Color.White
    val stockInk = if(paper) c.ink else Color(0xFF0D1934)
    val sky = when {
        paper -> Color(0xFFF0CCA3)
        c.isDark -> Color(0xFF050A15)
        else -> Color(0xFF126BDC)
    }
    Column(Modifier.fillMaxWidth().then(if (motion) Modifier.animateContentSize() else Modifier)
        .background(Brush.verticalGradient(listOf(sky, if(paper) c.bg else if(c.isDark) Color(0xFF09152B) else Color(0xFF8EC6FF),c.bg),endY=with(androidx.compose.ui.platform.LocalDensity.current){ 470.dp.toPx() })).scenery(paper,c.isDark),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick=chat,modifier=Modifier.background(heading.copy(.15f),RoundedCornerShape(50))
                .border(1.dp,heading.copy(.27f),RoundedCornerShape(50))) {
                AiChatMark(heading)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).clickable(onClick=mine)) {
                Text(if (date == today) "今天" else "${date.monthValue}月${date.dayOfMonth}日",
                    style = MaterialTheme.typography.headlineLarge, fontFamily=face,color=heading,fontWeight=FontWeight.Bold)
                Text("${date.monthValue}月${date.dayOfMonth}日 · " + Dates.weekday(date), color=heading,fontSize=13.sp)
            }
            if (date != today) TextButton(onClick = { select(today) }) { Text("回今天",color=heading) }
            IconButton(onClick=search,modifier=Modifier.background(heading.copy(.13f),RoundedCornerShape(50))) {
                Icon(Icons.Outlined.Search,"搜索流水",tint=heading)
            }
            Spacer(Modifier.width(8.dp))
            Box {
                IconButton(onClick={ menu=true },modifier=Modifier.background(heading.copy(.13f),RoundedCornerShape(50))) {
                    Icon(Icons.Outlined.MoreHoriz,"首页模式与我的",tint=heading)
                }
                DropdownMenu(menu,{ menu=false }) {
                    listOf("每日票据","待扣提醒","当前资产","储蓄目标").forEachIndexed { i,label ->
                        DropdownMenuItem({Text((if(mode==i) "✓ " else "")+label)}, { menu=false; changeMode(i) })
                    }
                    HorizontalDivider()
                    DropdownMenuItem({Text("智能录入")},{menu=false;studio("录入")})
                    DropdownMenuItem({Text("自由预算")},{menu=false;studio("计划")})
                    DropdownMenuItem({Text("收支报告")},{menu=false;studio("报告")})
                    DropdownMenuItem({Text("我的")},{ menu=false; mine() })
                    DropdownMenuItem({Text("分享简账")},{ menu=false; share() })
                }
            }
        }
        if (stop != 2) {
        val shape = if(paper) PulpShape else CouponShape
        val fan = remember(date, mode,motion) { Animatable(if (motion) 0f else 1f) }
        LaunchedEffect(fan) { if (motion) fan.animateTo(1f,spring(dampingRatio = .74f)) }
        Box(Modifier.padding(top=7.dp,bottom=24.dp), contentAlignment = Alignment.Center) {
            val palette = when {
                paper -> listOf(0xFFE2DBA7,0xFFEDCAA1,0xFFD4CB91,0xFFE6BB82)
                c.isDark -> listOf(0xFF403F86,0xFF104EAC,0xFF272867,0xFF1578E6)
                else -> listOf(0xFFC5CFFF,0xFFD3CAFF,0xFF97DAFF,0xFFFFD9CD)
            }
            listOf(-1, 1, -2, 2).withIndex().toList().asReversed().forEach { (i,index) ->
                Box(Modifier.size(116.dp,166.dp).graphicsLayer {
                    val sign = index * fan.value
                    transformOrigin = TransformOrigin(.5f,.91f)
                    translationX = sign*7.dp.toPx()
                    translationY = 8.dp.toPx()
                    rotationZ = sign*11.7f
                }.shadow(6.dp,shape).background(Brush.linearGradient(listOf(Color(palette[i]),
                    lerp(Color(palette[i]),Color.White,.32f),Color(palette[i]))),shape)
                    .border(1.dp,Color.White.copy(.5f),shape))
            }
            Column(Modifier.widthIn(min=124.dp,max=if(mode==0) 162.dp else 198.dp).heightIn(min=182.dp)
                .shadow(11.dp, shape).clip(shape).ticketPrint(paper,c.isDark)
                .border(1.dp,Color.White.copy(.65f),shape)
                .clickable(enabled = ticket != null) {
                    when (mode) {
                        1 -> studio("订阅")
                        2 -> wallet()
                        3 -> studio("计划")
                        else -> if (front != null) detail = true else record(date)
                    }
                }
                .padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                if (mode != 0) {
                    val due = remember(today,rules) { upcoming(rules, today, today.plusDays(29)) }
                    val goal = options.filterKeys { it.startsWith("goal:") }.toSortedMap().values.firstOrNull()?.split('|')
                    Text(when (mode) {
                        1 -> "未来 30 天 · ${due.size} 笔"
                        2 -> "当前净资产"
                        else -> goal?.firstOrNull() ?: "创建储蓄目标"
                    }, color = stockInk)
                    val value = when (mode) {
                        1 -> due.sumOf { it.rule.amountCents }
                        2 -> state.accounts.sumOf { it.balanceCents }
                        else -> goal?.getOrNull(2)?.toLongOrNull() ?: 0L
                    }
                    Text(if(hidden) "••••" else "¥" + Money.format(value), color=stockInk,fontSize = 23.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 14.dp))
                    Text(when (mode) {
                        1 -> due.firstOrNull()?.let { "下次 " + it.date } ?: "管理订阅"
                        2 -> "打开钱包  ›"
                        else -> "查看全部目标  ›"
                    }, color = stockInk)
                } else {
                if(front?.categoryIcon=="utensils") {
                    MealStamp(paper,c.isDark)
                } else if (front!=null && (paper || c.isDark)) {
                    Box(Modifier.size(51.dp).background(if(paper) Color.Transparent else Color(0xFF142D56),RoundedCornerShape(50)),
                        contentAlignment=Alignment.Center) {
                        Icon(categoryGlyph(front.categoryIcon).image,front.categoryName,Modifier.size(35.dp),
                            tint=if(paper) Color(0xFF695022) else Color(0xFFEBFAFF))
                    }
                } else if (front != null) CategoryMark(front.categoryIcon, front.txn.type,size=49.dp)
                else Text(if (ticket == null) "…" else "＋", fontSize=34.sp,color=stockInk)
                Text(when {
                    ticket == null -> "读取中"
                    front == null -> "记一笔"
                    else -> front.categoryName + if(rows.size>1) " 等 ${rows.size} 笔" else ""
                },Modifier.padding(top=6.dp),fontFamily=face,fontWeight=FontWeight.SemiBold,color=stockInk,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text("${date.monthValue}月${date.dayOfMonth}日 · " + Dates.weekday(date),fontSize=11.sp,color=stockInk.copy(.7f))
                Canvas(Modifier.width(94.dp).height(16.dp)) {
                    drawLine(stockInk.copy(.35f),Offset(0f,center.y),Offset(size.width,center.y),1.dp.toPx(),
                        pathEffect=PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(),3.dp.toPx())))
                }
                val spent = rows.filter { it.txn.type == TxnType.EXPENSE }.sumOf { it.txn.amountCents }
                val income = rows.filter { it.txn.type == TxnType.INCOME }.sumOf { it.txn.amountCents }
                val number = if (spent == 0L && income>0) "+¥"+Money.format(income) else "¥"+Money.format(spent)
                Text(if (ticket==null) "—" else if(hidden) "••••" else number,
                    color=stockInk,fontFamily=face,fontWeight=FontWeight.Bold,fontSize=if(number.length>9) 16.sp else 24.sp)
                if(!hidden && spent>0 && income>0) Text("+¥"+Money.format(income),color=stockInk,fontSize=12.sp)
                }
            }
        }
        if (mode == 0) Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).pointerInput(date) {
            var travel = 0f
            detectHorizontalDragGestures(
                onDragStart = { travel = 0f },
                onHorizontalDrag = { change, delta -> change.consume(); travel += delta },
                onDragEnd = {
                    val days = (travel / (size.width / 7f)).toInt().coerceIn(-7, 7)
                    if (days != 0) {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        select(date.minusDays(days.toLong()))
                    }
                },
            )
        }) {
            for (i in -3..3) {
                val day = date.plusDays(i.toLong())
                Column(Modifier.weight(1f).heightIn(min = 56.dp).clickable { select(day) },
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.fillMaxWidth().height(23.dp)) {
                        for (tick in -2..2) {
                            val x = size.width * (.5f + tick / 5f)
                            val active = i == 0 && tick == 0
                            drawLine(if (active) Color(0xFFEC3D43) else heading.copy(.72f),
                                Offset(x, if (active) 0f else size.height * if (tick == 0) .4f else .75f),
                                Offset(x, size.height), if (active) 3.dp.toPx() else 1.dp.toPx())
                        }
                    }
                    Text(day.dayOfMonth.toString(),Modifier.background(if(i==0 && paper) c.action else Color.Transparent,RoundedCornerShape(50)).padding(horizontal=5.dp), color = if (i == 0 && paper) c.onAction else if(!paper && !c.isDark) Color(0xFF18427C) else heading,
                        fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
        }
        var drag by remember(stop) { mutableFloatStateOf(0f) }
        val panel = if(c.isDark) Color(0xFF0B101A) else if(paper) Color(0xFFFAEFDE) else Color(0xFFF0F6FF)
        Column(Modifier.fillMaxWidth().graphicsLayer { translationY = if(motion) drag else 0f }
            .clip(RoundedCornerShape(topStart=34.dp,topEnd=34.dp))
            .background(Brush.verticalGradient(listOf(lerp(panel,Color.White,if(c.isDark) .12f else .33f),panel)))) {
        Box(Modifier.fillMaxWidth().height(30.dp)
            .pointerInput(stop) {
                detectVerticalDragGestures(onDragStart = { drag=0f },onDragCancel={ drag=0f },
                    onVerticalDrag = { change, delta -> change.consume(); drag=(drag+delta).coerceIn(-56.dp.toPx(),56.dp.toPx()) },
                    onDragEnd = {
                        if(kotlin.math.abs(drag)>18.dp.toPx()) move((stop + if(drag<0) 1 else -1).coerceIn(0,2))
                        drag=0f
                    })
            }.clickable(onClickLabel=listOf("展开收支","展开财务面板","收起面板")[stop]) { move((stop+1)%3) },
            contentAlignment=Alignment.Center) {
            Box(Modifier.size(40.dp,5.dp).background(c.lineHard,RoundedCornerShape(4.dp)))
        }
        if (!state.loading && state.month == YearMonth.from(date)) {
            Row(Modifier.fillMaxWidth().padding(horizontal=20.dp),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1.2f)) {
                    Row(Modifier.clickable { hidden=!hidden }.heightIn(min=30.dp),verticalAlignment=Alignment.CenterVertically) {
                        Text("${state.month.monthValue}月支出",color=c.ink2,fontSize=14.sp)
                        Icon(if(hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            if(hidden) "显示首页金额" else "隐藏首页金额",Modifier.padding(start=6.dp).size(17.dp),tint=c.ink2)
                    }
                    val money = Money.format(state.summary.expenseCents)
                    Text(if(hidden) "¥ ••••" else "¥"+money,fontFamily=face,fontWeight=FontWeight.Bold,
                        fontSize=if(money.length>9) 20.sp else 29.sp,color=c.ink)
                }
                VerticalDivider(Modifier.height(28.dp),color=c.lineHard)
                Column(Modifier.weight(1f),horizontalAlignment=Alignment.End) {
                    Text(if(hidden) "收入  ••••" else "收入  +¥"+Money.format(state.summary.incomeCents),
                        color=c.income,fontSize=14.sp,fontWeight=FontWeight.SemiBold)
                    Text("${state.monthlyCount} 笔",color=c.ink2,fontSize=13.sp)
                }
            }
            if(stop>0) {
                Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=12.dp)
                    .heightIn(min=54.dp).shadow(4.dp,CouponShape).clip(CouponShape)
                    .background(c.surface).drawBehind {
                        val fill = if(hidden) 0f else state.budgetProgress.coerceIn(0f,1f)*size.width
                        val tint = if(state.budgetRemaining<0) c.expense else c.action
                        drawRect(Brush.horizontalGradient(listOf(tint.copy(.26f),tint.copy(.14f))),
                            size=androidx.compose.ui.geometry.Size(fill,size.height))
                        var x=fill
                        while(x<size.width) {
                            drawLine(c.ink.copy(.06f),Offset(x,size.height),Offset(x+size.height,0f),1.dp.toPx())
                            x+=6.dp.toPx()
                        }
                    }.border(1.dp,c.line,CouponShape).clickable(onClick=budget).padding(horizontal=17.dp,vertical=8.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                    if (state.totalBudgetCents>0) {
                        Text(if(hidden) "预算" else "已用 ${(state.budgetProgress*100).roundToInt()}%",color=c.ink,fontFamily=face)
                        Text(if(hidden) "••••" else (if(state.budgetRemaining<0) "超支  ¥" else "预算还剩  ¥")+
                            Money.format(kotlin.math.abs(state.budgetRemaining)),color=c.ink,fontWeight=FontWeight.Bold,fontFamily=face)
                    } else Text("设置本月预算  ›",color=c.accent)
                }
            }
            val shortcuts = state.recent.filter { it.txn.type == TxnType.EXPENSE }
                .distinctBy { it.txn.categoryId to it.txn.amountCents }.take(3)
            if (stop > 0 && !hidden && shortcuts.isNotEmpty() && date == today) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text("随手记",fontFamily=face,fontWeight=FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = c.ink)
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        shortcuts.forEach { row ->
                            Row(Modifier.shadow(2.dp,if(paper) CouponShape else RoundedCornerShape(13.dp))
                                    .background(c.surface).border(1.dp,c.line,if(paper) CouponShape else RoundedCornerShape(13.dp))
                                .clickable { repeatExpense(row.txn.id) }.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                CategoryMark(row.categoryIcon, row.txn.type, size = 30.dp)
                                Column(Modifier.padding(start = 6.dp)) {
                                    Text(row.categoryName, color = c.ink, style = MaterialTheme.typography.labelLarge)
                                    Text("¥" + Money.format(row.txn.amountCents), color = c.ink2)
                                }
                            }
                        }
                    }
                }
            }
            if(stop==2) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
                listOf("录入" to "智能录入","计划" to "自由预算","报告" to "收支报告").forEach { (section,label) ->
                    TextButton(onClick={ studio(section) }) { Text(label) }
                }
            }
        }
        }
    }
    if (detail) AlertDialog(onDismissRequest = { detail = false },
        title = { Text(Dates.iso(date) + " · ${rows.size} 笔") },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(rows, key = { it.txn.id }) { row ->
                    Row(Modifier.fillMaxWidth().clickable { detail = false; edit(row.txn.id) }
                        .padding(vertical = 14.dp)) {
                        Text(row.txn.note.ifBlank { row.categoryName }, Modifier.weight(1f))
                        AmountText(row.txn.amountCents, type = row.txn.type)
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { detail = false }) { Text("完成") } })
}
