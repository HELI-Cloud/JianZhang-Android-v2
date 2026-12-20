package com.jianzhang.feature.ledger

import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.jianzhang.core.designsystem.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.jianzhang.core.common.Dates
import com.jianzhang.core.common.Money
import com.jianzhang.core.designsystem.AtlasAvatar
import com.jianzhang.core.designsystem.AtlasShare
import com.jianzhang.core.designsystem.AtlasChip
import com.jianzhang.core.designsystem.AtlasLazyScreen
import com.jianzhang.core.designsystem.AtlasTokens
import com.jianzhang.core.designsystem.AtlasTrend
import com.jianzhang.core.designsystem.AtlasPrimaryAction
import com.jianzhang.core.designsystem.EmptyState
import com.jianzhang.core.designsystem.CategoryMark
import com.jianzhang.core.designsystem.MoneyLabel
import com.jianzhang.core.designsystem.MonthControl
import com.jianzhang.core.designsystem.Jz
import com.jianzhang.core.designsystem.JzDivider
import com.jianzhang.core.designsystem.PageHeader
import com.jianzhang.core.model.Account
import com.jianzhang.core.model.Category
import com.jianzhang.core.model.Tag
import com.jianzhang.core.model.Transfer
import com.jianzhang.core.model.TxnType
import com.jianzhang.core.model.TxnWithCategory
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LedgerScreen(
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onOpenMine: () -> Unit,
    onShare: () -> Unit,
    onRecord: () -> Unit,
    translucent: Boolean,
    searchRequested: Boolean = false,
    onSearchHandled: () -> Unit = {},
    viewModel: LedgerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val entries = viewModel.entries.collectAsLazyPagingItems()
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var deletingRows by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var committing by remember { mutableStateOf(false) }
    fun commitLedgerChange(action:suspend ()->Unit) {
        if(committing) return
        committing=true
        scope.launch {
            try { action() }
            catch(e:kotlinx.coroutines.CancellationException) { throw e }
            catch(e:Exception) { actionError=if(e is IllegalArgumentException) e.message ?: "请重新选择" else "本次修改未完成，请刷新账本后重试" }
            finally { committing=false }
        }
    }
    if(deletingRows.isNotEmpty()) AlertDialog(
        onDismissRequest={deletingRows=emptySet()},
        title={Text("删除选中的 ${deletingRows.size} 笔流水？")},
        text={Text("对应票据也会删除，此操作无法撤销。")},
        confirmButton={TextButton({
            val expected=deletingRows
            deletingRows=emptySet()
            commitLedgerChange {
                require(viewModel.selected.value==expected) { "选择已改变，请重新确认" }
                viewModel.deleteSelected()
            }
        }) {Text("确认删除",color=Jz.colors.expense)}},
        dismissButton={TextButton({deletingRows=emptySet()}) {Text("取消")}},
    )
    actionError?.let { message ->
        AlertDialog(onDismissRequest={actionError=null},title={Text("未完成")},text={Text(message)},
            confirmButton={TextButton({actionError=null}){Text("知道了")}})
    }
    var bulkCategory by remember { mutableStateOf(false) }
    var bulkTag by remember { mutableStateOf(false) }
    var bulkAccount by remember { mutableStateOf(false) }
    var deletingTransfer by remember { mutableStateOf<Transfer?>(null) }

    var searchVisible by rememberSaveable { mutableStateOf(false) }
    var focusSearch by remember { mutableStateOf(false) }
    var layoutMode by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    val filtered = state.type != null || state.accountId != null || state.tagId != null || state.query.isNotBlank()
    fun clearFilters() {
        viewModel.selectDay(null)
        viewModel.setType(null)
        viewModel.setAccount(null)
        viewModel.setTag(null)
        viewModel.setQuery("")
    }
    var detail by remember { mutableStateOf<TxnWithCategory?>(null) }
    detail?.let { row ->
        var removing by remember { mutableStateOf(false) }
        val tagIds by produceState<List<Long>>(emptyList(), row.txn.id) { value = viewModel.detailTags(row.txn.id) }
        androidx.compose.ui.window.Dialog(onDismissRequest={detail=null},properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)) {
            LazyColumn(Modifier.fillMaxSize().mist().safeDrawingPadding().padding(horizontal=16.dp)) {
                item {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        GlassBack { detail=null }
                        Text("流水详情",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,textAlign=TextAlign.Center,color=Jz.colors.ink)
                        TextButton(onClick={detail=null; onEdit(row.txn.id)}) { Text("编辑") }
                    }
                    Column(Modifier.fillMaxWidth().padding(vertical=32.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)) {
                        CategoryMark(row.categoryIcon,row.txn.type,size=84.dp)
                        Text(row.categoryName,style=MaterialTheme.typography.headlineMedium,color=Jz.colors.ink)
                        MoneyLabel((if(row.txn.type==TxnType.INCOME) "+¥" else "−¥")+Money.format(row.txn.amountCents))
                    }
                    GlassGroup {
                        val fields = listOf("类型" to if(row.txn.type==TxnType.INCOME) "收入" else "支出",
                            "账户" to (row.accountName?:"—"), "日期" to Dates.cnDate(row.txn.date),
                            "标签" to state.tags.filter{it.id in tagIds}.joinToString("、"){it.name}.ifBlank{"—"},
                            "备注" to row.txn.note.ifBlank{"—"})
                        val symbols=listOf(Icons.Filled.Layers,Icons.Filled.AccountBalanceWallet,Icons.Filled.CalendarToday,Icons.Filled.LocalOffer,Icons.Filled.Edit)
                        fields.forEachIndexed { i,(key,v) ->
                            Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
                                Icon(symbols[i],null,tint=Jz.colors.accent)
                                Text(key,Modifier.padding(horizontal=12.dp),color=Jz.colors.ink)
                                Text(v,Modifier.weight(1f),textAlign=TextAlign.End,color=Jz.colors.ink2)
                            }
                            if(i<fields.lastIndex) JzDivider(Modifier.padding(start=50.dp))
                        }
                    }
                    TextButton(onClick={removing=true},modifier=Modifier.fillMaxWidth().padding(top=20.dp).background(Jz.colors.surface,AtlasTokens.cardShape)) {Text("删除流水",color=Jz.colors.expense)}
                }
            }
            if(removing) AlertDialog(onDismissRequest={removing=false},title={Text("删除这笔流水？")},
                confirmButton={TextButton(onClick={detail=null; commitLedgerChange { viewModel.removeDetail(row.txn.id) }}) {Text("删除")}},
                dismissButton={TextButton(onClick={removing=false}) {Text("取消")}})
        }
    }
    val visibleTransfers = state.transfers.isNotEmpty() && (state.transfersOnly || !filtered)
    val trend = remember(state.dailyExpense) { state.dailyExpense.toSortedMap().values.toList() }

    val listState = rememberLazyListState()
    LaunchedEffect(searchRequested) {
        if (searchRequested) {

            listState.scrollToItem(0)
            searchVisible = true
            focusSearch = true
            onSearchHandled()
        }
    }
    AtlasLazyScreen(modifier = modifier.imePadding(), state = listState,
        translucent = translucent, onRecord = onRecord) {
        item(key = "ledger-heading") {
          Column(Modifier.padding(horizontal = Jz.space.page)) {
            LedgerHeading(searchVisible || state.query.isNotEmpty(),filtersOpen || filtered,{
                if(searchVisible) viewModel.setQuery("")
                searchVisible=!searchVisible
                focusSearch=searchVisible
            },{filtersOpen=!filtersOpen})
            LedgerCalendar(state, layoutMode, { layoutMode = it }, viewModel::selectDay,viewModel::previousMonth,viewModel::nextMonth)
            if(searchVisible || state.query.isNotEmpty()) SearchBox(state.query, viewModel::setQuery, focusSearch) { focusSearch = false }
            Spacer(Modifier.height(8.dp))
            if (filtersOpen || state.accountId != null || state.tagId != null) {
                if (state.accounts.isNotEmpty()) AccountFilter(state.accounts, state.accountId, viewModel::setAccount)
                if (state.tags.isNotEmpty()) TagFilter(state.tags, state.tagId, viewModel::setTag)
                Spacer(Modifier.height(6.dp))
            }
            if(filtersOpen) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    AtlasPrimaryAction("记一笔",onRecord)
                    AtlasHeaderActions(onOpenMine,onShare)
                }
                Spacer(Modifier.height(10.dp))
                Column(Modifier.fillMaxWidth().background(Jz.colors.surface, AtlasTokens.cardShape)
                    .padding(AtlasTokens.cardPadding)) {
                    Text(
                        when {
                            state.transfersOnly -> "转账"
                            state.day != null -> "当日支出"
                            filtered -> "筛选结果"
                            state.month == java.time.YearMonth.now() -> "本月支出"
                            else -> "所选月支出"
                        },
                        style = AtlasTokens.microCaps.copy(fontFamily = Jz.fontFamily), color = Jz.colors.ink2,
                    )
                    if (state.transfersOnly) {
                        MoneyLabel(state.transfers.size.toString() + " 笔", style = MaterialTheme.typography.displaySmall)
                    } else {
                        Row(Modifier.fillMaxWidth().padding(top = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Bottom) {
                            MoneyLabel(if (state.loading) "—" else "¥ " + Money.format(state.expense), Modifier.weight(1f),
                                style = MaterialTheme.typography.displaySmall)
                            Column(Modifier.weight(0.6f), horizontalAlignment = Alignment.End) {
                                Text("收入", color = Jz.colors.ink2, style = MaterialTheme.typography.labelSmall)
                                MoneyLabel(if (state.loading) "—" else "¥ " + Money.format(state.income),
                                    style = MaterialTheme.typography.labelLarge, color = Jz.colors.income, alignment = TextAlign.End)
                            }
                        }
                        if (!filtered && !state.loading && trend.size >= 2) {
                            AtlasTrend(trend, "所选月份有记录日期的支出走势", Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if(filtersOpen || state.type!=null || state.transfersOnly) TypeFilter(state.type, state.transfersOnly, viewModel::setType, viewModel::setTransfersOnly)
            Spacer(Modifier.height(10.dp))
          }
        }

        if (selected.isNotEmpty()) {
          stickyHeader(key = "ledger-selection") {
            Row(
                Modifier.fillMaxWidth().background(Jz.colors.surface).padding(start = Jz.space.page, end = Jz.space.page, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("已选 ${selected.size} 笔", color = Jz.colors.ink2, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.width(10.dp))
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BulkAction("改分类", Jz.colors.accent) { bulkCategory = true }
                    BulkAction("改账户", Jz.colors.accent) { bulkAccount = true }
                    BulkAction("加标签", Jz.colors.accent) { bulkTag = true }
                    BulkAction("删除", Jz.colors.expense) { deletingRows=selected.toSet() }
                    BulkAction("取消", Jz.colors.ink3) { viewModel.clearSelection() }
                }
            }
          }
        }

        when {
            entries.itemCount == 0 && entries.loadState.refresh is LoadState.Loading && !visibleTransfers -> item {
                Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Jz.colors.accent, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                }
            }
            entries.itemCount == 0 && entries.loadState.refresh is LoadState.Error && !visibleTransfers -> item {
                Box(
                    Modifier.fillMaxWidth().height(100.dp).clickable { entries.retry() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("流水加载失败，点击重试", color = Jz.colors.expense, style = MaterialTheme.typography.bodyMedium)
                }
            }
            entries.itemCount == 0 && entries.loadState.refresh is LoadState.NotLoading && !visibleTransfers -> item {
                if (state.transfersOnly) {
                    EmptyState("所选时段没有转账", "在账户页可以发起账户间转账")
                } else {
                    EmptyState("没有匹配的流水", "换个月份或筛选条件试试",
                        action = if (filtered || state.day != null) ({ TextButton(onClick = ::clearFilters) { Text("清除筛选") } }) else null)
                }
            }
            else -> {
                if (visibleTransfers) {
                    item(key = "transfer-header") {
                        Row(
                            Modifier.fillMaxWidth().padding(start = Jz.space.page, end = Jz.space.page, top = 16.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "本月转账",
                                style = MaterialTheme.typography.labelSmall,
                                color = Jz.colors.ink3,
                                modifier = Modifier.weight(1f),
                            )
                            Text("${state.transfers.size} 笔", style = MaterialTheme.typography.labelSmall, color = Jz.colors.ink3)
                        }
                    }
                    items(state.transfers, key = { "t-${it.id}" }) { transfer ->
                        TransferRow(
                            transfer = transfer,
                            accounts = state.accounts,
                            onDelete = { deletingTransfer = transfer },
                        )
                    }
                }
                if (!state.transfersOnly) items(count = entries.itemCount, key = entries.itemKey { item ->
                    when (item) {
                        is LedgerEntry.DateHeader -> "date-" + item.date
                        is LedgerEntry.Row -> "tx-" + item.value.txn.id
                    }
                }) { index ->
                    when (val entry = entries[index]) {
                        is LedgerEntry.DateHeader -> {
                            val date = entry.date
                            val sum = state.dailyExpense[Dates.iso(date)] ?: 0L
                            LedgerDayLabel(date,sum,filtered)
                        }
                        is LedgerEntry.Row -> {
                            val row = entry.value
                            LedgerRow(
                                row = row, layoutMode = layoutMode,
                                groupShape = RoundedCornerShape(
                                    topStart=if(index==0 || entries.peek(index-1) !is LedgerEntry.Row) 17.dp else 0.dp,
                                    topEnd=if(index==0 || entries.peek(index-1) !is LedgerEntry.Row) 17.dp else 0.dp,
                                    bottomStart=if(index+1>=entries.itemCount || entries.peek(index+1) !is LedgerEntry.Row) 17.dp else 0.dp,
                                    bottomEnd=if(index+1>=entries.itemCount || entries.peek(index+1) !is LedgerEntry.Row) 17.dp else 0.dp),
                                selected = row.txn.id in selected,
                                onClick = { if(selected.isEmpty()) detail=row else viewModel.toggle(row.txn.id) },
                                onLongClick = { viewModel.toggle(row.txn.id) },
                            )
                        }
                        null -> Unit
                    }
                }
                when (val append = entries.loadState.append) {
                    is LoadState.Loading -> item(key = "paging-loading") {
                        Box(
                            Modifier.fillMaxWidth().padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = Jz.colors.accent, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                        }
                    }
                    is LoadState.Error -> item(key = "paging-error") {
                        Box(
                            Modifier.fillMaxWidth().clickable { entries.retry() }.padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("加载更多失败，点击重试", color = Jz.colors.expense, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    if (bulkCategory) {
        ChoiceDialog(
            title = "批量改分类",
            options = state.categories
                .filter { state.type == null || it.type == state.type }
                .map { it.id to ((if(it.type==TxnType.EXPENSE) "支出 · " else "收入 · ") + it.name) },
            includeNone = true,
            noneLabel = "设为未分类",
            onDismiss = { bulkCategory = false },
            onPick = { id ->
                bulkCategory = false
                commitLedgerChange { viewModel.setCategoryForSelected(id) }
            },
        )
    }
    if (bulkAccount) {
        ChoiceDialog(
            title = "批量改账户",
            options = state.accounts.filterNot { it.archived }.map { it.id to it.name },
            includeNone = true,
            noneLabel = "设为无账户",
            onDismiss = { bulkAccount = false },
            onPick = { id ->
                bulkAccount = false
                commitLedgerChange { viewModel.setAccountForSelected(id) }
            },
        )
    }
    if (bulkTag) {
        ChoiceDialog(
            title = "批量加标签",
            options = state.tags.map { it.id to it.name },
            includeNone = false,
            noneLabel = "",
            onDismiss = { bulkTag = false },
            onPick = { id ->
                bulkTag = false
                if (id != null) commitLedgerChange { viewModel.addTagToSelected(id) }
            },
        )
    }
    deletingTransfer?.let { transfer ->
        AlertDialog(
            onDismissRequest = { deletingTransfer = null },
            title = { Text("删除转账") },
            text = { Text("转账记录会被删除，账户余额会随之恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    commitLedgerChange { viewModel.deleteTransfer(transfer.id) }
                    deletingTransfer = null
                }) { Text("删除", color = Jz.colors.expense) }
            },
            dismissButton = { TextButton(onClick = { deletingTransfer = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun BulkAction(label: String, color: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Text(
        text = label,
        color = color,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
private fun AccountFilter(accounts: List<Account>, selected: Long?, onSelect: (Long?) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Chip("全部账户", selected == null) { onSelect(null) }
        }
        items(accounts, key = { it.id }) { account ->
            Chip(account.name, selected == account.id) { onSelect(account.id) }
        }
    }
}

@Composable
private fun TagFilter(tags: List<Tag>, selected: Long?, onSelect: (Long?) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Chip("全部标签", selected == null) { onSelect(null) }
        }
        items(tags, key = { it.id }) { tag ->
            Chip(tag.name, selected == tag.id) { onSelect(tag.id) }
        }
    }
}

@Composable
private fun Chip(label: String, active: Boolean, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = if (active) Jz.colors.onAccent else Jz.colors.ink2,
        modifier = Modifier
            .background(if (active) Jz.colors.accent else Jz.colors.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

@Composable
private fun ChoiceDialog(
    title: String,
    options: List<Pair<Long, String>>,
    includeNone: Boolean,
    noneLabel: String,
    onDismiss: () -> Unit,
    onPick: (Long?) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn {
                if (includeNone) {
                    item { ChoiceItem(noneLabel) { onPick(null) } }
                }
                items(options, key = { it.first }) { option ->
                    ChoiceItem(option.second) { onPick(option.first) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun ChoiceItem(label: String, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.bodyLarge,
        color = Jz.colors.ink,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
    )
    JzDivider()
}

@Composable
private fun TransferRow(transfer: Transfer, accounts: List<Account>, onDelete: () -> Unit) {
    val from = accounts.firstOrNull { it.id == transfer.fromAccountId }?.name ?: "账户"
    val to = accounts.firstOrNull { it.id == transfer.toAccountId }?.name ?: "账户"
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onDelete).padding(horizontal = Jz.space.page, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("$from → $to", style = MaterialTheme.typography.titleMedium, color = Jz.colors.ink)
            Text(
                listOfNotNull(Dates.iso(transfer.date), transfer.note.ifBlank { null }).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = Jz.colors.ink3,
            )
        }
        Text(
            Money.format(transfer.amountCents),
            color = Jz.colors.ink2,
            fontFamily = Jz.fontFamily,
            style = MaterialTheme.typography.titleMedium,
        )
    }
    JzDivider()
}

@Composable
private fun TypeFilter(
    type: TxnType?,
    transfersOnly: Boolean,
    onChange: (TxnType?) -> Unit,
    onTransfers: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().background(Jz.colors.track,AtlasTokens.tileShape).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        FilterCell("全部", type == null && !transfersOnly, Modifier.weight(1f)) { onChange(null) }
        FilterCell("支出", type == TxnType.EXPENSE, Modifier.weight(1f)) { onChange(TxnType.EXPENSE) }
        FilterCell("收入", type == TxnType.INCOME, Modifier.weight(1f)) { onChange(TxnType.INCOME) }
        FilterCell("转账", transfersOnly, Modifier.weight(1f), onClick = onTransfers)
    }
}

@Composable
private fun FilterCell(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.heightIn(min=40.dp).clip(AtlasTokens.chipShape).background(if(selected) Jz.colors.surface else Color.Transparent).clickable(onClick=onClick),contentAlignment=Alignment.Center) {
        Text(label,color=Jz.colors.ink,style=MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun SearchBox(query: String, onChange: (String) -> Unit, autoFocus: Boolean, onFocused: () -> Unit) {
    val shape = AtlasTokens.pill
    val requester = remember { FocusRequester() }
    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            requester.requestFocus()
            onFocused()
        }
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape).background(Jz.colors.surface)
            .border(1.dp, Jz.colors.line, shape).padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = Jz.colors.ink3, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text("搜索流水", color = Jz.colors.ink3, style = MaterialTheme.typography.bodyMedium)
            BasicTextField(
                value = query,
                onValueChange = onChange,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Jz.colors.ink),
                cursorBrush = SolidColor(Jz.colors.accent),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().focusRequester(requester),
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onChange("") }) {
                Icon(Icons.Outlined.Close, contentDescription = "清除搜索", tint = Jz.colors.ink2)
            }
        }
    }
}

@Composable
private fun LedgerIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, active: Boolean, onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp).clip(shape)
            .background(if (active) Jz.colors.selection else Jz.colors.surface)
            .border(1.dp, Jz.colors.line, shape),
    ) { Icon(icon, contentDescription = label, tint = if (active) Jz.colors.accent else Jz.colors.ink) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LedgerRow(
    layoutMode: Int,
    row: TxnWithCategory,
    groupShape: RoundedCornerShape,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val label = if (selected) "取消选择" else "选择这笔流水"
    Column(
        Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical = if (layoutMode==1) 4.dp else 0.dp)
            .background(if (selected) Jz.colors.selection else Jz.colors.surface,
                if (layoutMode == 1) RoundedCornerShape(14.dp) else groupShape)
            .drawWithContent {
                drawContent()
                if (layoutMode == 1) {
                    val x = size.width * .64f
                    val ink = androidx.compose.ui.graphics.Color.Gray.copy(alpha=.34f)
                    drawLine(ink, androidx.compose.ui.geometry.Offset(x,0f), androidx.compose.ui.geometry.Offset(x,size.height),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f,6f)))
                }
            }
            .semantics { this.selected = selected }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = label)
            .padding(horizontal = Jz.space.page),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min=48.dp).padding(vertical = if (layoutMode == 2) 2.dp else 11.dp), verticalAlignment = Alignment.CenterVertically) {
            if (layoutMode != 2) {
                CategoryMark(row.categoryIcon, row.txn.type)
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(row.txn.note.ifBlank { row.categoryName }, color = Jz.colors.ink,
                    style = MaterialTheme.typography.titleLarge)
                if (layoutMode != 2) Text(listOfNotNull(row.categoryName, row.accountName).joinToString(" · "), color = Jz.colors.ink2,
                    style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            if (selected) Icon(Icons.Outlined.Check, contentDescription = null, tint = Jz.colors.accent, modifier = Modifier.size(18.dp))
            val income = row.txn.type == TxnType.INCOME
            MoneyLabel(
                (if (income) "+¥ " else "−¥ ") + Money.format(row.txn.amountCents),
                Modifier.weight(0.66f, fill = false),
                style = MaterialTheme.typography.titleMedium,
                color = if (income) Jz.colors.income else Jz.colors.ink, alignment = TextAlign.End,
            )
        }
    }
}

@Composable
fun LedgerDayLabel(date: java.time.LocalDate, sum: Long, filtered: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(start = Jz.space.page, end = Jz.space.page, top = 18.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val today = java.time.LocalDate.now()
        val label = when (date) {
            today -> "今天"
            today.minusDays(1) -> "昨天"
            else -> Dates.weekday(date)
        }
        Text(label + " · " + date.monthValue + " 月 " + date.dayOfMonth + " 日",
            color = Jz.colors.ink2, style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.weight(1f))
        if (sum > 0 && !filtered) {
            MoneyLabel("支出 ¥ " + Money.format(sum),
                style = MaterialTheme.typography.labelLarge, color = Jz.colors.ink2,
                alignment = TextAlign.End)
        }

    }
}

@Composable
fun LedgerHeading(searching:Boolean,filtered:Boolean, search:()->Unit, filters:()->Unit) {
    PageHeader(title="账本",trailing={
        LedgerIconButton(Icons.Outlined.Search,"搜索流水",searching,search)
        Spacer(Modifier.width(6.dp))
        LedgerIconButton(Icons.Outlined.FilterList,"账户与标签筛选",filtered,filters)
    })
}
