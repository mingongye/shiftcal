package com.shiftcal.app.ui

import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.shiftcal.app.appContainer
import com.shiftcal.app.data.AppSettings
import com.shiftcal.app.ui.calendar.CalendarScreen
import com.shiftcal.app.ui.calendar.CalendarViewModel
import com.shiftcal.app.ui.calendar.ShiftListScreen
import com.shiftcal.app.ui.cycle.CycleTemplateScreen
import com.shiftcal.app.ui.detail.DayDetailScreen
import com.shiftcal.app.ui.history.HistoryViewModel
import com.shiftcal.app.ui.history.ImportHistoryScreen
import com.shiftcal.app.ui.importer.ImportScreen
import com.shiftcal.app.ui.importer.ImportViewModel
import com.shiftcal.app.ui.settings.SettingsScreen
import com.shiftcal.app.ui.settings.SettingsViewModel
import com.shiftcal.app.ui.search.SearchScreen
import com.shiftcal.app.ui.search.SearchViewModel
import com.shiftcal.app.ui.special.SpecialDatesScreen
import com.shiftcal.app.ui.status.StatusManagerScreen
import com.shiftcal.app.ui.status.StatusViewModel
import com.shiftcal.app.ui.tools.DateCalcScreen
import com.shiftcal.app.ui.year.YearViewScreen
import com.shiftcal.app.ui.year.YearViewModel
import com.shiftcal.app.ui.theme.ShiftCalTheme
import com.shiftcal.app.ui.theme.themeBackgroundArgb
import java.time.LocalDate

private object Routes {
    const val CALENDAR = "calendar"
    const val LIST = "list"
    const val IMPORT = "import"
    const val IMPORT_REIMPORT = "import?recordId={recordId}"
    const val DAY = "day/{date}"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val STATUSES = "statuses"
    const val CYCLE = "cycle"
    const val YEAR = "year"
    const val SEARCH = "search"
    const val SPECIAL_DATES = "special_dates"
    const val DATE_CALC = "date_calc"

    fun day(date: LocalDate) = "day/$date"
    fun reimport(recordId: Long) = "import?recordId=$recordId"
}

