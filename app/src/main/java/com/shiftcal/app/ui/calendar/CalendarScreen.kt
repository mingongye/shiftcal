package com.shiftcal.app.ui.calendar

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shiftcal.app.data.CalendarViewMode
import com.shiftcal.app.data.CopyMode
import com.shiftcal.app.domain.calendar.CalendarRange
import com.shiftcal.app.domain.calendar.LunarInfo
import com.shiftcal.app.domain.calendar.ScheduleInsights
import com.shiftcal.app.domain.calendar.SpecialDateCalculator
import com.shiftcal.app.domain.calendar.UpcomingSpecialDate
import com.shiftcal.app.domain.model.Shift
import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.domain.model.toHourMinute
import com.shiftcal.app.domain.parser.ShiftTextParser
import com.shiftcal.app.ui.common.TodayIcon
import com.shiftcal.app.ui.common.EmptyState
import com.shiftcal.app.ui.common.SectionCard
import com.shiftcal.app.ui.common.TimePickerDialog
import com.shiftcal.app.ui.common.statusTint
import com.shiftcal.app.ui.theme.LocalFontScale
import com.shiftcal.app.ui.theme.LocalHeroGradient
import kotlinx.coroutines.flow.collect
import com.shiftcal.app.ui.theme.appCorner
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneOffset

private val WEEK_HEADERS = listOf("一", "二", "三", "四", "五", "六", "日")

/** 捏合手势触发切换的累计缩放阈值。 */
private const val PINCH_THRESHOLD = 1.25f

