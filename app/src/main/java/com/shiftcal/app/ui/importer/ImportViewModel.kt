package com.shiftcal.app.ui.importer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shiftcal.app.data.DateCalibration
import com.shiftcal.app.data.DateProvider
import com.shiftcal.app.data.DeepSeekClient
import com.shiftcal.app.data.DeepSeekException
import com.shiftcal.app.data.ImportRecordDao
import com.shiftcal.app.data.ImportRecordEntity
import com.shiftcal.app.data.SettingsStore
import com.shiftcal.app.data.ShiftRepository
import com.shiftcal.app.data.StatusRepository
import com.shiftcal.app.domain.model.DateOrigin
import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.domain.parser.ConflictChoice
import com.shiftcal.app.domain.parser.ImportStatusResolver
import com.shiftcal.app.domain.parser.MonthHint
import com.shiftcal.app.domain.parser.ParseResult
import com.shiftcal.app.domain.parser.ShiftTextParser
import com.shiftcal.app.domain.parser.TargetMonthResolver
import com.shiftcal.app.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

/** 导入步骤。 */
enum class ImportStep { INPUT, PREVIEW }

/** 导入页 UI 状态。 */
data class ImportUiState(
    val step: ImportStep = ImportStep.INPUT,
    val rawText: String = "",
    val compatMode: Boolean = true,
    val calibration: DateCalibration? = null,
    val loadingDate: Boolean = false,
    val textMonth: Int? = null,
    val target: YearMonth = YearMonth.now(),
    val pendingTarget: YearMonth? = null,
    val targetManuallySet: Boolean = false,
    val hint: MonthHint = MonthHint.NONE,
    val result: ParseResult? = null,
    val choices: Map<Int, ConflictChoice> = emptyMap(),
    val pendingRemapConfirm: Boolean = false,
    val pendingOverwriteConfirm: Boolean = false,
    val message: String? = null,
    val importDone: Boolean = false,
    val apiKey: String = "",
    val aiLoading: Boolean = false,
    val statuses: List<ShiftStatus> = emptyList(),
    val newStatuses: List<ShiftStatus> = emptyList(),
    val resultFromAi: Boolean = false,
)

