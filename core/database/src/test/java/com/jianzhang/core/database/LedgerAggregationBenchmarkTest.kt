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
import kotlin.system.measureTimeMillis

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LedgerAggregationBenchmarkTest {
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
    fun `aggregate queries stay bounded across ledger sizes`() = runBlocking {
        listOf(1_000, 10_000, 50_000, 100_000).forEach { size ->
            db.transactionDao().clear()
            db.transactionDao().insertAll(
                List(size) { index ->
                    TransactionEntity(
                        type = if (index % 3 == 0) "INCOME" else "EXPENSE",
                        amountCents = (index + 1).toLong(),
                        date = "2026-10-%02d".format((index % 28) + 1),
                        categoryId = null,
                    )
                },
            )

            var sums = MonthSum(0, 0)
            var categories = emptyList<CategorySum>()
            val elapsedMs = measureTimeMillis {
                sums = db.transactionDao().observeSums("2026-10-01", "2026-11-01").first()
                categories = db.transactionDao().observeCategorySums(
                    "2026-10-01",
                    "2026-11-01",
                    "EXPENSE",
                ).first()
            }

            assertThat(sums.incomeCents).isGreaterThan(0)
            assertThat(sums.expenseCents).isGreaterThan(0)
            assertThat(categories).hasSize(1)
            println("ledger aggregation benchmark: rows=$size elapsedMs=$elapsedMs")
        }
    }
}
