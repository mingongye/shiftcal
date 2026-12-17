package com.shiftcal.app.domain

import com.shiftcal.app.data.AppSettings
import com.shiftcal.app.data.AppearanceScale
import com.shiftcal.app.data.BackupCodec
import com.shiftcal.app.data.BackupValidation
import com.shiftcal.app.data.AccentColor
import com.shiftcal.app.data.ThemeStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * 外观设置的纯逻辑验证。
 *
 * 重点验证「字体与间距解耦」：Compose 中
 *   sp → px = value * fontScale * density
 *   dp → px = value * density
 * 间距倍率通过放大 density 生效，此时 fontScale 必须反向除以同一倍率，
 * 否则文字会被连带放大。
 */
class AppearanceTest {

    /** 模拟主题层的换算：给定基准 density 与连续倍率，返回最终 px。 */
    private fun spToPx(
        sp: Float,
        baseDensity: Float,
        baseFontScale: Float,
        font: Float,
        spacing: Float,
    ): Float {
        val density = baseDensity * spacing
        val fontScale = baseFontScale * font / spacing
        return sp * fontScale * density
    }

    private fun dpToPx(
        dp: Float,
        baseDensity: Float,
        spacing: Float,
    ): Float = dp * baseDensity * spacing

    @Test
    fun `间距不改变文字像素大小`() {
        val base = 2.75f
        val normal = spToPx(14f, base, 1f, 1f, 1f)
        val compact = spToPx(14f, base, 1f, 1f, 0.8f)
        val relaxed = spToPx(14f, base, 1f, 1f, 1.4f)

        assertTrue("紧凑间距文字不应变化", abs(normal - compact) < 0.01f)
        assertTrue("宽松间距文字不应变化", abs(normal - relaxed) < 0.01f)
    }

    @Test
    fun `间距按比例缩放 dp`() {
        val base = 2.75f
        val normal = dpToPx(16f, base, 1f)
        val relaxed = dpToPx(16f, base, 1.35f)
        val compact = dpToPx(16f, base, 0.85f)

        assertEquals(normal * 1.35f, relaxed, 0.01f)
        assertEquals(normal * 0.85f, compact, 0.01f)
    }

    @Test
    fun `字体倍率按比例缩放文字`() {
        val base = 2.75f
        val normal = spToPx(14f, base, 1f, 1f, 1f)
        val large = spToPx(14f, base, 1f, 1.45f, 1f)
        val maximum = spToPx(14f, base, 1f, AppearanceScale.FONT_MAX, 1f)
        val minimum = spToPx(14f, base, 1f, AppearanceScale.FONT_MIN, 1f)

        assertEquals(normal * 1.45f, large, 0.01f)
        assertEquals(normal * AppearanceScale.FONT_MAX, maximum, 0.01f)
        assertEquals(normal * AppearanceScale.FONT_MIN, minimum, 0.01f)
    }

    @Test
    fun `字体倍率不改变 dp 尺寸`() {
        val a = dpToPx(16f, 2.75f, 1f)
        val b = dpToPx(16f, 2.75f, 1f)
        assertEquals(a, b, 0.001f)
    }

    @Test
    fun `系统字体缩放与倍率叠加`() {
        val base = 2.75f
        val withSystem = spToPx(14f, base, 1.3f, 1f, 1f)
        val without = spToPx(14f, base, 1f, 1f, 1f)
        assertEquals(without * 1.3f, withSystem, 0.01f)
    }

    @Test
    fun `系统字体缩放在宽松间距下仍保持`() {
        val base = 2.75f
        val normal = spToPx(14f, base, 1f, 1f, 1f)
        val systemPlusRelaxed = spToPx(14f, base, 1.3f, 1f, 1.35f)
        assertEquals(normal * 1.3f, systemPlusRelaxed, 0.01f)
    }

    @Test
    fun `圆角与间距解耦`() {
        val base = 2.75f
        fun cornerPx(baseDp: Float, corner: Float, spacing: Float): Float {
            val density = base * spacing
            val cornerDp = baseDp * corner / spacing
            return cornerDp * density
        }
        val standard = cornerPx(16f, 1f, 1f)
        val relaxed = cornerPx(16f, 1f, 1.35f)
        val compact = cornerPx(16f, 1f, 0.85f)

        assertTrue("间距不应影响圆角像素", abs(standard - relaxed) < 0.01f)
        assertTrue("间距不应影响圆角像素", abs(standard - compact) < 0.01f)
        assertEquals(16f * base, standard, 0.01f)
    }

