package com.jianzhang.feature.record

import com.jianzhang.core.model.Account
import com.jianzhang.core.model.AppSettings
import com.jianzhang.core.model.Category
import com.jianzhang.core.model.TxnType

internal data class RecordDefaults(val type: TxnType, val accountId: Long?, val categoryId: Long?)

internal fun resolveRecordDefaults(
    settings: AppSettings,
    categories: List<Category>,
    accounts: List<Account>,
    quickExpense: Boolean,
): RecordDefaults {
    val type = if (quickExpense) TxnType.EXPENSE else settings.defaultType
    val validAccounts = accounts.filterNot { it.archived }
    val accountId = validAccounts.firstOrNull { it.id == settings.defaultAccountId }?.id
        ?: (if (quickExpense) validAccounts.firstOrNull { it.id == settings.lastExpenseAccountId }?.id else null)
        ?: validAccounts.firstOrNull()?.id
    val candidates = categories.filter { it.type == type }
    val last = if (type == TxnType.EXPENSE) settings.lastExpenseCategoryId else settings.lastIncomeCategoryId
    val remembered = if (settings.rememberLastCategory) {
        candidates.firstOrNull { it.id == last } ?: candidates.firstOrNull { it.id == settings.lastCategoryId }
    } else null
    val category = remembered ?: if (quickExpense) candidates.firstOrNull { it.name == "其他" } else null
    return RecordDefaults(type, accountId, category?.id)
}
