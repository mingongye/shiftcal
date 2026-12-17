package com.shiftcal.app.domain

import com.shiftcal.app.data.ThemeMode
import com.shiftcal.app.ui.theme.SystemBarAppearance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 系统栏图标外观。
 *
 * 对应验收标准 21（主题切换后各页面可读）与用户反馈的「状态栏看不清」问题：
 * Android 15+ 强制 edge-to-edge 后，状态栏透明、图标默认浅色，
 * 浅色主题下必须切成深色图标才可读。
 */
class SystemBarAppearanceTest {

    @Test
    fun `浅色主题始终用深色图标`() {
        assertTrue(SystemBarAppearance.darkIcons(ThemeMode.LIGHT, systemDark = false))
        // 系统处于深色也不影响：App 实际背景是浅色
        assertTrue(SystemBarAppearance.darkIcons(ThemeMode.LIGHT, systemDark = true))
    }

    @Test
    fun `深色主题始终用浅色图标`() {
        assertFalse(SystemBarAppearance.darkIcons(ThemeMode.DARK, systemDark = false))
        assertFalse(SystemBarAppearance.darkIcons(ThemeMode.DARK, systemDark = true))
    }

    @Test
    fun `跟随系统时图标与系统深浅色相反`() {
        assertTrue(SystemBarAppearance.darkIcons(ThemeMode.SYSTEM, systemDark = false))
        assertFalse(SystemBarAppearance.darkIcons(ThemeMode.SYSTEM, systemDark = true))
    }

    @Test
    fun `实际生效主题的判定`() {
        assertFalse(SystemBarAppearance.isDark(ThemeMode.LIGHT, systemDark = true))
        assertTrue(SystemBarAppearance.isDark(ThemeMode.DARK, systemDark = false))
        assertTrue(SystemBarAppearance.isDark(ThemeMode.SYSTEM, systemDark = true))
        assertFalse(SystemBarAppearance.isDark(ThemeMode.SYSTEM, systemDark = false))
    }

    @Test
    fun `系统栏背景色与生效主题一致`() {
        assertEquals(
            SystemBarAppearance.LIGHT_BACKGROUND_ARGB,
            SystemBarAppearance.backgroundArgb(ThemeMode.LIGHT, systemDark = true),
        )
        assertEquals(
            SystemBarAppearance.DARK_BACKGROUND_ARGB,
            SystemBarAppearance.backgroundArgb(ThemeMode.DARK, systemDark = false),
        )
        assertEquals(
            SystemBarAppearance.DARK_BACKGROUND_ARGB,
            SystemBarAppearance.backgroundArgb(ThemeMode.SYSTEM, systemDark = true),
        )
    }

    @Test
    fun `图标与背景始终形成对比`() {
        // 无论哪种组合，背景为深色时图标必为浅色，反之亦然
        for (mode in ThemeMode.entries) {
            for (systemDark in listOf(false, true)) {
                val dark = SystemBarAppearance.isDark(mode, systemDark)
                val darkIcons = SystemBarAppearance.darkIcons(mode, systemDark)
                assertEquals(
                    "mode=$mode systemDark=$systemDark 时图标与背景对比不足",
                    !dark,
                    darkIcons,
                )
            }
        }
    }

    @Test
    fun `背景色为不透明且与主题色值一致`() {
        // 0xFFF5F6FC / 0xFF101322：alpha 均为 FF
        assertEquals(0xFF, (SystemBarAppearance.LIGHT_BACKGROUND_ARGB ushr 24) and 0xFF)
        assertEquals(0xFF, (SystemBarAppearance.DARK_BACKGROUND_ARGB ushr 24) and 0xFF)
        assertEquals(0xFFF5F6FC.toInt(), SystemBarAppearance.LIGHT_BACKGROUND_ARGB)
        assertEquals(0xFF101322.toInt(), SystemBarAppearance.DARK_BACKGROUND_ARGB)
    }
}
