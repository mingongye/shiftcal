package com.shiftcal.app.domain.calendar

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/**
 * 月历 / 周历的日期范围计算。
 *
 * 周一为一周起点（与月历表头一致）。
 */
object CalendarRange {

    /** 所在周的周一。 */
    fun weekStart(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** 所在周的 7 天（周一至周日）。 */
    fun weekDays(date: LocalDate): List<LocalDate> {
        val start = weekStart(date)
        return (0..6).map { start.plusDays(it.toLong()) }
    }

    /**
     * 需要加载数据的日期范围：当前月与选中日所在周的并集。
     *
     * 周视图可能跨月（如 12/28 - 1/3），只按月加载会缺数据。
     * 月视图还会在月末空白处展示下个月的日期作为预览，所以范围需要延伸到
     * 当月最后一天所在周的周日。
     */
    fun visibleRange(yearMonth: YearMonth, selected: LocalDate): ClosedRange<LocalDate> {
        val weekStart = weekStart(selected)
        val weekEnd = weekStart.plusDays(6)
        val monthStart = yearMonth.atDay(1)
        val monthEnd = monthGridDates(yearMonth).last()!!
        return minOf(monthStart, weekStart)..maxOf(monthEnd, weekEnd)
    }

    /** 月历某一页实际渲染的日期范围（含月末补齐的下一月日期）。 */
    private fun monthPageRange(yearMonth: YearMonth): ClosedRange<LocalDate> =
        yearMonth.atDay(1)..monthGridDates(yearMonth).last()!!

    /**
     * 月视图预加载范围：上一月、本月、下一月三页月历的并集。
     *
     * 相邻月页在手势拖动时就会跟手滑入，必须提前拿到它们的排班与备注，
     * 否则滑入的页面会先画默认字体颜色，等松手提交、重新查询后才变状态色。
     */
    fun monthWindow(yearMonth: YearMonth): ClosedRange<LocalDate> =
        monthPageRange(yearMonth.minusMonths(1)).start..monthPageRange(yearMonth.plusMonths(1)).endInclusive

    /** 周视图预加载范围：上一周、本周、下一周，共 21 天。 */
    fun weekWindow(selected: LocalDate): ClosedRange<LocalDate> {
        val start = weekStart(selected)
        return start.minusDays(7)..start.plusDays(13)
    }

    /**
     * 日历主界面需要加载的完整日期范围：月视图三页 ∪ 周视图三周。
     *
     * 选中日在当前月内时，选中周的邻周已包含在这三个月的月历窗口里，
     * 所以同月内切换选中日不会改变范围、不会重新查询。
     */
    fun preloadRange(yearMonth: YearMonth, selected: LocalDate): ClosedRange<LocalDate> {
        val month = monthWindow(yearMonth)
        val week = weekWindow(selected)
        return minOf(month.start, week.start)..maxOf(month.endInclusive, week.endInclusive)
    }

    /**
     * 月视图格子对应的日期列表，每 7 个一组。
     *
     * 月初前面用 null 占位（保持空白）；月末补齐到周日，用下个月的日期填充。
     */
    fun monthGridDates(yearMonth: YearMonth): List<LocalDate?> {
        val firstDay = yearMonth.atDay(1)
        val leading = firstDay.dayOfWeek.value - 1
        val cells = mutableListOf<LocalDate?>()
        repeat(leading) { cells += null }
        for (day in 1..yearMonth.lengthOfMonth()) {
            cells += yearMonth.atDay(day)
        }
        var next = yearMonth.atEndOfMonth().plusDays(1)
        while (cells.size % 7 != 0) {
            cells += next
            next = next.plusDays(1)
        }
        return cells
    }

    /** 周视图标题，如「12/7 - 12/13」。 */
    fun weekLabel(date: LocalDate): String {
        val days = weekDays(date)
        val first = days.first()
        val last = days.last()
        return "${first.monthValue}/${first.dayOfMonth} - ${last.monthValue}/${last.dayOfMonth}"
    }
}
