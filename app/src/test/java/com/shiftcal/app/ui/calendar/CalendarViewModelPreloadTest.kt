package com.shiftcal.app.ui.calendar

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.shiftcal.app.data.AppDatabase
import com.shiftcal.app.data.CalendarViewMode
import com.shiftcal.app.data.DayNoteRepository
import com.shiftcal.app.data.HolidayRepository
import com.shiftcal.app.data.SettingsStore
import com.shiftcal.app.data.ShiftRepository
import com.shiftcal.app.data.SpecialDateRepository
import com.shiftcal.app.data.StatusRepository
import com.shiftcal.app.domain.model.Shift
import com.shiftcal.app.domain.model.ShiftSource
import com.shiftcal.app.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

/**
 * 滑动翻页时「先默认色、后状态色」的回归测试。
 *
 * 1. 停留在某个月/某一周时，状态里已经包含左右相邻页的排班（滑动一开始就有颜色）。
 * 2. 翻页提交后，不会先发出「新页面 + 旧范围数据」的中间态（不闪默认色）；
 *    等新范围的数据到位后一次性发出完整状态。
 * 3. 同月内切换周不重新查询，选中日立即生效。
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CalendarViewModelPreloadTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var viewModel: CalendarViewModel

    private val nov20 = LocalDate.of(2026, 11, 20)
    private val dec5 = LocalDate.of(2026, 12, 5)
    private val dec23 = LocalDate.of(2026, 12, 23)
    private val jan5 = LocalDate.of(2027, 1, 5)
    private val feb5 = LocalDate.of(2027, 2, 5)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            val shifts = ShiftRepository(database.shiftDao(), database)
            listOf(nov20, dec5, dec23, jan5, feb5).forEach { date ->
                shifts.save(Shift(date = date, statusId = "WORK", source = ShiftSource.MANUAL))
            }
        }
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private fun createViewModel(yearMonth: YearMonth, selected: LocalDate) {
        val shiftRepository = ShiftRepository(database.shiftDao(), database)
        viewModel = CalendarViewModel(
            shiftRepository = shiftRepository,
            settingsStore = SettingsStore(context),
            widgetUpdater = WidgetUpdater(context),
            statusRepository = StatusRepository(database.shiftStatusDao(), database.shiftDao(), database),
            holidayRepository = HolidayRepository(context),
            specialDateRepository = SpecialDateRepository(database.specialDateDao()),
            noteRepository = DayNoteRepository(database.dayNoteDao()),
            savedStateHandle = SavedStateHandle(
                mapOf(
                    "calendar_year_month" to yearMonth.toString(),
                    "calendar_selected_date" to selected.toString(),
                )
            ),
        )
    }

    private suspend fun awaitState(predicate: (CalendarUiState) -> Boolean): CalendarUiState =
        withTimeout(10_000) { viewModel.state.first(predicate) }

    @Test
    fun `月视图预加载相邻月且翻页不发出旧数据中间态`() = runBlocking {
        createViewModel(YearMonth.of(2026, 12), LocalDate.of(2026, 12, 17))

        val initial = awaitState { it.settingsLoaded && it.yearMonth == YearMonth.of(2026, 12) }
        // 上一月（2026-11）和下一月（2027-01）的日期在停留于 12 月时就已带颜色数据
        assertTrue("上一月的数据应已预加载", nov20 in initial.shifts)
        assertTrue("本月的数据应已加载", dec5 in initial.shifts)
        assertTrue("下一月的数据应已预加载", jan5 in initial.shifts)
        assertFalse("再后一个月不在预加载范围内", feb5 in initial.shifts)

        // 翻到下一月：等待新数据期间必须维持旧的完整状态，不能出现「2027-01 + 缺数据」
        viewModel.nextMonth()
        val rightAfterNext = viewModel.state.value
        if (rightAfterNext.yearMonth == YearMonth.of(2027, 1)) {
            assertTrue("新月份一旦发出，就必须已带下一月的预加载数据", feb5 in rightAfterNext.shifts)
            assertTrue("新月份一旦发出，就必须已带本月数据", jan5 in rightAfterNext.shifts)
        } else {
            assertEquals(YearMonth.of(2026, 12), rightAfterNext.yearMonth)
        }

        val jan = awaitState { it.yearMonth == YearMonth.of(2027, 1) }
        assertTrue("新窗口应包含下一月（2027-02）", feb5 in jan.shifts)
        assertTrue("新窗口应包含本月", jan5 in jan.shifts)
        assertTrue("新窗口向前覆盖 2026-12", dec5 in jan.shifts)
        assertFalse("旧窗口的 2026-11-20 已不在新范围", nov20 in jan.shifts)
        assertEquals(LocalDate.of(2026, 12, 17), jan.selectedDate)

        // 翻回上一月：旧范围不含 2026-11-20，同样要等新数据到位再发出
        viewModel.prevMonth()
        val rightAfterPrev = viewModel.state.value
        if (rightAfterPrev.yearMonth == YearMonth.of(2026, 12)) {
            assertTrue("回翻后必须已有上一月数据", nov20 in rightAfterPrev.shifts)
        } else {
            assertEquals(YearMonth.of(2027, 1), rightAfterPrev.yearMonth)
        }
        val dec = awaitState { it.yearMonth == YearMonth.of(2026, 12) }
        assertTrue(nov20 in dec.shifts)
        assertTrue(jan5 in dec.shifts)
    }

    @Test
    fun `周视图预加载前后相邻周且跨月翻周不发出旧数据中间态`() = runBlocking {
        createViewModel(YearMonth.of(2027, 1), LocalDate.of(2027, 1, 1))
        viewModel.setViewMode(CalendarViewMode.WEEK)
        val initial = awaitState {
            it.settingsLoaded && it.viewMode == CalendarViewMode.WEEK && it.selectedDate == LocalDate.of(2027, 1, 1)
        }
        // 选中 1/1（周五），所在周 12/28-1/3；上一周 12/21-12/27 原先不在可见范围内
        assertTrue("上一周的数据应已预加载", LocalDate.of(2026, 12, 23) in initial.shifts)
        assertTrue("下一周的数据应已预加载", LocalDate.of(2027, 1, 5) in initial.shifts)

        // 同月内翻到下一周：所需范围不变，选中日立即生效且数据仍在
        viewModel.nextWeek()
        val nextWeek = awaitState { it.selectedDate == LocalDate.of(2027, 1, 8) }
        assertEquals(YearMonth.of(2027, 1), nextWeek.yearMonth)
        assertTrue(nextWeek.shifts.containsKey(LocalDate.of(2026, 12, 23)))
        assertTrue(nextWeek.shifts.containsKey(LocalDate.of(2027, 1, 5)))

        viewModel.prevWeek()
        awaitState { it.selectedDate == LocalDate.of(2027, 1, 1) }

        // 再向前翻周进入 2026-12：新窗口从 2026-11-01 开始，旧数据尚未覆盖
        viewModel.prevWeek()
        val rightAfterPrev = viewModel.state.value
        if (rightAfterPrev.yearMonth == YearMonth.of(2026, 12)) {
            assertTrue("跨月后一旦发出已进入 12 月的状态就必须已有 2026-11-20", nov20 in rightAfterPrev.shifts)
        } else {
            // 尚未拿到 12 月的预加载窗口前，界面仍停留在旧月份的完整状态
            assertEquals(YearMonth.of(2027, 1), rightAfterPrev.yearMonth)
        }
        val dec = awaitState {
            it.yearMonth == YearMonth.of(2026, 12) && it.selectedDate == LocalDate.of(2026, 12, 25)
        }
        assertTrue("新窗口应包含上一月日期", nov20 in dec.shifts)
        assertTrue("新窗口应包含下一月日期", jan5 in dec.shifts)
    }
}
