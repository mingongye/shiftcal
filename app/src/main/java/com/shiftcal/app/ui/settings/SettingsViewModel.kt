package com.shiftcal.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shiftcal.app.data.AppSettings
import com.shiftcal.app.data.BackupManager
import com.shiftcal.app.data.BackupValidation
import com.shiftcal.app.data.HolidayRepository
import com.shiftcal.app.data.IcsManager
import com.shiftcal.app.data.MergeShiftPolicy
import com.shiftcal.app.data.RestoreResult
import com.shiftcal.app.data.SettingsStore
import com.shiftcal.app.data.ThemeMode
import com.shiftcal.app.data.ThemeStyle
import com.shiftcal.app.data.AccentColor
import com.shiftcal.app.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import android.net.Uri

/** 设置页 UI 状态。 */
data class SettingsUiState(
    val pendingFile: com.shiftcal.app.data.BackupFile? = null,
    val mergePreview: com.shiftcal.app.data.MergePreview? = null,
    val message: String? = null,
    val busy: Boolean = false,
    val holidayUpdating: Boolean = false,
    val holidayUpdatedAt: Long = 0L,
)

class SettingsViewModel(
    private val settingsStore: SettingsStore,
    private val backupManager: BackupManager,
    private val widgetUpdater: WidgetUpdater,
    private val holidayRepository: HolidayRepository,
    private val icsManager: IcsManager,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _state = MutableStateFlow(
        SettingsUiState(holidayUpdatedAt = holidayRepository.lastUpdatedAt)
    )
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    fun setCompatMode(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setCompatMode(enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsStore.setThemeMode(mode)
            widgetUpdater.refresh()
        }
    }

    fun setThemeStyle(style: ThemeStyle) {
        viewModelScope.launch {
            settingsStore.setThemeStyle(style)
            widgetUpdater.refresh()
        }
    }

    fun setAccentColor(accent: AccentColor) {
        viewModelScope.launch {
            settingsStore.setAccentColor(accent)
            widgetUpdater.refresh()
        }
    }

    fun setCustomAccentColor(color: Long) {
        viewModelScope.launch {
            settingsStore.setCustomAccent(color)
            widgetUpdater.refresh()
        }
    }

    fun setFontScale(scale: Float) {
        viewModelScope.launch { settingsStore.setFontScale(scale) }
    }

    fun setSpacing(scale: Float) {
        viewModelScope.launch { settingsStore.setSpacing(scale) }
    }

    fun setCorner(scale: Float) {
        viewModelScope.launch { settingsStore.setCorner(scale) }
    }

    fun resetAppearance() {
        viewModelScope.launch {
            settingsStore.resetAppearance()
            widgetUpdater.refresh()
            _state.value = _state.value.copy(message = "外观已恢复默认")
        }
    }

    fun setShowLunar(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setShowLunar(enabled) }
    }

    fun setWeekCompact(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setWeekCompact(enabled) }
    }

    fun setCleanHeader(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setCleanHeader(enabled) }
    }

    fun refreshHolidays() {
        if (_state.value.holidayUpdating) return
        viewModelScope.launch {
            _state.value = _state.value.copy(holidayUpdating = true, message = null)
            val ok = runCatching { holidayRepository.refresh() }.getOrDefault(false)
            _state.value = _state.value.copy(
                holidayUpdating = false,
                holidayUpdatedAt = holidayRepository.lastUpdatedAt,
                message = if (ok) "节假日与调休数据已更新" else "更新失败，继续使用缓存或内置数据",
            )
        }
    }

    fun setBackupIncludeApiKey(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setBackupIncludeApiKey(enabled) }
    }

    /** 导出备份到用户选择的位置。 */
    fun export(uri: Uri) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true)
            val ok = backupManager.exportTo(uri)
            _state.value = _state.value.copy(
                busy = false,
                message = if (ok) "备份已导出" else "导出失败",
            )
        }
    }

    fun exportIcs(uri: Uri) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true)
            val ok = icsManager.exportTo(uri)
            _state.value = _state.value.copy(
                busy = false,
                message = if (ok) "ICS 已导出" else "ICS 导出失败",
            )
        }
    }

    fun importIcs(uri: Uri) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true)
            val result = icsManager.importFrom(uri)
            _state.value = _state.value.copy(
                busy = false,
                message = when {
                    result == null -> "ICS 导入失败"
                    result.shifts.isEmpty() -> "没有可导入的日程（跳过 ${result.skipped} 条）"
                    else -> "已导入 ${result.shifts.size} 条日程" +
                        if (result.skipped > 0) "，跳过 ${result.skipped} 条" else ""
                },
            )
        }
    }

    /** 选择备份文件后校验版本与结构。 */
    fun validateBackup(uri: Uri) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true)
            try {
                when (val result = backupManager.readAndValidate(uri)) {
                    is BackupValidation.Failed -> {
                        _state.value = _state.value.copy(busy = false, message = result.message)
                    }
                    is BackupValidation.Ok -> {
                        val preview = backupManager.previewMerge(result.file)
                        _state.value = _state.value.copy(
                            busy = false,
                            pendingFile = result.file,
                            mergePreview = preview,
                        )
                    }
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    busy = false,
                    message = "读取备份失败：${e.message?.take(80)}",
                )
            }
        }
    }

    fun dismissRestoreDialog() {
        _state.value = _state.value.copy(pendingFile = null, mergePreview = null)
    }

    fun restoreOverwrite() {
        val file = _state.value.pendingFile ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, pendingFile = null, mergePreview = null)
            try {
                val r: RestoreResult = backupManager.restoreOverwrite(file)
                widgetUpdater.refresh()
                _state.value = _state.value.copy(
                    busy = false,
                    message = "已覆盖恢复：记录 ${r.shiftsWritten} 条、导入历史 ${r.recordsWritten} 条",
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(busy = false, message = "恢复失败：${e.message?.take(80)}")
            }
        }
    }

    fun restoreMerge(policy: MergeShiftPolicy) {
        val file = _state.value.pendingFile ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, pendingFile = null, mergePreview = null)
            try {
                val r = backupManager.restoreMerge(file, policy)
                widgetUpdater.refresh()
                _state.value = _state.value.copy(
                    busy = false,
                    message = "已合并恢复：写入记录 ${r.shiftsWritten} 条（冲突 ${r.shiftConflicts} 条）、" +
                        "新增导入历史 ${r.recordsWritten} 条",
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(busy = false, message = "恢复失败：${e.message?.take(80)}")
            }
        }
    }

    fun dismissMessage() {
        _state.value = _state.value.copy(message = null)
    }

    class Factory(
        private val settingsStore: SettingsStore,
        private val backupManager: BackupManager,
        private val widgetUpdater: WidgetUpdater,
        private val holidayRepository: HolidayRepository,
        private val icsManager: IcsManager,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(settingsStore, backupManager, widgetUpdater, holidayRepository, icsManager) as T
    }
}
