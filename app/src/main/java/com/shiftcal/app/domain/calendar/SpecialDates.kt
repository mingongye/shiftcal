package com.shiftcal.app.domain.calendar

import com.shiftcal.app.data.SpecialDateEntity
import java.time.LocalDate
import java.time.MonthDay
import java.time.temporal.ChronoUnit

/** 倒数日 / 纪念日 / 生日。 */
enum class SpecialDateKind(val label: String) {
    COUNTDOWN("倒数日"),
    ANNIVERSARY("纪念日"),
    BIRTHDAY("生日");

    companion object {
        fun from(raw: String): SpecialDateKind? =
            entries.firstOrNull { it.name == raw.uppercase() }
    }
}

/** 计算后的一次即将到来的事件。 */
data class UpcomingSpecialDate(
    val id: Long,
    val title: String,
    val kind: SpecialDateKind,
    val originalDate: LocalDate,
    val targetDate: LocalDate,
    val daysUntil: Long,
    /** 生日年龄或周年数；倒数日为 0。 */
    val years: Int,
)

object SpecialDateCalculator {

    /**
     * 下一次发生日期。
     * 生日/纪念日按年重复，遇 2 月 29 日在平年落到 2 月 28 日；倒数日只展示未来或今天。
     */
    fun nextOccurrence(
        original: LocalDate,
        kind: SpecialDateKind,
        repeatYearly: Boolean,
        today: LocalDate,
    ): LocalDate? {
        if (kind == SpecialDateKind.COUNTDOWN || !repeatYearly) {
            return original.takeIf { !it.isBefore(today) }
        }
        val monthDay = MonthDay.of(original.monthValue, original.dayOfMonth)
        fun occurrenceIn(year: Int): LocalDate =
            runCatching { monthDay.atYear(year) }.getOrElse {
                LocalDate.of(year, 2, 28)
            }
        var target = occurrenceIn(today.year)
        if (target.isBefore(today)) target = occurrenceIn(today.year + 1)
        return target
    }

    fun upcoming(item: SpecialDateEntity, today: LocalDate): UpcomingSpecialDate? {
        val kind = SpecialDateKind.from(item.kind) ?: return null
        val target = nextOccurrence(item.date, kind, item.repeatYearly, today) ?: return null
        val days = ChronoUnit.DAYS.between(today, target)
        val years = when (kind) {
            SpecialDateKind.COUNTDOWN -> 0
            else -> (target.year - item.date.year).coerceAtLeast(0)
        }
        return UpcomingSpecialDate(
            id = item.id,
            title = item.title,
            kind = kind,
            originalDate = item.date,
            targetDate = target,
            daysUntil = days,
            years = years,
        )
    }

    fun upcomingAll(items: List<SpecialDateEntity>, today: LocalDate): List<UpcomingSpecialDate> =
        items.mapNotNull { upcoming(it, today) }.sortedBy { it.daysUntil }
}
