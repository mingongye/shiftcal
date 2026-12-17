package com.shiftcal.app.ui.cycle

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shiftcal.app.data.CycleSlot
import com.shiftcal.app.data.CycleTemplate
import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.ui.calendar.CalendarViewModel
import com.shiftcal.app.ui.common.CardTitle
import com.shiftcal.app.ui.common.SectionCard
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private val WEEK_DAY_LABELS = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CycleTemplateScreen(
    viewModel: CalendarViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var template by remember { mutableStateOf(CycleTemplate()) }
    var userTouched by remember { mutableStateOf(false) }
    var editingSlot by remember { mutableStateOf<Int?>(null) }
    var anchor by remember { mutableStateOf(LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var months by remember { mutableStateOf(1) }

    LaunchedEffect(state.cycleTemplate, state.statuses) {
        // 默认模板（周一至周五 WORK、周末 REST）在没有自定义过时，
        // 如果存在名为“晚班”的状态，就把它作为工作日的默认状态。
        // 自定义模板（非默认模式）始终原样保留。
        if (!userTouched) {
            val saved = state.cycleTemplate.normalized()
            val late = state.statuses.firstOrNull { it.name == "晚班" || it.shortLabel == "晚班" }
                ?: state.statuses.firstOrNull {
                    (it.name + it.shortLabel).contains("晚") &&
                        (it.name + it.shortLabel).contains("班")
                }
            template = if (late != null && saved.isDefaultWeekPattern()) {
                saved.withWorkStatus(late.id)
            } else {
                saved
            }
        }
    }

    LaunchedEffect(state.messageId) {
        val text = state.message ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(
            message = text,
            actionLabel = if (state.undoAvailable) "撤销" else null,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undoLastAction()
        viewModel.dismissMessage(state.messageId)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("循环班表") },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(2.dp))

            SectionCard {
                CardTitle("每周状态")
                Text(
                    text = "按周一至周日设置每天的状态；模板每周重复。带时间的状态生成后不预先设置具体时间，可在详情页调整。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    template.normalized().slots.forEachIndexed { index, slot ->
                        val status = slot.statusId?.let { id ->
                            state.statuses.firstOrNull { it.id == id }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = WEEK_DAY_LABELS[index],
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.width(56.dp),
                            )
                            OutlinedButton(
                                onClick = { editingSlot = index },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = status?.let { it.shortLabel.ifBlank { it.name } } ?: "不设置",
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { viewModel.saveCycleTemplate(template.normalized()) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("保存模板") }
            }

            SectionCard {
                CardTitle("应用到日历")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "起始日期",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = anchor.toString(),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    OutlinedButton(onClick = { showDatePicker = true }) { Text("选择日期") }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "生成时长",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(1, 3, 6, 12).forEach { m ->
                        FilterChip(
                            selected = months == m,
                            onClick = { months = m },
                            label = { Text("$m 个月") },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        viewModel.saveCycleTemplate(template.normalized())
                        viewModel.applyCycleTemplate(template.normalized(), anchor, months)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = template.slots.any { slot ->
                        slot.statusId != null && state.statuses.any { it.id == slot.statusId }
                    },
                ) { Text("生成并覆盖所选范围") }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "会覆盖从起始日期开始的所选时长；生成后可通过撤销恢复原安排。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }

    editingSlot?.let { index ->
        SlotStatusDialog(
            statuses = state.statuses,
            currentStatusId = template.slots.getOrNull(index)?.statusId,
            onDismiss = { editingSlot = null },
            onSelect = { status ->
                userTouched = true
                template = updateSlot(template, index) { CycleSlot(statusId = status?.id) }
                editingSlot = null
            },
        )
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = anchor.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        anchor = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun SlotStatusDialog(
    statuses: List<ShiftStatus>,
    currentStatusId: String?,
    onDismiss: () -> Unit,
    onSelect: (ShiftStatus?) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择状态") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(
                    onClick = { onSelect(null) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (currentStatusId == null) "✓ 不设置" else "不设置") }
                statuses.forEach { status ->
                    TextButton(
                        onClick = { onSelect(status) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val label = if (status.shortLabel.isNotBlank() && status.shortLabel != status.name) {
                            "${status.name}（${status.shortLabel}）"
                        } else {
                            status.name
                        }
                        Text(if (currentStatusId == status.id) "✓ $label" else label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

private fun updateSlot(
    template: CycleTemplate,
    index: Int,
    block: (CycleSlot) -> CycleSlot,
): CycleTemplate {
    val slots = template.normalized().slots.toMutableList()
    slots[index] = block(slots[index])
    return template.copy(length = 7, slots = slots)
}

private fun CycleTemplate.isDefaultWeekPattern(): Boolean =
    normalized().slots.map { it.statusId } ==
        listOf("WORK", "WORK", "WORK", "WORK", "WORK", "REST", "REST")

private fun CycleTemplate.withWorkStatus(statusId: String): CycleTemplate =
    copy(
        length = 7,
        slots = normalized().slots.map { slot ->
            if (slot.statusId == "WORK") CycleSlot(statusId = statusId) else slot
        },
    )
