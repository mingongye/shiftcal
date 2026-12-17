package com.shiftcal.app.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.color.DayNightColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.shiftcal.app.ui.MainActivity
import com.shiftcal.app.ui.theme.WidgetPaletteArgb

private val DefaultWidgetPalette = WidgetPaletteArgb(
    background = 0xFFFFF8F2,
    surface = 0xFFFFF8F2,
    onSurface = 0xFF2F241F,
    onSurfaceVariant = 0xFF8C7468,
    primary = 0xFFE05A3A,
    onPrimary = 0xFFFFFFFF,
    primaryContainer = 0xFFFFE4D9,
    onPrimaryContainer = 0xFF6B2A12,
    outlineVariant = 0xFFEEDFD5,
)

private data class WidgetColors(
    val textPrimary: ColorProvider,
    val textSecondary: ColorProvider,
    val accent: ColorProvider,
    val todayBg: ColorProvider,
    val cardBg: ColorProvider,
    val divider: ColorProvider,
    val onSurface: Color,
    val isDark: Boolean,
)

/** 跳转参数键，与 MainActivity 读取的 extras 对应。 */
object WidgetParams {
    val NAV_ACTION = ActionParameters.Key<String>("nav_action")
    val NAV_DATE = ActionParameters.Key<String>("nav_date")
}

@Composable
fun ShiftWidgetContent(data: WidgetData) {
    val size = LocalSize.current
    val palette = data.palette ?: DefaultWidgetPalette
    val colors = WidgetColors(
        textPrimary = ColorProvider(Color(palette.onSurface)),
        textSecondary = ColorProvider(Color(palette.onSurfaceVariant)),
        accent = ColorProvider(Color(palette.primary)),
        todayBg = ColorProvider(Color(palette.primaryContainer)),
        cardBg = ColorProvider(Color(palette.surface)),
        divider = ColorProvider(Color(palette.outlineVariant)),
        onSurface = Color(palette.onSurface),
        isDark = Color(palette.surface).luminance() < 0.5f,
    )
    // 固定显示从今天开始的 7 天
    val days = data.days
    val contentHeight = size.height - 8.dp
    // 窄而矮的尺寸改用三列，避免 4 行高度被压缩得看不清
    val columns = if (size.width >= 420.dp || size.height < 150.dp) 3 else 2
    val gridRows = (days.size.coerceAtLeast(1) + columns - 1) / columns
    val maxRowHeight = if (gridRows <= 3) 80.dp else 54.dp
    val gridRowHeight = minOf(maxRowHeight, (contentHeight - (gridRows - 1).toFloat().dp) / gridRows)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(colors.cardBg)
            .cornerRadius(20.dp)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .clickable(
                actionStartActivity<MainActivity>(
                    actionParametersOf(WidgetParams.NAV_ACTION to MainActivity.ACTION_OPEN_CALENDAR)
                )
            ),
        ) {
        GridStyle(
            days = days,
            columns = columns,
            rowHeight = gridRowHeight,
            compact = gridRowHeight < 44.dp,
            colors = colors,
        )
    }
}

/** 网格样式：去掉逐日彩块，用统一底色和细分隔线组织内容。 */
@Composable
private fun GridStyle(
    days: List<WidgetDay>,
    columns: Int,
    rowHeight: androidx.compose.ui.unit.Dp,
    compact: Boolean,
    colors: WidgetColors,
) {
    val rows = days.chunked(columns)
    Column(modifier = GlanceModifier.fillMaxSize()) {
        rows.forEachIndexed { rowIndex, row ->
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(rowHeight),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                row.forEach { day ->
                    var cellModifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight()
                        .padding(horizontal = 2.dp, vertical = 2.dp)
                    if (day.isToday) {
                        cellModifier = cellModifier
                            .background(colors.todayBg)
                            .cornerRadius(8.dp)
                    }
                    Column(
                        modifier = cellModifier.clickable(dayIntent(day)),
                        verticalAlignment = Alignment.Vertical.CenterVertically,
                        horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                    ) {
                        if (compact) {
                            Row(
                                verticalAlignment = Alignment.Vertical.CenterVertically,
                                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                            ) {
                                Text(
                                    text = "${day.date.monthValue}/${day.date.dayOfMonth}",
                                    style = TextStyle(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (day.isToday) colors.accent else colors.textPrimary,
                                    ),
                                    maxLines = 1,
                                )
                                Spacer(GlanceModifier.width(4.dp))
                                Text(
                                    text = day.shortText,
                                    style = TextStyle(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = statusTextColor(day, colors),
                                    ),
                                    maxLines = 1,
                                )
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.Vertical.CenterVertically,
                                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                            ) {
                                Text(
                                    text = if (day.isToday) "今日" else day.weekdayLabel,
                                    style = TextStyle(
                                        fontSize = 10.sp,
                                        color = if (day.isToday) colors.accent else colors.textSecondary,
                                    ),
                                    maxLines = 1,
                                )
                                Spacer(GlanceModifier.width(4.dp))
                                Text(
                                    text = "${day.date.monthValue}/${day.date.dayOfMonth}",
                                    style = TextStyle(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (day.isToday) colors.accent else colors.textPrimary,
                                    ),
                                    maxLines = 1,
                                )
                            }
                            Text(
                                text = day.shortText,
                                style = TextStyle(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = statusTextColor(day, colors),
                                    textAlign = TextAlign.Center,
                                ),
                                maxLines = 1,
                            )
                            if (day.timeText.isNotEmpty()) {
                                Text(
                                    text = day.timeText,
                                    style = TextStyle(
                                        fontSize = 10.sp,
                                        color = colors.textSecondary,
                                        textAlign = TextAlign.Center,
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                repeat(columns - row.size) {
                    Spacer(GlanceModifier.defaultWeight())
                }
            }
            if (rowIndex < rows.lastIndex) {
                Spacer(
                    GlanceModifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                        .height(1.dp)
                        .background(colors.divider)
                )
            }
        }
    }
}

/** 状态文字用状态色调深/调亮，保证在浅色与深色底上都看得清。 */
private fun statusTextColor(day: WidgetDay, colors: WidgetColors): ColorProvider {
    val argb = day.colorArgb ?: return colors.textSecondary
    val color = Color(argb.toInt())
    return ColorProvider(blend(color, colors.onSurface, if (colors.isDark) 0.55f else 0.65f))
}

private fun blend(color: Color, base: Color, colorFraction: Float): Color = Color(
    red = color.red * colorFraction + base.red * (1f - colorFraction),
    green = color.green * colorFraction + base.green * (1f - colorFraction),
    blue = color.blue * colorFraction + base.blue * (1f - colorFraction),
    alpha = 1f,
)

/** 点击某天打开对应日期详情。 */
@Composable
private fun dayIntent(day: WidgetDay): androidx.glance.action.Action =
    actionStartActivity<MainActivity>(
        actionParametersOf(
            WidgetParams.NAV_ACTION to MainActivity.ACTION_OPEN_DAY,
            WidgetParams.NAV_DATE to day.date.toString(),
        )
    )
