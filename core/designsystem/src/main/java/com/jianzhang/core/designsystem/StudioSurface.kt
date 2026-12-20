package com.jianzhang.core.designsystem

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

@Composable
fun Modifier.studioSurface(raised: Boolean=false): Modifier {
    val c=Jz.colors
    val paper=c==PaperColors
    val shape=RoundedCornerShape(if(paper) 9.dp else if(c.isDark) 18.dp else 23.dp)
    val ink=if(paper) Color(0xFF996124) else if(c.isDark) Color(0xFF34AEFF) else Color(0xFF3986F6)
    val base=when {
        paper -> Color(0xFFFFF5E1)
        c.isDark -> Color(0xFF111927)
        else -> Color(0xFFFCFEFF)
    }
    return this.shadow(if(raised) 5.dp else 1.dp,shape).clip(shape)
        .background(Brush.linearGradient(listOf(lerp(base,ink,if(raised) .17f else .045f),base,lerp(base,ink,.06f))))
        .border(1.dp,if(paper) ink.copy(.24f) else if(c.isDark) ink.copy(.22f) else Color.White,shape)
        .drawWithCache {
            val w=size.width;val h=size.height
            val paths=List(if(!raised) 0 else if(paper) 18 else 9) { i ->
                Path().apply {
                    if(paper) for(j in 0..100) {
                        val t=j/100f
                        val x=w*(.33f+t*.7f)
                        val y=h*(.99f-.24f*t+.083f*sin(t*14)+.022f*sin(t*61)+.01f*i+.012f*cos(t*173))
                        if(j==0) moveTo(x,y) else lineTo(x,y)
                    } else {
                        moveTo(.38f*w,1.12f*h)
                        cubicTo(.65f*w,.66f*h,.83f*w,h*(.93f+i*.028f),w,h*(.24f+i*.055f))
                    }
                }
            }
            onDrawBehind { paths.forEachIndexed { i,p ->
                drawPath(p,ink.copy(if(i==0) .38f else .1f),style=Stroke(.8.dp.toPx()))
            } }
        }
}

@Composable
fun StudioSummary(label:String, value:String, caption:String, modifier:Modifier=Modifier, progress:Float?=null) {
    val c=Jz.colors
    Column(modifier.fillMaxWidth().studioSurface(true).padding(17.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        Text(label,color=c.ink2,style=MaterialTheme.typography.labelLarge)
        Text(value,color=c.ink,fontSize=if(value.length>13) 21.sp else 27.sp,fontWeight=FontWeight.Bold,fontFamily=Jz.fontFamily)
        if(progress!=null) GaugeBar(progress.coerceIn(0f,1f),over=progress>1f,height=10.dp)
        Text(caption,color=c.ink2,style=MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun StudioOptions(labels:List<String>, active:Int, choose:(Int)->Unit) {
    val c=Jz.colors
    Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
        labels.indices.chunked(3).forEach { indices ->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                indices.forEach { i ->
                    val selected=i==active
                    val shape=RoundedCornerShape(if(c==PaperColors) 6.dp else 14.dp)
                    Box(Modifier.weight(1f).clip(shape).background(if(selected)c.action else c.surface)
                        .border(1.dp,c.line,shape).clickable {choose(i)}.heightIn(min=46.dp).padding(6.dp),
                        contentAlignment=androidx.compose.ui.Alignment.Center) {
                        Text(labels[i],color=if(selected)c.onAction else c.ink,fontWeight=if(selected) FontWeight.Bold else FontWeight.Normal)
                    }
                }
                repeat(3-indices.size){Spacer(Modifier.weight(1f))}
            }
        }
    }
}

@Composable
fun ThemeShelf(selected:String,choose:(String)->Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(9.dp)) {
        listOf("light","paper","dark").forEachIndexed { i,id ->
            val theme=listOf(LightJzColors,PaperColors,DarkJzColors)[i]
            CompositionLocalProvider(LocalJzColors provides theme) {
                val shape=RoundedCornerShape(if(i==1) 8.dp else 16.dp)
                Column(Modifier.weight(1f).studioSurface(true).border(if(selected==id) 2.dp else 0.dp,
                    if(selected==id) theme.action else Color.Transparent,shape).clickable {choose(id)}.padding(10.dp)) {
                    Box(Modifier.fillMaxWidth().height(45.dp).background(Brush.linearGradient(
                        listOf(theme.action,theme.selection,theme.accent)),shape))
                    Text(listOf("浮光","纸境","极夜")[i]+if(selected==id) " ✓" else "",
                        color=theme.ink,fontWeight=FontWeight.Bold,modifier=Modifier.padding(top=7.dp))
                }
            }
        }
    }
}

@Composable
fun CashBridge(from:String,to:String,amount:String,fee:String) {
    Column(Modifier.studioSurface(true).padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
            listOf(from,to).forEachIndexed { i,name ->
                if(i==1) Text("  →  ",color=Jz.colors.accent,fontSize=22.sp)
                Column(Modifier.weight(1f).background(if(i==0) Jz.colors.selection else Jz.colors.surface,RoundedCornerShape(11.dp)).padding(12.dp)) {
                    Text(if(i==0) "转出" else "转入",color=Jz.colors.ink2,fontSize=12.sp)
                    Text(name,color=Jz.colors.ink,fontWeight=FontWeight.Bold,maxLines=2)
                }
            }
        }
        Text("¥"+amount.ifBlank{"0.00"},color=Jz.colors.ink,fontFamily=Jz.fontFamily,fontWeight=FontWeight.Bold,fontSize=30.sp)
        Text("手续费 ¥"+fee.ifBlank{"0.00"}+"  ·  转账本金不计入消费",color=Jz.colors.ink2,fontSize=12.sp)
    }
}

@Composable
fun FlowRibbon(days:List<Pair<String,Long>>,title:String) {
    if(days.isEmpty()) return
    val c=Jz.colors
    val high=days.maxOf { it.second }.coerceAtLeast(1)
    var pos by remember(days){ mutableIntStateOf(days.indices.maxByOrNull { days[it].second } ?: 0) }
    Column(Modifier.fillMaxWidth().studioSurface(true).padding(14.dp)) {
        Text(title,color=c.ink2)
        Text(days[pos].first+"  ·  ¥"+com.jianzhang.core.common.Money.format(days[pos].second),
            color=c.ink,fontWeight=FontWeight.Bold,fontSize=19.sp)
        Row(Modifier.fillMaxWidth().height(98.dp).padding(top=10.dp),verticalAlignment=androidx.compose.ui.Alignment.Bottom) {
            days.forEachIndexed { i,day ->
                Box(Modifier.weight(1f).fillMaxHeight().clickable {pos=i}.padding(horizontal=1.dp),
                    contentAlignment=androidx.compose.ui.Alignment.BottomCenter) {
                    Box(Modifier.fillMaxWidth().fillMaxHeight((day.second.toFloat()/high).coerceIn(.035f,1f))
                        .background(Brush.verticalGradient(listOf(if(i==pos)c.accent else c.accent.copy(.56f),c.accent.copy(.13f))),
                            RoundedCornerShape(5.dp)))
                }
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            listOf(days.first(),days.last()).forEach {Text(it.first,color=c.ink2,fontSize=12.sp)}
        }
    }
}
