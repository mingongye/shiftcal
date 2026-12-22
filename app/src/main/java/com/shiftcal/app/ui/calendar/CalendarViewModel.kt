package com.shiftcal.app.ui.calendar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.shiftcal.app.data.AppSettings
import com.shiftcal.app.data.CalendarViewMode
import com.shiftcal.app.data.CopyMode
import com.shiftcal.app.data.CopyMonthResult
import com.shiftcal.app.data.CycleTemplate
import com.shiftcal.app.data.DayNoteEntity
import com.shiftcal.app.data.HolidayRepository
import com.shiftcal.app.data.DayNoteRepository
import com.shiftcal.app.data.SpecialDateEntity
import com.shiftcal.app.data.SpecialDateRepository
import com.shiftcal.app.data.SettingsStore
import com.shiftcal.app.data.ShiftRepository
import com.shiftcal.app.data.StatusRepository
import com.shiftcal.app.domain.calendar.CalendarRange
import com.shiftcal.app.domain.calendar.CalendarSelection
import com.shiftcal.app.domain.calendar.CycleGenerator
import com.shiftcal.app.domain.calendar.ScheduleInsights
import com.shiftcal.app.domain.calendar.ScheduleInsightCalculator
import com.shiftcal.app.domain.model.Shift
import com.shiftcal.app.domain.model.ShiftSource
import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.temporal.ChronoUnit
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** 月历页 UI 状态。 */
data class CalendarUiState(
    val yearMonth: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    /** 日期 → 该日全部状态（同一天可有多条）。 */
    val shifts: Map<LocalDate, List<Shift>> = emptyMap(),
    /** 日期 → 当天备注，用于月/周/列表显示备注提示。 */
    val notes: Map<LocalDate, String> = emptyMap(),
    val settings: AppSettings = AppSettings(),
    /** 设置是否已从 DataStore 读取完成；避免首帧默认值误触发引导弹窗。 */
    val settingsLoaded: Boolean = false,
    val message: String? = null,
    val messageId: Long = 0L,
    val pendingCopyChoice: Boolean = false,
    val copyTarget: YearMonth? = null,
    val viewMode: CalendarViewMode = CalendarViewMode.MONTH,
    /** 全部状态（含自定义），按 sortOrder 排序。 */
    val statuses: List<ShiftStatus> = emptyList(),
    /** 状态 id → 状态；随 statuses 一起计算并存入状态，避免每次取用时重建。 */
    val statusById: Map<String, ShiftStatus> = emptyMap(),
    /** 批量编辑模式下选中的日期。 */
    val selectedDates: Set<LocalDate> = emptySet(),
    val undoAvailable: Boolean = false,
    val cycleTemplate: CycleTemplate = CycleTemplate(),
    /** 节假日缓存版本；联网刷新后递增，触发日期标签重新计算。 */
    val holidayRevision: Int = 0,
) {

    fun statusOf(shift: Shift?): ShiftStatus? =
        shift?.let { statusById[it.statusId] ?: ShiftStatus.fallback(it.statusId) }
}

