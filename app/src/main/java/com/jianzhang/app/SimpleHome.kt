package com.jianzhang.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.jianzhang.core.designsystem.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jianzhang.core.designsystem.AtlasAvatar
import com.jianzhang.core.designsystem.AtlasLazyScreen
import com.jianzhang.core.designsystem.AtlasPrimaryAction
import com.jianzhang.core.designsystem.AtlasTokens
import com.jianzhang.core.designsystem.PageHeader
import com.jianzhang.core.designsystem.Jz
import com.jianzhang.core.designsystem.JzDivider
import com.jianzhang.feature.overview.HomeBalancePanel
import com.jianzhang.feature.overview.OverviewViewModel
import com.jianzhang.feature.overview.SixMonthCashFlow
import com.jianzhang.feature.overview.homeRecentTransactions

@Composable
fun SimpleHome(
    onChat:()->Unit,
    onRecord: () -> Unit,
    onLedger: () -> Unit,
    onAccounts: () -> Unit,
    onEdit: (Long) -> Unit,
    onAllFeatures: () -> Unit,
    onSettings: () -> Unit,
    viewModel: OverviewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshCurrentMonth()
        onPauseOrDispose {}
    }
    AtlasLazyScreen(
        showCanopy = false,
        contentPadding = PaddingValues(bottom = 56.dp),
    ) {
        item {
            Column(Modifier.padding(horizontal = AtlasTokens.textInset)) {
                Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                    IconButton(onChat){AiChatMark(Jz.colors.accent)}
                    PageHeader("简账", subtitle = "简洁模式", trailing = { AtlasAvatar("设置", onSettings) })
                }
                AtlasPrimaryAction("记一笔支出", onRecord)
                Spacer(Modifier.height(12.dp))
            }
        }
        item(key = "simple-balance") {
            HomeBalancePanel(state.accounts, state.summary, state.loading, onAccounts, emptyList(), {},
                Modifier.padding(horizontal = AtlasTokens.gutter))
        }
        homeRecentTransactions(state, onRecord, onLedger, onEdit, limit = 3)
        item {
            Column(Modifier.padding(horizontal = AtlasTokens.textInset, vertical = 12.dp)) {
                SimpleActionRow("查看流水", Icons.AutoMirrored.Outlined.List, onLedger)
                SimpleActionRow("全部功能", Icons.Outlined.Apps, onAllFeatures)
            }
        }
        item(key = "simple-cash-flow") {
            SixMonthCashFlow(state.monthlyTrend, Modifier.padding(horizontal = AtlasTokens.gutter, vertical = 12.dp))
        }
    }
}

@Composable
private fun SimpleActionRow(label: String, icon: ImageVector, action: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button, onClick = action)
            .padding(horizontal = 6.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Jz.colors.accent)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
            color = Jz.colors.ink, modifier = Modifier.weight(1f))
        Icon(Icons.Outlined.ChevronRight, null, tint = Jz.colors.ink2)
    }
    JzDivider()
}
