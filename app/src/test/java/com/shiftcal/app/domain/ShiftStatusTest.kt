package com.shiftcal.app.domain

import com.shiftcal.app.data.AppSettings
import com.shiftcal.app.data.BackupCodec
import com.shiftcal.app.data.BackupValidation
import com.shiftcal.app.domain.model.Shift
import com.shiftcal.app.domain.model.ShiftSource
import com.shiftcal.app.domain.model.ShiftStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/**
 * 自定义排班状态。
 *
 * 覆盖：状态显示规则、内置状态约束、删除级联、备份兼容旧版本。
 */
class ShiftStatusTest {

    private val work = ShiftStatus.DEFAULT_WORK
    private val rest = ShiftStatus.DEFAULT_REST
    private val duty = ShiftStatus(
        id = "custom_duty",
        name = "值班",
        shortLabel = "值",
        colorArgb = 0xFF8C7A5B,
        requiresTime = true,
        builtIn = false,
        sortOrder = 2,
    )
    private val leave = ShiftStatus(
        id = "custom_leave",
        name = "年假",
        shortLabel = "假",
        colorArgb = 0xFF7A6A9C,
        requiresTime = false,
        builtIn = false,
        sortOrder = 3,
    )

    // ---------- 显示规则 ----------

    @Test
    fun `带时间段的状态显示名称加时间段`() {
        val shift = Shift(
            date = LocalDate.of(2026, 12, 2),
            statusId = duty.id,
            startTime = LocalTime.of(18, 0),
            endTime = LocalTime.of(22, 0),
        )
        assertEquals("值班 18:00-22:00", shift.displayText(duty))
        assertEquals("18:00-22:00", shift.cellText(duty))
    }

    @Test
    fun `不带时间段的状态只显示名称`() {
        val shift = Shift(LocalDate.of(2026, 12, 3), leave.id)
        assertEquals("年假", shift.displayText(leave))
        assertEquals("假", shift.cellText(leave))
    }

    @Test
    fun `状态需要时间段但未填写时回退显示简称`() {
        val shift = Shift(LocalDate.of(2026, 12, 4), duty.id)
        assertEquals("值班", shift.displayText(duty))
        // 没有时间段可显示，格内退回简称，避免出现空的「-」
        assertEquals("值", shift.cellText(duty))
    }

    @Test
    fun `内置状态默认配置`() {
        assertEquals("WORK", ShiftStatus.WORK_ID)
        assertEquals("REST", ShiftStatus.REST_ID)
        assertTrue(work.requiresTime)
        assertFalse(rest.requiresTime)
        assertTrue(work.builtIn)
        assertTrue(rest.builtIn)
        assertEquals("班", work.shortLabel)
        assertEquals("休", rest.shortLabel)
    }

    // ---------- 兜底 ----------

    @Test
    fun `找不到状态时兜底不崩溃`() {
        val fallback = ShiftStatus.fallback("custom_gone")
        assertEquals("custom_gone", fallback.id)
        assertEquals("未知状态", fallback.name)
        assertFalse(fallback.builtIn)
    }

    @Test
    fun `内置 id 的兜底返回内置状态`() {
        assertEquals(work, ShiftStatus.fallback(ShiftStatus.WORK_ID))
        assertEquals(rest, ShiftStatus.fallback(ShiftStatus.REST_ID))
    }

    @Test
    fun `内置 id 判定`() {
        assertTrue(ShiftStatus.isBuiltInId(ShiftStatus.WORK_ID))
        assertTrue(ShiftStatus.isBuiltInId(ShiftStatus.REST_ID))
        assertFalse(ShiftStatus.isBuiltInId("custom_x"))
    }

    @Test
    fun `配色全部不透明`() {
        ShiftStatus.COLOR_PALETTE.forEach { argb ->
            assertEquals("配色 $argb 透明度不是 FF", 0xFF, ((argb ushr 24) and 0xFF).toInt())
        }
    }

