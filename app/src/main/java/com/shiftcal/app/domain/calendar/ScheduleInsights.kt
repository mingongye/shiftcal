package com.shiftcal.app.domain.calendar

import com.shiftcal.app.domain.model.Shift
import com.shiftcal.app.domain.model.ShiftStatus
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** 下一次状态变化信息。 */
data class NextDuty(
    val date: LocalDate,
    val statusName: String,
    val shortLabel: String,
    val timeRange: String,
    val daysUntil: Long,
)

/** 节日/假日倒数。 */
data class HolidayCountdown(
    val name: String,
    val date: LocalDate,
    val daysUntil: Long,
)

/** 首页倒计时数据。 */
data class ScheduleInsights(
    /** 下一个与今天状态集合不同的日子（忽略没有记录的空档日）。 */
    val nextChange: NextDuty? = null,
    val nextHoliday: HolidayCountdown? = null,
    val nextFestival: HolidayCountdown? = null,
)

/** 根据日程与状态计算下一次状态变化，以及节日信息。 */
object ScheduleInsightCalculator {
    private const val SEARCH_DAYS = 400L

    fun nextChange(
        shifts: Map<LocalDate, List<Shift>>,
        statuses: Map<String, ShiftStatus>,
        today: LocalDate,
    ): NextDuty? {
        val todayStatusIds = shifts[today].orEmpty().map { it.statusId }.toSet()
        var date = today.plusDays(1)
        val end = today.plusDays(SEARCH_DAYS)
        while (!date.isAfter(end)) {
            val entries = shifts[date].orEmpty()
            // 没有记录的日子不代表某个状态，跳过
            if (entries.isNotEmpty()) {
                val statusIds = entries.map { it.statusId }.toSet()
                if (statusIds != todayStatusIds) {
                    val names = entries.mapNotNull { statuses[it.statusId]?.name }.distinct()
                    val shortLabels = entries.mapNotNull { statuses[it.statusId]?.shortLabel }.distinct()
                    val timeRange = entries.firstNotNullOfOrNull { entry ->
                        entry.timeRangeText().takeIf { it.isNotEmpty() }
                    }.orEmpty()
                return NextDuty(
                    date = date,
                        statusName = names.joinToString(" / ").ifEmpty { "未知状态" },
                        shortLabel = shortLabels.joinToString(" / ").ifEmpty { "?" },
                        timeRange = timeRange,
                    daysUntil = ChronoUnit.DAYS.between(today, date),
                )
                }
            }
            date = date.plusDays(1)
        }
        return null
    }

    /** 下一个法定节假日（非调休）。 */
    fun nextHoliday(today: LocalDate): HolidayCountdown? {
        var date = today
        val end = today.plusDays(370)
        var lastName: String? = null
        // 如果今天已经是假期，则仍展示今天这个假期；否则从明天开始找第一个假期首日。
        var searchingFirstDay = true
        while (!date.isAfter(end)) {
            val info = LunarInfo.holiday(date)
            if (info != null && !info.isWork) {
                val isFirstDay = searchingFirstDay || info.name != lastName
                if (isFirstDay && !(date == today && info.name == lastName)) {
                    return HolidayCountdown(
                        name = info.name,
                        date = date,
                        daysUntil = ChronoUnit.DAYS.between(today, date),
                    )
                }
                lastName = info.name
                searchingFirstDay = false
            } else {
                searchingFirstDay = true
            }
            date = date.plusDays(1)
        }
        return null
    }

    /** 下一个未过完整天的传统/公历节日（小节），如春节、中秋、圣诞等。 */
    fun nextFestival(today: LocalDate): HolidayCountdown? {
        var date = today
        val end = today.plusDays(370)
        while (!date.isAfter(end)) {
            val label = runCatching { LunarInfo.label(date) }.getOrDefault("")
            val holiday = LunarInfo.holiday(date)
            val isFestival = holiday == null &&
                label.isNotBlank() &&
                label !in setOf("十五", "初一", "初二", "初三", "初四", "初五", "初六", "初七", "初八",
                    "初九", "初十", "十一", "十二", "十三", "十四", "十六", "十七", "十八", "十九",
                    "二十", "廿一", "廿二", "廿三", "廿四", "廿五", "廿六", "廿七", "廿八", "廿九", "三十") &&
                !label.all { it.isDigit() }
            if (isFestival && !label.contains("班")) {
                return HolidayCountdown(
                    name = label,
                    date = date,
                    daysUntil = ChronoUnit.DAYS.between(today, date),
                )
            }
            date = date.plusDays(1)
        }
        return null
    }

    fun build(
        shifts: Map<LocalDate, List<Shift>>,
        statuses: List<ShiftStatus>,
        today: LocalDate,
    ): ScheduleInsights {
        val byId = statuses.associateBy { it.id }
        return ScheduleInsights(
            nextChange = nextChange(shifts, byId, today),
            nextHoliday = nextHoliday(today),
            nextFestival = nextFestival(today),
        )
    }
}
