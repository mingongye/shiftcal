package com.shiftcal.app.data

import com.shiftcal.app.domain.model.Shift
import com.shiftcal.app.domain.model.ShiftSource
import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.domain.model.toHourMinute
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** 备份文件格式版本。5：新增倒数日/纪念日、每日备注与顶栏清爽模式。旧版本文件仍可读取。 */
const val BACKUP_VERSION = 5

/** 备份文件最大字符数，防止超大文件耗尽内存。 */
const val MAX_BACKUP_CHARS = 5_000_000

@Serializable
data class BackupShift(
    val date: String,             // ISO yyyy-MM-dd
    // JSON 字段名保持 "type"：version 1 备份用的就是这个键，改名会导致旧备份读不进来。
    // 取值即状态 id，内置为 WORK / REST，与旧版枚举名一致。
    @kotlinx.serialization.SerialName("type")
    val statusId: String,
    val startTime: String? = null,
    val endTime: String? = null,
    val source: String,
    val updatedAt: Long = 0L,
)

@Serializable
data class BackupStatus(
    val id: String,
    val name: String,
    val shortLabel: String,
    val colorArgb: Long,
    val requiresTime: Boolean,
    val builtIn: Boolean = false,
    val sortOrder: Int = 0,
)

@Serializable
data class BackupImportRecord(
    val id: Long,
    val importedAt: String,
    val targetYear: Int,
    val targetMonth: Int,
    val textMonth: Int? = null,
    val successCount: Int,
    val warningCount: Int,
    val errorCount: Int,
    val conflictCount: Int,
    val dateOrigin: String,
    val compat: Boolean,
    val rawText: String,
)

@Serializable
data class BackupSettings(
    val compatMode: Boolean = true,
    val themeMode: String = "SYSTEM",
    val themeStyle: String = "DEFAULT",
    val accentColor: String = "DEFAULT",
    val customAccentColor: Long = DEFAULT_CUSTOM_ACCENT,
    val dateOrigin: String = "DEVICE",
    // 外观设置：旧版本备份缺失这些字段时按默认值还原
    // 新版本保存倍率数值（如 "1.15"）；旧版本保存 "NORMAL" 等枚举名，读取时仍兼容。
    val fontScale: String = AppearanceScale.FONT_DEFAULT.toString(),
    val spacing: String = AppearanceScale.SPACING_DEFAULT.toString(),
    val corner: String = AppearanceScale.CORNER_DEFAULT.toString(),
    val calendarViewMode: String = "MONTH",
    val showLunar: Boolean = false,
    val weekCompact: Boolean = false,
    val cleanHeader: Boolean = false,
    val backupIncludeApiKey: Boolean = true,
    // null 表示旧版本备份没有该字段：恢复时保留本机当前 API Key；空字符串表示清空。
    val deepSeekApiKey: String? = null,
)

@Serializable
data class BackupSpecialDate(
    val id: Long = 0L,
    val title: String,
    val date: String,
    val kind: String,
    val repeatYearly: Boolean = true,
    val createdAt: Long = 0L,
)

@Serializable
data class BackupNote(
    val date: String,
    val note: String,
    val updatedAt: Long = 0L,
)

@Serializable
data class BackupFile(
    // 默认 0 而非当前版本：文件缺失 version 时必须被校验拒绝，不能被静默补齐
    val version: Int = 0,
    val exportedAt: String,
    val app: String = "ShiftCal",
    val shifts: List<BackupShift> = emptyList(),
    val settings: BackupSettings = BackupSettings(),
    val importRecords: List<BackupImportRecord> = emptyList(),
    // 旧版本（version 1）备份没有此字段：缺失时按内置状态还原
    val statuses: List<BackupStatus> = emptyList(),
    val specialDates: List<BackupSpecialDate> = emptyList(),
    val dayNotes: List<BackupNote> = emptyList(),
)

