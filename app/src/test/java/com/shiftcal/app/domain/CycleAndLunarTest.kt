package com.shiftcal.app.domain

import com.shiftcal.app.data.CycleSlot
import com.shiftcal.app.data.CycleTemplate
import com.shiftcal.app.domain.calendar.CycleGenerator
import com.shiftcal.app.domain.calendar.LunarInfo
import com.shiftcal.app.domain.model.ShiftStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CycleAndLunarTest {

    @Test
    fun `每周模板按星期生成状态且不预设时间`() {
        val template = CycleTemplate(
            slots = listOf(
                CycleSlot("WORK"),
                CycleSlot("REST"),
                CycleSlot("WORK"),
                CycleSlot("REST"),
                CycleSlot("WORK"),
                CycleSlot("REST"),
                CycleSlot("WORK"),
            ),
        )
        val statuses = listOf(
            ShiftStatus.DEFAULT_WORK,
            ShiftStatus.DEFAULT_REST,
        )
        // 2026-12-01 是周二
        val anchor = LocalDate.of(2026, 12, 1)
        val shifts = CycleGenerator.generate(template, statuses, anchor, 1)
        assertEquals(31, shifts.size)
        assertEquals("REST", shifts.first { it.date == anchor }.statusId)
        assertEquals(
            "WORK",
            shifts.first { it.date == LocalDate.of(2026, 12, 2) }.statusId,
        )
        assertEquals(
            "WORK",
            shifts.first { it.date == LocalDate.of(2026, 12, 7) }.statusId,
        )
        assertNull(shifts.first { it.date == LocalDate.of(2026, 12, 2) }.startTime)
    }

    @Test
    fun `一周中未设置的星期会跳过`() {
        val template = CycleTemplate(
            slots = List(7) { index ->
                if (index == 1) CycleSlot("REST") else CycleSlot()
            },
        )
        val shifts = CycleGenerator.generate(
            template,
            listOf(ShiftStatus.DEFAULT_REST),
            LocalDate.of(2026, 12, 1),
            1,
        )
        // 2026-12 的周二为 1、8、15、22、29 日
        assertEquals(5, shifts.size)
        assertEquals(LocalDate.of(2026, 12, 1), shifts.first().date)
    }

    @Test
    fun `旧周期长度模板会换算为七天周模板`() {
        val legacy = CycleTemplate(
            length = 2,
            slots = listOf(CycleSlot("WORK"), CycleSlot("REST")),
        )
        val normalized = legacy.normalized()
        assertEquals(7, normalized.slots.size)
        assertEquals("WORK", normalized.slots[0].statusId)
        assertEquals("REST", normalized.slots[1].statusId)
        assertEquals("WORK", normalized.slots[2].statusId)
        assertEquals("WORK", normalized.slots[6].statusId)
    }

    @Test
    fun `节假日调休和节气农历可解析`() {
        assertTrue(LunarInfo.label(LocalDate.of(2026, 1, 1)).isNotEmpty())
        assertTrue(LunarInfo.label(LocalDate.of(2026, 12, 22)).isNotEmpty())
        assertTrue(LunarInfo.lunarDateLabel(LocalDate.of(2026, 12, 14)).startsWith("农历"))
    }
}
