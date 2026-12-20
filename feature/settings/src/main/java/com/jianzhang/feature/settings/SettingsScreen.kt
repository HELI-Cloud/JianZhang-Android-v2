package com.jianzhang.feature.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.jianzhang.core.designsystem.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jianzhang.core.data.BackupCrypto
import com.jianzhang.core.designsystem.AtlasLazyScreen
import com.jianzhang.core.designsystem.categoryGlyph
import com.jianzhang.core.designsystem.categoryGlyphs
import com.jianzhang.core.designsystem.GlassPrimaryButton
import com.jianzhang.core.designsystem.Jz
import com.jianzhang.core.designsystem.JzDivider
import com.jianzhang.core.designsystem.JzOutlinedButton
import com.jianzhang.core.designsystem.PageHeader
import com.jianzhang.core.designsystem.SectionTitle
import com.jianzhang.core.model.AppTypeface
import com.jianzhang.core.model.Category
import com.jianzhang.core.model.TxnType
import java.time.LocalDate

@Composable
fun SettingsScreen(
    aiOnly:Boolean=false,
    onBack: () -> Unit = {},
    onOpenLock: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onPinQuickWidget: () -> Boolean = { false },
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val pendingImport by viewModel.pendingImport.collectAsStateWithLifecycle()
    val importPasswordError by viewModel.importPasswordError.collectAsStateWithLifecycle()
    val settings = state.settings
    val localTypeface by viewModel.localTypeface.collectAsStateWithLifecycle()
    val importingFont by viewModel.importingFont.collectAsStateWithLifecycle()
    val fontFeedback by viewModel.fontFeedback.collectAsStateWithLifecycle()

    var manualWidgetHint by remember { mutableStateOf(false) }
    var showCategories by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmReplace by remember { mutableStateOf(false) }
    var showEncryptedExport by remember { mutableStateOf(false) }
    var showPlainExportWarning by remember { mutableStateOf(false) }

    val exportEncrypted = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) viewModel.cancelEncryptedExport() else viewModel.completeEncryptedExport(uri)
    }
    val exportPlain = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> uri?.let(viewModel::exportBackup) }
    val exportCsv = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri -> uri?.let(viewModel::exportCsv) }
    val importBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let { viewModel.importBackup(it, replace = false) } }
    val importReplace = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let { viewModel.importBackup(it, replace = true) } }
    val importBill = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(viewModel::importBillStatement) }

    val importFont = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(viewModel::importFont) }

    val stamp = LocalDate.now().toString().replace("-", "")

    var dataPage by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled=dataPage) { dataPage=false }
    AtlasLazyScreen(
        detail = true, onBack = onBack,
        contentPadding = PaddingValues(bottom = 40.dp),
    ) {
        if(aiOnly) item {
            Column(Modifier.padding(horizontal=Jz.space.page)) {
                GlassBack(onBack)
                PageHeader("小简 · API",subtitle = "支持 Chat Completions 格式，发送时才连接服务")
                Column(Modifier.studioSurface().padding(16.dp)) {
                AiSection(
                    endpoint = settings.aiEndpoint,
                    hasKey = settings.aiApiKey.isNotEmpty(),
                    model = settings.aiModel,
                    temperature = settings.aiTemperature,
                    timeout = settings.aiTimeoutSeconds,
                    onSave = viewModel::saveAi,
                    onClearKey = viewModel::clearAiKey,
                )
                }
            }
        } else {
        item {
            Column(Modifier.padding(horizontal = Jz.space.page)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassBack { if(dataPage) dataPage=false else onBack() }
                    PageHeader(if(dataPage) "数据与备份" else "设置", subtitle = "外观、数据与安全", modifier = Modifier.weight(1f))
                }
                JzDivider()
            }
        }
        item {
            Column(Modifier.padding(horizontal = Jz.space.page)) {
                if(dataPage) {
                    StudioSummary("总账 · 数据与备份","本地保存","独立账本单独备份 · 恢复前先核对备份范围")
                    Text("这里仅管理总账与共享项目。独立账本请在财务中心 → 项目 → 独立账本中分别备份。",color=Jz.colors.ink2)
                    GlassGroup { Column(Modifier.padding(horizontal=12.dp)) {
                ActionRow("导出加密备份", "AES-256-GCM · 需要设置口令") {
                    showEncryptedExport = true
                }
                ActionRow("导出明文备份", "不加密，仅用于兼容旧版", danger = true) {
                    showPlainExportWarning = true
                }
                ActionRow("导入并合并", "保留现有数据，按名称合并") {
                    importBackup.launch(arrayOf("application/json", "text/plain", "*/*"))
                }
                ActionRow("导入并替换", "清空当前账本后导入") {
                    confirmReplace = true
                }
                ActionRow("导出 CSV", "可用 Excel 打开，UTF-8 带 BOM") {
                    exportCsv.launch("jianzhang-$stamp.csv")
                }
                ActionRow("导入支付宝 / 微信账单", "直接解析官方 CSV，重复记录自动跳过") {
                    importBill.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                }
                ActionRow("清空总账数据", "不可撤销，会恢复默认分类", danger = true) {
                    confirmReset = true
                }
                    } }
                } else {
                    SectionTitle("外观")
                    ThemeShelf(settings.themeMode,viewModel::setTheme)
                    GlassGroup {
                        GlassDisclosure("主题", Icons.Filled.LightMode, CategoryTone.Violet) {
                Label("动效 · 高级模式启用钱包倾斜反光")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("节能", "标准", "高级").forEachIndexed { index, label ->
                        Choice(label, settings.effects == index) { viewModel.setEffects(index) }
                    }
                }
                Label("跟随系统深浅色")
                Row {
                    Choice("跟随系统", settings.themeMode == "system") { viewModel.setTheme("system") }
                }
                Spacer(Modifier.height(14.dp))
                        }
                        GlassDisclosure("字体", Icons.Filled.TextFields, CategoryTone.Blue) {
                TypefaceSettings(
                    mode = if (localTypeface != null) settings.typeface else AppTypeface.SYSTEM,
                    localAvailable = localTypeface != null,
                    busy = importingFont,
                    feedback = fontFeedback,
                    onSelect = viewModel::setTypeface,
                    onImport = { importFont.launch(arrayOf("*/*")) },
                )
                Spacer(Modifier.height(12.dp))
                        }
                        GlassDisclosure("字号", Icons.Filled.FormatSize, CategoryTone.Blue) {
                Label("字号")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Choice("小", settings.fontScale < 0.95f) { viewModel.setFontScale(0.9f) }
                    Choice("标准", settings.fontScale in 0.95f..1.05f) { viewModel.setFontScale(1f) }
                    Choice("大", settings.fontScale > 1.05f) { viewModel.setFontScale(1.15f) }
                }
                Spacer(Modifier.height(12.dp))
                        }
                        GlassDisclosure("显示选项", Icons.Filled.Tune, CategoryTone.Teal) {
                ToggleRow(
                    "大字简洁模式", "首页只显示余额、本月支出和记账入口", settings.simpleMode, viewModel::setSimpleMode,
                )
                ToggleRow(
                    "减少透明效果", "底部导航使用不透明背景", settings.reduceTransparency, viewModel::setReduceTransparency,
                )
                        }
                    }
                    SectionTitle("记账")
                    GlassGroup {
                        GlassDisclosure("快捷记账",Icons.Filled.Bolt,CategoryTone.Green) {
                ActionRow(
                    "添加桌面记账小组件",
                    if (manualWidgetHint) "在桌面长按空白处，打开「小组件」，搜索简账"
                    else "点小组件，或长按简账图标选「记支出」",
                ) { manualWidgetHint = !onPinQuickWidget() }
                JzDivider()
                        }
                        GlassDisclosure("默认账户与记账偏好",Icons.Filled.AccountBalanceWallet,CategoryTone.Green) {
                Label("默认类型")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Choice("支出", settings.defaultType == TxnType.EXPENSE) { viewModel.setDefaultType(TxnType.EXPENSE) }
                    Choice("收入", settings.defaultType == TxnType.INCOME) { viewModel.setDefaultType(TxnType.INCOME) }
                }
                Spacer(Modifier.height(14.dp))
                DefaultAccountRow(
                    accounts = state.accounts,
                    selectedId = settings.defaultAccountId,
                    onSelect = viewModel::setDefaultAccount,
                )
                if(!settings.lockEnabled) ToggleRow("桌面显示总账数据","开启后桌面可见金额；启用应用锁时自动关闭",settings.showWidgetFigures,viewModel::widgetFigures)
                else Text("已启用应用锁，桌面卡片隐藏金额。",color=Jz.colors.ink2)
                ToggleRow("记住上次分类", "下一次记账自动选中", settings.rememberLastCategory, viewModel::setRememberCategory)
                ToggleRow("金额显示正负号", "支出为负、收入为正", settings.showAmountSign, viewModel::setShowSign)
                        }
                        ActionRow("管理分类","共 ${state.categories.size} 个分类") { showCategories=true }
                    }
                    GlassGroup(Modifier.padding(top=18.dp)) {
                        ActionRow("数据与备份","备份、恢复与账单导入") {dataPage=true}
                        GlassDisclosure("小简 · API",Icons.Filled.AutoAwesome,CategoryTone.Violet) {
                AiSection(
                    endpoint = settings.aiEndpoint,
                    hasKey = settings.aiApiKey.isNotEmpty(),
                    model = settings.aiModel,
                    temperature = settings.aiTemperature,
                    timeout = settings.aiTimeoutSeconds,
                    onSave = viewModel::saveAi,
                    onClearKey = viewModel::clearAiKey,
                )
                        }
                ActionRow("应用锁", if (settings.lockEnabled) "已开启" else "未开启") { onOpenLock() }
                ActionRow("关于简账", "版本、许可与隐私") { onOpenAbout() }
                    }
                }
                Spacer(Modifier.height(20.dp))
                if (busy) {
                    Text("正在处理…", style = MaterialTheme.typography.labelSmall, color = Jz.colors.ink3)
                }
            }
        }
        }
    }

    if (showCategories) {
        CategoryDialog(
            categories = state.categories,
            onDismiss = { showCategories = false },
            onSave = viewModel::saveCategory,
            onDelete = viewModel::deleteCategory,
        )
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("清空总账数据") },
            text = { Text("总账及共享项目的流水、账户、预算、标签和周期规则会被删除，且无法恢复。独立账本不受影响。") },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; viewModel.resetAll() }) {
                    Text("确认清空", color = Jz.colors.expense)
                }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("取消") } },
        )
    }
    if (confirmReplace) {
        AlertDialog(
            onDismissRequest = { confirmReplace = false },
            title = { Text("替换当前账本") },
            text = { Text("导入前会清空现有数据。建议先导出一份备份。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReplace = false
                    importReplace.launch(arrayOf("application/json", "text/plain", "*/*"))
                }) { Text("继续") }
            },
            dismissButton = { TextButton(onClick = { confirmReplace = false }) { Text("取消") } },
        )
    }
    if (showEncryptedExport) {
        var password by remember { mutableStateOf("") }
        var confirmation by remember { mutableStateOf("") }
        var localError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showEncryptedExport = false },
            title = { Text("设置备份口令") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "备份会用 AES-256-GCM 加密。口令不会保存在应用里，遗失后无法解密。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Jz.colors.ink3,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it.take(128); localError = null },
                        label = { Text("口令（至少 8 位）") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = confirmation,
                        onValueChange = { confirmation = it.take(128); localError = null },
                        label = { Text("再次输入口令") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    localError?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = Jz.colors.expense)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val validation = BackupCrypto.validateExportPassword(password)
                    when {
                        validation != null -> localError = validation
                        password != confirmation -> localError = "两次输入的口令不一致"
                        else -> {
                            showEncryptedExport = false
                            viewModel.beginEncryptedExport(password)
                            exportEncrypted.launch("jianzhang-backup-$stamp.jzbak")
                        }
                    }
                }) { Text("选择保存位置") }
            },
            dismissButton = { TextButton(onClick = { showEncryptedExport = false }) { Text("取消") } },
        )
    }
    if (showPlainExportWarning) {
        AlertDialog(
            onDismissRequest = { showPlainExportWarning = false },
            title = { Text("导出明文备份") },
            text = {
                Text(
                    "明文备份不加密，任何拿到文件的人都能读取全部账本内容。仅在需要导入旧版本或自行加密时使用。",
                    color = Jz.colors.expense,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showPlainExportWarning = false
                    exportPlain.launch("jianzhang-backup-$stamp.json")
                }) { Text("仍要导出", color = Jz.colors.expense) }
            },
            dismissButton = { TextButton(onClick = { showPlainExportWarning = false }) { Text("取消") } },
        )
    }
    pendingImport?.let { pending ->
        var password by remember(pending) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = viewModel::cancelImport,
            title = { Text("加密备份") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        if (pending.replace) {
                            "该备份已加密。输入口令后会替换当前账本，现有数据将被清空。"
                        } else {
                            "该备份已加密，请输入导出时设置的口令。"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Jz.colors.ink3,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it.take(128)
                            viewModel.clearImportPasswordError()
                        },
                        label = { Text("备份口令") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    importPasswordError?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = Jz.colors.expense)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.submitImportPassword(password) },
                    enabled = !busy,
                ) { Text(if (busy) "正在导入…" else "解锁并导入") }
            },
            dismissButton = { TextButton(onClick = viewModel::cancelImport) { Text("取消") } },
        )
    }
    message?.let { text ->
        AlertDialog(
            onDismissRequest = viewModel::clearMessage,
            title = { Text("完成") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = viewModel::clearMessage) { Text("好") } },
        )
    }
    error?.let { text ->
        AlertDialog(
            onDismissRequest = viewModel::clearError,
            title = { Text("未完成") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = viewModel::clearError) { Text("知道了") } },
        )
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = Jz.colors.ink3,
        modifier = Modifier.padding(bottom = 7.dp),
    )
}

