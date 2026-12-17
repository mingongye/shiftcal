package com.shiftcal.app.domain.parser

import java.time.LocalDate
import java.time.YearMonth

/** 目标年月的提示类型。 */
enum class MonthHint {
    /** 文本月份与当前月一致 */
    NONE,

    /** 检测到下月安排 */
    NEXT_MONTH,

    /** 检测到跨年安排 */
    CROSS_YEAR,
}

/**
 * 目标年月推断。
 *
 * 规则：文本月份 >= 当前月份 → 默认当前年；文本月份 < 当前月份 → 默认下一年。
 */
object TargetMonthResolver {

    /** 根据文本月份与当前日期推荐目标年月。 */
    fun recommend(textMonth: Int?, today: LocalDate): YearMonth {
        val current = YearMonth.from(today)
        if (textMonth == null || textMonth !in 1..12) return current
        return if (textMonth >= current.monthValue) {
            YearMonth.of(current.year, textMonth)
        } else {
            YearMonth.of(current.year + 1, textMonth)
        }
    }

    /** 跨年提示：推荐年份大于当前年份。 */
    fun hint(textMonth: Int?, today: LocalDate): MonthHint {
        val current = YearMonth.from(today)
        if (textMonth == null || textMonth !in 1..12) return MonthHint.NONE
        val recommended = recommend(textMonth, today)
        return when {
            recommended.year > current.year -> MonthHint.CROSS_YEAR
            recommended.monthValue == current.monthValue + 1 &&
                recommended.year == current.year -> MonthHint.NEXT_MONTH
            else -> MonthHint.NONE
        }
    }

    /** 快捷选项：本月。 */
    fun thisMonth(today: LocalDate): YearMonth = YearMonth.from(today)

    /** 快捷选项：下个月。 */
    fun nextMonth(today: LocalDate): YearMonth = YearMonth.from(today).plusMonths(1)

    /** 快捷选项：上个月补录。 */
    fun lastMonth(today: LocalDate): YearMonth = YearMonth.from(today).minusMonths(1)

    /** 目标月与文本月不一致时的风险文案；一致返回 null。 */
    fun remapWarning(textMonth: Int?, target: YearMonth): String? {
        if (textMonth == null || textMonth == target.monthValue) return null
        return "将按目标月份重映射日期"
    }
}
