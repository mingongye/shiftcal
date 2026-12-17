package com.shiftcal.app.widget

import android.content.Context
import android.content.res.Configuration
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import com.shiftcal.app.appContainer
import com.shiftcal.app.domain.model.Shift
import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.domain.parser.ShiftTextParser
import com.shiftcal.app.domain.model.toHourMinute
import com.shiftcal.app.ui.theme.WidgetPaletteArgb
import com.shiftcal.app.ui.theme.widgetPaletteArgb
import java.time.LocalDate

/** 小组件需要的数据。 */
data class WidgetDay(
    val date: LocalDate,
    val weekdayLabel: String,
    val isToday: Boolean,
    val text: String,
    /** 状态色（ARGB）；无安排时为 null，用中性灰。 */
    val colorArgb: Long?,
    val hasShift: Boolean,
    /** 紧凑布局用的短文案（短标签，多个状态时带 +N）。 */
    val shortText: String = "",
    /** 带时间段状态的开始时间，紧凑布局单独一行显示。 */
    val timeText: String = "",
)

/** 小组件内容。 */
data class WidgetData(
    val days: List<WidgetDay>,
    val palette: WidgetPaletteArgb? = null,
)

/**
 * 桌面小组件：固定显示从今天开始的 7 天。
 *
 * 数据在 [provideGlance] 的协程中从持久化仓库重建，不依赖内存单例；
 * 每次业务写入后通过 [WidgetUpdater.refresh] 触发 updateAll 重新加载。
 * 使用 [SizeMode.Exact] 让缩放时按精确尺寸重排，而非只按最小尺寸生成。
 * 同一天有多个状态时合并显示。
 */
class ShiftWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode get() = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = loadData(context)
        provideContent {
            ShiftWidgetContent(data)
        }
    }

    private suspend fun loadData(context: Context): WidgetData {
        val container = context.appContainer
        val today = LocalDate.now()
        val dayCount = 7
        val shifts = container.shiftRepository.getRange(today, today.plusDays((dayCount - 1).toLong()))
            .groupBy { it.date }
        val statuses = runCatching { container.statusRepository.getAll() }
            .getOrDefault(ShiftStatus.BUILT_INS)
        val statusById = statuses.associateBy { it.id }
        val statusOrder = statuses.withIndex().associate { (index, status) -> status.id to index }
        val settings = container.settingsStore.currentBlocking()

        // 固定显示从今天开始的 7 天
        val days = (0 until 7).map { index ->
            val date = today.plusDays(index.toLong())
            val dayShifts: List<Shift> = shifts[date].orEmpty()
                .sortedBy { statusOrder[it.statusId] ?: Int.MAX_VALUE }
            val firstShift = dayShifts.firstOrNull()
            val firstStatus = firstShift?.let {
                statusById[it.statusId] ?: ShiftStatus.fallback(it.statusId)
            }
            WidgetDay(
                date = date,
                weekdayLabel = ShiftTextParser.weekdayName(date.dayOfWeek),
                isToday = date == today,
                text = if (dayShifts.isEmpty()) {
                    "暂无安排"
                } else {
                    dayShifts.joinToString(" / ") { shift ->
                        val status = statusById[shift.statusId]
                            ?: ShiftStatus.fallback(shift.statusId)
                        // 带时间段时只显示时间段，窄屏放不下「名称 + 时间段」
                        if (status.requiresTime && shift.timeRangeText().isNotEmpty()) {
                            shift.timeRangeText()
                        } else {
                            status.name
                        }
                    }
                },
                colorArgb = dayShifts.firstOrNull()?.let { shift ->
                    (statusById[shift.statusId] ?: ShiftStatus.fallback(shift.statusId)).colorArgb
                },
                hasShift = dayShifts.isNotEmpty(),
                shortText = if (dayShifts.isEmpty()) {
                    "—"
                } else {
                    (firstStatus?.shortLabel ?: "未知") +
                        if (dayShifts.size > 1) "+${dayShifts.size - 1}" else ""
                },
                timeText = if (firstShift != null && firstStatus?.requiresTime == true) {
                    firstShift.startTime.toHourMinute()
                } else {
                    ""
                },
            )
        }
        val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val palette = widgetPaletteArgb(
            themeStyle = settings.themeStyle,
            themeMode = settings.themeMode,
            accentColor = settings.accentColor,
            customAccentColor = settings.customAccentColor,
            systemDark = systemDark,
        )
        return WidgetData(days, palette)
    }
}

/** 小组件接收器。 */
class ShiftWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget get() = ShiftWidget()
}

/** 小组件刷新入口。业务事件（导入、编辑、删除、复制上月、备份恢复）后调用。 */
class WidgetUpdater(private val context: Context) {
    suspend fun refresh() {
        runCatching { ShiftWidget().updateAll(context) }
        runCatching { MonthCalendarWidget().updateAll(context) }
        runCatching { NextDutyWidget().updateAll(context) }
    }
}