@Composable
private fun TypefaceSettings(
    mode: AppTypeface,
    localAvailable: Boolean,
    busy: Boolean,
    feedback: String?,
    onSelect: (AppTypeface) -> Unit,
    onImport: () -> Unit,
) {
    Label("字体")
    Column(Modifier.selectableGroup()) {
        AppTypeface.entries.forEach { option ->
            val selected = mode == option
            val enabled = !busy && (option == AppTypeface.SYSTEM || localAvailable)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .selectable(selected = selected, enabled = enabled, role = Role.RadioButton,
                        onClick = { onSelect(option) })
                    .padding(horizontal = 2.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = selected, onClick = null, enabled = enabled)
                Spacer(Modifier.width(10.dp))
                Text(if (option == AppTypeface.SYSTEM) "手机系统字体" else "本地字体",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (enabled) Jz.colors.ink else Jz.colors.ink3,
                    modifier = Modifier.weight(1f))
            }
        }
    }
    OutlinedButton(onClick = onImport, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(when {
            busy -> "正在导入…"
            localAvailable -> "更换本地字体"
            else -> "导入本地字体"
        })
    }
    Spacer(Modifier.height(6.dp))
    Text(
        feedback ?: "选择你有权使用的 TTF 或 OTF 字体（如苹方）。导入后立即启用，仅保存在这台手机。",
        style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink2,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun Choice(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) Jz.colors.onAccent else Jz.colors.ink2,
        modifier = Modifier
            .background(if (selected) Jz.colors.accent else Jz.colors.track,AtlasTokens.chipShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun ToggleRow(title: String, caption: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 52.dp)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Jz.colors.ink)
            Text(caption, style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink3)
        }
        Spacer(Modifier.width(12.dp))
        Switch(colors=SwitchDefaults.colors(checkedTrackColor=Color(0xFF30BF61)),checked = checked, onCheckedChange = null)
    }
    JzDivider()
}

