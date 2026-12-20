package com.jianzhang.feature.overview

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.jianzhang.core.designsystem.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.jianzhang.core.common.Money
import com.jianzhang.core.designsystem.AtlasTokens
import com.jianzhang.core.designsystem.Jz
import com.jianzhang.core.designsystem.MoneyLabel
import com.jianzhang.core.model.AccountBalance
import com.jianzhang.core.model.MonthSummary

@Composable
fun HomeBalancePanel(
    accounts: List<AccountBalance>,
    summary: MonthSummary,
    loading: Boolean,
    onOpenAccounts: () -> Unit,
    changes: List<Long>,
    month: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = Jz.colors
    var hidden by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(5.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text(if(accounts.any { it.account.archived }) "总余额 · 含归档" else "总余额",Modifier.weight(1f,fill=false).clickable { expanded=!expanded },color=theme.ink2)
            IconButton(onClick={hidden=!hidden}) {
                Icon(if(hidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,"切换余额显示",Modifier.size(19.dp),tint=theme.ink2)
            }
            Spacer(Modifier.weight(.35f))
            month()
        }
        val value = Money.format(accounts.sumOf { it.balanceCents })
        MoneyLabel(if(loading) "—" else if(hidden) "••••••" else "¥$value",
            Modifier.fillMaxWidth().clickable { expanded=!expanded },
            style=if(value.length>11) MaterialTheme.typography.displaySmall else MaterialTheme.typography.displayLarge)
        if(expanded) GlassGroup {
            if(!hidden) accounts.filterNot { it.account.archived }.take(3).forEach {
                Row(Modifier.padding(horizontal=14.dp, vertical=7.dp)) {
                    Text(it.account.name,Modifier.weight(1f),color=theme.ink)
                    Text(Money.format(it.balanceCents),color=theme.ink)
                }
            }
            TextButton(onClick=onOpenAccounts){Text("查看账户 ›")}
        }
        if(!hidden && !loading && changes.isNotEmpty()) {
            val cumulative = remember(changes) { changes.runningFold(0L) { sum, change -> sum + change } }
            AtlasTrend(cumulative,"近六个月累计结余变化",Modifier.clickable(onClick=onOpenAccounts))
            Text("近六月累计结余",Modifier.align(Alignment.End),style=MaterialTheme.typography.labelSmall,color=theme.ink3)
        }
        Row(Modifier.fillMaxWidth().padding(vertical=9.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf("月收入" to summary.incomeCents,"月支出" to summary.expenseCents,"月结余" to summary.netCents).forEachIndexed { i,(label,cents) ->
                if(i>0) Box(Modifier.width(1.dp).height(40.dp).background(theme.line))
                Column(Modifier.weight(1f)) {
                    Text(label,color=theme.ink2,style=MaterialTheme.typography.bodyMedium)
                    val amount=Money.format(cents).removeSuffix(".00")
                    MoneyLabel(if(loading) "—" else amount,style=if(amount.length>8) MaterialTheme.typography.bodySmall else MaterialTheme.typography.headlineMedium)
                }
            }
        }
    }
}
