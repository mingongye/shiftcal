package com.shiftcal.app.ui.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shiftcal.app.domain.calendar.LunarInfo
import com.shiftcal.app.domain.model.Shift
import com.shiftcal.app.domain.model.ShiftSource
import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.domain.model.toHourMinute
import com.shiftcal.app.domain.parser.ShiftTextParser
import com.shiftcal.app.ui.calendar.CalendarViewModel
import com.shiftcal.app.ui.common.CardTitle
import com.shiftcal.app.ui.common.SectionCard
import com.shiftcal.app.ui.common.statusTint
import com.shiftcal.app.ui.status.StatusManagerDialog
import com.shiftcal.app.ui.status.StatusViewModel
import java.time.LocalDate
import java.time.LocalTime

/** 时间选项（半小时粒度），避免引入时间选择器依赖。 */
private val TIME_OPTIONS: List<LocalTime> = buildList {
    for (h in 0..23) {
        add(LocalTime.of(h, 0))
        add(LocalTime.of(h, 30))
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DayDetailScreen(
    date: LocalDate,
    viewModel: CalendarViewModel,
    statusViewModel: StatusViewModel,
    onBack: () -> Unit,
    onNavigateDay: (LocalDate) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val statusState by statusViewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    // 直接按日期观察，不依赖月历当前加载范围（小组件可能打开别月日期）
    val dayShifts by viewModel.observeShift(date)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val note by viewModel.observeNote(date)
        .collectAsStateWithLifecycle(initialValue = "")
    var noteDraft by remember(date) { mutableStateOf("") }
    LaunchedEffect(note, date) { noteDraft = note }

    val statuses = state.statuses
    val statusOrder = remember(statuses) {
        statuses.withIndex().associate { (index, status) -> status.id to index }
    }
    val orderedShifts = remember(dayShifts, statusOrder) {
        dayShifts.sortedBy { statusOrder[it.statusId] ?: Int.MAX_VALUE }
    }

    var editorEntry by remember { mutableStateOf<Shift?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showStatusManager by remember { mutableStateOf(false) }
    var editorPresetStatusId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.messageId) {
        val text = state.message ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(
            message = text,
            actionLabel = if (state.undoAvailable) "撤销" else null,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undoLastAction()
        viewModel.dismissMessage(state.messageId)
    }

    LaunchedEffect(statusState.message) {
        statusState.message?.let {
            snackbar.showSnackbar(it)
            statusViewModel.dismissMessage()
        }
    }

    val hasAvailableStatus = statuses.any { status ->
        orderedShifts.none { it.statusId == status.id }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(ShiftTextParser.dateLabel(date)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { onNavigateDay(date.minusDays(1)) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "前一天")
                    }
                    IconButton(onClick = { onNavigateDay(date.plusDays(1)) }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "后一天")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(4.dp))

            AlmanacCard(date)

            SectionCard {
                CardTitle("当前状态")
                if (orderedShifts.isEmpty()) {
                    Text(
                        text = "暂无安排",
                        style = MaterialTheme.typography.titleLarge,
                        color = statusTint(null),
                    )
                } else {
                    orderedShifts.forEach { shift ->
                        val status = state.statusOf(shift) ?: ShiftStatus.fallback(shift.statusId)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    editorEntry = shift
                                    showEditor = true
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = shift.displayText(status),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = statusTint(status),
                                )
                                Text(
                                    text = "来源：${sourceLabel(shift.source)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(
                                onClick = {
                                    viewModel.saveDayShifts(
                                        date,
                                        orderedShifts.filterNot { it.statusId == shift.statusId },
                                    )
                                },
                            ) {
                                Text("删除", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            SectionCard {
                CardTitle("编辑")
                Text(
                    text = if (statuses.isEmpty()) {
                        "还没有状态，请先点击“管理状态”新增一个。"
                    } else {
                        "点击上方状态可修改；同一天可以添加多个不同状态。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                val availableStatuses = statuses.filter { status ->
                    orderedShifts.none { it.statusId == status.id }
                }
                if (availableStatuses.isEmpty()) {
                    Text(
                        text = if (statuses.isEmpty()) {
                            "还没有状态，请先点击“管理状态”新增一个。"
                        } else {
                            "当天已包含全部可用状态。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = "点击状态快速添加",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        availableStatuses.forEach { st ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    editorEntry = null
                                    editorPresetStatusId = st.id
                                    showEditor = true
                                },
                                label = { Text("+ ${st.name}") },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showStatusManager = true },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("管理状态（新增 / 编辑 / 删除）") }

                if (orderedShifts.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("清空当天全部状态") }
                }
            }

            SectionCard {
                CardTitle("备注")
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    label = { Text("当天备注") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 5,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = { viewModel.saveNote(date, noteDraft) }) {
                        Text("保存备注")
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }

    if (showEditor && statuses.isNotEmpty()) {
        val existing = editorEntry
        EntryEditorDialog(
            date = date,
            existing = existing,
            presetStatusId = editorPresetStatusId,
            statuses = statuses.filter { status ->
                status.id == existing?.statusId ||
                    orderedShifts.none { it.statusId == status.id }
            },
            onDismiss = { showEditor = false },
            onSave = { entry ->
                val base = orderedShifts.filterNot {
                    it.statusId == (existing?.statusId ?: entry.statusId)
                }
                viewModel.saveDayShifts(date, base + entry)
                showEditor = false
            },
        )
    }

    if (showStatusManager) {
        StatusManagerDialog(
            viewModel = statusViewModel,
            onDismiss = { showStatusManager = false },
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("清空 ${ShiftTextParser.dateLabel(date)}？") },
            text = { Text("将删除这一天的全部状态记录（${orderedShifts.size} 条）。") },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirm = false
                    viewModel.deleteShift(date)
                }) { Text("清空") }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("取消") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlmanacCard(date: LocalDate) {
    val info = remember(date) { LunarInfo.almanac(date) }
    SectionCard {
        if (info == null) {
            Text(
                text = "暂时无法获取这一天的农历信息",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@SectionCard
        }
        Text(
            text = info.lunarText,
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = info.ganzhiText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (info.festivals.isNotEmpty() || info.jieQi != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = (listOfNotNull(info.jieQi) + info.festivals).distinct().joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.height(8.dp))
        if (info.suitable.isNotEmpty()) {
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                    ) { append("宜  ") }
                    append(info.suitable.joinToString("  "))
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (info.avoid.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Medium,
                        )
                    ) { append("忌  ") }
                    append(info.avoid.joinToString("  "))
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (info.chong.isNotEmpty() || info.sha.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = listOf(
                    info.chong.takeIf { it.isNotEmpty() }?.let { "冲：$it" },
                    info.sha.takeIf { it.isNotEmpty() }?.let { "煞：$it" },
                ).filterNotNull().joinToString("  "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun sourceLabel(source: ShiftSource): String = when (source) {
    ShiftSource.IMPORT -> "导入"
    ShiftSource.COPY -> "复制上月"
    ShiftSource.MANUAL -> "手动编辑"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryEditorDialog(
    date: LocalDate,
    existing: Shift?,
    presetStatusId: String?,
    statuses: List<ShiftStatus>,
    onDismiss: () -> Unit,
    onSave: (Shift) -> Unit,
) {
    var statusId by remember(existing, statuses) {
        mutableStateOf(
            existing?.statusId
                ?: presetStatusId?.takeIf { id -> statuses.any { it.id == id } }
                ?: statuses.firstOrNull()?.id
                ?: ShiftStatus.WORK_ID
        )
    }
    var start by remember(existing) { mutableStateOf(existing?.startTime ?: LocalTime.of(9, 0)) }
    var end by remember(existing) { mutableStateOf(existing?.endTime ?: LocalTime.of(18, 0)) }
    var showPicker by remember { mutableStateOf(false) }
    var pickingStart by remember { mutableStateOf(true) }

    val activeStatus = statuses.firstOrNull { it.id == statusId }
    val needsTime = activeStatus?.requiresTime ?: false
    val crossDay = needsTime && !end.isAfter(start)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "添加状态" else "编辑状态") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    statuses.forEach { st ->
                        FilterChip(
                            selected = statusId == st.id,
                            onClick = { statusId = st.id },
                            label = { Text(st.name) },
                        )
                    }
                }
                if (activeStatus == null) {
                    Text(
                        text = "该状态已被删除，请重新选择",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (needsTime) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = { pickingStart = true; showPicker = true },
                            modifier = Modifier.weight(1f),
                        ) { Text("开始 ${start.toHourMinute()}") }
                        OutlinedButton(
                            onClick = { pickingStart = false; showPicker = true },
                            modifier = Modifier.weight(1f),
                        ) { Text("结束 ${end.toHourMinute()}") }
                    }
                    if (crossDay) {
                        Text(
                            text = "结束时间需晚于开始时间（不支持跨天记录）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                } else {
                    Text(
                        text = "「${activeStatus.name}」不需要时间段",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        Shift(
                            date = date,
                            statusId = statusId,
                            startTime = if (needsTime) start else null,
                            endTime = if (needsTime) end else null,
                            source = ShiftSource.MANUAL,
                            updatedAt = System.currentTimeMillis(),
                        )
                    )
                },
                enabled = activeStatus != null && !crossDay,
            ) { Text(if (existing == null) "添加" else "保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )

    if (showPicker) {
        TimePickerDialog(
            title = if (pickingStart) "选择开始时间" else "选择结束时间",
            current = if (pickingStart) start else end,
            onDismiss = { showPicker = false },
            onSelect = { picked ->
                if (pickingStart) start = picked else end = picked
                showPicker = false
            },
        )
    }
}

@Composable
private fun TimePickerDialog(
    title: String,
    current: LocalTime,
    onDismiss: () -> Unit,
    onSelect: (LocalTime) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            androidx.compose.foundation.lazy.LazyColumn(
                modifier = Modifier.height(320.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                items(TIME_OPTIONS.size) { index ->
                    val t = TIME_OPTIONS[index]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = { onSelect(t) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = t.toHourMinute(),
                                color = if (t == current) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
