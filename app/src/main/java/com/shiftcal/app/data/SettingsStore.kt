package com.shiftcal.app.data

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import android.content.Context
import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.IOException

/** 主题模式。 */
enum class ThemeMode { LIGHT, DARK, SYSTEM }

/** 主题风格。 */
enum class ThemeStyle(val label: String) {
    DEFAULT("靛蓝"),
    PLAYFUL("活泼"),
    MINIMAL("简约"),
    SKEUOMORPHIC("拟物"),
}

/** 主题主色。DEFAULT 表示跟随当前主题风格的默认配色。 */
enum class AccentColor(val label: String) {
    DEFAULT("风格默认"),
    INDIGO("靛蓝"),
    CORAL("珊瑚"),
    AMBER("琥珀"),
    SAGE("鼠尾草"),
    ROSE("玫瑰"),
    VIOLET("紫罗兰"),
    CUSTOM("自定义"),
}

/** 自定义主题色的默认值，仅在用户选择「自定义」并使用前作为初始颜色。 */
const val DEFAULT_CUSTOM_ACCENT = 0xFF3F6FE0L

/** 月历页显示模式。 */
enum class CalendarViewMode { MONTH, WEEK }

/** 应用设置。 */
data class AppSettings(
    val compatMode: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themeStyle: ThemeStyle = ThemeStyle.DEFAULT,
    val accentColor: AccentColor = AccentColor.DEFAULT,
    val customAccentColor: Long = DEFAULT_CUSTOM_ACCENT,
    val lastDateOrigin: String = "DEVICE",
    /** 字体倍率，范围见 [AppearanceScale]；只影响文字，不影响 dp 尺寸。 */
    val fontScale: Float = AppearanceScale.FONT_DEFAULT,
    /** 界面间距倍率，影响 dp 与控件尺寸，不影响文字。 */
    val spacing: Float = AppearanceScale.SPACING_DEFAULT,
    /** 圆角倍率，与间距解耦。 */
    val corner: Float = AppearanceScale.CORNER_DEFAULT,
    val calendarViewMode: CalendarViewMode = CalendarViewMode.MONTH,
    val showLunar: Boolean = false,
    val weekCompact: Boolean = false,
    /** 顶栏清爽模式：使用低饱和纯色顶栏替代高对比渐变。 */
    val cleanHeader: Boolean = false,
    val backupIncludeApiKey: Boolean = true,
    val onboardingSeen: Boolean = false,
) {
    /** 外观是否全为默认值，用于设置页「恢复默认」按钮的可用状态。 */
    val isAppearanceDefault: Boolean
        get() = themeStyle == ThemeStyle.DEFAULT &&
            accentColor == AccentColor.DEFAULT &&
            customAccentColor == DEFAULT_CUSTOM_ACCENT &&
            fontScale == AppearanceScale.FONT_DEFAULT &&
            spacing == AppearanceScale.SPACING_DEFAULT &&
            corner == AppearanceScale.CORNER_DEFAULT
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** 设置存储，基于 DataStore Preferences。 */
class SettingsStore(private val context: Context) {

    private object Keys {
        val COMPAT = booleanPreferencesKey("compat_mode")
        val THEME = stringPreferencesKey("theme_mode")
        val THEME_STYLE = stringPreferencesKey("theme_style")
        val THEME_ACCENT = stringPreferencesKey("theme_accent")
        val THEME_ACCENT_CUSTOM = longPreferencesKey("theme_accent_custom")
        val DATE_ORIGIN = stringPreferencesKey("date_origin")
        val FONT_SCALE = stringPreferencesKey("font_scale")
        val SPACING = stringPreferencesKey("spacing")
        val CORNER = stringPreferencesKey("corner")
        val CALENDAR_VIEW = stringPreferencesKey("calendar_view")
        val SHOW_LUNAR = booleanPreferencesKey("show_lunar")
        val WEEK_COMPACT = booleanPreferencesKey("week_compact")
        val CLEAN_HEADER = booleanPreferencesKey("clean_header")
        val BACKUP_INCLUDE_API_KEY = booleanPreferencesKey("backup_include_api_key")
        val ONBOARDING_SEEN = booleanPreferencesKey("onboarding_seen")
        val CYCLE_TEMPLATE = stringPreferencesKey("cycle_template")
        /** DeepSeek API Key：保存在本机，并会随用户手动导出的备份文件一起保存。 */
        val DEEPSEEK_API_KEY = stringPreferencesKey("deepseek_api_key")
    }

    val settings: Flow<AppSettings> = context.dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs ->
            AppSettings(
                compatMode = prefs[Keys.COMPAT] ?: true,
                themeMode = prefs[Keys.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.SYSTEM,
                themeStyle = prefs[Keys.THEME_STYLE]
                    ?.let { runCatching { ThemeStyle.valueOf(it) }.getOrNull() }
                    ?: ThemeStyle.DEFAULT,
                accentColor = prefs[Keys.THEME_ACCENT]
                    ?.let { runCatching { AccentColor.valueOf(it) }.getOrNull() }
                    ?: AccentColor.DEFAULT,
                customAccentColor = prefs[Keys.THEME_ACCENT_CUSTOM] ?: DEFAULT_CUSTOM_ACCENT,
                lastDateOrigin = prefs[Keys.DATE_ORIGIN] ?: "DEVICE",
                fontScale = AppearanceScale.readFont(prefs[Keys.FONT_SCALE]),
                spacing = AppearanceScale.readSpacing(prefs[Keys.SPACING]),
                corner = AppearanceScale.readCorner(prefs[Keys.CORNER]),
                calendarViewMode = prefs[Keys.CALENDAR_VIEW]
                    ?.let { runCatching { CalendarViewMode.valueOf(it) }.getOrNull() }
                    ?: CalendarViewMode.MONTH,
                showLunar = prefs[Keys.SHOW_LUNAR] ?: false,
                weekCompact = prefs[Keys.WEEK_COMPACT] ?: false,
                cleanHeader = prefs[Keys.CLEAN_HEADER] ?: false,
                backupIncludeApiKey = prefs[Keys.BACKUP_INCLUDE_API_KEY] ?: true,
                onboardingSeen = prefs[Keys.ONBOARDING_SEEN] ?: false,
            )
        }

    suspend fun current(): AppSettings = settings.first()

    /**
     * 同步读取当前设置。
     *
     * 仅用于 Activity 首帧前预取主题设置，避免界面先按默认主题渲染一帧再切回用户主题。
     * DataStore 仍只在 IO 线程读取；读取失败时退回默认值，不阻塞应用启动。
     */
    fun currentBlocking(): AppSettings = runCatching {
        runBlocking(Dispatchers.IO) { settings.first() }
    }.getOrDefault(AppSettings())

    /** 读取本机保存的 DeepSeek API Key。 */
    suspend fun currentDeepSeekApiKey(): String = context.dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it[Keys.DEEPSEEK_API_KEY] ?: "" }
        .first()

    /** 保存 DeepSeek API Key；导出备份时会单独读取并写入备份文件。 */
    suspend fun setDeepSeekApiKey(key: String) {
        context.dataStore.edit { it[Keys.DEEPSEEK_API_KEY] = key.trim() }
    }

    suspend fun setCompatMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.COMPAT] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME] = mode.name }
    }

    suspend fun setThemeStyle(style: ThemeStyle) {
        context.dataStore.edit { it[Keys.THEME_STYLE] = style.name }
    }

    suspend fun setAccentColor(accent: AccentColor) {
        context.dataStore.edit { it[Keys.THEME_ACCENT] = accent.name }
    }

    /** 保存自定义主题色并切换到自定义主色。 */
    suspend fun setCustomAccent(color: Long) {
        context.dataStore.edit {
            it[Keys.THEME_ACCENT] = AccentColor.CUSTOM.name
            it[Keys.THEME_ACCENT_CUSTOM] = color
        }
    }

    suspend fun setDateOrigin(origin: String) {
        context.dataStore.edit { it[Keys.DATE_ORIGIN] = origin }
    }

    suspend fun setFontScale(scale: Float) {
        context.dataStore.edit {
            it[Keys.FONT_SCALE] = AppearanceScale.clampFont(scale).toString()
        }
    }

    suspend fun setSpacing(scale: Float) {
        context.dataStore.edit {
            it[Keys.SPACING] = AppearanceScale.clampSpacing(scale).toString()
        }
    }

    suspend fun setCorner(scale: Float) {
        context.dataStore.edit {
            it[Keys.CORNER] = AppearanceScale.clampCorner(scale).toString()
        }
    }

    suspend fun setCalendarViewMode(mode: CalendarViewMode) {
        context.dataStore.edit { it[Keys.CALENDAR_VIEW] = mode.name }
    }

    suspend fun setShowLunar(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_LUNAR] = enabled }
    }

    suspend fun setWeekCompact(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WEEK_COMPACT] = enabled }
    }

    suspend fun setCleanHeader(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CLEAN_HEADER] = enabled }
    }

    suspend fun setBackupIncludeApiKey(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BACKUP_INCLUDE_API_KEY] = enabled }
    }

    suspend fun setOnboardingSeen(seen: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_SEEN] = seen }
    }

    /** 读取循环班表模板。模板仅保存在本机，不随 JSON 备份导出。 */
    suspend fun currentCycleTemplate(): CycleTemplate =
        CycleTemplateCodec.decode(
            context.dataStore.data
                .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
                .map { it[Keys.CYCLE_TEMPLATE] }
                .first()
        )

    suspend fun setCycleTemplate(template: CycleTemplate) {
        context.dataStore.edit { it[Keys.CYCLE_TEMPLATE] = CycleTemplateCodec.encode(template) }
    }

    /** 外观三项恢复默认。 */
    suspend fun resetAppearance() {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_STYLE] = ThemeStyle.DEFAULT.name
            prefs[Keys.THEME_ACCENT] = AccentColor.DEFAULT.name
            prefs[Keys.THEME_ACCENT_CUSTOM] = DEFAULT_CUSTOM_ACCENT
            prefs[Keys.FONT_SCALE] = AppearanceScale.FONT_DEFAULT.toString()
            prefs[Keys.SPACING] = AppearanceScale.SPACING_DEFAULT.toString()
            prefs[Keys.CORNER] = AppearanceScale.CORNER_DEFAULT.toString()
        }
    }

    /** 备份恢复时整体写入。 */
    suspend fun restore(settings: AppSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.COMPAT] = settings.compatMode
            prefs[Keys.THEME] = settings.themeMode.name
            prefs[Keys.THEME_STYLE] = settings.themeStyle.name
            prefs[Keys.THEME_ACCENT] = settings.accentColor.name
            prefs[Keys.THEME_ACCENT_CUSTOM] = settings.customAccentColor
            prefs[Keys.DATE_ORIGIN] = settings.lastDateOrigin
            prefs[Keys.FONT_SCALE] = AppearanceScale.clampFont(settings.fontScale).toString()
            prefs[Keys.SPACING] = AppearanceScale.clampSpacing(settings.spacing).toString()
            prefs[Keys.CORNER] = AppearanceScale.clampCorner(settings.corner).toString()
            prefs[Keys.CALENDAR_VIEW] = settings.calendarViewMode.name
            prefs[Keys.SHOW_LUNAR] = settings.showLunar
            prefs[Keys.WEEK_COMPACT] = settings.weekCompact
            prefs[Keys.CLEAN_HEADER] = settings.cleanHeader
            prefs[Keys.BACKUP_INCLUDE_API_KEY] = settings.backupIncludeApiKey
        }
    }
}
