package com.shiftcal.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * 记录。主键为（日期 + 状态），同一天可以有多条不同状态的记录。
 *
 * [statusId] 存状态 id：内置为 WORK / REST（与旧版枚举名一致，存量数据零迁移），
 * 自定义为创建时生成的唯一 id。
 *
 * 数据库列名保持 `type`：旧版存的就是枚举名，改列名会触发无谓的数据迁移。
 */
@Entity(tableName = "shifts", primaryKeys = ["date", "type"])
data class ShiftEntity(
    @ColumnInfo(name = "date")
    val date: LocalDate,
    @ColumnInfo(name = "type")
    val statusId: String,
    val startTime: LocalTime?,
    val endTime: LocalTime?,
    val source: String,             // IMPORT / MANUAL / COPY
    val updatedAt: Long,
)

/**
 * 状态定义。
 *
 * 内置两种（WORK / REST）是初始默认状态，也可以编辑和删除；
 * 状态删除后，使用它的日期恢复为无安排。
 */
@Entity(tableName = "shift_statuses")
data class ShiftStatusEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val shortLabel: String,
    val colorArgb: Long,
    val requiresTime: Boolean,
    val builtIn: Boolean,
    val sortOrder: Int,
)

/**
 * 导入历史。保存原文以便「再次导入」时重新解析预览。
 */
@Entity(tableName = "import_records")
data class ImportRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val importedAt: LocalDateTime,
    val targetYear: Int,
    val targetMonth: Int,
    val textMonth: Int?,
    val successCount: Int,
    val warningCount: Int,
    val errorCount: Int,
    val conflictCount: Int,
    val dateOrigin: String,         // NETWORK / DEVICE
    val compat: Boolean,
    val rawText: String,
)

/** 倒数日 / 纪念日 / 生日。日期保留原始年份，周年事件按年重复计算下一次发生日。 */
@Entity(tableName = "special_dates")
data class SpecialDateEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val date: LocalDate,
    /** COUNTDOWN / ANNIVERSARY / BIRTHDAY */
    val kind: String,
    val repeatYearly: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

/** 每天一条备注，与当天状态分开保存，不随清空状态而丢失。 */
@Entity(tableName = "day_notes")
data class DayNoteEntity(
    @PrimaryKey
    val date: LocalDate,
    val note: String,
    val updatedAt: Long = System.currentTimeMillis(),
)

/** Room 类型转换器。 */
class Converters {
    @TypeConverter
    fun localDateToLong(value: LocalDate?): Long? = value?.toEpochDay()

    @TypeConverter
    fun longToLocalDate(value: Long?): LocalDate? = value?.let { LocalDate.ofEpochDay(it) }

    @TypeConverter
    fun localTimeToString(value: LocalTime?): String? = value?.toString()

    @TypeConverter
    fun stringToLocalTime(value: String?): LocalTime? = value?.let { LocalTime.parse(it) }

    @TypeConverter
    fun localDateTimeToLong(value: LocalDateTime?): Long? =
        value?.atZone(java.time.ZoneId.systemDefault())?.toInstant()?.toEpochMilli()

    @TypeConverter
    fun longToLocalDateTime(value: Long?): LocalDateTime? = value?.let {
        java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
    }

    companion object {
        fun weekdaysToString(days: Set<DayOfWeek>): String =
            days.sortedBy { it.value }.joinToString(",") { it.value.toString() }

        fun stringToWeekdays(value: String): Set<DayOfWeek> =
            value.split(",").mapNotNull { it.trim().toIntOrNull() }
                .mapNotNull { runCatching { DayOfWeek.of(it) }.getOrNull() }
                .toSet()
    }
}
