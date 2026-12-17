package com.shiftcal.app.ui.importer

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shiftcal.app.domain.model.DateOrigin
import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.domain.model.toHourMinute
import com.shiftcal.app.domain.parser.ConflictChoice
import com.shiftcal.app.domain.parser.MonthHint
import com.shiftcal.app.domain.parser.ParseStatus
import com.shiftcal.app.domain.parser.ParsedLine
import com.shiftcal.app.domain.parser.ShiftTextParser
import com.shiftcal.app.domain.parser.TargetMonthResolver
import com.shiftcal.app.ui.common.CardTitle
import com.shiftcal.app.ui.common.NoticeBar
import com.shiftcal.app.ui.common.SectionCard
import com.shiftcal.app.ui.common.StatBlock
import com.shiftcal.app.ui.theme.ShiftEmptyTint
import com.shiftcal.app.ui.theme.ShiftRestTint
import com.shiftcal.app.ui.theme.ShiftWorkTint
import com.shiftcal.app.ui.theme.appCorner
import java.time.YearMonth

private val StatusOk = Color(0xFF4C8A6B)
private val StatusWarn = Color(0xFFC08A2E)
private val StatusError = Color(0xFFB3261E)
private val StatusConflict = Color(0xFF7A5BA6)

private const val SAMPLE_TEXT = """12月1日
星期二
休息

12月2日
星期三
晚班 14:00-23:00

12月3日
星期四
晚班 14:00-23:00

12月4日
星期五
休息"""

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportScreen(
    viewModel: ImportViewModel,
    onBack: () -> Unit,
    onDone: (java.time.YearMonth) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.dismissMessage()
        }
    }
    LaunchedEffect(state.importDone) {
        if (state.importDone) onDone(state.target)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(if (state.step == ImportStep.INPUT) "导入安排" else "导入预览") },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (state.step == ImportStep.PREVIEW) viewModel.backToInput() else onBack()
                        }
                    ) {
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
        when (state.step) {
            ImportStep.INPUT -> InputStep(viewModel, state, Modifier.padding(padding))
            ImportStep.PREVIEW -> PreviewStep(viewModel, state, Modifier.padding(padding))
        }
    }

    // 目标月与文本月不一致的风险确认
    if (state.pendingRemapConfirm) {
        val pending = state.pendingTarget ?: state.target
        AlertDialog(
            onDismissRequest = viewModel::cancelRemap,
            title = { Text("将按目标月份重映射日期") },
            text = {
                Text(
                    "文本月份为 ${state.textMonth} 月，目标月份为 ${pending.monthValue} 月。" +
                        "确认后将按 ${pending.year} 年 ${pending.monthValue} 月 + 文本中的「日」生成日期，" +
                        "并重新校验日期合法性。"
                )
            },
            confirmButton = { TextButton(onClick = viewModel::confirmRemap) { Text("确认重映射") } },
            dismissButton = { TextButton(onClick = viewModel::cancelRemap) { Text("取消") } },
        )
    }

    // 覆盖确认
    if (state.pendingOverwriteConfirm) {
        AlertDialog(
            onDismissRequest = viewModel::cancelOverwrite,
            title = { Text("覆盖该月安排？") },
            text = {
                Text(
                    "${state.target.year} 年 ${state.target.monthValue} 月已有安排记录。" +
                        "继续将覆盖该月全部安排，包括手动编辑的记录。"
                )
            },
            confirmButton = { TextButton(onClick = viewModel::confirmOverwrite) { Text("覆盖导入") } },
            dismissButton = { TextButton(onClick = viewModel::cancelOverwrite) { Text("取消") } },
        )
    }
}

