package com.jianzhang.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.drawscope.*

internal val inkPaths=mapOf(
    "utensils" to "M2 11 Q4 21 12 21 Q20 21 22 11 Z M8 8 Q10 6 8 4 M12 8 Q14 6 12 3 M16 9 L22 3 M18 10 L23 6",
    "coffee" to "M4 9 H17 V14 Q16 19 11 19 H9 Q4 19 4 14 Z M17 10 Q24 9 21 14 L17 15 M2 21 H20 M8 6 Q10 4 8 2 M13 6 Q15 4 13 2",
    "pizza" to "M3 6 Q13 0 21 8 L10 22 Z M5 10 Q12 6 18 11 M10 12 l1 1 M14 14 h.1 M10 17 h.1",
    "wine" to "M6 3 H18 Q21 15 12 15 Q3 15 6 3 Z M6 9 Q12 7 18 9 M12 15 V21 M8 21 H16",
    "cake" to "M3 21 V11 H21 V21 Z M3 15 Q5 19 9 15 Q12 19 15 15 Q19 19 21 15 M12 11 V7 M12 5 Q10 4 12 2 Q14 4 12 5",
    "car" to "M3 11 L6 5 H18 L21 11 V18 H3 Z M3 11 H21 M6 14 H8 M16 14 H18 M5 18 V21 M19 18 V21",
    "bus" to "M5 19 Q3 19 3 16 V6 Q3 3 7 3 H17 Q21 3 21 6 V17 Q21 19 19 19 Z M4 7 H20 M12 7 V13 M4 13 H20 M6 16 H8 M16 16 H18 M6 19 V21 M18 19 V21",
    "plane" to "M2 13 L10 9 L11 3 Q12 1 13 3 L14 9 L22 13 V15 L14 13 L13 19 L16 21 H8 L11 19 L10 13 L2 15 Z",
    "shopping-bag" to "M5 7 H19 L21 21 H3 Z M9 10 V6 Q12 0 15 6 V10",
    "shopping-cart" to "M1 4 H4 L7 16 H19 L22 8 H6 M9 20 h.6 M17 20 h.6 M11 9 V14 M16 9 V14",
    "credit-card" to "M2 5 H22 V19 H2 Z M2 9 H22 M6 14 H10 M16 16 H19",
    "shirt" to "M8 3 Q12 9 16 3 L22 7 L20 12 L17 10 V21 H7 V10 L4 12 L2 7 Z",
    "home" to "M2 12 L12 3 L22 12 M5 10 V21 H19 V10 M10 21 V15 H14 V21",
    "gamepad-2" to "M3 10 Q4 5 8 6 H16 Q20 5 21 10 L22 17 Q21 22 16 16 H8 Q3 22 2 17 Z M6 11 H10 M8 9 V13 M16 10 h.1 M18 12 h.1",
    "film" to "M3 8 H21 V20 H3 Z M3 8 L2 5 L20 2 L21 5 Z M9 11 L15 14 L9 17 Z",
    "music" to "M9 17 V6 L20 3 V15 Q16 13 14 16 Q14 21 20 17 V15 M9 17 Q4 15 3 19 Q4 23 9 20 Z M9 9 L20 6",
    "book" to "M2 5 Q7 3 12 6 Q17 3 22 5 V19 Q17 17 12 20 Q7 17 2 19 Z M12 6 V20 M5 9 L9 10 M16 10 L19 9",
    "graduation-cap" to "M1 9 L12 4 L23 9 L12 14 Z M5 11 V17 Q12 22 19 17 V11 M22 10 V16",
    "heart-pulse" to "M3 10 C1 4 8 1 12 7 C18 1 25 5 20 13 L12 21 L5 14 M2 12 H8 L10 9 L13 15 L15 12 H18",
    "stethoscope" to "M6 3 H4 V9 Q4 18 13 11 L14 3 H12 M9 14 Q9 24 18 19 V13 M18 13 Q13 9 18 7 Q23 9 18 13",
    "dumbbell" to "M2 9 V15 M5 6 V18 H8 V6 Z M8 12 H16 M16 6 V18 H19 V6 Z M22 9 V15",
    "gift" to "M3 8 H21 V12 H3 Z M5 12 V21 H19 V12 M12 8 V21 M12 8 Q1 6 7 3 Q11 3 12 8 Q13 3 17 3 Q23 6 12 8",
    "briefcase" to "M3 7 H21 V20 H3 Z M8 7 V4 H16 V7 M3 12 Q12 15 21 12 M12 12 V15",
    "medal" to "M5 3 H10 L14 10 M14 3 H19 L15 10 H9 Z M12 10 A6 6 0 1 0 12.1 10 M12 14 V18",
    "trending-up" to "M2 18 L9 11 L13 15 L22 5 M15 5 H22 V12",
    "laptop" to "M5 17 V5 H19 V17 M5 17 H19 L22 20 H2 Z M10 10 H14",
    "piggy-bank" to "M4 10 Q7 5 15 7 L19 4 V10 L22 12 V16 H19 L17 20 H14 V18 H9 V20 H6 Q2 15 4 10 M8 10 H12 M16 12 h.1 M4 12 Q1 14 2 9",
    "coins" to "M3 7 C3 3 17 3 17 7 C17 11 3 11 3 7 V16 Q7 20 12 18 M3 12 Q6 15 11 14 M17 11 A5 5 0 1 0 17.1 11",
    "banknote" to "M2 6 H22 V18 H2 Z M12 9 A3 3 0 1 0 12.1 9 M5 12 h.2 M19 12 h.2",
    "rocket" to "M5 14 Q10 3 21 3 Q21 13 10 18 Z M8 10 H4 L2 14 H5 M14 16 V20 L10 22 V18 M6 18 L3 21 M15 8 A2 2 0 1 0 15.1 8",
    "heart" to "M12 21 C-7 8 7 -1 12 7 C17 -1 31 8 12 21 Z",
    "zap" to "M14 2 L4 14 H11 L10 22 L20 10 H13 Z",
    "umbrella" to "M2 12 Q12 -4 22 12 Q18 10 16 13 Q12 10 8 13 Q6 10 2 12 M12 3 V5 M12 12 V19 Q15 24 17 19",
    "phone" to "M6 2 H18 V22 H6 Z M10 5 H14 M11 19 H13",
    "wifi" to "M2 8 Q12 0 22 8 M5 12 Q12 6 19 12 M8 16 Q12 13 16 16 M12 20 h.1",
    "wallet" to "M3 8 L18 3 V8 M3 8 H21 V20 H3 Z M21 12 H15 V16 H21 M17 14 h.1",
    "bank" to "M2 8 L12 3 L22 8 Z M5 10 V18 M10 10 V18 M14 10 V18 M19 10 V18 M2 21 H22",
    "more-horizontal" to "M5 12 h1 M11 12 h1 M17 12 h1"
)

@Composable
internal fun InkGlyph(key:String,tone:Color,modifier:Modifier) {
    val path=remember(key){PathParser().parsePathString(inkPaths.getValue(key)).toPath()}
    val paper=Jz.colors==PaperColors
    val night=Jz.colors.isDark
    val ink=if(paper) lerp(tone,Jz.colors.ink,.6f) else tone
    Canvas(modifier) {
        scale(size.width/24f,size.height/24f,androidx.compose.ui.geometry.Offset.Zero) {
            val stroke=Stroke(if(paper) 1.25f else if(night) 1.6f else 1.95f,cap=StrokeCap.Round,join=StrokeJoin.Round)
            if(night) drawPath(path,ink.copy(.15f),style=Stroke(3.3f))
            if(paper) translate(.44f,.6f) {drawPath(path,ink.copy(.28f),style=Stroke(.68f))}
            if(!night && !paper) drawPath(path,ink.copy(.12f))
            drawPath(path,ink,style=stroke)
        }
    }
}
