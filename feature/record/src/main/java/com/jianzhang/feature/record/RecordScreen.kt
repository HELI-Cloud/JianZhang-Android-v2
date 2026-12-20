package com.jianzhang.feature.record

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.jianzhang.core.designsystem.*
import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.SouthWest
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jianzhang.core.common.Dates
import com.jianzhang.core.designsystem.AtlasTokens
import com.jianzhang.core.designsystem.GlassPrimaryButton
import com.jianzhang.core.designsystem.Jz
import com.jianzhang.core.designsystem.JzDivider
import com.jianzhang.core.designsystem.CategoryMark
import com.jianzhang.core.designsystem.MoneyLabel
import com.jianzhang.core.designsystem.jzPress
import com.jianzhang.core.model.Account
import com.jianzhang.core.model.Category
import com.jianzhang.core.model.Tag
import com.jianzhang.core.model.TxnType
import java.time.LocalDate

@Composable
fun RecordScreen(
    onClose: () -> Unit,
    onSaved: (Long) -> Unit,
    onTransfer: () -> Unit,
    onSmart: () -> Unit,
    modifier: Modifier = Modifier,
    simpleMode: Boolean = false,
    viewModel: RecordViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var accountMenu by remember { mutableStateOf(false) }
    var showDetails by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is RecordEvent.Saved -> onSaved(event.id)
                is RecordEvent.Failed -> Unit
                RecordEvent.Continued -> android.widget.Toast.makeText(context, "已保存，继续记账", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    BackHandler(enabled = showDetails) { showDetails = false }
    if (state.quickExpense && !showDetails) {
        QuickRecord(state, viewModel, onClose, { showDetails = true }, simpleMode, modifier)
        return
    }
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val window = LocalWindowInfo.current.containerSize
    val screenWidth = with(LocalDensity.current) { window.width.toDp().value }
    val fontScale = LocalDensity.current.fontScale
    val columns = when {
        fontScale >= 1.6f -> 2
        fontScale > 1.2f || screenWidth < 360 -> 3
        else -> 4
    }
    Column(
        modifier
            .fillMaxSize()
            .mist()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { if (showDetails) showDetails = false else onClose() }) {
                Icon(Icons.Outlined.Close, contentDescription = if (showDetails) "返回快捷记账" else "关闭",
                    tint = Jz.colors.ink2)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                if (state.editing) "编辑记录" else "记一笔",
                style = MaterialTheme.typography.titleLarge,
                color = Jz.colors.ink,
                modifier = Modifier.weight(1f).semantics { heading() }, textAlign=TextAlign.Center,
            )
            IconButton(onClick=viewModel::save,enabled=state.canSave) {
                Icon(Icons.Filled.Check, "保存",Modifier.size(38.dp).background(if(state.canSave) Jz.colors.action else Jz.colors.ink3,AtlasTokens.pill).padding(7.dp),tint=Jz.colors.onAction)
            }
        }
        TypeSwitch(state.type, viewModel::setType, if(state.editing) null else onTransfer)
        AmountPanel(state.amountText, state.type)
        var calc by remember { mutableStateOf(false) }
        var operation by remember { mutableStateOf("") }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = { operation=""; calc = true }) { Text("计算器") }
            if (!state.editing) {
                var templates by remember { mutableStateOf(false) }
                TextButton(onClick = { templates = true }) { Text("模板") }
                if (templates) TemplateChooser(viewModel, state) { templates = false }
                TextButton(onClick = onSmart) { Text("智能录入") }
                TextButton(enabled = state.canSave, onClick = viewModel::continueRecording) { Text("保存并继续") }
            }
        }
        if (calc) {
            var formula by remember { mutableStateOf(state.amountText.replace(",", "")+operation) }
            val cents = runCatching { com.jianzhang.core.common.calculateCents(formula) }.getOrNull()
            androidx.compose.material3.AlertDialog(onDismissRequest = { calc = false }, title = { Text("计算金额") },
                text = {
                    Column {
                        androidx.compose.material3.OutlinedTextField(formula, { formula = it.take(100) }, singleLine = true)
                        Text(cents?.let { "¥" + com.jianzhang.core.common.Money.format(it) } ?: "例：15+12.9+128÷4")
                        Row { listOf("+","-","×","÷","清空").forEach { op ->
                            TextButton(onClick = { formula = if (op == "清空") "" else formula + op },
                                modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) { Text(op) }
                        } }
                    }
                }, confirmButton = { TextButton(enabled = cents != null, onClick = {
                    cents?.let(viewModel::useCalculation); calc = false
                }) { Text("带入金额") } })
        }
        if (state.error != null) {
            Text(state.error.orEmpty(), color = Jz.colors.expense, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp))
        }

        var allCategories by rememberSaveable(state.type) { mutableStateOf(false) }
        val choices=state.visibleCategories
        val capacity=columns*2
        val collapsed=!allCategories && choices.size>capacity
        val display=if(collapsed) {
            val first=choices.take(capacity-1)
            val selected=choices.firstOrNull { it.id==state.categoryId }
            if(selected!=null && selected !in first) first.dropLast(1)+selected else first
        } else choices
        val short=with(LocalDensity.current) { window.height.toDp() < 570.dp }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        ) {
            items(display.chunked(columns)) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { category ->
                        CategoryCell(
                            category = category,
                            selected = category.id == state.categoryId,
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.chooseCategory(category.id) },
                        )
                    }
                    if(collapsed && row.size<columns) {
                        Column(Modifier.weight(1f).clickable { allCategories=true }.padding(vertical=3.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                            GlassSymbol(Icons.Filled.MoreHoriz,Jz.colors.ink2,48.dp)
                            Spacer(Modifier.height(6.dp))
                            Text("更多",color=Jz.colors.ink2,style=MaterialTheme.typography.bodyMedium)
                        }
                    } else repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(8.dp))
            }
            item {
                if(allCategories && choices.size>capacity) TextButton(onClick={allCategories=false}) {Text("收起分类")}
                GlassGroup {
                    ReceiptField(viewModel,state)
                    Box(Modifier.fillMaxWidth().padding(horizontal=12.dp)) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 46.dp).clickable(role = Role.Button) { accountMenu = true },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.AccountBalanceWallet,null,tint=Jz.colors.accent,modifier=Modifier.size(20.dp))
                            Text("  账户",color=Jz.colors.ink)
                            Spacer(Modifier.width(9.dp))
                            Text(
                                state.accounts.firstOrNull { it.id == state.accountId }?.name ?: "自动选择账户",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Jz.colors.ink2,
                                modifier = Modifier.weight(1f), textAlign=TextAlign.End,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = Jz.colors.ink3, modifier = Modifier.size(18.dp))
                        }
                        AccountMenu(
                            expanded = accountMenu,
                            accounts = state.accounts.filter { !it.archived || it.id == state.accountId },
                            selectedId = state.accountId,
                            onDismiss = { accountMenu = false },
                            onChoose = { id -> viewModel.chooseAccount(id); accountMenu = false },
                            allowAutomatic = !state.quickExpense,
                        )
                    }
                    JzDivider(Modifier.padding(start=40.dp))
                    val dateLabel = if (state.date == LocalDate.now()) "今天" else Dates.cnDate(state.date)
                    TextButton(
                        modifier = Modifier.fillMaxWidth().heightIn(min=46.dp),
                        onClick = {
                            DatePickerDialog(
                                context,
                                { _, year, month, day -> viewModel.chooseDate(LocalDate.of(year, month + 1, day)) },
                                state.date.year, state.date.monthValue - 1, state.date.dayOfMonth,
                            ).show()
                        },
                    ) {
                        Icon(Icons.Filled.CalendarToday,null,Modifier.size(19.dp))
                        Text("  日期",color=Jz.colors.ink)
                        Spacer(Modifier.weight(1f))
                        Text("$dateLabel  ›",color=Jz.colors.ink2)
                    }
                }
                JzDivider()
                Spacer(Modifier.height(10.dp))
                NoteField(state.note, viewModel::setNote)
                if (state.tags.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text("标签", style = MaterialTheme.typography.labelSmall, color = Jz.colors.ink3)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(state.tags, key = { it.id }) { tag ->
                            TagChip(tag = tag, selected = tag.id in state.selectedTagIds) {
                                viewModel.toggleTag(tag.id)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }

        if (!imeVisible) Keypad(
            onKey = viewModel::appendKey,
            onBackspace = viewModel::backspace,
            onClear = viewModel::clearAmount,
            onSave = viewModel::save,
            canSave = state.canSave,
            saving = state.saving,
            showSave = false,
            onOperator = {operation=it;calc=true},
        )
    }
}

