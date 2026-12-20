package com.jianzhang.app
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.TextButton
import kotlinx.coroutines.launch

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.jianzhang.core.designsystem.*
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.jianzhang.core.data.BootstrapState
import com.jianzhang.core.model.AppTypeface
import com.jianzhang.core.designsystem.AtlasAvatar
import com.jianzhang.core.designsystem.AtlasBottomBar
import com.jianzhang.core.designsystem.AtlasLazyScreen
import com.jianzhang.core.designsystem.AtlasPrimaryAction
import com.jianzhang.core.designsystem.AtlasShare
import com.jianzhang.core.designsystem.AtlasTokens
import com.jianzhang.core.designsystem.Jz
import com.jianzhang.core.designsystem.JzTheme
import com.jianzhang.core.designsystem.JzMotion
import com.jianzhang.core.designsystem.LocalAtlasTranslucent
import com.jianzhang.core.designsystem.LocalJzMotionEnabled
import com.jianzhang.core.designsystem.PageHeader
import com.jianzhang.core.navigation.AboutRoute
import com.jianzhang.core.navigation.StudioRoute
import androidx.navigation.toRoute
import com.jianzhang.core.navigation.AccountsRoute
import com.jianzhang.core.navigation.AnalysisRoute
import com.jianzhang.core.navigation.BudgetRoute
import com.jianzhang.core.navigation.LedgerRoute
import com.jianzhang.core.navigation.LockRoute
import com.jianzhang.core.navigation.MineRoute
import com.jianzhang.core.navigation.OverviewRoute
import com.jianzhang.core.navigation.RecordRoute
import com.jianzhang.core.navigation.RecurringRoute
import com.jianzhang.core.navigation.ReminderRoute
import com.jianzhang.core.navigation.SettingsRoute
import com.jianzhang.core.navigation.StatsRoute
import com.jianzhang.core.navigation.TagsRoute
import com.jianzhang.feature.accounts.AccountsScreen
import com.jianzhang.feature.analysis.AnalysisScreen
import com.jianzhang.feature.ledger.LedgerScreen
import com.jianzhang.feature.lock.LockScreen
import com.jianzhang.feature.overview.OverviewScreen
import com.jianzhang.feature.planning.BudgetScreen
import com.jianzhang.feature.planning.RecurringScreen
import com.jianzhang.feature.planning.ReminderScreen
import com.jianzhang.feature.planning.TagsScreen
import com.jianzhang.feature.record.RecordScreen
import com.jianzhang.feature.settings.AboutScreen
import com.jianzhang.feature.settings.SettingsScreen
import com.jianzhang.feature.stats.StatsScreen

