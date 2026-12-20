package com.jianzhang.app
import com.jianzhang.core.data.*
import com.jianzhang.core.database.AppDatabase
import com.jianzhang.feature.planning.*
import com.jianzhang.feature.record.*
import com.jianzhang.feature.settings.*
import com.jianzhang.feature.stats.*
import com.jianzhang.feature.analysis.*
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import java.time.Duration

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jianzhang.core.designsystem.*
import com.jianzhang.core.model.*
import com.jianzhang.feature.accounts.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import com.jianzhang.feature.overview.*
import com.jianzhang.feature.ledger.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.*
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

// Render production components with synthetic values only, not the application or a live database.
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],application=android.app.Application::class,qualifiers="zh-rCN-w390dp-h844dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class R2RenderTest {
    @Test fun renderThreeThemes() {
        val now=LocalDate.now()
        val m=YearMonth.from(now)
        val expense=listOf(1500L,1250L,500L).mapIndexed { i,n ->
            TxnWithCategory(Txn(i+1L,TxnType.EXPENSE,n,null,1,date=now),
                listOf("午餐","咖啡","交通")[i],listOf("utensils","coffee","car")[i],"现金")
        }
        val accounts=listOf(AccountKind.BANK,AccountKind.ALIPAY,AccountKind.WECHAT,AccountKind.OTHER).mapIndexed { i,k ->
            AccountBalance(Account(i+1L,listOf("招商银行","支付宝","微信支付","校园卡")[i],k),
                listOf(800000L,328050L,128000L,30000L)[i])
        }
        val state=OverviewUiState(m,accounts,MonthSummary(m,400000,271350),totalBudgetCents=400000,
            monthlyCount=37,recent=expense,loading=false)
        val root=File("build/r2-components").apply {mkdirs()}
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,AppDatabase::class.java).allowMainThreadQueries().build()
        val repo=InMemoryLedger.create(db)
        val secret=SecretStore()
        val prefs=SettingsStore(context,secret)
        val books=SeparateBooks(DatabaseBootstrap(context,DatabaseKeyManager(context,secret),prefs))
        runBlocking {
            repo.seedIfEmpty()
            val cat=repo.categories.first().first {it.type==TxnType.EXPENSE}.id
            val acct=repo.activeAccounts.first().first().id
            repo.saveBudget(m,null,400000)
            repo.saveTag(null,"日常","#427BCC")
            repo.saveTag(null,"账本·旅行","#267965")
            repo.saveTransaction(null,NewTransaction(TxnType.INCOME,400000,null,acct,"工资"))
            repeat(10) { i ->
                repo.saveTransaction(null,NewTransaction(TxnType.EXPENSE,(i+2L)*1050,cat,acct,"餐饮",date=now.minusDays(i.toLong())))
            }
            repo.putOption("goal:1","旅行|600000|245000")
            repo.saveRecurring(null,NewRecurring(TxnType.EXPENSE,5400,cat,acct,"手机话费",RecurrenceFrequency.MONTHLY,1,null,now.plusDays(3).dayOfMonth,null,now.plusDays(3),null,false))
        }
        val plan=PlanningViewModel(repo,prefs)
        val stats=StatsViewModel(repo)
        val analysis=AnalysisViewModel(AiAnalyzer(repo,prefs),repo,prefs)
        val sampleChat=AnalysisViewModel(AiAnalyzer(repo,prefs),repo,prefs)
        sampleChat.state.value=AnalysisUiState(history=listOf("怎样开始存旅行基金？" to "在「资金规划」里创建旅行目标，再选择转出和存入账户。","每月可以自动转吗？" to "可以。设置金额与执行日，账本会生成一笔内部转账，不会操作你的银行账户。"))
        val studio=StudioModel(repo,books)
        val settings=SettingsViewModel(context,repo,prefs,LocalTypefaceStore(context))
        try {
        for(theme in 0..2) for(screen in 0..23) {
            val controller=Robolectric.buildActivity(ComponentActivity::class.java)
            controller.get().setTheme(R.style.Theme_JianZhang)
            val background=android.util.TypedValue()
            check(controller.get().theme.resolveAttribute(android.R.attr.windowBackground,background,true))
            check(background.resourceId == R.color.jz_window_background)
            controller.setup()
            val activity=controller.get()
            var rendered=false
            val record=if(screen==3 || screen==4) RecordViewModel(repo,prefs,SavedStateHandle(mapOf("quickExpense" to (screen==4)))) else null
            activity.setContent {
                JzTheme(darkTheme=theme==2,paper=theme==1) {
                    CompositionLocalProvider(LocalJzMotionEnabled provides false) {
                        Box(Modifier.fillMaxSize().background(Jz.colors.bg)) {
                        if(screen>2) {
                            when(screen) {
                                3,4 -> RecordScreen({},{},{},{},viewModel=requireNotNull(record))
                                5 -> StatsScreen({},{},{},{},true,stats)
                                6 -> BudgetScreen(viewModel=plan)
                                7 -> RecurringScreen(viewModel=plan)
                                8 -> TagsScreen(viewModel=plan)
                                9 -> ReminderScreen(viewModel=plan)
                                10 -> SettingsScreen(viewModel=settings)
                                11 -> AnalysisScreen(viewModel=analysis)
                                23 -> AboutScreen()
                                18 -> SettingsScreen(viewModel=settings,aiOnly=true)
                                19 -> AnalysisScreen(viewModel=sampleChat)
                                20 -> FinanceStudio("外币",{},{},studio)
                                21 -> FinanceStudio("项目",{},{},studio)
                                22 -> Column(Modifier.fillMaxSize().mist().padding(20.dp)) {
                                    PageHeader("分类图标")
                                    categoryGlyphs.chunked(5).forEach { row ->
                                        Row(Modifier.fillMaxWidth().padding(vertical=4.dp)) {
                                            row.forEach { glyph ->
                                                Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {
                                                    CategoryMark(glyph.key)
                                                    androidx.compose.material3.Text(glyph.label)
                                                }
                                            }
                                            if(row.size<5) Spacer(Modifier.weight((5-row.size).toFloat()))
                                        }
                                    }
                                }
                                12 -> OnboardingScreen(accounts.map {it.account},false,null){_,_,_->}
                                else -> FinanceStudio(listOf("计划","订阅","录入","报告","结算")[screen-13],{},{},studio)
                            }
                        } else {
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            when(screen) {
                                0 -> DailyStage(now to expense,state,{},{},{},{},{},{},{},{},emptyMap(),emptyList(),{},{},{},1,{})
                                1 -> {
                                    Column(Modifier.padding(horizontal=Jz.space.page)) {
                                        LedgerHeading(false,false,{},{})
                                        LedgerCalendar(LedgerUiState(month=m,expense=271350,income=400000,
                                            dailyExpense=(1..now.dayOfMonth).filter {it%4!=0}.associate { m.atDay(it).toString() to it*123L }),
                                            0,{},{},{},{})
                                    }
                                    LedgerDayLabel(now,3250,false)
                                    expense.forEach { LedgerRow(0,it,RoundedCornerShape(12.dp),false,{},{}) }
                                }
                                else -> Column(Modifier.padding(horizontal=Jz.space.page)) {
                                    val rule=RecurringRule(1,TxnType.EXPENSE,5400,accountId=1,note="手机话费",
                                        frequency=RecurrenceFrequency.MONTHLY,startDate=now,nextDate=now.plusDays(6))
                                    WalletSurface(AccountsUiState(accounts,NetWorth(1286050,0,1286050),loading=false),
                                        mapOf("card:1" to "0|3321|波纹|0"),false,
                                        listOf(com.jianzhang.core.data.Upcoming(rule.nextDate,rule)),now,
                                        {_,_->},{},{},{},{},{},{},false,{})
                                }
                            }
                        }
                        AtlasBottomBar(listOf("overview","ledger","wallet")[screen],{},{},true,Modifier.align(Alignment.BottomCenter))
                        }
                        }
                        SideEffect { rendered=true }
                    }
                }
            }
            val view=activity.findViewById<View>(android.R.id.content)
            fun exact(n:Int)=View.MeasureSpec.makeMeasureSpec(n,View.MeasureSpec.EXACTLY)
            view.measure(exact(1170),exact(2532))
            view.layout(0,0,1170,2532)
            if(screen>2) repeat(if(screen==6 || screen==5) 15 else 7) {
                Thread.sleep(18)
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(55))
                view.measure(exact(1170),exact(2532))
                view.layout(0,0,1170,2532)
            }
            check(rendered)
            if(screen==6) check(plan.state.value.budgets.totalBudgetCents==400000L)
            if(screen==5) check(!stats.state.value.loading)
            val bitmap=Bitmap.createBitmap(1170,2532,Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            File(root,"$theme-$screen.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
            bitmap.recycle()
            controller.pause().stop().destroy()
        }
        } finally {db.close()}
    }

    @Test fun hiddenSelectionCannotSurviveFilterChanges() {
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val model=LedgerViewModel(InMemoryLedger.create(db))
            val changes=listOf<()->Unit>(
                {model.previousMonth()},{model.nextMonth()},{model.selectDay(LocalDate.now())},
                {model.setAccount(2)},{model.setQuery("早餐")},{model.setType(TxnType.EXPENSE)},
                {model.setTag(3)},{model.setTransfersOnly()}
            )
            changes.forEach { change ->
                model.toggle(7L)
                check(model.selected.value.isNotEmpty())
                change()
                check(model.selected.value.isEmpty())
            }
        } finally {db.close()}
    }

    @Test fun renderLauncherIcon() {
        val context=RuntimeEnvironment.getApplication()
        val icon=requireNotNull(context.getDrawable(R.mipmap.ic_jz))
        check(icon is android.graphics.drawable.AdaptiveIconDrawable)
        val bitmap=Bitmap.createBitmap(512,512,Bitmap.Config.ARGB_8888)
        icon.setBounds(0,0,512,512)
        icon.draw(Canvas(bitmap))
        val folder=File("build/r2-components").apply { mkdirs() }
        File(folder,"launcher.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
    }

    @Test fun validateQuoteAndCurrencyPair() {
        val body="""[{"date":"2026-01-09","base":"USD","quote":"CNY","rate":7.105}]"""
        check(parseQuote("USD",body).rate=="7.105")
        check(runCatching {parseQuote("JPY",body)}.isFailure)
        check(runCatching {parseQuote("USD",body.replace("7.105","-1"))}.isFailure)
    }

    @Test fun chatCarriesFollowupsAndResetsWhenSharingChanges() {
        val context=RuntimeEnvironment.getApplication()
        val db=Room.inMemoryDatabaseBuilder(context,AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo=InMemoryLedger.create(db)
            val service=object:AiAnalysisService {
                override suspend fun analyze(focus:AiFocus,range:AiRange,month:YearMonth,customQuestion:String,
                    history:List<Pair<String,String>>,includeLedger:Boolean):String {
                    check(!includeLedger)
                    return "回答 ${history.size}"
                }
            }
            val vm=AnalysisViewModel(service,repo,SettingsStore(context,SecretStore()))
            vm.bindEndpoint("https://first.example")
            repeat(2) { i->
                vm.setPrompt("问题 $i")
                vm.analyze()
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                check(vm.state.value.history.last().second=="回答 $i")
            }
            vm.scope(false)
            check(vm.state.value.history.size==2)
            vm.bindEndpoint("https://second.example")
            check(vm.state.value.history.isEmpty())
            vm.setPrompt("再次提问")
            vm.analyze()
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            check(vm.state.value.history.single().second=="回答 0")
            vm.scope(true)
            check(vm.state.value.history.isEmpty() && vm.state.value.includeLedger)
            vm.clearResult()
            check(!vm.state.value.includeLedger)
        } finally {db.close()}
    }

    @Test fun widgetLayoutsRenderAndMaskAmountsOnRefresh() {
        val context=RuntimeEnvironment.getApplication()
        val host=android.widget.FrameLayout(context)
        val tools=android.widget.RemoteViews(context.packageName,R.layout.studio_widget).apply(context,host)
        tools.measure(View.MeasureSpec.makeMeasureSpec(840,View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(360,View.MeasureSpec.EXACTLY))
        tools.layout(0,0,840,360)
        check(tools is android.widget.GridLayout && tools.childCount==8)
        repeat(8) { check(tools.getChildAt(it).width>0 && tools.getChildAt(it).height>0) }
        val values=List(8) { "测试金额$it" }
        for (i in 0..7) {
            val view=LedgerWidgets.widgetView(context,i,values).apply(context,host)
            val amount=view.findViewById<android.widget.TextView>(R.id.figure_value)
            check(amount.text.toString()==values[i])
            check(view.background!=null)
            LedgerWidgets.widgetView(context,i,null).reapply(context,view)
            check(amount.text.toString()=="••••")
        }
    }

    @Test fun widgetFiguresReadOnlyLedgerData() = runBlocking {
        val db=Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(),AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val repo=InMemoryLedger.create(db)
            repo.seedIfEmpty()
            repo.saveTransaction(null,NewTransaction(TxnType.EXPENSE,1234,null,null))
            val figures=LedgerWidgets.values(repo,LocalDate.now())
            check(figures.size==8 && figures[0]=="¥12.34" && figures[1]==figures[0])
            check(repo.transactionCount()==1)
        } finally {db.close()}
    }
}
