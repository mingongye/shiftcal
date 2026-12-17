package com.shiftcal.app.data

import com.shiftcal.app.domain.model.Shift
import com.shiftcal.app.domain.model.ShiftSource
import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.domain.model.toHourMinute
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** 解析出的一个 ICS 日程。 */
data class IcsEvent(
    val summary: String,
    val description: String,
    val date: LocalDate,
    val startTime: LocalTime?,
    val endTime: LocalTime?,
    val allDay: Boolean,
)

/** ICS 转班表结果。 */
data class IcsImportResult(
    val shifts: List<Shift>,
    val skipped: Int,
)

/** 简单的 ICS 导入导出，与系统日历互通。 */
object IcsCodec {
    private val UTC_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
    private val LOCAL_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
    private val DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd")

    fun buildIcs(shifts: List<Shift>, statuses: List<ShiftStatus>): String {
        val statusById = statuses.associateBy { it.id }
        val stamp = LocalDateTime.now(ZoneOffset.UTC).format(UTC_FORMAT)
        val sb = StringBuilder()
        sb.append("BEGIN:VCALENDAR\r\n")
        sb.append("VERSION:2.0\r\n")
        sb.append("PRODID:-//ShiftCal//ShiftCal//CN\r\n")
        sb.append("CALSCALE:GREGORIAN\r\n")
        sb.append("METHOD:PUBLISH\r\n")
        for (shift in shifts.sortedWith(compareBy({ it.date }, { it.statusId }))) {
            val status = statusById[shift.statusId] ?: ShiftStatus.fallback(shift.statusId)
            val timeRange = shift.timeRangeText()
            sb.append("BEGIN:VEVENT\r\n")
            sb.append("UID:shiftcal-${shift.date}-${escape(shift.statusId)}@shiftcal.local\r\n")
            sb.append("DTSTAMP:$stamp\r\n")
            if (status.requiresTime && shift.startTime != null && shift.endTime != null) {
                sb.append("DTSTART:")
                    .append(shift.date.atTime(shift.startTime).format(LOCAL_FORMAT)).append("\r\n")
                sb.append("DTEND:")
                    .append(shift.date.atTime(shift.endTime).format(LOCAL_FORMAT)).append("\r\n")
            } else {
                sb.append("DTSTART;VALUE=DATE:")
                    .append(shift.date.format(DATE_FORMAT)).append("\r\n")
                sb.append("DTEND;VALUE=DATE:")
                    .append(shift.date.plusDays(1).format(DATE_FORMAT)).append("\r\n")
            }
            sb.append("SUMMARY:").append(escape(status.name)).append("\r\n")
            sb.append("DESCRIPTION:")
                .append(escape(if (timeRange.isNotEmpty()) "${status.name} $timeRange" else status.name))
                .append("\r\n")
            sb.append("END:VEVENT\r\n")
        }
        sb.append("END:VCALENDAR\r\n")
        return sb.toString()
    }

    /** 解析 ICS 中的 VEVENT。解析失败或非事件的块会被跳过。 */
    fun parseIcs(text: String): List<IcsEvent> {
        val lines = unfold(text)
        val events = mutableListOf<IcsEvent>()
        var inEvent = false
        var summary = ""
        var description = ""
        var start: IcsDateTime? = null
        var end: IcsDateTime? = null
        fun reset() {
            inEvent = false
            summary = ""
            description = ""
            start = null
            end = null
        }
        for (raw in lines) {
            val line = raw.trimEnd('\r')
            if (line.equals("BEGIN:VEVENT", ignoreCase = true)) {
                reset()
                inEvent = true
                continue
            }
            if (line.equals("END:VEVENT", ignoreCase = true)) {
                if (inEvent && start != null) {
                    events += IcsEvent(
                        summary = unescape(summary),
                        description = unescape(description),
                        date = start!!.date,
                        startTime = start!!.time,
                        endTime = end?.time,
                        allDay = start!!.allDay,
                    )
                }
                reset()
                continue
            }
            if (!inEvent) continue
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            val key = line.substring(0, colon).substringBefore(';').uppercase()
            val value = line.substring(colon + 1)
            when (key) {
                "SUMMARY" -> summary = value
                "DESCRIPTION" -> description = value
                "DTSTART" -> start = parseDateTime(line, value)
                "DTEND" -> end = parseDateTime(line, value)
            }
        }
        return events
    }

    /**
     * 把 ICS 事件转换为班表状态。
     * 匹配规则：按状态名称/简称在标题或描述中出现匹配；匹配不到时跳过分。
     * 需要时间段的状态若事件没有时间，也会跳过。
     */
    fun toShifts(events: List<IcsEvent>, statuses: List<ShiftStatus>): IcsImportResult {
        val sorted = statuses.sortedByDescending { it.name.length }
        val byKey = mutableMapOf<Pair<LocalDate, String>, Shift>()
        var skipped = 0
        for (event in events) {
            val text = "${event.summary} ${event.description}"
            val status = sorted.firstOrNull { st ->
                text.contains(st.name, ignoreCase = true) ||
                    (st.shortLabel.length >= 1 && text.contains(st.shortLabel, ignoreCase = true))
            }
            if (status == null) {
                skipped++
                continue
            }
            val needsTime = status.requiresTime
            if (needsTime && (event.startTime == null || event.endTime == null ||
                    !event.endTime.isAfter(event.startTime))
            ) {
                skipped++
                continue
            }
            val shift = Shift(
                date = event.date,
                statusId = status.id,
                startTime = if (needsTime) event.startTime else null,
                endTime = if (needsTime) event.endTime else null,
                source = ShiftSource.IMPORT,
            )
            byKey[event.date to status.id] = shift
        }
        return IcsImportResult(byKey.values.toList(), skipped)
    }

    private data class IcsDateTime(val date: LocalDate, val time: LocalTime?, val allDay: Boolean)

    private fun parseDateTime(line: String, value: String): IcsDateTime? {
        val raw = value.trim()
        if (raw.length == 8) {
            val date = runCatching { LocalDate.parse(raw, DATE_FORMAT) }.getOrNull() ?: return null
            return IcsDateTime(date, null, true)
        }
        val clean = raw.removeSuffix("Z")
        if (clean.length < 13) return null
        val parsed = runCatching { LocalDateTime.parse(clean, LOCAL_FORMAT) }.getOrNull() ?: return null
        return IcsDateTime(parsed.toLocalDate(), parsed.toLocalTime(), false)
    }

    private fun unfold(text: String): List<String> {
        val result = mutableListOf<String>()
        for (raw in text.replace("\r\n", "\n").replace('\r', '\n').split('\n')) {
            if ((raw.startsWith(' ') || raw.startsWith('\t')) && result.isNotEmpty()) {
                result[result.lastIndex] = result.last() + raw.drop(1)
            } else {
                result += raw
            }
        }
        return result
    }

    private fun escape(value: String): String = buildString {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                ',' -> append("\\,")
                ';' -> append("\\;")
                '\n' -> append("\\n")
                else -> append(ch)
            }
        }
    }

    private fun unescape(value: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                when (val next = value[i + 1]) {
                    'n', 'N' -> { sb.append('\n'); i += 2 }
                    '\\', ',', ';' -> { sb.append(next); i += 2 }
                    else -> { sb.append(next); i += 2 }
                }
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }
}
