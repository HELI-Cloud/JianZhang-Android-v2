package com.jianzhang.feature.record

import com.jianzhang.core.model.Account
import com.jianzhang.core.model.AppSettings
import com.jianzhang.core.model.Category
import com.jianzhang.core.model.TxnType.EXPENSE
import com.jianzhang.core.model.TxnType.INCOME
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordDefaultsTest {
    private val categories = listOf(
        Category(10, EXPENSE, "餐饮"), Category(11, EXPENSE, "其他"), Category(21, INCOME, "工资"),
    )
    private val accounts = listOf(
        Account(1, "默认"), Account(2, "银行卡"), Account(3, "已归档", archived = true),
    )

    @Test
    fun quickExpenseOverridesConfiguredIncomeAndPrefersConfiguredActiveAccount() {
        val settings = AppSettings(defaultType = INCOME, defaultAccountId = 1, lastExpenseAccountId = 2,
            lastExpenseCategoryId = 10, lastIncomeCategoryId = 21)
        assertEquals(RecordDefaults(EXPENSE, 1, 10), resolveRecordDefaults(settings, categories, accounts, true))
        assertEquals(RecordDefaults(INCOME, 1, 21), resolveRecordDefaults(settings, categories, accounts, false))
    }

    @Test
    fun retiredDefaultsFallBackToRecentThenFirstActive() {
        val settings = AppSettings(defaultAccountId = 3, lastExpenseAccountId = 2, lastExpenseCategoryId = 99)
        assertEquals(RecordDefaults(EXPENSE, 2, 11), resolveRecordDefaults(settings, categories, accounts, true))
        assertEquals(RecordDefaults(EXPENSE, 1, 11),
            resolveRecordDefaults(settings.copy(lastExpenseAccountId = 3), categories, accounts, true))
    }

    @Test
    fun honorsRememberCategoryPreferenceAndLegacyValue() {
        val settings = AppSettings(lastCategoryId = 10)
        assertEquals(10L, resolveRecordDefaults(settings, categories, accounts, true).categoryId)
        assertEquals(11L, resolveRecordDefaults(settings.copy(rememberLastCategory = false), categories, accounts, true).categoryId)
        assertEquals(null, resolveRecordDefaults(settings.copy(rememberLastCategory = false), categories, accounts, false).categoryId)
    }

    @Test
    fun noActiveAccountOrCategoriesDoesNotInventDefaults() {
        assertEquals(RecordDefaults(EXPENSE, null, null),
            resolveRecordDefaults(AppSettings(), emptyList(), accounts.filter { it.archived }, true))
    }
}