/** 跟随系统日期变化刷新“今日”标记，跨午夜或长时间停留时也保持正确。 */
@Composable
private fun rememberToday(): LocalDate {
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = LocalDateTime.now()
            val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay()
            delay(Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1_000L))
            today = LocalDate.now()
        }
    }
    return today
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    viewModel: CalendarViewModel,
    onOpenCycle: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenYear: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenSpecialDates: () -> Unit = {},
    onOpenDateCalc: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val today = rememberToday()
    var showBatchDialog by remember { mutableStateOf(false) }
    var showDateJump by remember { mutableStateOf(false) }
    var swipeCommit by remember { mutableStateOf(false) }
    val insights by viewModel.insights.collectAsStateWithLifecycle()
    val specialDates by viewModel.specialDates.collectAsStateWithLifecycle()
    val upcomingSpecial = remember(specialDates, today) {
        SpecialDateCalculator.upcomingAll(specialDates, today)
    }
    val scope = rememberCoroutineScope()
    // 手势翻页时关闭 AnimatedContent 的额外过渡，避免与跟手分页动画叠加
    fun commitPage(action: () -> Unit) {
        swipeCommit = true
        action()
        scope.launch {
            delay(800)
            swipeCommit = false
        }
    }
    LaunchedEffect(state.yearMonth, state.selectedDate) {
        swipeCommit = false
    }

    LaunchedEffect(state.messageId) {
        val text = state.message ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = text,
            actionLabel = if (state.undoAvailable) "撤销" else null,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undoLastAction()
        viewModel.dismissMessage(state.messageId)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (!state.settingsLoaded) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                Spacer(Modifier.height(20.dp))

                PeriodHeader(
                    yearMonth = state.yearMonth,
                    selectedDate = state.selectedDate,
                    viewMode = state.viewMode,
                    compact = false,
                    onPrev = {
                        if (state.viewMode == CalendarViewMode.MONTH) viewModel.prevMonth()
                        else viewModel.prevWeek()
                    },
                    onNext = {
                        if (state.viewMode == CalendarViewMode.MONTH) viewModel.nextMonth()
                        else viewModel.nextWeek()
                    },
                    onToday = viewModel::goToToday,
                    onToggleMode = { mode -> viewModel.setViewMode(mode) },
                    onOpenSettings = onOpenSettings,
                    cleanHeader = state.settings.cleanHeader,
                    onOpenYear = onOpenYear,
                    onOpenSearch = onOpenSearch,
                    onOpenSpecialDates = onOpenSpecialDates,
                    onOpenDateCalc = onOpenDateCalc,
                    onOpenDateJump = { showDateJump = true },
                )

            // 日历主体：左右滑动翻页 + 双指捏合切换月 / 周
            SectionCard(contentPadding = PaddingValues(12.dp)) {
                CalendarGestures(
                    currentMode = state.viewMode,
                    onModeChange = { viewModel.setViewMode(it) },
                ) {
                    AnimatedContent(
                        targetState = state.viewMode,
                        transitionSpec = {
                            (
                                fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                                    scaleIn(
                                        tween(360, easing = FastOutSlowInEasing),
                                        initialScale = 0.98f,
                                    )
                                ) togetherWith (
                                fadeOut(tween(220, easing = FastOutSlowInEasing)) +
                                    scaleOut(
                                        tween(280, easing = FastOutSlowInEasing),
                                        targetScale = 0.98f,
                                    )
                                ) using SizeTransform(clip = false) { _, _ ->
                                tween(360, easing = FastOutSlowInEasing)
                            }
                        },
                        contentAlignment = Alignment.TopCenter,
                        label = "mode",
                    ) { mode ->
                        if (mode == CalendarViewMode.MONTH) {
                            Column {
                                WeekHeaderRow()
                                Spacer(Modifier.height(6.dp))
                                AnimatedContent(
                                    targetState = state.yearMonth,
                                    transitionSpec = {
                                        if (swipeCommit) {
                                            EnterTransition.None togetherWith ExitTransition.None
                                        } else {
                                        val forward = targetState > initialState
                                        (
                                            slideInHorizontally(
                                                tween(300, easing = FastOutSlowInEasing),
                                            ) { w -> if (forward) w else -w } +
                                                fadeIn(tween(220, easing = FastOutSlowInEasing))
                                            ) togetherWith (
                                            slideOutHorizontally(
                                                tween(260, easing = FastOutSlowInEasing),
                                            ) { w -> if (forward) -w else w } +
                                                fadeOut(tween(180, easing = FastOutSlowInEasing))
                                            )
                                        }
                                    },
                                    label = "month",
                                ) { ym ->
                                    MonthPager(
                                        yearMonth = ym,
                                        shifts = state.shifts,
                                        notes = state.notes,
                                        statuses = state.statuses,
                                        selectedDate = state.selectedDate,
                                        today = today,
                                        showLunar = state.settings.showLunar,
                                        holidayRevision = state.holidayRevision,
                                        selectedDates = state.selectedDates,
                                        onSelect = { date ->
                                            if (state.selectedDates.isNotEmpty()) {
                                                viewModel.toggleSelection(date)
                                            } else {
                                                viewModel.selectDate(date)
                                            }
                                        },
                                        onToggleSelect = viewModel::toggleSelection,
                                        onLongSelect = { date -> viewModel.startSelection(date) },
                                        onDragSelection = viewModel::dragSelection,
                                        onOpenDay = { date ->
                                            if (state.selectedDates.isEmpty()) {
                                                viewModel.selectDate(date)
                                                onOpenDay(date)
                                            }
                                        },
                                        onCommitNext = { commitPage { viewModel.nextMonth() } },
                                        onCommitPrev = { commitPage { viewModel.prevMonth() } },
                                    )
                                }
                            }
                        } else {
                            // 只有跨周时才播放翻周动画；同一周内切换选中日不触发整页滑动
                            val weekStart = CalendarRange.weekDays(state.selectedDate).first()
                            AnimatedContent(
                                targetState = weekStart,
                                transitionSpec = {
                                    if (swipeCommit) {
                                        EnterTransition.None togetherWith ExitTransition.None
                                    } else {
                                    val forward = targetState > initialState
                                    (
                                        slideInHorizontally(
                                            tween(300, easing = FastOutSlowInEasing),
                                        ) { w -> if (forward) w else -w } +
                                            fadeIn(tween(220, easing = FastOutSlowInEasing))
                                        ) togetherWith (
                                        slideOutHorizontally(
                                            tween(260, easing = FastOutSlowInEasing),
                                        ) { w -> if (forward) -w else w } +
                                            fadeOut(tween(180, easing = FastOutSlowInEasing))
                                        )
                                    }
                                },
                                label = "week",
                            ) { date ->
                                WeekPager(
                                    selectedDate = state.selectedDate,
                                    shifts = state.shifts,
                                    notes = state.notes,
                                    statuses = state.statuses,
                                    today = today,
                                    showLunar = state.settings.showLunar,
                                    holidayRevision = state.holidayRevision,
                                    compact = state.settings.weekCompact,
                                    selectedDates = state.selectedDates,
                                    onSelect = { selected ->
                                        if (state.selectedDates.isNotEmpty()) {
                                            viewModel.toggleSelection(selected)
                                        } else {
                                            viewModel.selectDate(selected)
                                        }
                                    },
                                    onToggleSelect = viewModel::toggleSelection,
                                    onLongSelect = { viewModel.startSelection(it) },
                                    onDragSelection = viewModel::dragSelection,
                                    onOpenDay = { date ->
                                        if (state.selectedDates.isEmpty()) {
                                            viewModel.selectDate(date)
                                            onOpenDay(date)
                                        }
                                    },
                                    onCommitNext = { commitPage { viewModel.nextWeek() } },
                                    onCommitPrev = { commitPage { viewModel.prevWeek() } },
                                )
                            }
                        }
                    }
                }
            }

            // 批量选择操作栏
            if (state.selectedDates.isNotEmpty()) {
                SectionCard(contentPadding = PaddingValues(14.dp)) {
                    Text(
                        text = "已选择 ${state.selectedDates.size} 天",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "点击日期继续增减选择，长按进入批量选择。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { showBatchDialog = true },
                            modifier = Modifier.weight(1f),
                        ) { Text("设为状态") }
                        OutlinedButton(
                            onClick = { viewModel.clearDates(state.selectedDates) },
                            modifier = Modifier.weight(1f),
                        ) { Text("清空") }
                    }
                    Spacer(Modifier.height(6.dp))
                    TextButton(
                        onClick = viewModel::clearSelection,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("取消选择") }
                }
            }

            // 选中日摘要
            val selectedShifts = state.shifts[state.selectedDate].orEmpty()
                .sortedByStatus(state.statuses)
            val selectedNote = state.notes[state.selectedDate]
            SectionCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val firstStatus = selectedShifts.firstOrNull()?.let { state.statusOf(it) }
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(42.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(statusTint(firstStatus)),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ShiftTextParser.dateLabel(state.selectedDate),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (state.settings.showLunar) {
                            val lunarText = remember(state.selectedDate, state.holidayRevision) {
                                val lunar = LunarInfo.lunarDateLabel(state.selectedDate)
                                val label = LunarInfo.label(state.selectedDate)
                                if (label != lunar) "$lunar · $label" else lunar
                            }
                            Text(
                                text = lunarText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!state.settingsLoaded) {
                            // 数据尚未读取完成：预留一行高度，避免先显示“暂无安排”再切换
                            Spacer(Modifier.height(2.dp))
                            Spacer(Modifier.height(20.dp))
                        } else {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = buildAnnotatedString {
                                    if (selectedShifts.isEmpty()) {
                                        withStyle(
                                            SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        ) {
                                            append("暂无安排")
                                        }
                                    } else {
                                        selectedShifts.forEachIndexed { index, shift ->
                                            if (index > 0) append("    ")
                                            val status = state.statusOf(shift)
                                            withStyle(SpanStyle(color = statusTint(status))) {
                                                append(
                                                    if (status != null) shift.displayText(status)
                                                    else "未知状态"
                                                )
                                            }
                                        }
                                    }
                                    if (!selectedNote.isNullOrBlank()) {
                                        append("  备注：")
                                        withStyle(
                                            SpanStyle(color = MaterialTheme.colorScheme.onSurface)
                                        ) {
                                            append(selectedNote)
                                        }
                                    }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = { onOpenDay(state.selectedDate) },
                        shape = RoundedCornerShape(12.dp.appCorner),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) { Text("编辑") }
                }
            }

            ScheduleInsightsCard(
                insights = insights,
                upcomingSpecial = upcomingSpecial,
                onOpenSpecialDates = onOpenSpecialDates,
            )

            val hasMonthData = state.shifts.keys.any { YearMonth.from(it) == state.yearMonth }
            AnimatedVisibility(
                // 数据读取完成前不要闪现空月份提示
                visible = state.settingsLoaded && !hasMonthData,
                enter = expandVertically(tween(320, easing = FastOutSlowInEasing)) +
                    fadeIn(tween(260, easing = FastOutSlowInEasing)),
                exit = shrinkVertically(tween(240, easing = FastOutSlowInEasing)) +
                    fadeOut(tween(180, easing = FastOutSlowInEasing)),
            ) {
                // 空月份提示：放在页面最下方，保持紧凑并自带底部留白。
                SectionCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "本月暂无安排",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = "导入或循环班表快速开始",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenImport,
                            shape = RoundedCornerShape(10.dp.appCorner),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.heightIn(min = 32.dp),
                        ) {
                            Text("导入", style = MaterialTheme.typography.labelMedium)
                        }
                        FilledTonalButton(
                            onClick = onOpenCycle,
                            shape = RoundedCornerShape(10.dp.appCorner),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.heightIn(min = 32.dp),
                        ) {
                            Text("循环班表", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
                }
            }
        }
        }
    }

    if (state.pendingCopyChoice) {
        AlertDialog(
            onDismissRequest = viewModel::cancelCopyChoice,
            title = { Text("目标月已有安排") },
            text = { Text("${state.copyTarget?.monthValue} 月已有安排记录，请选择复制方式。") },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmCopy(CopyMode.OVERWRITE_MONTH) }) {
                    Text("覆盖该月")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.confirmCopy(CopyMode.FILL_EMPTY) }) {
                    Text("仅填充空档")
                }
            },
        )
    }

    if (showBatchDialog && state.selectedDates.isNotEmpty()) {
        BatchStatusDialog(
            statuses = state.statuses,
            onDismiss = { showBatchDialog = false },
            onConfirm = { status, start, end ->
                viewModel.applyBatchStatus(state.selectedDates, status, start, end)
                showBatchDialog = false
            },
        )
    }

    if (showDateJump) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.selectedDate
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDateJump = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val date = java.time.Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC).toLocalDate()
                        viewModel.selectDate(date)
                    }
                    showDateJump = false
                }) { Text("跳转") }
            },
            dismissButton = {
                TextButton(onClick = { showDateJump = false }) { Text("取消") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (state.settingsLoaded && !state.settings.onboardingSeen) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("欢迎使用日历") },
            text = {
                Text(
                    "可以在日历里直接点击日期添加状态，也可以用循环班表批量生成，或者导入现成排班文本，或交给 AI 解析较乱的文本。\n\n" +
                        "长按日期可以进入批量选择，设置页可以调整主题、字体、农历显示和小组件。",
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.completeOnboarding() }) { Text("开始使用") }
            },
        )
    }
}

