package com.shiftcal.app.domain.calendar

import com.nlf.calendar.Solar
import com.nlf.calendar.util.HolidayUtil
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.ConcurrentHashMap

/** 农历、节气、节日与法定节假日信息。 */
object LunarInfo {
    private val cache = ConcurrentHashMap<LocalDate, String>()
    @Volatile private var remoteHolidays: Map<LocalDate, HolidayInfo> = emptyMap()

    /** 法定节假日 / 调休信息，非节假日返回 null。 */
    data class HolidayInfo(val name: String, val isWork: Boolean)

    /** 黄历详情。 */
    data class AlmanacInfo(
        val lunarText: String,
        val ganzhiText: String,
        val suitable: List<String>,
        val avoid: List<String>,
        val chong: String,
        val sha: String,
        val jieQi: String?,
        val festivals: List<String>,
    )

    fun almanac(date: LocalDate): AlmanacInfo? = runCatching {
        val solar = Solar.fromYmd(date.year, date.monthValue, date.dayOfMonth)
        val lunar = solar.lunar
        val eight = lunar.eightChar
        AlmanacInfo(
            lunarText = "农历${lunar.monthInChinese}月${lunar.dayInChinese}",
            ganzhiText = "${eight.year}年 ${eight.month}月 ${eight.day}日",
            suitable = lunar.dayYi.take(8),
            avoid = lunar.dayJi.take(8),
            chong = runCatching { lunar.dayChongDesc }.getOrDefault(""),
            sha = runCatching { lunar.daySha }.getOrDefault(""),
            jieQi = lunar.jieQi?.takeIf { it.isNotEmpty() },
            festivals = (lunar.festivals + solar.festivals).distinct(),
        )
    }.getOrNull()

    /** 更新联网获取的节假日数据；空 Map 表示退回内置数据。 */
    fun setRemoteHolidays(holidays: Map<LocalDate, HolidayInfo>) {
        remoteHolidays = holidays
        cache.clear()
    }

    fun holiday(date: LocalDate): HolidayInfo? = remoteHolidays[date] ?: runCatching {
        HolidayUtil.getHoliday(date.year, date.monthValue, date.dayOfMonth)
            ?.let { HolidayInfo(it.name, it.isWork) }
    }.getOrNull()

    /** 月历/周历格子下方的简短文本：节假日、调休、节气、节日或农历日。 */
    fun label(date: LocalDate): String = cache.getOrPut(date) {
        runCatching {
            val holidayInfo = holiday(date)
            if (holidayInfo != null) {
                return@runCatching if (holidayInfo.isWork) "${holidayInfo.name}班" else holidayInfo.name
            }
            val solar = Solar.fromYmd(date.year, date.monthValue, date.dayOfMonth)
            val lunar = solar.lunar
            val jieQi = lunar.jieQi
            if (!jieQi.isNullOrEmpty()) return@runCatching jieQi
            val lunarFestival = lunar.festivals
            if (lunarFestival.isNotEmpty()) return@runCatching lunarFestival[0]
            val solarFestival = solar.festivals
            if (solarFestival.isNotEmpty()) return@runCatching solarFestival[0]
            if (lunar.day == 1) "${lunar.monthInChinese}月" else lunar.dayInChinese
        }.getOrDefault("")
    }

    /** 预热某个月的农历/节日标签，避免首屏逐格计算造成卡顿。 */
    fun prefetchMonth(yearMonth: YearMonth) {
        CalendarRange.monthGridDates(yearMonth).filterNotNull().forEach { label(it) }
    }

    /** 详情页完整农历文本，例如「农历冬月初六」。 */
    fun lunarDateLabel(date: LocalDate): String = runCatching {
        val lunar = Solar.fromYmd(date.year, date.monthValue, date.dayOfMonth).lunar
        "农历${lunar.monthInChinese}月${lunar.dayInChinese}"
    }.getOrDefault("")
}
