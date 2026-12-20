package com.jianzhang.feature.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jianzhang.core.data.BackupPasswordRequiredException
import com.jianzhang.core.data.BillStatementParser
import com.jianzhang.core.data.LedgerRepository
import com.jianzhang.core.data.SettingsStore
import com.jianzhang.core.data.LocalTypefaceStore
import com.jianzhang.core.model.AppTypeface
import com.jianzhang.core.model.Account
import com.jianzhang.core.model.AppSettings
import com.jianzhang.core.model.Category
import com.jianzhang.core.model.TxnType
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val loading: Boolean = true,
)

data class PendingEncryptedImport(
    val raw: String,
    val replace: Boolean,
)

private const val MAX_BACKUP_BYTES = 128 * 1024 * 1024
private const val MAX_STATEMENT_BYTES = 64 * 1024 * 1024

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: LedgerRepository,
    private val settingsStore: SettingsStore,
    private val localFonts: LocalTypefaceStore,
) : ViewModel() {
    val message = MutableStateFlow<String?>(null)
    val error = MutableStateFlow<String?>(null)
    val busy = MutableStateFlow(false)
    val pendingImport = MutableStateFlow<PendingEncryptedImport?>(null)
    val importPasswordError = MutableStateFlow<String?>(null)
    private var pendingExportPassword: String? = null

    val state = combine(
        settingsStore.settings,
        repository.accounts,
        repository.categories,
    ) { settings, accounts, categories ->
        SettingsUiState(settings, accounts, categories, false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    val localTypeface = localFonts.typeface
    val importingFont = MutableStateFlow(false)
    val fontFeedback = MutableStateFlow<String?>(null)

    fun setTypeface(typeface: AppTypeface) {
        if (importingFont.value || (typeface == AppTypeface.LOCAL && localTypeface.value == null)) return
        viewModelScope.launch {
            try {
                settingsStore.setTypeface(typeface)
                fontFeedback.value = null
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                fontFeedback.value = "无法保存字体设置，请重试。"
            }
        }
    }

    fun importFont(uri: Uri) {
        if (importingFont.value) return
        importingFont.value = true
        fontFeedback.value = null
        viewModelScope.launch {
            val imported = try {
                localFonts.importFont(uri)
                true
            } catch (e: CancellationException) {
                importingFont.value = false
                throw e
            } catch (e: IllegalArgumentException) {
                fontFeedback.value = e.message ?: "所选字体无效，现有字体未更改。"
                false
            } catch (_: Exception) {
                fontFeedback.value = "无法导入字体，现有字体未更改。请检查文件是否可读和手机存储空间。"
                false
            }
            try {
                if (imported) {
                    settingsStore.setTypeface(AppTypeface.LOCAL)
                    fontFeedback.value = "已导入并启用本地字体。"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                fontFeedback.value = "字体已导入，但未能自动启用。请手动选择「本地字体」。"
            } finally {
                importingFont.value = false
            }
        }
    }

    fun setTheme(mode: String) = run { viewModelScope.launch { settingsStore.setTheme(mode) } }
    fun setEffects(value: Int) = run { viewModelScope.launch { settingsStore.setEffects(value) } }
    fun setReduceTransparency(enabled: Boolean) = run { viewModelScope.launch { settingsStore.setReduceTransparency(enabled) } }
    fun setSimpleMode(enabled: Boolean) = run { viewModelScope.launch { settingsStore.setSimpleMode(enabled) } }
    fun setFontScale(scale: Float) = run { viewModelScope.launch { settingsStore.setFontScale(scale) } }
    fun setDefaultType(type: TxnType) = run { viewModelScope.launch { settingsStore.setDefaultType(type) } }
    fun setDefaultAccount(id: Long?) = run { viewModelScope.launch { settingsStore.setDefaultAccount(id) } }
    fun setRememberCategory(value: Boolean) = run { viewModelScope.launch { settingsStore.setRememberCategory(value) } }
    fun widgetFigures(on:Boolean){viewModelScope.launch {settingsStore.showWidgetFigures(on)}}
    fun setShowSign(value: Boolean) = run { viewModelScope.launch { settingsStore.setShowSign(value) } }

    fun saveCategory(id: Long?, type: TxnType, name: String, icon: String) {
        if (name.isBlank()) {
            error.value = "分类名称不能为空"
            return
        }
        viewModelScope.launch {
            runCatching { repository.saveCategory(id, type, name.trim(), icon) }
                .onFailure { error.value = it.message ?: "分类保存失败" }
        }
    }

    fun deleteCategory(category: Category) {
        viewModelScope.launch {
            runCatching { repository.deleteCategory(category.id) }
                .onSuccess { message.value = "分类已删除，相关流水变为未分类" }
                .onFailure { error.value = it.message ?: "分类删除失败" }
        }
    }

    fun saveAi(endpoint: String, apiKey: String, model: String, temperature: String, timeout: String, saved: () -> Unit) {
        val parsedTemperature = temperature.toDoubleOrNull()
        val temp = if (parsedTemperature != null && parsedTemperature.isFinite()) {
            parsedTemperature.coerceIn(0.0, 1.5)
        } else {
            0.35
        }
        val seconds = timeout.toIntOrNull()?.coerceIn(5, 120) ?: 90
        if (endpoint.isBlank() || model.isBlank()) {
            error.value = "接口地址与模型名称不能为空"
            return
        }
        try {
            com.jianzhang.core.common.ChatEndpoint.normalize(endpoint)
        } catch (e: IllegalArgumentException) {
            error.value = e.message
            return
        }
        viewModelScope.launch {
            runCatching { settingsStore.setAi(endpoint, apiKey, model, temp, seconds) }
                .onSuccess { saved(); message.value = "小简配置已保存" }
                .onFailure { error.value = it.message ?: "小简配置保存失败" }
        }
    }

    fun clearAiKey() {
        viewModelScope.launch {
            runCatching { settingsStore.clearAiKey() }
                .onSuccess { message.value = "API Key 已清除" }
                .onFailure { error.value = it.message ?: "清除失败" }
        }
    }

    fun resetAll() {
        viewModelScope.launch {
            busy.value = true
            runCatching { repository.resetAllData() }
                .onSuccess { message.value = "账本已清空" }
                .onFailure { error.value = it.message ?: "清空失败" }
            busy.value = false
        }
    }

    fun beginEncryptedExport(password: String) {
        pendingExportPassword = password
    }

    fun cancelEncryptedExport() {
        pendingExportPassword = null
    }

    fun completeEncryptedExport(uri: Uri) {
        val password = pendingExportPassword
        pendingExportPassword = null
        if (password == null) {
            error.value = "导出已取消，请重新操作"
            return
        }
        write(
            uri = uri,
            successMessage = "加密备份已导出",
            afterSuccess = { settingsStore.markBackupCompleted() },
        ) {
            repository.buildEncryptedBackup(password)
        }
    }

    fun exportBackup(uri: Uri) = write(
        uri = uri,
        successMessage = "明文备份已导出（未加密）",
        afterSuccess = { settingsStore.markBackupCompleted() },
    ) { repository.buildBackupJson() }

    fun exportCsv(uri: Uri) = write(uri, "CSV 已导出") { repository.buildCsv() }

    fun importBillStatement(uri: Uri) {
        viewModelScope.launch {
            busy.value = true
            runCatching {
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val out = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(64 * 1024)
                        var total = 0
                        while (true) {
                            val read = stream.read(buffer)
                            if (read < 0) break
                            total += read
                            if (total > MAX_STATEMENT_BYTES) error("账单文件过大")
                            out.write(buffer, 0, read)
                        }
                        out.toByteArray()
                    } ?: error("无法读取所选文件")
                }
                val rows = BillStatementParser.parse(BillStatementParser.decode(bytes))
                if (rows.isEmpty()) error("未识别到支付宝或微信账单明细，请导出官方 CSV 后重试")
                val result = withContext(Dispatchers.IO) { repository.importStatements(rows) }
                "已导入 ${result.imported} 笔账单" +
                    if (result.skipped > 0) "，跳过 ${result.skipped} 笔重复记录" else ""
            }.onSuccess { message.value = it }
                .onFailure { error.value = it.message ?: "账单导入失败，现有数据未被修改" }
            busy.value = false
        }
    }

    private fun write(
        uri: Uri,
        successMessage: String,
        afterSuccess: suspend () -> Unit = {},
        build: suspend () -> String,
    ) {
        viewModelScope.launch {
            busy.value = true
            runCatching {
                val content = withContext(Dispatchers.IO) {
                    build()
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(content.toByteArray(Charsets.UTF_8))
                    } ?: error("无法写入所选文件")
                }
            }.onSuccess {
                runCatching { afterSuccess() }
                message.value = successMessage
            }.onFailure {
                error.value = it.message ?: "导出失败"
            }
            busy.value = false
        }
    }

    fun importBackup(uri: Uri, replace: Boolean) {
        pendingImport.value = null
        importPasswordError.value = null
        viewModelScope.launch {
            busy.value = true
            val raw = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val out = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(64 * 1024)
                        var total = 0
                        while (true) {
                            val read = stream.read(buffer)
                            if (read < 0) break
                            total += read
                            if (total > MAX_BACKUP_BYTES) error("备份文件过大")
                            out.write(buffer, 0, read)
                        }
                        out.toByteArray().toString(Charsets.UTF_8)
                    } ?: error("无法读取所选文件")
                }
            }.getOrElse {
                error.value = it.message ?: "无法读取所选文件"
                busy.value = false
                return@launch
            }
            busy.value = false
            processImport(raw, replace, password = null)
        }
    }

    fun submitImportPassword(password: String) {
        val pending = pendingImport.value ?: return
        if (password.isBlank()) {
            importPasswordError.value = "请输入备份口令"
            return
        }
        processImport(pending.raw, pending.replace, password)
    }

    fun cancelImport() {
        pendingImport.value = null
        importPasswordError.value = null
    }

    fun clearImportPasswordError() {
        importPasswordError.value = null
    }

    private fun processImport(raw: String, replace: Boolean, password: String?) {
        viewModelScope.launch {
            busy.value = true
            runCatching {
                withContext(Dispatchers.IO) { repository.importBackup(raw, replace, password) }
            }.onSuccess { result ->
                pendingImport.value = null
                importPasswordError.value = null
                message.value = buildString {
                    append("已导入 ${result.transactions} 笔流水、${result.categories} 个分类")
                    if (result.skipped > 0) append("，跳过 ${result.skipped} 条重复")
                }
            }.onFailure { failure ->
                if (failure is BackupPasswordRequiredException) {
                    pendingImport.value = PendingEncryptedImport(raw, replace)
                    importPasswordError.value = null
                } else if (password != null && pendingImport.value != null) {
                    importPasswordError.value = failure.message ?: "导入失败，请重试"
                } else {
                    error.value = failure.message ?: "导入失败，现有数据未被修改"
                }
            }
            busy.value = false
        }
    }

    fun clearMessage() { message.value = null }
    fun clearError() { error.value = null }
}