@Composable
private fun ScheduleInsightsCard(
    insights: ScheduleInsights,
    upcomingSpecial: List<UpcomingSpecialDate>,
    onOpenSpecialDates: () -> Unit,
) {
    val festival = insights.nextFestival
    val holiday = insights.nextHoliday
    if (insights.nextChange == null &&
        festival == null && holiday == null && upcomingSpecial.isEmpty()
    ) {
        return
    }
    SectionCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        TextButton(
            onClick = onOpenSpecialDates,
            contentPadding = PaddingValues(0.dp),
        ) { Text("倒数日") }
        val duty = insights.nextChange
        if (duty != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = countdownText(duty.daysUntil),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "${duty.date.monthValue}/${duty.date.dayOfMonth} ${duty.statusName}" +
                        if (duty.timeRange.isNotEmpty()) " ${duty.timeRange}" else "",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Text(
                text = "暂无状态变化",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val hasOtherCountdowns = holiday != null || festival != null || upcomingSpecial.isNotEmpty()
        if (duty != null && hasOtherCountdowns) {
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            )
            Spacer(Modifier.height(8.dp))
        }
        holiday?.let {
            Text(
                text = "距离「${it.name}」${countdownText(it.daysUntil)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
            )
        }
        if (festival != null && festival.name != holiday?.name) {
            Text(
                text = "下一个节日「${festival.name}」${countdownText(festival.daysUntil)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
            )
        }
        upcomingSpecial.take(2).forEach { item ->
            val extra = when (item.kind) {
                com.shiftcal.app.domain.calendar.SpecialDateKind.BIRTHDAY -> "${item.years} 岁"
                com.shiftcal.app.domain.calendar.SpecialDateKind.ANNIVERSARY -> "${item.years} 周年"
                else -> ""
            }
            Text(
                text = "• ${item.title}：${countdownText(item.daysUntil)}" +
                    if (extra.isNotEmpty()) "（$extra）" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

private fun countdownText(days: Long): String = when {
    days == 0L -> "今天"
    days == 1L -> "明天"
    else -> "${days} 天后"
}

/**
 * 日历主体的手势容器：只处理双指捏合切换月 / 周。
 * 单指横向翻页由 [MonthPager] / [WeekPager] 自己处理，以便同时显示相邻页面。
 */
@Composable
private fun CalendarGestures(
    currentMode: CalendarViewMode,
    onModeChange: (CalendarViewMode) -> Unit,
    content: @Composable () -> Unit,
) {
    val mode by rememberUpdatedState(currentMode)
    val onMode by rememberUpdatedState(onModeChange)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var zoom = 1f
                    var multiTouch = false
                    var modeSwitched = false
                    do {
                        // 在 Initial 阶段处理，早于外层纵向滚动拿到事件，捏合时不会误触滚动
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2) {
                            multiTouch = true
                            event.changes.forEach { it.consume() }
                            val gestureZoom = event.calculateZoom()
                            if (gestureZoom != 1f) {
                                zoom *= gestureZoom
                                when {
                                    !modeSwitched && zoom > PINCH_THRESHOLD && mode == CalendarViewMode.MONTH -> {
                                        onMode(CalendarViewMode.WEEK)
                                        modeSwitched = true
                                        zoom = 1f
                                    }
                                    !modeSwitched && zoom < 1f / PINCH_THRESHOLD && mode == CalendarViewMode.WEEK -> {
                                        onMode(CalendarViewMode.MONTH)
                                        modeSwitched = true
                                        zoom = 1f
                                    }
                                }
                            }
                        } else if (multiTouch) {
                            event.changes.forEach { if (it.pressed) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        content()
    }
}

/** 一页日历里各个日期在窗口中的实际位置，拖动选择时用来判断当前手指落在哪一天。 */
private class DateHitTargets {
    private val bounds = mutableMapOf<LocalDate, Rect>()
    var originInRoot: Offset = Offset.Zero

    fun record(date: LocalDate, rect: Rect) {
        bounds[date] = rect
    }

    fun dateAt(position: Offset): LocalDate? {
        val pointInRoot = originInRoot + position
        return bounds.entries.firstOrNull { (_, rect) -> rect.contains(pointInRoot) }?.key
    }
}

private enum class SelectionWaitOutcome { TAP, DRAG, CANCEL }

/**
 * 浮动在日期格/周行上方的整页选择手势。它不处理选择模式之外的单击和双击；
 * 那些仍交给格子自己的 detectTapGestures。这样单点选日、双击进详情和翻页行为保持不变。
 */
@Composable
private fun rememberDateRangeSelectionModifier(
    hitTargets: DateHitTargets,
    selectedDates: Set<LocalDate>,
    onLongSelect: (LocalDate) -> Unit,
    onToggleSelect: (LocalDate) -> Unit,
    onDragSelection: (Set<LocalDate>, LocalDate, LocalDate) -> Unit,
): Modifier {
    val haptic = LocalHapticFeedback.current
    val currentSelectedDates by rememberUpdatedState(selectedDates)
    val currentOnLongSelect by rememberUpdatedState(onLongSelect)
    val currentOnToggleSelect by rememberUpdatedState(onToggleSelect)
    val currentOnDragSelection by rememberUpdatedState(onDragSelection)

    return Modifier
        .onGloballyPositioned { hitTargets.originInRoot = it.localToRoot(Offset.Zero) }
        .pointerInput(hitTargets) {
            detectDateRangeSelection(
                hitTargets = hitTargets,
                selectedDates = { currentSelectedDates },
                onLongSelect = { date ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    currentOnLongSelect(date)
                },
                onToggleSelect = { date -> currentOnToggleSelect(date) },
                onDragSelection = { base, anchor, current ->
                    currentOnDragSelection(base, anchor, current)
                },
            )
        }
}

private suspend fun PointerInputScope.detectDateRangeSelection(
    hitTargets: DateHitTargets,
    selectedDates: () -> Set<LocalDate>,
    onLongSelect: (LocalDate) -> Unit,
    onToggleSelect: (LocalDate) -> Unit,
    onDragSelection: (Set<LocalDate>, LocalDate, LocalDate) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val anchor = hitTargets.dateAt(down.position) ?: return@awaitEachGesture
        val initial = selectedDates()
        val selecting = initial.isNotEmpty()
        var hovered = anchor
        val longPressTimeout = viewConfiguration.longPressTimeoutMillis
        val touchSlop = viewConfiguration.touchSlop

        val outcome = withTimeoutOrNull(longPressTimeout) {
            var result: SelectionWaitOutcome? = null
            while (result == null) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id }
                val multiplePointers = event.changes.count { it.pressed } > 1
                when {
                    change == null || multiplePointers -> result = SelectionWaitOutcome.CANCEL
                    !change.pressed -> result = if (selecting) SelectionWaitOutcome.TAP else SelectionWaitOutcome.CANCEL
                    (change.position - down.position).getDistance() > touchSlop -> {
                        if (selecting) {
                            change.consume()
                            hovered = hitTargets.dateAt(change.position) ?: anchor
                            result = SelectionWaitOutcome.DRAG
                        } else {
                            // 还没进入选择模式：让横向翻页或纵向滚动正常接管。
                            result = SelectionWaitOutcome.CANCEL
                        }
                    }
                }
            }
            result
        }

        if (!selecting) {
            // 只有按满长按阈值才开始拖动选择；提前松手、移动或多指都交回原来的手势。
            if (outcome != null) return@awaitEachGesture
            onDragSelection(emptySet(), anchor, anchor)
            dragDateSelection(down.id, hitTargets, emptySet(), anchor, anchor, onDragSelection)
            return@awaitEachGesture
        }

        when (outcome) {
            null -> {
                // 选择模式内长按：加入该日并反馈；之后松手不能把它重新切换掉。
                onLongSelect(anchor)
                onDragSelection(initial, anchor, anchor)
                hovered = anchor
            }
            SelectionWaitOutcome.DRAG -> onDragSelection(initial, anchor, hovered)
            SelectionWaitOutcome.TAP -> {
                onToggleSelect(anchor)
                return@awaitEachGesture
            }
            SelectionWaitOutcome.CANCEL -> return@awaitEachGesture
        }

        dragDateSelection(down.id, hitTargets, initial, anchor, hovered, onDragSelection)
    }
}

private suspend fun AwaitPointerEventScope.dragDateSelection(
    pointerId: PointerId,
    hitTargets: DateHitTargets,
    base: Set<LocalDate>,
    anchor: LocalDate,
    startDate: LocalDate,
    onDragSelection: (Set<LocalDate>, LocalDate, LocalDate) -> Unit,
) {
    var previous = startDate
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
        if (event.changes.count { it.pressed } > 1) break
        if (!change.pressed) break
        change.consume()
        val date = hitTargets.dateAt(change.position) ?: continue
        if (date != previous) {
            previous = date
            onDragSelection(base, anchor, date)
        }
    }
}

/**
 * 跟手横向分页容器：当前页与相邻页同时排布，拖动时相邻页从屏幕边缘滑入；
 * 松手后按位移决定翻页或回弹，翻页完成才提交到 ViewModel。
 */
@Composable
private fun SwipePager(
    enabled: Boolean = true,
    onCommitNext: () -> Unit,
    onCommitPrev: () -> Unit,
    content: @Composable (dragPx: Float, widthPx: Int) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var widthPx by remember { mutableStateOf(0) }
    var dragPx by remember { mutableStateOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }

    fun settle(target: Float, commit: Int) {
        settleJob?.cancel()
        settleJob = scope.launch {
            animate(
                initialValue = dragPx,
                targetValue = target,
                animationSpec = tween(280, easing = FastOutSlowInEasing),
            ) { value, _ ->
                dragPx = value
            }
            if (commit != 0) {
                if (commit > 0) onCommitNext() else onCommitPrev()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { widthPx = it.width }
            .clipToBounds()
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = {
                        settleJob?.cancel()
                        settleJob = null
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        if (widthPx > 0) {
                            change.consume()
                            dragPx = (dragPx + dragAmount)
                                .coerceIn(-widthPx.toFloat(), widthPx.toFloat())
                        }
                    },
                    onDragEnd = {
                        if (widthPx > 0) {
                            val threshold = widthPx * 0.22f
                            val target = when {
                                dragPx <= -threshold -> -widthPx.toFloat()
                                dragPx >= threshold -> widthPx.toFloat()
                                else -> 0f
                            }
                            if (target != 0f) {
                                settle(target, if (target < 0f) 1 else -1)
                            } else {
                                settle(0f, 0)
                            }
                        }
                    },
                    onDragCancel = {
                        if (dragPx != 0f) settle(0f, 0)
                    },
                )
            },
    ) {
        content(dragPx, widthPx)
    }
}

@Composable
private fun MonthPager(
    yearMonth: YearMonth,
    shifts: Map<LocalDate, List<Shift>>,
    notes: Map<LocalDate, String>,
    statuses: List<ShiftStatus>,
    selectedDate: LocalDate,
    today: LocalDate,
    showLunar: Boolean,
    holidayRevision: Int,
    selectedDates: Set<LocalDate>,
    onSelect: (LocalDate) -> Unit,
    onToggleSelect: (LocalDate) -> Unit,
    onLongSelect: (LocalDate) -> Unit,
    onDragSelection: (Set<LocalDate>, LocalDate, LocalDate) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onCommitNext: () -> Unit,
    onCommitPrev: () -> Unit,
) {
    SwipePager(
        enabled = selectedDates.isEmpty(),
        onCommitNext = onCommitNext,
        onCommitPrev = onCommitPrev,
    ) { dragPx, widthPx ->
        if (dragPx > 0.5f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { translationX = dragPx - widthPx },
            ) {
                MonthGrid(
                    yearMonth = yearMonth.minusMonths(1),
                    shifts = shifts,
                    notes = notes,
                    statuses = statuses,
                    selectedDate = selectedDate,
                    today = today,
                    showLunar = showLunar,
                    holidayRevision = holidayRevision,
                    selectedDates = selectedDates,
                    onSelect = onSelect,
                    onToggleSelect = onToggleSelect,
                    onLongSelect = onLongSelect,
                    onDragSelection = onDragSelection,
                    onOpenDay = onOpenDay,
                )
            }
        } else if (dragPx < -0.5f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { translationX = dragPx + widthPx },
            ) {
                MonthGrid(
                    yearMonth = yearMonth.plusMonths(1),
                    shifts = shifts,
                    notes = notes,
                    statuses = statuses,
                    selectedDate = selectedDate,
                    today = today,
                    showLunar = showLunar,
                    holidayRevision = holidayRevision,
                    selectedDates = selectedDates,
                    onSelect = onSelect,
                    onToggleSelect = onToggleSelect,
                    onLongSelect = onLongSelect,
                    onDragSelection = onDragSelection,
                    onOpenDay = onOpenDay,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = dragPx },
        ) {
            MonthGrid(
                yearMonth = yearMonth,
                shifts = shifts,
                notes = notes,
                statuses = statuses,
                selectedDate = selectedDate,
                today = today,
                showLunar = showLunar,
                holidayRevision = holidayRevision,
                selectedDates = selectedDates,
                onSelect = onSelect,
                onToggleSelect = onToggleSelect,
                onLongSelect = onLongSelect,
                onDragSelection = onDragSelection,
                onOpenDay = onOpenDay,
            )
        }
    }
}