    // ---------- 备份 ----------

    private val shifts = listOf(
        Shift(LocalDate.of(2026, 12, 1), ShiftStatus.REST_ID, source = ShiftSource.IMPORT),
        Shift(LocalDate.of(2026, 12, 2), duty.id, LocalTime.of(18, 0), LocalTime.of(22, 0)),
        Shift(LocalDate.of(2026, 12, 3), leave.id),
    )

    @Test
    fun `备份包含自定义状态并可还原`() {
        val json = BackupCodec.encode(
            shifts = shifts,
            settings = AppSettings(),
            records = emptyList(),
            statuses = listOf(work, rest, duty, leave),
        )
        val result = BackupCodec.validate(json)
        assertTrue("校验应通过：$result", result is BackupValidation.Ok)
        val file = (result as BackupValidation.Ok).file

        assertEquals(4, file.statuses.size)
        val restoredDuty = file.statuses.map { BackupCodec.parseStatus(it) }.first { it.id == duty.id }
        assertEquals("值班", restoredDuty.name)
        assertEquals("值", restoredDuty.shortLabel)
        assertTrue(restoredDuty.requiresTime)
        assertFalse(restoredDuty.builtIn)
        assertEquals(duty.colorArgb, restoredDuty.colorArgb)

        // 排班引用的状态 id 保持一致
        val restoredShifts = file.shifts.map { BackupCodec.parseShift(it) }
        assertEquals(duty.id, restoredShifts[1].statusId)
        assertEquals(leave.id, restoredShifts[2].statusId)
    }

    @Test
    fun `备份里自定义状态被标成内置时强制纠正`() {
        // 篡改：把自定义状态伪装成内置，恢复时必须按 id 纠正
        val json = BackupCodec.encode(
            shifts = shifts,
            settings = AppSettings(),
            records = emptyList(),
            statuses = listOf(work, rest, duty.copy(builtIn = true), leave),
        )
        val file = (BackupCodec.validate(json) as BackupValidation.Ok).file
        val restored = BackupCodec.parseStatus(file.statuses.first { it.id == duty.id })
        assertFalse("非内置 id 不应被标记为内置", restored.builtIn)
    }

    @Test
    fun `旧版本备份没有状态字段时仍可读取`() {
        // version 1：排班字段名是 type，没有 statuses
        val legacy = """
            {
              "version": 1,
              "exportedAt": "2026-11-01T10:00:00",
              "app": "ShiftCal",
              "shifts": [
                {"date":"2026-12-01","type":"REST","source":"IMPORT","updatedAt":0},
                {"date":"2026-12-02","type":"WORK","startTime":"14:00","endTime":"23:00","source":"IMPORT","updatedAt":0}
              ],
              "reminders": [],
              "settings": {},
              "importRecords": []
            }
        """.trimIndent()
        val result = BackupCodec.validate(legacy)
        assertTrue("旧备份应能读取：$result", result is BackupValidation.Ok)
        val file = (result as BackupValidation.Ok).file
        assertTrue("旧备份没有状态字段", file.statuses.isEmpty())

        val restored = file.shifts.map { BackupCodec.parseShift(it) }
        assertEquals(ShiftStatus.REST_ID, restored[0].statusId)
        assertEquals(ShiftStatus.WORK_ID, restored[1].statusId)
        assertNotNull(restored[1].startTime)
    }

    @Test
    fun `备份 JSON 中排班字段名保持 type 以兼容旧版本`() {
        val json = BackupCodec.encode(
            shifts = shifts,
            settings = AppSettings(),
            records = emptyList(),
            statuses = listOf(work, rest),
        )
        // 键名不能改成 statusId，否则旧版备份读不进来
        assertTrue("JSON 应使用 type 键：$json", json.contains("\"type\""))
        assertFalse("JSON 不应出现 statusId 键", json.contains("\"statusId\""))
    }
}
