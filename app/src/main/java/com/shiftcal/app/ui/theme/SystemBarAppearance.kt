package com.shiftcal.app.ui.theme

import com.shiftcal.app.data.ThemeMode

/**
 * 系统栏（状态栏 / 导航栏）图标外观。
 *
 * Android 15（API 35）起强制 edge-to-edge：状态栏与导航栏透明，
 * 主题 XML 里的 `statusBarColor` / `windowLightStatusBar` 不再决定最终观感，
 * 图标默认浅色 —— 浅色主题下会与背景融成一片，几乎看不见。
 *
 * 因此必须在运行时按「App 实际生效的主题」设置图标外观，
 * 而不是跟随系统深浅色：用户可能强制浅色而系统处于深色。
 */
object SystemBarAppearance {

    /** 浅色主题背景（ARGB），与 [androidx.compose.material3.ColorScheme.background] 一致。 */
    const val LIGHT_BACKGROUND_ARGB: Int = 0xFFF5F6FC.toInt()

    /** 深色主题背景（ARGB）。 */
    const val DARK_BACKGROUND_ARGB: Int = 0xFF101322.toInt()

    /** 实际生效的主题是否为深色。 */
    fun isDark(themeMode: ThemeMode, systemDark: Boolean): Boolean = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }

    /**
     * 是否使用深色图标。
     *
     * 浅色背景配深色图标才可读，所以与「是否深色主题」相反。
     */
    fun darkIcons(themeMode: ThemeMode, systemDark: Boolean): Boolean =
        !isDark(themeMode, systemDark)

    /** 系统栏应使用的背景色（不透明 ARGB）。 */
    fun backgroundArgb(themeMode: ThemeMode, systemDark: Boolean): Int =
        if (isDark(themeMode, systemDark)) DARK_BACKGROUND_ARGB else LIGHT_BACKGROUND_ARGB
}
