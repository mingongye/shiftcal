package com.shiftcal.app.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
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
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.shiftcal.app.appContainer
import com.shiftcal.app.domain.calendar.NextDuty
import com.shiftcal.app.domain.calendar.ScheduleInsightCalculator
import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.ui.MainActivity
import com.shiftcal.app.ui.theme.WidgetPaletteArgb
import com.shiftcal.app.ui.theme.widgetPaletteArgb
import java.time.LocalDate
import java.time.YearMonth

private val FallbackPalette = WidgetPaletteArgb(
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

private suspend fun loadPalette(context: Context): WidgetPaletteArgb {
    val settings = context.appContainer.settingsStore.currentBlocking()
    val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    return widgetPaletteArgb(
        themeStyle = settings.themeStyle,
        themeMode = settings.themeMode,
        accentColor = settings.accentColor,
        customAccentColor = settings.customAccentColor,
        systemDark = systemDark,
    )
}

data class MonthWidgetCell(
    val date: LocalDate?,
    val colorArgb: Long?,
    val isToday: Boolean,
)

data class MonthWidgetData(
    val yearMonth: YearMonth,
    val cells: List<MonthWidgetCell>,
    val palette: WidgetPaletteArgb,
)

/** 桌面月历小组件：显示本月网格，点击日期进入当天详情。 */
class MonthCalendarWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode get() = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = context.appContainer
        val today = LocalDate.now()
        val ym = YearMonth.from(today)
        val shifts = container.shiftRepository.getRange(ym.atDay(1), ym.atEndOfMonth()).groupBy { it.date }
        val statuses = runCatching { container.statusRepository.getAll() }
            .getOrDefault(ShiftStatus.BUILT_INS)
        val statusById = statuses.associateBy { it.id }
        val offset = ym.atDay(1).dayOfWeek.value - 1
        val cells = buildList {
            repeat(offset) { add(MonthWidgetCell(null, null, false)) }
            for (day in 1..ym.lengthOfMonth()) {
                val date = ym.atDay(day)
                val color = shifts[date]?.firstOrNull()?.let { shift ->
                    statusById[shift.statusId]?.colorArgb
                }
                add(MonthWidgetCell(date, color, date == today))
            }
            while (size % 7 != 0) add(MonthWidgetCell(null, null, false))
        }
        val data = MonthWidgetData(ym, cells, loadPalette(context))
        provideContent { MonthWidgetContent(data) }
    }
}

class MonthWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget get() = MonthCalendarWidget()
}

@Composable
private fun MonthWidgetContent(data: MonthWidgetData) {
    val palette = data.palette
    val onSurface = ColorProvider(Color(palette.onSurface))
    val secondary = ColorProvider(Color(palette.onSurfaceVariant))
    val primary = ColorProvider(Color(palette.primary))
    val todayBg = ColorProvider(Color(palette.primaryContainer))
    val size = LocalSize.current
    val rows = data.cells.chunked(7)
    val rowHeight = ((size.height - 34.dp) / rows.size.coerceAtLeast(1)).coerceIn(16.dp, 42.dp)
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(Color(palette.surface)))
            .cornerRadius(20.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Text(
            text = "${data.yearMonth.year} 年 ${data.yearMonth.monthValue} 月",
            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = onSurface),
        )
        Spacer(GlanceModifier.height(2.dp))
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                Text(
                    text = label,
                    modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(fontSize = 9.sp, color = secondary),
                )
            }
        }
        rows.forEach { row ->
            Row(modifier = GlanceModifier.fillMaxWidth().height(rowHeight)) {
                for (i in 0 until 7) {
                    val cell = row.getOrNull(i)
                    if (cell?.date == null) {
                        Spacer(GlanceModifier.defaultWeight().fillMaxHeight())
                    } else {
                        val color = cell.colorArgb?.let { ColorProvider(Color(it)) } ?: secondary
                        var modifier = GlanceModifier
                            .defaultWeight()
                            .fillMaxHeight()
                            .padding(1.dp)
                            .clickable(dayIntent(cell.date))
                        if (cell.isToday) modifier = modifier.background(todayBg).cornerRadius(6.dp)
                        Box(
                            modifier = modifier,
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = cell.date.dayOfMonth.toString(),
                                style = TextStyle(
                                    fontSize = 11.sp,
                                    fontWeight = if (cell.colorArgb != null || cell.isToday) FontWeight.Bold else FontWeight.Normal,
                                    color = if (cell.isToday) primary else color,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

data class NextDutyWidgetData(
    val change: NextDuty?,
    val palette: WidgetPaletteArgb,
)

/** “下一次状态变化”小组件。 */
class NextDutyWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode get() = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = context.appContainer
        val today = LocalDate.now()
        val shifts = container.shiftRepository.getRange(today, today.plusDays(400))
        val statuses = runCatching { container.statusRepository.getAll() }
            .getOrDefault(ShiftStatus.BUILT_INS)
        val insights = ScheduleInsightCalculator.build(shifts.groupBy { it.date }, statuses, today)
        val data = NextDutyWidgetData(insights.nextChange, loadPalette(context))
        provideContent { NextDutyWidgetContent(data) }
    }
}

class NextDutyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget get() = NextDutyWidget()
}

@Composable
private fun NextDutyWidgetContent(data: NextDutyWidgetData) {
    val palette = data.palette
    val onSurface = ColorProvider(Color(palette.onSurface))
    val secondary = ColorProvider(Color(palette.onSurfaceVariant))
    val primary = ColorProvider(Color(palette.primary))
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(Color(palette.surface)))
            .cornerRadius(20.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clickable(
                actionStartActivity<MainActivity>(
                    actionParametersOf(WidgetParams.NAV_ACTION to MainActivity.ACTION_OPEN_CALENDAR)
                )
            ),
    ) {
        DutyRow("下一次状态变化", data.change, primary, expected = onSurface, secondary = secondary)
    }
}

@Composable
private fun DutyRow(
    title: String,
    duty: NextDuty?,
    primary: ColorProvider,
    expected: ColorProvider,
    secondary: ColorProvider,
) {
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.CenterVertically) {
        Text(
            text = title,
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(fontSize = 11.sp, color = secondary),
        )
        if (duty == null) {
            Text("暂无", style = TextStyle(fontSize = 12.sp, color = expected))
        } else {
            val countdown = when (duty.daysUntil) {
                0L -> "今天"
                1L -> "明天"
                else -> "${duty.daysUntil} 天后"
            }
            Text(
                text = "$countdown · ${duty.statusName}",
                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = primary),
                maxLines = 1,
            )
        }
    }
}

private fun dayIntent(date: LocalDate): androidx.glance.action.Action =
    actionStartActivity<MainActivity>(
        actionParametersOf(
            WidgetParams.NAV_ACTION to MainActivity.ACTION_OPEN_DAY,
            WidgetParams.NAV_DATE to date.toString(),
        )
    )