@Composable
private fun ActionRow(
    title: String,
    caption: String,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal=12.dp,vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val mark=when(title) {
            "管理分类" -> Icons.Filled.Layers
            "应用锁" -> Icons.Filled.Lock
            "关于简账" -> Icons.Filled.Info
            "清空总账数据" -> Icons.Filled.Delete
            "导出加密备份" -> Icons.Filled.EnhancedEncryption
            else -> if(title.startsWith("导入")) Icons.Filled.FileDownload else Icons.Filled.Cloud
        }
        GlassSymbol(mark,if(danger || title=="应用锁") Jz.colors.expense else Jz.colors.accent,34.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = if (danger) Jz.colors.expense else Jz.colors.ink,
            )
            Text(caption, style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink3)
        }
        Text("›", color = Jz.colors.ink3, style = MaterialTheme.typography.titleLarge)
    }
    JzDivider()
}

@Composable
private fun DefaultAccountRow(accounts: List<com.jianzhang.core.model.Account>, selectedId: Long?, onSelect: (Long?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val name = accounts.firstOrNull { it.id == selectedId }?.name ?: "首个在用账户"
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text("默认账户", style = MaterialTheme.typography.titleMedium, color = Jz.colors.ink)
            Text("新流水没有指定账户时使用", style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink3)
        }
        Box {
            JzOutlinedButton(name + "  ▾", onClick = { expanded = true })
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(text = { Text("首个在用账户") }, onClick = { onSelect(null); expanded = false })
                accounts.filterNot { it.archived }.forEach { account ->
                    DropdownMenuItem(
                        text = { Text(account.name) },
                        onClick = { onSelect(account.id); expanded = false },
                    )
                }
            }
        }
    }
    JzDivider()
}

