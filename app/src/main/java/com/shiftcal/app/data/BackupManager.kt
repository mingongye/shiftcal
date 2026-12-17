package com.shiftcal.app.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.shiftcal.app.domain.model.Shift
import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.time.LocalDateTime

/** 备份恢复结果。 */
data class RestoreResult(
    val shiftsWritten: Int,
    val shiftConflicts: Int,
    val recordsWritten: Int,
)

/** 合并时的冲突摘要，供导入前弹窗展示。 */
data class MergePreview(
    val totalShifts: Int,
    val shiftConflicts: Int,
)

/** 数据备份：导出为本地 JSON，导入时校验版本与结构，支持覆盖或合并。 */
class BackupManager(
    private val context: Context,
    private val database: AppDatabase,
    private val shiftRepository: ShiftRepository,
    private val importRecordDao: ImportRecordDao,
    private val settingsStore: SettingsStore,
    private val widgetUpdater: WidgetUpdater,
    private val statusRepository: StatusRepository,
    private val specialDateRepository: SpecialDateRepository,
    private val noteRepository: DayNoteRepository,
) {

    /** 生成备份 JSON 文本。 */
    suspend fun buildJson(): String = withContext(Dispatchers.IO) {
        val settings = settingsStore.settings.first()
        val apiKey = if (settings.backupIncludeApiKey) {
            settingsStore.currentDeepSeekApiKey()
        } else {
            null
        }
        BackupCodec.encode(
            shifts = shiftRepository.getAll(),
            settings = settings,
            records = importRecordDao.getAll(),
            statuses = statusRepository.getAll(),
            apiKey = apiKey,
            specialDates = specialDateRepository.getAll(),
            notes = noteRepository.getAll(),
        )
    }

    /** 写入用户选择的位置（SAF）。 */
    suspend fun exportTo(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val json = buildJson()
            context.contentResolver.openOutputStream(uri)?.use { out ->
                OutputStreamWriter(out, Charsets.UTF_8).use { it.write(json) }
            } ?: return@withContext false
            true
        } catch (e: Exception) {
            false
        }
    }

    /** 读取并校验备份文件。 */
    suspend fun readAndValidate(uri: Uri): BackupValidation = withContext(Dispatchers.IO) {
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: return@withContext BackupValidation.Failed("无法读取文件")
            val text = input.use { readTextLimited(it, MAX_BACKUP_CHARS) }
                ?: return@withContext BackupValidation.Failed("备份文件过大")
            BackupCodec.validate(text)
        } catch (e: Exception) {
            BackupValidation.Failed("读取失败：${e.message?.take(80)}")
        }
    }

    /** 合并前预览冲突数量。 */
    suspend fun previewMerge(file: BackupFile): MergePreview = withContext(Dispatchers.IO) {
        val existingKeys = shiftRepository.getAll().map { it.date to it.statusId }.toSet()
        val fileShifts = file.shifts.map { BackupCodec.parseShift(it) }
        MergePreview(
            totalShifts = fileShifts.size,
            shiftConflicts = fileShifts.count { (it.date to it.statusId) in existingKeys },
        )
    }

    /** 覆盖恢复：清空后按文件重建。 */
    suspend fun restoreOverwrite(file: BackupFile): RestoreResult = withContext(Dispatchers.IO) {
        val shifts = file.shifts.map { BackupCodec.parseShift(it) }
        val records = file.importRecords.map { BackupCodec.parseRecord(it) }
        // 旧版（version 1）备份没有状态字段：按默认内置状态恢复，保持兼容。
        val statuses = if (file.version <= 1 && file.statuses.isEmpty()) {
            ShiftStatus.BUILT_INS
        } else {
            file.statuses.map { BackupCodec.parseStatus(it) }
        }

        database.withTransaction {
            // 状态先于安排恢复：记录引用状态 id
            statusRepository.replaceAll(statuses)
            shiftRepository.replaceAll(shifts)
            importRecordDao.deleteAll()
            records.forEach { importRecordDao.insert(it.copy(id = 0L)) }
            specialDateRepository.replaceAll(
                file.specialDates.map { BackupCodec.parseSpecialDate(it) }
            )
            noteRepository.replaceAll(file.dayNotes.map { BackupCodec.parseNote(it) })
        }
        restoreSettings(file.settings)
        afterRestore()

        RestoreResult(
            shiftsWritten = shifts.size,
            shiftConflicts = 0,
            recordsWritten = records.size,
        )
    }

    /**
     * 合并恢复：同一天同状态冲突按用户策略处理；导入历史按内容去重。
     */
    suspend fun restoreMerge(
        file: BackupFile,
        shiftPolicy: MergeShiftPolicy,
    ): RestoreResult = withContext(Dispatchers.IO) {
        val fileShifts = file.shifts.map { BackupCodec.parseShift(it) }
        val records = file.importRecords.map { BackupCodec.parseRecord(it) }
        val fileStatuses = if (file.version <= 1 && file.statuses.isEmpty()) {
            ShiftStatus.BUILT_INS
        } else {
            file.statuses.map { BackupCodec.parseStatus(it) }
        }

        var conflicts = 0
        var written = 0
        var recordsAdded = 0
        database.withTransaction {
            val existingKeys = shiftRepository.getAll().map { it.date to it.statusId }.toSet()
            conflicts = fileShifts.count { (it.date to it.statusId) in existingKeys }
            val toWrite: List<Shift> = when (shiftPolicy) {
                MergeShiftPolicy.PREFER_FILE -> fileShifts
                MergeShiftPolicy.SKIP -> fileShifts.filter { (it.date to it.statusId) !in existingKeys }
            }
            // 状态按 id 去重合并；安排引用到的自定义状态必须先存在
            statusRepository.merge(fileStatuses)
            shiftRepository.upsertAll(toWrite)
            written = toWrite.size

            val seen = importRecordDao.getAll().map { it.importKey() }.toMutableSet()
            for (record in records) {
                val key = record.importKey()
                if (seen.add(key)) {
                    importRecordDao.insert(record.copy(id = 0L))
                    recordsAdded++
                }
            }
            specialDateRepository.merge(
                file.specialDates.map { BackupCodec.parseSpecialDate(it) }
            )
            noteRepository.merge(file.dayNotes.map { BackupCodec.parseNote(it) })
        }
        restoreSettings(file.settings)
        afterRestore()

        RestoreResult(
            shiftsWritten = written,
            shiftConflicts = conflicts,
            recordsWritten = recordsAdded,
        )
    }

    private fun ImportRecordEntity.importKey(): List<Any> =
        listOf(importedAt, targetYear, targetMonth, rawText)

    private suspend fun restoreSettings(s: BackupSettings) {
        settingsStore.restore(
            AppSettings(
                compatMode = s.compatMode,
                themeMode = ThemeMode.valueOf(s.themeMode),
                themeStyle = ThemeStyle.valueOf(s.themeStyle),
                accentColor = AccentColor.valueOf(s.accentColor),
                customAccentColor = s.customAccentColor,
                lastDateOrigin = s.dateOrigin,
                fontScale = AppearanceScale.parseFont(s.fontScale) ?: AppearanceScale.FONT_DEFAULT,
                spacing = AppearanceScale.parseSpacing(s.spacing) ?: AppearanceScale.SPACING_DEFAULT,
                corner = AppearanceScale.parseCorner(s.corner) ?: AppearanceScale.CORNER_DEFAULT,
                calendarViewMode = CalendarViewMode.valueOf(s.calendarViewMode),
                showLunar = s.showLunar,
                weekCompact = s.weekCompact,
                cleanHeader = s.cleanHeader,
                backupIncludeApiKey = s.backupIncludeApiKey,
            )
        )
        // 旧版本备份没有 deepSeekApiKey 字段（null）时保留本机现有 Key。
        s.deepSeekApiKey?.let { settingsStore.setDeepSeekApiKey(it) }
    }

    /** 恢复后刷新小组件。 */
    private suspend fun afterRestore() {
        widgetUpdater.refresh()
    }

    private fun readTextLimited(input: InputStream, maxChars: Int): String? {
        val reader = InputStreamReader(input, Charsets.UTF_8)
        val sb = StringBuilder()
        val buf = CharArray(8192)
        while (true) {
            val n = reader.read(buf)
            if (n < 0) break
            if (sb.length + n > maxChars) return null
            sb.append(buf, 0, n)
        }
        return sb.toString()
    }
}
