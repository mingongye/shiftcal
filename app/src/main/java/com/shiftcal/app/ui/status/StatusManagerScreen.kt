package com.shiftcal.app.ui.status

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.ui.common.CardTitle
import com.shiftcal.app.ui.common.ColorPickerDialog
import com.shiftcal.app.ui.common.SectionCard
import com.shiftcal.app.ui.theme.appCorner

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusManagerScreen(
    viewModel: StatusViewModel,
    onBack: () -> Unit,
) {
    val statuses by viewModel.statuses.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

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
                title = { Text("状态") },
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
            Spacer(Modifier.height(4.dp))

            SectionCard {
                CardTitle("状态列表")
                Text(
                    text = "本地解析只识别「上班」和「休息」；点击「AI 解析」时可以识别已创建的自定义状态，结果仍会先进入预览确认。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))

                statuses.forEach { status ->
                    StatusRow(
                        status = status,
                        onEdit = { viewModel.startEdit(status) },
                        onDelete = { viewModel.requestDelete(status) },
                    )
                }

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = viewModel::startCreate,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("新增状态") }
            }

            SectionCard {
                CardTitle("说明")
                Text(
                    text = "所有状态都可以修改名称、简称、颜色和时间段设置，也可以删除。删除状态时，",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "正在使用它的日期会恢复为暂无安排。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }

    state.editing?.let { status ->
        StatusEditorDialog(
            initial = status,
            isNew = state.creating,
            onDismiss = viewModel::dismissEditor,
            onSave = viewModel::save,
        )
    }

    state.pendingDelete?.let { pending ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDelete,
            title = { Text("删除「${pending.status.name}」？") },
            text = {
                Text(
                    if (pending.usedDays > 0) {
                        "有 ${pending.usedDays} 条记录正在使用这个状态，删除后这些记录会被移除。"
                    } else {
                        "这个状态没有被任何记录使用，可以安全删除。"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDelete) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDelete) { Text("取消") }
            },
        )
    }
}

/**
 * 可在其他页面（例如日期详情）内嵌打开的状态管理弹窗。
 * 与状态管理页共用同一个 ViewModel 和编辑/删除确认弹窗。
 */
@Composable
fun StatusManagerDialog(
    viewModel: StatusViewModel,
    onDismiss: () -> Unit,
) {
    val statuses by viewModel.statuses.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("管理状态") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "所有状态都可以编辑或删除；删除状态会同时移除使用它的记录。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                statuses.forEach { status ->
                    StatusRow(
                        status = status,
                        onEdit = { viewModel.startEdit(status) },
                        onDelete = { viewModel.requestDelete(status) },
                    )
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = viewModel::startCreate,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("新增状态") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("完成") } },
    )

    state.editing?.let { status ->
        StatusEditorDialog(
            initial = status,
            isNew = state.creating,
            onDismiss = viewModel::dismissEditor,
            onSave = viewModel::save,
        )
    }

    state.pendingDelete?.let { pending ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDelete,
            title = { Text("删除「${pending.status.name}」？") },
            text = {
                Text(
                    if (pending.usedDays > 0) {
                        "有 ${pending.usedDays} 条记录正在使用这个状态，删除后这些记录会被移除。"
                    } else {
                        "这个状态没有被任何记录使用，可以安全删除。"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDelete) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDelete) { Text("取消") }
            },
        )
    }
}

@Composable
private fun StatusRow(
    status: ShiftStatus,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(Color(status.colorArgb)),
        )
        Spacer(Modifier.size(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = status.name + if (status.builtIn) "（内置）" else "",
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    append("简称「${status.shortLabel}」")
                    append(if (status.requiresTime) " · 带时间段" else " · 不带时间段")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onEdit) { Text("编辑") }
        TextButton(onClick = onDelete) {
            Text("删除", color = MaterialTheme.colorScheme.error)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusEditorDialog(
    initial: ShiftStatus,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (StatusDraft) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial.name) }
    var shortLabel by remember(initial) { mutableStateOf(initial.shortLabel) }
    var colorArgb by remember(initial) { mutableStateOf(initial.colorArgb) }
    var requiresTime by remember(initial) { mutableStateOf(initial.requiresTime) }
    var showColorPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "新增状态" else "编辑状态") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 8) name = it },
                    label = { Text("名称（最多 8 字）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = shortLabel,
                    onValueChange = { if (it.length <= 2) shortLabel = it },
                    label = { Text("月历简称（最多 2 字）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("颜色", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ShiftStatus.COLOR_PALETTE.forEachIndexed { index, candidate ->
                        val selected = candidate == colorArgb
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(candidate))
                                .then(
                                    if (selected) Modifier.border(
                                        2.dp,
                                        MaterialTheme.colorScheme.onSurface,
                                        CircleShape,
                                    ) else Modifier
                                )
                                .semantics { contentDescription = "颜色 ${index + 1}" }
                                .clickable(onClickLabel = "选择该颜色") { colorArgb = candidate },
                        )
                    }
                }
                OutlinedButton(onClick = { showColorPicker = true }) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Color(colorArgb)),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("自定义颜色")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("需要填写时间段", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = "开启后记录需要填写起止时间，如「值班 18:00-22:00」",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = requiresTime,
                        onCheckedChange = { requiresTime = it },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        StatusDraft(
                            id = initial.id,
                            name = name,
                            shortLabel = shortLabel,
                            colorArgb = colorArgb,
                            requiresTime = requiresTime,
                            builtIn = initial.builtIn,
                            isNew = isNew,
                        )
                    )
                },
                enabled = name.isNotBlank(),
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )

    if (showColorPicker) {
        ColorPickerDialog(
            initialColor = colorArgb,
            title = "自定义状态颜色",
            onDismiss = { showColorPicker = false },
            onConfirm = { picked ->
                colorArgb = picked
                showColorPicker = false
            },
        )
    }
}