private fun NavBackStackEntry.dayDateOrNull(): LocalDate? =
    arguments?.getString("date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

private fun dayTransitionForward(initial: NavBackStackEntry, target: NavBackStackEntry): Boolean {
    val from = initial.dayDateOrNull()
    val to = target.dayDateOrNull()
    return when {
        from != null && to != null -> to.isAfter(from)
        from == null && to != null -> true
        else -> false
    }
}

/** 一次启动/跳转请求；id 用于区分内容相同但重复发生的跳转。 */
private data class NavEvent(
    val action: String?,
    val date: String?,
    val id: Long,
) {
    companion object {
        fun fromIntent(intent: Intent?): NavEvent = NavEvent(
            action = intent?.getStringExtra("nav_action") ?: intent?.action,
            date = intent?.getStringExtra("nav_date") ?: intent?.getStringExtra(MainActivity.EXTRA_DATE),
            id = System.nanoTime(),
        )
    }
}

class MainActivity : ComponentActivity() {

    private var navEvent by mutableStateOf(NavEvent.fromIntent(null))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 重建（如旋转屏幕）时不要重复消费启动 Intent，避免又跳回详情页
        if (savedInstanceState == null) {
            navEvent = NavEvent.fromIntent(intent)
        }

        val container = appContainer
        // 首帧之前同步预取主题设置，避免先按默认主题渲染再切回用户保存的主题
        val initialSettings = container.settingsStore.currentBlocking()
        val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        window.setBackgroundDrawable(
            ColorDrawable(
                themeBackgroundArgb(
                    themeStyle = initialSettings.themeStyle,
                    themeMode = initialSettings.themeMode,
                    systemDark = systemDark,
                )
            )
        )

        setContent {
            val settings by container.settingsStore.settings.collectAsStateWithLifecycle(
                initialValue = initialSettings,
            )
            ShiftCalTheme(
                themeMode = settings.themeMode,
                themeStyle = settings.themeStyle,
                accentColor = settings.accentColor,
                customAccentColor = settings.customAccentColor,
                fontScale = settings.fontScale,
                spacing = settings.spacing,
                corner = settings.corner,
            ) {
                AppNavHost(navEvent = navEvent)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        navEvent = NavEvent.fromIntent(intent)
    }

    companion object {
        const val ACTION_OPEN_CALENDAR = "com.shiftcal.app.action.OPEN_CALENDAR"
        const val ACTION_OPEN_DAY = "com.shiftcal.app.action.OPEN_DAY"
        const val EXTRA_DATE = "date"
    }
}

@Composable
private fun AppNavHost(navEvent: NavEvent) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val container = context.appContainer
    val navController = rememberNavController()

    // 处理小组件等外部入口的跳转（含应用已在运行时通过 onNewIntent 到达的新意图）
    LaunchedEffect(navEvent.id) {
        val action = navEvent.action
        val dateStr = navEvent.date
        when (action) {
            MainActivity.ACTION_OPEN_DAY -> {
                val date = dateStr?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                if (date != null) navController.navigate(Routes.day(date))
            }
            MainActivity.ACTION_OPEN_CALENDAR -> navController.popBackStack(Routes.CALENDAR, false)
        }
    }

    val calendarVm: CalendarViewModel = viewModel(
        factory = CalendarViewModel.Factory(
            container.shiftRepository,
            container.settingsStore,
            container.widgetUpdater,
            container.statusRepository,
            container.holidayRepository,
            container.specialDateRepository,
            container.dayNoteRepository,
        )
    )
    // 状态管理在详情页和“状态”页共用，修改后两边立即同步
    val statusVm: StatusViewModel = viewModel(
        factory = StatusViewModel.Factory(
            container.statusRepository,
            container.widgetUpdater,
        )
    )

    NavHost(
        navController = navController,
        startDestination = Routes.CALENDAR,
        enterTransition = {
            fadeIn(tween(420, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(540, easing = FastOutSlowInEasing)) { it / 10 } +
                scaleIn(tween(540, easing = FastOutSlowInEasing), initialScale = 0.985f)
        },
        exitTransition = {
            fadeOut(tween(320, easing = FastOutSlowInEasing)) +
                slideOutHorizontally(tween(440, easing = FastOutSlowInEasing)) { -it / 14 } +
                scaleOut(tween(440, easing = FastOutSlowInEasing), targetScale = 0.985f)
        },
        popEnterTransition = {
            fadeIn(tween(420, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(540, easing = FastOutSlowInEasing)) { -it / 10 } +
                scaleIn(tween(540, easing = FastOutSlowInEasing), initialScale = 0.985f)
        },
        popExitTransition = {
            fadeOut(tween(320, easing = FastOutSlowInEasing)) +
                slideOutHorizontally(tween(440, easing = FastOutSlowInEasing)) { it / 14 } +
                scaleOut(tween(440, easing = FastOutSlowInEasing), targetScale = 0.985f)
        },
    ) {

        composable(Routes.CALENDAR) {
            CalendarScreen(
                viewModel = calendarVm,
                onOpenDay = { navController.navigate(Routes.day(it)) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenCycle = { navController.navigate(Routes.CYCLE) },
                onOpenImport = { navController.navigate(Routes.reimport(0L)) },
                onOpenYear = { navController.navigate(Routes.YEAR) },
                onOpenSearch = { navController.navigate(Routes.SEARCH) },
                onOpenSpecialDates = { navController.navigate(Routes.SPECIAL_DATES) },
                onOpenDateCalc = { navController.navigate(Routes.DATE_CALC) },
            )
        }

        composable(Routes.LIST) {
            ShiftListScreen(
                viewModel = calendarVm,
                onBack = { navController.popBackStack() },
                onOpenDay = { navController.navigate(Routes.day(it)) },
            )
        }

        composable(
            route = Routes.IMPORT_REIMPORT,
            arguments = listOf(navArgument("recordId") { type = NavType.LongType; defaultValue = 0L }),
        ) { entry ->
            val vm: ImportViewModel = viewModel(
                factory = ImportViewModel.Factory(
                    container.shiftRepository,
                    container.importRecordDao,
                    container.settingsStore,
                    container.dateProvider,
                    container.widgetUpdater,
                    container.statusRepository,
                    container.deepSeekClient,
                )
            )
            // 从导入历史「再次导入」：载入原文，回到解析步骤，需重新预览确认
            val recordId = entry.arguments?.getLong("recordId") ?: 0L
            LaunchedEffect(recordId) {
                if (recordId > 0L) {
                    container.importRecordDao.getById(recordId)?.let { vm.loadFromRecord(it) }
                }
            }
            ImportScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onDone = { imported ->
                    // 导入完成后跳到目标月，月历与列表随之刷新
                    calendarVm.goToMonth(imported)
                    navController.popBackStack(Routes.CALENDAR, false)
                },
            )
        }

        composable(
            route = Routes.DAY,
            arguments = listOf(navArgument("date") { type = NavType.StringType }),
            enterTransition = {
                val direction = if (dayTransitionForward(initialState, targetState)) 1 else -1
                fadeIn(tween(520, easing = FastOutSlowInEasing)) +
                    slideInHorizontally(
                        animationSpec = tween(620, easing = FastOutSlowInEasing),
                    ) { fullWidth -> fullWidth * direction / 3 } +
                    scaleIn(tween(620, easing = FastOutSlowInEasing), initialScale = 0.985f)
            },
            exitTransition = {
                val direction = if (dayTransitionForward(initialState, targetState)) 1 else -1
                fadeOut(tween(460, easing = FastOutSlowInEasing)) +
                    slideOutHorizontally(
                        animationSpec = tween(580, easing = FastOutSlowInEasing),
                    ) { fullWidth -> -fullWidth * direction / 3 } +
                    scaleOut(tween(580, easing = FastOutSlowInEasing), targetScale = 0.985f)
            },
            popEnterTransition = {
                val direction = if (dayTransitionForward(initialState, targetState)) 1 else -1
                fadeIn(tween(520, easing = FastOutSlowInEasing)) +
                    slideInHorizontally(
                        animationSpec = tween(620, easing = FastOutSlowInEasing),
                    ) { fullWidth -> fullWidth * direction / 3 } +
                    scaleIn(tween(620, easing = FastOutSlowInEasing), initialScale = 0.985f)
            },
            popExitTransition = {
                val direction = if (dayTransitionForward(initialState, targetState)) 1 else -1
                fadeOut(tween(460, easing = FastOutSlowInEasing)) +
                    slideOutHorizontally(
                        animationSpec = tween(580, easing = FastOutSlowInEasing),
                    ) { fullWidth -> -fullWidth * direction / 3 } +
                    scaleOut(tween(580, easing = FastOutSlowInEasing), targetScale = 0.985f)
            },
        ) { entry ->
            val date = runCatching { LocalDate.parse(entry.arguments?.getString("date")) }
                .getOrDefault(LocalDate.now())
            DayDetailScreen(
                date = date,
                viewModel = calendarVm,
                statusViewModel = statusVm,
                onBack = { navController.popBackStack() },
                onNavigateDay = { newDate ->
                    navController.navigate(Routes.day(newDate)) {
                        popUpTo(Routes.CALENDAR)
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(Routes.HISTORY) {
            val vm: HistoryViewModel = viewModel(
                factory = HistoryViewModel.Factory(container.importRecordDao)
            )
            ImportHistoryScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onReimport = { record ->
                    // 再次导入需重新进入解析预览并确认，不直接覆盖
                    navController.navigate(Routes.reimport(record.id))
                },
            )
        }

        composable(Routes.SETTINGS) {
            val vm: SettingsViewModel = viewModel(
                factory = SettingsViewModel.Factory(
                    container.settingsStore,
                    container.backupManager,
                    container.widgetUpdater,
                    container.holidayRepository,
                    container.icsManager,
                )
            )
            SettingsScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenHistory = { navController.navigate(Routes.HISTORY) },
                onOpenStatuses = { navController.navigate(Routes.STATUSES) },
                onOpenList = { navController.navigate(Routes.LIST) },
                onOpenImport = { navController.navigate(Routes.reimport(0L)) },
                onOpenCycle = { navController.navigate(Routes.CYCLE) },
                onCopyPrevious = {
                    navController.popBackStack(Routes.CALENDAR, false)
                    calendarVm.requestCopyPrevious()
                },
            )
        }

        composable(Routes.STATUSES) {
            StatusManagerScreen(
                viewModel = statusVm,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.CYCLE) {
            CycleTemplateScreen(
                viewModel = calendarVm,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.YEAR) {
            val vm: YearViewModel = viewModel(
                factory = YearViewModel.Factory(
                    container.shiftRepository,
                    container.statusRepository,
                )
            )
            YearViewScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenMonth = { ym ->
                    calendarVm.goToMonth(ym)
                    navController.popBackStack(Routes.CALENDAR, false)
                },
            )
        }

        composable(Routes.SEARCH) {
            val vm: SearchViewModel = viewModel(
                factory = SearchViewModel.Factory(
                    container.shiftRepository,
                    container.statusRepository,
                    container.dayNoteRepository,
                )
            )
            SearchScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenDay = { date -> navController.navigate(Routes.day(date)) },
            )
        }

        composable(Routes.SPECIAL_DATES) {
            SpecialDatesScreen(
                viewModel = calendarVm,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.DATE_CALC) {
            DateCalcScreen(onBack = { navController.popBackStack() })
        }
    }
}
