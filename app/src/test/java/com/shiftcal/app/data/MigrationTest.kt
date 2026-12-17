package com.shiftcal.app.data

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.shiftcal.app.domain.model.ShiftSource
import com.shiftcal.app.domain.model.ShiftStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * 数据库 1 → 4 迁移（新增状态表、移除提醒表、支持同一天多个状态）。
 *
 * 升级路径上最容易丢数据的地方：v2 新增状态表，必须保证 v1 已有的排班
 * （含手动编辑）一条不丢，且能对应到内置状态。
 *
 * 做法：按 v1 的建表 SQL 手工建库并写入数据 → 执行迁移 → 用 Room 打开。
 * Room 打开时会校验 schema，迁移 SQL 写错会直接抛异常，比只比对数据更严格。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationTest {

    private val dbName = "migration-test.db"
    private lateinit var context: Context

    /** v1 的建表 SQL，取自导出的 1.json schema。 */
    private val v1CreateSql = listOf(
        "CREATE TABLE IF NOT EXISTS `shifts` (`date` INTEGER NOT NULL, `type` TEXT NOT NULL, " +
            "`startTime` TEXT, `endTime` TEXT, `source` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, " +
            "PRIMARY KEY(`date`))",
        "CREATE TABLE IF NOT EXISTS `reminders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`name` TEXT NOT NULL, `content` TEXT NOT NULL, `ruleType` TEXT NOT NULL, " +
            "`weekdays` TEXT NOT NULL, `monthDay` INTEGER NOT NULL, `intervalDays` INTEGER NOT NULL, " +
            "`time` TEXT NOT NULL, `startDate` INTEGER NOT NULL, `endType` TEXT NOT NULL, " +
            "`endDate` INTEGER, `repeatCount` INTEGER NOT NULL, `firedCount` INTEGER NOT NULL, " +
            "`nextTrigger` INTEGER, `enabled` INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `import_records` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`importedAt` INTEGER NOT NULL, `targetYear` INTEGER NOT NULL, `targetMonth` INTEGER NOT NULL, " +
            "`textMonth` INTEGER, `successCount` INTEGER NOT NULL, `warningCount` INTEGER NOT NULL, " +
            "`errorCount` INTEGER NOT NULL, `conflictCount` INTEGER NOT NULL, `dateOrigin` TEXT NOT NULL, " +
            "`compat` INTEGER NOT NULL, `rawText` TEXT NOT NULL)",
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getDatabasePath(dbName).let { if (it.exists()) it.delete() }
    }

    @After
    fun tearDown() {
        context.getDatabasePath(dbName).let { if (it.exists()) it.delete() }
    }

    /** 建一个 v1 库并写入模拟的旧版数据。 */
    private fun createV1Database(inserts: List<String>) {
        val callback = object : SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                v1CreateSql.forEach { db.execSQL(it) }
                // Room 依赖的元数据表
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS room_master_table " +
                        "(id INTEGER PRIMARY KEY,identity_hash TEXT)"
                )
                db.execSQL(
                    "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'x')"
                )
                inserts.forEach { db.execSQL(it) }
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, old: Int, new: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        // 触发 onCreate
        helper.writableDatabase.close()
    }

    private fun openMigrated(): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
            )
            .allowMainThreadQueries()
            .build()

    @Test
    fun `从 v1 迁移到 v4 保留全部排班`() {
        createV1Database(
            listOf(
                "INSERT INTO shifts (date, type, startTime, endTime, source, updatedAt) " +
                    "VALUES (20770, 'REST', NULL, NULL, 'IMPORT', 1000)",
                "INSERT INTO shifts (date, type, startTime, endTime, source, updatedAt) " +
                    "VALUES (20771, 'WORK', '14:00', '23:00', 'MANUAL', 2000)",
                "INSERT INTO shifts (date, type, startTime, endTime, source, updatedAt) " +
                    "VALUES (20772, 'REST', NULL, NULL, 'COPY', 3000)",
            )
        )

        val db = openMigrated()
        val shifts = runBlocking { db.shiftDao().getAll() }

        // 排班一条不丢，手动编辑记录也在
        assertEquals("排班条数应保持 3 条", 3, shifts.size)
        assertEquals(ShiftStatus.REST_ID, shifts[0].statusId)
        assertEquals(ShiftStatus.WORK_ID, shifts[1].statusId)
        assertEquals("14:00", shifts[1].startTime.toString())
        assertEquals("23:00", shifts[1].endTime.toString())
        // DAO 返回实体，source 是字符串
        assertEquals(ShiftSource.MANUAL.name, shifts[1].source)
        assertEquals(ShiftSource.COPY.name, shifts[2].source)
        db.close()
    }

    @Test
    fun `迁移后内置状态存在且属性正确`() {
        createV1Database(emptyList())

        val db = openMigrated()
        val statuses = runBlocking { db.shiftStatusDao().getAll() }

        assertEquals(2, statuses.size)
        val work = statuses.first { it.id == ShiftStatus.WORK_ID }
        val rest = statuses.first { it.id == ShiftStatus.REST_ID }
        assertEquals("上班", work.name)
        assertEquals("班", work.shortLabel)
        assertTrue("上班需要时间段", work.requiresTime)
        assertTrue("上班是内置状态", work.builtIn)
        assertEquals("休息", rest.name)
        assertEquals("休", rest.shortLabel)
        assertTrue("休息不需要时间段", !rest.requiresTime)
        assertTrue("休息是内置状态", rest.builtIn)
        db.close()
    }

    @Test
    fun `迁移后可直接新增自定义状态并被排班引用`() {
        createV1Database(
            listOf(
                "INSERT INTO shifts (date, type, startTime, endTime, source, updatedAt) " +
                    "VALUES (20770, 'REST', NULL, NULL, 'IMPORT', 1000)"
            )
        )

        val db = openMigrated()
        runBlocking {
            db.shiftStatusDao().upsert(
                ShiftStatusEntity(
                    id = "custom_duty",
                    name = "值班",
                    shortLabel = "值",
                    colorArgb = 0xFF8C7A5B,
                    requiresTime = true,
                    builtIn = false,
                    sortOrder = 2,
                )
            )
            db.shiftDao().upsert(
                ShiftEntity(
                    date = java.time.LocalDate.of(2026, 12, 5),
                    statusId = "custom_duty",
                    startTime = java.time.LocalTime.of(18, 0),
                    endTime = java.time.LocalTime.of(22, 0),
                    source = ShiftSource.MANUAL.name,
                    updatedAt = 4000L,
                )
            )
        }

        val custom = runBlocking { db.shiftStatusDao().getById("custom_duty") }
        assertNotNull("自定义状态应可写入", custom)
        assertEquals("值班", custom!!.name)

        val shifts = runBlocking {
            db.shiftDao().getByDate(java.time.LocalDate.of(2026, 12, 5))
        }
        assertEquals(1, shifts.size)
        assertEquals("custom_duty", shifts[0].statusId)
        db.close()
    }

    @Test
    fun `迁移到 v4 后同一天可保存多个不同状态`() {
        createV1Database(
            listOf(
                "INSERT INTO shifts (date, type, startTime, endTime, source, updatedAt) " +
                    "VALUES (20770, 'WORK', '09:00', '18:00', 'MANUAL', 1000)"
            )
        )

        val db = openMigrated()
        runBlocking {
            db.shiftStatusDao().upsert(
                ShiftStatusEntity(
                    id = "custom_duty",
                    name = "值班",
                    shortLabel = "值",
                    colorArgb = 0xFF8C7A5B,
                    requiresTime = true,
                    builtIn = false,
                    sortOrder = 2,
                )
            )
            db.shiftDao().upsert(
                ShiftEntity(
                    date = java.time.LocalDate.ofEpochDay(20770),
                    statusId = "custom_duty",
                    startTime = java.time.LocalTime.of(18, 0),
                    endTime = java.time.LocalTime.of(22, 0),
                    source = ShiftSource.MANUAL.name,
                    updatedAt = 4000L,
                )
            )
        }

        val shifts = runBlocking {
            db.shiftDao().getByDate(java.time.LocalDate.ofEpochDay(20770))
        }
        assertEquals("同一天应保留两条不同状态", 2, shifts.size)
        assertEquals(setOf(ShiftStatus.WORK_ID, "custom_duty"), shifts.map { it.statusId }.toSet())
        db.close()
    }

    @Test
    fun `迁移保留导入历史并删除提醒表`() {
        createV1Database(
            listOf(
                "INSERT INTO import_records (id, importedAt, targetYear, targetMonth, textMonth, " +
                    "successCount, warningCount, errorCount, conflictCount, dateOrigin, compat, rawText) " +
                    "VALUES (1, 1700000000000, 2026, 12, 12, 20, 1, 0, 0, 'NETWORK', 1, '12/1 周二 休')",
                "INSERT INTO reminders (id, name, content, ruleType, weekdays, monthDay, intervalDays, " +
                    "time, startDate, endType, endDate, repeatCount, firedCount, nextTrigger, enabled) " +
                    "VALUES (1, '交周报', '', 'WEEKLY', '1', 1, 1, '21:00', 20770, 'COUNT', NULL, 10, 0, NULL, 1)",
            )
        )

        val db = openMigrated()
        val records = runBlocking { db.importRecordDao().getAll() }
        val remindersTableCount = db.openHelper.readableDatabase
            .query("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'reminders'")
            .use { it.count }

        assertEquals("导入历史应保留", 1, records.size)
        assertEquals("提醒表应已删除", 0, remindersTableCount)
        db.close()
    }
}
