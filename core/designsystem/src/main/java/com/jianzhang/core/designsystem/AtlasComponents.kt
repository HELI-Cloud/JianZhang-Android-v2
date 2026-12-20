package com.jianzhang.core.designsystem
import androidx.compose.material.icons.automirrored.filled.Article

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.font.FontWeight
import com.jianzhang.core.designsystem.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddCircle
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.random.Random

internal val LocalAtlasCompact = staticCompositionLocalOf { false }
internal val LocalAtlasDetail = staticCompositionLocalOf { false }
val LocalAtlasTranslucent = staticCompositionLocalOf { true }

@Composable
fun Modifier.mist(): Modifier {
    val c = Jz.colors
    val top = if (c == PaperColors) Color(0xFFF2DBB9) else if (c.isDark) Color(0xFF172338) else Color(0xFFE0EBFF)
    return background(Brush.verticalGradient(listOf(top, c.bg, c.bg, c.bg)))
}

@Composable
fun GlassSymbol(icon: ImageVector, color: Color = Jz.colors.accent, size: androidx.compose.ui.unit.Dp = 40.dp) {
    Box(Modifier.size(size).clip(AtlasTokens.pill)
        .background(Brush.verticalGradient(listOf(color.copy(alpha=.09f), color.copy(alpha=.19f)))),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint=color, modifier=Modifier.size(size * .54f))
    }
}

@Composable
fun GlassGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().studioSurface(), content=content)
}

@Composable
fun GlassBack(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(Icons.Filled.ChevronLeft, "返回", Modifier.size(37.dp).background(Jz.colors.accent.copy(.08f), AtlasTokens.pill).padding(5.dp), tint=Jz.colors.accent)
    }
}

@Composable
fun GlassHero(icon: ImageVector, size: androidx.compose.ui.unit.Dp = 94.dp) {
    Box(Modifier.fillMaxWidth().padding(vertical=18.dp), contentAlignment=Alignment.Center) {
        Box(Modifier.size(size).shadow(9.dp,AtlasTokens.pill).background(Jz.colors.surface,AtlasTokens.pill),
            contentAlignment=Alignment.Center) { GlassSymbol(icon,Jz.colors.accent,size) }
    }
}

@Composable
fun LedgerBadge() {
    Box(Modifier.size(102.dp).shadow(12.dp, RoundedCornerShape(24.dp))
        .background(Brush.linearGradient(listOf(Color(0xFF50BBFF),Color(0xFF0055F5))),RoundedCornerShape(24.dp)),
        contentAlignment=Alignment.Center) { Icon(Icons.AutoMirrored.Filled.Article, null, Modifier.size(68.dp), tint=Color.White) }
}

@Composable
fun AtlasLazyScreen(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    detail: Boolean = false,
    translucent: Boolean = LocalAtlasTranslucent.current,
    contentPadding: PaddingValues = PaddingValues(bottom = AtlasTokens.tabClearance),
    onBack: (() -> Unit)? = null,
    onRecord: (() -> Unit)? = null,
    showCanopy: Boolean = true,
    content: LazyListScope.() -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize().mist()) {
        val compact = maxWidth <= 375.dp
        val listModifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().navigationBarsPadding()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .widthIn(max = 640.dp).fillMaxSize()
        CompositionLocalProvider(LocalAtlasCompact provides compact, LocalAtlasDetail provides detail) {
            LazyColumn(listModifier, state, contentPadding, content = content)
        }
    }
}

@Composable
fun AtlasAvatar(description: String = "我的功能与设置", onClick: () -> Unit) {
    Box(
        Modifier.size(AtlasTokens.touchTarget).clip(AtlasTokens.pill)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(AtlasTokens.avatarSize).background(Brush.verticalGradient(AtlasTokens.avatar), AtlasTokens.pill),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.Person, description, tint = AtlasTokens.avatarInk, modifier = Modifier.size(20.dp)) }
    }
}

@Composable
fun AtlasShare(onClick: () -> Unit) {
    Box(
        Modifier.size(AtlasTokens.touchTarget).clip(AtlasTokens.pill)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Outlined.IosShare, "分享简账链接", tint = Jz.colors.ink, modifier = Modifier.size(21.dp)) }
}

@Composable
fun AtlasHeaderActions(onOpenMine: () -> Unit, onShare: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick={open=true}) {
            Icon(Icons.Filled.MoreHoriz,"更多",Modifier.size(36.dp).background(Jz.colors.track,AtlasTokens.pill).padding(7.dp),tint=Jz.colors.ink)
        }
        DropdownMenu(expanded=open,onDismissRequest={ open=false }) {
            DropdownMenuItem(text={Text("我的")},onClick={open=false; onOpenMine()})
            DropdownMenuItem(text={Text("分享简账")},onClick={open=false; onShare()})
        }
    }
}

@Composable
fun AtlasPrimaryAction(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.heightIn(min = AtlasTokens.touchTarget)
            .clip(AtlasTokens.chipShape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(Icons.Outlined.AddCircle, null, tint = Jz.colors.accent, modifier = Modifier.size(24.dp))
        Text(label, color = Jz.colors.accent, style = AtlasTokens.chipText.copy(fontFamily = Jz.fontFamily))
    }
}

@Composable
fun AtlasChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, compact: Boolean = false) {
    Box(
        modifier.heightIn(min = AtlasTokens.touchTarget).clip(AtlasTokens.chipShape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.heightIn(min = 38.dp).background(
                if (selected) Jz.colors.selection else Jz.colors.surfaceRaised, AtlasTokens.chipShape,
            ).padding(horizontal = if (compact) 5.dp else AtlasTokens.gutter, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = AtlasTokens.chipText.copy(fontFamily = Jz.fontFamily), color = Jz.colors.ink)
        }
    }
}

