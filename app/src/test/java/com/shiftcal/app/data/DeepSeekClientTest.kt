package com.shiftcal.app.data

import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.domain.parser.ConflictChoice
import com.shiftcal.app.domain.parser.ParseStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

class DeepSeekClientTest {

    private val dec2026 = YearMonth.of(2026, 12)
    private val trip = ShiftStatus(
        id = "TRIP",
        name = "出游",
        shortLabel = "游",
        colorArgb = 0xFF8B6FE0,
        requiresTime = false,
        builtIn = false,
        sortOrder = 2,
    )
    private val statuses = listOf(
        ShiftStatus.DEFAULT_WORK,
        ShiftStatus.DEFAULT_REST,
        trip,
    )

    @Test
    fun `AI 返回 JSON 可解析出同一天多个不同状态`() {
        val content = """
            ```json
            {"shifts":[
              {"date":"2026-12-01","statusId":"REST","startTime":null,"endTime":null,"raw":"12/1 休"},
              {"date":"2026-12-01","statusId":"TRIP","startTime":null,"endTime":null,"raw":"12/1 出游"},
              {"date":"2026-12-02","statusId":"WORK","startTime":"14:00","endTime":"23:00","raw":"12/2 14:00-23:00"}
            ]}
            ```
        """.trimIndent()

        val result = parseModelContent(content, dec2026, statuses)

        assertEquals(3, result.lines.size)
        assertTrue(result.lines.all { it.status == ParseStatus.OK })
        val importable = result.importable()
        assertEquals(3, importable.size)
        val dayOne = importable.filter { it.date == LocalDate.of(2026, 12, 1) }
        assertEquals(setOf(ShiftStatus.REST_ID, "TRIP"), dayOne.map { it.statusId }.toSet())
        val work = importable.first { it.date == LocalDate.of(2026, 12, 2) }
        assertEquals(LocalTime.of(14, 0), work.startTime)
        assertEquals(LocalTime.of(23, 0), work.endTime)
        assertEquals(12, result.textMonth)
    }

    @Test
    fun `AI 返回中不合法的行被标记为错误`() {
        val content = """
            {"shifts":[
              {"date":"2026-11-30","statusId":"REST"},
              {"date":"2026-12-02","statusId":"UNKNOWN"},
              {"date":"2026-12-03","statusId":"WORK","startTime":"14:00","endTime":null},
              {"date":"2026-12-04","statusId":"WORK","startTime":"23:00","endTime":"14:00"},
              {"date":"bad","statusId":"REST"}
            ]}
        """.trimIndent()

        val result = parseModelContent(content, dec2026, statuses)

        assertEquals(5, result.lines.size)
        assertTrue(result.lines.all { it.status == ParseStatus.ERROR })
        assertTrue(result.lines[0].reason?.contains("目标月份") == true)
        assertTrue(result.lines[1].reason?.contains("状态") == true)
        assertTrue(result.lines[2].reason?.contains("时间段") == true)
        assertTrue(result.lines[3].reason?.contains("结束时间") == true)
        assertTrue(result.lines[4].reason?.contains("日期") == true)
    }

    @Test
    fun `同一天重复相同状态标记为冲突且不进入导入`() {
        val content = """
            {"shifts":[
              {"date":"2026-12-01","statusId":"REST","raw":"12/1 休"},
              {"date":"2026-12-01","statusId":"REST","raw":"12/1 休息"}
            ]}
        """.trimIndent()

        val result = parseModelContent(content, dec2026, statuses)

        assertTrue(result.lines.all { it.status == ParseStatus.CONFLICT })
        assertEquals(result.lines[0].conflictGroup, result.lines[1].conflictGroup)
        assertEquals(1, result.importable().size)
        val skipAll = result.lines.associate { it.lineNo to ConflictChoice.SKIP }
        assertTrue(result.importable(skipAll).isEmpty())
    }

    @Test
    fun `非 JSON 内容给出明确错误`() {
        val error = runCatching {
            parseModelContent("无法解析的返回", dec2026, statuses)
        }.exceptionOrNull()

        assertTrue(error is DeepSeekException)
        assertTrue(error!!.message!!.contains("JSON"))
    }
}
