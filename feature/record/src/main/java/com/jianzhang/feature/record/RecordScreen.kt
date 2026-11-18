package com.jianzhang.feature.record

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jianzhang.core.common.Dates
import com.jianzhang.core.common.Money
import com.jianzhang.core.designsystem.GlassPrimaryButton
import com.jianzhang.core.designsystem.Jz
import com.jianzhang.core.designsystem.JzDivider
import com.jianzhang.core.designsystem.categoryGlyph
import com.jianzhang.core.model.Account
import com.jianzhang.core.model.Category
import com.jianzhang.core.model.Tag
import com.jianzhang.core.model.TxnType
import java.time.LocalDate

@Composable
fun RecordScreen(
    onClose: () -> Unit,
    onSaved: (Long) -> Unit,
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
            }
        }
    }

    BackHandler(enabled = showDetails) { showDetails = false }
    if (state.quickExpense && !showDetails) {
        QuickRecord(state, viewModel, onClose, { showDetails = true }, simpleMode, modifier)
        return
    }
    val screenWidth = LocalConfiguration.current.screenWidthDp
    val fontScale = LocalDensity.current.fontScale
    val columns = when {
        fontScale >= 1.6f -> 2
        fontScale > 1.2f || screenWidth < 360 -> 3
        else -> 4
    }
    Column(
        modifier
            .fillMaxSize()
            .background(Jz.colors.bg)
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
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
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            TextButton(onClick = viewModel::save, enabled = state.canSave, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (state.editing) "保存修改" else "保存")
            }
        }
        JzDivider(hard = true)
        TypeSwitch(state.type, viewModel::setType)
        AmountPanel(state.amountText, state.type)
        if (state.error != null) {
            Text(
                state.error.orEmpty(),
                color = Jz.colors.expense,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 3.dp),
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        ) {
            item {
                Text("分类", style = MaterialTheme.typography.labelSmall, color = Jz.colors.ink3)
                Spacer(Modifier.height(9.dp))
            }
            items(state.visibleCategories.chunked(columns)) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { category ->
                        CategoryCell(
                            category = category,
                            selected = category.id == state.categoryId,
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.chooseCategory(category.id) },
                        )
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(8.dp))
            }
            item {
                Spacer(Modifier.height(4.dp))
                JzDivider()
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        Row(
                            Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { accountMenu = true },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, tint = Jz.colors.ink3, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(7.dp))
                            Text(
                                state.accounts.firstOrNull { it.id == state.accountId }?.name ?: "自动选择账户",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Jz.colors.ink2,
                                modifier = Modifier.weight(1f, fill = false),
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
                    Spacer(Modifier.width(8.dp))
                    val dateLabel = if (state.date == LocalDate.now()) "今天" else Dates.cnDate(state.date)
                    TextButton(
                        modifier = Modifier.heightIn(min = 48.dp),
                        onClick = {
                            DatePickerDialog(
                                context,
                                { _, year, month, day -> viewModel.chooseDate(LocalDate.of(year, month + 1, day)) },
                                state.date.year, state.date.monthValue - 1, state.date.dayOfMonth,
                            ).show()
                        },
                    ) { Text(dateLabel, style = MaterialTheme.typography.labelLarge) }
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

        Keypad(
            onKey = viewModel::appendKey,
            onBackspace = viewModel::backspace,
            onClear = viewModel::clearAmount,
            onSave = viewModel::save,
            canSave = state.canSave,
            saving = state.saving,
        )
    }
}

@Composable
private fun TypeSwitch(type: TxnType, onType: (TxnType) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TypeItem("支出", Icons.Outlined.NorthEast, type == TxnType.EXPENSE, Jz.colors.expense, Modifier.weight(1f)) { onType(TxnType.EXPENSE) }
        TypeItem("收入", Icons.Outlined.SouthWest, type == TxnType.INCOME, Jz.colors.income, Modifier.weight(1f)) { onType(TxnType.INCOME) }
    }
}

@Composable
private fun TypeItem(label: String, icon: ImageVector, selected: Boolean, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier.heightIn(min = 48.dp).clip(shape)
            .background(if (selected) color.copy(alpha = 0.1f) else Jz.colors.surface)
            .border(1.dp, if (selected) color else Jz.colors.line, shape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (selected) color else Jz.colors.ink2, modifier = Modifier.size(19.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = if (selected) Jz.colors.ink else Jz.colors.ink2)
    }
}

