package com.jianzhang.core.database

import androidx.room.Room
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AccountBalanceTest {
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            AppDatabase::class.java,
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `initial balance is shown without implicit transactions`() = runBlocking {
        val accountId = db.accountDao().insert(
            AccountEntity(name = "微信", kind = "WECHAT", initialCents = 100_000),
        )

        val balance = db.accountDao().observeBalances().first().single { it.account.id == accountId }

        assertThat(balance.balanceCents).isEqualTo(100_000)
        assertThat(db.transactionDao().count()).isEqualTo(0)
        assertThat(db.transferDao().all()).isEmpty()
    }

    @Test
    fun `expense changes only the account used by the transaction`() = runBlocking {
        val wechat = db.accountDao().insert(
            AccountEntity(name = "微信", kind = "WECHAT", initialCents = 100_000),
        )
        val alipay = db.accountDao().insert(
            AccountEntity(name = "支付宝", kind = "ALIPAY", initialCents = 80_000),
        )
        db.transactionDao().insert(
            TransactionEntity(
                type = "EXPENSE",
                amountCents = 2_000,
                accountId = wechat,
                date = "2026-10-30",
            ),
        )

        val balances = db.accountDao().observeBalances().first().associateBy { it.account.id }

        assertThat(balances.getValue(wechat).balanceCents).isEqualTo(98_000)
        assertThat(balances.getValue(alipay).balanceCents).isEqualTo(80_000)
    }

    @Test
    fun `transfer fee is charged once to sender and recipient receives full amount`() = runBlocking {
        val bank = db.accountDao().insert(
            AccountEntity(name = "银行卡", kind = "BANK", initialCents = 100_000),
        )
        val alipay = db.accountDao().insert(
            AccountEntity(name = "支付宝", kind = "ALIPAY", initialCents = 0),
        )
        db.transferDao().insert(
            TransferEntity(
                fromAccountId = bank,
                toAccountId = alipay,
                amountCents = 20_000,
                feeCents = 200,
                date = "2026-10-30",
            ),
        )

        val balances = db.accountDao().observeBalances().first().associateBy { it.account.id }

        assertThat(balances.getValue(bank).balanceCents).isEqualTo(79_800)
        assertThat(balances.getValue(alipay).balanceCents).isEqualTo(20_000)
        assertThat(balances.values.sumOf { it.balanceCents }).isEqualTo(99_800)
    }
}