@Composable
fun TypeSwitch(type: TxnType, onType: (TxnType) -> Unit, transfer: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal=14.dp).background(Jz.colors.track,AtlasTokens.tileShape).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TypeItem("支出", Icons.Outlined.NorthEast, type == TxnType.EXPENSE, Jz.colors.expense, Modifier.weight(1f)) { onType(TxnType.EXPENSE) }
        TypeItem("收入", Icons.Outlined.SouthWest, type == TxnType.INCOME, Jz.colors.income, Modifier.weight(1f)) { onType(TxnType.INCOME) }
        if(transfer!=null) TypeItem("转账",Icons.Filled.SwapHoriz,false,Jz.colors.ink,Modifier.weight(1f),transfer)
    }
}

@Composable
private fun TypeItem(label: String, icon: ImageVector, selected: Boolean, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier.heightIn(min = 38.dp).clip(shape)
            .background(if (selected) Jz.colors.surface else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {

        Text(label, style = MaterialTheme.typography.titleMedium, color = if (selected) Jz.colors.ink else Jz.colors.ink2)
    }
}

@Composable
fun AmountPanel(amountText: String, type: TxnType) {
    val value = amountText.ifBlank { "0.00" }
    Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=6.dp).studioSurface(true).padding(vertical=12.dp),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
        MoneyLabel("¥$value",style=if(value.length>9) MaterialTheme.typography.displaySmall else MaterialTheme.typography.displayLarge)
        Box(Modifier.width(2.dp).height(43.dp).background(Jz.colors.ruler))
    }
}

