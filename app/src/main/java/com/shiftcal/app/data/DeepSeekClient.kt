package com.shiftcal.app.data

import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.domain.parser.ParseResult
import com.shiftcal.app.domain.parser.ParseStatus
import com.shiftcal.app.domain.parser.ParsedLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

class DeepSeekException(message: String) : Exception(message)

/**
 * DeepSeek 班表解析。
 *
 * 只把用户在导入页明确输入的文本发送到 DeepSeek；API Key 由用户在本机填写，
 * 不参与备份。解析结果尚未写入数据库，仍会进入现有预览页由用户确认。
 */
class DeepSeekClient {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun parse(
        text: String,
        target: YearMonth,
        statuses: List<ShiftStatus>,
        apiKey: String,
    ): ParseResult {
        val requestBody = buildRequestBody(text, target, statuses)
        val responseBody = withContext(Dispatchers.IO) {
            runInterruptible { post(requestBody, apiKey) }
        }
        return parseModelContent(extractContent(responseBody), target, statuses)
    }

    private fun post(body: String, apiKey: String): String {
        val conn = (URL(API_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val responseBody = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val apiMessage = runCatching {
                    json.parseToJsonElement(responseBody).jsonObject["error"]
                        ?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                val friendly = when (code) {
                    401 -> "API Key 无效或已过期"
                    402 -> "DeepSeek 账户余额不足"
                    429 -> "请求过于频繁或额度不足，请稍后重试"
                    else -> "HTTP $code"
                }
                throw DeepSeekException(
                    if (apiMessage.isNullOrBlank()) friendly else "$friendly：$apiMessage"
                )
            }
            return responseBody
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw e
        } finally {
            conn.disconnect()
        }
    }

    private fun extractContent(responseBody: String): String {
        val root = runCatching { json.parseToJsonElement(responseBody).jsonObject }
            .getOrElse { throw DeepSeekException("DeepSeek 返回了无法解析的数据") }
        val content = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
        if (content.isNullOrBlank()) throw DeepSeekException("DeepSeek 未返回解析结果")
        return content
    }

    private fun buildRequestBody(
        text: String,
        target: YearMonth,
        statuses: List<ShiftStatus>,
    ): String {
        val statusJson = buildJsonArray {
            statuses.forEach { status ->
                addJsonObject {
                    put("id", status.id)
                    put("name", status.name)
                    put("requiresTime", status.requiresTime)
                }
            }
        }
        val systemPrompt = """
            你是班表解析助手。把用户提供的班表文本解析为 JSON，只输出一个 JSON 对象，不要输出 Markdown 代码块或解释。
            输出格式：{"shifts":[{"date":"YYYY-MM-DD","statusId":"状态ID","startTime":"HH:mm"或null,"endTime":"HH:mm"或null,"raw":"原文片段"}]}
            规则：
            1. 目标年月是 ${target.year} 年 ${target.monthValue} 月（${target}）。文本中的日期请转换为 YYYY-MM-DD；只给日时使用目标年月；给出月份时以最接近目标年月的年份为准。
            2. statusId 只能从可用状态列表中选择，不可编造；有明确时间段时优先匹配 requiresTime=true 的状态（如上班），没有时间段的“休/休息/休息日”匹配休息状态；自定义状态按名称匹配。
            3. 状态 requiresTime=true 时必须给出 startTime 和 endTime，格式 HH:mm；不需要时间的状态两个字段填 null。不要输出跨天班次。
            4. 同一天可以有多条不同状态的记录；如果文本中同一天出现相同状态且内容不同，只保留一条最明确的。
            5. 无法确定的记录不要编造，跳过。
            可用状态列表：$statusJson
        """.trimIndent()
        return buildJsonObject {
            put("model", MODEL)
            put("temperature", 0)
            putJsonObject("response_format") { put("type", "json_object") }
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "system")
                    put("content", systemPrompt)
                }
                addJsonObject {
                    put("role", "user")
                    put("content", "班表文本：\n$text")
                }
            }
        }.toString()
    }

    companion object {
        private const val API_URL = "https://api.deepseek.com/chat/completions"
        private const val MODEL = "deepseek-chat"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 90_000
    }
}