@Composable
fun JianZhangRoot(
    appViewModel: AppViewModel = hiltViewModel(),
) {
    val settings by appViewModel.settings.collectAsStateWithLifecycle()
    val widgetContext=LocalContext.current.applicationContext
    LaunchedEffect(settings?.showWidgetFigures,settings?.lockEnabled) {
        if(settings!=null) LedgerWidgets.refresh(widgetContext)
    }
    val importedTypeface by appViewModel.localTypeface.collectAsStateWithLifecycle()
    val bootstrapState by appViewModel.bootstrapState.collectAsStateWithLifecycle()
    val lockUnlocked by appViewModel.lockUnlocked.collectAsStateWithLifecycle()
    val onboardingAccounts by appViewModel.onboardingAccounts.collectAsStateWithLifecycle()
    val onboardingBusy by appViewModel.onboardingBusy.collectAsStateWithLifecycle()
    val onboardingError by appViewModel.onboardingError.collectAsStateWithLifecycle()
    val systemDark = isSystemInDarkTheme()
    val appSettings = settings
    val context = LocalContext.current
    LaunchedEffect(appSettings?.lockEnabled, lockUnlocked) {
        val activity = context.findActivity() ?: return@LaunchedEffect
        if (appSettings?.lockEnabled == true) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
    val motionEnabled = rememberMotionEnabled(context) && appSettings?.effects != 0
    val themeMode = appSettings?.themeMode ?: "light"
    val dark = when (themeMode) {
        "dark" -> true
        "light", "paper" -> false
        else -> systemDark
    }
    SideEffect {
        val window = context.findActivity()?.window
        if (window != null) {
            WindowCompat.getInsetsController(window, window.decorView).apply {
                if (bootstrapState !is BootstrapState.Ready ||
                    appSettings?.onboardingCompleted != true ||
                    (appSettings.lockEnabled && !lockUnlocked)
                ) isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
            if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        }
    }
    val fontScale = appSettings?.fontScale ?: 1f
    val density = LocalDensity.current
    val scaled = remember(density, fontScale) {
        Density(density.density, density.fontScale * fontScale.coerceIn(0.85f, 1.3f))
    }
    CompositionLocalProvider(LocalDensity provides scaled, LocalJzMotionEnabled provides motionEnabled,
        com.jianzhang.core.designsystem.LocalTiltEnabled provides (motionEnabled && appSettings?.effects == 2)) {
        JzTheme(
            darkTheme = dark,
            paper = themeMode == "paper",
            typeface = importedTypeface.takeIf { appSettings?.typeface == AppTypeface.LOCAL },
        ) {
            when (val state = bootstrapState) {
                BootstrapState.Loading -> StartupScreen()
                is BootstrapState.Failed -> StartupError(state.message, appViewModel::retry)
                is BootstrapState.Ready -> {
                    when {
                        appSettings == null -> StartupScreen()
                        appSettings.lockEnabled && !lockUnlocked -> LockScreen(gateOnly = true)
                        !appSettings.onboardingCompleted -> OnboardingScreen(
                            accounts = onboardingAccounts,
                            busy = onboardingBusy,
                            error = onboardingError,
                            onComplete = appViewModel::completeOnboarding,
                        )
                        else -> {
                            val current by appViewModel.books.current.collectAsStateWithLifecycle()
                            val book=current
                            val switchScope=rememberCoroutineScope()
                            key(book?.first?.toString() ?: "main-ledger") {
                                Column(Modifier.fillMaxSize()) {
                                    if(book!=null) Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal=14.dp),
                                        verticalAlignment=Alignment.CenterVertically) {
                                        Text("独立账本 · "+book.second,Modifier.weight(1f),maxLines=1,color=Jz.colors.ink)
                                        TextButton(onClick={switchScope.launch {appViewModel.books.select(null)}}) {Text("返回总账")}
                                    }
                                    Box(Modifier.weight(1f)) {
                                        JianZhangNav(appSettings.simpleMode,!appSettings.reduceTransparency)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JianZhangNav(simpleMode: Boolean, translucent: Boolean) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val motion = LocalJzMotionEnabled.current
    val offset = with(LocalDensity.current) { 12.dp.roundToPx() }
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    val mainRoute = when {
        destination?.hasRoute<OverviewRoute>() == true -> "overview"
        destination?.hasRoute<LedgerRoute>() == true -> "ledger"
        destination?.hasRoute<StatsRoute>() == true -> "stats"
        destination?.hasRoute<AccountsRoute>() == true -> "wallet"
        else -> null
    }
    var ledgerSearchPending by rememberSaveable { mutableStateOf(false) }
    val dark = Jz.colors.isDark
    SideEffect {
        context.findActivity()?.window?.let { window ->
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    val request by NavigationRequests.target.collectAsStateWithLifecycle()
    LaunchedEffect(request) {
        val target = request ?: return@LaunchedEffect
        val route: Any = when (target) {
            "studio" -> StudioRoute()
            "smart" -> StudioRoute("录入")
            "subscriptions" -> StudioRoute("订阅")
            "wallet" -> AccountsRoute
            "report" -> StudioRoute("报告")
            "budget" -> BudgetRoute
            "recurring" -> RecurringRoute
            "ledger" -> LedgerRoute
            "stats" -> StatsRoute
            "record" -> RecordRoute()
            "quick_expense" -> RecordRoute(quickExpense = true)
            "settings" -> SettingsRoute
            else -> OverviewRoute
        }
        val alreadyRecording = nav.currentBackStackEntry?.arguments?.getBoolean("quickExpense") == true
        if (target != "quick_expense" || !alreadyRecording) {
            nav.navigate(route) { launchSingleTop = target != "quick_expense" }
        }
        NavigationRequests.consume()
    }
    fun goMain(route: String) {
        if (route == mainRoute) return
        val target: Any = when (route) {
            "overview" -> OverviewRoute
            "ledger" -> LedgerRoute
            "stats" -> StatsRoute
            else -> AccountsRoute
        }
        nav.navigate(target) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    fun openQuickExpense() {
        if (nav.currentBackStackEntry?.destination?.hasRoute<RecordRoute>() == true) return
        nav.navigate(RecordRoute(quickExpense = true)) { launchSingleTop = true }
    }
    fun shareAppLink() {
        // The share control never reads or attaches any ledger content.
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "https://github.com/HELI-Cloud/JianZhang-Android-v2/releases/latest")
        }
        context.startActivity(Intent.createChooser(intent, "分享简账"))
    }
    CompositionLocalProvider(LocalAtlasTranslucent provides (translucent && !simpleMode)) {
      Box(Modifier.fillMaxSize().background(Jz.colors.bg)) {
        NavHost(
            navController = nav,
            startDestination = OverviewRoute,
            modifier = Modifier.fillMaxSize(),
            enterTransition = {
                if (!motion) EnterTransition.None
                else if (targetState.destination.hasRoute<RecordRoute>()) {
                    fadeIn(tween(170, delayMillis = 50, easing = JzMotion.settle)) +
                        slideInVertically(tween(JzMotion.recordEnter, easing = JzMotion.settle)) { offset }
                } else fadeIn(tween(JzMotion.tab - 50, delayMillis = 50, easing = JzMotion.settle))
            },
            exitTransition = {
                if (motion) fadeOut(tween(85)) else ExitTransition.None
            },
            popEnterTransition = {
                if (motion) fadeIn(tween(JzMotion.recordExit - 45, delayMillis = 45, easing = JzMotion.settle))
                else EnterTransition.None
            },
            popExitTransition = {
                if (motion) fadeOut(tween(JzMotion.recordExit)) else ExitTransition.None
            },
        ) {
            composable<OverviewRoute> {
                if (simpleMode) {
                    SimpleHome(
                        onChat={nav.navigate(AnalysisRoute)},
                        onRecord = ::openQuickExpense,
                        onLedger = { goMain("ledger") },
                        onAccounts = { nav.navigate(AccountsRoute) },
                        onEdit = { id -> nav.navigate(RecordRoute(id = id)) },
                        onAllFeatures = { nav.navigate(MineRoute) { launchSingleTop = true } },
                        onSettings = { nav.navigate(SettingsRoute) },
                    )
                } else OverviewScreen(
                    onChat={nav.navigate(AnalysisRoute)},
                    onStudio = { nav.navigate(StudioRoute(it)) },
                    onRepeat = { nav.navigate(RecordRoute(repeatId = it)) },
                    onRecordDay = { nav.navigate(RecordRoute(dayIso = it.toString())) },
                    onOpenRecord = ::openQuickExpense,
                    onSearchLedger = { ledgerSearchPending = true; goMain("ledger") },
                    onOpenLedger = { goMain("ledger") },
                    onOpenAccounts = { nav.navigate(AccountsRoute) },
                    onOpenBudget = { nav.navigate(BudgetRoute) },
                    onEdit = { id -> nav.navigate(RecordRoute(id = id)) },
                    onOpenMine = { nav.navigate(MineRoute) { launchSingleTop = true } },
                    onShare = ::shareAppLink,
                )
            }
            composable<LedgerRoute> {
                LedgerScreen(
                    onEdit = { id -> nav.navigate(RecordRoute(id = id)) },
                    onOpenMine = { nav.navigate(MineRoute) { launchSingleTop = true } },
                    onShare = ::shareAppLink,
                    onRecord = ::openQuickExpense,
                    translucent = translucent && !simpleMode,
                    searchRequested = ledgerSearchPending,
                    onSearchHandled = { ledgerSearchPending = false },
                )
            }
            composable<StudioRoute> { screen ->
                FinanceStudio(screen.toRoute<StudioRoute>().section, { nav.popBackStack() }, { nav.navigate(it) })
            }
            composable<StatsRoute> {
                StatsScreen(onReport = { nav.navigate(StudioRoute("报告")) }, onOpenMine = { nav.navigate(MineRoute) { launchSingleTop = true } }, onShare = ::shareAppLink, onRecord = ::openQuickExpense,
                    translucent = translucent && !simpleMode)
            }
            composable<MineRoute> {
                MineHome({ nav.popBackStack() }, translucent && !simpleMode, ::openQuickExpense, ::shareAppLink, nav::navigate)
            }
            composable<RecordRoute> { recordEntry ->
                RecordScreen(
                    onSmart = { nav.navigate(StudioRoute("录入")) },
                    onTransfer = { nav.navigate("new-transfer") { launchSingleTop = true } },
                    modifier = Modifier.statusBarsPadding(),
                    onClose = { nav.popBackStack() },
                    onSaved = {
                        if (nav.currentBackStackEntry != recordEntry) return@RecordScreen
                        val edited = recordEntry.arguments?.getLong("id", 0L)?.let { it > 0L } == true
                        val fromHome = nav.previousBackStackEntry?.destination?.hasRoute<OverviewRoute>() == true
                        nav.popBackStack()
                        scope.launch {
                            snackbars.currentSnackbarData?.dismiss()
                            val result = snackbars.showSnackbar(
                                message = if (edited) "修改已保存" else "已记入账本",
                                actionLabel = if (!edited && fromHome) "查看流水" else null,
                                duration = SnackbarDuration.Short,
                            )
                            if (result == SnackbarResult.ActionPerformed &&
                                nav.currentBackStackEntry?.destination?.hasRoute<OverviewRoute>() == true) {
                                goMain("ledger")
                            }
                        }
                    },
                    simpleMode = simpleMode,
                )
            }
            composable<BudgetRoute> { BudgetScreen(onBack = { nav.popBackStack() }) }
            composable<RecurringRoute> { RecurringScreen(onBack = { nav.popBackStack() }) }
            composable<ReminderRoute> {
                ReminderScreen(
                    onBack = { nav.popBackStack() },
                    onOpenRecord = { nav.navigate(RecordRoute()) },
                    onOpenSettings = { nav.navigate(SettingsRoute) },
                    onOpenBudget = { nav.navigate(BudgetRoute) },
                    onOpenLedger = { goMain("ledger") },
                    onOpenRecurring = { nav.navigate(RecurringRoute) },
                )
            }
            composable<TagsRoute> { TagsScreen(onBack = { nav.popBackStack() }) }
            composable("new-transfer") { AccountsScreen(onBack = { nav.popBackStack() }, startTransfer=true) }
            composable<AccountsRoute> { AccountsScreen(onBack = { nav.popBackStack() },
                record = { nav.navigate(RecordRoute()) }, subscriptions = { nav.navigate(StudioRoute("订阅")) }) }
            composable<AnalysisRoute> {
                AnalysisScreen(onBack={nav.popBackStack()},onOpenSettings={nav.navigate("ai-settings")})
            }
            composable("ai-settings") { SettingsScreen(onBack={nav.popBackStack()},aiOnly=true) }
            composable<SettingsRoute> {
                SettingsScreen(
                    onBack = { nav.popBackStack() },
                    onOpenLock = { nav.navigate(LockRoute) },
                    onOpenAbout = { nav.navigate(AboutRoute) },
                    onPinQuickWidget = {
                        val manager = AppWidgetManager.getInstance(context)
                        manager.isRequestPinAppWidgetSupported && runCatching {
                            manager.requestPinAppWidget(ComponentName(context, QuickExpenseWidget::class.java), null, null)
                        }.getOrDefault(false)
                    },
                )
            }
            composable<AboutRoute> { AboutScreen(onBack = { nav.popBackStack() }) }
            composable<LockRoute> { LockScreen(onBack = { nav.popBackStack() }) }
        }
        val showBottomBar = mainRoute != null && !(simpleMode && mainRoute == "overview")
        if (showBottomBar) {
            AtlasBottomBar(
                selectedRoute = mainRoute,
                onTab = ::goMain,
                onRecord = { nav.navigate(RecordRoute()) { launchSingleTop = true } },
                translucent = translucent && !simpleMode,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        SnackbarHost(
            hostState = snackbars,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                .padding(bottom = if (showBottomBar) 86.dp else 10.dp),
        )
      }
    }
}


@Composable
private fun rememberMotionEnabled(context: Context): Boolean {
    val resolver = context.contentResolver
    fun read(): Boolean = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    val enabled = remember(resolver) { mutableStateOf(read()) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { enabled.value = read() }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        enabled.value = read()
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return enabled.value
}

private data class MineEntry(
    val title: String,
    val caption: String,
    val icon: ImageVector,
    val route: Any,
)

@Composable
private fun MineHome(
    onBack: () -> Unit,
    translucent: Boolean,
    onRecord: () -> Unit,
    onShare: () -> Unit,
    onNavigate: (Any) -> Unit,
) {
    val vm:StudioModel=androidx.hilt.navigation.compose.hiltViewModel()
    val accounts by vm.repo.activeAccounts.collectAsStateWithLifecycle(emptyList())
    val rules by vm.repo.recurring.collectAsStateWithLifecycle(emptyList())
    val count by remember(vm){vm.repo.observeFilteredCount("0001-01-01","9999-12-31")}.collectAsStateWithLifecycle(0)
    val book by vm.books.current.collectAsStateWithLifecycle()
    val entries = listOf(
        MineEntry("账户与转账", "余额、信用卡、账户归档", Icons.Outlined.AccountBalanceWallet, AccountsRoute),
        MineEntry("预算", "总额与分类额度", Icons.Outlined.Analytics, BudgetRoute),
        MineEntry("周期记账", "按日、周、月自动入账", Icons.Outlined.CalendarMonth, RecurringRoute),
        MineEntry("提醒", "每天固定时间提醒", Icons.Outlined.Notifications, ReminderRoute),
        MineEntry("标签", "给流水加上自己的维度", Icons.AutoMirrored.Outlined.Label, TagsRoute),
        MineEntry("小简分析", "直接提问或附带账本汇总", Icons.Outlined.AutoAwesome, AnalysisRoute),
        MineEntry("应用锁", "本地密码保护", Icons.Outlined.Lock, LockRoute),
        MineEntry("关于简账", "版本、许可与隐私", Icons.Outlined.Info, AboutRoute),
        MineEntry("财务中心", "项目账本、储蓄、智能录入、报告", Icons.Outlined.Analytics, StudioRoute()),
        MineEntry("设置", "主题、字号、安全与备份", Icons.Outlined.Settings, SettingsRoute),
    )
    val tones = listOf(CategoryTone.Green, CategoryTone.Orange, CategoryTone.Violet, CategoryTone.Rose,
        CategoryTone.Teal, CategoryTone.Violet, CategoryTone.Blue, CategoryTone.Slate, CategoryTone.Green, CategoryTone.Blue)
    AtlasLazyScreen(translucent = translucent) {
        item {
            Column(Modifier.padding(horizontal=Jz.space.page)) {
                com.jianzhang.core.designsystem.GlassBack(onBack)
                PageHeader("我的",trailing={
                    IconButton(onClick={onNavigate(SettingsRoute)}) { GlassSymbol(Icons.Filled.Settings) }
                })
                com.jianzhang.core.designsystem.StudioSummary(book?.second ?: "本地总账","$count 笔流水",
                    "${accounts.size} 个账户  ·  ${rules.count {it.enabled}} 项周期规则")
                Spacer(Modifier.height(12.dp))
                val routes=listOf("项目","计划","订阅","录入","报告","结算")
                com.jianzhang.core.designsystem.StudioOptions(listOf("账本管理","储蓄计划","订阅管理","智能录入","收支报告","退款报销"),-1) {
                    onNavigate(StudioRoute(routes[it]))
                }
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    TextButton(onClick=onRecord){Text("快速记账")}
                    Spacer(Modifier.weight(1f))
                    AtlasShare(onShare)
                }
                listOf(listOf(0,1,2,3,4),listOf(8,5,6,9,7)).forEach { group ->
                    GlassGroup(Modifier.padding(top=16.dp)) {
                        group.forEach { index ->
                            val entry = entries[index]
                            if(index!=group.first()) JzDivider(Modifier.padding(start=60.dp))
                            Row(Modifier.fillMaxWidth().clickable { onNavigate(entry.route) }.padding(horizontal=13.dp,vertical=8.dp),
                                verticalAlignment=Alignment.CenterVertically) {
                                GlassSymbol(entry.icon,tones[index].ink(Jz.colors.isDark),36.dp)
                                Text(entry.title,Modifier.weight(1f).padding(start=12.dp),style=MaterialTheme.typography.bodyLarge,color=Jz.colors.ink)
                                Icon(Icons.Outlined.ChevronRight,null,tint=Jz.colors.ink3)
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun StartupScreen() {
    Box(Modifier.fillMaxSize().mist(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LedgerBadge()
            Spacer(Modifier.height(14.dp))
            Text("简账", style = MaterialTheme.typography.headlineLarge, color = Jz.colors.ink)
            Spacer(Modifier.height(12.dp))
            Text("正在打开本地账本", style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink2)
            Spacer(Modifier.height(24.dp))
            CircularProgressIndicator(color = Jz.colors.accent, strokeWidth = 2.dp)
        }
    }
}

@Composable
private fun StartupError(message: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Jz.colors.bg).padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("账本未能打开", style = MaterialTheme.typography.headlineMedium, color = Jz.colors.ink)
            Spacer(Modifier.height(10.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = Jz.colors.ink2)
            Spacer(Modifier.height(20.dp))
            Button(onClick = onRetry) { Text("重试") }
        }
    }
}



private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

