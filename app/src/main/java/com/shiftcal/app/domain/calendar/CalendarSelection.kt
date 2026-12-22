package com.shiftcal.app.domain.calendar

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 批量选择日期的范围计算。
 *
 * 月历格子跨月（月末会显示下月日期）、周视图可能跨年，所以这里按连续日期计算，
 * 不假设 anchor 与 current 在同一个月。
 */
object CalendarSelection {

    /** anchor 与 current 之间（含两端）的全部日期，不区分拖动方向。 */
    fun range(anchor: LocalDate, current: LocalDate): Set<LocalDate> {
        val first = minOf(anchor, current)
        val last = maxOf(anchor, current)
        val days = ChronoUnit.DAYS.between(first, last).toInt()
        return (0..days).mapTo(LinkedHashSet(days + 1)) { first.plusDays(it.toLong()) }
    }

    /**
     * 手指从 anchor 拖到 current 时的完整选区。
     *
     * [base] 是按下前已经选中的日期，保持不动；本次拖动只负责把 anchor..current
     * 这一段加入。current 改变时用同一个 base 重新计算，因此拖回去时这一段会跟着收窄。
     */
    fun drag(base: Set<LocalDate>, anchor: LocalDate, current: LocalDate): Set<LocalDate> =
        base + range(anchor, current)
}
