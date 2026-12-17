package com.shiftcal.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shiftcal.app.BuildConfig
import com.shiftcal.app.data.AccentColor
import com.shiftcal.app.data.AppearanceScale
import com.shiftcal.app.data.MergeShiftPolicy
import com.shiftcal.app.data.ThemeMode
import com.shiftcal.app.data.ThemeStyle
import com.shiftcal.app.ui.common.CardTitle
import com.shiftcal.app.ui.common.ColorPickerDialog
import com.shiftcal.app.ui.common.SectionCard
import com.shiftcal.app.ui.theme.accentSwatchColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenStatuses: () -> Unit,
    onOpenList: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenCycle: () -> Unit,
    onCopyPrevious: () -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var showCustomAccentPicker by remember { mutableStateOf(false) }
    var appearanceExpanded by rememberSaveable { mutableStateOf(false) }
    var statusExpanded by rememberSaveable { mutableStateOf(false) }
    var displayExpanded by rememberSaveable { mutableStateOf(false) }
    var actionsExpanded by rememberSaveable { mutableStateOf(false) }
    var dataBackupExpanded by rememberSaveable { mutableStateOf(false) }
    var dataInfoExpanded by rememberSaveable { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { viewModel.export(it) } }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.validateBackup(it) } }

    val exportIcsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/calendar")
    ) { uri -> uri?.let { viewModel.exportIcs(it) } }

    val importIcsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importIcs(it) } }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.dismissMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("设置") },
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
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(4.dp))

            // 外观与字体
            SectionCard {
                CollapsibleHeader(
                    title = "主题与字体",
                    subtitle = "${settings.themeStyle.label} · ${settings.accentColor.label} · " +
                        "字体 ${(settings.fontScale * 100).roundToInt()}%",
                    expanded = appearanceExpanded,
                    onToggle = { appearanceExpanded = !appearanceExpanded },
                )
                CollapsibleContent(appearanceExpanded) {
                    Spacer(Modifier.height(12.dp))
                    ThemePreviewCard()
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.themeMode == ThemeMode.LIGHT,
                            onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) },
                            label = { Text("浅色") },
                        )
                        FilterChip(
                            selected = settings.themeMode == ThemeMode.DARK,
                            onClick = { viewModel.setThemeMode(ThemeMode.DARK) },
                            label = { Text("深色") },
                        )
                        FilterChip(
                            selected = settings.themeMode == ThemeMode.SYSTEM,
                            onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) },
                            label = { Text("跟随系统") },
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("主题风格", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ThemeStyle.entries.forEach { style ->
                            val selected = settings.themeStyle == style
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else Color.Transparent,
                                        RoundedCornerShape(12.dp),
                                    )
                                    .clickable { viewModel.setThemeStyle(style) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("调整主题色", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "在当前主题风格之上覆盖主色与顶部渐变",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AccentColor.entries.forEach { accent ->
                            val selected = settings.accentColor == accent
                            val swatch = accentSwatchColor(accent, settings.customAccentColor)
                                ?: MaterialTheme.colorScheme.primary
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        if (selected) 3.dp else 1.dp,
                                        if (selected) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.outlineVariant,
                                        CircleShape,
                                    )
                                    .clickable {
                                        if (accent == AccentColor.CUSTOM) {
                                            showCustomAccentPicker = true
                                        } else {
                                            viewModel.setAccentColor(accent)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                when (accent) {
                                    AccentColor.DEFAULT -> Text(
                                        text = "默认",
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    AccentColor.CUSTOM -> Text(
                                        text = "自定",
                                        fontSize = 8.sp,
                                        color = if (swatch.luminance() > 0.5f) Color.Black else Color.White,
                                    )
                                    else -> Unit
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (settings.accentColor == AccentColor.CUSTOM) {
                            "当前主题色：自定义 #${"%06X".format(settings.customAccentColor and 0xFFFFFFL)}"
                        } else {
                            "当前主题色：${settings.accentColor.label}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Spacer(Modifier.height(16.dp))
                    ScaleSliderRow(
                        title = "字体大小",
                        subtitle = "只调整文字大小，不改变间距与控件尺寸",
                        value = settings.fontScale,
                        range = AppearanceScale.FONT_MIN..AppearanceScale.FONT_MAX,
                        step = AppearanceScale.FONT_STEP,
                        onCommit = viewModel::setFontScale,
                    )

                    Spacer(Modifier.height(12.dp))
                    ScaleSliderRow(
                        title = "界面间距",
                        subtitle = "调整留白与控件尺寸，文字大小保持不变",
                        value = settings.spacing,
                        range = AppearanceScale.SPACING_MIN..AppearanceScale.SPACING_MAX,
                        step = AppearanceScale.SPACING_STEP,
                        onCommit = viewModel::setSpacing,
                    )

                    Spacer(Modifier.height(12.dp))
                    ScaleSliderRow(
                        title = "圆角",
                        subtitle = "调整卡片、按钮与弹窗的圆角大小",
                        value = settings.corner,
                        range = AppearanceScale.CORNER_MIN..AppearanceScale.CORNER_MAX,
                        step = AppearanceScale.CORNER_STEP,
                        onCommit = viewModel::setCorner,
                    )

                    Spacer(Modifier.height(12.dp))
                    SettingSwitchRow(
                        title = "清爽顶栏",
                        subtitle = "用低饱和纯色顶栏替代高对比渐变卡片",
                        checked = settings.cleanHeader,
                        onCheckedChange = viewModel::setCleanHeader,
                    )

                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = viewModel::resetAppearance,
                        enabled = !settings.isAppearanceDefault,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("恢复默认外观") }
                }
            }

            SectionCard {
                CollapsibleHeader(
                    title = "日历与小组件",
                    subtitle = "农历节假日与周视图显示",
                    expanded = displayExpanded,
                    onToggle = { displayExpanded = !displayExpanded },
                )
                CollapsibleContent(displayExpanded) {
                    Spacer(Modifier.height(8.dp))
                    SettingSwitchRow(
                        title = "显示农历、节气与节假日",
                        subtitle = "开启后日期下方显示农历或节假日，日期数字改用状态颜色",
                        checked = settings.showLunar,
                        onCheckedChange = viewModel::setShowLunar,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("节假日与调休数据", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = remember(state.holidayUpdatedAt) {
                                    if (state.holidayUpdatedAt <= 0L) {
                                        "自动联网更新；当前使用内置数据"
                                    } else {
                                        "上次更新：" + SimpleDateFormat(
                                            "yyyy-MM-dd HH:mm",
                                            Locale.getDefault(),
                                        ).format(Date(state.holidayUpdatedAt))
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = viewModel::refreshHolidays,
                            enabled = !state.holidayUpdating,
                        ) {
                            Text(if (state.holidayUpdating) "更新中…" else "立即更新")
                        }
                    }
                    SettingSwitchRow(
                        title = "周视图紧凑显示",
                        subtitle = "缩小每周列表间距，一屏显示更多天数",
                        checked = settings.weekCompact,
                        onCheckedChange = viewModel::setWeekCompact,
                    )
                }
            }

            SectionCard {
                CollapsibleHeader(
                    title = "快捷操作",
                    subtitle = "列表、导入与循环模板",
                    expanded = actionsExpanded,
                    onToggle = { actionsExpanded = !actionsExpanded },
                )
                CollapsibleContent(actionsExpanded) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onOpenList,
                            modifier = Modifier.weight(1f),
                        ) { Text("列表") }
                        OutlinedButton(
                            onClick = onOpenImport,
                            modifier = Modifier.weight(1f),
                        ) { Text("导入") }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onOpenCycle,
                            modifier = Modifier.weight(1f),
                        ) { Text("循环班表") }
                        OutlinedButton(
                            onClick = onCopyPrevious,
                            modifier = Modifier.weight(1f),
                        ) { Text("复制上月") }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("导入历史") }
                }
            }

            SectionCard {
                CollapsibleHeader(
                    title = "状态",
                    subtitle = "自定义状态与时间段",
                    expanded = statusExpanded,
                    onToggle = { statusExpanded = !statusExpanded },
                )
                CollapsibleContent(statusExpanded) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "除「上班」「休息」外，可自定义更多状态（如旅行、聚会、年假），并选择是否带时间段",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenStatuses,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("管理状态") }
                }
            }

            // 数据
            SectionCard {
                CollapsibleHeader(
                    title = "数据备份",
                    subtitle = "JSON / ICS 导出与导入",
                    expanded = dataBackupExpanded,
                    onToggle = { dataBackupExpanded = !dataBackupExpanded },
                )
                CollapsibleContent(dataBackupExpanded) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = { exportLauncher.launch("shiftcal-backup.json") },
                            modifier = Modifier.weight(1f),
                            enabled = !state.busy,
                        ) { Text("导出 JSON") }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f),
                            enabled = !state.busy,
                        ) { Text("导入备份") }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = { exportIcsLauncher.launch("shiftcal.ics") },
                            modifier = Modifier.weight(1f),
                            enabled = !state.busy,
                        ) { Text("导出 ICS") }
                        OutlinedButton(
                            onClick = { importIcsLauncher.launch(arrayOf("text/calendar", "text/plain", "*/*")) },
                            modifier = Modifier.weight(1f),
                            enabled = !state.busy,
                        ) { Text("导入 ICS") }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("导入历史") }
                    Spacer(Modifier.height(4.dp))
                    SettingSwitchRow(
                        title = "备份包含 DeepSeek API Key",
                        subtitle = "关闭后导出的备份不含 API Key，恢复时保留本机现有 Key",
                        checked = settings.backupIncludeApiKey,
                        onCheckedChange = viewModel::setBackupIncludeApiKey,
                    )
                }
            }

            SectionCard {
                CollapsibleHeader(
                    title = "数据说明",
                    subtitle = "本机保存、联网与备份隐私说明",
                    expanded = dataInfoExpanded,
                    onToggle = { dataInfoExpanded = !dataInfoExpanded },
                )
                CollapsibleContent(dataInfoExpanded) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "日程、状态、设置、导入历史只保存在本机；不登录、不进行云同步。" +
                            "农历、节气由本机离线计算；法定节假日与调休数据会自动联网更新，" +
                            "离线时使用本机缓存或内置数据。联网还用于导入页获取校准日期；只有你在导入页主动点击「AI 解析」时，" +
                            "才会把输入的文本发送给 DeepSeek。DeepSeek API Key 只保存在本机，" +
                            "仅在你开启「备份包含 API Key」时随导出的备份文件一起保存；备份文件未加密，请妥善保管，" +
                            "不要分享给他人。导出的 ICS 文件也包含排班信息，请妥善保管。" +
                            "卸载应用会丢失全部数据，建议定期导出备份。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 解析
            SectionCard {
                CardTitle("解析")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("兼容模式", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = "默认开启；关闭后按严格格式解析",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.compatMode,
                        onCheckedChange = viewModel::setCompatMode,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "当前日期来源：${if (settings.lastDateOrigin == "NETWORK") "网络" else "本机"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SectionCard {
                CardTitle("关于")
                Text("日历 · 版本 ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = "本地日常管理：导入与查看、自定义状态、桌面小组件",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showCustomAccentPicker) {
        ColorPickerDialog(
            initialColor = settings.customAccentColor,
            title = "自定义主题色",
            onDismiss = { showCustomAccentPicker = false },
            onConfirm = { color ->
                showCustomAccentPicker = false
                viewModel.setCustomAccentColor(color)
            },
        )
    }

    // 恢复确认弹窗：选择覆盖或合并
    state.pendingFile?.let { file ->
        val preview = state.mergePreview
        AlertDialog(
            onDismissRequest = viewModel::dismissRestoreDialog,
            title = { Text("恢复备份") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("备份版本：${file.version}，导出时间：${file.exportedAt.replace('T', ' ').take(16)}")
                    Text("记录 ${file.shifts.size} 条、状态 ${file.statuses.size} 条、导入历史 ${file.importRecords.size} 条")
                    if (preview != null) {
                        Text("与本机数据冲突：记录 ${preview.shiftConflicts} 天")
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("「覆盖」将清空本机数据后按备份重建。")
                    Text("「合并」保留本机数据：记录同一天冲突可选择以导入文件为准或跳过；状态按 ID 去重，导入历史按内容去重。")
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::restoreOverwrite) { Text("覆盖") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { viewModel.restoreMerge(MergeShiftPolicy.PREFER_FILE) }) {
                        Text("合并·以文件为准")
                    }
                    TextButton(onClick = { viewModel.restoreMerge(MergeShiftPolicy.SKIP) }) {
                        Text("合并·跳过冲突")
                    }
                }
            },
        )
    }
}

/** 设置分组内容的展开/收起动画。 */
@Composable
private fun CollapsibleContent(
    expanded: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = expanded,
        enter = expandVertically(tween(400, easing = FastOutSlowInEasing)) +
            fadeIn(tween(300, easing = FastOutSlowInEasing)),
        exit = shrinkVertically(tween(320, easing = FastOutSlowInEasing)) +
            fadeOut(tween(220, easing = FastOutSlowInEasing)),
    ) {
        Column(content = content)
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.size(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ScaleSliderRow(
    title: String,
    subtitle: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    onCommit: (Float) -> Unit,
) {
    var draft by remember(value) { mutableStateOf(value) }
    val steps = (((range.endInclusive - range.start) / step).roundToInt() - 1).coerceAtLeast(0)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.size(8.dp))
            Text(
                text = "${(draft * 100).roundToInt()}%",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = draft,
            onValueChange = { draft = it },
            onValueChangeFinished = { onCommit(draft) },
            valueRange = range,
            steps = steps,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "${(range.start * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "每次 ${(step * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "${(range.endInclusive * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ThemePreviewCard() {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(scheme.primary, scheme.primaryContainer)))
            .padding(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "2026 年 12 月 · 效果预览",
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onPrimary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("晚班", "休息", "出游").forEachIndexed { index, label ->
                    val bg = when (index) {
                        0 -> scheme.primary
                        1 -> scheme.tertiaryContainer
                        else -> scheme.secondaryContainer
                    }
                    val fg = when (index) {
                        0 -> scheme.onPrimary
                        1 -> scheme.onTertiaryContainer
                        else -> scheme.onSecondaryContainer
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = fg)
                    }
                }
            }
            Text(
                text = "主色、卡片、按钮与字体都会实时应用到这里和整个应用。",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onPrimary.copy(alpha = 0.85f),
            )
        }
    }
}

/** 可折叠设置区的标题行。 */
@Composable
private fun CollapsibleHeader(
    title: String,
    subtitle: String? = null,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.size(12.dp))
        Text(
            text = if (expanded) "收起" else "展开",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