class CalendarViewModel(
    private val shiftRepository: ShiftRepository,
    private val settingsStore: SettingsStore,
    private val widgetUpdater: WidgetUpdater,
    private val statusRepository: StatusRepository,
    private val holidayRepository: HolidayRepository,
    private val specialDateRepository: SpecialDateRepository,
    private val noteRepository: DayNoteRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val yearMonth = MutableStateFlow(
        savedStateHandle.get<String>(KEY_YEAR_MONTH)
            ?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
            ?: YearMonth.now()
    )
    private val selectedDate = MutableStateFlow(
        savedStateHandle.get<String>(KEY_SELECTED_DATE)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: LocalDate.now()
    )

    private fun setYearMonth(ym: YearMonth) {
        yearMonth.value = ym
        savedStateHandle[KEY_YEAR_MONTH] = ym.toString()
    }

    private fun setSelectedDate(date: LocalDate) {
        selectedDate.value = date
        savedStateHandle[KEY_SELECTED_DATE] = date.toString()
    }
    private val message = MutableStateFlow<String?>(null)
    private val messageId = MutableStateFlow(0L)
    private val pendingCopyChoice = MutableStateFlow(false)
    private val selectedDates = MutableStateFlow<Set<LocalDate>>(emptySet())
    private val undoSnapshot = MutableStateFlow<Map<LocalDate, List<Shift>>?>(null)
    private val cycleTemplate = MutableStateFlow(CycleTemplate())

    init {
        viewModelScope.launch {
            cycleTemplate.value = settingsStore.currentCycleTemplate()
        }
    }

    /**
     * 视图模式：内存态优先，设置里的值作为初始值。
     * 手势切换频繁，放内存避免每次都写 DataStore。
     */
    private val viewModeOverride = MutableStateFlow<CalendarViewMode?>(null)

    /** 倒数日 / 纪念日列表，供首页与独立页面共同使用。 */
    val specialDates: StateFlow<List<SpecialDateEntity>> = specialDateRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** 下一次状态变化与节日倒数。 */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val insights: StateFlow<ScheduleInsights> = combine(
        shiftRepository.observeRange(LocalDate.now(), LocalDate.now().plusDays(400)),
        statusRepository.observeAll(),
        holidayRepository.revision,
    ) { futureShifts, statuses, _ ->
        ScheduleInsightCalculator.build(
            shifts = futureShifts.groupBy { it.date },
            statuses = statuses,
            today = LocalDate.now(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScheduleInsights())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val state: StateFlow<CalendarUiState> = combine(
        combine(yearMonth, selectedDate, message, pendingCopyChoice, viewModeOverride) {
                ym, selected, msg, pending, modeOverride ->
            Quint(ym, selected, msg, pending, modeOverride)
        },
        // 预加载当前页和左右相邻页：月视图 3 个月、周视图 3 周。
        // 跟手滑入的相邻页必须一开始就有数据，否则会先显示默认字体颜色。
        combine(yearMonth, selectedDate) { ym, selected ->
            CalendarRange.preloadRange(ym, selected)
        }.distinctUntilChanged { old, new ->
            old.start == new.start && old.endInclusive == new.endInclusive
        }.flatMapLatest { range ->
            combine(
                shiftRepository.observeRange(range.start, range.endInclusive),
                noteRepository.observeRange(range.start, range.endInclusive),
            ) { shifts, notes -> DayWindow(range, shifts, notes) }
        },
        settingsStore.settings,
        statusRepository.observeAll(),
        combine(
            selectedDates,
            undoSnapshot,
            messageId,
            cycleTemplate,
            holidayRepository.revision,
        ) { dates, undo, id, template, holidayRevision ->
            SelectionState(dates, undo != null, id, template, holidayRevision)
        },
    ) { base, dayData, settings, statuses, selection ->
        // combine 收到新的年月/选中日时，排班与备注的查询还停留在旧范围。
        // 旧数据完整覆盖新范围之前不发出中间态，等范围对应的数据到位再整体发出，
        // 避免提交翻页的瞬间先画一帧默认颜色。
        val needed = CalendarRange.preloadRange(base.yearMonth, base.selectedDate)
        if (dayData.range.start > needed.start || dayData.range.endInclusive < needed.endInclusive) {
            return@combine null
        }
        CalendarUiState(
            yearMonth = base.yearMonth,
            selectedDate = base.selectedDate,
            shifts = dayData.shifts.groupBy { it.date },
            notes = dayData.notes.associate { it.date to it.note },
            settings = settings,
            settingsLoaded = true,
            message = base.message,
            messageId = selection.messageId,
            pendingCopyChoice = base.pendingCopy,
            copyTarget = base.yearMonth,
            viewMode = base.modeOverride ?: settings.calendarViewMode,
            statuses = statuses,
            statusById = statuses.associateBy { it.id },
            selectedDates = selection.dates,
            undoAvailable = selection.undoAvailable,
            cycleTemplate = selection.template,
            holidayRevision = selection.holidayRevision,
        )
    }.filterNotNull().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarUiState())

    /** 某一日期范围内一次性查到的排班与备注；range 用来判断数据是否覆盖当前页面所需范围。 */
    private data class DayWindow(
        val range: ClosedRange<LocalDate>,
        val shifts: List<Shift>,
        val notes: List<DayNoteEntity>,
    )

    private data class Quint(
        val yearMonth: YearMonth,
        val selectedDate: LocalDate,
        val message: String?,
        val pendingCopy: Boolean,
        val modeOverride: CalendarViewMode?,
    )

    private data class SelectionState(
        val dates: Set<LocalDate>,
        val undoAvailable: Boolean,
        val messageId: Long,
        val template: CycleTemplate,
        val holidayRevision: Int,
    )

    private fun showMessage(text: String) {
        message.value = text
        messageId.value += 1
    }

    /** 月视图：上一月 / 下一月。 */
    fun prevMonth() { setYearMonth(yearMonth.value.minusMonths(1)) }
    fun nextMonth() { setYearMonth(yearMonth.value.plusMonths(1)) }

    /** 周视图：上一周 / 下一周（同时同步所属月份）。 */
    fun prevWeek() { moveWeek(-1) }
    fun nextWeek() { moveWeek(1) }

    private fun moveWeek(weeks: Long) {
        val target = selectedDate.value.plusWeeks(weeks)
        setSelectedDate(target)
        setYearMonth(YearMonth.from(target))
    }

    fun goToMonth(ym: YearMonth) {
        setYearMonth(ym)
        // 选中日不在目标月时，落到该月 1 日，避免周视图停留在别月
        if (YearMonth.from(selectedDate.value) != ym) {
            setSelectedDate(ym.atDay(1))
        }
    }

    fun goToToday() {
        setYearMonth(YearMonth.now())
        setSelectedDate(LocalDate.now())
    }

    fun selectDate(date: LocalDate) {
        setSelectedDate(date)
        setYearMonth(YearMonth.from(date))
    }

    /** 切换月 / 周视图，并持久化到设置。 */
    fun setViewMode(mode: CalendarViewMode) {
        viewModeOverride.value = mode
        viewModelScope.launch { settingsStore.setCalendarViewMode(mode) }
    }

    fun completeOnboarding() {
        viewModelScope.launch { settingsStore.setOnboardingSeen(true) }
    }

    /** 观察某一天的备注。 */
    fun observeNote(date: LocalDate): kotlinx.coroutines.flow.Flow<String> =
        noteRepository.observeByDate(date).map { it?.note.orEmpty() }

    /** 保存某一天的备注；空白内容会删除备注。 */
    fun saveNote(date: LocalDate, text: String) {
        viewModelScope.launch {
            noteRepository.save(date, text)
            showMessage(if (text.isBlank()) "已清除备注" else "备注已保存")
        }
    }

    fun saveSpecialDate(item: SpecialDateEntity) {
        if (item.title.isBlank()) {
            showMessage("请填写标题")
            return
        }
        viewModelScope.launch {
            specialDateRepository.save(item)
            showMessage("已保存「${item.title.trim()}」")
        }
    }

    fun deleteSpecialDate(item: SpecialDateEntity) {
        viewModelScope.launch {
            specialDateRepository.delete(item)
            showMessage("已删除「${item.title}」")
        }
    }

    fun dismissMessage() { message.value = null }

    fun dismissMessage(id: Long) {
        if (messageId.value == id) message.value = null
    }

    /** 进入批量选择模式，或在已有选择时切换某一天。 */
    fun startSelection(date: LocalDate) {
        setSelectedDate(date)
        selectedDates.value = selectedDates.value + date
    }

    fun toggleSelection(date: LocalDate) {
        val current = selectedDates.value
        selectedDates.value = if (date in current) current - date else current + date
    }

    /**
     * 长按后拖动经过的日期：保留按下前的选择，并加入 anchor..current 这一段。
     * 拖动过程中 current 变化时用同一个 base 重算，避免来回拖动留下残影。
     */
    fun dragSelection(base: Set<LocalDate>, anchor: LocalDate, current: LocalDate) {
        val updated = CalendarSelection.drag(base, anchor, current)
        if (updated != selectedDates.value) selectedDates.value = updated
    }

    fun clearSelection() {
        selectedDates.value = emptySet()
    }

    private suspend fun captureDates(dates: Set<LocalDate>): Map<LocalDate, List<Shift>> {
        if (dates.isEmpty()) return emptyMap()
        val min = dates.min()
        val max = dates.max()
        val grouped = shiftRepository.getRange(min, max).groupBy { it.date }
        return dates.associateWith { grouped[it].orEmpty() }
    }

    private suspend fun captureRange(start: LocalDate, end: LocalDate): Map<LocalDate, List<Shift>> {
        val grouped = shiftRepository.getRange(start, end).groupBy { it.date }
        val result = linkedMapOf<LocalDate, List<Shift>>()
        var date = start
        while (!date.isAfter(end)) {
            result[date] = grouped[date].orEmpty()
            date = date.plusDays(1)
        }
        return result
    }

    /** 批量把一组日期设置为同一个状态（覆盖这些日期原有状态）。 */
    fun applyBatchStatus(
        dates: Set<LocalDate>,
        status: ShiftStatus,
        startTime: LocalTime?,
        endTime: LocalTime?,
    ) {
        if (dates.isEmpty()) return
        viewModelScope.launch {
            val latest = statusRepository.getAll().firstOrNull { it.id == status.id }
            if (latest == null) {
                showMessage("状态「${status.name}」已不存在，请重新选择")
                return@launch
            }
            if (latest.requiresTime) {
                if (startTime == null || endTime == null || !endTime.isAfter(startTime)) {
                    showMessage("「${latest.name}」需要结束时间晚于开始时间")
                    return@launch
                }
            }
            val previous = captureDates(dates)
            val now = System.currentTimeMillis()
            val shifts = dates.map { date ->
                Shift(
                    date = date,
                    statusId = latest.id,
                    startTime = if (latest.requiresTime) startTime else null,
                    endTime = if (latest.requiresTime) endTime else null,
                    source = ShiftSource.MANUAL,
                    updatedAt = now,
                )
            }
            shiftRepository.replaceDates(dates, shifts)
            undoSnapshot.value = previous
            selectedDates.value = emptySet()
            widgetUpdater.refresh()
            showMessage("已为 ${dates.size} 天设置「${latest.name}」")
        }
    }

    /** 批量清空一组日期的全部状态。 */
    fun clearDates(dates: Set<LocalDate>) {
        if (dates.isEmpty()) return
        viewModelScope.launch {
            val previous = captureDates(dates)
            shiftRepository.replaceDates(dates, emptyList())
            undoSnapshot.value = previous
            selectedDates.value = emptySet()
            widgetUpdater.refresh()
            showMessage("已清空 ${dates.size} 天的全部状态")
        }
    }

    /** 按循环模板生成并覆盖指定日期范围。 */
    fun applyCycleTemplate(template: CycleTemplate, anchor: LocalDate, months: Int) {
        viewModelScope.launch {
            val safeMonths = months.coerceIn(1, 12)
            val end = CycleGenerator.rangeEnd(anchor, safeMonths)
            val statuses = statusRepository.getAll()
            if (template.slots.none { it.statusId != null && statuses.any { s -> s.id == it.statusId } }) {
                showMessage("循环模板里还没有可用状态")
                return@launch
            }
            val previous = captureRange(anchor, end)
            val shifts = CycleGenerator.generate(template, statuses, anchor, safeMonths)
            shiftRepository.replaceRange(anchor, end, shifts)
            undoSnapshot.value = previous
            selectedDates.value = emptySet()
            val days = ChronoUnit.DAYS.between(anchor, end).toInt() + 1
            widgetUpdater.refresh()
            showMessage("已生成 $days 天的循环安排")
        }
    }

    fun saveCycleTemplate(template: CycleTemplate) {
        cycleTemplate.value = template
        viewModelScope.launch {
            settingsStore.setCycleTemplate(template)
            showMessage("循环模板已保存")
        }
    }

    /** 撤销上一次日历数据修改。 */
    fun undoLastAction() {
        val previous = undoSnapshot.value ?: return
        undoSnapshot.value = null
        viewModelScope.launch {
            shiftRepository.restoreDates(previous)
            widgetUpdater.refresh()
            showMessage("已撤销上一次操作")
        }
    }

    /**
     * 单日安排（详情页用）。
     *
     * 不走 [state]：从小组件或通知打开别月日期时，
     * 当前月/周的加载范围可能不包含该日期。
     */
    fun observeShift(date: LocalDate): kotlinx.coroutines.flow.Flow<List<Shift>> =
        shiftRepository.observeByDate(date)

    /**
     * 覆盖保存某一天的全部状态（手动编辑，可 0 到多个）。
     *
     * 时间段只在状态需要时保存；状态不需要时间段时清空，避免残留旧值。
     * 同一状态同一天只允许一条。
     */
    fun saveDayShifts(date: LocalDate, entries: List<Shift>) {
        viewModelScope.launch {
            val statuses = statusRepository.getAll().associateBy { it.id }
            val seen = mutableSetOf<String>()
            val now = System.currentTimeMillis()
            val cleaned = mutableListOf<Shift>()
            for (entry in entries) {
                // 状态可能已被删除（详情页停留期间在别处删了它），此时拒绝写入，
                // 否则会留下指向不存在状态的记录。
                val status = statuses[entry.statusId]
                if (status == null) {
                    showMessage("状态「${entry.statusId}」已被删除，请重新选择")
                    return@launch
                }
                if (!seen.add(entry.statusId)) {
                    showMessage("同一天不能重复添加「${status.name}」")
                    return@launch
                }
                if (status.requiresTime) {
                    if (entry.startTime == null || entry.endTime == null) {
                        showMessage("请为「${status.name}」选择开始和结束时间")
                        return@launch
                    }
                    if (!entry.endTime.isAfter(entry.startTime)) {
                        showMessage("「${status.name}」的结束时间需晚于开始时间（不支持跨天）")
                        return@launch
                    }
                }
                cleaned += entry.copy(
                    date = date,
                    startTime = if (status.requiresTime) entry.startTime else null,
                    endTime = if (status.requiresTime) entry.endTime else null,
                    source = ShiftSource.MANUAL,
                    updatedAt = now,
                )
            }
            val previous = mapOf(date to shiftRepository.getByDate(date))
            shiftRepository.saveDay(date, cleaned)
            undoSnapshot.value = previous
            widgetUpdater.refresh()
            showMessage(if (cleaned.isEmpty()) {
                "已清空 ${date.monthValue}/${date.dayOfMonth} 的全部状态"
            } else {
                "已保存 ${date.monthValue}/${date.dayOfMonth} 的 ${cleaned.size} 个状态"
            })
        }
    }

    /** 清空单日全部安排（恢复无安排）。 */
    fun deleteShift(date: LocalDate) {
        viewModelScope.launch {
            val previous = mapOf(date to shiftRepository.getByDate(date))
            shiftRepository.deleteByDate(date)
            undoSnapshot.value = previous
            widgetUpdater.refresh()
            showMessage("已清空 ${date.monthValue}/${date.dayOfMonth} 的全部状态")
        }
    }

    /** 点击「复制上月安排」：目标月已有安排时先让用户选择模式。 */
    fun requestCopyPrevious() {
        viewModelScope.launch {
            val target = yearMonth.value
            if (shiftRepository.hasAnyInMonth(target)) {
                pendingCopyChoice.value = true
            } else {
                performCopy(CopyMode.FILL_EMPTY)
            }
        }
    }

    fun cancelCopyChoice() { pendingCopyChoice.value = false }

    fun confirmCopy(mode: CopyMode) {
        pendingCopyChoice.value = false
        performCopy(mode)
    }

    private fun performCopy(mode: CopyMode) {
        viewModelScope.launch {
            val target = yearMonth.value
            val source = target.minusMonths(1)
            val sourceShifts = shiftRepository.getMonth(source)
            if (sourceShifts.isEmpty()) {
                showMessage("${source.monthValue} 月没有安排可复制")
                return@launch
            }
            val previous = captureRange(target.atDay(1), target.atEndOfMonth())
            val result: CopyMonthResult = shiftRepository.copyFromPreviousMonth(target, mode)
            undoSnapshot.value = previous
            widgetUpdater.refresh()
            val modeText = if (mode == CopyMode.OVERWRITE_MONTH) "覆盖该月" else "仅填充空档"
            showMessage(buildString {
                append("已复制 ${source.monthValue} 月安排（$modeText），共 ${result.copied} 条")
                if (result.skippedDates.isNotEmpty()) {
                    append("；${target.monthValue} 月不存在 ${result.skippedDates.joinToString("、")} 日，已跳过")
                }
            })
        }
    }

    class Factory(
        private val shiftRepository: ShiftRepository,
        private val settingsStore: SettingsStore,
        private val widgetUpdater: WidgetUpdater,
        private val statusRepository: StatusRepository,
        private val holidayRepository: HolidayRepository,
        private val specialDateRepository: SpecialDateRepository,
        private val noteRepository: DayNoteRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CalendarViewModel(
                shiftRepository,
                settingsStore,
                widgetUpdater,
                statusRepository,
                holidayRepository,
                specialDateRepository,
                noteRepository,
                SavedStateHandle(),
            ) as T

        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T =
            CalendarViewModel(
                shiftRepository,
                settingsStore,
                widgetUpdater,
                statusRepository,
                holidayRepository,
                specialDateRepository,
                noteRepository,
                extras.createSavedStateHandle(),
            ) as T
    }

    private companion object {
        const val KEY_YEAR_MONTH = "calendar_year_month"
        const val KEY_SELECTED_DATE = "calendar_selected_date"
    }
}
