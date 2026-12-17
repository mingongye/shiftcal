package com.shiftcal.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.shiftcal.app.data.AccentColor
import com.shiftcal.app.data.DEFAULT_CUSTOM_ACCENT
import com.shiftcal.app.data.ThemeMode
import com.shiftcal.app.data.ThemeStyle

// 靛蓝主色 + 暖珊瑚辅助色，整体更明亮
private val Primary = Color(0xFF4F5BD5)
private val PrimaryDark = Color(0xFFA8B2FF)
private val Secondary = Color(0xFFE8836B)
private val SecondaryDark = Color(0xFFFFB39F)

val ShiftWorkTint = Color(0xFF3F6FE0)
val ShiftRestTint = Color(0xFFD98E2B)
val ShiftEmptyTint = Color(0xFF9FA6BF)

private val LightColors = lightColorScheme(
    primary = Primary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE0FF),
    onPrimaryContainer = Color(0xFF151C65),
    secondary = Secondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE1D7),
    onSecondaryContainer = Color(0xFF4A1B0E),
    tertiary = Color(0xFFB07A12),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFBE7C6),
    onTertiaryContainer = Color(0xFF3B2A05),
    background = Color(0xFFF5F6FC),
    onBackground = Color(0xFF1C2133),
    surface = Color.White,
    onSurface = Color(0xFF1C2133),
    surfaceVariant = Color(0xFFE8EAF6),
    onSurfaceVariant = Color(0xFF565C77),
    surfaceTint = Primary,
    outline = Color(0xFFC4C8DF),
    outlineVariant = Color(0xFFDFE2F0),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

private val DarkColors = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = Color(0xFF151C65),
    primaryContainer = Color(0xFF343CA8),
    onPrimaryContainer = Color(0xFFDDE0FF),
    secondary = SecondaryDark,
    onSecondary = Color(0xFF4A1B0E),
    secondaryContainer = Color(0xFF5C3024),
    onSecondaryContainer = Color(0xFFFFE1D7),
    tertiary = Color(0xFFEBC17A),
    onTertiary = Color(0xFF3B2A05),
    tertiaryContainer = Color(0xFF57431A),
    onTertiaryContainer = Color(0xFFFBE7C6),
    background = Color(0xFF101322),
    onBackground = Color(0xFFE5E8F7),
    surface = Color(0xFF171B2D),
    onSurface = Color(0xFFE5E8F7),
    surfaceVariant = Color(0xFF2A3048),
    onSurfaceVariant = Color(0xFFBFC5DC),
    surfaceTint = PrimaryDark,
    outline = Color(0xFF5C6384),
    outlineVariant = Color(0xFF3A4059),
    error = Color(0xFFF2B8B5),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)

private fun playfulLight() = lightColorScheme(
    primary = Color(0xFFD64550),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD8),
    onPrimaryContainer = Color(0xFF5A1418),
    secondary = Color(0xFF2E9E7E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFF5E8),
    onSecondaryContainer = Color(0xFF0B3A2E),
    tertiary = Color(0xFFE09B00),
    onTertiary = Color(0xFF3D2C00),
    tertiaryContainer = Color(0xFFFFF0C2),
    onTertiaryContainer = Color(0xFF3D2C00),
    background = Color(0xFFFFF7F0),
    onBackground = Color(0xFF3A211A),
    surface = Color.White,
    onSurface = Color(0xFF3A211A),
    surfaceVariant = Color(0xFFFFE9DB),
    onSurfaceVariant = Color(0xFF7A5548),
    surfaceTint = Color(0xFFD64550),
    outline = Color(0xFFF0BCAA),
    outlineVariant = Color(0xFFFFDDD0),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

private fun playfulDark() = darkColorScheme(
    primary = Color(0xFFFFB4A8),
    onPrimary = Color(0xFF5A1418),
    primaryContainer = Color(0xFF7A2A30),
    onPrimaryContainer = Color(0xFFFFDAD8),
    secondary = Color(0xFF7CE0C0),
    onSecondary = Color(0xFF0B3A2E),
    secondaryContainer = Color(0xFF175A48),
    onSecondaryContainer = Color(0xFFCFF5E8),
    tertiary = Color(0xFFFFD27A),
    onTertiary = Color(0xFF3D2C00),
    tertiaryContainer = Color(0xFF5A4300),
    onTertiaryContainer = Color(0xFFFFF0C2),
    background = Color(0xFF1B1210),
    onBackground = Color(0xFFF6E5DF),
    surface = Color(0xFF241816),
    onSurface = Color(0xFFF6E5DF),
    surfaceVariant = Color(0xFF3A2925),
    onSurfaceVariant = Color(0xFFD7BDB4),
    surfaceTint = Color(0xFFFFB4A8),
    outline = Color(0xFFA98C81),
    outlineVariant = Color(0xFF5A4038),
    error = Color(0xFFF2B8B5),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)