/** 合并时同一天冲突的处理方式。 */
enum class MergeShiftPolicy { PREFER_FILE, SKIP }

/** 备份校验结果。 */
sealed class BackupValidation {
    data class Ok(val file: BackupFile) : BackupValidation()
    data class Failed(val message: String) : BackupValidation()
}

/** 备份编解码。 */
object BackupCodec {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(
        shifts: List<Shift>,
        settings: AppSettings,
        records: List<ImportRecordEntity>,
        statuses: List<ShiftStatus> = emptyList(),
        apiKey: String? = null,
        specialDates: List<SpecialDateEntity> = emptyList(),
        notes: List<DayNoteEntity> = emptyList(),
    ): String {
        val file = BackupFile(
            version = BACKUP_VERSION,
            exportedAt = LocalDateTime.now().toString(),
            shifts = shifts.map { s ->
                BackupShift(
                    date = s.date.toString(),
                    statusId = s.statusId,
                    startTime = s.startTime.toHourMinute().takeIf { it.isNotEmpty() },
                    endTime = s.endTime.toHourMinute().takeIf { it.isNotEmpty() },
                    source = s.source.name,
                    updatedAt = s.updatedAt,
                )
            },
            settings = BackupSettings(
                compatMode = settings.compatMode,
                themeMode = settings.themeMode.name,
                themeStyle = settings.themeStyle.name,
                accentColor = settings.accentColor.name,
                customAccentColor = settings.customAccentColor,
                dateOrigin = settings.lastDateOrigin,
                fontScale = settings.fontScale.toString(),
                spacing = settings.spacing.toString(),
                corner = settings.corner.toString(),
                calendarViewMode = settings.calendarViewMode.name,
                showLunar = settings.showLunar,
                weekCompact = settings.weekCompact,
                cleanHeader = settings.cleanHeader,
                backupIncludeApiKey = settings.backupIncludeApiKey,
                deepSeekApiKey = apiKey?.trim(),
            ),
            statuses = statuses.map { st ->
                BackupStatus(
                    id = st.id,
                    name = st.name,
                    shortLabel = st.shortLabel,
                    colorArgb = st.colorArgb,
                    requiresTime = st.requiresTime,
                    builtIn = st.builtIn,
                    sortOrder = st.sortOrder,
                )
            },
            importRecords = records.map { rec ->
                BackupImportRecord(
                    id = rec.id,
                    importedAt = rec.importedAt.toString(),
                    targetYear = rec.targetYear,
                    targetMonth = rec.targetMonth,
                    textMonth = rec.textMonth,
                    successCount = rec.successCount,
                    warningCount = rec.warningCount,
                    errorCount = rec.errorCount,
                    conflictCount = rec.conflictCount,
                    dateOrigin = rec.dateOrigin,
                    compat = rec.compat,
                    rawText = rec.rawText,
                )
            },
            specialDates = specialDates.map { item ->
                BackupSpecialDate(
                    id = item.id,
                    title = item.title,
                    date = item.date.toString(),
                    kind = item.kind,
                    repeatYearly = item.repeatYearly,
                    createdAt = item.createdAt,
                )
            },
            dayNotes = notes.map { note ->
                BackupNote(
                    date = note.date.toString(),
                    note = note.note,
                    updatedAt = note.updatedAt,
                )
            },
        )
        return json.encodeToString(BackupFile.serializer(), file)
    }

