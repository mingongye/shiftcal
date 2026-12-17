package com.shiftcal.app.domain

import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.domain.parser.ConflictChoice
import com.shiftcal.app.domain.parser.MonthHint
import com.shiftcal.app.domain.parser.ParseStatus
import com.shiftcal.app.domain.parser.ShiftTextParser
import com.shiftcal.app.domain.parser.TargetMonthResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ShiftTextParserTest {

    private val dec2026 = YearMonth.of(2026, 12)

    // ---------- 验收 7：示例文本导入后 12/1 休息，12/2–12/6 为 14:00-23:00 ----------

    private val sample = """
        12/1 周二 休
        12/2 周三 14:00-23:00
        12/3 周四 14:00-23:00
        12/4 周五 14:00-23:00
        12/5 周六 14:00-23:00
        12/6 周日 14:00-23:00
    """.trimIndent()

    @Test
    fun `验收7 示例文本解析结果正确`() {
        val result = ShiftTextParser.parse(sample, dec2026, compat = true)
        assertEquals(6, result.lines.size)
        assertEquals(0, result.counts.error)

        val shifts = result.importable().associateBy { it.date }
        assertEquals(ShiftStatus.REST_ID, shifts[LocalDate.of(2026, 12, 1)]!!.statusId)
        for (d in 2..6) {
            val s = shifts[LocalDate.of(2026, 12, d)]!!
            assertEquals(ShiftStatus.WORK_ID, s.statusId)
            assertEquals("14:00", s.startTime.toString().substring(0, 5))
            assertEquals("23:00", s.endTime.toString().substring(0, 5))
        }
    }

    @Test
    fun `验收7 12月1日实际为周二 星期匹配无警告`() {
        val result = ShiftTextParser.parse(sample, dec2026, compat = true)
        val first = result.lines.first { it.textDay == 1 }
        assertEquals(ParseStatus.OK, first.status)
        assertEquals(LocalDate.of(2026, 12, 1).dayOfWeek, first.date!!.dayOfWeek)
    }

    // ---------- 验收 5：兼容模式全角冒号、多余空格、休息、~ 连接符 ----------

    @Test
    fun `验收5 全角冒号与波浪连接符正确解析`() {
        val text = "12/2 周三 14：00~23：00"
        val result = ShiftTextParser.parse(text, dec2026, compat = true)
        assertEquals(1, result.lines.size)
        val line = result.lines.first()
        assertEquals(ParseStatus.OK, line.status)
        assertEquals(ShiftStatus.WORK_ID, line.statusId)
        assertEquals("14:00", line.startTime.toString().substring(0, 5))
        assertEquals("23:00", line.endTime.toString().substring(0, 5))
    }

    @Test
    fun `验收5 多余空格与休息同义词`() {
        val text = """
              12/1   周二    休息
            12/2 周三   14:00 - 23:00
        """.trimIndent()
        val result = ShiftTextParser.parse(text, dec2026, compat = true)
        assertEquals(2, result.lines.size)
        assertTrue(result.lines.all { it.status == ParseStatus.OK })
        assertEquals(ShiftStatus.REST_ID, result.lines[0].statusId)
        assertEquals(ShiftStatus.WORK_ID, result.lines[1].statusId)
    }

    @Test
    fun `验收5 至 连接符与休息日`() {
        val text = "12/3 周四 09:00至18:00\n12/4 周五 休息日"
        val result = ShiftTextParser.parse(text, dec2026, compat = true)
        assertEquals(ShiftStatus.WORK_ID, result.lines[0].statusId)
        assertEquals(ShiftStatus.REST_ID, result.lines[1].statusId)
    }

    @Test
    fun `验收5 四种日期写法均支持`() {
        val text = "12/1 周二 休\n12/02 周三 休\n12-3 周四 休\n12.4 周五 休"
        val result = ShiftTextParser.parse(text, dec2026, compat = true)
        assertEquals(4, result.lines.size)
        assertTrue(result.lines.all { it.status == ParseStatus.OK })
        assertEquals(listOf(1, 2, 3, 4), result.lines.map { it.textDay })
    }

    @Test
    fun `兼容模式 周几缺失仍可解析`() {
        val result = ShiftTextParser.parse("12/1 休\n12/2 14:00-23:00", dec2026, compat = true)
        assertTrue(result.lines.all { it.status == ParseStatus.OK })
    }

    @Test
    fun `兼容模式 行尾多余文字被忽略`() {
        val result = ShiftTextParser.parse("12/1 周二 休 备注：调休", dec2026, compat = true)
        val line = result.lines.first()
        assertEquals(ParseStatus.OK, line.status)
        assertEquals(ShiftStatus.REST_ID, line.statusId)
    }

    // ---------- 验收 6：错误行不阻塞、冲突可保留或跳过 ----------

    @Test
    fun `验收6 无法解析行标记错误且不影响正确行`() {
        val text = "12/1 周二 休\n这一行没有日期\n12/2 周三 14:00-23:00"
        val result = ShiftTextParser.parse(text, dec2026, compat = true)
        assertEquals(3, result.lines.size)
        assertEquals(1, result.counts.error)
        val errorLine = result.lines.first { it.status == ParseStatus.ERROR }
        assertNotNull(errorLine.reason)
        // 正确行仍可导入
        assertEquals(2, result.importable().size)
    }

    @Test
    fun `验收6 同一天重复标记冲突并可保留或跳过`() {
        val text = "12/1 周二 休\n12/1 周二 14:00-23:00"
        val result = ShiftTextParser.parse(text, dec2026, compat = true)
        assertEquals(2, result.counts.conflict)
        assertTrue(result.lines.all { it.status == ParseStatus.CONFLICT })

        // 默认：保留第一条
        val defaultShifts = result.importable()
        assertEquals(1, defaultShifts.size)
        assertEquals(ShiftStatus.REST_ID, defaultShifts.first().statusId)

        // 改为保留第二条
        val choices = result.lines.associate { it.lineNo to ConflictChoice.SKIP }.toMutableMap()
        choices[2] = ConflictChoice.KEEP
        val alt = result.importable(choices)
        assertEquals(1, alt.size)
        assertEquals(ShiftStatus.WORK_ID, alt.first().statusId)

        // 全部跳过则不导入
        val none = result.importable(result.lines.associate { it.lineNo to ConflictChoice.SKIP })
        assertTrue(none.isEmpty())
    }

    // ---------- 星期不符 → 警告，不阻止导入 ----------

    @Test
    fun `周几与实际星期不符标记警告但不阻止导入`() {
        // 2026-12-1 实际是周二，文本写周一
        val result = ShiftTextParser.parse("12/1 周一 休", dec2026, compat = true)
        val line = result.lines.first()
        assertEquals(ParseStatus.WARNING, line.status)
        assertNotNull(line.reason)
        assertEquals(1, result.importable().size)
    }

    // ---------- 不支持多班次与跨天班次 ----------

    @Test
    fun `一天多班次标记错误`() {
        val result = ShiftTextParser.parse("12/1 周二 08:00-12:00 14:00-18:00", dec2026, compat = true)
        assertEquals(ParseStatus.ERROR, result.lines.first().status)
    }

    @Test
    fun `跨天班次标记错误`() {
        val result = ShiftTextParser.parse("12/1 周二 23:00-07:00", dec2026, compat = true)
        assertEquals(ParseStatus.ERROR, result.lines.first().status)
    }

    // ---------- 严格模式 ----------

    @Test
    fun `严格模式拒绝非规范写法`() {
        val text = "12/1 周二 休\n12-2 周三 休\n12/3 周四 14：00~23：00"
        val result = ShiftTextParser.parse(text, dec2026, compat = false)
        assertEquals(3, result.lines.size)
        assertEquals(ParseStatus.OK, result.lines[0].status)
        assertEquals(ParseStatus.ERROR, result.lines[1].status)
        assertEquals(ParseStatus.ERROR, result.lines[2].status)
    }

    @Test
    fun `严格模式接受标准格式`() {
        val result = ShiftTextParser.parse("12/2 周三 14:00-23:00", dec2026, compat = false)
        assertEquals(ParseStatus.OK, result.lines.first().status)
    }

    // ---------- 目标年月重映射与合法性校验 ----------

    @Test
    fun `目标月与文本月不一致时给出重映射提示`() {
        val result = ShiftTextParser.parse("11/1 周日 休", dec2026, compat = true)
        assertTrue(result.monthMismatch)
        assertNotNull(TargetMonthResolver.remapWarning(result.textMonth, result.target))
        // 日期按目标月份 + 文本日生成
        assertEquals(LocalDate.of(2026, 12, 1), result.lines.first().date)
    }

    @Test
    fun `目标月不存在的日期标记错误`() {
        // 目标月为 2027 年 2 月（28 天），文本日 31 重映射后不合法
        val feb2027 = YearMonth.of(2027, 2)
        val result = ShiftTextParser.parse("1/31 周日 休", feb2027, compat = true)
        assertEquals(ParseStatus.ERROR, result.lines.first().status)
    }

    @Test
    fun `重映射后合法的日期正常导入`() {
        // 文本 11/31 重映射到目标月 12 月，12 月有 31 日 → 合法，落在 12/31
        val result = ShiftTextParser.parse("11/31 周四 休", dec2026, compat = true)
        val line = result.lines.first()
        assertEquals(ParseStatus.OK, line.status)
        assertEquals(LocalDate.of(2026, 12, 31), line.date)
    }

    @Test
    fun `空行被忽略`() {
        val result = ShiftTextParser.parse("\n\n12/1 周二 休\n   \n", dec2026, compat = true)
        assertEquals(1, result.lines.size)
    }

    // ---------- 统计 ----------

    @Test
    fun `上班与休息天数统计正确`() {
        val result = ShiftTextParser.parse(sample, dec2026, compat = true)
        assertEquals(5, result.workDays())
        assertEquals(1, result.restDays())
    }
}

