package com.shiftcal.app

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.shiftcal.app.data.AppDatabase
import com.shiftcal.app.data.BackupManager
import com.shiftcal.app.data.DateProvider
import com.shiftcal.app.data.DeepSeekClient
import com.shiftcal.app.data.ImportRecordDao
import com.shiftcal.app.data.SettingsStore
import com.shiftcal.app.data.ShiftRepository
import com.shiftcal.app.data.StatusRepository
import com.shiftcal.app.data.HolidayRepository
import com.shiftcal.app.data.IcsManager
import com.shiftcal.app.data.SpecialDateRepository
import com.shiftcal.app.data.DayNoteRepository
import com.shiftcal.app.domain.calendar.LunarInfo
import com.shiftcal.app.widget.WidgetUpdater
import com.shiftcal.app.widget.WidgetMidnightScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.YearMonth

/** 轻量依赖容器，不引入 DI 框架。 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase by lazy {
        Room.databaseBuilder(appContext, AppDatabase::class.java, "shiftcal.db")
            // 显式迁移：不能退回破坏性迁移，否则升级会静默清空用户安排
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
            )
            .addCallback(AppDatabase.SEED_CALLBACK)
            .build()
    }

    val settingsStore: SettingsStore by lazy { SettingsStore(appContext) }

    val shiftRepository: ShiftRepository by lazy { ShiftRepository(database.shiftDao(), database) }

    val statusRepository: StatusRepository by lazy {
        StatusRepository(database.shiftStatusDao(), database.shiftDao(), database)
    }

    val specialDateRepository: SpecialDateRepository by lazy {
        SpecialDateRepository(database.specialDateDao())
    }

    val dayNoteRepository: DayNoteRepository by lazy {
        DayNoteRepository(database.dayNoteDao())
    }

    val importRecordDao: ImportRecordDao by lazy { database.importRecordDao() }

    val dateProvider: DateProvider by lazy { DateProvider() }

    val holidayRepository: HolidayRepository by lazy { HolidayRepository(appContext) }

    val deepSeekClient: DeepSeekClient by lazy { DeepSeekClient() }

    val icsManager: IcsManager by lazy {
        IcsManager(appContext, shiftRepository, statusRepository, widgetUpdater)
    }

    val widgetUpdater: WidgetUpdater by lazy { WidgetUpdater(appContext) }

    val backupManager: BackupManager by lazy {
        BackupManager(
            context = appContext,
            database = database,
            shiftRepository = shiftRepository,
            importRecordDao = importRecordDao,
            settingsStore = settingsStore,
            widgetUpdater = widgetUpdater,
            statusRepository = statusRepository,
            specialDateRepository = specialDateRepository,
            noteRepository = dayNoteRepository,
        )
    }
}

class ShiftCalApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        WidgetMidnightScheduler.schedule(this)
        // 启动瞬间先只渲染界面：把农历预热、网络刷新和小组件刷新拆开并延后，避免与首帧争抢主线程/IO
        scope.launch {
            runCatching { LunarInfo.prefetchMonth(YearMonth.now()) }
        }
        scope.launch {
            delay(1_200)
            runCatching { container.holidayRepository.refreshIfStale() }
        }
        scope.launch {
            delay(2_000)
            runCatching { container.widgetUpdater.refresh() }
        }
    }

    companion object {
        private val scope = kotlinx.coroutines.CoroutineScope(
            kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO
        )
    }
}

/** 便捷访问容器。 */
val Context.appContainer: AppContainer
    get() = when (val app = applicationContext) {
        is ShiftCalApp -> app.container
        else -> error("ShiftCalApp 未初始化")
    }
