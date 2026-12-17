package com.shiftcal.app.ui.year

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shiftcal.app.data.ShiftRepository
import com.shiftcal.app.data.StatusRepository
import com.shiftcal.app.domain.model.Shift
import com.shiftcal.app.domain.model.ShiftStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class YearUiState(
    val year: Int = LocalDate.now().year,
    val shifts: List<Shift> = emptyList(),
    val statuses: List<ShiftStatus> = ShiftStatus.BUILT_INS,
)

class YearViewModel(
    private val shiftRepository: ShiftRepository,
    private val statusRepository: StatusRepository,
) : ViewModel() {
    private val year = MutableStateFlow(LocalDate.now().year)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<YearUiState> = year.flatMapLatest { y ->
        combine(
            shiftRepository.observeRange(LocalDate.of(y, 1, 1), LocalDate.of(y, 12, 31)),
            statusRepository.observeAll(),
        ) { shifts, statuses ->
            YearUiState(y, shifts, statuses)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), YearUiState())

    fun prevYear() { year.value -= 1 }
    fun nextYear() { year.value += 1 }

    class Factory(
        private val shiftRepository: ShiftRepository,
        private val statusRepository: StatusRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            YearViewModel(shiftRepository, statusRepository) as T
    }
}
