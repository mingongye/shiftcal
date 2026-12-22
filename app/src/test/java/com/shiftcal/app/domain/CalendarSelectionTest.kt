package com.shiftcal.app.domain

import com.shiftcal.app.domain.calendar.CalendarSelection
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CalendarSelectionTest {

    @Test
    fun `单日范围只包含锚点`() {
        val date = LocalDate.of(2026, 12, 17)
        assertEquals(setOf(date), CalendarSelection.range(date, date))
    }

    @Test
    fun `向后拖动包含首尾及中间每一天`() {
        val start = LocalDate.of(2026, 12, 10)
        val end = LocalDate.of(2026, 12, 14)
        assertEquals(
            setOf(
                LocalDate.of(2026, 12, 10),
                LocalDate.of(2026, 12, 11),
                LocalDate.of(2026, 12, 12),
                LocalDate.of(2026, 12, 13),
                LocalDate.of(2026, 12, 14),
            ),
            CalendarSelection.range(start, end),
        )
    }

    @Test
    fun `反方向拖动得到同一段日期`() {
        val start = LocalDate.of(2026, 12, 10)
        val end = LocalDate.of(2026, 12, 14)
        assertEquals(CalendarSelection.range(start, end), CalendarSelection.range(end, start))
    }

    @Test
    fun `拖动范围可以跨月跨年`() {
        val range = CalendarSelection.range(LocalDate.of(2026, 12, 30), LocalDate.of(2027, 1, 2))
        assertEquals(
            setOf(
                LocalDate.of(2026, 12, 30),
                LocalDate.of(2026, 12, 31),
                LocalDate.of(2027, 1, 1),
                LocalDate.of(2027, 1, 2),
            ),
            range,
        )
    }

    @Test
    fun `拖动保留此前已选日期`() {
        val earlier = LocalDate.of(2026, 12, 3)
        val anchor = LocalDate.of(2026, 12, 10)
        val current = LocalDate.of(2026, 12, 12)
        val result = CalendarSelection.drag(setOf(earlier), anchor, current)
        assertEquals(
            setOf(earlier, anchor, LocalDate.of(2026, 12, 11), current),
            result,
        )
    }

    @Test
    fun `拖回去时本次范围收窄而已有的选择不丢`() {
        val earlier = LocalDate.of(2026, 12, 3)
        val anchor = LocalDate.of(2026, 12, 10)
        val base = setOf(earlier)
        val forward = CalendarSelection.drag(base, anchor, LocalDate.of(2026, 12, 13))
        assertEquals(LocalDate.of(2026, 12, 13), forward.max())
        val back = CalendarSelection.drag(base, anchor, LocalDate.of(2026, 12, 11))
        assertEquals(setOf(earlier, anchor, LocalDate.of(2026, 12, 11)), back)
    }
}
