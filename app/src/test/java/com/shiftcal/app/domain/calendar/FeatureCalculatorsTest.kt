package com.shiftcal.app.domain.calendar

import com.shiftcal.app.data.DayNoteEntity
import com.shiftcal.app.data.SpecialDateEntity
import com.shiftcal.app.data.BackupCodec
import com.shiftcal.app.data.BackupValidation
import com.shiftcal.app.data.AppSettings
import com.shiftcal.app.domain.model.Shift
import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.domain.model.toHourMinute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class FeatureCalculatorsTest {

    @Test
    fun `生日按年重复且闰日落到二月二十八`() {
        val item = LocalDate.of(2000, 2, 29)
        val next = SpecialDateCalculator.nextOccurrence(
            item, SpecialDateKind.BIRTHDAY, true, LocalDate.of(2026, 3, 1)
        )
        assertEquals(LocalDate.of(2027, 2, 28), next)
    }

    @Test
    fun `倒数日过期后不再显示`() {
        val past = LocalDate.of(2025, 1, 1)
        assertNull(
            SpecialDateCalculator.nextOccurrence(
                past, SpecialDateKind.COUNTDOWN, false, LocalDate.of(2026, 1, 1)
            )
        )
    }

    @Test
    fun `下一次状态变化忽略空档日与相同状态`() {
        val today = LocalDate.of(2026, 12, 16)
        val shifts = listOf(
            Shift(today, ShiftStatus.WORK_ID, LocalTime.of(9, 0), LocalTime.of(18, 0)),
            Shift(today.plusDays(1), ShiftStatus.WORK_ID),
            Shift(today.plusDays(2), ShiftStatus.REST_ID),
        ).groupBy { it.date }
        val insights = ScheduleInsightCalculator.build(
            shifts, ShiftStatus.BUILT_INS, today
        )
        assertEquals(today.plusDays(2), insights.nextChange?.date)
        assertEquals("休息", insights.nextChange?.statusName)
    }

    @Test
    fun `下一次状态变化按状态集合判断而不是按是否休息`() {
        val today = LocalDate.of(2026, 12, 20)
        val outing = ShiftStatus(
            id = "TRIP",
            name = "出游",
            shortLabel = "游",
            colorArgb = 0xFF4A8F7B,
            requiresTime = false,
            builtIn = false,
        )
        val shifts = listOf(
            Shift(today.minusDays(1), ShiftStatus.REST_ID),
            Shift(today, outing.id),
        ).groupBy { it.date }
        val insights = ScheduleInsightCalculator.build(
            shifts, ShiftStatus.BUILT_INS + outing, today.minusDays(1)
        )
        assertEquals(today, insights.nextChange?.date)
        assertEquals("出游", insights.nextChange?.statusName)
    }

    @Test
    fun `ICS 导出后可重新解析并导入为安排`() {
        val statuses = listOf(
            ShiftStatus.DEFAULT_WORK.copy(name = "上班", shortLabel = "班"),
            ShiftStatus.DEFAULT_REST,
        )
        val shifts = listOf(
            Shift(LocalDate.of(2027, 1, 2), ShiftStatus.WORK_ID, LocalTime.of(14, 0), LocalTime.of(23, 0)),
            Shift(LocalDate.of(2027, 1, 3), ShiftStatus.REST_ID),
        )
        val ics = com.shiftcal.app.data.IcsCodec.buildIcs(shifts, statuses)
        assertTrue(ics.contains("BEGIN:VEVENT"))
        assertTrue(ics.contains("DTSTART:20270102T140000"))
        val events = com.shiftcal.app.data.IcsCodec.parseIcs(ics)
        assertEquals(2, events.size)
        val result = com.shiftcal.app.data.IcsCodec.toShifts(events, statuses)
        assertEquals(2, result.shifts.size)
        assertEquals(0, result.skipped)
        val work = result.shifts.first { it.date == LocalDate.of(2027, 1, 2) }
        assertEquals("14:00", work.startTime.toHourMinute())
        assertEquals("23:00", work.endTime.toHourMinute())
    }

    @Test
    fun `备份 v5 保留倒数日和备注以及清爽顶栏设置`() {
        val settings = AppSettings(cleanHeader = true)
        val special = SpecialDateEntity(
            id = 0L, title = "生日", date = LocalDate.of(2000, 5, 20),
            kind = "BIRTHDAY", repeatYearly = true,
        )
        val note = DayNoteEntity(LocalDate.of(2027, 1, 2), "记得带证件")
        val json = BackupCodec.encode(
            shifts = emptyList(),
            settings = settings,
            records = emptyList(),
            specialDates = listOf(special),
            notes = listOf(note),
        )
        val result = BackupCodec.validate(json)
        assertTrue(result is BackupValidation.Ok)
        val file = (result as BackupValidation.Ok).file
        assertEquals(5, file.version)
        assertTrue(file.settings.cleanHeader)
        assertEquals(1, file.specialDates.size)
        assertEquals(1, file.dayNotes.size)
        assertNotNull(file.specialDates.first().date)
    }
}
