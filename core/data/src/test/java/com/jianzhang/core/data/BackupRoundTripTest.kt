package com.jianzhang.core.data

import androidx.room.Room
import com.google.common.truth.Truth.assertThat
import com.jianzhang.core.database.AppDatabase
import com.jianzhang.core.database.TransactionEntity
import com.jianzhang.core.model.AccountKind
import com.jianzhang.core.model.RecurrenceFrequency
import com.jianzhang.core.model.TxnType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupRoundTripTest {
    private lateinit var sourceDb: AppDatabase
    private lateinit var targetDb: AppDatabase
    private lateinit var source: LedgerRepository
    private lateinit var target: LedgerRepository

    @Before
    fun setUp() = runBlocking {
        sourceDb = newDb()
        targetDb = newDb()
        source = LedgerRepository(sourceDb)
        target = LedgerRepository(targetDb)
        source.seedIfEmpty()
    }

    @Test fun independentLedgerDoesNotLeakBalancesOrBudgets() = runBlocking {
        target.seedIfEmpty()
        val m = YearMonth.of(2026,12)
        val account = source.saveAccount(null,NewAccount("出行",AccountKind.CASH,5000))
        source.saveBudget(m,null,4200)
        source.saveTransaction(null, NewTransaction(TxnType.EXPENSE,350,null,account,date=m.atDay(2)))
        val here = source.bookPage("出行",m)
        val other = target.bookPage("日常",m)
        assertThat(here.accounts.single { it.account.id==account }.balanceCents).isEqualTo(4650L)
        assertThat(here.limit).isEqualTo(4200L)
        assertThat(here.summary.expenseCents).isEqualTo(350L)
        assertThat(other.limit).isEqualTo(0L)
        assertThat(other.accounts.none { it.account.name=="出行" }).isTrue()
        assertThat(other.rows).isEmpty()
    }

    @Test fun encryptedCardSettingsAndHistoricalTotalsSurviveRestore() = runBlocking {
        val m=YearMonth.of(2026,12)
        val account=sourceDb.accountDao().firstActiveId()!!
        source.putOption("card:$account","2|1234|拉丝|1")
        source.putOption("masked","on")
        source.saveTransaction(null,NewTransaction(TxnType.EXPENSE,1299,null,account,date=m.atEndOfMonth()))
        source.saveTransaction(null,NewTransaction(TxnType.INCOME,10000,null,account,date=m.plusMonths(1).atDay(1)))
        val backup=source.buildEncryptedBackup("test-only-pass")
        target.importBackup(backup,true,"test-only-pass")
        assertThat(targetDb.metaDao().get("suite:card:$account")).isEqualTo("2|1234|拉丝|1")
        assertThat(targetDb.metaDao().get("suite:masked")).isEqualTo("on")
        val page=target.bookPage("恢复",m)
        assertThat(page.rows.size).isEqualTo(1)
        assertThat(page.summary.netCents).isEqualTo(-1299L)
    }

    @Test fun receiptFollowsMergeAndDeletion() = runBlocking {
        val row=NewTransaction(TxnType.EXPENSE,459,null,null)
        source.saveWithReceipt(null,row,"img1|img2|img3")
        target.seedIfEmpty()
        target.saveTransaction(null,row.copy(amountCents=18))
        target.importBackup(source.buildBackupJson(),false)
        val id=targetDb.transactionDao().all().single{it.amountCents==459L}.id
        assertThat(target.receipt(id)).isEqualTo("img1|img2|img3")
        target.deleteTransactions(listOf(id))
        assertThat(target.receipt(id)).isNull()
    }

    @Test fun failedAttachmentCannotLeavePartialTransaction() = runBlocking {
        val row=NewTransaction(TxnType.EXPENSE,120,null,null)
        assertThat(runCatching {source.saveWithReceipt(null,row,"a|b|c|d")}.isFailure).isTrue()
        assertThat(runCatching {source.saveWithReceipt(null,row,"a".repeat(410001))}.isFailure).isTrue()
        assertThat(source.transactionCount()).isEqualTo(0)
    }

    @Test fun goalLifecycleKeepsTransfersAndStopsRule() = runBlocking {
        val a=source.saveAccount(null,NewAccount("甲",AccountKind.CASH,9000))
        val b=source.saveAccount(null,NewAccount("乙",AccountKind.BANK,0))
        source.putOption("goal:9","短途|3000|0")
        source.configureSaving(9,a,b,700,1)
        assertThat(source.runSavings()).isEqualTo(1)
        source.editGoal(9,"长途",5000)
        assertThat(sourceDb.metaDao().get("suite:goal:9")).isEqualTo("长途|5000|700")
        val transfer=sourceDb.transferDao().all().single()
        assertThat(runCatching {source.deleteAccount(a)}.isFailure).isTrue()
        source.removeGoal(9)
        assertThat(sourceDb.metaDao().get("suite:deposit:${transfer.id}")).isNull()
        assertThat(sourceDb.transferDao().byId(transfer.id)).isNotNull()
        assertThat(sourceDb.metaDao().savingRules()).isEmpty()
    }

    @Test fun archivingDisarmsSavingsAndKeepsOneActiveAccount() = runBlocking {
        val a=source.saveAccount(null,NewAccount("甲",AccountKind.CASH,9000))
        val b=source.saveAccount(null,NewAccount("乙",AccountKind.BANK,0))
        source.putOption("goal:9","短途|3000|0")
        source.configureSaving(9,a,b,700,1)
        source.setAccountArchived(a,true)
        assertThat(runCatching { source.saveTransfer(NewTransfer(a,b,500)) }.isFailure).isTrue()
        assertThat(runCatching { source.saveTransaction(null,NewTransaction(TxnType.EXPENSE,100,null,a)) }.isFailure).isTrue()
        source.setAccountArchived(a,false)
        assertThat(source.runSavings()).isEqualTo(0)
        sourceDb.accountDao().all().filter { it.id!=b }.forEach {source.setAccountArchived(it.id,true)}
        assertThat(runCatching {source.setAccountArchived(b,true)}.isFailure).isTrue()
    }

    @Test fun savingsPostsOnceCapsAtGoalAndSurvivesShortMonths() = runBlocking {
        val a=source.saveAccount(null,NewAccount("日常零钱",AccountKind.CASH,5000))
        val b=source.saveAccount(null,NewAccount("备用金",AccountKind.BANK,0))
        source.putOption("goal:77","旅行|2500|0")
        source.configureSaving(77,a,b,1800,31)
        val feb=LocalDate.of(2026,2,28)
        assertThat(source.runSavings(feb.minusDays(1))).isEqualTo(0)
        assertThat(source.runSavings(feb)).isEqualTo(1)
        assertThat(source.runSavings(feb)).isEqualTo(0)
        assertThat(source.runSavings(LocalDate.of(2026,3,31))).isEqualTo(1)
        assertThat(sourceDb.transferDao().all().sumOf { it.amountCents }).isEqualTo(2500L)
        assertThat(sourceDb.metaDao().get("suite:goal:77")).isEqualTo("旅行|2500|2500")
        assertThat(source.transactionCount()).isEqualTo(0)
        assertThat(source.runSavings(LocalDate.of(2026,4,30))).isEqualTo(0)
        source.deleteTransfer(sourceDb.transferDao().all().single { it.amountCents==700L }.id)
        assertThat(sourceDb.metaDao().get("suite:goal:77")).isEqualTo("旅行|2500|1800")
    }

    @Test fun savingsSkipsInsufficientFundsAndDoesNotRearmOnRestore() = runBlocking {
        val a=source.saveAccount(null,NewAccount("支出账户",AccountKind.CASH,10))
        val b=source.saveAccount(null,NewAccount("存入账户",AccountKind.BANK,0))
        source.putOption("goal:55","旅行|2500|0")
        source.configureSaving(55,a,b,100,1)
        assertThat(source.runSavings()).isEqualTo(0)
        target.importBackup(source.buildBackupJson(),true)
        assertThat(targetDb.metaDao().get("suite:saving:55")).isNull()
        assertThat(targetDb.metaDao().get("suite:goal:55")).isEqualTo("旅行|2500|0")
    }

    @Test fun preSuiteBackupRestoresWithoutInventingSettings() = runBlocking {
        source.saveTransaction(null,NewTransaction(TxnType.EXPENSE,1250,null,null))
        val old=org.json.JSONObject(source.buildBackupJson()).apply {remove("suite")}
        target.importBackup(old.toString(),true)
        assertThat(target.transactionCount()).isEqualTo(1)
        assertThat(targetDb.metaDao().snapshot()).isEmpty()
    }

    @Test fun suiteRestoreAndBookMove() = runBlocking {
        source.putOption("home", "2")
        val a = source.saveTag(null, "账本·甲", "#123456")
        val b = source.saveTag(null, "账本·乙", "#456789")
        val id = source.saveTransaction(null, NewTransaction(TxnType.EXPENSE, 250, null, null, tagIds = listOf(a)))
        source.moveBook(listOf(id), b)
        assertThat(source.tagIds(id)).containsExactly(b)
        target.importBackup(source.buildBackupJson(), true)
        assertThat(targetDb.metaDao().get("suite:home")).isEqualTo("2")
        assertThat(target.tagIds(id)).containsExactly(b)
        Unit
    }

    @Test fun draftBatchRollsBack() = runBlocking {
        val first = NewTransaction(TxnType.EXPENSE, 500, null, null)
        assertThat(runCatching { source.saveDrafts(listOf(first, first.copy(amountCents = 0))) }.isFailure).isTrue()
        assertThat(source.transactionCount()).isEqualTo(0)
    }

    @Test fun returnLimitIsAtomic() = runBlocking {
        val id = source.saveTransaction(null, NewTransaction(TxnType.EXPENSE, 500, null, null))
        val credit = source.receiveReturn(id, 300, true)
        assertThat(runCatching { source.receiveReturn(id, 201, false) }.isFailure).isTrue()
        source.deleteTransactions(listOf(credit))
        source.receiveReturn(id, 500, false)
        assertThat(source.transactionCount()).isEqualTo(2)
    }

    @Test fun mergeRemapsRefundWithoutOverwritingOptions() = runBlocking {
        val id = source.saveTransaction(null, NewTransaction(TxnType.EXPENSE, 350, null, null))
        source.receiveReturn(id, 220, false)
        target.seedIfEmpty()
        target.putOption("home", "3")
        target.saveTransaction(null, NewTransaction(TxnType.INCOME, 125, null, null))
        target.importBackup(source.buildBackupJson(), false)
        val rows = targetDb.transactionDao().all()
        val expense = rows.single { it.amountCents == 350L }
        val income = rows.single { it.amountCents == 220L }
        assertThat(targetDb.metaDao().get("suite:return:${income.id}")).isEqualTo(expense.id.toString())
        assertThat(targetDb.metaDao().get("suite:home")).isEqualTo("3")
    }

    @Test fun invalidRefundSnapshotDoesNotReplaceData() = runBlocking {
        target.putOption("home","1")
        source.putOption("return:999","222")
        assertThat(runCatching { target.importBackup(source.buildBackupJson(), true) }.isFailure).isTrue()
        assertThat(targetDb.metaDao().get("suite:home")).isEqualTo("1")
    }

    @After
    fun tearDown() {
        sourceDb.close()
        targetDb.close()
    }

    // Frozen DDL from f02fd75. Exercise an actual reopen, not a backup export/import.
    @Test fun reopenLegacyV4WithoutRecreatingLedger() = runBlocking {
        val context=RuntimeEnvironment.getApplication()
        val name=AppDatabase.NAME
        val ddl=requireNotNull(javaClass.getResourceAsStream("/legacy-v4.sql"))
        context.openOrCreateDatabase(name,0,null).use { sql ->
            ddl.bufferedReader().useLines { lines -> lines.filter { it.isNotBlank() }.forEach { sql.execSQL(it) } }
        }
        assertThat(runCatching { DatabaseKeyManager.requireNewStore(context) }.isFailure).isTrue()
        val db=Room.databaseBuilder(context,AppDatabase::class.java,name).allowMainThreadQueries().build()
        try {
            val repo=LedgerRepository(db)
            repo.seedIfEmpty()
            assertThat(db.transactionDao().byId(91)!!.note).isEqualTo("旧账午餐")
            assertThat(db.accountDao().activityCents(71)).isEqualTo(-3259L)
            assertThat(db.accountDao().activityCents(72)).isEqualTo(2000L)
            assertThat(db.budgetDao().total("2026-02")!!.amountCents).isEqualTo(50000L)
            assertThat(db.metaDao().get("suite:card:72")).isEqualTo("2|1234|拉丝|1")
            repo.saveTransaction(null,NewTransaction(TxnType.INCOME,1500,null,71))
            assertThat(db.transactionDao().count()).isEqualTo(2)
        } finally { db.close() }
    }

    private fun newDb(): AppDatabase = Room.inMemoryDatabaseBuilder(
        RuntimeEnvironment.getApplication(),
        AppDatabase::class.java,
    ).allowMainThreadQueries().build()

    @Test
    fun `v2 backup round trip preserves ledger and tag links`() = runBlocking {
        val expenseCategory = sourceDb.categoryDao().findId(TxnType.EXPENSE.name, "其他")!!
        val firstAccount = sourceDb.accountDao().firstActiveId()!!
        val secondAccount = source.saveAccount(
            id = null,
            input = NewAccount("银行卡", AccountKind.BANK, 250_000),
        )
        val tagId = source.saveTag(null, "测试标签", "#E9B44C")

        source.saveTransaction(
            id = null,
            input = NewTransaction(
                type = TxnType.EXPENSE,
                amountCents = 12_345,
                categoryId = expenseCategory,
                accountId = firstAccount,
                note = "午饭",
                merchant = "小馆",
                date = LocalDate.of(2026, 1, 5),
                tagIds = listOf(tagId),
            ),
        )
        source.saveBudget(YearMonth.of(2026, 1), null, 100_000)
        source.saveTransfer(
            NewTransfer(
                fromAccountId = firstAccount,
                toAccountId = secondAccount,
                amountCents = 5_000,
                feeCents = 100,
                note = "存钱",
                date = LocalDate.of(2026, 1, 6),
            ),
        )
        source.saveRecurring(
            id = null,
            input = NewRecurring(
                type = TxnType.EXPENSE,
                amountCents = 2_000,
                categoryId = expenseCategory,
                accountId = firstAccount,
                note = "订阅",
                frequency = RecurrenceFrequency.MONTHLY,
                intervalCount = 1,
                weekday = 1,
                dayOfMonth = 31,
                monthOfYear = 1,
                startDate = LocalDate.of(2026, 1, 31),
                endDate = null,
                autoCreate = true,
            ),
        )

        val json = source.buildBackupJson()
        assertThat(json).contains("\"version\": 2")

        val replaceResult = target.importBackup(json, replace = true)

        assertThat(replaceResult.ok).isTrue()
        assertThat(replaceResult.transactions).isEqualTo(1)
        assertThat(replaceResult.accounts).isEqualTo(2)
        assertThat(replaceResult.transfers).isEqualTo(1)
        assertThat(replaceResult.recurringRules).isEqualTo(1)
        assertThat(targetDb.transactionDao().count()).isEqualTo(1)
        assertThat(targetDb.transferDao().all()).hasSize(1)
        assertThat(targetDb.recurringDao().all()).hasSize(1)
        val importedTag = targetDb.tagDao().all().single()
        assertThat(targetDb.transactionTagDao().tagIds(targetDb.transactionDao().all().single().id))
            .containsExactly(importedTag.id)
        assertThat(targetDb.transactionDao().all().single().merchant).isEqualTo("小馆")

        val mergeResult = target.importBackup(json, replace = false)

        assertThat(mergeResult.ok).isTrue()
        assertThat(mergeResult.skipped).isAtLeast(1)
        assertThat(targetDb.transactionDao().count()).isEqualTo(1)
        assertThat(targetDb.transferDao().all()).hasSize(1)
        assertThat(targetDb.recurringDao().all()).hasSize(1)
        assertThat(targetDb.accountDao().count()).isEqualTo(2)
    }

    @Test
    fun `v3 encrypted backup round trip requires the correct password`() = runBlocking {
        target.seedIfEmpty()
        val encrypted = source.buildEncryptedBackup("a-strong-passphrase")

        val missingPassword = runCatching {
            target.importBackup(encrypted, replace = true)
        }
        assertThat(missingPassword.exceptionOrNull())
            .isInstanceOf(BackupPasswordRequiredException::class.java)

        val wrongPassword = runCatching {
            target.importBackup(encrypted, replace = true, password = "not-the-password")
        }
        assertThat(wrongPassword.isFailure).isTrue()

        val result = target.importBackup(
            encrypted,
            replace = true,
            password = "a-strong-passphrase",
        )

        assertThat(result.ok).isTrue()
        assertThat(result.categories).isAtLeast(1)
        assertThat(result.accounts).isAtLeast(1)
        assertThat(targetDb.categoryDao().all()).isNotEmpty()
        assertThat(targetDb.accountDao().count()).isAtLeast(1)
    }

    @Test
    fun `malformed backup is rejected before touching the ledger`() = runBlocking {
        target.seedIfEmpty()
        val before = targetDb.transactionDao().count()

        val result = runCatching {
            target.importBackup("""{"format":"jianzhang-backup","version":2,"accounts":[{"id":1,"name":"账户"}],"transactions":[{"type":"expense","amount_cents":100,"date":"2026-02-30"}]}""", replace = true)
        }

        assertThat(result.isFailure).isTrue()
        assertThat(targetDb.transactionDao().count()).isEqualTo(before)
    }

    @Test
    fun `merge mode keeps valid rows and skips malformed ones`() = runBlocking {
        target.seedIfEmpty()
        val category = targetDb.categoryDao().findId(TxnType.EXPENSE.name, "其他")!!
        val account = targetDb.accountDao().firstActiveId()!!
        val json = """
            {
              "format": "jianzhang-backup",
              "version": 2,
              "categories": [{"id": $category, "type": "expense", "name": "其他", "icon": "more"}],
              "accounts": [{"id": $account, "name": "现金"}],
              "transactions": [
                {"id": 1, "type": "expense", "amount_cents": 100, "category_id": $category, "account_id": $account, "note": "有效", "date": "2026-01-01", "created_at": "2026-01-01T00:00:00Z"},
                {"id": 2, "type": "expense", "amount_cents": 200, "category_id": $category, "account_id": $account, "note": "无效", "date": "2026-02-30", "created_at": "2026-01-01T00:00:00Z"}
              ]
            }
        """.trimIndent()

        val result = target.importBackup(json, replace = false)

        assertThat(result.transactions).isEqualTo(1)
        assertThat(targetDb.transactionDao().count()).isEqualTo(1)
    }

    @Test
    fun `merge mode remaps transaction recurring ids`() = runBlocking {
        val sourceAccount = source.saveAccount(
            id = null,
            input = NewAccount("来源账户", AccountKind.BANK, 0),
        )
        val category = sourceDb.categoryDao().findId(TxnType.EXPENSE.name, "其他")!!
        val recurringId = source.saveRecurring(
            id = null,
            input = NewRecurring(
                type = TxnType.EXPENSE,
                amountCents = 1_000,
                categoryId = category,
                accountId = sourceAccount,
                note = "周期测试",
                frequency = RecurrenceFrequency.MONTHLY,
                intervalCount = 1,
                weekday = 1,
                dayOfMonth = 1,
                monthOfYear = 1,
                startDate = LocalDate.of(2026, 1, 1),
                endDate = null,
                autoCreate = false,
            ),
        )
        sourceDb.transactionDao().insert(
            TransactionEntity(
                type = TxnType.EXPENSE.name,
                amountCents = 1_000,
                categoryId = category,
                accountId = sourceAccount,
                note = "周期流水",
                date = "2026-01-01",
                recurringId = recurringId,
            ),
        )
        target.seedIfEmpty()

        val result = target.importBackup(source.buildBackupJson(), replace = false)

        assertThat(result.ok).isTrue()
        val importedRule = targetDb.recurringDao().all().first { it.note == "周期测试" }
        val importedTransaction = targetDb.transactionDao().all().first { it.note == "周期流水" }
        assertThat(importedTransaction.recurringId).isEqualTo(importedRule.id)
    }
}
