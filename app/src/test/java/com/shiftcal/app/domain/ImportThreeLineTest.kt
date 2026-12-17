package com.shiftcal.app.domain

import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.domain.parser.ImportStatusResolver
import com.shiftcal.app.domain.parser.ParseStatus
import com.shiftcal.app.domain.parser.ShiftTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ImportThreeLineTest {

    @Test
    fun `三行块解析日期星期和状态`() {
        val text = """
            2027年1月1日
            周五
            晚班
            1月2日
            周六
            休息
        """.trimIndent()
        val result = ShiftTextParser.parse(text, YearMonth.of(2027, 1), compat = false)

        assertEquals(2, result.lines.size)
        assertTrue(result.lines.all { it.status == ParseStatus.OK })
        assertEquals(LocalDate.of(2027, 1, 1), result.lines[0].date)
        assertEquals("晚班", result.lines[0].statusName)
        assertEquals(LocalDate.of(2027, 1, 2), result.lines[1].date)
        assertEquals(ShiftStatus.REST_ID, result.lines[1].statusId)
        assertEquals(2027, result.textYear)
    }

    @Test
    fun `三行块中不在软件中的状态会自动新建并复用`() {
        val text = """
            1月1日
            周五
            夜班
            1月2日
            周六
            夜班
            1月3日
            周日
            休息
        """.trimIndent()
        val parsed = ShiftTextParser.parse(text, YearMonth.of(2027, 1), compat = false)
        val resolved = ImportStatusResolver.resolve(parsed, ShiftStatus.BUILT_INS)

        assertEquals(1, resolved.newStatuses.size)
        val created = resolved.newStatuses.single()
        assertEquals("夜班", created.name)
        assertEquals(2, resolved.result.importable().count { it.statusId == created.id })
        assertTrue(resolved.result.importable().any { it.statusId == ShiftStatus.REST_ID })
    }

    @Test
    fun `三行块状态带时间段时解析并从状态名中去掉时间段`() {
        val text = """
            1月1日
            周五
            晚班 14:00-23:00
        """.trimIndent()
        val parsed = ShiftTextParser.parse(text, YearMonth.of(2027, 1), compat = true)
        val resolved = ImportStatusResolver.resolve(parsed, ShiftStatus.BUILT_INS)

        assertEquals("晚班", resolved.result.lines.single().statusName)
        assertEquals("14:00", resolved.result.lines.single().startTime.toString().take(5))
        assertEquals("23:00", resolved.result.lines.single().endTime.toString().take(5))
        assertTrue(resolved.newStatuses.single().requiresTime)
    }
}