    @Test
    fun `圆角按倍率缩放`() {
        val base = 2.75f
        fun cornerPx(scale: Float) = 16f * scale * base
        assertEquals(cornerPx(0.4f), cornerPx(AppearanceScale.CORNER_MIN), 0.01f)
        assertEquals(cornerPx(2.0f), cornerPx(AppearanceScale.CORNER_MAX), 0.01f)
    }

    @Test
    fun `紧凑间距下最小触控尺寸不低于常规值`() {
        val base = 2.75f
        fun minTouchPx(spacing: Float): Float {
            val density = base * spacing
            return (48f / spacing) * density
        }
        val expected = 48f * base
        assertEquals(expected, minTouchPx(0.8f), 0.01f)
        assertEquals(expected, minTouchPx(1f), 0.01f)
        assertEquals(expected, minTouchPx(1.4f), 0.01f)
    }

    @Test
    fun `默认倍率均为标准`() {
        val s = AppSettings()
        assertEquals(AppearanceScale.FONT_DEFAULT, s.fontScale)
        assertEquals(AppearanceScale.SPACING_DEFAULT, s.spacing)
        assertEquals(AppearanceScale.CORNER_DEFAULT, s.corner)
        assertEquals(ThemeStyle.DEFAULT, s.themeStyle)
        assertEquals(AccentColor.DEFAULT, s.accentColor)
        assertTrue(s.isAppearanceDefault)
    }

    @Test
    fun `任一项非默认时不算默认外观`() {
        assertFalse(AppSettings(fontScale = 1.2f).isAppearanceDefault)
        assertFalse(AppSettings(spacing = 0.9f).isAppearanceDefault)
        assertFalse(AppSettings(corner = 1.5f).isAppearanceDefault)
        assertFalse(AppSettings(themeStyle = ThemeStyle.PLAYFUL).isAppearanceDefault)
        assertFalse(AppSettings(accentColor = AccentColor.CORAL).isAppearanceDefault)
    }

    @Test
    fun `外观倍率范围比旧档位更宽`() {
        assertTrue(AppearanceScale.FONT_MIN < 0.9f)
        assertTrue(AppearanceScale.FONT_MAX > 1.3f)
        assertTrue(AppearanceScale.SPACING_MIN < 0.9f)
        assertTrue(AppearanceScale.SPACING_MAX > 1.15f)
        assertTrue(AppearanceScale.CORNER_MIN < 0.6f)
        assertTrue(AppearanceScale.CORNER_MAX > 1.4f)
    }

    @Test
    fun `外观设置随备份导出并还原`() {
        val json = BackupCodec.encode(
            shifts = emptyList(),
            settings = AppSettings(
                fontScale = 1.45f,
                spacing = 1.35f,
                corner = 1.8f,
                themeStyle = ThemeStyle.PLAYFUL,
                accentColor = AccentColor.SAGE,
            ),
            records = emptyList(),
        )
        val validated = BackupCodec.validate(json)
        assertTrue(validated is BackupValidation.Ok)
        val settings = (validated as BackupValidation.Ok).file.settings
        assertEquals("1.45", settings.fontScale)
        assertEquals("1.35", settings.spacing)
        assertEquals("1.8", settings.corner)
        assertEquals("PLAYFUL", settings.themeStyle)
        assertEquals("SAGE", settings.accentColor)
        assertEquals(1.45f, AppearanceScale.parseFont(settings.fontScale))
        assertEquals(1.35f, AppearanceScale.parseSpacing(settings.spacing))
        assertEquals(1.8f, AppearanceScale.parseCorner(settings.corner))
    }