private fun minimalLight() = lightColorScheme(
    primary = Color(0xFF2B2B2B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7E7E2),
    onPrimaryContainer = Color(0xFF1A1A18),
    secondary = Color(0xFF6C6C64),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEFEFEA),
    onSecondaryContainer = Color(0xFF2E2E2A),
    tertiary = Color(0xFF8C7A5B),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF0E8DA),
    onTertiaryContainer = Color(0xFF3A2F1E),
    background = Color(0xFFFAFAF8),
    onBackground = Color(0xFF1C1C1A),
    surface = Color.White,
    onSurface = Color(0xFF1C1C1A),
    surfaceVariant = Color(0xFFF1F1EC),
    onSurfaceVariant = Color(0xFF6A6A62),
    surfaceTint = Color(0xFF2B2B2B),
    outline = Color(0xFFD4D4CE),
    outlineVariant = Color(0xFFE8E8E2),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

private fun minimalDark() = darkColorScheme(
    primary = Color(0xFFE6E6E0),
    onPrimary = Color(0xFF1F1F1D),
    primaryContainer = Color(0xFF343432),
    onPrimaryContainer = Color(0xFFF1F1EB),
    secondary = Color(0xFFB8B8B0),
    onSecondary = Color(0xFF2A2A27),
    secondaryContainer = Color(0xFF3E3E3A),
    onSecondaryContainer = Color(0xFFE6E6E0),
    tertiary = Color(0xFFD1BE9A),
    onTertiary = Color(0xFF3A2F1E),
    tertiaryContainer = Color(0xFF4C4030),
    onTertiaryContainer = Color(0xFFF0E8DA),
    background = Color(0xFF101010),
    onBackground = Color(0xFFECECE8),
    surface = Color(0xFF1A1A18),
    onSurface = Color(0xFFECECE8),
    surfaceVariant = Color(0xFF2A2A27),
    onSurfaceVariant = Color(0xFFB5B5AD),
    surfaceTint = Color(0xFFE6E6E0),
    outline = Color(0xFF5A5A54),
    outlineVariant = Color(0xFF3A3A36),
    error = Color(0xFFF2B8B5),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)

