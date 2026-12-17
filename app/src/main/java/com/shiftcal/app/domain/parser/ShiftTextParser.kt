package com.shiftcal.app.domain.parser

import com.shiftcal.app.domain.model.ShiftStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/**
 * 文本解析器。
 *
 * 每行一条：`月/日 周几 内容`。
 * 内容支持 `休`/`休息`/`休息日` 或 `HH:mm-HH:mm`；不支持一天多班次、跨天班次。
 *
 * 兼容模式（默认开启）会容忍：首尾空格与空行、全角/半角冒号、`-`/`~`/`至` 连接符、
 * 周几缺失或不规范、`12/1` `12/01` `12-1` `12.1` 日期写法、行尾多余文字。
 * 关闭兼容模式后按严格格式解析。
 */
object ShiftTextParser {

    private const val REASON_DATE = "日期无法识别"
    private const val REASON_CONTENT = "内容无法识别（需为「休」或时间段）"
    private const val REASON_MULTI_SHIFT = "一天多条记录，暂不支持"
    private const val REASON_CROSS_DAY = "结束时间不晚于开始时间，跨天记录暂不支持"
    private const val REASON_DAY_NOT_EXIST = "目标月不存在该日期"
    private const val REASON_STRICT = "不符合严格格式（月/日 周几 内容）"

    // 兼容模式：日期分隔符允许 / . -
    private val DATE_COMPAT = Regex("""^\s*(\d{1,2})\s*[/\.\-]\s*(\d{1,2})(?![0-9])""")

    // 严格模式：仅允许 M/D 且必须后接空白
    private val DATE_STRICT = Regex("""^(\d{1,2})/(\d{1,2})\s+""")

    // 星期 token：周/星期/礼拜/週 + 一二三四五六日天 或 1-7
    private val WEEKDAY = Regex("""(?:周|星期|礼拜|週)\s*([一二三四五六日天1-7])""")

    // 时间段：HH:mm 连接符 - ~ 至（兼容模式允许空格与全角冒号）
    private val TIME_COMPAT = Regex(
        """(\d{1,2})\s*[:：]\s*(\d{2})\s*(?:-|~|～|至)\s*(\d{1,2})\s*[:：]\s*(\d{2})"""
    )
    private val TIME_STRICT = Regex("""(\d{2}):(\d{2})-(\d{2}):(\d{2})""")

    private val REST_WORDS = listOf("休息日", "休息", "休")

    // 三行块格式：日期行（可含年份，可写 12月1日 / 2026-12-01 / 12/1）
    private val DATE_BLOCK_CN = Regex(
        """^\s*(?:(\d{4})\s*年\s*)?(\d{1,2})\s*月\s*(\d{1,2})\s*[日号]?\s*$"""
    )
    private val DATE_BLOCK_NUM = Regex(
        """^\s*(?:(\d{4})\s*[/\.\-]\s*)?(\d{1,2})\s*[/\.\-]\s*(\d{1,2})\s*$"""
    )
    private val WEEKDAY_ONLY = Regex(
        """^\s*(?:周|星期|礼拜|週)\s*([一二三四五六日天1-7])\s*$"""
    )

    private val WEEKDAY_MAP = mapOf(
        "一" to DayOfWeek.MONDAY,
        "二" to DayOfWeek.TUESDAY,
        "三" to DayOfWeek.WEDNESDAY,
        "四" to DayOfWeek.THURSDAY,
        "五" to DayOfWeek.FRIDAY,
        "六" to DayOfWeek.SATURDAY,
        "日" to DayOfWeek.SUNDAY,
        "天" to DayOfWeek.SUNDAY,
        "1" to DayOfWeek.MONDAY,
        "2" to DayOfWeek.TUESDAY,
        "3" to DayOfWeek.WEDNESDAY,
        "4" to DayOfWeek.THURSDAY,
        "5" to DayOfWeek.FRIDAY,
        "6" to DayOfWeek.SATURDAY,
        "7" to DayOfWeek.SUNDAY,
    )