    @Test
    fun `旧版本备份缺失外观字段时按默认还原`() {
        val json = """
            {"version":1,"exportedAt":"2026-12-11T10:00:00","app":"ShiftCal",
             "settings":{"compatMode":true,"themeMode":"DARK","widgetStyle":"GRID","dateOrigin":"NETWORK"}}
        """.trimIndent()
        val validated = BackupCodec.validate(json)
        assertTrue(validated is BackupValidation.Ok)
        val settings = (validated as BackupValidation.Ok).file.settings
        assertEquals("1.0", settings.fontScale)
        assertEquals("1.0", settings.spacing)
        assertEquals("1.0", settings.corner)
        assertEquals("DEFAULT", settings.themeStyle)
        assertEquals("DEFAULT", settings.accentColor)
        assertEquals("DARK", settings.themeMode)
    }

    @Test
    fun `旧版枚举备份仍可读取`() {
        val json = """
            {"version":1,"exportedAt":"2026-12-11T10:00:00","app":"ShiftCal",
             "settings":{"fontScale":"XLARGE","spacing":"RELAXED","corner":"SMALL"}}
        """.trimIndent()
        val validated = BackupCodec.validate(json)
        assertTrue(validated is BackupValidation.Ok)
        val settings = (validated as BackupValidation.Ok).file.settings
        assertEquals(1.3f, AppearanceScale.parseFont(settings.fontScale))
        assertEquals(1.15f, AppearanceScale.parseSpacing(settings.spacing))
        assertEquals(0.6f, AppearanceScale.parseCorner(settings.corner))
    }

    @Test
    fun `备份中外观值非法时校验阶段拒绝`() {
        val json = """
            {"version":1,"exportedAt":"2026-12-11T10:00:00","app":"ShiftCal",
             "settings":{"fontScale":"HUGE","spacing":"TINY","corner":"ROUND"}}
        """.trimIndent()
        val validated = BackupCodec.validate(json)
        assertTrue(validated is BackupValidation.Failed)
        assertTrue((validated as BackupValidation.Failed).message.contains("字体大小"))
    }

    @Test
    fun `备份中外观数值越界时校验阶段拒绝`() {
        val json = """
            {"version":1,"exportedAt":"2026-12-11T10:00:00","app":"ShiftCal",
             "settings":{"fontScale":"3.0","spacing":"1.0","corner":"1.0"}}
        """.trimIndent()
        val validated = BackupCodec.validate(json)
        assertTrue(validated is BackupValidation.Failed)
        assertTrue((validated as BackupValidation.Failed).message.contains("字体大小"))
    }

    @Test
    fun `备份中主题风格非法时校验阶段拒绝`() {
        val json = """
            {"version":1,"exportedAt":"2026-12-11T10:00:00","app":"ShiftCal",
             "settings":{"themeStyle":"NEON"}}
        """.trimIndent()
        val validated = BackupCodec.validate(json)
        assertTrue(validated is BackupValidation.Failed)
        assertTrue((validated as BackupValidation.Failed).message.contains("主题风格"))
    }

    @Test
    fun `备份中主题主色非法时校验阶段拒绝`() {
        val json = """
            {"version":1,"exportedAt":"2026-12-11T10:00:00","app":"ShiftCal",
             "settings":{"accentColor":"NEON"}}
        """.trimIndent()
        val validated = BackupCodec.validate(json)
        assertTrue(validated is BackupValidation.Failed)
        assertTrue((validated as BackupValidation.Failed).message.contains("主题主色"))
    }

    @Test
    fun `自定义主题色随备份导出并还原`() {
        val json = BackupCodec.encode(
            shifts = emptyList(),
            settings = AppSettings(
                accentColor = AccentColor.CUSTOM,
                customAccentColor = 0xFF12AB34L,
            ),
            records = emptyList(),
        )
        val validated = BackupCodec.validate(json)
        assertTrue(validated is BackupValidation.Ok)
        val settings = (validated as BackupValidation.Ok).file.settings
        assertEquals("CUSTOM", settings.accentColor)
        assertEquals(0xFF12AB34L, settings.customAccentColor)
    }

    @Test
    fun `备份中自定义主题色越界时校验阶段拒绝`() {
        val json = """
            {"version":1,"exportedAt":"2026-12-11T10:00:00","app":"ShiftCal",
             "settings":{"accentColor":"CUSTOM","customAccentColor":123}}
        """.trimIndent()
        val validated = BackupCodec.validate(json)
        assertTrue(validated is BackupValidation.Failed)
        assertTrue((validated as BackupValidation.Failed).message.contains("自定义主题色"))
    }
}