private fun skeuoLight() = lightColorScheme(
    primary = Color(0xFFB3653A),
    onPrimary = Color(0xFFFFF8ED),
    primaryContainer = Color(0xFFF7E1C8),
    onPrimaryContainer = Color(0xFF3E2A18),
    secondary = Color(0xFF4A8F68),
    onSecondary = Color(0xFFF2FFF6),
    secondaryContainer = Color(0xFFD8EEDD),
    onSecondaryContainer = Color(0xFF0C2E1D),
    tertiary = Color(0xFFD29A3F),
    onTertiary = Color(0xFF2E1F07),
    tertiaryContainer = Color(0xFFFBEBCB),
    onTertiaryContainer = Color(0xFF3D2A0D),
    background = Color(0xFFFBF4E8),
    onBackground = Color(0xFF3A2E22),
    surface = Color(0xFFFFFCF7),
    onSurface = Color(0xFF3A2E22),
    surfaceVariant = Color(0xFFF3E8D8),
    onSurfaceVariant = Color(0xFF6B5947),
    surfaceTint = Color(0xFFB3653A),
    outline = Color(0xFFD6C3AA),
    outlineVariant = Color(0xFFE8DAC6),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

private fun skeuoDark() = darkColorScheme(
    primary = Color(0xFFF2C48C),
    onPrimary = Color(0xFF3E2916),
    primaryContainer = Color(0xFF5A3E27),
    onPrimaryContainer = Color(0xFFFFE7CC),
    secondary = Color(0xFFA8D4B8),
    onSecondary = Color(0xFF12351F),
    secondaryContainer = Color(0xFF2F543C),
    onSecondaryContainer = Color(0xFFD8EEDD),
    tertiary = Color(0xFFF5CE84),
    onTertiary = Color(0xFF3D2A0D),
    tertiaryContainer = Color(0xFF60471F),
    onTertiaryContainer = Color(0xFFFBEBCB),
    background = Color(0xFF2A2118),
    onBackground = Color(0xFFFFF0DC),
    surface = Color(0xFF34291E),
    onSurface = Color(0xFFFFF0DC),
    surfaceVariant = Color(0xFF46382A),
    onSurfaceVariant = Color(0xFFD9C7AF),
    surfaceTint = Color(0xFFF2C48C),
    outline = Color(0xFF9C8468),
    outlineVariant = Color(0xFF5C4A38),
    error = Color(0xFFF2B8B5),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)

private data class StylePalette(
    val light: ColorScheme,
    val dark: ColorScheme,
    val heroLight: List<Color>,
    val heroDark: List<Color>,
)

private val DefaultPalette = StylePalette(
    light = LightColors,
    dark = DarkColors,
    heroLight = listOf(Color(0xFF3F4BC9), Color(0xFF6E7BEA)),
    heroDark = listOf(Color(0xFF2E3AA8), Color(0xFF5563D6)),
)

private val PlayfulPalette = StylePalette(
    light = playfulLight(),
    dark = playfulDark(),
    heroLight = listOf(Color(0xFFD64550), Color(0xFFC63A6C)),
    heroDark = listOf(Color(0xFFA8324A), Color(0xFF842A5C)),
)

private val MinimalPalette = StylePalette(
    light = minimalLight(),
    dark = minimalDark(),
    heroLight = listOf(Color(0xFF2F2F2D), Color(0xFF55554F)),
    heroDark = listOf(Color(0xFF232321), Color(0xFF3C3C38)),
)

private val SkeuoPalette = StylePalette(
    light = skeuoLight(),
    dark = skeuoDark(),
    heroLight = listOf(Color(0xFF9A5A34), Color(0xFFB97845)),
    heroDark = listOf(Color(0xFF6A452B), Color(0xFF8C5F3B)),
)

private data class AccentPalette(
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightContainer: Color,
    val lightOnContainer: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkContainer: Color,
    val darkOnContainer: Color,
    val heroLight: List<Color>,
    val heroDark: List<Color>,
)

private val AccentPalettes: Map<AccentColor, AccentPalette> = mapOf(
    AccentColor.INDIGO to AccentPalette(
        lightPrimary = Color(0xFF4F5BD5),
        lightOnPrimary = Color.White,
        lightContainer = Color(0xFFDDE0FF),
        lightOnContainer = Color(0xFF151C65),
        darkPrimary = Color(0xFFA8B2FF),
        darkOnPrimary = Color(0xFF151C65),
        darkContainer = Color(0xFF343CA8),
        darkOnContainer = Color(0xFFDDE0FF),
        heroLight = listOf(Color(0xFF3F4BC9), Color(0xFF6E7BEA)),
        heroDark = listOf(Color(0xFF2E3AA8), Color(0xFF5563D6)),
    ),
    AccentColor.CORAL to AccentPalette(
        lightPrimary = Color(0xFFD64550),
        lightOnPrimary = Color.White,
        lightContainer = Color(0xFFFFDAD8),
        lightOnContainer = Color(0xFF5A1418),
        darkPrimary = Color(0xFFFFB4A8),
        darkOnPrimary = Color(0xFF5A1418),
        darkContainer = Color(0xFF7A2A30),
        darkOnContainer = Color(0xFFFFDAD8),
        heroLight = listOf(Color(0xFFD64550), Color(0xFFC63A6C)),
        heroDark = listOf(Color(0xFFA8324A), Color(0xFF842A5C)),
    ),
    AccentColor.AMBER to AccentPalette(
        lightPrimary = Color(0xFFA8660F),
        lightOnPrimary = Color.White,
        lightContainer = Color(0xFFFFE3B5),
        lightOnContainer = Color(0xFF3D2A05),
        darkPrimary = Color(0xFFF5C46B),
        darkOnPrimary = Color(0xFF3D2A05),
        darkContainer = Color(0xFF5A4300),
        darkOnContainer = Color(0xFFFFE3B5),
        heroLight = listOf(Color(0xFFA8660F), Color(0xFFB8741A)),
        heroDark = listOf(Color(0xFF8A5A10), Color(0xFFA66B18)),
    ),
    AccentColor.SAGE to AccentPalette(
        lightPrimary = Color(0xFF3F7A5A),
        lightOnPrimary = Color.White,
        lightContainer = Color(0xFFCDEBD8),
        lightOnContainer = Color(0xFF0E3221),
        darkPrimary = Color(0xFF9CD5B3),
        darkOnPrimary = Color(0xFF0E3221),
        darkContainer = Color(0xFF2C543D),
        darkOnContainer = Color(0xFFCDEBD8),
        heroLight = listOf(Color(0xFF3F7A5A), Color(0xFF4E926C)),
        heroDark = listOf(Color(0xFF2C543D), Color(0xFF3F7A5A)),
    ),
    AccentColor.ROSE to AccentPalette(
        lightPrimary = Color(0xFFB04A73),
        lightOnPrimary = Color.White,
        lightContainer = Color(0xFFFFD9E5),
        lightOnContainer = Color(0xFF4B0E28),
        darkPrimary = Color(0xFFF5B0CB),
        darkOnPrimary = Color(0xFF4B0E28),
        darkContainer = Color(0xFF6B2A47),
        darkOnContainer = Color(0xFFFFD9E5),
        heroLight = listOf(Color(0xFFB04A73), Color(0xFFC25C85)),
        heroDark = listOf(Color(0xFF7A2E4E), Color(0xFF9A3F68)),
    ),
    AccentColor.VIOLET to AccentPalette(
        lightPrimary = Color(0xFF6B4FC0),
        lightOnPrimary = Color.White,
        lightContainer = Color(0xFFE8DFFF),
        lightOnContainer = Color(0xFF2A1760),
        darkPrimary = Color(0xFFC7B6FF),
        darkOnPrimary = Color(0xFF2A1760),
        darkContainer = Color(0xFF4A3599),
        darkOnContainer = Color(0xFFE8DFFF),
        heroLight = listOf(Color(0xFF6B4FC0), Color(0xFF8165D8)),
        heroDark = listOf(Color(0xFF4A3599), Color(0xFF6B4FC0)),
    ),
)

/** 设置页色块预览用色，DEFAULT 返回 null 表示使用当前风格默认色。 */
fun accentSwatchColor(
    accent: AccentColor,
    customAccentColor: Long = DEFAULT_CUSTOM_ACCENT,
): Color? = when (accent) {
    AccentColor.CUSTOM -> Color(customAccentColor)
    else -> AccentPalettes[accent]?.lightPrimary
}

/** 由用户选的种子色生成一套完整的浅色 / 深色主色方案。 */
private fun customAccentPalette(seedArgb: Long): AccentPalette {
    val seed = Color(seedArgb or 0xFF000000L).let { Color(it.red, it.green, it.blue, 1f) }
    val lightPrimary = if (seed.luminance() > 0.62f) {
        lerp(seed, Color.Black, 0.38f)
    } else {
        seed
    }
    val lightOnPrimary = if (lightPrimary.luminance() > 0.52f) Color(0xFF1B1B1B) else Color.White
    val darkPrimary = lerp(lightPrimary, Color.White, 0.52f)
    val darkOnPrimary = lerp(lightPrimary, Color.Black, 0.78f)
    return AccentPalette(
        lightPrimary = lightPrimary,
        lightOnPrimary = lightOnPrimary,
        lightContainer = lerp(lightPrimary, Color.White, 0.80f),
        lightOnContainer = lerp(lightPrimary, Color.Black, 0.62f),
        darkPrimary = darkPrimary,
        darkOnPrimary = darkOnPrimary,
        darkContainer = lerp(lightPrimary, Color(0xFF101010), 0.55f),
        darkOnContainer = lerp(lightPrimary, Color.White, 0.85f),
        heroLight = listOf(lightPrimary, lerp(lightPrimary, Color.White, 0.24f)),
        heroDark = listOf(
            lerp(lightPrimary, Color.Black, 0.34f),
            lerp(lightPrimary, Color.Black, 0.14f),
        ),
    )
}

private fun accentFor(accentColor: AccentColor, customAccentColor: Long): AccentPalette? =
    when (accentColor) {
        AccentColor.CUSTOM -> customAccentPalette(customAccentColor)
        else -> AccentPalettes[accentColor]
    }

private fun paletteFor(style: ThemeStyle): StylePalette = when (style) {
    ThemeStyle.DEFAULT -> DefaultPalette
    ThemeStyle.PLAYFUL -> PlayfulPalette
    ThemeStyle.MINIMAL -> MinimalPalette
    ThemeStyle.SKEUOMORPHIC -> SkeuoPalette
}

/** 计算指定主题下窗口应使用的背景色，供 Activity 首帧前设置窗口背景。 */
fun themeBackgroundArgb(
    themeStyle: ThemeStyle,
    themeMode: ThemeMode,
    systemDark: Boolean,
): Int {
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }
    val palette = paletteFor(themeStyle)
    return (if (dark) palette.dark else palette.light).background.toArgb()
}

