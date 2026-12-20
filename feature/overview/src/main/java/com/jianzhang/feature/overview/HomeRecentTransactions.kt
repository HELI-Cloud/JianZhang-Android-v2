package com.jianzhang.feature.overview

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.jianzhang.core.designsystem.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jianzhang.core.common.Dates
import com.jianzhang.core.designsystem.AmountText
import com.jianzhang.core.designsystem.CategoryMark
import com.jianzhang.core.designsystem.EmptyState
import com.jianzhang.core.designsystem.Jz
import com.jianzhang.core.designsystem.JzDivider
import androidx.compose.foundation.lazy.LazyListScope

fun LazyListScope.homeRecentTransactions(
    state: OverviewUiState,
    onOpenRecord: () -> Unit,
    onOpenLedger: () -> Unit,
    onEdit: (Long) -> Unit,
    limit: Int = 7,
) {
    val currentMonth = state.month == java.time.YearMonth.now()
    item {
        Column(Modifier.padding(horizontal = Jz.space.page)) {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (currentMonth) "最近流水" else "所选月流水", color = Jz.colors.ink, style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f))
                TextButton(onClick = onOpenLedger) { Text("全部 ›") }
            }
        }
    }
    if (state.loading) {
        item {
            Text("正在读取流水…", style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink2,
                modifier = Modifier.padding(horizontal = Jz.space.page, vertical = 12.dp))
        }
    } else if (state.recent.isEmpty()) {
        item {
            EmptyState(
                if (currentMonth) "本月还没有流水" else "所选月没有流水",
                if (currentMonth) "点「记一笔」开始使用账本" else "更换月份可查看其他流水",
                modifier = Modifier.padding(horizontal = Jz.space.page),
                action = if (currentMonth) ({ TextButton(onClick = onOpenRecord) { Text("记一笔") } }) else null,
            )
        }
    } else {
        item {
          GlassGroup(Modifier.padding(horizontal=Jz.space.page)) {
            state.recent.take(limit).forEach { row ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onEdit(row.txn.id) }
                    .padding(horizontal = Jz.space.page, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryMark(row.categoryIcon, row.txn.type)
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        row.txn.note.ifBlank { row.categoryName },
                        style = MaterialTheme.typography.titleMedium,
                        color = Jz.colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "${Dates.weekday(row.txn.date)} · ${row.categoryName}${row.accountName?.let { " · $it" } ?: ""}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Jz.colors.ink3,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    AmountText(row.txn.amountCents, type = row.txn.type)
                    Text(Dates.iso(row.txn.date).substring(5), style = MaterialTheme.typography.labelSmall, color = Jz.colors.ink3)
                }
            }
            JzDivider(Modifier.padding(start=74.dp,end=16.dp))
            }
          }
        }
    }
}