@Composable
private fun WeekPager(
    selectedDate: LocalDate,
    shifts: Map<LocalDate, List<Shift>>,
    notes: Map<LocalDate, String>,
    statuses: List<ShiftStatus>,
    today: LocalDate,
    showLunar: Boolean,
    holidayRevision: Int,
    compact: Boolean,
    selectedDates: Set<LocalDate>,
    onSelect: (LocalDate) -> Unit,
    onToggleSelect: (LocalDate) -> Unit,
    onLongSelect: (LocalDate) -> Unit,
    onDragSelection: (Set<LocalDate>, LocalDate, LocalDate) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onCommitNext: () -> Unit,
    onCommitPrev: () -> Unit,
) {
    SwipePager(
        enabled = selectedDates.isEmpty(),
        onCommitNext = onCommitNext,
        onCommitPrev = onCommitPrev,
    ) { dragPx, widthPx ->
        if (dragPx > 0.5f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { translationX = dragPx - widthPx },
            ) {
                WeekView(
                    selectedDate = selectedDate.minusWeeks(1),
                    shifts = shifts,
                    notes = notes,
                    statuses = statuses,
                    today = today,
                    showLunar = showLunar,
                    holidayRevision = holidayRevision,
                    compact = compact,
                    selectedDates = selectedDates,
                    onSelect = onSelect,
                    onToggleSelect = onToggleSelect,
                    onLongSelect = onLongSelect,
                    onDragSelection = onDragSelection,
                    onOpenDay = onOpenDay,
                )
            }
        } else if (dragPx < -0.5f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { translationX = dragPx + widthPx },
            ) {
                WeekView(
                    selectedDate = selectedDate.plusWeeks(1),
                    shifts = shifts,
                    notes = notes,
                    statuses = statuses,
                    today = today,
                    showLunar = showLunar,
                    holidayRevision = holidayRevision,
                    compact = compact,
                    selectedDates = selectedDates,
                    onSelect = onSelect,
                    onToggleSelect = onToggleSelect,
                    onLongSelect = onLongSelect,
                    onDragSelection = onDragSelection,
                    onOpenDay = onOpenDay,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = dragPx },
        ) {
            WeekView(
                selectedDate = selectedDate,
                shifts = shifts,
                notes = notes,
                statuses = statuses,
                today = today,
                showLunar = showLunar,
                holidayRevision = holidayRevision,
                compact = compact,
                selectedDates = selectedDates,
                onSelect = onSelect,
                onToggleSelect = onToggleSelect,
                onLongSelect = onLongSelect,
                onDragSelection = onDragSelection,
                onOpenDay = onOpenDay,
            )
        }
    }
}