/** 把模型返回的 JSON 内容转换为现有预览/导入使用的解析结果。 */
internal fun parseModelContent(
    content: String,
    target: YearMonth,
    statuses: List<ShiftStatus>,
): ParseResult {
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }
    val cleaned = content.trim()
        .removePrefix("```json")
        .removePrefix("```")
        .removeSuffix("```")
        .trim()
    val start = cleaned.indexOf('{')
    val end = cleaned.lastIndexOf('}')
    if (start < 0 || end <= start) throw DeepSeekException("AI 返回内容不是有效的 JSON")
    val root = runCatching {
        json.parseToJsonElement(cleaned.substring(start, end + 1)).jsonObject
    }.getOrElse { throw DeepSeekException("AI 返回内容不是有效的 JSON") }
    val array = root["shifts"] as? JsonArray ?: JsonArray(emptyList())
    val lines = mutableListOf<ParsedLine>()

    array.forEachIndexed { index, element ->
        val item = element as? JsonObject ?: return@forEachIndexed
        val lineNo = index + 1
        val raw = item.str("raw") ?: "AI 解析结果"
        val dateText = item.str("date")
        val date = dateText?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (date == null) {
            lines += errorLine(lineNo, raw, "无法识别日期：${dateText ?: "空"}")
            return@forEachIndexed
        }
        if (date.year != target.year || date.monthValue != target.monthValue) {
            lines += errorLine(lineNo, raw, "日期不在目标月份", date)
            return@forEachIndexed
        }
        val statusId = item.str("statusId")
        val statusName = item.str("statusName")
        val status = statuses.firstOrNull { it.id == statusId }
            ?: statuses.firstOrNull { it.name == statusName }
        if (status == null) {
            lines += errorLine(lineNo, raw, "状态不在现有状态列表中", date)
            return@forEachIndexed
        }
        val startTime = parseTime(item.str("startTime"))
        val endTime = parseTime(item.str("endTime"))
        if (status.requiresTime && (startTime == null || endTime == null)) {
            lines += errorLine(lineNo, raw, "状态「${status.name}」需要完整的时间段", date)
            return@forEachIndexed
        }
        if (startTime != null && endTime != null && !endTime.isAfter(startTime)) {
            lines += errorLine(lineNo, raw, "结束时间不晚于开始时间", date)
            return@forEachIndexed
        }
        lines += ParsedLine(
            lineNo = lineNo,
            raw = raw,
            status = ParseStatus.OK,
            date = date,
            textMonth = date.monthValue,
            textDay = date.dayOfMonth,
            statusId = status.id,
            startTime = if (status.requiresTime) startTime else null,
            endTime = if (status.requiresTime) endTime else null,
        )
    }

    markDuplicateStatusConflicts(lines)
    return ParseResult(
        lines = lines,
        target = target,
        textMonth = target.monthValue,
        compat = true,
    )
}

private fun JsonObject.str(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

private fun parseTime(value: String?): LocalTime? {
    if (value.isNullOrBlank()) return null
    return runCatching { LocalTime.parse(value.trim().replace('：', ':')) }.getOrNull()
}

private fun errorLine(lineNo: Int, raw: String, reason: String, date: LocalDate? = null) =
    ParsedLine(
        lineNo = lineNo,
        raw = raw,
        status = ParseStatus.ERROR,
        date = date,
        textMonth = date?.monthValue,
        textDay = date?.dayOfMonth,
        reason = reason,
    )

private fun markDuplicateStatusConflicts(lines: MutableList<ParsedLine>) {
    val groups = lines
        .filter { it.status == ParseStatus.OK && it.date != null && it.statusId != null }
        .groupBy { it.date!! to it.statusId!! }
    var groupId = lines.size + 1
    groups.values.filter { it.size > 1 }.forEach { group ->
        val current = groupId++
        group.forEach { line ->
            val index = lines.indexOf(line)
            if (index >= 0) {
                lines[index] = line.copy(
                    status = ParseStatus.CONFLICT,
                    conflictGroup = current,
                    reason = "同一天重复出现「${line.statusId}」",
                )
            }
        }
    }
}
