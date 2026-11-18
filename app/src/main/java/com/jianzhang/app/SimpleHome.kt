package com.jianzhang.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jianzhang.core.common.Money
import com.jianzhang.core.designsystem.Jz
import com.jianzhang.core.designsystem.JzDivider
import com.jianzhang.feature.overview.OverviewViewModel

@Composable
fun SimpleHome(
    onRecord: () -> Unit,
    onLedger: () -> Unit,
    onAllFeatures: () -> Unit,
    onSettings: () -> Unit,
    viewModel: OverviewViewModel = hiltViewModel(),
) {
    val state by viewModel.simpleState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshSimpleMonth()
        onPauseOrDispose {}
    }
    Box(Modifier.fillMaxSize().navigationBarsPadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("简账", style = MaterialTheme.typography.headlineMedium, color = Jz.colors.ink,
                    modifier = Modifier.weight(1f).semantics { heading() })
                TextButton(onClick = onSettings, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("设置", color = Jz.colors.ink2, style = MaterialTheme.typography.titleMedium)
                }
            }
            Spacer(Modifier.height(30.dp))
            Text("账户净余额", style = MaterialTheme.typography.titleMedium, color = Jz.colors.ink2)
            Spacer(Modifier.height(6.dp))
            Text(
                state.balanceCents?.let { "¥ " + Money.format(it) } ?: "加载中…",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.SemiBold,
                color = Jz.colors.ink,
            )
            Spacer(Modifier.height(22.dp))
            JzDivider()
            Spacer(Modifier.height(20.dp))
            Text("本月支出", style = MaterialTheme.typography.titleMedium, color = Jz.colors.ink2)
            Spacer(Modifier.height(5.dp))
            Text(
                state.expenseCents?.let { "¥ " + Money.format(it) } ?: "加载中…",
                style = MaterialTheme.typography.headlineMedium,
                color = Jz.colors.ink,
            )
            Spacer(Modifier.height(28.dp))
            Button(
                onClick = onRecord,
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Jz.colors.accent, contentColor = Jz.colors.onAccent),
            ) {
                Icon(painterResource(R.drawable.ic_quick_expense), null, modifier = Modifier.padding(end = 8.dp))
                Text("记一笔支出", style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onLedger, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text("查看流水", style = MaterialTheme.typography.titleMedium, color = Jz.colors.ink)
                }
                TextButton(onClick = onAllFeatures, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text("全部功能", style = MaterialTheme.typography.titleMedium, color = Jz.colors.ink)
                }
            }
        }
    }
}