    /** 校验版本与结构。 */
    fun validate(text: String): BackupValidation {
        if (text.length > MAX_BACKUP_CHARS) {
            return BackupValidation.Failed("备份文件过大")
        }
        val file = try {
            json.decodeFromString(BackupFile.serializer(), text)
        } catch (e: Exception) {
            return BackupValidation.Failed("文件不是有效的备份 JSON：${e.message?.take(80)}")
        }
        if (file.app != "ShiftCal") return BackupValidation.Failed("不是日历的备份文件")
        if (file.version <= 0) return BackupValidation.Failed("备份文件缺少版本号")
        if (file.version > BACKUP_VERSION) {
            return BackupValidation.Failed("备份版本 ${file.version} 高于当前应用支持的 $BACKUP_VERSION")
        }
        runCatching { LocalDateTime.parse(file.exportedAt) }
            .onFailure { return BackupValidation.Failed("导出时间格式有误") }

        validateSettings(file.settings)?.let { return BackupValidation.Failed(it) }

        // 状态
        val statusIds = mutableSetOf<String>()
        for (st in file.statuses) {
            if (st.id.isBlank()) return BackupValidation.Failed("状态 id 不能为空")
            if (st.name.isBlank()) return BackupValidation.Failed("状态名称不能为空：${st.id}")
            if (st.shortLabel.isBlank()) return BackupValidation.Failed("状态简称不能为空：${st.name}")
            if (!statusIds.add(st.id)) return BackupValidation.Failed("状态 id 重复：${st.id}")
            if (runCatching { parseStatus(st) }.isFailure) {
                return BackupValidation.Failed("状态记录格式有误：${st.name}")
            }
        }
        val builtInIds = ShiftStatus.BUILT_INS.map { it.id }.toSet()
        val knownStatusIds = builtInIds + statusIds

        // 安排：同一天可有多条记录，但同一状态一天只允许一条
        val shiftKeys = mutableSetOf<Pair<LocalDate, String>>()
        for (s in file.shifts) {
            val shift = runCatching { parseShift(s) }.getOrNull()
                ?: return BackupValidation.Failed("记录格式有误：${s.date}")
            if (!shiftKeys.add(shift.date to shift.statusId)) {
                return BackupValidation.Failed("同一天同一状态重复：${s.date}")
            }
            if (shift.statusId !in knownStatusIds) {
                return BackupValidation.Failed("记录引用了不存在的状态：${shift.statusId}")
            }
        }

        // 导入历史
        for (r in file.importRecords) {
            val record = runCatching { parseRecord(r) }.getOrNull()
                ?: return BackupValidation.Failed("导入历史格式有误：${r.importedAt}")
            if (record.targetMonth !in 1..12) {
                return BackupValidation.Failed("导入历史目标月份非法：${record.targetMonth}")
            }
            if (record.textMonth != null && record.textMonth !in 1..12) {
                return BackupValidation.Failed("导入历史文本月份非法：${record.textMonth}")
            }
            if (record.rawText.length > 500_000) {
                return BackupValidation.Failed("导入历史原文过长")
            }
            if (record.successCount < 0 || record.warningCount < 0 ||
                record.errorCount < 0 || record.conflictCount < 0
            ) {
                return BackupValidation.Failed("导入历史统计字段非法")
            }
        }
        // 倒数日 / 纪念日
        if (file.specialDates.size > 1000) {
            return BackupValidation.Failed("倒数日与纪念日数量过多")
        }
        val specialKeys = mutableSetOf<Triple<String, LocalDate, String>>()
        for (item in file.specialDates) {
            if (item.title.isBlank() || item.title.length > 80) {
                return BackupValidation.Failed("倒数日标题非法")
            }
            if (item.kind !in SPECIAL_DATE_KINDS) {
                return BackupValidation.Failed("倒数日类型非法：${item.kind}")
            }
            val date = runCatching { LocalDate.parse(item.date) }.getOrNull()
                ?: return BackupValidation.Failed("倒数日日期格式有误：${item.date}")
            if (!specialKeys.add(Triple(item.title, date, item.kind))) {
                return BackupValidation.Failed("倒数日重复：${item.title}")
            }
        }
        // 每日备注
        if (file.dayNotes.size > 5000) {
            return BackupValidation.Failed("备注数量过多")
        }
        val noteDates = mutableSetOf<LocalDate>()
        for (note in file.dayNotes) {
            val date = runCatching { LocalDate.parse(note.date) }.getOrNull()
                ?: return BackupValidation.Failed("备注日期格式有误：${note.date}")
            if (!noteDates.add(date)) return BackupValidation.Failed("备注日期重复：${note.date}")
            if (note.note.length > 10_000) return BackupValidation.Failed("备注内容过长")
        }
        return BackupValidation.Ok(file)
    }