    fun weekdayName(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "周一"
        DayOfWeek.TUESDAY -> "周二"
        DayOfWeek.WEDNESDAY -> "周三"
        DayOfWeek.THURSDAY -> "周四"
        DayOfWeek.FRIDAY -> "周五"
        DayOfWeek.SATURDAY -> "周六"
        DayOfWeek.SUNDAY -> "周日"
    }

    /**
     * 解析整段文本。
     *
     * @param target 目标年月；日期以「目标年月月份 + 文本日」生成并校验合法性
     */
    fun parse(text: String, target: YearMonth, compat: Boolean): ParseResult {
        val entries = text.split("\n")
            .mapIndexedNotNull { index, raw -> if (raw.isBlank()) null else index to raw }
        val parsed = mutableListOf<ParsedLine>()

        var i = 0
        while (i < entries.size) {
            val (index, rawLine) = entries[i]
            val lineNo = index + 1
            val dateOnly = parseDateOnlyLine(normalize(rawLine))
            if (dateOnly != null) {
                val weekdayEntry = entries.getOrNull(i + 1)
                val statusEntry = entries.getOrNull(i + 2)
                val weekdayMatch = weekdayEntry?.second
                    ?.let { WEEKDAY_ONLY.matchEntire(normalize(it)) }
                if (weekdayEntry != null && weekdayMatch != null && statusEntry != null) {
                    parsed += parseBlock(
                        lineNo = lineNo,
                        dateRaw = rawLine,
                        weekdayRaw = weekdayEntry.second,
                        statusRaw = statusEntry.second,
                        dateOnly = dateOnly,
                        weekdayChar = weekdayMatch.groupValues[1],
                        dayIsTextWeekday = WEEKDAY_ONLY.matches(normalize(weekdayEntry.second)) &&
                            weekdayEntry.second.isNotBlank(),
                        target = target,
                    )
                    i += 3
                    continue
                }
                parsed += errorLine(
                    lineNo,
                    rawLine,
                    "日期行后需要连续两行：星期、状态",
                    dateOnly.month,
                    dateOnly.day,
                )
                i += 1
                continue
            }
            if (WEEKDAY_ONLY.matches(normalize(rawLine))) {
                parsed += errorLine(lineNo, rawLine, "星期行前缺少日期行")
                i += 1
                continue
            }
            parsed += if (compat) {
                parseCompat(lineNo, rawLine, target)
            } else {
                parseStrict(lineNo, rawLine, target)
            }
            i += 1
        }

        markConflicts(parsed)
        val textMonth = detectTextMonth(parsed)
        val textYear = detectTextYear(parsed)
        return ParseResult(
            lines = parsed,
            target = target,
            textMonth = textMonth,
            compat = compat,
            textYear = textYear,
        )
    }

    private data class DateOnlyLine(val year: Int?, val month: Int, val day: Int)

    private fun parseDateOnlyLine(line: String): DateOnlyLine? {
        DATE_BLOCK_CN.matchEntire(line)?.let { match ->
            return DateOnlyLine(
                year = match.groupValues[1].takeIf { it.isNotEmpty() }?.toInt(),
                month = match.groupValues[2].toInt(),
                day = match.groupValues[3].toInt(),
            )
        }
        DATE_BLOCK_NUM.matchEntire(line)?.let { match ->
            return DateOnlyLine(
                year = match.groupValues[1].takeIf { it.isNotEmpty() }?.toInt(),
                month = match.groupValues[2].toInt(),
                day = match.groupValues[3].toInt(),
            )
        }
        return null
    }

