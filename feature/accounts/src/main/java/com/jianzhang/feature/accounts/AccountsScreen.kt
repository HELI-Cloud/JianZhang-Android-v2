package com.jianzhang.feature.accounts
import androidx.core.graphics.toColorInt
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.jianzhang.core.designsystem.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jianzhang.core.common.Money
import com.jianzhang.core.designsystem.AtlasLazyScreen
import com.jianzhang.core.designsystem.EmptyState
import com.jianzhang.core.designsystem.Jz
import com.jianzhang.core.designsystem.JzDivider
import com.jianzhang.core.designsystem.PageHeader
import com.jianzhang.core.designsystem.SectionTitle
import com.jianzhang.core.model.Account
import com.jianzhang.core.model.AccountBalance
import com.jianzhang.core.model.AccountKind
import com.jianzhang.core.model.Transfer
import java.time.LocalDate

@Composable
fun AccountsScreen(
    onBack: () -> Unit = {},
    record: () -> Unit = {}, subscriptions: () -> Unit = {},
    startTransfer: Boolean = false,
    viewModel: AccountsViewModel = hiltViewModel(),
) {
    val options by viewModel.options.collectAsStateWithLifecycle()
    val rules by viewModel.schedule.collectAsStateWithLifecycle()
    val today = java.time.LocalDate.now()
    val due = remember(today,rules) { com.jianzhang.core.data.upcoming(rules,today,today.plusDays(29)) }
    var managing by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val masked = options["masked"] != "off"
    val state by viewModel.state.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    var detailId by remember {mutableStateOf<Long?>(null)}
    var editing by remember { mutableStateOf<AccountBalance?>(null) }
    var addOpen by remember { mutableStateOf(false) }
    var transferOpen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(startTransfer) }
    var archiving by remember { mutableStateOf<Account?>(null) }
    var deleting by remember { mutableStateOf<Account?>(null) }

    AtlasLazyScreen(
        detail = startTransfer, onBack = onBack,
        contentPadding = PaddingValues(bottom = if (startTransfer) 32.dp else AtlasTokens.tabClearance),
    ) {
        item {
            Column(Modifier.padding(horizontal = Jz.space.page)) {
                WalletSurface(state,options,masked,due,today,viewModel::storeOption,record,subscriptions,
                    {transferOpen=true},{managing=!managing},{addOpen=true},{editing=it},startTransfer,onBack)
                if (managing && masked) Text("点按上方净资产显示金额后管理账户",Modifier.padding(12.dp))
                if (managing && !masked) {
                    NetWorthPanel(state.netWorth.assetsCents,state.netWorth.liabilitiesCents,state.netWorth.totalCents)
                    SectionTitle("账户", right = "${state.balances.size} 个")
                }
            }
        }
        if (managing && !masked) items(state.balances.size) { index ->
            val item = state.balances[index]
            AccountRow(
                item = item,
                onEdit = { detailId=item.account.id },
                onArchive = { if(item.account.archived) viewModel.archiveAccount(item.account,false) else archiving=item.account },
                onDelete = { deleting = item.account },
            )
        }
        if (managing && !masked) item {
            Column(Modifier.padding(horizontal = Jz.space.page)) {
                SectionTitle("本月转账", right = "不计入收支")
                if (state.transfers.isEmpty()) {
                    EmptyState("暂无转账", "把资金从一个账户挪到另一个账户。")
                } else {
                    state.transfers.forEach { transfer ->
                        TransferRow(transfer, state.balances, onDelete = { viewModel.deleteTransfer(transfer.id) })
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    val detail=state.balances.find {it.account.id==detailId}
    if(detail!=null && !masked) key(detail.account.id) {
        var m by remember { mutableStateOf(java.time.YearMonth.now()) }
        val all by remember(m){viewModel.accountRows(m)}.collectAsStateWithLifecycle(emptyList())
        val rows=all.filter {it.txn.accountId==detail.account.id}
        AlertDialog(onDismissRequest={detailId=null},title={Text(detail.account.name)},text={
            Column(Modifier.verticalScroll(rememberScrollState())) {
                MonthControl(m,{m=m.minusMonths(1)},{m=m.plusMonths(1)})
                StudioSummary("当前余额","¥"+Money.format(detail.balanceCents),"$m · ${rows.size} 笔收支 · 不含转账")
                FlowRibbon(List(m.lengthOfMonth()){ i->"${i+1}日" to rows.filter {it.txn.date.dayOfMonth==i+1 &&
                    it.txn.type==com.jianzhang.core.model.TxnType.EXPENSE}.sumOf {it.txn.amountCents} },"账户每日支出")
                rows.take(30).forEach {row->
                    Row(Modifier.padding(vertical=6.dp)){
                        Text("${row.txn.date.dayOfMonth}日  "+row.txn.note.ifBlank{row.categoryName},Modifier.weight(1f))
                        AmountText(row.txn.amountCents,type = row.txn.type)
                    }
                }
                if(rows.size>30) Text("仅显示前 30 笔，全部明细见账本筛选")
            }
        },confirmButton={TextButton({editing=detail;detailId=null}){Text("编辑与调余额")}},
        dismissButton={TextButton({detailId=null}){Text("关闭")}})
    }
    if (addOpen || editing != null) {
        AccountDialog(
            accountBalance = editing,
            onDismiss = { addOpen = false; editing = null },
            onSave = { name, kind, initial, color ->
                viewModel.saveAccount(editing?.account?.id, name, kind, initial, color, "wallet")
                addOpen = false
                editing = null
            },
        )
    }
    if (transferOpen) {
        TransferDialog(
            accounts = state.balances.map { it.account },
            onDismiss = { transferOpen = false; if(startTransfer) onBack() },
            onSave = { from, to, amount, fee, note, date ->
                viewModel.saveTransfer(null, from, to, amount, fee, note, date)
                transferOpen = false
            },
        )
    }
    archiving?.let { account ->
        AlertDialog(
            onDismissRequest={archiving=null},
            title={Text("归档「${account.name}」？")},
            text={Text("保留历史流水。关联周期规则会暂停，自动储蓄会停用，恢复账户后需手动重新启用。")},
            confirmButton={TextButton({viewModel.archiveAccount(account,true);archiving=null}){Text("确认归档")}},
            dismissButton={TextButton({archiving=null}){Text("取消")}},
        )
    }
    deleting?.let { account ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("删除账户") },
            text = { Text("删除“${account.name}”后，流水与周期规则将转入其他可用账户，初始余额和卡面将移除。有关联转账时仅支持归档。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteAccount(account)
                    deleting = null
                }) { Text("删除", color = Jz.colors.expense) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消") } },
        )
    }
    error?.let {
        AlertDialog(
            onDismissRequest = viewModel::clearError,
            title = { Text("操作未完成") },
            text = { Text(it) },
            confirmButton = { TextButton(onClick = viewModel::clearError) { Text("知道了") } },
        )
    }
}

@Composable
private fun NetWorthPanel(assets: Long, liabilities: Long, total: Long) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text("净资产", style = MaterialTheme.typography.labelSmall, color = Jz.colors.ink3)
        Text(
            "¥${Money.format(total)}",
            style = MaterialTheme.typography.displayMedium,
            color = Jz.colors.ink,
            fontFamily = Jz.fontFamily,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Text("资产 ¥${Money.format(assets)}", style = MaterialTheme.typography.bodyMedium, color = Jz.colors.income)
            Text("负债 ¥${Money.format(liabilities)}", style = MaterialTheme.typography.bodyMedium, color = Jz.colors.expense)
        }
    }
}

@Composable
private fun AccountRow(
    item: AccountBalance,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal=14.dp,vertical=2.dp).background(Jz.colors.surface,AtlasTokens.cardShape).clickable(onClick = onEdit)
            .padding(horizontal = Jz.space.page, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassSymbol(Icons.Filled.AccountBalanceWallet, runCatching { Color(item.account.color.toColorInt()) }.getOrElse { Jz.colors.accent })
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item.account.name, style = MaterialTheme.typography.titleMedium, color = Jz.colors.ink)
                if (item.account.archived) {
                    Spacer(Modifier.width(6.dp))
                    Text("已归档", style = MaterialTheme.typography.labelSmall, color = Jz.colors.ink3)
                }
            }
            Text(item.account.kind.label, style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink3)
        }
        Text(
            "¥${Money.format(item.balanceCents)}",
            style = MaterialTheme.typography.titleMedium,
            color = if (item.balanceCents < 0) Jz.colors.expense else Jz.colors.ink,
            fontFamily = Jz.fontFamily,
        )
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Outlined.MoreVert, contentDescription = "更多", tint = Jz.colors.ink3)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("编辑") }, onClick = { menu = false; onEdit() })
                DropdownMenuItem(text = { Text(if (item.account.archived) "恢复" else "归档") }, onClick = { menu = false; onArchive() })
                DropdownMenuItem(
                    text = { Text("删除", color = Jz.colors.expense) },
                    onClick = { menu = false; onDelete() },
                )
            }
        }
    }
}

