package com.shiftcal.app.data

import androidx.room.withTransaction
import com.shiftcal.app.domain.model.Shift
import com.shiftcal.app.domain.model.ShiftSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth

/** 复制上月安排的结果。 */
data class CopyMonthResult(
    val copied: Int,
    val skippedDates: List<Int>,   // 目标月不存在的日期（按「日」）
    val mode: CopyMode,
)

enum class CopyMode { OVERWRITE_MONTH, FILL_EMPTY }

/** 安排仓库。 */
class ShiftRepository(
    private val dao: ShiftDao,
    private val database: AppDatabase,
) {

    fun observeMonth(ym: YearMonth): Flow<List<Shift>> =
        dao.observeRange(ym.atDay(1), ym.atEndOfMonth()).map { list -> list.map { it.toDomain() } }

    /** 观察任意日期区间（周视图可能跨月）。 */
    fun observeRange(start: LocalDate, end: LocalDate): Flow<List<Shift>> =
        dao.observeRange(start, end).map { list -> list.map { it.toDomain() } }

    /** 观察单日安排（可能包含多个状态）：详情页用它，避免依赖当前月/周是否已加载。 */
    fun observeByDate(date: LocalDate): Flow<List<Shift>> =
        dao.observeRange(date, date).map { list -> list.map { it.toDomain() } }

    /** 观察全量安排（用于搜索与年视图等需要跨月访问的场景）。 */
    fun observeAll(): Flow<List<Shift>> =
        dao.observeRange(LocalDate.of(1900, 1, 1), LocalDate.of(2999, 12, 31))
            .map { list -> list.map { it.toDomain() } }

    suspend fun getMonth(ym: YearMonth): List<Shift> =
        dao.getRange(ym.atDay(1), ym.atEndOfMonth()).map { it.toDomain() }

    suspend fun getRange(start: LocalDate, end: LocalDate): List<Shift> =
        dao.getRange(start, end).map { it.toDomain() }

    suspend fun getByDate(date: LocalDate): List<Shift> = dao.getByDate(date).map { it.toDomain() }

    suspend fun getAll(): List<Shift> = dao.getAll().map { it.toDomain() }

    suspend fun hasAnyInMonth(ym: YearMonth): Boolean =
        dao.countRange(ym.atDay(1), ym.atEndOfMonth()) > 0

    /** 手动添加或编辑单条安排。清除安排请调用 [deleteByDate] 或 [saveDay]。 */
    suspend fun save(shift: Shift) {
        dao.upsert(shift.toEntity(System.currentTimeMillis()))
    }

    /** 覆盖保存某一天的全部安排（可多个状态，空列表表示清空当天）。 */
    suspend fun saveDay(date: LocalDate, shifts: List<Shift>): Int {
        return database.withTransaction {
            dao.deleteByDate(date)
            val now = System.currentTimeMillis()
            val dayShifts = shifts.filter { it.date == date }.distinctBy { it.statusId }
            dao.upsertAll(dayShifts.map { it.toEntity(now) })
            dayShifts.size
        }
    }

    suspend fun deleteByDate(date: LocalDate) = dao.deleteByDate(date)

    /** 覆盖写入任意一组日期（其余日期不动），并返回写入条数。 */
    suspend fun replaceDates(dates: Set<LocalDate>, shifts: List<Shift>): Int {
        if (dates.isEmpty()) return 0
        return database.withTransaction {
            val now = System.currentTimeMillis()
            val normalized = shifts
                .filter { it.date in dates }
                .distinctBy { it.date to it.statusId }
            for (date in dates) dao.deleteByDate(date)
            dao.upsertAll(normalized.map { it.toEntity(now) })
            normalized.size
        }
    }

    /** 覆盖写入连续日期区间。 */
    suspend fun replaceRange(start: LocalDate, end: LocalDate, shifts: List<Shift>): Int {
        return database.withTransaction {
            val now = System.currentTimeMillis()
            val normalized = shifts
                .filter { !it.date.isBefore(start) && !it.date.isAfter(end) }
                .distinctBy { it.date to it.statusId }
            dao.deleteRange(start, end)
            dao.upsertAll(normalized.map { it.toEntity(now) })
            normalized.size
        }
    }

    /** 撤销：按日期恢复操作前的安排（空列表表示恢复为无安排）。 */
    suspend fun restoreDates(previous: Map<LocalDate, List<Shift>>): Int {
        if (previous.isEmpty()) return 0
        return database.withTransaction {
            val now = System.currentTimeMillis()
            for ((date, shifts) in previous) {
                dao.deleteByDate(date)
                dao.upsertAll(
                    shifts.filter { it.date == date }
                        .distinctBy { it.statusId }
                        .map { it.toEntity(now) }
                )
            }
            previous.values.sumOf { it.size }
        }
    }

    /**
     * 覆盖导入某月：先清空该月全部记录（含手动编辑），再写入。
     * 返回写入条数。
     */
    suspend fun replaceMonth(ym: YearMonth, shifts: List<Shift>): Int {
        return database.withTransaction {
            dao.deleteRange(ym.atDay(1), ym.atEndOfMonth())
            val now = System.currentTimeMillis()
            dao.upsertAll(shifts.map { it.toEntity(now) })
            shifts.size
        }
    }

    /** 仅填充无安排日期（复制上月时使用）。 */
    suspend fun fillEmpty(ym: YearMonth, shifts: List<Shift>): Int {
        return database.withTransaction {
            val existing = dao.getRange(ym.atDay(1), ym.atEndOfMonth()).map { it.date }.toSet()
            val toInsert = shifts.filter { it.date !in existing }
            val now = System.currentTimeMillis()
            dao.upsertAll(toInsert.map { it.toEntity(now) })
            toInsert.size
        }
    }

    /**
     * 复制上月安排：按「日」重映射到目标月，目标月不存在的日期跳过并提示。
     */
    suspend fun copyFromPreviousMonth(target: YearMonth, mode: CopyMode): CopyMonthResult {
        val source = target.minusMonths(1)
        val sourceShifts = getMonth(source)
        val skipped = sourceShifts
            .map { it.date.dayOfMonth }
            .filter { it > target.lengthOfMonth() }
            .distinct()
            .sorted()
        val remapped = sourceShifts.mapNotNull { s ->
            val day = s.date.dayOfMonth
            if (day > target.lengthOfMonth()) {
                null
            } else {
                s.copy(
                    date = target.atDay(day),
                    source = ShiftSource.COPY,
                    updatedAt = System.currentTimeMillis(),
                )
            }
        }
        val count = when (mode) {
            CopyMode.OVERWRITE_MONTH -> replaceMonth(target, remapped)
            CopyMode.FILL_EMPTY -> fillEmpty(target, remapped)
        }
        return CopyMonthResult(count, skipped, mode)
    }

    /** 备份恢复：覆盖全部。 */
    suspend fun replaceAll(shifts: List<Shift>) {
        database.withTransaction {
            dao.deleteAll()
            dao.upsertAll(shifts.map { it.toEntity(System.currentTimeMillis()) })
        }
    }

    /** 备份恢复：合并。冲突策略由调用方先行处理。 */
    suspend fun upsertAll(shifts: List<Shift>) {
        dao.upsertAll(shifts.map { it.toEntity(System.currentTimeMillis()) })
    }
}

fun ShiftEntity.toDomain(): Shift = Shift(
    date = date,
    statusId = statusId,
    startTime = startTime,
    endTime = endTime,
    source = runCatching { ShiftSource.valueOf(source) }.getOrDefault(ShiftSource.MANUAL),
    updatedAt = updatedAt,
)

fun Shift.toEntity(now: Long): ShiftEntity = ShiftEntity(
    date = date,
    statusId = statusId,
    startTime = startTime,
    endTime = endTime,
    source = source.name,
    updatedAt = if (updatedAt > 0) updatedAt else now,
)
