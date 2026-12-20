package com.jianzhang.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun AiChatMark(tint: Color) {
    Canvas(Modifier.size(26.dp).semantics { contentDescription = "小简" }) {
        scale(size.minDimension / 26f, pivot = Offset.Zero) {
            val bubble = Path().apply {
                moveTo(7f, 2.5f)
                lineTo(19f, 2.5f)
                cubicTo(22f, 2.5f, 24f, 4.5f, 24f, 7.5f)
                lineTo(24f, 15f)
                cubicTo(24f, 18f, 22f, 20f, 19f, 20f)
                lineTo(11f, 20f)
                lineTo(5f, 24f)
                lineTo(5f, 19.6f)
                cubicTo(3f, 18.8f, 2f, 17f, 2f, 15f)
                lineTo(2f, 7.5f)
                cubicTo(2f, 4.5f, 4f, 2.5f, 7f, 2.5f)
                close()
                moveTo(12f, 6f)
                cubicTo(13f, 10f, 14f, 10.5f, 17f, 11.5f)
                cubicTo(14f, 12.5f, 13f, 13f, 12f, 17f)
                cubicTo(11f, 13f, 10f, 12.5f, 7f, 11.5f)
                cubicTo(10f, 10.5f, 11f, 10f, 12f, 6f)
                close()
                moveTo(18f, 6f); lineTo(18f, 8f)
                moveTo(17f, 7f); lineTo(19f, 7f)
            }
            drawPath(bubble, tint, style = Stroke(1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
