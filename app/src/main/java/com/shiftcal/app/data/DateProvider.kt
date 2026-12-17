package com.shiftcal.app.data

import com.shiftcal.app.domain.model.DateOrigin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** 校准日期结果。 */
data class DateCalibration(
    val date: LocalDate,
    val origin: DateOrigin,
    val sourceLabel: String,
)

/**
 * 日期校准。
 *
 * 打开导入页时优先通过 HTTPS 日期接口获取校准日期，**不上传文本内容**；
 * 失败则回退本机日期，并显示「当前日期来源：网络/本机」。
 *
 * 源的选择依据（调研结论）：worldtimeapi.org 已停服；CDN 缓存会让 `Date` 响应头滞后数十秒至数分钟，
 * 因此优先使用动态生成的毫秒级接口，`Date` 头只作兜底。
 */
class DateProvider {

    private data class Source(val name: String, val url: String, val kind: Kind)
    private enum class Kind { JSON_MILLIS, TRACE_TS, DATE_HEADER }

    private val sources = listOf(
        Source("淘宝毫秒时间戳", "https://acs.m.taobao.com/gw/mtop.common.getTimestamp/", Kind.JSON_MILLIS),
        Source("Cloudflare trace", "https://www.cloudflare.com/cdn-cgi/trace", Kind.TRACE_TS),
        Source("Microsoft Date 头", "https://www.microsoft.com", Kind.DATE_HEADER),
    )

    /** 多个入口可能同时触发校准，串行化避免重复请求与超时叠加。 */
    private val mutex = Mutex()

    suspend fun calibrate(): DateCalibration = mutex.withLock {
        withContext(Dispatchers.IO) {
            for (source in sources) {
                // runInterruptible：超时取消时中断阻塞的 socket 读取，避免请求继续占用线程
                val date = withTimeoutOrNull(TIMEOUT_MS) {
                    runInterruptible { fetch(source) }
                }
                if (date != null) {
                    return@withContext DateCalibration(date, DateOrigin.NETWORK, "网络（${source.name}）")
                }
            }
            DateCalibration(LocalDate.now(), DateOrigin.DEVICE, "本机")
        }
    }

    private fun fetch(source: Source): LocalDate? = try {
        val conn = (URL(source.url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS.toInt()
            readTimeout = TIMEOUT_MS.toInt()
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "ShiftCal/1.0")
            setRequestProperty("Accept", "*/*")
            // 尽量绕过缓存
            setRequestProperty("Cache-Control", "no-cache")
        }
        conn.use {
            if (conn.responseCode !in 200..299) return null
            when (source.kind) {
                Kind.JSON_MILLIS -> {
                    val body = conn.inputStream.bufferedReader().readText()
                    val millis = Regex(""""t"\s*:\s*"?(\d{10,13})"?""").find(body)?.groupValues?.get(1)?.toLong()
                        ?: return null
                    val normalized = if (millis < 10_000_000_000L) millis * 1000 else millis
                    millisToLocalDate(normalized)
                }
                Kind.TRACE_TS -> {
                    val body = conn.inputStream.bufferedReader().readText()
                    val ts = Regex("""ts=([\d.]+)""").find(body)?.groupValues?.get(1)?.toDouble()
                        ?: return null
                    millisToLocalDate((ts * 1000).toLong())
                }
                Kind.DATE_HEADER -> {
                    val header = conn.getHeaderField("Date") ?: return null
                    ZonedDateTime.parse(header, DateTimeFormatter.RFC_1123_DATE_TIME).toLocalDate()
                }
            }
        }
    } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
        throw e
    } catch (e: Exception) {
        null
    }

    /**
     * 把毫秒时间戳按本地时区转为日期。
     */
    private inline fun <T> HttpURLConnection.use(block: () -> T): T = try {
        block()
    } finally {
        disconnect()
    }

    companion object {
        private const val TIMEOUT_MS = 6_000L

        /** 把毫秒时间戳按本地时区转为日期。 */
        fun millisToLocalDate(millis: Long): LocalDate =
            java.time.Instant.ofEpochMilli(millis)
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalDate()
    }
}
