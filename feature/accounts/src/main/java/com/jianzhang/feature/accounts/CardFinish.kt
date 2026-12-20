package com.jianzhang.feature.accounts

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.*
import androidx.compose.ui.unit.dp
import kotlin.random.Random

// Stable paths stay cached when the sensor moves the specular reflection.
internal fun Modifier.finish(base: Color, paper: Boolean, silver: Boolean, main: Boolean,
    pattern: String) = drawWithCache {
    val w = size.width
    val h = size.height
    val gold = Color(0xFFFFD584)
    val white = Color.White
    val rim = if (paper) gold else white
    val plain = pattern == "纯色"
    val ink = if (silver) Color(0xFF152A49) else Color.Black
    val ground = when {
        pattern=="黑金" -> Brush.linearGradient(listOf(Color(0xFF151412),Color(0xFF524128),Color(0xFF151515),Color(0xFF987339)))
        pattern=="珠光" -> Brush.linearGradient(listOf(Color(0xFF302858),Color(0xFF296788),Color(0xFF845182),Color(0xFF28797B)))
        pattern=="磨砂" -> Brush.linearGradient(listOf(base,lerp(base,Color.Gray,.42f),base))
        plain -> Brush.linearGradient(listOf(base,base))
        silver -> Brush.linearGradient(listOf(Color(0xFF8797B1),Color(0xFFE9EFF9),Color(0xFFA6B3CA),
            Color(0xFFD0D8E7),Color(0xFF6B7D9B),Color(0xFF12203A)), Offset(0f,0f),Offset(w,h*.66f))
        else -> Brush.linearGradient(listOf(lerp(base,white,.14f), base,lerp(base,rim,if(paper) .12f else .27f),
            base,lerp(base,ink,.32f)), Offset(0f,0f),Offset(w,h*.52f))
    }
    val rng = Random(220)
    val specks = List(if(pattern=="磨砂") 4300 else if (paper && !plain) 1700 else 0) { Offset(rng.nextFloat()*w,rng.nextFloat()*h) }
    val landscape = paper && pattern == "波纹"
    val brushed = silver || pattern == "拉丝"
    val paths = List(when { plain -> 0; !main -> 20; landscape -> 51; brushed -> 166; else -> 84 }) { i ->
        Path().apply {
            when {
                landscape -> for (j in 0..158) {
                    val t = j / 158f
                    val k = i/17
                    val x = w*((if(main) .34f else .22f) + .8f*t)
                    val y = h*(.55f + k*.116f - .23f*t - .082f*sin(14*t+k*2) +
                        .03f*cos(42*t+k*.9f) + .01f*sin(137*t) + .007f*rng.nextFloat() + (i%17)*.006f)
                    if(j==0) moveTo(x,y) else lineTo(x,y)
                }
                brushed -> {
                    val y = h*(i*.009f-.2f)
                    moveTo(0f,y)
                    cubicTo(w*.38f,y-h*.34f,w*.61f,y+h*.4f,w,y-h*.21f)
                }
                else -> {
                    val t = i/84f
                    moveTo(w*.24f,h*(.86f-t*.24f))
                    cubicTo(w*.67f,h*(.94f-.21f*t),w*.67f,h*(.28f-t*.41f),w,h*(.26f-.28f*t))
                }
            }
        }
    }
    val gleam = Brush.horizontalGradient(listOf(Color.Transparent,rim.copy(alpha=.32f),Color.Transparent,
        rim.copy(alpha=.68f),Color.Transparent),w*.26f,w*1.08f)
    val arc = Path().apply {
        moveTo(w*.44f,h*1.18f)
        cubicTo(w*.69f,h*.68f,w*.91f,h*.83f,w*1.04f,-h*.16f)
    }
    val curl = Path().apply {
        moveTo(w*.62f,0f)
        quadraticTo(w*.93f,h*.025f,w,h*.48f)
        lineTo(w,0f);close()
    }
    val film = Brush.linearGradient(listOf(Color.Transparent,white.copy(.08f),white.copy(.8f),
        white.copy(.19f),Color.Transparent,white.copy(.5f)),Offset(.8f*w,.29f*h),Offset(w,0f))
    val sun = Brush.linearGradient(listOf(gold,Color(0xFFBD7124),gold),Offset(w*.6f,h*.2f),Offset(w*.69f,h*.39f))
    onDrawBehind {
        drawRect(ground)
        if (specks.isNotEmpty()) drawPoints(specks,PointMode.Points,gold.copy(.16f),.56.dp.toPx())
        if (landscape && main) drawCircle(sun,h*.077f,Offset(w*.64f,h*.3f))
        paths.forEachIndexed { i,p ->
            if (landscape) drawPath(p,gleam,alpha=if(i%17==0) 1f else .56f,style=Stroke(if(i%17==0) .91.dp.toPx() else .36.dp.toPx()))
            else if (brushed) drawPath(p,(if(i%3==0) ink else white).copy(.13f),style=Stroke(.34.dp.toPx()))
            else drawPath(p,gleam,alpha=if (i%42==0) 1f else .35f,style=Stroke(if(i%42==0) 1.dp.toPx() else .42.dp.toPx()))
        }
        if (!plain && !paper) {
            val light = if (silver) Color(0xFF008CFF) else white
            for (n in 1..10) drawPath(arc,light.copy(.038f),style=Stroke((n*3).dp.toPx()))
            if(silver) {
                drawPath(arc,Color(0xFF31CFFF).copy(.42f),style=Stroke(4.dp.toPx()))
                drawPath(arc,Color(0xFFA9FCFF),style=Stroke(1.3.dp.toPx()))
            } else drawPath(arc,gleam,style=Stroke(1.dp.toPx()))
        }
        if (!main) drawRect(Brush.horizontalGradient(listOf(Color.Transparent,Color.Black.copy(.32f)),w*.49f,w))
        if (main && !plain) {
            drawPath(curl,film)
            drawPath(curl,white.copy(.63f),style=Stroke(.8.dp.toPx()))
        }
    }
}
