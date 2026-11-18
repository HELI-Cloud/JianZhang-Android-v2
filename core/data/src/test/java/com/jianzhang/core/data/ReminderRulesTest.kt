package com.jianzhang.core.data

import androidx.room.Room
import com.google.common.truth.Truth.assertThat
import com.jianzhang.core.database.AppDatabase
import com.jianzhang.core.database.TransactionEntity
import com.jianzhang.core.model.AppSettings
import com.jianzhang.core.model.ReminderKind
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReminderRulesTest {
    private lateinit var db: AppDatabase
    private lateinit var repository: LedgerRepository

    @Before
    fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            AppDatabase::class.java,
        ).allowMainThreadQueries().build()
        repository = LedgerRepository(db)
        repository.seedIfEmpty()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `daily reminder waits for configured time and is shared by in-app and notifications`() = runBlocking {
        val settings = AppSettings(
            dailyReminder = true,
            weeklyReminder = false,
            budgetAlert = false,
            billAlert = false,
            backupReminder = false,
            reminderHour = 20,
            reminderMinute = 0,
        )
        val day = LocalDate.of(2026, 10, 30)

        val before = ReminderRules.build(repository, settings, LocalDateTime.of(day, java.time.LocalTime.of(19, 59)))
        val after = ReminderRules.build(repository, settings, LocalDateTime.of(day, java.time.LocalTime.of(20, 0)))

        assertThat(before.none { it.kind == ReminderKind.DAILY }).isTrue()
        assertThat(after.single { it.kind == ReminderKind.DAILY }.key).isEqualTo("daily:$day")
    }

    @Test
    fun `backup reminder appears for an unbacked non-empty ledger`() = runBlocking {
        val account = db.accountDao().firstActiveId()!!
        db.transactionDao().insert(
            TransactionEntity(
                type = "EXPENSE",
                amountCents = 100,
                accountId = account,
                date = LocalDate.now().toString(),
            ),
        )
        val settings = AppSettings(
            dailyReminder = false,
            weeklyReminder = false,
            budgetAlert = false,
            billAlert = false,
            backupReminder = true,
            onboardingCompleted = true,
        )

        val reminders = ReminderRules.build(repository, settings)

        assertThat(reminders.single { it.kind == ReminderKind.BACKUP }.route).isEqualTo("settings")
    }
}