class ImportViewModel(
    private val shiftRepository: ShiftRepository,
    private val importRecordDao: ImportRecordDao,
    private val settingsStore: SettingsStore,
    private val dateProvider: DateProvider,
    private val widgetUpdater: WidgetUpdater,
    private val statusRepository: StatusRepository,
    private val deepSeekClient: DeepSeekClient,
) : ViewModel() {

    private val _state = MutableStateFlow(ImportUiState())
    val state: StateFlow<ImportUiState> = _state.asStateFlow()

    private var today: LocalDate = LocalDate.now()

    private fun baseStatuses(current: ImportUiState): List<ShiftStatus> {
        val pendingIds = current.newStatuses.map { it.id }.toSet()
        return current.statuses.filterNot { it.id in pendingIds }
    }

    private fun resolveLocal(
        result: ParseResult,
        existing: List<ShiftStatus>,
    ): Pair<ParseResult, List<ShiftStatus>> {
        val resolved = ImportStatusResolver.resolve(result, existing)
        return resolved.result to resolved.newStatuses
    }

    init {
        viewModelScope.launch {
            val settings = settingsStore.settings.first()
            val storedKey = settingsStore.currentDeepSeekApiKey()
            val current = _state.value
            _state.value = current.copy(
                compatMode = settings.compatMode,
                // 如果用户在读取完成前已经开始输入，不要覆盖刚输入的内容
                apiKey = current.apiKey.ifBlank { storedKey },
                statuses = statusRepository.getAll(),
            )
            calibrateDate()
        }
    }

    /** 打开导入页时优先联网获取校准日期，失败回退本机。 */
    private fun calibrateDate() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loadingDate = true)
            val calibration = dateProvider.calibrate()
            today = calibration.date
            settingsStore.setDateOrigin(calibration.origin.name)
            _state.value = _state.value.copy(calibration = calibration, loadingDate = false)
        }
    }

    fun retryCalibrate() = calibrateDate()

    fun updateText(text: String) {
        _state.value = _state.value.copy(rawText = text, importDone = false)
    }

    fun updateApiKey(key: String) {
        _state.value = _state.value.copy(apiKey = key)
    }

    /** 只保存 API Key 到本机，不发起网络请求。 */
    fun saveApiKey() {
        val key = _state.value.apiKey.trim()
        if (key.isBlank()) {
            _state.value = _state.value.copy(message = "API Key 不能为空")
            return
        }
        _state.value = _state.value.copy(apiKey = key)
        viewModelScope.launch {
            try {
                settingsStore.setDeepSeekApiKey(key)
                _state.value = _state.value.copy(message = "API Key 已保存到本机")
            } catch (e: Exception) {
                _state.value = _state.value.copy(message = "API Key 保存失败：${e.message ?: "未知错误"}")
            }
        }
    }

    /** 调用 DeepSeek 解析当前文本；解析结果仍进入预览页等待确认。 */
    fun aiParse() {
        val current = _state.value
        if (current.aiLoading) return
        if (current.apiKey.isBlank()) {
            _state.value = current.copy(message = "请先填写 DeepSeek API Key")
            return
        }
        if (current.rawText.isBlank()) {
            _state.value = current.copy(message = "请先粘贴班表文本")
            return
        }
        val probe = ShiftTextParser.parse(current.rawText, current.target, current.compatMode)
        val textMonth = probe.textMonth
        val target = if (current.targetManuallySet && textMonth != null) {
            current.target
        } else if (textMonth != null && probe.textYear != null) {
            // 三行块里带完整年份时，优先按文本自身年份生成目标年月
            YearMonth.of(probe.textYear, textMonth)
        } else {
            TargetMonthResolver.recommend(textMonth, today)
        }
        startAiParse(target, textMonth, manualTarget = false)
    }

    private fun startAiParse(target: YearMonth, hintMonth: Int?, manualTarget: Boolean) {
        val snapshot = _state.value
        val key = snapshot.apiKey.trim()
        viewModelScope.launch {
            _state.value = snapshot.copy(
                aiLoading = true,
                message = null,
                pendingRemapConfirm = false,
                pendingTarget = null,
                pendingOverwriteConfirm = false,
            )
            try {
                settingsStore.setDeepSeekApiKey(key)
                val statuses = statusRepository.getAll()
                val result = deepSeekClient.parse(snapshot.rawText, target, statuses, key)
                if (result.lines.isEmpty()) {
                    throw DeepSeekException("AI 未识别到任何安排，请检查文本内容")
                }
                val ui = _state.value
                // AI 结果只使用现有状态；先把可能残留的待新建状态清掉。
                val base = baseStatuses(ui)
                _state.value = ui.copy(
                    step = ImportStep.PREVIEW,
                    textMonth = result.textMonth ?: hintMonth,
                    target = target,
                    targetManuallySet = manualTarget,
                    hint = TargetMonthResolver.hint(result.textMonth ?: hintMonth, today),
                    result = result,
                    choices = result.defaultChoices(),
                    statuses = base,
                    newStatuses = emptyList(),
                    resultFromAi = true,
                    aiLoading = false,
                    message = null,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    aiLoading = false,
                    message = "AI 解析失败：${e.message?.take(120) ?: "未知错误"}",
                )
            }
        }
    }

    fun setCompatMode(enabled: Boolean) {
        _state.value = _state.value.copy(compatMode = enabled)
        viewModelScope.launch { settingsStore.setCompatMode(enabled) }
    }

    /** 点击「解析」：识别文本月份、推荐目标年月。 */
    fun parse() {
        val current = _state.value
        if (current.rawText.isBlank()) {
            _state.value = current.copy(message = "请先粘贴文本")
            return
        }
        // 先用推荐目标月解析一次以识别文本月份
        val probe = ShiftTextParser.parse(current.rawText, current.target, current.compatMode)
        val textMonth = probe.textMonth

        // 用户已手动指定目标年月时保留，否则用推荐值
        val target = if (current.targetManuallySet && textMonth != null) {
            current.target
        } else {
            TargetMonthResolver.recommend(textMonth, today)
        }

        val result = ShiftTextParser.parse(current.rawText, target, current.compatMode)
        val base = baseStatuses(current)
        val (resolved, newStatuses) = resolveLocal(result, base)
        _state.value = current.copy(
            step = ImportStep.PREVIEW,
            textMonth = textMonth,
            target = target,
            targetManuallySet = false,
            hint = TargetMonthResolver.hint(textMonth, today),
            result = resolved,
            choices = result.defaultChoices(),
            statuses = base + newStatuses,
            newStatuses = newStatuses,
            pendingRemapConfirm = false,
            message = null,
            resultFromAi = false,
        )
    }

    /**
     * 用户修改目标年月：必须重新解析校验。
     * 目标月与文本月不一致时先提示风险，确认后以目标年月月份 + 文本日生成日期。
     */
    fun changeTarget(target: YearMonth) {
        val current = _state.value
        val textMonth = current.textMonth
        if (textMonth != null && textMonth != target.monthValue) {
            // 确认前不改变当前目标月，取消时自然保持原状
            _state.value = current.copy(pendingTarget = target, pendingRemapConfirm = true)
            return
        }
        applyTarget(target)
    }

    fun confirmRemap() {
        val pending = _state.value.pendingTarget ?: return
        _state.value = _state.value.copy(pendingTarget = null, pendingRemapConfirm = false)
        applyTarget(pending)
    }

    fun cancelRemap() {
        _state.value = _state.value.copy(pendingTarget = null, pendingRemapConfirm = false)
    }

    private fun applyTarget(target: YearMonth) {
        val current = _state.value
        if (current.resultFromAi) {
            startAiParse(target, current.textMonth, manualTarget = true)
            return
        }
        val result = ShiftTextParser.parse(current.rawText, target, current.compatMode)
        val base = baseStatuses(current)
        val (resolved, newStatuses) = resolveLocal(result, base)
        _state.value = current.copy(
            target = target,
            pendingTarget = null,
            targetManuallySet = true,
            result = resolved,
            choices = result.defaultChoices(),
            statuses = base + newStatuses,
            newStatuses = newStatuses,
        )
    }

    fun setConflictChoice(lineNo: Int, choice: ConflictChoice) {
        val updated = _state.value.choices.toMutableMap()
        updated[lineNo] = choice
        _state.value = _state.value.copy(choices = updated)
    }

    fun backToInput() {
        _state.value = _state.value.copy(
            step = ImportStep.INPUT,
            result = null,
            statuses = baseStatuses(_state.value),
            newStatuses = emptyList(),
            pendingOverwriteConfirm = false,
            resultFromAi = false,
        )
    }

    /** 点击「确认导入」：同月已有安排默认覆盖，覆盖前弹窗确认。 */
    fun requestImport() {
        val current = _state.value
        val result = current.result ?: return
        if (result.importable(current.choices).isEmpty()) {
            _state.value = current.copy(message = "没有可导入的记录")
            return
        }
        viewModelScope.launch {
            if (shiftRepository.hasAnyInMonth(current.target)) {
                _state.value = _state.value.copy(pendingOverwriteConfirm = true)
            } else {
                performImport()
            }
        }
    }

    fun cancelOverwrite() {
        _state.value = _state.value.copy(pendingOverwriteConfirm = false)
    }

    fun confirmOverwrite() {
        _state.value = _state.value.copy(pendingOverwriteConfirm = false)
        performImport()
    }

    private fun performImport() {
        val current = _state.value
        val result = current.result ?: return
        val target = current.target
        viewModelScope.launch {
            try {
                val shifts = result.importable(current.choices)
                // 先把文本中出现、软件里尚不存在的状态全部建好，再写入班次。
                current.newStatuses.forEach { statusRepository.upsert(it) }
                val count = shiftRepository.replaceMonth(target, shifts)

                // 写入导入历史
                importRecordDao.insert(
                    ImportRecordEntity(
                        importedAt = LocalDateTime.now(),
                        targetYear = target.year,
                        targetMonth = target.monthValue,
                        textMonth = current.textMonth,
                        successCount = result.counts.success,
                        warningCount = result.counts.warning,
                        errorCount = result.counts.error,
                        conflictCount = result.counts.conflict,
                        dateOrigin = (current.calibration?.origin ?: DateOrigin.DEVICE).name,
                        compat = current.compatMode,
                        rawText = current.rawText,
                    )
                )

                widgetUpdater.refresh()
                _state.value = _state.value.copy(
                    importDone = true,
                    message = "已导入 ${target.year} 年 ${target.monthValue} 月安排，共 $count 条",
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(message = "导入失败：${e.message?.take(80)}")
            }
        }
    }

    /** 从历史记录再次导入：填入原文并回到解析步骤，需重新预览确认。 */
    fun loadFromRecord(record: ImportRecordEntity) {
        _state.value = _state.value.copy(
            step = ImportStep.INPUT,
            rawText = record.rawText,
            result = null,
            textMonth = null,
            targetManuallySet = false,
            pendingRemapConfirm = false,
            pendingTarget = null,
            pendingOverwriteConfirm = false,
            importDone = false,
            resultFromAi = false,
            message = "已载入历史原文，请重新解析并确认",
        )
    }

    fun dismissMessage() {
        _state.value = _state.value.copy(message = null)
    }

    class Factory(
        private val shiftRepository: ShiftRepository,
        private val importRecordDao: ImportRecordDao,
        private val settingsStore: SettingsStore,
        private val dateProvider: DateProvider,
        private val widgetUpdater: WidgetUpdater,
        private val statusRepository: StatusRepository,
        private val deepSeekClient: DeepSeekClient,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ImportViewModel(
                shiftRepository,
                importRecordDao,
                settingsStore,
                dateProvider,
                widgetUpdater,
                statusRepository,
                deepSeekClient,
            ) as T
    }
}
