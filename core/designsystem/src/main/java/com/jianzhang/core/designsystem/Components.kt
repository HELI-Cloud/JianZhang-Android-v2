package com.jianzhang.core.designsystem

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.jianzhang.core.designsystem.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.material3.ripple
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jianzhang.core.common.Dates
import com.jianzhang.core.common.Money
import java.time.YearMonth
import com.jianzhang.core.model.TxnType

@Composable
fun JzPage(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .background(Jz.colors.bg)
            .padding(horizontal = Jz.space.page),
    ) { content() }
}

@Composable
fun PageHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                textAlign=if(LocalAtlasDetail.current) TextAlign.Center else TextAlign.Start,
                style = when {
                    LocalAtlasDetail.current -> AtlasTokens.detailTitle
                    LocalAtlasCompact.current -> AtlasTokens.compactTitle
                    else -> AtlasTokens.rootTitle
                }.copy(fontFamily = Jz.fontFamily),
                color = Jz.colors.ink,
                modifier = Modifier.fillMaxWidth().padding(end=if(LocalAtlasDetail.current && trailing==null) 46.dp else 0.dp).semantics { heading() },
            )
            if (subtitle != null && !LocalAtlasDetail.current) {
                Spacer(Modifier.height(5.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Jz.colors.ink2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier, right: String? = null) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = AtlasTokens.sectionGap, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            color = Jz.colors.ink,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (right != null) {
            Text(
                right,
                style = MaterialTheme.typography.bodyMedium,
                color = Jz.colors.ink3,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun JzDivider(modifier: Modifier = Modifier, hard: Boolean = false) {
    Box(
        modifier
            .fillMaxWidth()
            .height(0.6.dp)
            .background(if (hard) Jz.colors.lineHard else Jz.colors.line),
    )
}

@Composable
fun AmountText(
    cents: Long,
    modifier: Modifier = Modifier,
    type: TxnType? = null,
    large: Boolean = false,
    showSign: Boolean = true,
) {
    val signed = when {
        !showSign || type == null -> Money.format(cents)
        type == TxnType.EXPENSE && cents > 0 -> "−" + Money.format(cents)
        else -> Money.format(cents, showSign = true)
    }
    MoneyLabel(
        signed,
        modifier,
        style = if (large) MaterialTheme.typography.displayLarge else MaterialTheme.typography.titleMedium,
        color = Jz.colors.ink,
    )
}

@Composable
fun MoneyLabel(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displayLarge,
    color: Color = Jz.colors.ink,
    alignment: TextAlign = TextAlign.Start,
) {
    Text(
        text = text,
        modifier = modifier,
        style = AtlasTokens.figure(style).copy(fontFamily = Jz.fontFamily),
        textAlign = alignment,
        color = color,
    )
}

@Composable
fun CategoryMark(key: String?, type: TxnType? = null, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val glyph = categoryGlyph(key)
    val dark = Jz.colors.isDark
    val tone = if (glyph.key == key || type != TxnType.INCOME) glyph.tone else CategoryTone.Green
    Box(
        modifier.size(size).clip(if(Jz.colors==PaperColors) RoundedCornerShape(6.dp) else RoundedCornerShape(14.dp))
            .background(if(dark) Jz.colors.surfaceRaised else tone.tint(dark))
            .border(1.dp,tone.ink(dark).copy(if(dark) .4f else .12f),
                if(Jz.colors==PaperColors) RoundedCornerShape(6.dp) else RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if(glyph.key in inkPaths) InkGlyph(glyph.key,tone.ink(dark),Modifier.size(size*.62f))
        else Icon(glyph.image,null,tint=tone.ink(dark),modifier=Modifier.size(size*.54f))
    }
}

@Composable
fun GaugeBar(
    progress: Float,
    modifier: Modifier = Modifier,
    ticks: Int = 20,
    over: Boolean = false,
    height: Dp = 16.dp,
) {
    val colors = Jz.colors
    Canvas(modifier.fillMaxWidth().height(height)) {
        val h = size.height
        val w = size.width
        val trackHeight = minOf(4.dp.toPx(), h * 0.36f)
        val trackTop = h - trackHeight
        val amount = progress.coerceIn(0f, 1f)
        val tone = if (over) colors.expense else colors.ruler
        drawRoundRect(colors.track, Offset(0f, trackTop), Size(w, trackHeight), CornerRadius(trackHeight / 2))
        if (amount > 0f) drawRoundRect(tone, Offset(0f, trackTop), Size(w * amount, trackHeight), CornerRadius(trackHeight / 2))
        if (ticks > 0) for (i in 0..ticks) {
            val x = 0.5.dp.toPx() + (w - 1.dp.toPx()) * i / ticks
            val end = trackTop - 2.dp.toPx()
            if (end > 0f) drawLine(
                color = if (i.toFloat() / ticks <= amount) tone else colors.lineHard,
                start = Offset(x, if (i % 5 == 0) 0f else end * 0.48f),
                end = Offset(x, end), strokeWidth = 1.dp.toPx(),
            )
        }
    }
}

@Composable
fun GaugeScale(labels: List<String>, modifier: Modifier = Modifier) {
    if (labels.isEmpty()) return
    Row(modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        labels.forEachIndexed { index, label ->
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum",
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 0.sp,
                ),
                color = Jz.colors.ink2,
                textAlign = when {
                    labels.size == 1 -> TextAlign.Center
                    index == 0 -> TextAlign.Start
                    index == labels.lastIndex -> TextAlign.End
                    else -> TextAlign.Center
                },
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun GlassPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp)
            .jzPress(interaction)
            .clip(shape)
            .background(if (enabled) Jz.colors.action else Jz.colors.track)
            .clickable(interactionSource = interaction, indication = ripple(), enabled = enabled,
                role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (enabled) Jz.colors.onAction else Jz.colors.ink2,
            style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
    }
}

private data class BottomTab(val route: String, val label: String, val icon: ImageVector)

private val atlasTabs = listOf(
    BottomTab("overview", "首页", Icons.Filled.Home),
    BottomTab("ledger", "账本", Icons.AutoMirrored.Outlined.List),
    BottomTab("stats", "洞察", Icons.Filled.BarChart),
    BottomTab("wallet", "钱包", Icons.Filled.AccountBalanceWallet),
)

@Composable
fun AtlasBottomBar(
    selectedRoute: String,
    onTab: (String) -> Unit,
    onRecord: () -> Unit,
    translucent: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = Jz.colors
    val surface = colors.surfaceRaised
    val fill = surface.copy(alpha = if (translucent) AtlasTokens.tabOpacity else 1f)
    val paperBar = colors == PaperColors
    val actionFill = if(paperBar) listOf(colors.action,colors.action) else listOf(Color(0xFF329FFF),Color(0xFF034CE7))
    val elevation = if (translucent) AtlasTokens.glassShadow else 0.dp
    Box(
        modifier = modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = AtlasTokens.gutter, vertical = 10.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(
            Modifier.widthIn(max = 520.dp).fillMaxWidth().shadow(elevation,AtlasTokens.pill).clip(AtlasTokens.pill).background(fill).border(1.dp,colors.line,AtlasTokens.pill).padding(horizontal=4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                Modifier.weight(1f).heightIn(min = AtlasTokens.tabHeight)
                    .clip(AtlasTokens.pill)
                    .padding(4.dp).selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                atlasTabs.forEachIndexed { index, tab ->
                    if (index == 2) {
                        Box(
                            Modifier.size(48.dp).clip(AtlasTokens.pill)
                                .background(androidx.compose.ui.graphics.Brush.verticalGradient(actionFill)).clickable(role = Role.Button, onClick = onRecord),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Filled.Add, "记一笔", tint = Color.White, modifier = Modifier.size(25.dp)) }
                    }
                    val selected = selectedRoute == tab.route
                    val tint = if (selected) colors.accent else colors.ink2
                    Column(
                        Modifier.weight(1f).heightIn(min = 54.dp).clip(AtlasTokens.pill)
                            .background(if (selected) colors.selection else Color.Transparent)
                            .selectable(selected = selected, role = Role.Tab, onClick = { onTab(tab.route) })
                            .padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(tab.icon, null, tint = tint, modifier = Modifier.size(22.dp))
                        Text(tab.label, color = tint,
                            style = AtlasTokens.tabLabel.copy(fontFamily = Jz.fontFamily), textAlign = TextAlign.Center)
                    }
                }
            }

        }
    }
}

@Composable
fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("—", color = Jz.colors.ink3, fontFamily = Jz.fontFamily, fontSize = 28.sp)
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = Jz.colors.ink)
        Spacer(Modifier.height(5.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink3, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}

@Composable
fun JzOutlinedButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(BorderStroke(1.dp, Jz.colors.lineHard), RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = Jz.colors.ink2)
    }
}

@Composable
fun MetricRow(label: String, value: String, valueColor: Color = Jz.colors.ink) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink2, modifier = Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            color = valueColor,
            fontFamily = Jz.fontFamily,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}







@Composable
fun MonthControl(month: YearMonth, previous: () -> Unit, next: () -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        TextButton(onClick={open=true}) { Icon(Icons.Filled.CalendarToday,null,Modifier.size(17.dp)); Text(" " + (if(month.year==YearMonth.now().year) "${month.monthValue}月" else Dates.cnMonth(month)) + " ⌄") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("上个月") }, onClick = {open=false;previous()})
            DropdownMenuItem(text = { Text("下个月") }, enabled = month < YearMonth.now(), onClick = {open=false;next()})
        }
    }
}