enum class AtlasPassportTone { Navy, Crimson, Teal }

@Composable
fun AtlasPassport(
    title: String,
    caption: String,
    modifier: Modifier = Modifier,
    tone: AtlasPassportTone = AtlasPassportTone.Navy,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val fill = when (tone) {
        AtlasPassportTone.Navy -> AtlasTokens.navy
        AtlasPassportTone.Crimson -> AtlasTokens.crimson
        AtlasPassportTone.Teal -> AtlasTokens.teal
    }
    Column(
        modifier.fillMaxWidth().background(Brush.linearGradient(fill), AtlasTokens.passportShape)
            .padding(AtlasTokens.passportPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, Modifier.weight(1f).semantics { heading() }, color = AtlasTokens.documentInk,
                style = AtlasTokens.passportTitle.copy(fontFamily = Jz.fontFamily))
            Icon(Icons.Outlined.Book, null, tint = AtlasTokens.documentLabel, modifier = Modifier.size(19.dp))
        }
        Text(caption, style = AtlasTokens.microCaps.copy(fontFamily = Jz.fontFamily), color = AtlasTokens.documentCaption)
        content()
        if (action != null && onAction != null) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = AtlasTokens.touchTarget)
                    .clip(AtlasTokens.chipShape).background(AtlasTokens.documentInset)
                    .border(BorderStroke(1.dp, AtlasTokens.documentHairline), AtlasTokens.chipShape)
                    .clickable(role = Role.Button, onClick = onAction).padding(horizontal = AtlasTokens.gutter),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(action, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = AtlasTokens.documentInk)
                Icon(Icons.Outlined.ChevronRight, null, tint = AtlasTokens.documentInk)
            }
        }
    }
}

@Composable
fun AtlasPassportFigure(label: String, value: String, modifier: Modifier = Modifier, major: Boolean = false, small: Boolean = false) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = AtlasTokens.microCaps.copy(fontFamily = Jz.fontFamily), color = AtlasTokens.documentLabel)
        val amount = value.removePrefix("¥ ")
        val style = when {
            small || amount.length > 14 -> AtlasTokens.figure(MaterialTheme.typography.titleLarge)
            amount.length > 10 -> MaterialTheme.typography.headlineMedium
            !major -> MaterialTheme.typography.displaySmall
            LocalAtlasCompact.current -> AtlasTokens.compactFigure
            else -> AtlasTokens.passportFigure
        }
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
            if (amount != value) {
                Text("¥", modifier = Modifier.alignByBaseline(), color = AtlasTokens.documentLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp))
            }
            MoneyLabel(amount, modifier = Modifier.alignByBaseline(), style = style, color = AtlasTokens.documentInk)
        }
    }
}

/** Draw actual chronological samples, without inserting a decorative data series. */
@Composable
fun AtlasTrend(samples: List<Long>, description: String, modifier: Modifier = Modifier) {
    if (samples.size < 2) return
    val points = remember(samples) {
        val low = samples.min().toDouble()
        val peak = (samples.max().toDouble()-low).coerceAtLeast(1.0)
        samples.map { ((it.toDouble()-low) / peak).coerceIn(0.0, 1.0).toFloat() }
    }
    Canvas(modifier.fillMaxWidth().height(76.dp).semantics { contentDescription = description }) {
        val inset = 5.dp.toPx()
        val positions = points.mapIndexed { i, value ->
            Offset(inset + (size.width - 2 * inset) * i / points.lastIndex,
                inset + (size.height - 2 * inset) * (1 - value))
        }
        fun Path.curve() {
            moveTo(positions.first().x, positions.first().y)
            positions.zipWithNext().forEach { (a, b) ->
                val mid = (a.x + b.x) / 2f
                cubicTo(mid, a.y, mid, b.y, b.x, b.y)
            }
        }
        val line = Path().apply { curve() }
        val fill = Path().apply {
            curve()
            lineTo(positions.last().x, size.height)
            lineTo(positions.first().x, size.height)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(AtlasTokens.blue.copy(alpha = .18f), Color.Transparent)))
        drawPath(line, AtlasTokens.blue, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        val point = positions.last()
        drawLine(AtlasTokens.blue.copy(alpha = .65f), Offset(point.x, point.y), Offset(point.x, size.height),
            strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())))
        drawCircle(Color.White, 5.dp.toPx(), point)
        drawCircle(AtlasTokens.blue, 3.5.dp.toPx(), point)
    }
}

@Composable
fun GlassDisclosure(label: String, symbol: ImageVector, tone: CategoryTone, content: @Composable ColumnScope.() -> Unit) {
    var expanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(Jz.colors.surface)) {
        Row(Modifier.fillMaxWidth().clickable { expanded=!expanded }.padding(horizontal=13.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically) {
            Icon(symbol,null,Modifier.size(31.dp).background(tone.ink(Jz.colors.isDark),RoundedCornerShape(8.dp)).padding(5.dp),
                tint=if(Jz.colors.isDark) Color.Black else Color.White)
            Text(label,Modifier.weight(1f).padding(horizontal=12.dp),style=MaterialTheme.typography.bodyLarge,color=Jz.colors.ink)
            Icon(if(expanded) Icons.Filled.ExpandMore else Icons.Filled.ChevronRight,if(expanded) "收起" else "展开",tint=Jz.colors.ink3)
        }
        if(expanded) Column(Modifier.padding(horizontal=14.dp,vertical=8.dp),content=content)
        JzDivider(Modifier.padding(start=56.dp))
    }
}
