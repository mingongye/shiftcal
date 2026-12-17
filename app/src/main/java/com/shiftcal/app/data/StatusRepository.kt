package com.shiftcal.app.data

import androidx.room.withTransaction
import com.shiftcal.app.domain.model.ShiftStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 删除自定义状态的结果。 */
data class DeleteStatusResult(
    val deleted: Boolean,
    /** 因状态被删除而清除的记录条数。 */
    val clearedDays: Int,
    val message: String,
)

/**
 * 状态仓库。
 *
 * 内置状态（上班 / 休息）只是首次创建数据库时的默认状态，
 * 之后与自定义状态一样可以编辑名称、时间段、颜色，也可以删除。
 */
class StatusRepository(
    private val statusDao: ShiftStatusDao,
    private val shiftDao: ShiftDao,
    private val database: AppDatabase,
) {

    fun observeAll(): Flow<List<ShiftStatus>> =
        statusDao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun getAll(): List<ShiftStatus> = statusDao.getAll().map { it.toDomain() }

    suspend fun getById(id: String): ShiftStatus? = statusDao.getById(id)?.toDomain()

    /** 新建或编辑状态。id 由调用方生成；内置状态也可以修改全部属性。 */
    suspend fun upsert(status: ShiftStatus) {
        // builtIn 只用来标记默认状态来源，不再限制编辑或删除。
        val safe = status.copy(builtIn = ShiftStatus.isBuiltInId(status.id))
        statusDao.upsert(safe.toEntity())
    }

    /** 使用该状态的记录条数。 */
    suspend fun countUsage(statusId: String): Int = shiftDao.countByStatus(statusId)

    /** 删除状态（含内置状态）：使用它的日期恢复为无安排。 */
    suspend fun delete(statusId: String): DeleteStatusResult {
        val existing = statusDao.getById(statusId)
            ?: return DeleteStatusResult(false, 0, "状态不存在")
        val affected = database.withTransaction {
            val count = shiftDao.countByStatus(statusId)
            // 先清安排再删状态，避免留下指向不存在状态的记录
            shiftDao.deleteByStatus(statusId)
            statusDao.deleteById(statusId)
            count
        }
        return DeleteStatusResult(
            deleted = true,
            clearedDays = affected,
            message = if (affected > 0) {
                "已删除「${existing.name}」，$affected 条记录已移除"
            } else {
                "已删除「${existing.name}」"
            },
        )
    }

    /** 备份恢复：覆盖全部状态。 */
    suspend fun replaceAll(statuses: List<ShiftStatus>) {
        database.withTransaction {
            statusDao.deleteAll()
            statusDao.upsertAll(statuses.map { it.toEntity() })
        }
    }

    /** 备份恢复：合并，按 id 去重，以导入文件为准。 */
    suspend fun merge(statuses: List<ShiftStatus>) {
        database.withTransaction {
            statusDao.upsertAll(statuses.map { it.toEntity() })
        }
    }

    /** 清除所有自定义状态（恢复出厂时使用）。 */
    suspend fun resetCustom() {
        database.withTransaction {
            statusDao.deleteAllCustom()
        }
    }
}

fun ShiftStatusEntity.toDomain(): ShiftStatus = ShiftStatus(
    id = id,
    name = name,
    shortLabel = shortLabel,
    colorArgb = colorArgb,
    requiresTime = requiresTime,
    builtIn = builtIn,
    sortOrder = sortOrder,
)

fun ShiftStatus.toEntity(): ShiftStatusEntity = ShiftStatusEntity(
    id = id,
    name = name,
    shortLabel = shortLabel,
    colorArgb = colorArgb,
    requiresTime = requiresTime,
    builtIn = builtIn,
    sortOrder = sortOrder,
)
