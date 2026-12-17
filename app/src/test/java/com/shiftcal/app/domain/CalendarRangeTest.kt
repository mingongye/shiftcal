package com.shiftcal.app.domain

import com.shiftcal.app.domain.calendar.CalendarRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class CalendarRangeTest {

    // ---------- 周起始：周一为一周起点 ----------

    @Test
    fun `周一所在周的起点是自身`() {
        val monday = LocalDate.of(2026, 12, 7)
        assertEquals(DayOfWeek.MONDAY, monday.dayOfWeek)
        assertEquals(monday, CalendarRange.weekStart(monday))
    }

    @Test
    fun `周日所在周的起点是上一个周一`() {
        val sunday = LocalDate.of(2026, 12, 13)
        assertEquals(DayOfWeek.SUNDAY, sunday.dayOfWeek)
        assertEquals(LocalDate.of(2026, 12, 7), CalendarRange.weekStart(sunday))
    }

    @Test
    fun `周中日期回退到本周一`() {
        val friday = LocalDate.of(2026, 12, 11)
        assertEquals(LocalDate.of(2026, 12, 7), CalendarRange.weekStart(friday))
    }

    // ---------- 一周 7 天 ----------

    @Test
    fun `一周返回周一至周日共7天`() {
        val days = CalendarRange.weekDays(LocalDate.of(2026, 12, 11))
        assertEquals(7, days.size)
        assertEquals(LocalDate.of(2026, 12, 7), days.first())
        assertEquals(LocalDate.of(2026, 12, 13), days.last())
        assertEquals(DayOfWeek.MONDAY, days.first().dayOfWeek)
        assertEquals(DayOfWeek.SUNDAY, days.last().dayOfWeek)
        // 连续无跳变
        days.zipWithNext().forEach { (a, b) -> assertEquals(1L, java.time.temporal.ChronoUnit.DAYS.between(a, b)) }
    }

    @Test
    fun `跨月的周也能正确展开`() {
        // 2026-12-28（周一）至 2027-01-03（周日）
        val days = CalendarRange.weekDays(LocalDate.of(2026, 12, 31))
        assertEquals(LocalDate.of(2026, 12, 28), days.first())
        assertEquals(LocalDate.of(2027, 1, 3), days.last())
    }

    // ---------- 可见范围：月 ∪ 选中周 ----------

    @Test
    fun `周在月内时范围扩展到月末所在周的周日`() {
        val range = CalendarRange.visibleRange(
            YearMonth.of(2026, 12),
            LocalDate.of(2026, 12, 11),
        )
        assertEquals(LocalDate.of(2026, 12, 1), range.start)
        // 12/31 是周四，月末空白由下个月的 1/1 - 1/3 补齐
        assertEquals(LocalDate.of(2027, 1, 3), range.endInclusive)
    }

    @Test
    fun `跨月周的范围向两侧扩展`() {
        // 选中 12/31，其所在周为 12/28 - 1/3
        val range = CalendarRange.visibleRange(
            YearMonth.of(2026, 12),
            LocalDate.of(2026, 12, 31),
        )
        assertEquals(LocalDate.of(2026, 12, 1), range.start)
        assertEquals(LocalDate.of(2027, 1, 3), range.endInclusive)
    }

    @Test
    fun `月初的周向前扩展到上月`() {
        // 2027-01-01 是周五，所在周为 2026-12-28 - 2027-01-03
        val range = CalendarRange.visibleRange(
            YearMonth.of(2027, 1),
            LocalDate.of(2027, 1, 1),
        )
        assertEquals(LocalDate.of(2026, 12, 28), range.start)
        assertEquals(LocalDate.of(2027, 1, 31), range.endInclusive)
    }

    @Test
    fun `范围始终覆盖选中日`() {
        val selected = LocalDate.of(2026, 12, 31)
        val range = CalendarRange.visibleRange(YearMonth.of(2026, 12), selected)
        assertTrue(selected in range)
    }

    @Test
    fun `月视图格子月初留空月末用下月补齐`() {
        val cells = CalendarRange.monthGridDates(YearMonth.of(2026, 12))
        assertEquals(35, cells.size)
        assertNull(cells.first())
        assertEquals(LocalDate.of(2026, 12, 1), cells[1])
        assertEquals(LocalDate.of(2026, 12, 31), cells[31])
        assertEquals(LocalDate.of(2027, 1, 1), cells[32])
        assertEquals(LocalDate.of(2027, 1, 3), cells.last())
    }

    // ---------- 预加载范围：三页月历 ∪ 三周 ----------

    @Test
    fun `月预加载范围在任意月份都完整包含上月本月下月三页`() {
        var ym = YearMonth.of(2024, 1)
        repeat(48) {
            val window = CalendarRange.monthWindow(ym)
            val prev = CalendarRange.monthGridDates(ym.minusMonths(1)).filterNotNull()
            val current = CalendarRange.monthGridDates(ym).filterNotNull()
            val next = CalendarRange.monthGridDates(ym.plusMonths(1)).filterNotNull()
            assertTrue((prev + current + next).all { it in window })
            // 首尾正好是三页并集的最早、最晚日期（含相邻页月末补齐的日期）
            assertEquals(prev.first(), window.start)
            assertEquals(next.last(), window.endInclusive)
            ym = ym.plusMonths(1)
        }
    }

    @Test
    fun `月预加载范围具体日期示例`() {
        // 2026-12 的上一页从 2026-11-01 开始（11/1 是周日，月初无补齐）；
        // 下一页 2027-01 共 31 天，1/31 是周日，不再向后补齐。
        val window = CalendarRange.monthWindow(YearMonth.of(2026, 12))
        assertEquals(LocalDate.of(2026, 11, 1), window.start)
        assertEquals(LocalDate.of(2027, 1, 31), window.endInclusive)
        // 2027-01 没有月末补齐，但它的上一页 2026-12 会补齐到 2027-01-03。
        val janWindow = CalendarRange.monthWindow(YearMonth.of(2027, 1))
        assertEquals(LocalDate.of(2026, 12, 1), janWindow.start)
        // 范围延伸到下一页的月末补齐日期：2027-03 的下一页是 2027-04，
        // 4/1 是周四，30 天补齐到 5/2（周日）。
        assertEquals(LocalDate.of(2027, 5, 2), CalendarRange.monthWindow(YearMonth.of(2027, 3)).endInclusive)
    }

    @Test
    fun `周预加载范围覆盖前后相邻三周共21天`() {
        val selected = LocalDate.of(2026, 12, 17)
        val window = CalendarRange.weekWindow(selected)
        assertEquals(LocalDate.of(2026, 12, 7), window.start)
        assertEquals(LocalDate.of(2026, 12, 27), window.endInclusive)
        for (week in listOf(selected.minusWeeks(1), selected, selected.plusWeeks(1))) {
            assertTrue(CalendarRange.weekDays(week).all { it in window })
        }
    }

    @Test
    fun `完整预加载范围覆盖三页月历与相邻三周且包含旧可见范围`() {
        for (selected in listOf(
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 17),
            LocalDate.of(2026, 12, 31),
            LocalDate.of(2027, 1, 1),
        )) {
            val ym = YearMonth.from(selected)
            val range = CalendarRange.preloadRange(ym, selected)
            for (month in listOf(ym.minusMonths(1), ym, ym.plusMonths(1))) {
                assertTrue(CalendarRange.monthGridDates(month).filterNotNull().all { it in range })
            }
            for (week in listOf(selected.minusWeeks(1), selected, selected.plusWeeks(1))) {
                assertTrue(CalendarRange.weekDays(week).all { it in range })
            }
            val visible = CalendarRange.visibleRange(ym, selected)
            assertTrue(visible.start >= range.start)
            assertTrue(visible.endInclusive <= range.endInclusive)
        }
    }

    @Test
    fun `同月内切换选中日不改变预加载范围`() {
        val ym = YearMonth.of(2026, 12)
        val base = CalendarRange.preloadRange(ym, ym.atDay(1))
        for (day in 2..ym.lengthOfMonth()) {
            val range = CalendarRange.preloadRange(ym, ym.atDay(day))
            assertEquals(base.start, range.start)
            assertEquals(base.endInclusive, range.endInclusive)
        }
    }

    // ---------- 周标题 ----------

    @Test
    fun `周标题为起止月日`() {
        assertEquals("12/7 - 12/13", CalendarRange.weekLabel(LocalDate.of(2026, 12, 11)))
    }

    @Test
    fun `跨月周标题展示两侧月份`() {
        assertEquals("12/28 - 1/3", CalendarRange.weekLabel(LocalDate.of(2026, 12, 31)))
    }
}
