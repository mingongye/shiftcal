package com.shiftcal.app.domain.model

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val HOUR_MINUTE: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** 以 `HH:mm` 显示时间；null 返回空串。 */
fun LocalTime?.toHourMinute(): String = this?.format(HOUR_MINUTE) ?: ""

/**
 * 状态定义。
 *
 * 内置两种状态（上班 / 休息）只是首次创建时的默认状态，之后与自定义状态一样
 * 可以修改名称、时间段、颜色，也可以删除；删除后使用它的日期恢复为无安排。
 *
 * @param id 唯一标识；内置状态固定为 [WORK_ID] / [REST_ID]
 * @param shortLabel 月历格内显示的简称（1-2 字），避免窄格截断
 * @param colorArgb 状态色（ARGB），明亮柔和
 * @param requiresTime 是否需要填写时间段
 */
data class ShiftStatus(
    val id: String,
    val name: String,
    val shortLabel: String,
    val colorArgb: Long,
    val requiresTime: Boolean,
    val builtIn: Boolean,
    val sortOrder: Int = 0,
) {
    companion object {
        const val WORK_ID = "WORK"
        const val REST_ID = "REST"

        /** 默认内置状态。存量数据无需迁移：原枚举名即状态 id。 */
        val DEFAULT_WORK = ShiftStatus(
            id = WORK_ID,
            name = "上班",
            shortLabel = "班",
            colorArgb = 0xFF3F6FE0,
            requiresTime = true,
            builtIn = true,
            sortOrder = 0,
        )

        val DEFAULT_REST = ShiftStatus(
            id = REST_ID,
            name = "休息",
            shortLabel = "休",
            colorArgb = 0xFFD98E2B,
            requiresTime = false,
            builtIn = true,
            sortOrder = 1,
        )

        val BUILT_INS: List<ShiftStatus> = listOf(DEFAULT_WORK, DEFAULT_REST)

        fun isBuiltInId(id: String): Boolean = id == WORK_ID || id == REST_ID

        /** 找不到状态时的兜底，避免旧数据或异常备份导致渲染崩溃。 */
        fun fallback(id: String): ShiftStatus = when (id) {
            WORK_ID -> DEFAULT_WORK
            REST_ID -> DEFAULT_REST
            else -> DEFAULT_REST.copy(id = id, name = "未知状态", shortLabel = "?", builtIn = false)
        }

        /** 自定义状态可选的配色：更明亮，深浅主题下都可读。 */
        val COLOR_PALETTE: List<Long> = listOf(
            0xFF3F6FE0, // 亮蓝
            0xFFD98E2B, // 琥珀
            0xFF4CA6A8, // 青蓝
            0xFF8B6FE0, // 紫
            0xFFD95A7E, // 玫红
            0xFFE0A82E, // 金黄
            0xFF3F95D6, // 天蓝
            0xFFD9604A, // 砖红
            0xFF7FA84C, // 橄榄
            0xFFB274D9, // 浅紫
            0xFF2F8F83, // 松石绿
            0xFF5B8DEF, // 晴空蓝
            0xFFE06666, // 番茄红
            0xFF9C6B3F, // 焦糖棕
            0xFF6B7A8F, // 雾霭蓝
            0xFFE07A5F, // 陶土橙
            0xFF8E7CC3, // 薰衣草
            0xFF3D9970, // 森林绿
            0xFFB565A7, // 兰花紫
            0xFFF2A65A, // 蜜桃橙
        )
    }
}

/** 记录来源。 */
enum class ShiftSource { IMPORT, MANUAL, COPY }

/**
 * 单日安排。日期为主键，一天最多一条记录。
 *
 * @param statusId 状态 id，见 [ShiftStatus]；内置为 WORK / REST
 * @param startTime 仅状态 [ShiftStatus.requiresTime] 时有值
 * @param endTime 仅状态 [ShiftStatus.requiresTime] 时有值
 */
data class Shift(
    val date: LocalDate,
    val statusId: String,
    val startTime: LocalTime? = null,
    val endTime: LocalTime? = null,
    val source: ShiftSource = ShiftSource.MANUAL,
    val updatedAt: Long = 0L,
) {
    /** 时间段文本，如 `14:00-23:00`；无时间段时返回空串。 */
    fun timeRangeText(): String {
        val s = startTime.toHourMinute()
        val e = endTime.toHourMinute()
        return if (s.isNotEmpty() && e.isNotEmpty()) "$s-$e" else ""
    }

    /** 完整显示文本：状态名 + 时间段（若有）。 */
    fun displayText(status: ShiftStatus): String {
        val range = timeRangeText()
        return if (status.requiresTime && range.isNotEmpty()) "${status.name} $range" else status.name
    }

    /** 月历格内文本：带时间段则显示时间段，否则显示简称。 */
    fun cellText(status: ShiftStatus): String {
        val range = timeRangeText()
        return if (status.requiresTime && range.isNotEmpty()) range else status.shortLabel
    }
}

/** 日期来源：联网校准成功 / 回退本机。 */
enum class DateOrigin { NETWORK, DEVICE }
