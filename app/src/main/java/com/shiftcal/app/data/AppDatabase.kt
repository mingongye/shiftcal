package com.shiftcal.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteDatabase
import com.shiftcal.app.domain.model.ShiftStatus
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface ShiftDao {
    @Query("SELECT * FROM shifts WHERE date = :date ORDER BY date ASC, type ASC")
    suspend fun getByDate(date: LocalDate): List<ShiftEntity>

    @Query("SELECT * FROM shifts WHERE date BETWEEN :start AND :end ORDER BY date ASC, type ASC")
    fun observeRange(start: LocalDate, end: LocalDate): Flow<List<ShiftEntity>>

    @Query("SELECT * FROM shifts WHERE date BETWEEN :start AND :end ORDER BY date ASC, type ASC")
    suspend fun getRange(start: LocalDate, end: LocalDate): List<ShiftEntity>

    @Query("SELECT * FROM shifts ORDER BY date ASC, type ASC")
    suspend fun getAll(): List<ShiftEntity>

    @Query("SELECT COUNT(*) FROM shifts WHERE date BETWEEN :start AND :end")
    suspend fun countRange(start: LocalDate, end: LocalDate): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(shift: ShiftEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(shifts: List<ShiftEntity>)

    @Delete
    suspend fun delete(shift: ShiftEntity)

    @Query("DELETE FROM shifts WHERE date = :date")
    suspend fun deleteByDate(date: LocalDate)

    @Query("DELETE FROM shifts WHERE date BETWEEN :start AND :end")
    suspend fun deleteRange(start: LocalDate, end: LocalDate)

    @Query("DELETE FROM shifts")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM shifts WHERE type = :statusId")
    suspend fun countByStatus(statusId: String): Int

    @Query("DELETE FROM shifts WHERE type = :statusId")
    suspend fun deleteByStatus(statusId: String)
}

@Dao
interface ImportRecordDao {
    @Query("SELECT * FROM import_records ORDER BY importedAt DESC")
    fun observeAll(): Flow<List<ImportRecordEntity>>

    @Query("SELECT * FROM import_records ORDER BY importedAt DESC")
    suspend fun getAll(): List<ImportRecordEntity>

    @Query("SELECT * FROM import_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ImportRecordEntity?

    @Insert
    suspend fun insert(record: ImportRecordEntity): Long

    @Delete
    suspend fun delete(record: ImportRecordEntity)

    @Query("DELETE FROM import_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM import_records")
    suspend fun deleteAll()
}

@Dao
interface ShiftStatusDao {
    @Query("SELECT * FROM shift_statuses ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<ShiftStatusEntity>>

    @Query("SELECT * FROM shift_statuses ORDER BY sortOrder ASC, id ASC")
    suspend fun getAll(): List<ShiftStatusEntity>

    @Query("SELECT * FROM shift_statuses WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ShiftStatusEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(status: ShiftStatusEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(statuses: List<ShiftStatusEntity>)

    @Query("DELETE FROM shift_statuses WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM shift_statuses WHERE builtIn = 0")
    suspend fun deleteAllCustom()

    @Query("DELETE FROM shift_statuses")
    suspend fun deleteAll()
}

@Dao
interface SpecialDateDao {
    @Query("SELECT * FROM special_dates ORDER BY date ASC, id ASC")
    fun observeAll(): Flow<List<SpecialDateEntity>>

    @Query("SELECT * FROM special_dates ORDER BY date ASC, id ASC")
    suspend fun getAll(): List<SpecialDateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SpecialDateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<SpecialDateEntity>)

    @Delete
    suspend fun delete(item: SpecialDateEntity)

    @Query("DELETE FROM special_dates WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM special_dates")
    suspend fun deleteAll()
}

@Dao
interface DayNoteDao {
    @Query("SELECT * FROM day_notes WHERE date = :date LIMIT 1")
    fun observeByDate(date: LocalDate): Flow<DayNoteEntity?>

    @Query("SELECT * FROM day_notes WHERE date BETWEEN :start AND :end ORDER BY date ASC")
    fun observeRange(start: LocalDate, end: LocalDate): Flow<List<DayNoteEntity>>

    @Query("SELECT * FROM day_notes WHERE date = :date LIMIT 1")
    suspend fun getByDate(date: LocalDate): DayNoteEntity?

    @Query("SELECT * FROM day_notes ORDER BY date ASC")
    suspend fun getAll(): List<DayNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: DayNoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(notes: List<DayNoteEntity>)

    @Query("DELETE FROM day_notes WHERE date = :date")
    suspend fun deleteByDate(date: LocalDate)

    @Query("DELETE FROM day_notes")
    suspend fun deleteAll()
}

@Database(
    entities = [
        ShiftEntity::class,
        ImportRecordEntity::class,
        ShiftStatusEntity::class,
        SpecialDateEntity::class,
        DayNoteEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun shiftDao(): ShiftDao
    abstract fun importRecordDao(): ImportRecordDao
    abstract fun shiftStatusDao(): ShiftStatusDao
    abstract fun specialDateDao(): SpecialDateDao
    abstract fun dayNoteDao(): DayNoteDao

    companion object {
        /** 仅在新数据库首次创建时写入默认状态；之后用户删掉内置状态也不会自动补回。 */
        val SEED_CALLBACK = object : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                ShiftStatus.BUILT_INS.forEach { status ->
                    db.execSQL(
                        "INSERT OR REPLACE INTO `shift_statuses` " +
                            "(`id`, `name`, `shortLabel`, `colorArgb`, `requiresTime`, `builtIn`, `sortOrder`) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?)",
                        arrayOf<Any>(
                            status.id,
                            status.name,
                            status.shortLabel,
                            status.colorArgb,
                            if (status.requiresTime) 1 else 0,
                            if (status.builtIn) 1 else 0,
                            status.sortOrder,
                        ),
                    )
                }
            }
        }

        /**
         * 1 → 2：新增状态表，并写入内置状态。
         *
         * 记录表列名保持 `type`，存量安排无需改动：旧枚举名 WORK / REST 即内置状态 id。
         */
        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shift_statuses` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `shortLabel` TEXT NOT NULL,
                        `colorArgb` INTEGER NOT NULL,
                        `requiresTime` INTEGER NOT NULL,
                        `builtIn` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                // 内置状态：与旧版枚举名一致，存量安排直接对应
                db.execSQL(
                    "INSERT OR REPLACE INTO `shift_statuses` " +
                        "(`id`, `name`, `shortLabel`, `colorArgb`, `requiresTime`, `builtIn`, `sortOrder`) " +
                        "VALUES ('WORK', '上班', '班', ${0xFF3F7C8C}, 1, 1, 0)"
                )
                db.execSQL(
                    "INSERT OR REPLACE INTO `shift_statuses` " +
                        "(`id`, `name`, `shortLabel`, `colorArgb`, `requiresTime`, `builtIn`, `sortOrder`) " +
                        "VALUES ('REST', '休息', '休', ${0xFF5B8A72}, 0, 1, 1)"
                )
            }
        }

        /** 2 → 3：移除提醒功能，删除提醒表。 */
        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `reminders`")
            }
        }

        /**
         * 3 → 4：记录表主键由 date 改为 (date, type)，支持一天多个状态。
         * 旧数据每条保留为一条记录。
         */
        val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shifts_new` (
                        `date` INTEGER NOT NULL,
                        `type` TEXT NOT NULL,
                        `startTime` TEXT,
                        `endTime` TEXT,
                        `source` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`date`, `type`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "INSERT OR REPLACE INTO `shifts_new` " +
                        "(`date`, `type`, `startTime`, `endTime`, `source`, `updatedAt`) " +
                        "SELECT `date`, `type`, `startTime`, `endTime`, `source`, `updatedAt` FROM `shifts`"
                )
                db.execSQL("DROP TABLE `shifts`")
                db.execSQL("ALTER TABLE `shifts_new` RENAME TO `shifts`")
            }
        }

        /** 4 → 5：新增倒数日/纪念日与每日备注。 */
        val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `special_dates` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `date` INTEGER NOT NULL,
                        `kind` TEXT NOT NULL,
                        `repeatYearly` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `day_notes` (
                        `date` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`date`)
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
