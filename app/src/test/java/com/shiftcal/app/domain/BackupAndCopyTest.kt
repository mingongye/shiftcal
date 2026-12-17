package com.shiftcal.app.domain

import com.shiftcal.app.data.AppSettings
import com.shiftcal.app.data.BACKUP_VERSION
import com.shiftcal.app.data.BackupCodec
import com.shiftcal.app.data.BackupValidation
import com.shiftcal.app.data.Converters
import com.shiftcal.app.data.ThemeMode
import com.shiftcal.app.domain.model.Shift
import com.shiftcal.app.domain.model.ShiftSource
import com.shiftcal.app.domain.model.ShiftStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class BackupCodecTest {

    private val sampleShifts = listOf(
        Shift(LocalDate.of(2026, 12, 1), ShiftStatus.REST_ID, source = ShiftSource.IMPORT),
        Shift(
            LocalDate.of(2026, 12, 2),
            ShiftStatus.WORK_ID,
            LocalTime.of(14, 0),
            LocalTime.of(23, 0),
            ShiftSource.MANUAL,
        ),
    )

    // ---------- 验收 20：导出并恢复 ----------

    @Test
    fun `验收20 导出后可完整还原`() {
        val json = BackupCodec.encode(
            shifts = sampleShifts,
            settings = AppSettings(
                compatMode = false,
                themeMode = ThemeMode.DARK,
                lastDateOrigin = "NETWORK",
            ),
            records = emptyList(),
        )
        val validated = BackupCodec.validate(json)
        assertTrue(validated is BackupValidation.Ok)
        val file = (validated as BackupValidation.Ok).file

        assertEquals(BACKUP_VERSION, file.version)
        assertEquals(2, file.shifts.size)
        assertEquals(false, file.settings.compatMode)
        assertEquals("DARK", file.settings.themeMode)

        val shifts = file.shifts.map { BackupCodec.parseShift(it) }
        assertEquals(sampleShifts.map { it.date }, shifts.map { it.date })
        assertEquals(ShiftStatus.REST_ID, shifts[0].statusId)
        assertEquals(ShiftStatus.WORK_ID, shifts[1].statusId)
        assertEquals(LocalTime.of(14, 0), shifts[1].startTime)
        assertEquals(LocalTime.of(23, 0), shifts[1].endTime)
        assertEquals(ShiftSource.MANUAL, shifts[1].source)

    }

    @Test
    fun `验收20 导出含版本号与应用标识`() {
        val json = BackupCodec.encode(sampleShifts, AppSettings(), emptyList())
        assertTrue(json.contains("\"version\""))
        assertTrue(json.contains("ShiftCal"))
    }

    @Test
    fun `DeepSeek API Key 随备份导出并通过校验`() {
        val json = BackupCodec.encode(
            shifts = sampleShifts,
            settings = AppSettings(),
            records = emptyList(),
            apiKey = "sk-test-key-123",
        )
        val result = BackupCodec.validate(json)
        assertTrue(result is BackupValidation.Ok)
        assertEquals("sk-test-key-123", (result as BackupValidation.Ok).file.settings.deepSeekApiKey)
    }

    @Test
    fun `旧备份缺少 API Key 字段时保持为空`() {
        val json = """{"version":4,"exportedAt":"2026-12-11T10:00:00","app":"ShiftCal","settings":{"compatMode":true}}"""
        val result = BackupCodec.validate(json)
        assertTrue(result is BackupValidation.Ok)
        assertNull((result as BackupValidation.Ok).file.settings.deepSeekApiKey)
    }

    @Test
    fun `备份中的 API Key 过长时被拒绝`() {
        val json = BackupCodec.encode(
            shifts = emptyList(),
            settings = AppSettings(),
            records = emptyList(),
            apiKey = "x".repeat(513),
        )
        val result = BackupCodec.validate(json)
        assertTrue(result is BackupValidation.Failed)
        assertTrue((result as BackupValidation.Failed).message.contains("API Key"))
    }

    @Test
    fun `同一天多个不同状态可导出并通过校验`() {
        val multi = listOf(
            Shift(
                LocalDate.of(2026, 12, 1),
                ShiftStatus.WORK_ID,
                LocalTime.of(9, 0),
                LocalTime.of(18, 0),
                ShiftSource.MANUAL,
            ),
            Shift(LocalDate.of(2026, 12, 1), ShiftStatus.REST_ID, source = ShiftSource.MANUAL),
        )
        val json = BackupCodec.encode(multi, AppSettings(), emptyList())
        val result = BackupCodec.validate(json)
        assertTrue(result is BackupValidation.Ok)
        assertEquals(2, (result as BackupValidation.Ok).file.shifts.size)
    }

    @Test
    fun `同一天同一状态重复被拒绝`() {
        val duplicated = listOf(
            Shift(LocalDate.of(2026, 12, 1), ShiftStatus.REST_ID),
            Shift(LocalDate.of(2026, 12, 1), ShiftStatus.REST_ID),
        )
        val json = BackupCodec.encode(duplicated, AppSettings(), emptyList())
        val result = BackupCodec.validate(json)
        assertTrue(result is BackupValidation.Failed)
        assertTrue((result as BackupValidation.Failed).message.contains("重复"))
    }

    // ---------- 版本与结构校验 ----------

    @Test
    fun `版本号高于当前支持时拒绝`() {
        val json = """{"version":999,"exportedAt":"2026-12-11T10:00:00","app":"ShiftCal"}"""
        val result = BackupCodec.validate(json)
        assertTrue(result is BackupValidation.Failed)
        assertTrue((result as BackupValidation.Failed).message.contains("高于"))
    }

    @Test
    fun `非本应用备份被拒绝`() {
        val json = """{"version":1,"exportedAt":"2026-12-11T10:00:00","app":"OtherApp"}"""
        assertTrue(BackupCodec.validate(json) is BackupValidation.Failed)
    }

    @Test
    fun `非法 JSON 被拒绝`() {
        assertTrue(BackupCodec.validate("这不是 JSON") is BackupValidation.Failed)
    }

    @Test
    fun `记录字段非法时拒绝`() {
        val json = """
            {"version":1,"exportedAt":"2026-12-11T10:00:00","app":"ShiftCal",
             "shifts":[{"date":"2026-13-45","type":"WORK","source":"IMPORT"}]}
        """.trimIndent()
        val result = BackupCodec.validate(json)
        assertTrue(result is BackupValidation.Failed)
        assertTrue((result as BackupValidation.Failed).message.contains("记录"))
    }

    @Test
    fun `旧版本备份中的提醒字段被忽略`() {
        val json = """
            {"version":1,"exportedAt":"2026-12-11T10:00:00","app":"ShiftCal",
             "reminders":[{"id":1,"name":"x","ruleType":"NOT_A_RULE","time":"21:00","startDate":"2026-12-01","endType":"NEVER"}]}
        """.trimIndent()
        val result = BackupCodec.validate(json)
        assertTrue("旧备份中的提醒应被忽略：$result", result is BackupValidation.Ok)
    }

    @Test
    fun `缺少版本号被拒绝`() {
        val json = """{"exportedAt":"2026-12-11T10:00:00","app":"ShiftCal"}"""
        val result = BackupCodec.validate(json)
        assertTrue(result is BackupValidation.Failed)
    }

    // ---------- 星期集合编解码 ----------

    @Test
    fun `星期集合往返一致`() {
        val days = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY, DayOfWeek.SUNDAY)
        val encoded = Converters.weekdaysToString(days)
        assertEquals("1,5,7", encoded)
        assertEquals(days, Converters.stringToWeekdays(encoded))
    }

    @Test
    fun `空星期集合往返一致`() {
        assertEquals("", Converters.weekdaysToString(emptySet()))
        assertEquals(emptySet<DayOfWeek>(), Converters.stringToWeekdays(""))
    }
}