@Composable
private fun PeriodHeader(
    yearMonth: YearMonth,
    selectedDate: LocalDate,
    viewMode: CalendarViewMode,
    compact: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onToggleMode: (CalendarViewMode) -> Unit,
    onOpenSettings: () -> Unit,
    cleanHeader: Boolean,
    onOpenYear: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSpecialDates: () -> Unit,
    onOpenDateCalc: () -> Unit,
    onOpenDateJump: () -> Unit,
) {
    val contentColor = if (cleanHeader) MaterialTheme.colorScheme.onSurface else Color.White
    val headerShape = RoundedCornerShape(24.dp.appCorner)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(headerShape)
            .then(
                if (cleanHeader) {
                    Modifier
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, headerShape)
                } else {
                    Modifier.background(Brush.linearGradient(LocalHeroGradient.current))
                }
            )
            .padding(horizontal = 10.dp, vertical = if (compact) 5.dp else 12.dp),
    ) {
        var menuExpanded by remember { mutableStateOf(false) }
        Column(verticalArrangement = Arrangement.spacedBy(if (compact) 0.dp else 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 左右各留出设置按钮的宽度，保证月份标题居中
                Spacer(Modifier.width(40.dp))
                IconButton(
                    onClick = onPrev,
                    modifier = Modifier.size(40.dp),
                ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上一页", tint = contentColor) }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AnimatedContent(
                        targetState = viewMode,
                        transitionSpec = {
                            val toWeek = targetState == CalendarViewMode.WEEK
                            (
                                fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                                    slideInVertically(tween(340, easing = FastOutSlowInEasing)) { h ->
                                        if (toWeek) h / 4 else -h / 4
                                    }
                                ) togetherWith (
                                fadeOut(tween(220, easing = FastOutSlowInEasing)) +
                                    slideOutVertically(tween(280, easing = FastOutSlowInEasing)) { h ->
                                        if (toWeek) -h / 4 else h / 4
                                    }
                                )
                        },
                        contentAlignment = Alignment.Center,
                        label = "periodTitle",
                    ) { mode ->
                        if (mode == CalendarViewMode.MONTH) {
                            Text(
                                text = "${yearMonth.year} 年 ${yearMonth.monthValue} 月",
                                style = MaterialTheme.typography.titleLarge,
                                color = contentColor,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                            )
                        } else {
                            Text(
                                text = CalendarRange.weekLabel(selectedDate),
                                style = MaterialTheme.typography.titleLarge,
                                color = contentColor,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onNext,
                    modifier = Modifier.size(40.dp),
                ) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下一页", tint = contentColor) }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "更多",
                            tint = contentColor,
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.width(238.dp),
                        shape = RoundedCornerShape(20.dp.appCorner),
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        shadowElevation = 12.dp,
                    ) {
                        CalendarMenuItem("年视图", "查看全年与年度统计", Icons.Default.DateRange) {
                            menuExpanded = false
                            onOpenYear()
                        }
                        CalendarMenuItem("搜索安排", "按状态、日期或备注查找", Icons.Default.Search) {
                            menuExpanded = false
                            onOpenSearch()
                        }
                        CalendarMenuItem("日期跳转", "直接跳到指定日期", TodayIcon) {
                            menuExpanded = false
                            onOpenDateJump()
                        }
                        CalendarMenuItem("日期推算", "计算两个日期相差天数", Icons.Default.DateRange) {
                            menuExpanded = false
                            onOpenDateCalc()
                        }
                        CalendarMenuItem("倒数日与纪念日", "生日、纪念日与倒数", Icons.Default.Star) {
                            menuExpanded = false
                            onOpenSpecialDates()
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        )
                        CalendarMenuItem("设置", "主题、字体与数据", Icons.Default.Settings) {
                            menuExpanded = false
                            onOpenSettings()
                        }
                    }
                }
            }

            AnimatedVisibility(visible = !compact) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 月 / 周 切换（手势之外的显式入口，保证可发现与可访问）
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp.appCorner))
                            .background(
                                if (cleanHeader) MaterialTheme.colorScheme.surface
                                else Color.White.copy(alpha = 0.16f)
                            )
                            .padding(3.dp),
                    ) {
                        ModeTab("月", viewMode == CalendarViewMode.MONTH, cleanHeader) {
                            onToggleMode(CalendarViewMode.MONTH)
                        } 
                        ModeTab("周", viewMode == CalendarViewMode.WEEK, cleanHeader) {
                            onToggleMode(CalendarViewMode.WEEK)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = onToday,
                        shape = RoundedCornerShape(18.dp.appCorner),
                        colors = ButtonDefaults.textButtonColors(contentColor = contentColor),
                    ) { Text("回到今天") }
                }
            }
        }
    }
}

