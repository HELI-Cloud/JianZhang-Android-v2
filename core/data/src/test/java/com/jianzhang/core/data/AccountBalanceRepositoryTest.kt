package com.jianzhang.core.data

import androidx.room.Room
import com.google.common.truth.Truth.assertThat
import com.jianzhang.core.database.AccountEntity
import com.jianzhang.core.database.AppDatabase
import com.jianzhang.core.database.TransactionEntity
import com.jianzhang.core.model.AccountKind
import com.jianzhang.core.model.TxnType
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
class AccountBalanceRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repository: LedgerRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            AppDatabase::class.java,
        ).allowMainThreadQueries().build()
        repository = LedgerRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `editing an account sets the requested current balance without adding a transaction`() = runBlocking {
        val accountId = repository.saveAccount(
            id = null,
            input = NewAccount("微信", AccountKind.WECHAT, 100_000),
        )
        db.transactionDao().insert(
            TransactionEntity(
                type = "EXPENSE",
                amountCents = 20_000,
                accountId = accountId,
                date = "2026-10-30",
            ),
        )

        repository.saveAccount(
            id = accountId,
            input = NewAccount("微信", AccountKind.WECHAT, 100_000),
        )

        val balance = repository.accountBalances.first().single { it.account.id == accountId }
        assertThat(balance.balanceCents).isEqualTo(100_000)
        assertThat(db.transactionDao().count()).isEqualTo(1)
        assertThat(db.accountDao().byId(accountId)!!.initialCents).isEqualTo(120_000)
    }

    @Test
    fun `repeating the same balance setting does not accumulate`() = runBlocking {
        val accountId = repository.saveAccount(
            id = null,
            input = NewAccount("支付宝", AccountKind.ALIPAY, 50_000),
        )

        repository.saveAccount(accountId, NewAccount("支付宝", AccountKind.ALIPAY, 50_000))
        repository.saveAccount(accountId, NewAccount("支付宝", AccountKind.ALIPAY, 50_000))

        val balance = repository.accountBalances.first().single { it.account.id == accountId }
        assertThat(balance.balanceCents).isEqualTo(50_000)
        assertThat(db.transactionDao().count()).isEqualTo(0)
    }

    @Test
    fun `home account summary recent entries and six month trend all react to saves`() = runBlocking {
        val month = YearMonth.of(2026, 12)
        val id = repository.saveAccount(null, NewAccount("测试账户", AccountKind.BANK, 100_000))
        data class Dashboard(val balance: Long, val expense: Long, val income: Long,
            val recent: Set<Long>, val trendExpense: Long, val trendIncome: Long)
        val changes = Channel<Dashboard>(Channel.BUFFERED)
        val subscription = launch {
            combine(
                repository.accountBalances,
                repository.observeSums(month),
                repository.observeRecent(month, limit = 7),
                repository.observeMonthlyAggregates(month.minusMonths(5).atDay(1).toString(), month.plusMonths(1).atDay(1).toString()),
            ) { accounts, sums, recent, trend ->
                val row = trend.singleOrNull { it.month == month }
                Dashboard(accounts.single { it.account.id == id }.balanceCents, sums.expenseCents, sums.incomeCents,
                    recent.map { it.txn.id }.toSet(), row?.expenseCents ?: 0L, row?.incomeCents ?: 0L)
            }.collect { changes.send(it) }
        }
        try {
            suspend fun await(expected: Dashboard) {
                withTimeout(10_000) {
                    while (changes.receive() != expected) { /* Queries may emit in different orders. */ }
                }
            }
            await(Dashboard(100_000, 0, 0, emptySet(), 0, 0))
            val purchase = NewTransaction(TxnType.EXPENSE, 2_500, null, id, date = month.atDay(6))
            val expenseId = repository.saveTransaction(null, purchase)
            await(Dashboard(97_500, 2_500, 0, setOf(expenseId), 2_500, 0))
            val incomeId = repository.saveTransaction(null, NewTransaction(TxnType.INCOME, 4_000, null, id, date = month.atDay(7)))
            await(Dashboard(101_500, 2_500, 4_000, setOf(expenseId, incomeId), 2_500, 4_000))
            repository.saveTransaction(expenseId, purchase.copy(amountCents = 3_500))
            await(Dashboard(100_500, 3_500, 4_000, setOf(expenseId, incomeId), 3_500, 4_000))
            repository.deleteTransactions(listOf(expenseId))
            await(Dashboard(104_000, 0, 4_000, setOf(incomeId), 0, 4_000))
        } finally {
            subscription.cancel()
            changes.cancel()
        }
    }

    @Test
    fun `starter accounts are created once and samples only fill an empty ledger`() = runBlocking {
        repository.seedIfEmpty()

        val first = repository.ensureStarterAccounts()
        val second = repository.ensureStarterAccounts()
        val samples = repository.addSampleEntriesIfEmpty(first.getValue(AccountKind.WECHAT))
        val repeatedSamples = repository.addSampleEntriesIfEmpty(first.getValue(AccountKind.WECHAT))

        assertThat(first.keys).containsExactly(AccountKind.WECHAT, AccountKind.ALIPAY, AccountKind.BANK)
        assertThat(second).isEqualTo(first)
        assertThat(samples).isEqualTo(3)
        assertThat(repeatedSamples).isEqualTo(0)
        assertThat(db.transactionDao().count()).isEqualTo(3)
        assertThat(db.accountDao().all().count { it.name == "微信" }).isEqualTo(1)
    }

    @Test
    fun `statement import uses source account and skips duplicates`() = runBlocking {
        repository.seedIfEmpty()
        repository.ensureStarterAccounts()
        val row = ImportedBillRow(
            date = LocalDate.of(2026, 10, 30),
            type = TxnType.EXPENSE,
            amountCents = 1_250,
            merchant = "便利店",
            note = "早餐",
            accountLabel = "余额",
            externalId = "alipay-1",
            source = "alipay",
        )

        val first = repository.importStatements(listOf(row))
        val second = repository.importStatements(listOf(row))

        assertThat(first.imported).isEqualTo(1)
        assertThat(second.skipped).isEqualTo(1)
        val imported = db.transactionDao().all().single()
        val account = db.accountDao().byId(imported.accountId!!)!!
        assertThat(account.kind).isEqualTo(AccountKind.ALIPAY.name)
        assertThat(imported.merchant).isEqualTo("便利店")
        assertThat(imported.amountCents).isEqualTo(1_250)
    }

    @Test
    fun `statement import keeps identical purchases with different transaction ids`() = runBlocking {
        repository.seedIfEmpty()
        repository.ensureStarterAccounts()
        val first = ImportedBillRow(
            date = LocalDate.of(2026, 10, 30),
            type = TxnType.EXPENSE,
            amountCents = 1_800,
            merchant = "咖啡店",
            note = "拿铁",
            accountLabel = "零钱",
            externalId = "wx-1",
            source = "wechat",
        )
        val second = first.copy(externalId = "wx-2")

        val firstResult = repository.importStatements(listOf(first, second))
        val repeated = repository.importStatements(listOf(first, second))

        assertThat(firstResult.imported).isEqualTo(2)
        assertThat(repeated.skipped).isEqualTo(2)
        assertThat(db.transactionDao().count()).isEqualTo(2)
    }
}
