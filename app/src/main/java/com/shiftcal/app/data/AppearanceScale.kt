package com.shiftcal.app.data

/**
 * 外观倍率的取值范围与旧版档位兼容解析。
 *
 * 旧版本把字体、间距和圆角保存为枚举名（如 NORMAL / XLARGE），
 * 新版本改为连续倍率；读取旧设置与旧备份时仍然兼容这些名称。
 */
object AppearanceScale {
    const val FONT_DEFAULT = 1f
    const val FONT_MIN = 0.8f
    const val FONT_MAX = 1.5f
    const val FONT_STEP = 0.05f

    const val SPACING_DEFAULT = 1f
    const val SPACING_MIN = 0.8f
    const val SPACING_MAX = 1.4f
    const val SPACING_STEP = 0.05f

    const val CORNER_DEFAULT = 1f
    const val CORNER_MIN = 0.4f
    const val CORNER_MAX = 2.0f
    const val CORNER_STEP = 0.1f

    fun clampFont(value: Float): Float = value.coerceIn(FONT_MIN, FONT_MAX)
    fun clampSpacing(value: Float): Float = value.coerceIn(SPACING_MIN, SPACING_MAX)
    fun clampCorner(value: Float): Float = value.coerceIn(CORNER_MIN, CORNER_MAX)

    /** 严格解析：支持数值与旧版枚举名，越界或非法返回 null。 */
    fun parseFont(raw: String?): Float? = parseScale(raw, FONT_MIN, FONT_MAX, ::legacyFont)
    fun parseSpacing(raw: String?): Float? = parseScale(raw, SPACING_MIN, SPACING_MAX, ::legacySpacing)
    fun parseCorner(raw: String?): Float? = parseScale(raw, CORNER_MIN, CORNER_MAX, ::legacyCorner)

    /** 读取本机设置：非法或缺失时使用默认倍率。 */
    fun readFont(raw: String?): Float = parseFont(raw)?.let(::clampFont) ?: FONT_DEFAULT
    fun readSpacing(raw: String?): Float = parseSpacing(raw)?.let(::clampSpacing) ?: SPACING_DEFAULT
    fun readCorner(raw: String?): Float = parseCorner(raw)?.let(::clampCorner) ?: CORNER_DEFAULT

    private fun parseScale(
        raw: String?,
        min: Float,
        max: Float,
        legacy: (String) -> Float?,
    ): Float? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        value.toFloatOrNull()?.let { number ->
            return number.takeIf { it in min..max }
        }
        return legacy(value.uppercase())
    }

    private fun legacyFont(name: String): Float? = when (name) {
        "SMALL" -> 0.9f
        "NORMAL" -> FONT_DEFAULT
        "LARGE" -> 1.15f
        "XLARGE" -> 1.3f
        else -> null
    }

    private fun legacySpacing(name: String): Float? = when (name) {
        "COMPACT" -> 0.9f
        "NORMAL" -> SPACING_DEFAULT
        "RELAXED" -> 1.15f
        else -> null
    }

    private fun legacyCorner(name: String): Float? = when (name) {
        "SMALL" -> 0.6f
        "NORMAL" -> CORNER_DEFAULT
        "LARGE" -> 1.4f
        else -> null
    }
}