    private fun validateSettings(s: BackupSettings): String? {
        runCatching { ThemeMode.valueOf(s.themeMode) }
            .onFailure { return "设置中的主题模式非法" }
        runCatching { ThemeStyle.valueOf(s.themeStyle) }
            .onFailure { return "设置中的主题风格非法" }
        runCatching { AccentColor.valueOf(s.accentColor) }
            .onFailure { return "设置中的主题主色非法" }
        if (s.customAccentColor !in 0xFF000000L..0xFFFFFFFFL) {
            return "设置中的自定义主题色非法"
        }
        if (AppearanceScale.parseFont(s.fontScale) == null) return "设置中的字体大小非法"
        if (AppearanceScale.parseSpacing(s.spacing) == null) return "设置中的间距非法"
        if (AppearanceScale.parseCorner(s.corner) == null) return "设置中的圆角非法"
        runCatching { CalendarViewMode.valueOf(s.calendarViewMode) }
            .onFailure { return "设置中的日历视图非法" }
        if (s.dateOrigin != "NETWORK" && s.dateOrigin != "DEVICE") {
            return "设置中的日期来源非法"
        }
        s.deepSeekApiKey?.let { key ->
            if (key.length > 512) return "设置中的 API Key 过长"
            if (key.any { it == '\n' || it == '\r' }) {
                return "设置中的 API Key 格式非法"
            }
        }
        return null
    }

    fun parseShift(b: BackupShift): Shift = Shift(
        date = LocalDate.parse(b.date),
        statusId = b.statusId,
        startTime = b.startTime?.let { LocalTime.parse(it) },
        endTime = b.endTime?.let { LocalTime.parse(it) },
        source = ShiftSource.valueOf(b.source),
        updatedAt = b.updatedAt,
    )

    fun parseStatus(b: BackupStatus): ShiftStatus = ShiftStatus(
        id = b.id,
        name = b.name,
        shortLabel = b.shortLabel,
        colorArgb = b.colorArgb,
        requiresTime = b.requiresTime,
        // 是否内置只由 id 决定，不信任文件里的 builtIn 字段：
        // 否则被改过的备份能把自定义状态伪装成内置，导致永远删不掉。
        builtIn = ShiftStatus.isBuiltInId(b.id),
        sortOrder = b.sortOrder,
    )

    fun parseRecord(b: BackupImportRecord): ImportRecordEntity = ImportRecordEntity(
        id = b.id,
        importedAt = LocalDateTime.parse(b.importedAt),
        targetYear = b.targetYear,
        targetMonth = b.targetMonth,
        textMonth = b.textMonth,
        successCount = b.successCount,
        warningCount = b.warningCount,
        errorCount = b.errorCount,
        conflictCount = b.conflictCount,
        dateOrigin = b.dateOrigin,
        compat = b.compat,
        rawText = b.rawText,
    )

    fun parseSpecialDate(b: BackupSpecialDate): SpecialDateEntity = SpecialDateEntity(
        id = b.id,
        title = b.title.trim(),
        date = LocalDate.parse(b.date),
        kind = b.kind,
        repeatYearly = b.repeatYearly,
        createdAt = b.createdAt,
    )

    fun parseNote(b: BackupNote): DayNoteEntity = DayNoteEntity(
        date = LocalDate.parse(b.date),
        note = b.note,
        updatedAt = b.updatedAt,
    )

    private val SPECIAL_DATE_KINDS = setOf("COUNTDOWN", "ANNIVERSARY", "BIRTHDAY")
}