@Composable
private fun TransferRow(transfer: Transfer, balances: List<AccountBalance>, onDelete: () -> Unit) {
    val from = balances.firstOrNull { it.account.id == transfer.fromAccountId }?.account?.name ?: "账户"
    val to = balances.firstOrNull { it.account.id == transfer.toAccountId }?.account?.name ?: "账户"
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Jz.space.page, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("$from → $to", style = MaterialTheme.typography.titleMedium, color = Jz.colors.ink)
            Text(
                "${transfer.date}  ${transfer.note.ifBlank { "转账" }}",
                style = MaterialTheme.typography.bodyMedium,
                color = Jz.colors.ink3,
            )
        }
        Text(
            "¥${Money.format(transfer.amountCents)}",
            style = MaterialTheme.typography.bodyLarge,
            color = Jz.colors.ink2,
            fontFamily = Jz.fontFamily,
        )
        IconButton(onClick = onDelete) {
            Icon(Icons.Outlined.Delete, contentDescription = "删除转账", tint = Jz.colors.ink3)
        }
    }
}

@Composable
private fun AccountDialog(
    accountBalance: AccountBalance?,
    onDismiss: () -> Unit,
    onSave: (String, AccountKind, Long, String) -> Unit,
) {
    val account = accountBalance?.account
    var name by remember { mutableStateOf(account?.name ?: "") }
    var initial by remember { mutableStateOf(if (accountBalance == null) "" else Money.format(accountBalance.balanceCents)) }
    var kind by remember { mutableStateOf(account?.kind ?: AccountKind.CASH) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (account == null) "新增账户" else "编辑账户") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val newBalance=Money.parseToCents(initial)
                StudioSummary(kind.label,name.ifBlank{"新账户"},if(accountBalance==null) "设置起始余额" else if(newBalance==null) "请输入有效余额"
                    else "原余额 ¥"+Money.format(accountBalance.balanceCents)+" · 变化 ¥"+Money.format(newBalance-accountBalance.balanceCents))
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("账户名称") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = initial,
                    onValueChange = { initial = it },
                    label = { Text(if (account == null) "初始余额" else "余额") },
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AccountKind.entries.forEach {
                        Text(
                            it.label,
                            modifier = Modifier
                                .background(if (kind == it) Jz.colors.accent else Jz.colors.surface)
                                .clickable { kind = it }
                                .padding(horizontal = 7.dp, vertical = 5.dp),
                            color = if (kind == it) Jz.colors.onAccent else Jz.colors.ink2,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) onSave(name, kind, Money.parseToCents(initial.ifBlank { if (account == null) "0" else "" }) ?: return@TextButton, account?.color ?: "#E9B44C")
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun TransferDialog(
    accounts: List<Account>,
    onDismiss: () -> Unit,
    onSave: (Long, Long, Long, Long, String, LocalDate) -> Unit,
) {
    val available = accounts.filterNot { it.archived }
    var from by remember(available) { mutableStateOf(available.firstOrNull()?.id) }
    var to by remember(available) { mutableStateOf(available.getOrNull(1)?.id) }
    var amount by remember { mutableStateOf("") }
    var fee by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now()) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val value = Money.parseToCents(amount)
    val charge = if(fee.isBlank()) 0L else Money.parseToCents(fee)
    val valid = from!=null && to!=null && from!=to && value!=null && value>0 && charge!=null && charge>=0
    androidx.compose.ui.window.Dialog(onDismissRequest=onDismiss, properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)) {
        androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize().mist().safeDrawingPadding().imePadding().padding(horizontal=16.dp)) {
            item {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    GlassBack(onDismiss)
                    Text("转账",Modifier.weight(1f),textAlign=androidx.compose.ui.text.style.TextAlign.Center,color=Jz.colors.ink,style=MaterialTheme.typography.titleLarge)
                    IconButton(enabled=valid,onClick={onSave(requireNotNull(from), requireNotNull(to),requireNotNull(value),requireNotNull(charge),note,date)}) {
                        Icon(Icons.Filled.Check,"确认转账",Modifier.size(38.dp).background(if(valid) Jz.colors.action else Jz.colors.ink3,AtlasTokens.pill).padding(6.dp),tint=Jz.colors.onAction)
                    }
                }
                CashBridge(available.find {it.id==from}?.name ?: "选择账户",
                    available.find {it.id==to}?.name ?: "选择账户",amount,fee)
                if(available.size<2) Text("转账需要两个在用账户",color=Jz.colors.expense)
                GlassGroup {
                    listOf("转出","转入").forEachIndexed { i,label ->
                        var open by remember { mutableStateOf(false) }
                        Box {
                            Row(Modifier.fillMaxWidth().clickable { open=true }.padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
                                GlassSymbol(if(i==0) Icons.Filled.AccountBalanceWallet else Icons.Filled.AccountBalance, if(i==0) Jz.colors.income else Jz.colors.accent)
                                Column(Modifier.weight(1f).padding(start=14.dp)) {
                                    Text(label,style=MaterialTheme.typography.bodyMedium,color=Jz.colors.ink2)
                                    Text(available.firstOrNull { it.id==(if(i==0) from else to) }?.name?:"选择账户",color=Jz.colors.ink,style=MaterialTheme.typography.titleLarge)
                                }
                                Icon(Icons.Filled.ChevronRight,null,tint=Jz.colors.ink3)
                            }
                            DropdownMenu(expanded=open,onDismissRequest={open=false}) {
                                available.forEach { account ->
                                    DropdownMenuItem(text={Text(account.name)},onClick={if(i==0) from=account.id else to=account.id; open=false})
                                }
                            }
                        }
                        if(i==0) IconButton(onClick={ val swap=from; from=to; to=swap },modifier=Modifier.align(Alignment.CenterHorizontally)) {
                            Icon(Icons.Filled.SwapVert,"交换账户",tint=Jz.colors.accent)
                        }
                    }
                }
                GlassGroup(Modifier.padding(vertical=12.dp)) {
                    TextField(fee,{fee=it},Modifier.fillMaxWidth(),label={Text("手续费")},singleLine=true,
                        keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Decimal),
                        colors=TextFieldDefaults.colors(unfocusedContainerColor=Jz.colors.surface))
                    TextButton(onClick={android.app.DatePickerDialog(context,{_,y,m,d -> date=LocalDate.of(y,m+1,d)},date.year,date.monthValue-1,date.dayOfMonth).show()}) { Text("日期    $date") }
                    TextField(note,{note=it},Modifier.fillMaxWidth(),label={Text("备注")},singleLine=true,colors=TextFieldDefaults.colors(unfocusedContainerColor=Jz.colors.surface))
                }
                "123456789.0⌫".chunked(3).forEach { keys ->
                    Row(Modifier.padding(bottom=6.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        keys.forEach { key ->
                            Box(Modifier.weight(1f).height(48.dp).clip(AtlasTokens.chipShape).background(Jz.colors.surface).clickable {
                                if(key=='⌫') amount=amount.dropLast(1)
                                else if((amount+key).matches(Regex("[0-9]{0,12}([.][0-9]{0,2})?"))) amount=if(amount.isEmpty() && key=='.') "0." else amount+key
                            },contentAlignment=Alignment.Center) { Text(key.toString(),color=Jz.colors.ink,fontSize=23.sp) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WalletSurface(state: AccountsUiState, options: Map<String,String>, masked: Boolean,
    due: List<com.jianzhang.core.data.Upcoming>, today: java.time.LocalDate,
    store: (String,String)->Unit, record: ()->Unit, subscriptions: ()->Unit,
    transfer: ()->Unit, manage: ()->Unit, add: ()->Unit, edit: (AccountBalance)->Unit,
    startTransfer: Boolean, onBack: ()->Unit) {
    Row(verticalAlignment=Alignment.CenterVertically) { if (startTransfer) GlassBack(onBack); PageHeader(
        "钱包",
        trailing = {
            Row {
                IconButton(onClick = { manage() }) {
                    Icon(Icons.Filled.Settings, "管理账户",tint=Jz.colors.ink)
                }
                IconButton(onClick = { add() }) { Icon(Icons.Outlined.Add,"新增账户",tint=Jz.colors.ink) }
            }
        })
    }
    Row(Modifier.clickable { store("masked", if (masked) "off" else "on") }
        .heightIn(min=38.dp),verticalAlignment=Alignment.CenterVertically) {
        Text("净资产",color=Jz.colors.ink2)
        Spacer(Modifier.width(6.dp))
        Icon(if(masked) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
            if(masked) "显示金额" else "隐藏金额",Modifier.size(18.dp),tint=Jz.colors.ink2)
    }
    Text(if(masked) "¥ ••••••" else "¥" + Money.format(state.netWorth.totalCents),
        fontSize=32.sp, fontWeight=FontWeight.Bold,color=Jz.colors.ink)
    Spacer(Modifier.height(13.dp))
    val live = state.balances.filterNot { it.account.archived }
    if(live.isEmpty() && !state.loading) GlassPrimaryButton("添加首个账户",{ add() })
    WalletDeck(live, options, masked, store, due, record,
        { transfer() },{ manage() }) { edit(it) }
    Row(Modifier.fillMaxWidth().background(Jz.colors.surface, RoundedCornerShape(13.dp))
        .clickable(onClick=subscriptions).padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
        Text("即将扣款",fontWeight=FontWeight.Bold,color=Jz.colors.ink)
        Text(" · 未来7天",Modifier.weight(1f),color=Jz.colors.ink2,fontSize=12.sp)
        Text(if(masked) "••••  ›" else "¥" + Money.format(due.filter { it.date < today.plusDays(7) }
            .sumOf { it.rule.amountCents }) + "  ›",color=Jz.colors.ink,fontWeight=FontWeight.Bold)
    }
}
