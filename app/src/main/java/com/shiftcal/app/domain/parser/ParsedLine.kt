package com.shiftcal.app.domain.parser

import com.shiftcal.app.domain.model.Shift
import com.shiftcal.app.domain.model.ShiftSource
import com.shiftcal.app.domain.model.ShiftStatus
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** 单行解析状态。优先级：ERROR > CONFLICT > WARNING > OK。 */
enum class ParseStatus { OK, WARNING, CONFLICT, ERROR }

/** 冲突行的用户选择。 */
enum class ConflictChoice { KEEP, SKIP }

/**
 * 一行文本（或一个三行文本块）的解析结果。
 *
 * 旧版单行格式仍按内置状态识别；新版「日期 / 星期 / 状态」三行格式会把状态名写入
 * [statusName]，再由 [ImportStatusResolver] 匹配现有状态或自动新建。
 */
data class ParsedLine(
    val lineNo: Int,
    val raw: String,
    val status: ParseStatus,
    val date: LocalDate? = null,
    val textMonth: Int? = null,
    val textDay: Int? = null,
    val weekdayToken: String? = null,
    val statusId: String? = null,
    val startTime: LocalTime? = null,
    val endTime: LocalTime? = null,
    val reason: String? = null,
    val conflictGroup: Int? = null,
    /** 文本中写的状态名（用于匹配现有状态或在导入时自动新建）。 */
    val statusName: String? = null,
    /** 文本中显式写出的年份（用于目标年月推断）；未写年份时为空。 */
    val textYear: Int? = null,
) {
    val isRest: Boolean get() = statusId == ShiftStatus.REST_ID
}

/** 解析统计。 */
data class ParseCounts(
    val success: Int,
    val warning: Int,
    val error: Int,
    val conflict: Int,
) {
    val total: Int get() = success + warning + error + conflict
}

/** 解析结果汇总。 */
data class ParseResult(
    val lines: List<ParsedLine>,
    val target: YearMonth,
    val textMonth: Int?,
    val compat: Boolean,
    val textYear: Int? = null,
) {
    val counts: ParseCounts
        get() = ParseCounts(
            success = lines.count { it.status == ParseStatus.OK },
            warning = lines.count { it.status == ParseStatus.WARNING },
            error = lines.count { it.status == ParseStatus.ERROR },
            conflict = lines.count { it.status == ParseStatus.CONFLICT },
        )

    /** 目标月与文本月不一致时，需要提示「将按目标月份重映射日期」。 */
    val monthMismatch: Boolean
        get() = textMonth != null && textMonth != target.monthValue

    /** 默认冲突选择：同一天的第一行保留，其余跳过。 */
    fun defaultChoices(): Map<Int, ConflictChoice> {
        val result = mutableMapOf<Int, ConflictChoice>()
        lines.filter { it.status == ParseStatus.CONFLICT }
            .groupBy { it.conflictGroup }
            .forEach { (_, group) ->
                group.sortedBy { it.lineNo }
                    .forEachIndexed { index, line ->
                        result[line.lineNo] = if (index == 0) ConflictChoice.KEEP else ConflictChoice.SKIP
                    }
            }
        return result
    }

    /** 按用户选择得到最终可导入的安排。同一日期仍有多条保留时取最后一条。 */
    fun importable(choices: Map<Int, ConflictChoice> = defaultChoices()): List<Shift> {
        val kept = lines.filter { line ->
            when (line.status) {
                ParseStatus.ERROR -> false
                ParseStatus.CONFLICT -> choices[line.lineNo] != ConflictChoice.SKIP
                else -> true
            }
        }.filter { it.date != null && it.statusId != null }

        // 同一天允许存在多个不同状态；同一状态重复出现时只保留最后一条。
        return kept.groupBy { it.date!! to it.statusId!! }
            .map { (_, group) -> group.maxByOrNull { it.lineNo }!! }
            .sortedBy { it.date }
            .map { line ->
                Shift(
                    date = line.date!!,
                    statusId = line.statusId!!,
                    startTime = line.startTime,
                    endTime = line.endTime,
                    source = ShiftSource.IMPORT,
                    updatedAt = 0L,
                )
            }
    }

    fun workDays(choices: Map<Int, ConflictChoice> = defaultChoices()): Int =
        importable(choices).count { it.statusId == ShiftStatus.WORK_ID }

    fun restDays(choices: Map<Int, ConflictChoice> = defaultChoices()): Int =
        importable(choices).count { it.statusId == ShiftStatus.REST_ID }
}
