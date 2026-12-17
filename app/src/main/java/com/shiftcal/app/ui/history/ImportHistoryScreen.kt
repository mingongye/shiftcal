package com.shiftcal.app.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shiftcal.app.data.ImportRecordDao
import com.shiftcal.app.data.ImportRecordEntity
import com.shiftcal.app.ui.common.CardTitle
import com.shiftcal.app.ui.common.EmptyState
import com.shiftcal.app.ui.common.SectionCard
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 导入历史 ViewModel。 */
class HistoryViewModel(private val dao: ImportRecordDao) : ViewModel() {

    val records: StateFlow<List<ImportRecordEntity>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun delete(record: ImportRecordEntity) {
        viewModelScope.launch { dao.delete(record) }
    }

    fun clearAll() {
        viewModelScope.launch { dao.deleteAll() }
    }

    class Factory(private val dao: ImportRecordDao) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = HistoryViewModel(dao) as T
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportHistoryScreen(
    viewModel: HistoryViewModel,
    onBack: () -> Unit,
    onReimport: (ImportRecordEntity) -> Unit,
) {
    val records by viewModel.records.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf<ImportRecordEntity?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("导入历史") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "返回")
                    }
                },
                actions = {
                    if (records.isNotEmpty()) {
                        TextButton(onClick = { confirmClear = true }) { Text("清空") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (records.isEmpty()) {
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                EmptyState("还没有导入记录")
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
        ) {
            items(records, key = { it.id }) { record ->
                SectionCard(
                    modifier = Modifier.clickable { selected = record },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = "${record.targetYear} 年 ${record.targetMonth} 月",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "导入时间：${record.importedAt.toString().replace('T', ' ').substring(0, 16)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "文本月份：${record.textMonth?.let { "$it 月" } ?: "未识别"} · " +
                            "日期来源：${if (record.dateOrigin == "NETWORK") "网络" else "本机"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "成功 ${record.successCount} · 警告 ${record.warningCount} · " +
                            "错误 ${record.errorCount} · 冲突 ${record.conflictCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    selected?.let { record ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text("导入详情") },
            text = {
                Column {
                    Text("目标年月：${record.targetYear} 年 ${record.targetMonth} 月")
                    Text("文本月份：${record.textMonth?.let { "$it 月" } ?: "未识别"}")
                    Text("日期来源：${if (record.dateOrigin == "NETWORK") "网络" else "本机"}")
                    Text("兼容模式：${if (record.compat) "开启" else "关闭"}")
                    Text(
                        "成功 ${record.successCount} · 警告 ${record.warningCount} · " +
                            "错误 ${record.errorCount} · 冲突 ${record.conflictCount}"
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("原文", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = record.rawText.take(600),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    selected = null
                    onReimport(record)
                }) { Text("再次导入") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.delete(record)
                        selected = null
                    }) { Text("删除") }
                    TextButton(onClick = { selected = null }) { Text("关闭") }
                }
            },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空导入历史？") },
            text = { Text("将删除全部导入记录，此操作不可撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearAll()
                    confirmClear = false
                }) { Text("清空") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } },
        )
    }
}