class TargetMonthResolverTest {

    // ---------- 验收 1：当前 11 月粘贴 12/1 → 推荐当前年 12 月，提示下月 ----------

    @Test
    fun `验收1 当前11月粘贴12月推荐当前年12月并提示下月`() {
        val today = LocalDate.of(2026, 11, 15)
        val target = TargetMonthResolver.recommend(12, today)
        assertEquals(YearMonth.of(2026, 12), target)
        assertEquals(MonthHint.NEXT_MONTH, TargetMonthResolver.hint(12, today))
    }

    // ---------- 验收 2：当前 12 月粘贴 1/1 → 推荐下一年 1 月，提示跨年 ----------

    @Test
    fun `验收2 当前12月粘贴1月推荐下一年1月并提示跨年`() {
        val today = LocalDate.of(2026, 12, 11)
        val target = TargetMonthResolver.recommend(1, today)
        assertEquals(YearMonth.of(2027, 1), target)
        assertEquals(MonthHint.CROSS_YEAR, TargetMonthResolver.hint(1, today))
    }

    @Test
    fun `文本月份等于当前月份时推荐当前月且无提示`() {
        val today = LocalDate.of(2026, 11, 15)
        assertEquals(YearMonth.of(2026, 11), TargetMonthResolver.recommend(11, today))
        assertEquals(MonthHint.NONE, TargetMonthResolver.hint(11, today))
    }

    @Test
    fun `文本月份大于当前月份时推荐当前年`() {
        val today = LocalDate.of(2026, 3, 10)
        assertEquals(YearMonth.of(2026, 8), TargetMonthResolver.recommend(8, today))
    }

    @Test
    fun `快捷选项正确`() {
        val today = LocalDate.of(2026, 1, 15)
        assertEquals(YearMonth.of(2026, 1), TargetMonthResolver.thisMonth(today))
        assertEquals(YearMonth.of(2026, 2), TargetMonthResolver.nextMonth(today))
        assertEquals(YearMonth.of(2025, 12), TargetMonthResolver.lastMonth(today))
    }

    @Test
    fun `月份一致时无重映射提示`() {
        assertNull(TargetMonthResolver.remapWarning(12, YearMonth.of(2026, 12)))
        assertNotNull(TargetMonthResolver.remapWarning(11, YearMonth.of(2026, 12)))
    }
}