@Composable
private fun AmountPanel(amountText: String, type: TxnType) {
    val color = if (type == TxnType.EXPENSE) Jz.colors.expense else Jz.colors.income
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Text("金额", style = MaterialTheme.typography.labelSmall, color = Jz.colors.ink3)
        Spacer(Modifier.height(7.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("¥", color = color, fontSize = 23.sp, modifier = Modifier.padding(bottom = 5.dp, end = 5.dp))
            Text(
                if (amountText.isBlank()) "0.00" else amountText,
                color = if (amountText.isBlank()) Jz.colors.ink3 else Jz.colors.ink,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                fontSize = 42.sp,
                letterSpacing = (-1).sp,
            )
            Spacer(Modifier.width(8.dp))
            Box(Modifier.width(2.dp).height(38.dp).background(color).padding(bottom = 3.dp))
        }
        Spacer(Modifier.height(5.dp))
        Text(
            Money.format(Money.parseToCents(amountText) ?: 0, false) + " 元",
            style = MaterialTheme.typography.bodyMedium,
            color = Jz.colors.ink3,
            fontFamily = FontFamily.Monospace,
        )
    }
    JzDivider()
}

@Composable
private fun CategoryCell(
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
            .background(if (selected) Jz.colors.surfaceRaised else Jz.colors.surface)
            .border(1.dp, if (selected) Jz.colors.accent else Jz.colors.line, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            categoryGlyph(category.icon).image,
            contentDescription = null,
            tint = if (selected) Jz.colors.accent else Jz.colors.ink2,
            modifier = Modifier.size(23.dp),
        )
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
                text = { Text(account.name) },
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
private fun Keypad(
    onKey: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onSave: () -> Unit,
    canSave: Boolean,
    saving: Boolean,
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
            .background(Jz.colors.surface.copy(alpha = 0.96f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        keys.forEach { row ->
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
            }
            Spacer(Modifier.height(7.dp))
        }
        GlassPrimaryButton(
            text = if (saving) "保存中…" else "记入",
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
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .heightIn(min = if (large) 53.dp else 48.dp)
            .clip(shape)
            .background(Jz.colors.surfaceRaised)
            .border(1.dp, Jz.colors.line, shape)
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick,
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
                fontFamily = FontFamily.Monospace,
                fontSize = if (large) 24.sp else 20.sp,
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
    val base = modifier.fillMaxSize().background(Jz.colors.bg).navigationBarsPadding()
    BoxWithConstraints(base, contentAlignment = Alignment.TopCenter) {
        val compact = maxHeight < 585.dp || LocalDensity.current.fontScale > 1.45f
        val scroll = rememberScrollState()
        Column(
            Modifier.widthIn(max = 520.dp).fillMaxWidth().fillMaxSize()
                .then(if (compact) Modifier.verticalScroll(scroll) else Modifier),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, "关闭", tint = Jz.colors.ink2) }
                Text(if (state.type == TxnType.EXPENSE) "记支出" else "记收入",
                    style = if (simpleMode) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                    color = Jz.colors.ink,
                    modifier = Modifier.weight(1f).semantics { heading() })
                TextButton(onClick = onDetails, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("详细记账", color = Jz.colors.ink2)
                }
            }
            JzDivider()
            val content = if (compact) Modifier else Modifier.weight(1f).verticalScroll(rememberScrollState())
            Column(content.fillMaxWidth().padding(horizontal = 22.dp, vertical = 16.dp)) {
                Text("金额（元）", style = MaterialTheme.typography.titleMedium, color = Jz.colors.ink2)
                Spacer(Modifier.height(5.dp))
                val value = state.amountText.ifBlank { "0.00" }
                Text(
                    "¥ $value",
                    color = if (state.amountText.isBlank()) Jz.colors.ink2 else Jz.colors.ink,
                    style = if (value.length > 10) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(16.dp))
                QuickField(
                    label = "分类",
                    value = category?.name ?: if (state.ready) "未分类" else "加载中…",
                    icon = categoryGlyph(category?.icon).image,
                    onClick = { categoryMenu = true },
                    enabled = state.ready && state.visibleCategories.isNotEmpty(),
                ) {
                    DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false },
                        modifier = Modifier.heightIn(max = 320.dp)) {
                        state.visibleCategories.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(item.name) },
                                leadingIcon = { Icon(categoryGlyph(item.icon).image, null) },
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
                    icon = Icons.Outlined.AccountBalanceWallet,
                    onClick = { accountMenu = true },
                    enabled = state.ready && activeAccounts.isNotEmpty(),
                ) {
                    AccountMenu(accountMenu, activeAccounts, state.accountId, { accountMenu = false },
                        { viewModel.chooseAccount(it); accountMenu = false }, allowAutomatic = false)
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
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean,
    menu: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Box {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(shape)
                .background(Jz.colors.surface)
                .border(1.dp, Jz.colors.line, shape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Icon(icon, null, tint = Jz.colors.ink2, modifier = Modifier.size(21.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, color = Jz.colors.ink2)
            Text(value, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                color = Jz.colors.ink)
            if (enabled) Icon(Icons.Outlined.ExpandMore, null, tint = Jz.colors.ink2)
        }
        menu()
    }
}