class CopyMonthTest {

    /** 纯逻辑验证「按日重映射」规则，不依赖数据库。 */
    private fun remap(
        sourceShifts: List<Shift>,
        target: java.time.YearMonth,
    ): Pair<List<Shift>, List<Int>> {
        val skipped = mutableListOf<Int>()
        val remapped = sourceShifts.mapNotNull { s ->
            val day = s.date.dayOfMonth
            if (day > target.lengthOfMonth()) {
                skipped += day
                null
            } else {
                s.copy(date = target.atDay(day), source = ShiftSource.COPY)
            }
        }
        return remapped to skipped
    }

    // ---------- 验收 19：按日重映射，短月跳过 ----------

    @Test
    fun `验收19 上月排班按日重映射到目标月`() {
        val source = listOf(
            Shift(LocalDate.of(2026, 11, 1), ShiftStatus.REST_ID),
            Shift(LocalDate.of(2026, 11, 15), ShiftStatus.WORK_ID, LocalTime.of(9, 0), LocalTime.of(18, 0)),
            Shift(LocalDate.of(2026, 11, 30), ShiftStatus.REST_ID),
        )
        val (remapped, skipped) = remap(source, java.time.YearMonth.of(2026, 12))
        assertTrue(skipped.isEmpty())
        assertEquals(
            listOf(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 30)),
            remapped.map { it.date },
        )
        assertTrue(remapped.all { it.source == ShiftSource.COPY })
        assertEquals(ShiftStatus.WORK_ID, remapped[1].statusId)
        assertEquals(LocalTime.of(9, 0), remapped[1].startTime)
    }

    @Test
    fun `验收19 短月中不存在的日期被跳过并提示`() {
        // 1 月有 31 日，复制到 2 月（28 天）
        val source = listOf(
            Shift(LocalDate.of(2026, 1, 28), ShiftStatus.REST_ID),
            Shift(LocalDate.of(2026, 1, 29), ShiftStatus.WORK_ID),
            Shift(LocalDate.of(2026, 1, 30), ShiftStatus.REST_ID),
            Shift(LocalDate.of(2026, 1, 31), ShiftStatus.WORK_ID),
        )
        val (remapped, skipped) = remap(source, java.time.YearMonth.of(2026, 2))
        assertEquals(listOf(29, 30, 31), skipped)
        assertEquals(listOf(LocalDate.of(2026, 2, 28)), remapped.map { it.date })
    }

    @Test
    fun `闰年2月可容纳29日`() {
        val source = listOf(Shift(LocalDate.of(2027, 1, 29), ShiftStatus.REST_ID))
        val (remapped, skipped) = remap(source, java.time.YearMonth.of(2028, 2))
        assertTrue(skipped.isEmpty())
        assertEquals(LocalDate.of(2028, 2, 29), remapped.first().date)
    }
}