@Composable
private fun InputStep(
    viewModel: ImportViewModel,
    state: ImportUiState,
    modifier: Modifier = Modifier,
) {
    val today = state.calibration?.date ?: java.time.LocalDate.now()
    var showKey by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
    ) {
        // 日期来源
        item {
            SectionCard {
                CardTitle("当前日期来源")
                val origin = state.calibration?.origin
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = when {
                            state.loadingDate -> "正在获取网络日期…"
                            origin == DateOrigin.NETWORK -> "当前日期来源：网络"
                            else -> "当前日期来源：本机"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    TextButton(onClick = viewModel::retryCalibrate) { Text("重新获取") }
                }
                state.calibration?.let {
                    Text(
                        text = "校准日期：${it.date}（${it.sourceLabel}）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = "联网用于获取校准日期；只有点击 AI 解析时才会把文本发送给 DeepSeek",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 文本输入
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CardTitle("文本内容")
                    TextButton(onClick = { viewModel.updateText(SAMPLE_TEXT) }) {
                        Text("填入示例")
                    }
                }
                OutlinedTextField(
                    value = state.rawText,
                    onValueChange = viewModel::updateText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    placeholder = {
                        Text(
                            "三行一条：日期 / 星期 / 状态\n" +
                                "例如：\n12月1日\n星期二\n休息"
                        )
                    },
                    label = { Text("粘贴整月文本") },
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("兼容模式", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = if (state.compatMode) "已开启：容忍全角冒号、~、至、多余空格等"
                            else "已关闭：按严格格式解析",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = state.compatMode, onCheckedChange = viewModel::setCompatMode)
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = viewModel::parse,
                    enabled = !state.aiLoading,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("解析文本") }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "支持三行一条：日期、星期、状态；也兼容旧的「月/日 周几 内容」单行格式。" +
                        "文本中未配置的状态会在确认导入时自动新建。解析后仍会进入预览页，确认后才写入日历。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // DeepSeek 智能解析
        item {
            SectionCard {
                CardTitle("AI 解析（可选）")
                Text(
                    text = "1 粘贴文本 → 2 填写 Key → 3 点击 AI 解析 → 4 预览确认。\n" +
                        "DeepSeek 会识别日期、状态和时间，结果仍会先进入预览页，确认后才写入日历。若格式较复杂、本地解析失败，可用此功能。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = state.apiKey,
                    onValueChange = viewModel::updateApiKey,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("DeepSeek API Key") },
                    placeholder = { Text("sk-...") },
                    singleLine = true,
                    visualTransformation = if (showKey) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        TextButton(onClick = { showKey = !showKey }) {
                            Text(if (showKey) "隐藏" else "显示")
                        }
                    },
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = viewModel::saveApiKey,
                        enabled = !state.aiLoading,
                        modifier = Modifier.weight(1f),
                    ) { Text("保存 API Key") }
                    Button(
                        onClick = viewModel::aiParse,
                        enabled = !state.aiLoading,
                        modifier = Modifier.weight(1f),
                    ) { Text(if (state.aiLoading) "AI 解析中…" else "AI 解析") }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "点击「保存 API Key」后下次打开会自动填入；Key 只保存在本机，是否随备份导出由「设置 → 数据备份 → 备份包含 DeepSeek API Key」决定。如果文本里包含敏感信息，请确认后再点击 AI 解析。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 快捷目标年月
        item {
            SectionCard {
                CardTitle("目标年月快捷选项")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickChip("本月") { viewModel.changeTarget(TargetMonthResolver.thisMonth(today)) }
                    QuickChip("下个月") { viewModel.changeTarget(TargetMonthResolver.nextMonth(today)) }
                    QuickChip("上月补录") { viewModel.changeTarget(TargetMonthResolver.lastMonth(today)) }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "也可在解析后的预览页调整目标年月",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun QuickChip(label: String, onClick: () -> Unit) {
    FilterChip(
        selected = false,
        onClick = onClick,
        label = { Text(label) },
    )
}

@Composable
private fun PreviewStep(
    viewModel: ImportViewModel,
    state: ImportUiState,
    modifier: Modifier = Modifier,
) {
    val result = state.result ?: return
    val counts = result.counts
    val today = state.calibration?.date ?: java.time.LocalDate.now()

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
    ) {
        // 提示条
        item {
            when (state.hint) {
                MonthHint.NEXT_MONTH -> NoticeBar(
                    text = "检测到下月安排",
                    tint = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                MonthHint.CROSS_YEAR -> NoticeBar(
                    text = "检测到跨年安排",
                    tint = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                MonthHint.NONE -> Unit
            }
        }
        if (result.monthMismatch) {
            item {
                NoticeBar(
                    text = "文本月份为 ${state.textMonth} 月，与目标月份不一致，已按目标月份重映射日期",
                    tint = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }

        // 目标年月信息卡
        item {
            SectionCard {
                CardTitle("目标年月")
                Text(
                    text = "${state.target.year} 年 ${state.target.monthValue} 月",
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "文本月份：${state.textMonth?.let { "$it 月" } ?: "未识别"} · " +
                        "日期来源：${if (state.calibration?.origin == DateOrigin.NETWORK) "网络" else "本机"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickChip("本月") { viewModel.changeTarget(TargetMonthResolver.thisMonth(today)) }
                    QuickChip("下个月") { viewModel.changeTarget(TargetMonthResolver.nextMonth(today)) }
                    QuickChip("上月补录") { viewModel.changeTarget(TargetMonthResolver.lastMonth(today)) }
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickChip("前一年") { viewModel.changeTarget(state.target.minusYears(1)) }
                    QuickChip("后一年") { viewModel.changeTarget(state.target.plusYears(1)) }
                }
            }
        }

        // 统计卡片
        item {
            SectionCard {
                CardTitle("解析统计")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatBlock("成功", counts.success.toString(), StatusOk, Modifier.weight(1f))
                    StatBlock("警告", counts.warning.toString(), StatusWarn, Modifier.weight(1f))
                    StatBlock("错误", counts.error.toString(), StatusError, Modifier.weight(1f))
                    StatBlock("冲突", counts.conflict.toString(), StatusConflict, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatBlock("工作天数", result.workDays(state.choices).toString(), ShiftWorkTint, Modifier.weight(1f))
                    StatBlock("休息天数", result.restDays(state.choices).toString(), ShiftRestTint, Modifier.weight(1f))
                }
            }
        }

        // 逐条结果
        item {
            Text(
                text = "逐条结果（${result.lines.size} 行）",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (state.newStatuses.isNotEmpty()) {
            item {
                NoticeBar(
                    text = "将自动新建状态：${state.newStatuses.joinToString("、") { it.name }}",
                    tint = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
        items(result.lines, key = { it.lineNo }) { line ->
            LineRow(
                line = line,
                status = state.statuses.firstOrNull { it.id == line.statusId },
                isNewStatus = state.newStatuses.any { it.id == line.statusId },
                choice = state.choices[line.lineNo],
                onChoice = { viewModel.setConflictChoice(line.lineNo, it) },
            )
        }

        // 主次按钮
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = viewModel::backToInput,
                    modifier = Modifier.weight(1f),
                ) { Text("返回修改") }
                Button(
                    onClick = viewModel::requestImport,
                    modifier = Modifier.weight(1f),
                ) { Text("确认导入") }
            }
        }
    }
}

@Composable
private fun LineRow(
    line: ParsedLine,
    status: ShiftStatus?,
    isNewStatus: Boolean,
    choice: ConflictChoice?,
    onChoice: (ConflictChoice) -> Unit,
) {
    val tint = when (line.status) {
        ParseStatus.OK -> StatusOk
        ParseStatus.WARNING -> StatusWarn
        ParseStatus.ERROR -> StatusError
        ParseStatus.CONFLICT -> StatusConflict
    }
    SectionCard(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = line.date?.let { ShiftTextParser.dateLabel(it) } ?: "第 ${line.lineNo} 行",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = line.raw.trim(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (line.statusId != null) {
                    val range = if (line.startTime != null && line.endTime != null) {
                        "${line.startTime.toHourMinute()}-${line.endTime.toHourMinute()}"
                    } else {
                        ""
                    }
                    Text(
                        text = when {
                            status == null -> if (line.isRest) "休息" else "工作 $range".trim()
                            isNewStatus && range.isNotEmpty() -> "将新建「${status.name}」 $range"
                            isNewStatus -> "将新建「${status.name}」"
                            status.requiresTime && range.isNotEmpty() -> "${status.name} $range"
                            else -> status.name
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                line.reason?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = tint,
                    )
                }
            }
            StatusBadge(
                text = when (line.status) {
                    ParseStatus.OK -> "成功"
                    ParseStatus.WARNING -> "警告"
                    ParseStatus.ERROR -> "错误"
                    ParseStatus.CONFLICT -> "冲突"
                },
                tint = tint,
            )
        }

        // 冲突行提供保留/跳过选择
        if (line.status == ParseStatus.CONFLICT) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = choice == ConflictChoice.KEEP,
                    onClick = { onChoice(ConflictChoice.KEEP) },
                    label = { Text("保留") },
                )
                FilterChip(
                    selected = choice == ConflictChoice.SKIP,
                    onClick = { onChoice(ConflictChoice.SKIP) },
                    label = { Text("跳过") },
                )
            }
        }
    }
}

@Composable
private fun StatusBadge(text: String, tint: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp.appCorner))
            .background(tint.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
            fontWeight = FontWeight.Medium,
        )
    }
}