/** 小组件使用的、与 App 当前主题一致的调色板（ARGB）。 */
data class WidgetPaletteArgb(
    val background: Long,
    val surface: Long,
    val onSurface: Long,
    val onSurfaceVariant: Long,
    val primary: Long,
    val onPrimary: Long,
    val primaryContainer: Long,
    val onPrimaryContainer: Long,
    val outlineVariant: Long,
)

fun widgetPaletteArgb(
    themeStyle: ThemeStyle,
    themeMode: ThemeMode,
    accentColor: AccentColor,
    customAccentColor: Long,
    systemDark: Boolean,
): WidgetPaletteArgb {
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }
    val palette = paletteFor(themeStyle)
    val accent = accentFor(accentColor, customAccentColor)
    val base = if (dark) palette.dark else palette.light
    val scheme = if (accent == null) base else base.copy(
        primary = if (dark) accent.darkPrimary else accent.lightPrimary,
        onPrimary = if (dark) accent.darkOnPrimary else accent.lightOnPrimary,
        primaryContainer = if (dark) accent.darkContainer else accent.lightContainer,
        onPrimaryContainer = if (dark) accent.darkOnContainer else accent.lightOnContainer,
    )
    return WidgetPaletteArgb(
        background = scheme.background.toArgb().toLong() and 0xFFFFFFFFL,
        surface = scheme.surface.toArgb().toLong() and 0xFFFFFFFFL,
        onSurface = scheme.onSurface.toArgb().toLong() and 0xFFFFFFFFL,
        onSurfaceVariant = scheme.onSurfaceVariant.toArgb().toLong() and 0xFFFFFFFFL,
        primary = scheme.primary.toArgb().toLong() and 0xFFFFFFFFL,
        onPrimary = scheme.onPrimary.toArgb().toLong() and 0xFFFFFFFFL,
        primaryContainer = scheme.primaryContainer.toArgb().toLong() and 0xFFFFFFFFL,
        onPrimaryContainer = scheme.onPrimaryContainer.toArgb().toLong() and 0xFFFFFFFFL,
        outlineVariant = scheme.outlineVariant.toArgb().toLong() and 0xFFFFFFFFL,
    )
}