@Composable
private fun AiSection(
    endpoint: String,
    hasKey: Boolean,
    model: String,
    temperature: Double,
    timeout: Int,
    onSave: (String, String, String, String, String, () -> Unit) -> Unit,
    onClearKey: () -> Unit,
) {
    var endpointText by remember(endpoint) { mutableStateOf(endpoint) }
    var keyText by remember(hasKey) { mutableStateOf("") }
    var modelText by remember(model) { mutableStateOf(model) }
    var tempText by remember(temperature) { mutableStateOf(temperature.toString()) }
    var timeoutText by remember(timeout) { mutableStateOf(timeout.toString()) }

    Column {
        OutlinedTextField(
            value = endpointText,
            onValueChange = { endpointText = it },
            label = { Text("HTTPS 接口地址") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = modelText,
            onValueChange = { modelText = it },
            label = { Text("模型") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = keyText,
            visualTransformation=androidx.compose.ui.text.input.PasswordVisualTransformation(),
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),
            onValueChange = { keyText = it },
            label = { Text(if (hasKey) "API Key（已保存，留空不修改）" else "API Key") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = tempText,
                onValueChange = { tempText = it },
                label = { Text("温度") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = timeoutText,
                onValueChange = { timeoutText = it },
                label = { Text("超时秒") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(12.dp))
        GlassPrimaryButton(
            "保存 小简配置",
            onClick = { val submitted = keyText
                onSave(endpointText, submitted, modelText, tempText, timeoutText) {
                    if (keyText == submitted) keyText = ""
                } },
        )
        if (hasKey) {
            Spacer(Modifier.height(8.dp))
            JzOutlinedButton("清除 API Key", onClick = onClearKey)
        }
    }
}

@Composable
private fun CategoryDialog(
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (Long?, TxnType, String, String) -> Unit,
    onDelete: (Category) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf("more-horizontal") }
    var type by remember { mutableStateOf(TxnType.EXPENSE) }
    var pendingDelete by remember { mutableStateOf<Category?>(null) }
    var pendingEdit by remember { mutableStateOf<Category?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("分类管理") },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Choice("支出", type == TxnType.EXPENSE) { type = TxnType.EXPENSE }
                    Choice("收入", type == TxnType.INCOME) { type = TxnType.INCOME }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(12) },
                        label = { Text("新分类") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    JzOutlinedButton("添加", onClick = {
                        if (name.isNotBlank()) {
                            onSave(null, type, name, icon)
                            name = ""
                            icon = "more-horizontal"
                        }
                    })
                }
                CategoryIconPicker(icon, onSelect = { icon = it })
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 260.dp)) {
                    items(categories, key = { it.id }) { category ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(categoryGlyph(category.icon).image, null, tint = Jz.colors.ink2, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                category.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = Jz.colors.ink,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                if (category.type == TxnType.EXPENSE) "支出" else "收入",
                                style = MaterialTheme.typography.labelSmall,
                                color = Jz.colors.ink3,
                            )
                            IconButton(onClick = { pendingEdit = category }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "编辑", tint = Jz.colors.ink3)
                            }
                            IconButton(onClick = { pendingDelete = category }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "删除", tint = Jz.colors.ink3)
                            }
                        }
                        JzDivider()
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )

    pendingEdit?.let { category ->
        var editName by remember(category.id) { mutableStateOf(category.name) }
        var editType by remember(category.id) { mutableStateOf(category.type) }
        var editIcon by remember(category.id) { mutableStateOf(category.icon) }
        AlertDialog(
            onDismissRequest = { pendingEdit = null },
            title = { Text("编辑分类") },
            text = {
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Choice("支出", editType == TxnType.EXPENSE) { editType = TxnType.EXPENSE }
                        Choice("收入", editType == TxnType.INCOME) { editType = TxnType.INCOME }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it.take(12) },
                        label = { Text("分类名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    CategoryIconPicker(editIcon, onSelect = { editIcon = it })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (editName.isNotBlank()) {
                        onSave(category.id, editType, editName.trim(), editIcon)
                        pendingEdit = null
                    }
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { pendingEdit = null }) { Text("取消") } },
        )
    }

    pendingDelete?.let { category ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除分类") },
            text = { Text("「${category.name}」下的流水和周期规则将变为未分类，该分类的各月预算将移除。不会删除流水。") },
            confirmButton = {
                TextButton(onClick = { onDelete(category); pendingDelete = null }) {
                    Text("删除", color = Jz.colors.expense)
                }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun CategoryIconPicker(selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val current = categoryGlyph(selected)
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(current.image, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("图标：${current.label}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 320.dp)) {
            categoryGlyphs.forEach { glyph ->
                DropdownMenuItem(
                    text = { Text(glyph.label) },
                    leadingIcon = { Icon(glyph.image, null) },
                    onClick = { onSelect(glyph.key); expanded = false },
                    trailingIcon = { if (glyph.key == selected) Text("已选") },
                )
            }
        }
    }
}
