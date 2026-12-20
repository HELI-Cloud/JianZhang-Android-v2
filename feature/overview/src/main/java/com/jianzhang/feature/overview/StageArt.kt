package com.jianzhang.feature.overview

import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.*
import androidx.compose.foundation.shape.GenericShape
import kotlin.math.*

internal val PulpShape = GenericShape { size,_ ->
    val w=size.width
    val h=size.height
    val d=w*.016f
    val y=h*.66f
    moveTo(0f,d)
    for(i in 1..34) lineTo(i*w/34,if(i%2==0) d else 0f)
    lineTo(w,y-d*4)
    cubicTo(w-d*5,y-d*4,w-d*5,y+d*4,w,y+d*4)
    lineTo(w,h-d)
    for(i in 33 downTo 0) lineTo(i*w/34,if(i%2==0) h-d else h)
    lineTo(0f,y+d*4)
    cubicTo(d*5,y+d*4,d*5,y-d*4,0f,y-d*4)
    close()
}

internal val CouponShape = GenericShape { size, _ ->
    val r = min(size.width * .075f, size.height * .16f)
    val w = size.width
    val h = size.height
    val y = h * if(w > h) .5f else .66f
    moveTo(r, 0f)
    lineTo(w-r, 0f)
    quadraticTo(w, 0f, w, r)
    lineTo(w, y-r)
    cubicTo(w-r*1.4f,y-r,w-r*1.4f,y+r,w,y+r)
    lineTo(w, h-r)
    quadraticTo(w,h,w-r,h)
    lineTo(r,h)
    quadraticTo(0f,h,0f,h-r)
    lineTo(0f,y+r)
    cubicTo(r*1.4f,y+r,r*1.4f,y-r,0f,y-r)
    lineTo(0f,r)
    quadraticTo(0f,0f,r,0f)
    close()
}

internal fun Modifier.scenery(paper: Boolean, dark: Boolean) = drawWithCache {
    val w = size.width
    val h = min(size.height, 376.dp.toPx())
    val rng = kotlin.random.Random(3)
    val fibers = List(if(paper) 2600 else 0) { Offset(rng.nextFloat()*w,rng.nextFloat()*h) }
    val lines = List(if (paper) 51 else 3) { n ->
        Path().apply {
            if (paper) {
                for (i in 0..230) {
                    val t = i / 230f
                    val k = n / 17
                    val y = h * (.35f + .21f * sin(t*3.14f) - .063f*cos(t*19+k) +
                        .019f*sin(t*62+k) + .007f*cos(t*251) + k*.076f + n%17*.004f + rng.nextFloat()*.01f)
                    if (i == 0) moveTo(0f,y) else lineTo(t*w,y)
                }
            } else {
                val x = (n-1)*w*.64f
                val y = if(n==1) h*.01f else h*.32f
                moveTo(x,y+h*.45f)
                cubicTo(x+w*.17f,y+h*.18f,x+w*.63f,y+h*.24f,x+w*.86f,y-h*.18f)
            }
        }
    }
    val ink = if(dark) Color(0xFF1581FF) else Color.White
    val bloom = Brush.radialGradient(listOf(ink.copy(.57f),Color.Transparent),Offset(w*.54f,h*.14f),w*.32f)
    onDrawBehind {
        if (paper) {
            drawCircle(Color(0xFFCD7644), 17.dp.toPx(), Offset(w*.86f,h*.28f))
            drawPoints(fibers,PointMode.Points,Color(0x2363481A),.74.dp.toPx())
            lines.forEachIndexed { i,p ->
                drawPath(p,Color(0xFF655823).copy(if(i%17==0) .55f else .15f),style=Stroke(.55.dp.toPx()))
            }
        } else {
            drawRect(bloom,size=Size(w,h))
            lines.forEach { p ->
                for(i in 1..9) drawPath(p,ink.copy(.048f),style=Stroke((i*3).dp.toPx()))
                drawPath(p,ink.copy(.8f),style=Stroke(.9.dp.toPx()))
            }
        }
    }
}

internal fun Modifier.ticketPrint(paper: Boolean, dark: Boolean) = drawWithCache {
    val rng = kotlin.random.Random(41)
    val grain = List(if (paper) 1200 else 340) { Offset(rng.nextFloat()*size.width,rng.nextFloat()*size.height) }
    val colors = when {
        paper -> listOf(0xFFFFF9ED,0xFFF9E6CA,0xFFFFF4DF)
        dark -> listOf(0xFFF3F5FF,0xFF98A8CB,0xFFE0E7F8,0xFFA6B7D8)
        else -> listOf(0xFFFFFFFF,0xFFEBF1FF,0xFFF8FBFF)
    }
    val stock = Brush.linearGradient(colors.map { Color(it) })
    onDrawBehind {
        drawRect(stock)
        drawPoints(grain,PointMode.Points,Color(0x25523F26),.5.dp.toPx())
    }
}

@androidx.compose.runtime.Composable
internal fun MealStamp(paper: Boolean, night: Boolean) {
    androidx.compose.foundation.Canvas(Modifier.size(55.dp)) {
        val w=size.width
        val h=size.height
        val pigment=when {
            paper -> Color(0xFF735022)
            night -> Color(0xFF0C2552)
            else -> Color(0xFF21C269)
        }
        if(!paper) drawCircle(Brush.radialGradient(listOf(pigment.copy(.35f),Color.Transparent)))
        val rim=if(night) Color(0xFFFAFCFF) else if(paper) pigment else Color(0xFF28CC72)
        val bowl=Path().apply {
            moveTo(w*.13f,h*.48f)
            cubicTo(w*.22f,h*.94f,w*.78f,h*.94f,w*.87f,h*.48f)
            quadraticTo(w*.5f,h*.6f,w*.13f,h*.48f)
        }
        val glaze=Brush.horizontalGradient(listOf(pigment,lerp(pigment,Color.White,.4f),pigment),.13f*w,.87f*w)
        drawPath(bowl,glaze)
        drawPath(bowl,rim,style=Stroke(1.dp.toPx()))
        drawOval(rim,Offset(.13f*w,.415f*h),Size(w*.74f,h*.125f),style=Stroke(1.6.dp.toPx()))
        drawLine(rim,Offset(w*.38f,h*.85f),Offset(w*.62f,h*.85f),3.dp.toPx(),StrokeCap.Round)
        for(i in 0..2) {
            val x=w*(.35f+i*.14f)
            val vapor=Path().apply {
                moveTo(x,h*.37f)
                cubicTo(x+.09f*w,h*.29f,x-.08f*w,h*.23f,x,h*(if(i==1) .065f else .135f))
            }
            drawPath(vapor,if(night) pigment else rim,style=Stroke(1.8.dp.toPx(),cap=StrokeCap.Round))
        }
        if(paper) for(i in 0..1)
            drawLine(pigment,Offset(.47f*w,.46f*h+i*.065f*h),Offset(.98f*w,.13f*h+i*.045f*h),1.5.dp.toPx())
    }
}