@Composable
fun CategoryCell(
    category: Category,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .heightIn(min = 64.dp)
            .clip(shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CategoryMark(category.icon, category.type, modifier=if(selected) Modifier.border(2.dp,Jz.colors.ruler,AtlasTokens.pill) else Modifier, size = 48.dp)
        Spacer(Modifier.height(6.dp))
        Text(
            category.name,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) Jz.colors.ink else Jz.colors.ink2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AccountMenu(
    expanded: Boolean,
    accounts: List<Account>,
    selectedId: Long?,
    onDismiss: () -> Unit,
    onChoose: (Long?) -> Unit,
    allowAutomatic: Boolean = true,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, modifier = Modifier.heightIn(max = 320.dp)) {
        if (allowAutomatic) DropdownMenuItem(
            text = { Text("自动选择账户") },
            onClick = { onChoose(null) },
            trailingIcon = { if (selectedId == null) Icon(Icons.Outlined.Check, "已选", tint = Jz.colors.accent) },
        )
        accounts.forEach { account ->
            DropdownMenuItem(
                text = { Text(account.name,Modifier.studioSurface(true).padding(10.dp),color=Jz.colors.ink) },
                onClick = { onChoose(account.id) },
                trailingIcon = { if (selectedId == account.id) Icon(Icons.Outlined.Check, "已选", tint = Jz.colors.accent) },
            )
        }
    }
}

@Composable
private fun NoteField(note: String, onChange: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("备注", style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink3, modifier = Modifier.width(48.dp))
        Box(Modifier.weight(1f)) {
            if (note.isEmpty()) {
                Text("写点什么…（40字以内）", style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink3)
            }
            BasicTextField(
                value = note,
                onValueChange = onChange,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Jz.colors.ink),
                cursorBrush = SolidColor(Jz.colors.accent),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Text("${note.length}/40", style = MaterialTheme.typography.labelSmall, color = Jz.colors.ink3)
    }
}

@Composable
private fun TagChip(tag: Tag, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .border(1.dp, if (selected) Jz.colors.accent else Jz.colors.line)
            .background(if (selected) Jz.colors.accent.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(tag.name, style = MaterialTheme.typography.bodyMedium, color = if (selected) Jz.colors.accent else Jz.colors.ink2)
    }
}

@Composable
fun Keypad(
    onKey: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onSave: () -> Unit,
    canSave: Boolean,
    saving: Boolean,
    showSave: Boolean = true,
    onOperator: ((String)->Unit)?=null,
    large: Boolean = false,
) {
    val keys = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf(".", "0", "⌫"),
    )
    Column(
        Modifier
            .fillMaxWidth()
            .background(Jz.colors.bg)
            .padding(horizontal = Jz.space.page, vertical = 12.dp),
    ) {
        keys.forEachIndexed { line,row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    if (key == "⌫") {
                        KeypadKey(
                            label = key,
                            modifier = Modifier.weight(1f),
                            onClick = onBackspace,
                            onLongClick = onClear,
                            large = large,
                        )
                    } else {
                        KeypadKey(label = key, modifier = Modifier.weight(1f), onClick = { onKey(key) }, large = large)
                    }
                }
                if(onOperator!=null) {
                    val op=listOf("÷","×","−","+")[line]
                    KeypadKey(op,Modifier.weight(.8f),{onOperator(if(op=="−") "-" else op)},large=large)
                }
            }
            Spacer(Modifier.height(7.dp))
        }
        if (showSave) GlassPrimaryButton(
            text = if (saving) "保存中…" else "记入账本",
            onClick = onSave,
            enabled = canSave,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeypadKey(
    label: String,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    large: Boolean = false,
) {
    val shape = RoundedCornerShape(if(Jz.colors==PaperColors) 6.dp else 15.dp)
    val haptic=androidx.compose.ui.platform.LocalHapticFeedback.current
    val effects=LocalJzMotionEnabled.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .heightIn(min = if (large) 55.dp else 50.dp)
            .jzPress(interaction)
            .clip(shape)
            .background(if(label=="⌫") Jz.colors.selection else Jz.colors.surface)
            .border(1.dp,Jz.colors.line,shape)
            .combinedClickable(interactionSource = interaction, indication = ripple(), role = Role.Button,
                onClick = {
                    if(effects) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    onClick()
                }, onLongClick = onLongClick,
                onLongClickLabel = if (onLongClick != null) "清空金额" else null)
            .padding(vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (label == "⌫") {
            Icon(Icons.AutoMirrored.Outlined.Backspace, contentDescription = "删除一位金额", tint = Jz.colors.ink2, modifier = Modifier.size(20.dp))
        } else {
            Text(
                label,
                color = Jz.colors.ink,
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                fontSize = if (large) 25.sp else 22.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun QuickRecord(
    state: RecordUiState,
    viewModel: RecordViewModel,
    onClose: () -> Unit,
    onDetails: () -> Unit,
    simpleMode: Boolean,
    modifier: Modifier,
) {
    var categoryMenu by remember { mutableStateOf(false) }
    var accountMenu by remember { mutableStateOf(false) }
    val category = state.visibleCategories.firstOrNull { it.id == state.categoryId }
    val activeAccounts = state.accounts.filterNot { it.archived }
    val account = activeAccounts.firstOrNull { it.id == state.accountId }
    val headerShape = RoundedCornerShape(14.dp)
    val base = modifier.fillMaxSize().mist().navigationBarsPadding()
    BoxWithConstraints(base, contentAlignment = Alignment.TopCenter) {
        val compact = maxHeight < 680.dp || LocalDensity.current.fontScale > 1.45f
        val scroll = rememberScrollState()
        Column(
            Modifier.widthIn(max = 520.dp).fillMaxWidth().fillMaxSize()
                .then(if (compact) Modifier.verticalScroll(scroll) else Modifier),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Jz.space.page, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(48.dp).clip(headerShape).background(Jz.colors.surface)
                        .border(1.dp, Jz.colors.line, headerShape),
                ) { Icon(Icons.Outlined.Close, "关闭", tint = Jz.colors.ink) }
                Spacer(Modifier.width(10.dp))
                Text(if (state.type == TxnType.EXPENSE) "记支出" else "记收入",
                    style = if (simpleMode) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium,
                    color = Jz.colors.ink,
                    modifier = Modifier.weight(1f).semantics { heading() })
                TextButton(onClick = onDetails, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("详细记账", color = Jz.colors.accent)
                }
            }
            val content = if (compact) Modifier else Modifier.weight(1f).verticalScroll(rememberScrollState())
            Column(content.fillMaxWidth().padding(horizontal = Jz.space.page, vertical = 16.dp)) {
                Text("金额（元）", style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink2)
                val value = state.amountText.ifBlank { "0.00" }
                MoneyLabel(
                    "¥ " + value,
                    Modifier.padding(top = 5.dp),
                    style = if (value.length > 10) MaterialTheme.typography.displaySmall else
                        if (value.length > 7) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displayLarge,
                    color = if (state.amountText.isBlank()) Jz.colors.ink2 else Jz.colors.ink,
                )
                JzDivider(Modifier.padding(top = 15.dp, bottom = 16.dp))
                QuickField(
                    label = "分类",
                    value = category?.name ?: if (state.ready) "未分类" else "加载中…",
                    leading = { CategoryMark(category?.icon, state.type, size = 32.dp) },
                    onClick = { categoryMenu = true },
                    enabled = state.ready && state.visibleCategories.isNotEmpty(),
                ) {
                    DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false },
                        modifier = Modifier.heightIn(max = 320.dp)) {
                        state.visibleCategories.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(item.name) },
                                leadingIcon = { CategoryMark(item.icon, item.type, size = 32.dp) },
                                trailingIcon = { if (category?.id == item.id) Icon(Icons.Outlined.Check, "已选") },
                                onClick = { viewModel.chooseCategory(item.id); categoryMenu = false },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                QuickField(
                    label = "账户",
                    value = account?.name ?: if (state.ready) "没有在用账户" else "加载中…",
                    leading = { Icon(Icons.Outlined.AccountBalanceWallet, null, tint = Jz.colors.ink2, modifier = Modifier.size(21.dp)) },
                    onClick = { accountMenu = true },
                    enabled = state.ready && activeAccounts.isNotEmpty(),
                ) {
                    AccountMenu(accountMenu, activeAccounts, state.accountId, { accountMenu = false },
                        { viewModel.chooseAccount(it); accountMenu = false }, allowAutomatic = false)
                }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (state.date == LocalDate.now()) "今天" else Dates.weekday(state.date),
                        style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink2, modifier = Modifier.weight(1f))
                    Text(Dates.cnDate(state.date), style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink2)
                }
                state.error?.let {
                    Text(it, color = Jz.colors.expense, style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 8.dp))
                }
                if (state.ready && activeAccounts.isEmpty()) {
                    Text("先在「账户与转账」恢复或新建一个账户。", color = Jz.colors.ink2,
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
                }
            }
            Keypad(
                viewModel::appendKey, viewModel::backspace, viewModel::clearAmount, viewModel::save,
                state.canSave && account != null, state.saving, large = simpleMode,
            )
        }
    }
}

@Composable
private fun QuickField(
    label: String,
    value: String,
    leading: @Composable () -> Unit,
    onClick: () -> Unit,
    enabled: Boolean,
    menu: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Box {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(shape)
                .background(Jz.colors.surface)
                .border(1.dp, Jz.colors.line, shape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            leading()
            Text(label, style = MaterialTheme.typography.titleMedium, color = Jz.colors.ink2)
            Text(value, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.End, color = Jz.colors.ink)
            if (enabled) Icon(Icons.Outlined.ExpandMore, null, tint = Jz.colors.ink2)
        }
        menu()
    }
}
