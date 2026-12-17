package com.shiftcal.app.ui.year

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shiftcal.app.domain.model.Shift
import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.ui.common.CardTitle
import com.shiftcal.app.ui.common.SectionCard
import com.shiftcal.app.ui.theme.appCorner
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YearViewScreen(
    viewModel: YearViewModel,
    onBack: () -> Unit,
    onOpenMonth: (YearMonth) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val statusById = state.statuses.associateBy { it.id }
    val shiftsByDate = state.shifts.groupBy { it.date }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("年视图") },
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    IconButton(onClick = viewModel::prevYear) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上一年")
                    }
                    Text(
                        text = "${state.year} 年",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    IconButton(onClick = viewModel::nextYear) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下一年")
                    }
                }
            }
            item {
                SectionCard(contentPadding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (monthRow in 0 until 4) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                for (col in 0 until 3) {
                                    val month = monthRow * 3 + col + 1
                                    val ym = YearMonth.of(state.year, month)
                                    MonthMiniCard(
                                        ym = ym,
                                        shiftsByDate = shiftsByDate,
                                        statusById = statusById,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onOpenMonth(ym) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item {
                YearStatsCard(
                    shifts = state.shifts,
                    statuses = state.statuses,
                )
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun MonthMiniCard(
    ym: YearMonth,
    shiftsByDate: Map<LocalDate, List<Shift>>,
    statusById: Map<String, ShiftStatus>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val days = ym.lengthOfMonth()
    val firstOffset = ym.atDay(1).dayOfWeek.value - 1
    val cells: List<LocalDate?> = List(firstOffset) { null } + (1..days).map { ym.atDay(it) }
    val rows = cells.chunked(7)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp.appCorner))
            .clickable(onClick = onClick)
            .padding(4.dp),
    ) {
        Text(
            text = "${ym.monthValue} 月",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        rows.forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (i in 0 until 7) {
                    val date = week.getOrNull(i)
                    val color = date?.let { d ->
                        shiftsByDate[d]?.firstOrNull()?.let { shift ->
                            statusById[shift.statusId]?.let { Color(it.colorArgb) }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    date == null -> Color.Transparent
                                    color != null -> color
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            ),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
        }
        val arranged = cells.filterNotNull().count { !shiftsByDate[it].isNullOrEmpty() }
        Text(
            text = if (arranged == 0) "暂无安排" else "$arranged 天有安排",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun YearStatsCard(shifts: List<Shift>, statuses: List<ShiftStatus>) {
    val statusById = statuses.associateBy { it.id }
    val totalDays = shifts.map { it.date }.distinct().size
    val countByStatus = mutableMapOf<String, Int>()
    for (shift in shifts) {
        countByStatus[shift.statusId] = (countByStatus[shift.statusId] ?: 0) + 1
    }
    SectionCard {
        CardTitle("年度统计")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatMini("有安排天数", "$totalDays", Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        if (countByStatus.isEmpty()) {
            Text(
                text = "这一年还没有安排",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val ordered = statuses.sortedBy { st -> -(countByStatus[st.id] ?: 0) }
            for (status in ordered) {
                val count = countByStatus[status.id] ?: 0
                if (count == 0) continue
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(status.colorArgb)),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(status.name, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        text = "$count 天",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatMini(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp.appCorner))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
