package com.shiftcal.app.domain.parser

import com.shiftcal.app.domain.model.ShiftStatus
import java.util.UUID

/** 状态解析结果：补全了 statusId 的解析行，以及导入时需要自动新建的状态。 */
data class ResolvedImport(
    val result: ParseResult,
    val newStatuses: List<ShiftStatus>,
)

/**
 * 把文本中的状态名匹配到现有状态；找不到时生成待新建的状态。
 *
 * 该函数只做纯计算，不写数据库。导入预览用它展示自动新建的状态，
 * 用户确认导入时再把 [ResolvedImport.newStatuses] 写入状态表。
 */
object ImportStatusResolver {

    private val REST_ALIASES = setOf("休", "休息", "休息日", "轮休")

    fun resolve(result: ParseResult, existing: List<ShiftStatus>): ResolvedImport {
        val base = existing.toMutableList()
        val byId = existing.associateBy { it.id }
        val newStatuses = mutableListOf<ShiftStatus>()
        var nextSortOrder = (existing.maxOfOrNull { it.sortOrder } ?: -1) + 1

        fun normalized(value: String): String = value.trim().replace(Regex("\\s+"), " ")

        fun findExisting(name: String, preferredId: String?): ShiftStatus? {
            preferredId?.let { byId[it] }?.let { return it }
            val target = normalized(name)
            existing.firstOrNull { normalized(it.name).equals(target, ignoreCase = true) }
                ?.let { return it }
            existing.firstOrNull { normalized(it.shortLabel).equals(target, ignoreCase = true) }
                ?.let { return it }
            if (target in REST_ALIASES) {
                byId[ShiftStatus.REST_ID]?.let { return it }
                existing.firstOrNull {
                    normalized(it.name) in REST_ALIASES || normalized(it.shortLabel) == "休"
                }?.let { return it }
            }
            return null
        }

        fun createStatus(name: String, requiresTime: Boolean): ShiftStatus {
            val normalizedName = if (name in REST_ALIASES) "休息" else name
            val shortLabel = if (normalizedName in REST_ALIASES) "休" else normalizedName.take(2)
            val palettes = ShiftStatus.COLOR_PALETTE
            val color = palettes[(base.size + newStatuses.size) % palettes.size]
            val existingIds = (existing + newStatuses).map { it.id }.toSet()
            val digest = UUID.nameUUIDFromBytes(
                ("shiftcal-import:" + normalizedName.lowercase()).toByteArray(Charsets.UTF_8)
            ).toString().take(8)
            var id = "custom_$digest"
            var suffix = 2
            while (id in existingIds) {
                id = "custom_${digest}_$suffix"
                suffix++
            }
            return ShiftStatus(
                id = id,
                name = normalizedName,
                shortLabel = shortLabel,
                colorArgb = color,
                requiresTime = requiresTime,
                builtIn = false,
                sortOrder = nextSortOrder++,
            )
        }

        val resolvedLines = result.lines.map { line ->
            if (line.statusId == null && line.statusName == null) {
                return@map line
            }
            val rawName = line.statusName?.let(::normalized)?.takeIf { it.isNotEmpty() }
            var status = when {
                line.statusId != null && byId.containsKey(line.statusId) -> byId[line.statusId]
                rawName != null -> findExisting(rawName, line.statusId)
                line.statusId == ShiftStatus.WORK_ID -> byId[ShiftStatus.WORK_ID]
                line.statusId == ShiftStatus.REST_ID -> byId[ShiftStatus.REST_ID]
                else -> null
            }
            if (status == null) {
                // 旧格式（时间段/休）在用户删掉内置状态后仍可导入：补回默认状态。
                status = when {
                    rawName != null -> {
                        newStatuses.firstOrNull { it.name.equals(rawName, ignoreCase = true) }
                            ?: createStatus(
                                name = rawName,
                                requiresTime = line.startTime != null && line.endTime != null,
                            ).also {
                                newStatuses += it
                                base += it
                            }
                    }
                    line.statusId == ShiftStatus.WORK_ID -> newStatuses.firstOrNull {
                        it.id == ShiftStatus.WORK_ID
                    } ?: ShiftStatus.DEFAULT_WORK.also {
                        newStatuses += it
                        base += it
                    }
                    line.statusId == ShiftStatus.REST_ID -> newStatuses.firstOrNull {
                        it.id == ShiftStatus.REST_ID
                    } ?: ShiftStatus.DEFAULT_REST.also {
                        newStatuses += it
                        base += it
                    }
                    else -> null
                }
            }
            if (status == null) {
                return@map line.copy(
                    status = ParseStatus.ERROR,
                    reason = "状态无法识别",
                )
            }
            var resolved = line.copy(statusId = status.id)
            if (!status.requiresTime && (resolved.startTime != null || resolved.endTime != null)) {
                resolved = resolved.copy(
                    startTime = null,
                    endTime = null,
                    status = if (resolved.status == ParseStatus.OK) ParseStatus.WARNING else resolved.status,
                    reason = resolved.reason
                        ?: "状态「${status.name}」未启用时间段，已忽略文本中的时间段",
                )
            } else if (status.requiresTime &&
                (resolved.startTime == null || resolved.endTime == null)
            ) {
                resolved = resolved.copy(
                    status = if (resolved.status == ParseStatus.OK) ParseStatus.WARNING else resolved.status,
                    reason = resolved.reason
                        ?: "状态「${status.name}」需要时间段，文本未提供",
                )
            }
            resolved
        }
        return ResolvedImport(
            result = result.copy(lines = resolvedLines),
            newStatuses = newStatuses,
        )
    }
}
