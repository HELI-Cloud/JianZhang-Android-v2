package com.jianzhang.feature.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.RoundedCornerShape
import com.jianzhang.core.common.Dates
import com.jianzhang.core.common.Money
import com.jianzhang.core.designsystem.*
import java.time.LocalDate

@Composable
fun LedgerCalendar(state: LedgerUiState, mode: Int, changeMode: (Int) -> Unit, select: (LocalDate?) -> Unit, previous: () -> Unit, next: () -> Unit) {
    val expanded = mode == 0
    val c = Jz.colors
    val paper = c == PaperColors
    val family = if(paper) FontFamily.Serif else Jz.fontFamily
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically) {
        MonthControl(state.month,previous,next)
        Spacer(Modifier.width(10.dp))
        Row(Modifier.background(c.surface,RoundedCornerShape(50)).border(1.dp,c.line,RoundedCornerShape(50)).padding(3.dp)) {
            listOf("日历","票据","列表").forEachIndexed { i, label ->
                val active = mode == i
                Box(Modifier.clip(RoundedCornerShape(50)).background(if(active) c.action else Color.Transparent)
                    .clickable { if(mode!=i) select(null); changeMode(i) }
                    .padding(horizontal=13.dp,vertical=8.dp)) {
                    Text(label,color=if(active) c.onAction else c.ink,fontFamily=family,fontSize=13.sp)
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().heightIn(min=40.dp),verticalAlignment=Alignment.CenterVertically) {
        if (state.transfersOnly) Text("转账 · " + state.transfers.size + " 笔")
        else {
            Text((if(state.day!=null) "当日支出 " else "支出 ")+"¥"+Money.format(state.expense),
                Modifier.weight(1f),fontFamily=family,fontWeight=FontWeight.SemiBold,color=c.ink)
            VerticalDivider(Modifier.height(15.dp),color=c.lineHard)
            Text("  收入 ¥"+Money.format(state.income),Modifier.weight(1f),fontFamily=family,fontWeight=FontWeight.SemiBold,color=c.ink)
        }
        if (state.day!=null) TextButton(onClick={select(null)}) { Text("整月") }
    }
    if (!expanded) return
    val maxSpend = state.dailyExpense.values.maxOrNull()?.coerceAtLeast(1) ?: 1L
    val weeks = remember(state.month) { LedgerPeriod(state.month).weeks() }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)
        .then(when {
            paper -> Modifier.border(1.dp,c.lineHard,RoundedCornerShape(5.dp))
            c.isDark -> Modifier
            else -> Modifier.shadow(6.dp,AtlasTokens.cardShape).clip(AtlasTokens.cardShape)
                .background(Brush.linearGradient(listOf(Color(0xFFE1F1FF),Color(0xFFF6FAFF),Color(0xFFE9F2FF))))
                .border(1.dp,Color.White,AtlasTokens.cardShape)
        }).padding(vertical=8.dp)) {
        if(paper) {
            Text("${state.month.year}年${state.month.monthValue}月",Modifier.padding(start=12.dp,bottom=6.dp),fontFamily=family,color=c.ink,fontSize=18.sp)
            HorizontalDivider(color=c.lineHard)
        }
        Row {
            "一二三四五六日".forEach {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(it.toString(), color = c.ink2)
                }
            }
        }
        weeks.forEach { week ->
            Row {
                week.forEach { date ->
                    if (date == null) Spacer(Modifier.weight(1f)) else {
                        val active = date == state.day
                        val amount = state.dailyExpense[Dates.iso(date)]
                        Column(Modifier.weight(1f).heightIn(min = 40.dp)
                            .semantics { selected = active; contentDescription = Dates.iso(date) }
                            .clickable { select(if (active) null else date) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center) {
                            Box(Modifier.sizeIn(minWidth = 32.dp, minHeight = 32.dp).clip(CircleShape)
                                .then(if(!active && date==LocalDate.now()) Modifier.border(1.dp,c.accent,CircleShape) else Modifier)
                                .background(if (active) c.action else Color.Transparent),
                                contentAlignment = Alignment.Center) {
                                Text(date.dayOfMonth.toString(),fontFamily=family,fontWeight=FontWeight.SemiBold,color = when {
                                    active -> c.onAction
                                    date == LocalDate.now() -> c.accent
                                    else -> c.ink
                                })
                            }
                            val strength = (amount ?: 0L).toFloat()/maxSpend
                            val dot = when {
                                paper -> c.accent
                                strength > .66f -> Color(0xFFFF9B51)
                                strength > .33f -> Color(0xFF906FF5)
                                else -> Color(0xFF208DF9)
                            }
                            Box(Modifier.size(5.dp).background(if(amount!=null) dot else Color.Transparent,CircleShape))
                        }
                    }
                }
            }
        }
        if(state.type!=null || state.query.isNotBlank() || state.accountId!=null || state.tagId!=null || state.transfersOnly)
            Text("  圆点为整月支出，筛选仅作用于汇总与明细",style=MaterialTheme.typography.labelSmall,color=c.ink2)
    }
}