private val AppTypography = Typography(
    titleLarge = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** 当前圆角倍率，供 [Dp.appCorner] 使用。 */
val LocalCornerScale = staticCompositionLocalOf { 1f }

/** 当前间距倍率，供需要按比例换算的布局使用。 */
val LocalSpacingScale = staticCompositionLocalOf { 1f }

/** 当前字体倍率。 */
val LocalFontScale = staticCompositionLocalOf { 1f }

/** 当前主题风格，供卡片等组件做风格化处理。 */
val LocalThemeStyle = staticCompositionLocalOf { ThemeStyle.DEFAULT }

/** 当前主题的主视觉渐变色。 */
val LocalHeroGradient = staticCompositionLocalOf {
    listOf(Color(0xFF3F4BC9), Color(0xFF6E7BEA))
}

/**
 * 圆角：与间距档位解耦。
 *
 * 间距档位通过 density 缩放所有 dp，圆角若直接写 dp 会跟着一起放大。
 * 这里除以间距倍率，使最终像素只受圆角档位影响。
 */
val Dp.appCorner: Dp
    @Composable get() = this * (LocalCornerScale.current / LocalSpacingScale.current)

/**
 * 应用主题。
 *
 * 字体与间距独立调节的实现要点：
 * Compose 中 `sp → px` 的换算为 `value * fontScale * density`，`dp → px` 为 `value * density`。
 * 间距倍率通过放大 density 生效，此时必须把 fontScale 反向除以同一倍率，
 * 否则文字会被连带放大，导致「只调间距」时字也跟着变。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShiftCalTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    themeStyle: ThemeStyle = ThemeStyle.DEFAULT,
    accentColor: AccentColor = AccentColor.DEFAULT,
    customAccentColor: Long = DEFAULT_CUSTOM_ACCENT,
    fontScale: Float = 1f,
    spacing: Float = 1f,
    corner: Float = 1f,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = paletteFor(themeStyle)
    val accent = accentFor(accentColor, customAccentColor)
    val lightScheme = if (accent == null) palette.light else palette.light.copy(
        primary = accent.lightPrimary,
        onPrimary = accent.lightOnPrimary,
        primaryContainer = accent.lightContainer,
        onPrimaryContainer = accent.lightOnContainer,
        surfaceTint = accent.lightPrimary,
    )
    val darkScheme = if (accent == null) palette.dark else palette.dark.copy(
        primary = accent.darkPrimary,
        onPrimary = accent.darkOnPrimary,
        primaryContainer = accent.darkContainer,
        onPrimaryContainer = accent.darkOnContainer,
        surfaceTint = accent.darkPrimary,
    )

    // 系统栏图标外观跟随 App 实际生效的主题，而不是系统深浅色。
    // Android 15+ 强制 edge-to-edge，状态栏透明、图标默认浅色，
    // 浅色主题下必须显式切成深色图标，否则白底白字看不见。
    val activeScheme = if (dark) darkScheme else lightScheme
    ApplySystemBars(
        themeMode = themeMode,
        systemDark = isSystemInDarkTheme(),
        backgroundArgb = activeScheme.background.toArgb(),
    )

    val base = LocalDensity.current
    val spacingScale = spacing
    val fontScaleValue = fontScale

    val density = Density(
        density = base.density * spacingScale,
        // 反向补偿：抵消 density 放大对 sp 的影响，文字只受字体档位控制
        fontScale = base.fontScale * fontScaleValue / spacingScale,
    )

    CompositionLocalProvider(
        LocalDensity provides density,
        LocalCornerScale provides corner,
        LocalSpacingScale provides spacingScale,
        LocalFontScale provides fontScaleValue,
        // 间距收紧时，控件最小触控尺寸反向放大，保证可点击区域不小于常规触控尺寸
        LocalMinimumInteractiveComponentSize provides (48.dp / spacingScale),
        LocalThemeStyle provides themeStyle,
        LocalHeroGradient provides when {
            accent != null -> if (dark) accent.heroDark else accent.heroLight
            dark -> palette.heroDark
            else -> palette.heroLight
        },
    ) {
        MaterialTheme(
            colorScheme = activeScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

/**
 * 字体不跟随全局放大的容器。
 * 用于月历格子等空间固定、放大字号必然截断的区域。
 */
@Composable
fun FixedFontScale(
    maxScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val base = LocalDensity.current
    val current = LocalFontScale.current
    if (current <= maxScale) {
        content()
        return
    }
    // 当前 density 已含间距倍率，fontScale 已做反向补偿；
    // 这里把字号倍率压回 maxScale：fontScale 乘以 maxScale / current。
    val ratio = maxScale / current
    CompositionLocalProvider(
        LocalDensity provides Density(
            density = base.density,
            fontScale = base.fontScale * ratio,
        ),
    ) {
        content()
    }
}

/**
 * 让状态栏 / 导航栏的图标颜色与 App 背景形成足够对比。
 *
 * 为什么必须在运行时设置：
 * Android 15（API 35）起系统强制 edge-to-edge，状态栏与导航栏变为透明，
 * 主题 XML 里的 `statusBarColor` / `windowLightStatusBar` 不再决定最终观感，
 * 图标默认浅色 —— 浅色主题下就是白底白字。
 *
 * 为什么要按 App 主题而不是系统深浅色：
 * 用户可能强制浅色而系统处于深色（或反过来），只有 App 实际生效的主题
 * 才决定背景色，图标外观必须跟它走，否则依旧看不清。
 */
@Composable
private fun ApplySystemBars(
    themeMode: ThemeMode,
    systemDark: Boolean,
    backgroundArgb: Int,
) {
    val view = LocalView.current
    if (view.isInEditMode) return

    val darkIcons = SystemBarAppearance.darkIcons(themeMode, systemDark)
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect

        // 窗口背景跟随 App 主题：强制浅色/深色与系统不一致时，避免启动闪色
        window.setBackgroundDrawable(ColorDrawable(backgroundArgb))

        // Android 15+ 系统忽略这两个颜色（状态栏透出内容），低版本仍需着色
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            @Suppress("DEPRECATION")
            window.statusBarColor = backgroundArgb
            @Suppress("DEPRECATION")
            window.navigationBarColor = backgroundArgb
        }

        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = darkIcons
        controller.isAppearanceLightNavigationBars = darkIcons
    }
}

/** Compose 的 LocalView.context 可能被 ContextThemeWrapper 包了一层，逐层解到 Activity。 */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