@Composable
private fun CalendarMenuItem(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        modifier = Modifier
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(16.dp.appCorner)),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        leadingIcon = {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp.appCorner))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        },
        text = {
            Column {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        onClick = onClick,
    )
}

@Composable
private fun ModeTab(label: String, selected: Boolean, cleanHeader: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(15.dp.appCorner))
            .background(
                if (selected) {
                    if (cleanHeader) MaterialTheme.colorScheme.primary else Color.White
                } else {
                    Color.Transparent
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) {
                if (cleanHeader) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
            } else if (cleanHeader) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                Color.White
            },
        )
    }
}

@Composable
private fun WeekHeaderRow() {
    Row(modifier = Modifier.fillMaxWidth()) {
        WEEK_HEADERS.forEach { label ->
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MonthGrid(
    yearMonth: YearMonth,
    shifts: Map<LocalDate, List<Shift>>,
    notes: Map<LocalDate, String>,
    statuses: List<ShiftStatus>,
    selectedDate: LocalDate,
    today: LocalDate,
    showLunar: Boolean,
    holidayRevision: Int,
    selectedDates: Set<LocalDate>,
    onSelect: (LocalDate) -> Unit,
    onToggleSelect: (LocalDate) -> Unit,
    onLongSelect: (LocalDate) -> Unit,
    onDragSelection: (Set<LocalDate>, LocalDate, LocalDate) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
) {
    val statusById = remember(statuses) { statuses.associateBy { it.id } }
    val statusOrder = remember(statuses) {
        statuses.withIndex().associate { (index, status) -> status.id to index }
    }
    val cells = remember(yearMonth) { CalendarRange.monthGridDates(yearMonth) }
    val fontScale = LocalFontScale.current
    // 固定为 6 行的高度，但只渲染本月实际需要的周数；
    // 4/5 周月份在卡片底部留出空白，避免整页高度随月份跳动。
    val gridHeight = 64.dp * (fontScale * 6) + 5.dp
    val selectionMode = selectedDates.isNotEmpty()
    // 换月后必须换一张命中表，否则上一页残留的日期矩形会抢先命中新页的格子。
    val hitTargets = remember(yearMonth) { DateHitTargets() }
    val rangeSelectionModifier = rememberDateRangeSelectionModifier(
        hitTargets = hitTargets,
        selectedDates = selectedDates,
        onLongSelect = onLongSelect,
        onToggleSelect = onToggleSelect,
        onDragSelection = onDragSelection,
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(gridHeight)
            .then(rangeSelectionModifier),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        cells.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    if (date != null) {
                        val dayShifts = shifts[date].orEmpty()
                            .sortedBy { statusOrder[it.statusId] ?: Int.MAX_VALUE }
                        DayCell(
                            date = date,
                            shifts = dayShifts,
                            hasNote = !notes[date].isNullOrBlank(),
                            statusById = statusById,
                            isToday = date == today,
                            isSelected = date == selectedDate,
                            isBatchSelected = date in selectedDates,
                            selectionMode = selectionMode,
                            showLunar = showLunar,
                            holidayRevision = holidayRevision,
                            dimmed = YearMonth.from(date) != yearMonth,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelect(date) },
                            onLongClick = { onLongSelect(date) },
                            onDoubleClick = { onOpenDay(date) },
                            onBoundsChange = { rect -> hitTargets.record(date, rect) },
                        )
                    } else {
                        // 月初之前保持空白，与 DayCell 等高，保证所有行高度一致
                        Spacer(
                            Modifier
                                .weight(1f)
                                .padding(horizontal = 1.dp)
                                .height(64.dp * fontScale)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 月视图格子。
 *
 * 上班时间段拆成「开始 / 结束」两行，避免在窄格内被截断成「14:00-」。
 */
@Composable
private fun DayCell(
    date: LocalDate,
    shifts: List<Shift>,
    hasNote: Boolean = false,
    statusById: Map<String, ShiftStatus>,
    isToday: Boolean,
    isSelected: Boolean,
    isBatchSelected: Boolean = false,
    selectionMode: Boolean = false,
    showLunar: Boolean = false,
    holidayRevision: Int = 0,
    dimmed: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    onDoubleClick: () -> Unit = {},
    onBoundsChange: (Rect) -> Unit = {},
) {
    val fontScale = LocalFontScale.current
    val haptic = LocalHapticFeedback.current
    val firstStatus = shifts.firstOrNull()?.let {
        statusById[it.statusId] ?: ShiftStatus.fallback(it.statusId)
    }
    val firstColor = statusTint(firstStatus)
    val holiday = remember(date, holidayRevision) { LunarInfo.holiday(date) }
    val holidayWork = holiday?.isWork == true
    val holidayRest = holiday != null && !holiday.isWork
    val contentAlpha = if (dimmed) 0.38f else 1f
    val cellShape = RoundedCornerShape(12.dp.appCorner)
    val isTodaySelected = isToday && isSelected && !dimmed && !isBatchSelected
    val todayColor = when {
        showLunar && shifts.isNotEmpty() -> firstColor
        holidayWork -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.primary
    }
    val todayOnColor = if (todayColor.luminance() > 0.55f) {
        Color(0xFF1B1B1F)
    } else {
        Color.White
    }
    val todayProgress = remember { Animatable(if (isTodaySelected) 1f else 0f) }
    LaunchedEffect(isTodaySelected) {
        todayProgress.animateTo(
            targetValue = if (isTodaySelected) 1f else 0f,
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        )
    }
    val expandProgress = if (isToday && !dimmed) todayProgress.value else 0f
    fun todayMixed(base: Color): Color =
        if (isToday && !dimmed) lerp(base, todayOnColor, expandProgress) else base

    Box(
        modifier = modifier
            .onGloballyPositioned { onBoundsChange(it.boundsInRoot()) }
            .padding(horizontal = 1.dp)
            .height(64.dp * fontScale)
            .clip(cellShape)
            .background(
                when {
                    isBatchSelected -> MaterialTheme.colorScheme.primaryContainer
                    isSelected && !isToday ->
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                    else -> Color.Transparent
                }
            )
            .then(
                if (isSelected && !isBatchSelected && !isToday) {
                    Modifier.border(
                        width = 1.5.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        shape = cellShape,
                    )
                } else {
                    Modifier
                }
            )
            .drawBehind {
                if (isToday && !dimmed) {
                    val smallSize = 30.dp.toPx() * fontScale
                    val fullWidth = size.width
                    val fullHeight = size.height
                    val width = smallSize + (fullWidth - smallSize) * expandProgress
                    val height = smallSize + (fullHeight - smallSize) * expandProgress
                    val top = 4.dp.toPx() * (1f - expandProgress)
                    val left = (fullWidth - width) / 2f
                    val corner = 9.dp.toPx() + (12.dp.toPx() - 9.dp.toPx()) * expandProgress
                    drawRoundRect(
                        color = todayColor,
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        cornerRadius = CornerRadius(corner, corner),
                    )
                }
            }
            .then(
                if (selectionMode) {
                    // 批量选择期间统一由整页手势处理：点按增减、长按拖动连续选择。
                    Modifier
                } else {
                    Modifier.pointerInput(date) {
                        var longPressed = false
                        detectTapGestures(
                            onPress = {
                                if (tryAwaitRelease() && !longPressed) onClick()
                            },
                            onDoubleTap = { onDoubleClick() },
                            onLongPress = {
                                longPressed = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongClick()
                            },
                        )
                    }
                }
            )
            .padding(horizontal = 1.dp, vertical = 4.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (hasNote) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 3.dp, start = 3.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(
                        todayMixed(
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                alpha = 0.55f * contentAlpha,
                            )
                        )
                    ),
            )
        }
        if (shifts.size > 1) {
            Text(
                text = "+${shifts.size - 1}",
                fontSize = 9.sp,
                lineHeight = 9.sp,
                fontWeight = FontWeight.Medium,
                color = todayMixed(
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha)
                ),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 1.dp, end = 1.dp),
                maxLines = 1,
            )
        }
        // 月历文字跟随字体档位放大，格子高度同步变化，避免放大后被裁切
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.height(30.dp * fontScale),
                contentAlignment = Alignment.Center,
            ) {
                if (isToday && !dimmed) {
                    Text(
                        text = date.dayOfMonth.toString(),
                        style = TextStyle(
                            fontSize = 16.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        textAlign = TextAlign.Center,
                        color = todayOnColor,
                        maxLines = 1,
                    )
                } else {
                    Text(
                        text = date.dayOfMonth.toString(),
                        fontSize = 19.sp,
                        fontWeight = if (isSelected && !dimmed) FontWeight.Bold else FontWeight.SemiBold,
                        color = when {
                            dimmed -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f)
                            showLunar && shifts.isNotEmpty() -> firstColor
                            holidayWork -> MaterialTheme.colorScheme.onSurface
                            holidayRest -> MaterialTheme.colorScheme.primary
                            isSelected || date.dayOfWeek.value >= 6 -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                    )
                }
            }
            if (showLunar) {
                val lunarLabel = remember(date, holidayRevision) { LunarInfo.label(date) }
                Spacer(Modifier.height(1.dp))
                val lunarColor = when {
                    holidayWork -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha)
                    holidayRest || date.dayOfWeek.value >= 6 ->
                        MaterialTheme.colorScheme.primary.copy(alpha = contentAlpha)
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha)
                }
                Text(
                    text = lunarLabel,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    color = todayMixed(lunarColor),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (shifts.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                // 最多两行：多余状态合并显示为 +N，避免格子被撑高
                val first = shifts.first()
                val firstLabel = compactShiftLabel(first, firstStatus ?: ShiftStatus.fallback(first.statusId))
                Text(
                    text = firstLabel,
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = todayMixed(
                        statusTint(statusById[first.statusId] ?: ShiftStatus.fallback(first.statusId))
                            .copy(alpha = contentAlpha)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (shifts.size == 2) {
                    val second = shifts[1]
                    val secondStatus = statusById[second.statusId]
                        ?: ShiftStatus.fallback(second.statusId)
                    Text(
                        text = compactShiftLabel(second, secondStatus),
                        fontSize = 12.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = todayMixed(statusTint(secondStatus).copy(alpha = contentAlpha)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else if (shifts.size > 2) {
                    val second = shifts[1]
                    val secondStatus = statusById[second.statusId]
                        ?: ShiftStatus.fallback(second.statusId)
                    Text(
                        text = compactShiftLabel(second, secondStatus) + " +${shifts.size - 2}",
                        fontSize = 12.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = todayMixed(statusTint(secondStatus).copy(alpha = contentAlpha)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun compactShiftLabel(shift: Shift, status: ShiftStatus): String =
    if (status.requiresTime && shift.startTime != null) {
        // 月历格子窄，时间只显示小时，例如「班14点」，完整时间在详情/周视图查看
        "${status.shortLabel}${shift.startTime.hour}点"
    } else {
        status.shortLabel
    }

/** 按状态列表的顺序排序，未知状态排在最后。 */
private fun List<Shift>.sortedByStatus(statuses: List<ShiftStatus>): List<Shift> {
    if (size <= 1) return this
    val order = statuses.withIndex().associate { (index, status) -> status.id to index }
    return sortedBy { order[it.statusId] ?: Int.MAX_VALUE }
}

/**
 * 周列表中间的备注：可用宽度越大字越大，内容较长时自动缩小，保证尽量把空白填满。
 */
@Composable
private fun AdaptiveNoteText(note: String, modifier: Modifier = Modifier) {
    val text = "备注：$note"
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier) {
        val maxWidthPx = constraints.maxWidth
        val fontSize = remember(text, maxWidthPx, density, textMeasurer) {
            if (maxWidthPx <= 0) {
                12
            } else {
                listOf(16, 15, 14, 13, 12, 11).firstOrNull { size ->
                    val measured = textMeasurer.measure(
                        text = AnnotatedString(text),
                        style = TextStyle(
                            fontSize = size.sp,
                            lineHeight = (size * 1.25f).sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                        softWrap = false,
                    )
                    measured.size.width <= maxWidthPx
                } ?: 11
            }
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = fontSize.sp,
                lineHeight = (fontSize * 1.25f).sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** 周视图：7 天逐行展示，时间段完整显示。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WeekView(
    selectedDate: LocalDate,
    shifts: Map<LocalDate, List<Shift>>,
    notes: Map<LocalDate, String>,
    statuses: List<ShiftStatus>,
    today: LocalDate,
    showLunar: Boolean,
    holidayRevision: Int,
    compact: Boolean,
    selectedDates: Set<LocalDate>,
    onSelect: (LocalDate) -> Unit,
    onToggleSelect: (LocalDate) -> Unit,
    onLongSelect: (LocalDate) -> Unit,
    onDragSelection: (Set<LocalDate>, LocalDate, LocalDate) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
) {
    val days = remember(selectedDate) { CalendarRange.weekDays(selectedDate) }
    val statusById = remember(statuses) { statuses.associateBy { it.id } }
    val statusOrder = remember(statuses) {
        statuses.withIndex().associate { (index, status) -> status.id to index }
    }
    val haptic = LocalHapticFeedback.current
    val selectionMode = selectedDates.isNotEmpty()
    // 选择某一日会改变 selectedDate，但仍在同一周内，命中表不能跟着重建。
    val hitTargets = remember(days.first()) { DateHitTargets() }
    val rangeSelectionModifier = rememberDateRangeSelectionModifier(
        hitTargets = hitTargets,
        selectedDates = selectedDates,
        onLongSelect = onLongSelect,
        onToggleSelect = onToggleSelect,
        onDragSelection = onDragSelection,
    )

    SectionCard(
        modifier = rangeSelectionModifier,
        contentPadding = PaddingValues(0.dp),
    ) {
        days.forEachIndexed { index, date ->
            val dayShifts = shifts[date].orEmpty()
                .sortedBy { statusOrder[it.statusId] ?: Int.MAX_VALUE }
            val isToday = date == today
            val firstStatus = dayShifts.firstOrNull()?.let {
                statusById[it.statusId] ?: ShiftStatus.fallback(it.statusId)
            }
            val holiday = remember(date, holidayRevision) { LunarInfo.holiday(date) }
            val note = notes[date]
            val isSelected = date == selectedDate
            val isBatch = date in selectedDates
            val rowShape = RoundedCornerShape(12.dp.appCorner)
            val dateColor = when {
                showLunar && dayShifts.isNotEmpty() -> statusTint(firstStatus)
                holiday?.isWork == true -> MaterialTheme.colorScheme.onSurface
                holiday != null -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurface
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { rect -> hitTargets.record(date, rect.boundsInRoot()) }
                    .padding(horizontal = 6.dp, vertical = 1.dp)
                    .clip(rowShape)
                    .background(
                        if (isBatch) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        } else if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                        } else {
                            Color.Transparent
                        }
                    )
                    .then(
                        if (isSelected && !isBatch) {
                            Modifier.border(
                                width = 1.5.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                shape = rowShape,
                            )
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        if (selectionMode) {
                            // 批量选择期间统一由整页手势处理：点按增减、长按拖动连续选择。
                            Modifier
                        } else {
                            Modifier.pointerInput(date) {
                                var longPressed = false
                                detectTapGestures(
                                    onPress = {
                                        if (tryAwaitRelease() && !longPressed) onSelect(date)
                                    },
                                    onDoubleTap = { onOpenDay(date) },
                                    onLongPress = {
                                        longPressed = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLongSelect(date)
                                    },
                                )
                            }
                        }
                    )
                    .padding(horizontal = 10.dp, vertical = if (compact) 4.dp else 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 日期 + 星期
                Row(
                    modifier = Modifier.width(72.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isToday) {
                        val circleColor = when {
                            showLunar && dayShifts.isNotEmpty() -> statusTint(firstStatus)
                            holiday?.isWork == true -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.primary
                        }
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(10.dp.appCorner))
                                .background(circleColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = date.dayOfMonth.toString(),
                                style = TextStyle(
                                    fontSize = if (compact) 12.sp else 13.sp,
                                    lineHeight = if (compact) 12.sp else 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                                textAlign = TextAlign.Center,
                                color = if (circleColor.luminance() > 0.55f) {
                                    Color(0xFF1B1B1F)
                                } else {
                                    Color.White
                                },
                            )
                        }
                    } else {
                        Text(
                            text = date.dayOfMonth.toString(),
                            fontSize = if (compact) 13.sp else 15.sp,
                            modifier = Modifier.width(30.dp),
                            textAlign = TextAlign.Center,
                            color = dateColor,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = ShiftTextParser.weekdayName(date.dayOfWeek),
                            style = if (compact) {
                                MaterialTheme.typography.bodySmall
                            } else {
                                MaterialTheme.typography.bodyMedium
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (showLunar) {
                            Text(
                                text = LunarInfo.label(date),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Spacer(Modifier.width(8.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!note.isNullOrBlank()) {
                            AdaptiveNoteText(
                                note = note,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            if (dayShifts.isEmpty()) {
                                Text(
                                    text = "暂无安排",
                                    style = if (compact) {
                                        MaterialTheme.typography.bodyMedium
                                    } else {
                                        MaterialTheme.typography.bodyLarge
                                    },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else {
                                dayShifts.forEach { shift ->
                                    val status = statusById[shift.statusId] ?: ShiftStatus.fallback(shift.statusId)
                                    Text(
                                        text = shift.displayText(status),
                                        style = if (compact) {
                                            MaterialTheme.typography.bodyMedium
                                        } else {
                                            MaterialTheme.typography.bodyLarge
                                        },
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (index < days.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                )
            }
        }
    }
}

/** 列表视图：按日期列出本月安排。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShiftListScreen(
    viewModel: CalendarViewModel,
    onBack: () -> Unit,
    onOpenDay: (LocalDate) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val today = rememberToday()
    val dates = remember(state.yearMonth) {
        (1..state.yearMonth.lengthOfMonth()).map { state.yearMonth.atDay(it) }
    }
    // 只看本月：state.shifts 现在覆盖「月 ∪ 选中周」，可能含相邻月数据
    val monthShifts = remember(state.shifts, state.yearMonth) {
        state.shifts.filterKeys { YearMonth.from(it) == state.yearMonth }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${state.yearMonth.year} 年 ${state.yearMonth.monthValue} 月 · 列表") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (monthShifts.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                EmptyState("本月还没有安排")
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
        ) {
            items(dates, key = { it.toString() }) { date ->
                val dayShifts = monthShifts[date].orEmpty().sortedByStatus(state.statuses)
                val isToday = date == today
                SectionCard(
                    modifier = Modifier.clickable { onOpenDay(date) },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "${date.monthValue}/${date.dayOfMonth} " +
                                    ShiftTextParser.weekdayName(date.dayOfWeek) +
                                    if (isToday) " · 今日" else "",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isToday) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(2.dp))
                            if (dayShifts.isEmpty()) {
                                Text(
                                    text = "暂无安排",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                dayShifts.forEach { shift ->
                                    val status = state.statusOf(shift)
                                    val time = shift.timeRangeText().takeIf { it.isNotEmpty() }
                                    Text(
                                        text = buildString {
                                            append(status?.name ?: "未知状态")
                                            if (time != null) append(" $time")
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = statusTint(status),
                                    )
                                }
                            }
                            val note = state.notes[date]
                            if (!note.isNullOrBlank()) {
                                Text(
                                    text = "备注：$note",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BatchStatusDialog(
    statuses: List<ShiftStatus>,
    onDismiss: () -> Unit,
    onConfirm: (ShiftStatus, LocalTime?, LocalTime?) -> Unit,
) {
    var statusId by remember {
        mutableStateOf(statuses.firstOrNull()?.id ?: ShiftStatus.WORK_ID)
    }
    var start by remember { mutableStateOf(LocalTime.of(9, 0)) }
    var end by remember { mutableStateOf(LocalTime.of(18, 0)) }
    var pickingStart by remember { mutableStateOf<Boolean?>(null) }
    val active = statuses.firstOrNull { it.id == statusId }
    val needsTime = active?.requiresTime ?: false

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("批量设置状态") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "将覆盖所选日期原有的全部状态。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (statuses.isEmpty()) {
                    Text("还没有状态，请先在设置中管理状态。")
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        statuses.forEach { st ->
                            FilterChip(
                                selected = st.id == statusId,
                                onClick = { statusId = st.id },
                                label = { Text(st.name) },
                            )
                        }
                    }
                }
                if (needsTime) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { pickingStart = true },
                            modifier = Modifier.weight(1f),
                        ) { Text("开始 ${start.toHourMinute()}") }
                        OutlinedButton(
                            onClick = { pickingStart = false },
                            modifier = Modifier.weight(1f),
                        ) { Text("结束 ${end.toHourMinute()}") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    active?.let {
                        onConfirm(
                            it,
                            if (it.requiresTime) start else null,
                            if (it.requiresTime) end else null,
                        )
                    }
                },
                enabled = active != null,
            ) { Text("应用") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )

    if (pickingStart != null && active != null) {
        TimePickerDialog(
            title = if (pickingStart == true) "选择开始时间" else "选择结束时间",
            initial = if (pickingStart == true) start else end,
            onDismiss = { pickingStart = null },
            onSelect = { time ->
                if (pickingStart == true) start = time else end = time
                pickingStart = null
            },
        )
    }
}