    /**
     * 三行块格式：日期 / 星期 / 状态。
     * 状态可以为任意名称，并可在同一行附带时间段；未知状态留给 ImportStatusResolver 匹配或新建。
     */
    private fun parseBlock(
        lineNo: Int,
        dateRaw: String,
        weekdayRaw: String,
        statusRaw: String,
        dateOnly: DateOnlyLine,
        weekdayChar: String,
        dayIsTextWeekday: Boolean,
        target: YearMonth,
    ): ParsedLine {
        val raw = listOf(dateRaw.trim(), weekdayRaw.trim(), statusRaw.trim())
            .joinToString(" / ")
        val month = dateOnly.month
        val day = dateOnly.day
        if (month !in 1..12) {
            return errorLine(lineNo, raw, REASON_DATE, month, day).copy(textYear = dateOnly.year)
        }
        val monthForDate = YearMonth.of(dateOnly.year ?: target.year, month)
        if (day !in 1..monthForDate.lengthOfMonth()) {
            return errorLine(lineNo, raw, REASON_DAY_NOT_EXIST, month, day)
                .copy(textYear = dateOnly.year, weekdayToken = weekdayChar)
        }
        val date = monthForDate.atDay(day)
        val statusText = normalize(statusRaw)
        if (statusText.isEmpty()) {
            return errorLine(lineNo, raw, "状态不能为空", month, day)
                .copy(date = date, textYear = dateOnly.year, weekdayToken = weekdayChar)
        }

        val times = TIME_COMPAT.findAll(statusText).toList()
        if (times.size > 1) {
            return errorLine(lineNo, raw, REASON_MULTI_SHIFT, month, day)
                .copy(date = date, textYear = dateOnly.year, weekdayToken = weekdayChar)
        }

        var start: LocalTime? = null
        var end: LocalTime? = null
        var statusId: String? = null
        var statusName: String
        if (times.size == 1) {
            val m = times.first()
            val sh = m.groupValues[1].toInt()
            val sm = m.groupValues[2].toInt()
            val eh = m.groupValues[3].toInt()
            val em = m.groupValues[4].toInt()
            if (sh !in 0..23 || sm !in 0..59 || eh !in 0..23 || em !in 0..59) {
                return errorLine(lineNo, raw, REASON_CONTENT, month, day)
                    .copy(date = date, textYear = dateOnly.year, weekdayToken = weekdayChar)
            }
            start = LocalTime.of(sh, sm)
            end = LocalTime.of(eh, em)
            if (!end.isAfter(start)) {
                return errorLine(lineNo, raw, REASON_CROSS_DAY, month, day)
                    .copy(date = date, textYear = dateOnly.year, weekdayToken = weekdayChar)
            }
            val name = statusText.removeRange(m.range.first, m.range.last + 1)
                .trim()
                .trim('，', ',', ';', '；', '/', '|')
                .trim()
            if (name.isEmpty()) {
                statusId = ShiftStatus.WORK_ID
                statusName = "上班"
            } else {
                statusName = name
            }
        } else {
            val name = statusText.trim().trim('，', ',', ';', '；')
            if (name in REST_WORDS) {
                statusId = ShiftStatus.REST_ID
            }
            statusName = name
        }
        if (statusName.isBlank()) {
            return errorLine(lineNo, raw, REASON_CONTENT, month, day)
                .copy(date = date, textYear = dateOnly.year, weekdayToken = weekdayChar)
        }

        val expected = WEEKDAY_MAP[weekdayChar]
        val mismatch = dayIsTextWeekday && expected != null && expected != date.dayOfWeek
        return ParsedLine(
            lineNo = lineNo,
            raw = raw,
            status = if (mismatch) ParseStatus.WARNING else ParseStatus.OK,
            date = date,
            textMonth = month,
            textDay = day,
            weekdayToken = weekdayChar,
            statusId = statusId,
            statusName = statusName,
            startTime = start,
            endTime = end,
            reason = if (mismatch) {
                "文本为${weekdayChar}，实际为${weekdayName(date.dayOfWeek)}"
            } else null,
            textYear = dateOnly.year,
        )
    }

    // ---------------- 兼容模式 ----------------

