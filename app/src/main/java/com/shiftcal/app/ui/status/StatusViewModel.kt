package com.shiftcal.app.ui.status

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shiftcal.app.data.DeleteStatusResult
import com.shiftcal.app.data.StatusRepository
import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

/** 状态管理页 UI 状态。 */
data class StatusUiState(
    val message: String? = null,
    /** 正在编辑的状态；null 表示未打开编辑弹窗。 */
    val editing: ShiftStatus? = null,
    /** 新建中的状态（isNew = true）。 */
    val creating: Boolean = false,
    /** 待确认删除的状态及其使用天数。 */
    val pendingDelete: PendingDelete? = null,
)

/** 待确认删除。 */
data class PendingDelete(
    val status: ShiftStatus,
    val usedDays: Int,
)

/** 状态编辑表单。 */
data class StatusDraft(
    val id: String,
    val name: String,
    val shortLabel: String,
    val colorArgb: Long,
    val requiresTime: Boolean,
    val builtIn: Boolean,
    val isNew: Boolean,
) {
    fun toStatus(sortOrder: Int): ShiftStatus = ShiftStatus(
        id = id,
        name = name.trim(),
        shortLabel = shortLabel.trim().ifEmpty { name.trim().take(2) },
        colorArgb = colorArgb,
        requiresTime = requiresTime,
        builtIn = builtIn,
        sortOrder = sortOrder,
    )
}

class StatusViewModel(
    private val statusRepository: StatusRepository,
    private val widgetUpdater: WidgetUpdater,
) : ViewModel() {

    val statuses: StateFlow<List<ShiftStatus>> = statusRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _state = MutableStateFlow(StatusUiState())
    val state: StateFlow<StatusUiState> = _state.asStateFlow()

    fun dismissMessage() {
        _state.value = _state.value.copy(message = null)
    }

    /** 打开新建弹窗。 */
    fun startCreate() {
        val nextOrder = (statuses.value.maxOfOrNull { it.sortOrder } ?: 0) + 1
        _state.value = _state.value.copy(
            creating = true,
            editing = ShiftStatus(
                id = "custom_" + UUID.randomUUID().toString().take(8),
                name = "",
                shortLabel = "",
                colorArgb = ShiftStatus.COLOR_PALETTE[nextOrder % ShiftStatus.COLOR_PALETTE.size],
                requiresTime = false,
                builtIn = false,
                sortOrder = nextOrder,
            ),
        )
    }

    fun startEdit(status: ShiftStatus) {
        _state.value = _state.value.copy(creating = false, editing = status)
    }

    fun dismissEditor() {
        _state.value = _state.value.copy(editing = null, creating = false)
    }

    /** 保存新建或编辑。名称为空时拒绝。 */
    fun save(draft: StatusDraft) {
        val name = draft.name.trim()
        if (name.isEmpty()) {
            _state.value = _state.value.copy(message = "状态名称不能为空")
            return
        }
        if (name.length > 8) {
            _state.value = _state.value.copy(message = "状态名称最多 8 个字")
            return
        }
        viewModelScope.launch {
            val sortOrder = if (draft.isNew) {
                (statusRepository.getAll().maxOfOrNull { it.sortOrder } ?: 0) + 1
            } else {
                statusRepository.getById(draft.id)?.sortOrder ?: 0
            }
            statusRepository.upsert(draft.toStatus(sortOrder))
            widgetUpdater.refresh()
            _state.value = _state.value.copy(
                editing = null,
                creating = false,
                message = if (draft.isNew) "已新增状态「$name」" else "已保存「$name」",
            )
        }
    }

    /** 点击删除：先统计使用天数，再弹确认框。 */
    fun requestDelete(status: ShiftStatus) {
        viewModelScope.launch {
            val used = statusRepository.countUsage(status.id)
            _state.value = _state.value.copy(pendingDelete = PendingDelete(status, used))
        }
    }

    fun dismissDelete() {
        _state.value = _state.value.copy(pendingDelete = null)
    }

    /** 确认删除：使用该状态的日期恢复为无安排。 */
    fun confirmDelete() {
        val pending = _state.value.pendingDelete ?: return
        viewModelScope.launch {
            val result: DeleteStatusResult = statusRepository.delete(pending.status.id)
            widgetUpdater.refresh()
            _state.value = _state.value.copy(
                pendingDelete = null,
                message = result.message,
            )
        }
    }

    class Factory(
        private val statusRepository: StatusRepository,
        private val widgetUpdater: WidgetUpdater,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            StatusViewModel(statusRepository, widgetUpdater) as T
    }
}
