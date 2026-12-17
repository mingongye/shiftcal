package com.shiftcal.app.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.shiftcal.app.data.DayNoteRepository
import com.shiftcal.app.data.ShiftRepository
import com.shiftcal.app.data.StatusRepository
import com.shiftcal.app.domain.model.Shift
import com.shiftcal.app.domain.model.ShiftStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class SearchDay(
    val date: LocalDate,
    val shifts: List<Shift>,
    val note: String,
)

data class SearchUiState(
    val query: String = "",
    val results: List<SearchDay> = emptyList(),
    val statuses: List<ShiftStatus> = ShiftStatus.BUILT_INS,
)

class SearchViewModel(
    shiftRepository: ShiftRepository,
    statusRepository: StatusRepository,
    noteRepository: DayNoteRepository,
) : ViewModel() {
    private val query = MutableStateFlow("")

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val state: StateFlow<SearchUiState> = combine(
        query,
        combine(
            shiftRepository.observeAll(),
            statusRepository.observeAll(),
            noteRepository.observeAll(),
        ) { shifts, statuses, notes ->
            Triple(shifts, statuses, notes)
        },
    ) { q, (shifts, statuses, notes) ->
        val statusById = statuses.associateBy { it.id }
        val noteByDate = notes.associate { it.date to it.note }
        val keyword = q.trim()
        if (keyword.isEmpty()) {
            SearchUiState(query = q, results = emptyList(), statuses = statuses)
        } else {
            val grouped = shifts.groupBy { it.date }
            val dates = (grouped.keys + noteByDate.keys).toSortedSet(compareByDescending { it })
            val results = dates.mapNotNull { date ->
                val dayShifts = grouped[date].orEmpty().sortedBy { statusById[it.statusId]?.sortOrder ?: 999 }
                val note = noteByDate[date].orEmpty()
                val haystack = buildString {
                    append(date.toString())
                    append(' ')
                    append("${date.monthValue}/${date.dayOfMonth}")
                    append(' ')
                    append("${date.monthValue}月${date.dayOfMonth}日")
                    append(' ')
                    for (shift in dayShifts) {
                        val status = statusById[shift.statusId] ?: ShiftStatus.fallback(shift.statusId)
                        append(status.name)
                        append(' ')
                        append(status.shortLabel)
                        append(' ')
                        append(shift.timeRangeText())
                        append(' ')
                    }
                    append(note)
                }
                if (haystack.contains(keyword, ignoreCase = true)) {
                    SearchDay(date, dayShifts, note)
                } else {
                    null
                }
            }
            SearchUiState(query = q, results = results, statuses = statuses)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun onQueryChange(value: String) { query.value = value }

    class Factory(
        private val shiftRepository: ShiftRepository,
        private val statusRepository: StatusRepository,
        private val noteRepository: DayNoteRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SearchViewModel(shiftRepository, statusRepository, noteRepository) as T
    }
}
