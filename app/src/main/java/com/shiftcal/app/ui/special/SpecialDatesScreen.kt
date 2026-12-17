package com.shiftcal.app.ui.special

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shiftcal.app.data.SpecialDateEntity
import com.shiftcal.app.domain.calendar.SpecialDateCalculator
import com.shiftcal.app.domain.calendar.SpecialDateKind
import com.shiftcal.app.domain.calendar.UpcomingSpecialDate
import com.shiftcal.app.domain.calendar.HolidayCountdown
import com.shiftcal.app.domain.calendar.NextDuty
import com.shiftcal.app.ui.calendar.CalendarViewModel
import com.shiftcal.app.ui.common.EmptyState
import com.shiftcal.app.ui.common.SectionCard
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val FULL_DATE = DateTimeFormatter.ofPattern("yyyy 年 M 月 d 日")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpecialDatesScreen(
    viewModel: CalendarViewModel,
    onBack: () -> Unit,
) {
    val items by viewModel.specialDates.collectAsStateWithLifecycle()
    val insights by viewModel.insights.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    val upcoming = remember(items, today) {
        SpecialDateCalculator.upcomingAll(items, today)
    }
    val systemCountdowns = remember(insights) {
        listOfNotNull(
            insights.nextChange?.let { SystemCountdownItem.Duty(it) },
            insights.nextHoliday?.let { SystemCountdownItem.Holiday("法定假日", it) },
            insights.nextFestival
                ?.takeIf { it.name != insights.nextHoliday?.name }
                ?.let { SystemCountdownItem.Holiday("传统节日", it) },
        ).sortedBy { it.daysUntil }
    }
    var editing by remember { mutableStateOf<SpecialDateEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("倒数日与纪念日") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "返回")
                    }
                },
                actions = {
                    TextButton(onClick = {
                        editing = null
                        showEditor = true
                    }) { Text("添加") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(systemCountdowns) { entry ->
                when (entry) {
                    is SystemCountdownItem.Duty -> NextChangeCard(entry.duty)
                    is SystemCountdownItem.Holiday ->
                        SystemCountdownCard(entry.kind, entry.item)
                }
            }
            item { MySpecialHeader() }
            if (upcoming.isEmpty()) {
                item {
                    SectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "还没有自定义的倒数日或纪念日",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = {
                                editing = null
                                showEditor = true
                            }) { Text("添加一个") }
                        }
                    }
                }
            } else {
                items(upcoming, key = { it.id }) { item ->
                    UpcomingSpecialCard(
                        item = item,
                        onClick = {
                            editing = items.firstOrNull { it.id == item.id }
                            showEditor = true
                        },
                        onDelete = {
                            items.firstOrNull { it.id == item.id }?.let(viewModel::deleteSpecialDate)
                        },
                    )
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }

    if (showEditor) {
        SpecialDateEditorDialog(
            existing = editing,
            onDismiss = { showEditor = false },
            onDelete = {
                editing?.let(viewModel::deleteSpecialDate)
                showEditor = false
            },
            onSave = { title, date, kind, repeatYearly ->
                viewModel.saveSpecialDate(
                    SpecialDateEntity(
                        id = editing?.id ?: 0L,
                        title = title,
                        date = date,
                        kind = kind.name,
                        repeatYearly = repeatYearly,
                        createdAt = editing?.createdAt ?: System.currentTimeMillis(),
                    )
                )
                showEditor = false
            },
        )
    }
}

private sealed interface SystemCountdownItem {
    val daysUntil: Long

    data class Duty(val duty: NextDuty) : SystemCountdownItem {
        override val daysUntil: Long get() = duty.daysUntil
    }

    data class Holiday(
        val kind: String,
        val item: HolidayCountdown,
    ) : SystemCountdownItem {
        override val daysUntil: Long get() = item.daysUntil
    }
}

@Composable
private fun NextChangeCard(duty: NextDuty) {
    SectionCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = countdownLabel(duty.daysUntil),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = duty.statusName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(FULL_DATE.format(duty.date))
                        if (duty.timeRange.isNotEmpty()) append(" · ${duty.timeRange}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

@Composable
private fun SystemCountdownCard(kind: String, item: HolidayCountdown) {
    SectionCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = countdownLabel(item.daysUntil),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$kind · ${FULL_DATE.format(item.date)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

@Composable
private fun MySpecialHeader() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.tertiary)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "我的倒数日与纪念日",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private fun countdownLabel(days: Long): String = when (days) {
    0L -> "就是今天"
    1L -> "明天"
    else -> "${days} 天后"
}

@Composable
private fun UpcomingSpecialCard(
    item: UpcomingSpecialDate,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val countdown = countdownLabel(item.daysUntil)
    val accent = MaterialTheme.colorScheme.tertiary
    val accentContainer = MaterialTheme.colorScheme.tertiaryContainer
    SectionCard(
        modifier = Modifier.clickable(onClick = onClick),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = FontFamily.Serif,
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                    )
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    Text(
                        text = "我的 · ${item.kind.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(accentContainer)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = FULL_DATE.format(item.targetDate),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (item.kind == SpecialDateKind.BIRTHDAY && item.years > 0) {
                    Text(
                        text = "${item.years} 岁",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (item.kind == SpecialDateKind.ANNIVERSARY && item.years > 0) {
                    Text(
                        text = "${item.years} 周年",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = countdown,
                    style = MaterialTheme.typography.titleMedium,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "删除 ${item.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpecialDateEditorDialog(
    existing: SpecialDateEntity?,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (String, LocalDate, SpecialDateKind, Boolean) -> Unit,
) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var date by remember(existing) {
        mutableStateOf(
            existing?.let { runCatching { it.date }.getOrNull() } ?: LocalDate.now()
        )
    }
    var kind by remember(existing) {
        mutableStateOf(existing?.kind?.let { SpecialDateKind.from(it) } ?: SpecialDateKind.COUNTDOWN)
    }
    var repeatYearly by remember(existing) {
        mutableStateOf(existing?.repeatYearly ?: (kind != SpecialDateKind.COUNTDOWN))
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "添加倒数日/纪念日" else "编辑") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("标题") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("日期：${FULL_DATE.format(date)}") }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SpecialDateKind.entries.forEach { k ->
                        FilterChip(
                            selected = kind == k,
                            onClick = {
                                kind = k
                                if (k == SpecialDateKind.COUNTDOWN) repeatYearly = false
                                if (existing == null) repeatYearly = k != SpecialDateKind.COUNTDOWN
                            },
                            label = { Text(k.label) },
                        )
                    }
                }
                if (kind != SpecialDateKind.COUNTDOWN) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("每年重复", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "关闭后只计算当前这一日期",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = repeatYearly,
                            onCheckedChange = { repeatYearly = it },
                        )
                    }
                }
                if (existing != null) {
                    TextButton(onClick = { showDeleteConfirm = true }) {
                        Text("删除这个条目", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.isNotBlank()) onSave(title, date, kind, repeatYearly)
                },
                enabled = title.isNotBlank(),
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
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

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除「${existing?.title.orEmpty()}」？") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete()
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            },
        )
    }
}