    private fun parseCompat(lineNo: Int, rawLine: String, target: YearMonth): ParsedLine {
        val normalized = normalize(rawLine)
        val dateMatch = DATE_COMPAT.find(normalized)
            ?: return errorLine(lineNo, rawLine, REASON_DATE)

        val textMonth = dateMatch.groupValues[1].toInt()
        val textDay = dateMatch.groupValues[2].toInt()
        if (textMonth !in 1..12) return errorLine(lineNo, rawLine, REASON_DATE)

        val remainder = normalized.substring(dateMatch.range.last + 1)
        val weekdayToken = WEEKDAY.find(remainder)?.groupValues?.get(1)
        val expectedWeekday = weekdayToken?.let { WEEKDAY_MAP[it] }

        val times = TIME_COMPAT.findAll(remainder).toList()
        if (times.size > 1) {
            return errorLine(lineNo, rawLine, REASON_MULTI_SHIFT, textMonth, textDay)
        }

        var statusId: String
        var start: LocalTime? = null
        var end: LocalTime? = null
        if (times.size == 1) {
            val m = times.first()
            val sh = m.groupValues[1].toInt()
            val sm = m.groupValues[2].toInt()
            val eh = m.groupValues[3].toInt()
            val em = m.groupValues[4].toInt()
            if (sh !in 0..23 || sm !in 0..59 || eh !in 0..23 || em !in 0..59) {
                return errorLine(lineNo, rawLine, REASON_CONTENT, textMonth, textDay)
            }
            start = LocalTime.of(sh, sm)
            end = LocalTime.of(eh, em)
            if (!end.isAfter(start)) {
                return errorLine(lineNo, rawLine, REASON_CROSS_DAY, textMonth, textDay)
            }
            statusId = ShiftStatus.WORK_ID
        } else {
            val restHit = REST_WORDS.any { remainder.contains(it) }
            if (!restHit) return errorLine(lineNo, rawLine, REASON_CONTENT, textMonth, textDay)
            statusId = ShiftStatus.REST_ID
        }

        if (textDay !in 1..target.lengthOfMonth()) {
            return errorLine(lineNo, rawLine, REASON_DAY_NOT_EXIST, textMonth, textDay)
        }
        val date = target.atDay(textDay)

        val mismatch = expectedWeekday != null && expectedWeekday != date.dayOfWeek
        return ParsedLine(
            lineNo = lineNo,
            raw = rawLine,
            status = if (mismatch) ParseStatus.WARNING else ParseStatus.OK,
            date = date,
            textMonth = textMonth,
            textDay = textDay,
            weekdayToken = weekdayToken,
            statusId = statusId,
            startTime = start,
            endTime = end,
            reason = if (mismatch) {
                "文本为${weekdayToken}，实际为${weekdayName(date.dayOfWeek)}"
            } else null,
        )
    }

    // ---------------- 严格模式 ----------------

    private val STRICT_WHOLE = Regex(
        """^(\d{1,2})/(\d{1,2})\s+(?:周|星期|礼拜)([一二三四五六日天])\s+(.+)$"""
    )

