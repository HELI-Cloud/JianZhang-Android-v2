package com.jianzhang.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jianzhang.core.designsystem.Jz
import com.jianzhang.core.designsystem.JzDivider
import com.jianzhang.core.model.Account

@Composable
fun OnboardingScreen(
    accounts: List<Account>,
    busy: Boolean,
    error: String?,
    onComplete: (Boolean, Boolean, Long?) -> Unit,
) {
    var step by remember { mutableIntStateOf(1) }
    var createStarterAccounts by remember { mutableStateOf(true) }
    var includeSamples by remember { mutableStateOf(false) }
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id) }

    Box(
        Modifier
            .fillMaxSize()
            .background(Jz.colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 22.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("简账", style = MaterialTheme.typography.titleLarge, color = Jz.colors.ink, fontWeight = FontWeight.SemiBold)
                Text("$step / 3", style = MaterialTheme.typography.labelLarge, color = Jz.colors.ink3)
            }
            Spacer(Modifier.height(42.dp))
            when (step) {
                1 -> {
                    Text("开始记清每一笔", style = MaterialTheme.typography.displaySmall, color = Jz.colors.ink)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "账本保存在这台设备上。先完成账户与提醒设置，之后可以随时在设置中修改。",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Jz.colors.ink2,
                    )
                    Spacer(Modifier.height(30.dp))
                    SetupPoint("账户独立", "微信、支付宝和银行卡分别记录，余额只在记账或转账时变化。")
                    SetupPoint("提醒一致", "应用内提醒与系统通知使用同一套判断规则。")
                    SetupPoint("备份可控", "备份文件由你选择保存位置，必要时可设置加密口令。")
                }
                2 -> {
                    Text("账户与默认选项", style = MaterialTheme.typography.headlineMedium, color = Jz.colors.ink)
                    Spacer(Modifier.height(22.dp))
                    ToggleLine(
                        title = "创建常用账户",
                        caption = "创建微信、支付宝和银行卡，余额均从 0 开始",
                        checked = createStarterAccounts,
                        onCheckedChange = { createStarterAccounts = it },
                    )
                    Spacer(Modifier.height(22.dp))
                    Text("默认账户", style = MaterialTheme.typography.titleMedium, color = Jz.colors.ink)
                    Text(
                        "新记账时优先选中这个账户",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Jz.colors.ink3,
                    )
                    Spacer(Modifier.height(10.dp))
                    accounts.take(8).forEach { account ->
                        AccountChoice(
                            account = account,
                            selected = selectedAccountId == account.id,
                            onClick = { selectedAccountId = account.id },
                        )
                    }
                    if (createStarterAccounts) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "未单独选择时，完成后默认使用微信账户。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Jz.colors.ink3,
                        )
                    }
                }
                else -> {
                    Text("最后确认", style = MaterialTheme.typography.headlineMedium, color = Jz.colors.ink)
                    Spacer(Modifier.height(22.dp))
                    ToggleLine(
                        title = "添加示例账目",
                        caption = "仅空账本添加三条示例，可在账本页删除",
                        checked = includeSamples,
                        onCheckedChange = { includeSamples = it },
                    )
                    Spacer(Modifier.height(18.dp))
                    SetupPoint("备份提醒", "有流水且超过 30 天未导出备份时，会在提醒页提示一次。")
                    SetupPoint("系统通知", "首次启用提醒时，Android 会请求通知权限。")
                    SetupPoint("数据不迁移", "现有账本不会被改写；示例账目只在新空账本中按需添加。")
                }
            }
            error?.let {
                Spacer(Modifier.height(18.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium, color = Jz.colors.expense)
            }
            Spacer(Modifier.height(34.dp))
            JzDivider()
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (step > 1) {
                    OutlinedButton(
                        onClick = { step-- },
                        enabled = !busy,
                        modifier = Modifier.weight(1f),
                    ) { Text("上一步") }
                }
                Button(
                    onClick = {
                        if (step < 3) {
                            step++
                        } else {
                            onComplete(createStarterAccounts, includeSamples, selectedAccountId)
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.weight(if (step > 1) 1f else 1.7f),
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.height(18.dp),
                            color = Jz.colors.onAccent,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(if (step == 3) "进入账本" else "继续")
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupPoint(title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Jz.colors.ink)
        Spacer(Modifier.height(4.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink2)
    }
}

@Composable
private fun ToggleLine(
    title: String,
    caption: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Jz.colors.ink)
            Text(caption, style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink3)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AccountChoice(account: Account, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (selected) Jz.colors.surface else Jz.colors.bg)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(account.name, style = MaterialTheme.typography.titleMedium, color = Jz.colors.ink)
            Text(account.kind.label, style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink3)
        }
        Text(
            if (selected) "已选择" else "选择",
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Jz.colors.accent else Jz.colors.ink3,
        )
    }
}
