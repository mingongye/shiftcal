package com.shiftcal.app.data

import android.content.Context
import com.shiftcal.app.domain.calendar.LunarInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

/**
 * 联网获取法定节假日与调休数据。
 *
 * 首选 shuyz.com 的整年节假日 JSON（一次请求即可拿到多个年份），失败时回退到
 * NateScarlet/holiday-cn 的按年 JSON。成功结果缓存到本机，离线时继续使用缓存；
 * 从未联网成功时界面会退回 cn.6tail:lunar 自带的内置数据。
 */
class HolidayRepository(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("holiday_cache", Context.MODE_PRIVATE)
    private val gate = Mutex()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val revisionFlow = MutableStateFlow(0)
    val revision: StateFlow<Int> = revisionFlow.asStateFlow()

    val lastUpdatedAt: Long get() = prefs.getLong(KEY_UPDATED_AT, 0L)

    init {
        loadCache()
    }

    /** 应用启动时调用：成功更新过或在冷却期内则不再请求。 */
    suspend fun refreshIfStale() {
        val now = System.currentTimeMillis()
        if (now - lastUpdatedAt < AUTO_REFRESH_MS) return
        if (now - prefs.getLong(KEY_LAST_ATTEMPT, 0L) < RETRY_COOLDOWN_MS) return
        refresh()
    }

    /** 立即联网更新；返回是否至少有一项成功。 */
    suspend fun refresh(): Boolean = gate.withLock {
        prefs.edit().putLong(KEY_LAST_ATTEMPT, System.currentTimeMillis()).apply()
        withContext(Dispatchers.IO) {
            val fetched = fetchShuyz() ?: fetchHolidayCnYears()
            if (fetched.isNullOrEmpty()) return@withContext false
            val merged = loadCachedMap() + fetched
            saveCache(merged)
            LunarInfo.setRemoteHolidays(merged)
            revisionFlow.value += 1
            true
        }
    }

    private fun loadCache() {
        val map = loadCachedMap()
        if (map.isNotEmpty()) LunarInfo.setRemoteHolidays(map)
    }

    private fun loadCachedMap(): Map<LocalDate, LunarInfo.HolidayInfo> {
        val text = prefs.getString(KEY_CACHE, null) ?: return emptyMap()
        val entries = runCatching {
            json.decodeFromString<List<CachedHoliday>>(text)
        }.getOrNull() ?: return emptyMap()
        return entries.mapNotNull { entry ->
            runCatching { LocalDate.parse(entry.date) }
                .getOrNull()
                ?.let { it to LunarInfo.HolidayInfo(entry.name, entry.isWork) }
        }.toMap()
    }

    private fun saveCache(map: Map<LocalDate, LunarInfo.HolidayInfo>) {
        val entries = map.entries.map {
            CachedHoliday(it.key.toString(), it.value.name, it.value.isWork)
        }
        prefs.edit()
            .putString(KEY_CACHE, json.encodeToString(entries))
            .putLong(KEY_UPDATED_AT, System.currentTimeMillis())
            .apply()
    }

    private fun fetchShuyz(): Map<LocalDate, LunarInfo.HolidayInfo>? {
        val text = fetchText(SHUYZ_URL) ?: return null
        val file = runCatching { json.decodeFromString<ShuyzFile>(text) }.getOrNull() ?: return null
        val result = linkedMapOf<LocalDate, LunarInfo.HolidayInfo>()
        for (holidays in file.years.values) {
            for (holiday in holidays) {
                val start = parseDate(holiday.startDate) ?: continue
                val end = parseDate(holiday.endDate) ?: start
                if (end.isBefore(start)) continue
                var date = start
                var guard = 0
                while (!date.isAfter(end) && guard < 40) {
                    result[date] = LunarInfo.HolidayInfo(holiday.name, isWork = false)
                    date = date.plusDays(1)
                    guard++
                }
                holiday.compDays.forEach { raw ->
                    parseDate(raw)?.let { result[it] = LunarInfo.HolidayInfo(holiday.name, isWork = true) }
                }
            }
        }
        return result.takeIf { it.isNotEmpty() }
    }

    private fun fetchHolidayCnYears(): Map<LocalDate, LunarInfo.HolidayInfo>? {
        val year = LocalDate.now().year
        val result = linkedMapOf<LocalDate, LunarInfo.HolidayInfo>()
        for (targetYear in listOf(year, year + 1)) {
            val text = HOLIDAY_CN_URLS.firstNotNullOfOrNull { template ->
                fetchText(template.replace("{year}", targetYear.toString()))
            } ?: continue
            val file = runCatching { json.decodeFromString<HolidayCnFile>(text) }.getOrNull() ?: continue
            for (day in file.days) {
                val date = parseDate(day.date) ?: continue
                result[date] = LunarInfo.HolidayInfo(day.name, isWork = !day.isOffDay)
            }
        }
        return result.takeIf { it.isNotEmpty() }
    }

    private fun parseDate(raw: String): LocalDate? =
        runCatching { LocalDate.parse(raw) }.getOrNull()

    private fun fetchText(url: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS.toInt()
                readTimeout = TIMEOUT_MS.toInt()
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "ShiftCal/1.0")
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            body.takeIf { it.length in 2..MAX_RESPONSE_CHARS }
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            null
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    @Serializable
    private data class CachedHoliday(
        val date: String,
        val name: String,
        val isWork: Boolean,
    )

    @Serializable
    private data class ShuyzFile(
        @SerialName("Years") val years: Map<String, List<ShuyzHoliday>> = emptyMap(),
    )

    @Serializable
    private data class ShuyzHoliday(
        @SerialName("Name") val name: String = "",
        @SerialName("StartDate") val startDate: String = "",
        @SerialName("EndDate") val endDate: String = "",
        @SerialName("CompDays") val compDays: List<String> = emptyList(),
    )

    @Serializable
    private data class HolidayCnFile(
        val days: List<HolidayCnDay> = emptyList(),
    )

    @Serializable
    private data class HolidayCnDay(
        val name: String = "",
        val date: String = "",
        val isOffDay: Boolean = false,
    )

    private companion object {
        const val KEY_CACHE = "holidays_v1"
        const val KEY_UPDATED_AT = "holidays_updated_at"
        const val KEY_LAST_ATTEMPT = "holidays_last_attempt"
        const val AUTO_REFRESH_MS = 12 * 60 * 60 * 1000L
        const val RETRY_COOLDOWN_MS = 30 * 60 * 1000L
        const val TIMEOUT_MS = 5_000L
        const val MAX_RESPONSE_CHARS = 2_000_000

        const val SHUYZ_URL =
            "https://www.shuyz.com/githubfiles/china-holiday-calender/master/holidayAPI.json"

        val HOLIDAY_CN_URLS = listOf(
            "https://cdn.jsdelivr.net/gh/NateScarlet/holiday-cn@master/{year}.json",
            "https://fastly.jsdelivr.net/gh/NateScarlet/holiday-cn@master/{year}.json",
            "https://raw.githubusercontent.com/NateScarlet/holiday-cn/master/{year}.json",
        )
    }
}