    private fun parseStrict(lineNo: Int, rawLine: String, target: YearMonth): ParsedLine {
        val trimmed = rawLine.trim()
        if (!DATE_STRICT.containsMatchIn(trimmed)) {
            return errorLine(lineNo, rawLine, REASON_STRICT)
        }
        val whole = STRICT_WHOLE.matchEntire(trimmed)
            ?: return errorLine(lineNo, rawLine, REASON_STRICT)

        val textMonth = whole.groupValues[1].toInt()
        val textDay = whole.groupValues[2].toInt()
        val weekdayChar = whole.groupValues[3]
        val content = whole.groupValues[4].trim()

        if (textMonth !in 1..12) return errorLine(lineNo, rawLine, REASON_DATE)

        var statusId: String
        var start: LocalTime? = null
        var end: LocalTime? = null
        val timeMatch = TIME_STRICT.matchEntire(content)
        if (timeMatch != null) {
            val sh = timeMatch.groupValues[1].toInt()
            val sm = timeMatch.groupValues[2].toInt()
            val eh = timeMatch.groupValues[3].toInt()
            val em = timeMatch.groupValues[4].toInt()
            if (sh !in 0..23 || sm !in 0..59 || eh !in 0..23 || em !in 0..59) {
                return errorLine(lineNo, rawLine, REASON_CONTENT)
            }
            start = LocalTime.of(sh, sm)
            end = LocalTime.of(eh, em)
            if (!end.isAfter(start)) return errorLine(lineNo, rawLine, REASON_CROSS_DAY)
            statusId = ShiftStatus.WORK_ID
        } else if (REST_WORDS.contains(content)) {
            statusId = ShiftStatus.REST_ID
        } else {
            return errorLine(lineNo, rawLine, REASON_CONTENT)
        }

        if (textDay !in 1..target.lengthOfMonth()) {
            return errorLine(lineNo, rawLine, REASON_DAY_NOT_EXIST, textMonth, textDay)
        }
        val date = target.atDay(textDay)
        val expected = WEEKDAY_MAP[weekdayChar]
        val mismatch = expected != null && expected != date.dayOfWeek

        return ParsedLine(
            lineNo = lineNo,
            raw = rawLine,
            status = if (mismatch) ParseStatus.WARNING else ParseStatus.OK,
            date = date,
            textMonth = textMonth,
            textDay = textDay,
            weekdayToken = weekdayChar,
            statusId = statusId,
            startTime = start,
            endTime = end,
            reason = if (mismatch) {
                "文本为${weekdayChar}，实际为${weekdayName(date.dayOfWeek)}"
            } else null,
        )
    }

    // ---------------- 辅助 ----------------

    private fun normalize(raw: String): String = raw
        .replace('\u3000', ' ')       // 全角空格
        .replace('：', ':')           // 全角冒号
        .replace('～', '~')           // 全角波浪
        .replace('－', '-')           // 全角连字符
        .replace('–', '-')           // en dash
        .replace('—', '-')           // em dash
        .trim()

    private fun errorLine(
        lineNo: Int,
        raw: String,
        reason: String,
        textMonth: Int? = null,
        textDay: Int? = null,
    ) = ParsedLine(
        lineNo = lineNo,
        raw = raw,
        status = ParseStatus.ERROR,
        textMonth = textMonth,
        textDay = textDay,
        reason = reason,
    )

    /** 同一天出现多条可导入行时全部标记冲突，并给出原因。 */
    private fun markConflicts(lines: MutableList<ParsedLine>) {
        val byDate = lines.filter { it.date != null && it.status != ParseStatus.ERROR }
            .groupBy { it.date!! }
        val indexByLineNo = lines.withIndex().associate { it.value.lineNo to it.index }
        var groupId = 1
        byDate.forEach { (date, group) ->
            if (group.size < 2) return@forEach
            val lineNos = group.map { it.lineNo }.sorted()
            val current = groupId++
            group.forEach { line ->
                val idx = indexByLineNo[line.lineNo] ?: return@forEach
                if (idx >= 0) {
                    val others = lineNos.filter { it != line.lineNo }
                    lines[idx] = line.copy(
                        status = ParseStatus.CONFLICT,
                        conflictGroup = current,
                        reason = "与第 ${others.joinToString("、")} 行同为 ${date.monthValue}/${date.dayOfMonth}",
                    )
                }
            }
        }
    }

    /** 文本月份：取出现次数最多的月份，并列时取首次出现的。 */
    private fun detectTextMonth(lines: List<ParsedLine>): Int? {
        val months = lines.mapNotNull { it.textMonth }
        if (months.isEmpty()) return null
        val counts = months.groupingBy { it }.eachCount()
        val max = counts.values.max()
        return months.first { counts[it] == max }
    }

    private fun detectTextYear(lines: List<ParsedLine>): Int? {
        val years = lines.mapNotNull { it.textYear }
        if (years.isEmpty()) return null
        val counts = years.groupingBy { it }.eachCount()
        val max = counts.values.max()
        return years.first { counts[it] == max }
    }

    /** 供 UI 展示的日期文本。 */
    fun dateLabel(date: LocalDate): String =
        "${date.monthValue}/${date.dayOfMonth} ${weekdayName(date.dayOfWeek)}"
}
