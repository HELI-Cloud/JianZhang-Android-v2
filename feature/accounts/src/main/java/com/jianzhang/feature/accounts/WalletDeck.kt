package com.jianzhang.feature.accounts

import androidx.compose.foundation.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jianzhang.core.common.Money
import com.jianzhang.core.designsystem.*
import com.jianzhang.core.model.*

@Composable
internal fun WalletDeck(accounts: List<AccountBalance>, options: Map<String,String>, masked: Boolean,
    store: (String,String) -> Unit, due: List<com.jianzhang.core.data.Upcoming>,
    record: () -> Unit, transfer: () -> Unit, manage: () -> Unit, edit: (AccountBalance) -> Unit) {
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    val selected = accounts.find { it.account.id == selectedId } ?: accounts.firstOrNull() ?: return
    var design by remember { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val tilt = tiltState()
    val motion = LocalJzMotionEnabled.current
    val activeKey = "card:${selected.account.id}"
    if (design) CardStudio(selected.account.name,selected.account.kind, options[activeKey].orEmpty().split('|'), { design = false }) {
        store(activeKey, it)
        design = false
    }
    val others = accounts.filterNot { it.account.id == selected.account.id }
    val paper = Jz.colors == PaperColors
    val night = Jz.colors.isDark
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(if(expanded) 9.dp else (-12).dp)) {
        listOf(selected).plus(if (expanded) others else others.take(3)).forEachIndexed { index, entry ->
            key(entry.account.id) {
                val main = index == 0
                val spec = options["card:${entry.account.id}"].orEmpty().split('|')
                val shape=RoundedCornerShape((spec.getOrNull(8)?.toIntOrNull()?.coerceIn(6,32) ?: if(paper) 13 else 18).dp)
                val reflection=(spec.getOrNull(7)?.toIntOrNull()?.coerceIn(0,100) ?: 25)/100f
                val tail = spec.getOrNull(1).orEmpty().filter(Char::isDigit).take(4)
                val pattern = spec.getOrNull(2) ?: "波纹"
                val custom = spec.firstOrNull()?.toIntOrNull()?.let { pigments.getOrNull(it) }
                val brand=walletBrand(entry.account.name)
                val base = when {
                    custom != null && custom != Color.Transparent -> custom
                    brand!=null && !paper && !night -> brand.color
                    paper -> when (entry.account.kind) {
                        AccountKind.BANK -> Color(0xFF234934)
                        AccountKind.ALIPAY -> Color(0xFF394A68)
                        AccountKind.WECHAT -> Color(0xFF4B5523)
                        else -> Color(0xFF754929)
                    }
                    else -> when (entry.account.kind) {
                        AccountKind.WECHAT -> Color(0xFF00644D)
                        AccountKind.ALIPAY -> Color(0xFF154AB3)
                        AccountKind.BANK -> if (night) Color(0xFF34455F) else Color(0xFFBE183E)
                        AccountKind.CREDIT -> Color(0xFF34323E)
                        AccountKind.CASH -> Color(0xFF965117)
                        else -> Color(0xFF43377F)
                    }
                }
                val foil = if (paper) Color(0xFFFFD880) else Color(0xFFC5E4FF)
                val silver = night && main && entry.account.kind == AccountKind.BANK &&
                    (custom == null || custom == Color.Transparent) && pattern in listOf("波纹","拉丝")
                val textColor = if (silver) Color(0xFF081327) else if(paper) Color(0xFFFFF1CA) else Color.White
                val next = due.firstOrNull { it.rule.accountId == entry.account.id }
                val face = if (paper || spec.getOrNull(3)=="1") androidx.compose.ui.text.font.FontFamily.Serif else Jz.fontFamily
                val rise = remember(main,motion) { Animatable(if (main && motion) 0f else 1f) }
                LaunchedEffect(rise) { rise.animateTo(1f,spring(dampingRatio = .78f)) }
                var reveal by remember(masked, main) { mutableFloatStateOf(0f) }
                val hide = masked && reveal < .65f
                Box(Modifier.fillMaxWidth().padding(horizontal=if(main || expanded) 0.dp else (4-index).coerceAtLeast(0).dp)
                    .padding(bottom=if(main && !expanded) 27.dp else 0.dp)
                    .graphicsLayer {
                        translationY = (1f-rise.value)*44.dp.toPx()
                        rotationY = if (main) tilt.value*4 else 0f
                        cameraDistance = 18f*density
                    }
                    .then(if (main && masked) Modifier.pointerInput(entry.account.id) {
                        try {
                            detectHorizontalDragGestures(
                                onDragStart = { reveal = 0f }, onDragEnd = { reveal = 0f }, onDragCancel = { reveal = 0f },
                                onHorizontalDrag = { change,delta -> change.consume(); reveal = (reveal - delta/size.width).coerceIn(0f,1f) })
                        } finally { reveal = 0f }
                    } else Modifier)
                    .shadow(if (main) 7.dp else 2.dp, shape).clip(shape)
                    .finish(base,paper,silver,main,pattern)
                    .border(1.dp, foil.copy(alpha = .4f), shape)
                    .clickable(onClickLabel = if (main) "设计卡面" else "切换账户") {
                        if (main) design = true else selectedId = entry.account.id
                    }) {
                    CardPhoto(spec.getOrNull(5).orEmpty(),(spec.getOrNull(4)?.toIntOrNull() ?: 36)/100f,Modifier.matchParentSize())
                    Canvas(Modifier.matchParentSize()) {
                        if (main) {
                            val cx = size.width * (.55f + tilt.value*.45f)
                            drawRect(Brush.linearGradient(listOf(Color.Transparent,foil.copy(alpha=reflection),Color.Transparent),
                                Offset(cx-size.width*.32f,0f),Offset(cx+size.width*.32f,size.height)))
                        }
                    }
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = if (main) 13.dp else 9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(if(main) 28.dp else 22.dp).background(textColor.copy(.18f),RoundedCornerShape(9.dp)),
                                contentAlignment=Alignment.Center) {
                                if(brand!=null) Text(brand.mark,color=textColor,fontWeight=FontWeight.Bold,fontSize=15.sp)
                                else Icon(when(entry.account.kind) {
                                    AccountKind.BANK -> Icons.Filled.AccountBalance
                                    AccountKind.ALIPAY -> Icons.Filled.Payments
                                    AccountKind.WECHAT -> Icons.Filled.Forum
                                    AccountKind.CASH -> Icons.Filled.Savings
                                    AccountKind.CREDIT -> Icons.Filled.CreditCard
                                    else -> if(entry.account.name.contains("校园")) Icons.Filled.School else Icons.Filled.AccountBalanceWallet
                                },
                                    null,Modifier.size(18.dp),tint=textColor)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(entry.account.name, Modifier.weight(1f), color = textColor,
                                fontSize = if (main) 18.sp else 15.sp, fontWeight = FontWeight.Bold,
                                fontFamily = face,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (main) entry.account.kind.label + if(tail.isBlank()) "" else " · " + tail else if (masked) "••••" else "¥" + Money.format(entry.balanceCents),
                                color=textColor, fontFamily=face, fontSize=14.sp,
                                modifier=Modifier.background(if(silver) Color.White.copy(.58f) else Color.Black.copy(.15f),
                                    RoundedCornerShape(8.dp)).padding(horizontal=5.dp,vertical=2.dp))
                        }
                        if (main) {
                            Spacer(Modifier.height(10.dp))
                            if(spec.getOrNull(6)!="0") Canvas(Modifier.size(36.dp, 26.dp).clip(RoundedCornerShape(5.dp))) {
                                val chip = if(silver) Color(0xFF9EABBF) else Color(0xFFDCA752)
                                drawRect(Brush.linearGradient(listOf(chip,Color.White,chip,Color(0xFFFFEFC6))))
                                for (i in 1..2) drawLine(base.copy(.66f),Offset(size.width*i/3,0f),Offset(size.width*i/3,size.height))
                                for (i in 1..2) {
                                    val y = size.height * i / 3f
                                    drawLine(base, Offset(0f, y), Offset(size.width, y))
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(if (hide) "向左滑动并按住查看" else "余额", color = textColor,fontSize=12.sp)
                            Text(if (hide) "••••••" else "¥" + Money.format(entry.balanceCents), color = textColor,fontFamily=face,
                                fontWeight = FontWeight.Bold, fontSize = 27.sp)
                            HorizontalDivider(Modifier.padding(vertical=5.dp),color=textColor.copy(.26f))
                            Text(if(hide) "扣款信息已隐藏" else next?.let {
                                "下一笔  ${it.date.monthValue}月${it.date.dayOfMonth}日 · " +
                                    it.rule.note.ifBlank { "¥" + Money.format(it.rule.amountCents) }
                            } ?: "未来30天暂无扣款",color=textColor,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                        } else if (!expanded && index < minOf(3, others.size)) Spacer(Modifier.height(14.dp))
                    }
                    if (masked && main) Canvas(Modifier.matchParentSize()) {
                        val x = size.width*(1f-reveal)
                        val film = Path().apply {
                            moveTo(0f,0f); lineTo(x*.74f,0f); lineTo(x,size.height); lineTo(0f,size.height); close()
                        }
                        drawPath(film, Brush.linearGradient(listOf(Color.White.copy(alpha=.04f),Color.White.copy(alpha=.26f))))
                        drawLine(foil.copy(alpha=.7f),Offset(x*.74f,0f),Offset(x,size.height),2.dp.toPx())
                    }
                }
            }
        }
        }
        Row(Modifier.fillMaxWidth().padding(top=14.dp),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
            val icons = listOf(Icons.Filled.Edit,Icons.Filled.SwapHoriz,Icons.Filled.Tune,Icons.Filled.Dashboard)
            val actions = listOf(record,transfer,{ if(masked) store("masked","off") else edit(selected) },manage)
            listOf("记一笔","转账",if(masked) "显示金额" else "调余额","管理").forEachIndexed { i,label ->
                Column(Modifier.weight(1f).shadow(2.dp,RoundedCornerShape(12.dp)).background(Jz.colors.surface)
                    .clickable(onClick=actions[i]).padding(vertical=9.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Icon(icons[i],label,tint=if(night) Jz.colors.ink else Jz.colors.accent)
                    Text(label,color=Jz.colors.ink,fontSize=12.sp)
                }
            }
        }
        if(others.size>3 || expanded) Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = { design = true }) { Text("设计卡面") }
            TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "收起卡组" else "全部卡片") }
            if(!masked) TextButton(onClick = { edit(selected) }) { Text("编辑账户") }
        }
    }
}
