package com.jianzhang.core.data

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.room.withTransaction
import com.jianzhang.core.common.Dates
import com.jianzhang.core.database.AccountEntity
import com.jianzhang.core.database.AppDatabase
import com.jianzhang.core.database.AppMetaEntity
import com.jianzhang.core.database.BudgetEntity
import com.jianzhang.core.database.CategoryEntity
import com.jianzhang.core.database.RecurringRuleEntity
import com.jianzhang.core.database.TagEntity
import com.jianzhang.core.database.TransactionEntity
import com.jianzhang.core.database.TransactionTagEntity
import com.jianzhang.core.database.TransferEntity
import com.jianzhang.core.model.Account
import com.jianzhang.core.model.AccountBalance
import com.jianzhang.core.model.AccountKind
import com.jianzhang.core.model.BackupResult
import com.jianzhang.core.model.Budget
import com.jianzhang.core.model.Category
import com.jianzhang.core.model.CategoryTotal
import com.jianzhang.core.model.CsvRow
import com.jianzhang.core.model.DailyTotal
import com.jianzhang.core.model.MonthAggregate
import com.jianzhang.core.model.MonthSummary
import com.jianzhang.core.model.NetWorth
import com.jianzhang.core.model.RecurringRule
import com.jianzhang.core.model.Tag
import com.jianzhang.core.model.TagUsage
import com.jianzhang.core.model.Transfer
import com.jianzhang.core.model.Txn
import com.jianzhang.core.model.TxnType
import com.jianzhang.core.model.TxnWithCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton

data class NewTransaction(
    val type: TxnType,
    val amountCents: Long,
    val categoryId: Long?,
    val accountId: Long?,
    val note: String = "",
    val merchant: String = "",
    val date: LocalDate = LocalDate.now(),
    val tagIds: List<Long> = emptyList(),
)

data class NewAccount(
    val name: String,
    val kind: AccountKind,
    val initialCents: Long,
    val color: String = "#E9B44C",
    val icon: String = "wallet",
)

data class NewTransfer(
    val fromAccountId: Long,
    val toAccountId: Long,
    val amountCents: Long,
    val feeCents: Long = 0,
    val note: String = "",
    val date: LocalDate = LocalDate.now(),
)

data class NewRecurring(
    val type: TxnType,
    val amountCents: Long,
    val categoryId: Long?,
    val accountId: Long?,
    val note: String,
    val frequency: com.jianzhang.core.model.RecurrenceFrequency,
    val intervalCount: Int,
    val weekday: Int?,
    val dayOfMonth: Int?,
    val monthOfYear: Int?,
    val startDate: LocalDate,
    val endDate: LocalDate?,
    val autoCreate: Boolean,
    val enabled: Boolean = true,
)

@Singleton
class LedgerRepository private constructor(
    val independent:Boolean,
    private val provider: suspend () -> AppDatabase,
) {
    @Inject constructor(bootstrap: DatabaseBootstrap) : this(false,{ bootstrap.await() })
    internal constructor(db: AppDatabase) : this(false,{ db })
    internal constructor(db: AppDatabase, separate:Boolean) : this(separate,{ db })

    private suspend fun database(): AppDatabase = provider()

    private fun <T> fromDb(block: suspend (AppDatabase) -> Flow<T>): Flow<T> = flow {
        emitAll(block(database()))
    }

    val suite = fromDb { it.metaDao().suite() }.map { rows ->
        rows.associate { it.key.removePrefix("suite:") to it.value }
    }

    suspend fun putOption(key: String, value: String?) {
        require(key.matches(Regex("[a-z]+(:[0-9]+)?")) && key.length <= 64)
        if(value != null && key.startsWith("receipt:")) {
            require(value.length <= 880000)
            val photos = value.split('|', limit = 4)
            require(photos.size <= 3 && photos.all { it.isNotBlank() && it.length <= 410000 })
        } else require(value == null || value.length <= if(key.startsWith("card:")) 124000 else 4096)
        val dao = database().metaDao()
        if (value == null) dao.remove("suite:$key") else dao.put(AppMetaEntity("suite:$key", value))
    }

    suspend fun moveBook(ids: Collection<Long>, bookId: Long?) {
        val db = database()
        db.withTransaction {
            if (bookId != null) require(db.tagDao().byId(bookId)?.name?.startsWith("账本·") == true)
            ids.distinct().forEach { id ->
                db.metaDao().detachBook(id)
                if (bookId != null) db.transactionTagDao().insert(TransactionTagEntity(id, bookId))
            }
        }
    }

    suspend fun saveDrafts(inputs: List<NewTransaction>) {
        require(inputs.size in 1..50)
        database().withTransaction { inputs.forEach { saveTransaction(null, it) } }
    }

    val categories: Flow<List<Category>> = fromDb { it.categoryDao().observeAll() }
        .map { list -> list.map { entity -> entity.toDomain() } }

    val accounts: Flow<List<Account>> = fromDb { it.accountDao().observeAll() }
        .map { list -> list.map { entity -> entity.toDomain() } }

    val activeAccounts: Flow<List<Account>> = fromDb { it.accountDao().observeActive() }
        .map { list -> list.map { entity -> entity.toDomain() } }

    val tags: Flow<List<Tag>> = fromDb { it.tagDao().observeAll() }
        .map { list -> list.map { entity -> entity.toDomain() } }

    val tagUsage: Flow<List<TagUsage>> = fromDb { it.tagDao().observeUsage() }
        .map { list -> list.map { TagUsage(it.tag.toDomain(), it.usageCount) } }

    val accountBalances: Flow<List<AccountBalance>> = fromDb { it.accountDao().observeBalances() }
        .map { rows -> rows.map { AccountBalance(it.account.toDomain(), it.balanceCents) } }

    val dismissedReminderKeys: Flow<Set<String>> = fromDb { it.reminderDao().observeAll() }
        .map { list -> list.map { it.key }.toSet() }

    val recurring: Flow<List<RecurringRule>> = fromDb { it.recurringDao().observeAll() }
        .map { list -> list.map { entity -> entity.toDomain() } }

    fun categories(type: TxnType): Flow<List<Category>> = categories.map { list -> list.filter { it.type == type } }

    fun observeTransactions(start: String, end: String): Flow<List<TxnWithCategory>> = fromDb {
        it.transactionDao().observeRows(start, end)
    }.map { list -> list.map { row -> row.toDomain() } }

    fun observeTransactions(month: YearMonth): Flow<List<TxnWithCategory>> {
        val (start, end) = Dates.monthRange(month)
        return observeTransactions(start, end)
    }

    fun observeRecent(month: YearMonth, limit: Int = 7): Flow<List<TxnWithCategory>> {
        val (start, end) = Dates.monthRange(month)
        return fromDb { it.transactionDao().observeRecentRows(start, end, limit.coerceIn(1, 100)) }
            .map { list -> list.map { row -> row.toDomain() } }
    }

    fun observeFiltered(
        start: String,
        end: String,
        type: TxnType? = null,
        accountId: Long? = null,
        tagId: Long? = null,
        query: String = "",
        limit: Int = 5000,
        offset: Int = 0,
    ): Flow<List<TxnWithCategory>> = fromDb {
        it.transactionDao().observeFiltered(
            start = start,
            end = end,
            type = type?.name ?: "",
            accountId = accountId,
            tagId = tagId,
            query = query.trim(),
            limit = limit,
            offset = offset,
        )
    }.map { list -> list.map { row -> row.toDomain() } }

    fun filteredPager(
        start: String,
        end: String,
        type: TxnType? = null,
        accountId: Long? = null,
        tagId: Long? = null,
        query: String = "",
    ): Flow<PagingData<TxnWithCategory>> = flow {
        val db = database()
        emitAll(
            Pager(
                config = PagingConfig(
                    pageSize = 60,
                    initialLoadSize = 120,
                    prefetchDistance = 30,
                    enablePlaceholders = false,
                ),
            ) {
                db.transactionDao().pagingFiltered(
                    start = start,
                    end = end,
                    type = type?.name ?: "",
                    accountId = accountId,
                    tagId = tagId,
                    query = query.trim(),
                ).mapItems { row -> row.toDomain() }
            }.flow,
        )
    }

    fun observeFilteredSums(
        start: String,
        end: String,
        type: TxnType? = null,
        accountId: Long? = null,
        tagId: Long? = null,
        query: String = "",
    ): Flow<MonthSummary> = fromDb {
        it.transactionDao().observeFilteredSums(
            start = start,
            end = end,
            type = type?.name ?: "",
            accountId = accountId,
            tagId = tagId,
            query = query.trim(),
        )
    }.map { MonthSummary(YearMonth.from(Dates.parse(start)), it.incomeCents, it.expenseCents) }

    fun observeFilteredCount(
        start: String,
        end: String,
        type: TxnType? = null,
        accountId: Long? = null,
        tagId: Long? = null,
        query: String = "",
    ): Flow<Int> = fromDb {
        it.transactionDao().observeFilteredCount(
            start = start,
            end = end,
            type = type?.name ?: "",
            accountId = accountId,
            tagId = tagId,
            query = query.trim(),
        )
    }

    fun observeSums(month: YearMonth): Flow<MonthSummary> {
        val (start, end) = Dates.monthRange(month)
        return fromDb { it.transactionDao().observeSums(start, end) }
            .map { MonthSummary(month, it.incomeCents, it.expenseCents) }
    }

    fun observeRangeSums(start: String, end: String): Flow<MonthSummary> = fromDb {
        it.transactionDao().observeSums(start, end)
    }.map { MonthSummary(YearMonth.from(Dates.parse(start)), it.incomeCents, it.expenseCents) }

    fun observeMonthlyAggregates(start: String, end: String): Flow<List<MonthAggregate>> = fromDb {
        it.transactionDao().observeMonthlySums(start, end)
    }.map { rows ->
        rows.map {
            MonthAggregate(Dates.parseMonth(it.month), it.incomeCents, it.expenseCents)
        }
    }

    fun observeDailySums(month: YearMonth): Flow<List<DailyTotal>> = fromDb {
        val (start, end) = Dates.monthRange(month)
        it.transactionDao().observeDailySums(start, end)
    }.map { list -> list.map { DailyTotal(Dates.parse(it.day), it.amountCents) } }

    fun observeDailySums(start: String, end: String): Flow<List<DailyTotal>> = fromDb {
        it.transactionDao().observeDailySums(start, end)
    }.map { list -> list.map { DailyTotal(Dates.parse(it.day), it.amountCents) } }

    fun observeBudgets(month: YearMonth): Flow<List<Budget>> = fromDb {
        it.budgetDao().observeMonth(month.toString())
    }.map { list -> list.map { entity -> entity.toDomain() } }

    suspend fun budgets(month: YearMonth): List<Budget> =
        database().budgetDao().month(month.toString()).map { it.toDomain() }

    fun observeCategoryTotals(month: YearMonth, type: TxnType = TxnType.EXPENSE): Flow<List<CategoryTotal>> {
        val (start, end) = Dates.monthRange(month)
        return observeCategoryTotals(start, end, type)
    }

    fun observeCategoryTotals(
        start: String,
        end: String,
        type: TxnType = TxnType.EXPENSE,
    ): Flow<List<CategoryTotal>> = fromDb {
        it.transactionDao().observeCategorySums(start, end, type.name)
    }.map { list -> list.map { CategoryTotal(it.categoryId, it.name, it.amountCents) } }

    fun observeTagSummary(start: String, end: String, tagId: Long): Flow<MonthSummary> = fromDb {
        it.transactionDao().observeTagSummary(start, end, tagId)
    }.map { MonthSummary(YearMonth.from(Dates.parse(start)), it.incomeCents, it.expenseCents) }

    fun observeTagCategoryTotals(
        start: String,
        end: String,
        type: TxnType = TxnType.EXPENSE,
        tagId: Long,
    ): Flow<List<CategoryTotal>> = fromDb {
        it.transactionDao().observeTagCategorySums(start, end, type.name, tagId)
    }.map { list -> list.map { CategoryTotal(it.categoryId, it.name, it.amountCents) } }
    fun observeTagTotals(
        start: String,
        end: String,
        type: TxnType = TxnType.EXPENSE,
    ): Flow<List<CategoryTotal>> = fromDb {
        it.transactionDao().observeTagSums(start, end, type.name)
    }.map { list -> list.map { CategoryTotal(it.tagId, it.name, it.amountCents) } }

    fun observeNetWorth(): Flow<NetWorth> = accountBalances.map { list ->
        val assets = list.filter { it.balanceCents > 0 }.sumOf { it.balanceCents }
        val liabilities = list.filter { it.balanceCents < 0 }.sumOf { -it.balanceCents }
        NetWorth(assets, liabilities, assets - liabilities)
    }

    fun observeTransfers(month: YearMonth): Flow<List<Transfer>> {
        val (start, end) = Dates.monthRange(month)
        return observeTransfers(start, end)
    }

    fun observeTransfers(start: String, end: String): Flow<List<Transfer>> = fromDb {
        it.transferDao().observeRange(start, end)
    }.map { list -> list.map { entity -> entity.toDomain() } }

    suspend fun transaction(id: Long): Txn? = database().transactionDao().byId(id)?.toDomain()

    suspend fun tagIds(transactionId: Long): List<Long> = database().transactionTagDao().tagIds(transactionId)

    suspend fun receipt(id:Long):String? = database().metaDao().get("suite:receipt:$id")

    // null retains an existing attachment; empty string explicitly detaches it.
    suspend fun saveWithReceipt(id:Long?, input:NewTransaction, image:String?):Long {
        val db=database()
        return db.withTransaction {
            val saved=saveTransaction(id,input)
            if(image!=null) putOption("receipt:$saved",image.ifBlank {null})
            saved
        }
    }

    suspend fun saveTransaction(id: Long?, input: NewTransaction): Long {
        require(input.amountCents > 0) { "金额必须大于 0" }
        require(input.note.length <= 40) { "备注不能超过 40 字" }
        val db = database()
        return db.withTransaction {
            val old = id?.let { requireNotNull(db.transactionDao().byId(it)) { "原流水已不存在" } }
            require(input.tagIds.distinct().count { db.tagDao().byId(it)?.name?.startsWith("账本·") == true } <= 1) {
                "每笔流水只能归属一个项目账本"
            }
            if (old != null && (old.type != input.type.name || old.amountCents != input.amountCents)) {
                require(db.metaDao().refundLinks().none {
                    (it.value == old.id.toString() || it.key == "suite:return:${old.id}") }) { "已有退款或报销关联，请先处理关联记录" }
            }
            val accountId = input.accountId
                ?: db.accountDao().firstActiveId()
                ?: db.accountDao().firstId()
            if(accountId!=null && accountId!=old?.accountId) {
                require(db.accountDao().byId(accountId)?.archived==false) { "记账账户已归档或不存在，请重新选择" }
            }
            val entity = TransactionEntity(
                id = id ?: 0,
                type = input.type.name,
                amountCents = input.amountCents,
                categoryId = input.categoryId,
                accountId = accountId,
                note = input.note.trim(),
                merchant = input.merchant.trim(),
                date = Dates.iso(input.date),
                createdAt = old?.createdAt?.takeIf { it.isNotBlank() } ?: Instant.now().toString(),
                recurringId = old?.recurringId,
            )
            val newId = if (id == null) db.transactionDao().insert(entity) else {
                db.transactionDao().update(entity)
                id
            }
            db.transactionTagDao().clearFor(newId)
            input.tagIds.distinct().forEach { db.transactionTagDao().insert(TransactionTagEntity(newId, it)) }
            newId
        }
    }

    suspend fun importStatements(rows: List<ImportedBillRow>): StatementImportResult {
        if (rows.isEmpty()) return StatementImportResult(imported = 0, skipped = 0, malformed = 0)
        val db = database()
        var imported = 0
        var skipped = 0
        db.withTransaction {
            val accounts = db.accountDao().all()
            val fallbackAccount = db.accountDao().firstActiveId() ?: db.accountDao().firstId()
            rows.forEach { row ->
                val preferredKind = if (row.source.equals("alipay", ignoreCase = true)) {
                    AccountKind.ALIPAY.name
                } else {
                    AccountKind.WECHAT.name
                }
                val accountId = accounts.firstOrNull { it.kind.equals(preferredKind, ignoreCase = true) }?.id
                    ?: accounts.firstOrNull { account ->
                        row.accountLabel.isNotBlank() && account.name.contains(row.accountLabel, ignoreCase = true)
                    }?.id
                    ?: fallbackAccount
                    ?: return@forEach
                val categories = db.categoryDao().all()
                val categoryId = categories.firstOrNull {
                    it.type == row.type.name && it.name == "其他"
                }?.id ?: categories.firstOrNull { it.type == row.type.name }?.id
                val note = row.note.ifBlank { row.source }
                val importKey = row.externalId.takeIf { it.isNotBlank() }?.let {
                    "import:${row.source.lowercase()}:$it"
                }
                val duplicate = if (importKey != null) {
                    db.transactionDao().findByCreatedAt(importKey)
                } else {
                    db.transactionDao().findImportDuplicateId(
                        date = Dates.iso(row.date),
                        type = row.type.name,
                        amount = row.amountCents,
                        note = note,
                        merchant = row.merchant,
                    )
                }
                if (duplicate != null) {
                    skipped++
                    return@forEach
                }
                db.transactionDao().insert(
                    TransactionEntity(
                        type = row.type.name,
                        amountCents = row.amountCents,
                        categoryId = categoryId,
                        accountId = accountId,
                        note = note,
                        merchant = row.merchant,
                        date = Dates.iso(row.date),
                        createdAt = importKey ?: "import:${row.source}:${Instant.now()}",
                    ),
                )
                imported++
            }
        }
        return StatementImportResult(imported = imported, skipped = skipped, malformed = 0)
    }

    // Returns are linked cash inflows, not a second edit of the original expense.
    suspend fun receiveReturn(expense: Long, amount: Long, repayment: Boolean): Long {
        val db = database()
        return db.withTransaction {
            val source = requireNotNull(transaction(expense))
            require(source.type == TxnType.EXPENSE && amount > 0)
            val previous = db.metaDao().refundLinks().filter { it.value == expense.toString() }
                .sumOf { transaction(it.key.substringAfterLast(':').toLong())?.amountCents ?: 0L }
            require(amount <= source.amountCents - previous) { "超过原支出" }
            val label = if (repayment) "报销" else "退款"
            val id = saveTransaction(null, NewTransaction(TxnType.INCOME, amount, null, source.accountId,
                "$label #$expense " + source.note.take(12), tagIds = tagIds(expense)))
            putOption("return:$id", expense.toString())
            id
        }
    }

    suspend fun deleteTransactions(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val db = database()
        db.withTransaction {
            db.metaDao().refundLinks().forEach {
                val credit = it.key.substringAfterLast(':').toLong()
                if (credit in ids || it.value.toLongOrNull() in ids) db.metaDao().remove(it.key)
            }
            ids.forEach { db.metaDao().remove("suite:receipt:$it") }
            ids.chunked(900).forEach { db.transactionDao().deleteByIds(it) }
        }
    }

    suspend fun saveCategory(id: Long?, type: TxnType, name: String, icon: String): Long {
        require(name.isNotBlank()) { "分类名称不能为空" }
        val db = database()
        return db.withTransaction {
            val old = id?.let { requireNotNull(db.categoryDao().byId(it)) { "分类已删除" } }
            require(old==null || old.type==type.name || !db.categoryDao().inUse(old.id)) {
                "该分类已关联流水、预算或周期规则，不能切换收支类型"
            }
            val entity = CategoryEntity(
                id = id ?: 0,
                type = type.name,
                name = name.trim(),
                icon = icon,
                sort = old?.sort ?: ((db.categoryDao().all().maxOfOrNull { it.sort } ?: 0) + 1),
                builtin = old?.builtin ?: false,
            )
            if (id == null) db.categoryDao().insert(entity) else {
                db.categoryDao().update(entity)
                id
            }
        }
    }

    suspend fun deleteCategory(id: Long) {
        val db = database()
        db.withTransaction {
            db.budgetDao().removeCategoryBudgets(id)
            db.recurringDao().clearCategory(id)
            db.transactionDao().clearCategory(id)
            db.categoryDao().byId(id)?.let { db.categoryDao().delete(it) }
        }
    }

    suspend fun saveBudget(month: YearMonth, categoryId: Long?, amountCents: Long) {
        val db = database()
        db.withTransaction {
            require(amountCents>=0) { "预算金额不能为负数" }
            if (categoryId!=null && amountCents>0) require(db.categoryDao().byId(categoryId)?.type==TxnType.EXPENSE.name) { "请选择有效的支出分类" }
            val existing = if (categoryId == null) db.budgetDao().total(month.toString())
            else db.budgetDao().category(month.toString(), categoryId)
            if (amountCents <= 0) {
                existing?.let { db.budgetDao().delete(it) }
            } else {
                db.budgetDao().upsert(
                    BudgetEntity(
                        id = existing?.id ?: 0,
                        month = month.toString(),
                        categoryId = categoryId,
                        amountCents = amountCents,
                    ),
                )
            }
        }
    }

    suspend fun saveAccount(id: Long?, input: NewAccount): Long {
        require(input.name.isNotBlank()) { "账户名称不能为空" }
        val db = database()
        return db.withTransaction {
            val old = id?.let { requireNotNull(db.accountDao().byId(it)) { "账户已不存在" } }
            val storedInitialCents = if (old == null) {
                input.initialCents
            } else {
                // Editing an account sets its displayed current balance. Preserve all
                // existing ledger activity by shifting only the stored baseline.
                input.initialCents - db.accountDao().activityCents(old.id)
            }
            val entity = AccountEntity(
                id = id ?: 0,
                name = input.name.trim(),
                kind = input.kind.name,
                icon = input.icon,
                color = input.color,
                initialCents = storedInitialCents,
                sort = old?.sort ?: ((db.accountDao().maxSort() ?: -1) + 1),
                archived = old?.archived ?: false,
                createdAt = old?.createdAt?.takeIf { it.isNotBlank() } ?: Instant.now().toString(),
            )
            if (id == null) db.accountDao().insert(entity) else {
                db.accountDao().update(entity)
                id
            }
        }
    }

    suspend fun setAccountArchived(id: Long, archived: Boolean) {
        val db = database()
        db.withTransaction {
            if (archived) {
                require(db.accountDao().all().any { it.id != id && !it.archived }) { "至少保留一个可用账户" }
                stopSavingsForAccount(id)
                db.recurringDao().pauseAccount(id)
            }
            db.accountDao().setArchived(id, archived)
        }
    }

    private suspend fun stopSavingsForAccount(id: Long) {
        val dao = database().metaDao()
        dao.savingRules().filter { row ->
            row.value.split('|').take(2).any { it.toLongOrNull() == id }
        }.forEach { dao.remove(it.key) }
    }

    suspend fun deleteAccount(id: Long) {
        val db = database()
        db.withTransaction {
            val account = db.accountDao().byId(id) ?: return@withTransaction
            val fallback = db.accountDao().all().firstOrNull { it.id != id && !it.archived }
                ?: error("至少保留一个可用账户")
            require(!db.transferDao().involves(id)) { "该账户有转账记录，请改为归档以保留转账关系" }
            stopSavingsForAccount(id)
            putOption("card:$id", null)
            db.accountDao().reassignTransactions(id, fallback.id)
            db.accountDao().reassignRecurring(id, fallback.id)
            db.accountDao().delete(account)
        }
    }

    suspend fun saveTransfer(input: NewTransfer): Long = saveTransfer(null, input)

    suspend fun saveTransfer(id: Long?, input: NewTransfer): Long {
        require(input.fromAccountId != input.toAccountId) { "转出与转入账户不能相同" }
        require(input.amountCents > 0) { "转账金额必须大于 0" }
        require(input.feeCents >= 0) { "手续费不能为负数" }
        val db = database()
        return db.withTransaction {
            require(listOf(input.fromAccountId,input.toAccountId).all { db.accountDao().byId(it)?.archived == false }) {
                "转账账户已归档或不存在，请重新选择"
            }
            val old = id?.let { db.transferDao().byId(it) }
            if(id!=null) {
                require(old!=null) { "转账已不存在" }
                require(db.metaDao().get("suite:deposit:$id")==null) { "自动储蓄转账不能直接修改" }
            }
            val entity = TransferEntity(
                id = id ?: 0,
                fromAccountId = input.fromAccountId,
                toAccountId = input.toAccountId,
                amountCents = input.amountCents,
                feeCents = input.feeCents,
                note = input.note.trim(),
                date = Dates.iso(input.date),
                createdAt = old?.createdAt?.takeIf { it.isNotBlank() } ?: Instant.now().toString(),
            )
            if (id == null) db.transferDao().insert(entity) else {
                db.transferDao().update(entity)
                id
            }
        }
    }

    suspend fun deleteTransfer(id: Long) {
        val db = database()
        db.withTransaction {
            val transfer=db.transferDao().byId(id) ?: return@withTransaction
            db.metaDao().get("suite:deposit:$id")?.toLongOrNull()?.let {goal->
                val saved=db.metaDao().get("suite:goal:$goal")?.substringAfterLast('|')?.toLongOrNull()
                if(saved!=null) changeGoal(goal,-minOf(saved,transfer.amountCents))
                putOption("deposit:$id",null)
            }
            db.transferDao().delete(transfer)
        }
    }

    suspend fun saveTag(id: Long?, name: String, color: String): Long {
        require(name.isNotBlank()) { "标签名称不能为空" }
        val db = database()
        val old = id?.let { db.tagDao().byId(it) }
        val entity = TagEntity(
            id = id ?: 0,
            name = name.trim(),
            color = color,
            sort = old?.sort ?: ((db.tagDao().maxSort() ?: -1) + 1),
        )
        return if (id == null) db.tagDao().insert(entity) else {
            db.tagDao().update(entity)
            id
        }
    }

    suspend fun deleteTag(id: Long) {
        val db = database()
        db.withTransaction {
            db.transactionTagDao().clearForTag(id)
            db.tagDao().byId(id)?.let { db.tagDao().delete(it) }
        }
    }

    suspend fun bulkSetCategory(ids: List<Long>, categoryId: Long?) {
        if (ids.isEmpty()) return
        val db=database()
        db.withTransaction {
            val category=categoryId?.let { requireNotNull(db.categoryDao().byId(it)) { "分类已删除" } }
            ids.distinct().chunked(900).forEach { batch ->
                require(category==null || db.transactionDao().countMatchingType(batch,category.type)==batch.size) {
                    "所选流水与分类的收支类型不一致，请分开选择收入与支出"
                }
                db.transactionDao().bulkSetCategory(batch,categoryId)
            }
        }
    }

    suspend fun bulkSetAccount(ids: List<Long>, accountId: Long?) {
        if (ids.isEmpty()) return
        val db=database()
        db.withTransaction {
            if(accountId!=null) require(db.accountDao().byId(accountId)?.archived==false) { "账户已归档或不存在" }
            ids.chunked(900).forEach { db.transactionDao().bulkSetAccount(it,accountId) }
        }
    }

    suspend fun bulkAddTag(ids: List<Long>, tagId: Long) {
        if (ids.isEmpty()) return
        if (database().tagDao().byId(tagId)?.name?.startsWith("账本·") == true) {
            moveBook(ids, tagId)
            return
        }
        database().transactionTagDao().insertAll(ids.map { TransactionTagEntity(it, tagId) })
    }

    suspend fun saveRecurring(id: Long?, input: NewRecurring): Long {
        require(input.amountCents > 0) { "金额必须大于 0" }
        require(input.endDate == null || !input.endDate.isBefore(input.startDate)) {
            "结束日期不能早于起始日期"
        }
        val db = database()
        return db.withTransaction {
            val interval = input.intervalCount.coerceAtLeast(1)
            val existing = id?.let { requireNotNull(db.recurringDao().byId(it)) { "周期规则已不存在" } }
            input.accountId?.let { require(db.accountDao().byId(it)?.archived==false) { "请重新选择可用账户" } }
            input.categoryId?.let { require(db.categoryDao().byId(it)?.type==input.type.name) { "请重新选择分类" } }
            val scheduleUnchanged = existing != null &&
                Dates.normalizeFrequency(existing.frequency) == input.frequency.name &&
                existing.intervalCount == interval &&
                existing.startDate == Dates.iso(input.startDate)
            val next = when {
                existing == null -> input.startDate
                scheduleUnchanged -> Dates.parse(existing.nextDate)
                else -> Dates.firstOccurrenceOnOrAfter(
                    anchor = input.startDate,
                    target = Dates.today(),
                    frequency = input.frequency.name,
                    interval = interval,
                )
            }
            val expired = input.endDate != null && next.isAfter(input.endDate)
            val entity = RecurringRuleEntity(
                id = id ?: 0,
                type = input.type.name,
                amountCents = input.amountCents,
                categoryId = input.categoryId,
                accountId = input.accountId,
                note = input.note.trim(),
                frequency = input.frequency.name,
                intervalCount = interval,
                weekday = input.weekday,
                dayOfMonth = input.dayOfMonth,
                monthOfYear = input.monthOfYear,
                startDate = Dates.iso(input.startDate),
                endDate = input.endDate?.let(Dates::iso),
                nextDate = Dates.iso(next),
                autoCreate = input.autoCreate,
                enabled = input.enabled && !expired,
                createdAt = existing?.createdAt?.takeIf { it.isNotBlank() } ?: Instant.now().toString(),
            )
            if (id == null) db.recurringDao().upsert(entity) else {
                db.recurringDao().update(entity)
                id
            }
        }
    }

    suspend fun setRecurringEnabled(rule: RecurringRule, enabled: Boolean) {
        val db=database()
        db.withTransaction {
            val current=requireNotNull(db.recurringDao().byId(rule.id)) { "规则已删除" }
            if(enabled) {
                current.accountId?.let { require(db.accountDao().byId(it)?.archived==false) { "请先编辑规则，选择可用账户" } }
                require(current.endDate==null || current.nextDate<=current.endDate.orEmpty()) { "周期已结束，请修改结束日期" }
            }
            db.recurringDao().setEnabled(rule.id, enabled)
        }
    }

    suspend fun deleteRecurring(id: Long) {
        val db = database()
        db.recurringDao().byId(id)?.let { db.recurringDao().delete(it) }
    }

    suspend fun editGoal(id:Long,name:String,target:Long) {
        val db=database()
        require(name.trim().length in 1..32 && '|' !in name && target in 1..99999999999L)
        db.withTransaction {
            val progress=requireNotNull(db.metaDao().get("suite:goal:$id")).substringAfterLast('|').toLong()
            putOption("goal:$id","${name.trim()}|$target|$progress")
        }
    }

    suspend fun removeGoal(id:Long) {
        val db=database()
        db.withTransaction {
            db.metaDao().detachGoal(id.toString())
            for (key in listOf("goal","posted","saving")) putOption("$key:$id",null)
        }
    }

    suspend fun configureSaving(goal:Long,from:Long,to:Long,cents:Long,day:Int) {
        require(from!=to && cents in 1..99999999999L && day in 1..31)
        val db=database()
        db.withTransaction {
            require(db.metaDao().get("suite:goal:$goal")!=null)
            require(listOf(from,to).all{db.accountDao().byId(it)?.archived==false})
            putOption("saving:$goal","$from|$to|$cents|$day")
        }
    }

    suspend fun changeGoal(goal:Long,delta:Long) {
        val db=database()
        db.withTransaction {
            val parts=requireNotNull(db.metaDao().get("suite:goal:$goal")).split('|')
            val next=Math.addExact(parts[2].toLong(),delta)
            require(next in 0..99999999999L)
            putOption("goal:$goal","${parts[0]}|${parts[1]}|$next")
        }
    }

    // Local book entries only. A missed check may run later in the same month, never twice.
    suspend fun runSavings(today:LocalDate=LocalDate.now()):Int {
        val db=database()
        return db.withTransaction {
            var count=0
            val month=YearMonth.from(today).toString()
            for(row in db.metaDao().savingRules()) {
                val id=row.key.substringAfterLast(':').toLongOrNull() ?: continue
                val rule=row.value.split('|').mapNotNull {it.toLongOrNull()}
                if(rule.size!=4 || rule[0]==rule[1] || rule[2] !in 1..99999999999L ||
                    rule[3] !in 1L..31L || today.dayOfMonth<minOf(rule[3].toInt(),today.lengthOfMonth())) continue
                if(db.metaDao().get("suite:posted:$id").orEmpty()>=month) continue
                val parts=db.metaDao().get("suite:goal:$id")?.split('|') ?: continue
                val target=parts.getOrNull(1)?.toLongOrNull() ?: continue
                val current=parts.getOrNull(2)?.toLongOrNull() ?: continue
                if(current !in 0..99999999999L || target !in 1..99999999999L) continue
                val amount=minOf(rule[2],target-current)
                if(amount<=0) continue
                val source=db.accountDao().byId(rule[0]) ?: continue
                if(source.archived || db.accountDao().byId(rule[1])?.archived!=false ||
                    source.initialCents+db.accountDao().activityCents(source.id)<amount) continue
                val transfer=saveTransfer(NewTransfer(rule[0],rule[1],amount,note="目标储蓄 · "+parts.first().take(22),date=today))
                changeGoal(id,amount)
                putOption("posted:$id",month)
                putOption("deposit:$transfer",id.toString())
                count++
            }
            count
        }
    }

    suspend fun runRecurring(today: LocalDate = LocalDate.now(), autoOnly: Boolean = true): Int {
        val db = database()
        return db.withTransaction {
            var created = 0
            var guard = 0
            while (guard++ < 500) {
                val due = db.recurringDao().due(Dates.iso(today))
                val rule = due.firstOrNull { !autoOnly || it.autoCreate } ?: break
                if(postOccurrence(db,rule)?.let { it > 0 } == true) created++
            }
            created
        }
    }

    // Called only inside a Room transaction: writing the entry and advancing the
    // schedule must commit together, even if a background worker is also due.
    private suspend fun postOccurrence(db:AppDatabase,rule:RecurringRuleEntity):Long? {
        val scheduled=Dates.parse(rule.nextDate)
        val end=rule.endDate?.let(Dates::parse)
        if ((end!=null && scheduled>end) ||
            (rule.accountId!=null && db.accountDao().byId(requireNotNull(rule.accountId))?.archived!=false)) {
            db.recurringDao().update(rule.copy(enabled=false))
            return null
        }
        val next=Dates.nextAfter(Dates.parse(rule.startDate),scheduled,rule.frequency,rule.intervalCount)
        check(next>scheduled) { "周期规则日期无法推进" }
        val category=rule.categoryId?.let { db.categoryDao().byId(it) }?.takeIf { it.type==rule.type }?.id
        val id=db.transactionDao().insertIgnore(
            TransactionEntity(
                type=rule.type, amountCents=rule.amountCents, categoryId=category,
                accountId=rule.accountId, note=rule.note, date=rule.nextDate,
                createdAt=Instant.now().toString(), recurringId=rule.id,
            )
        )
        db.recurringDao().update(rule.copy(
            categoryId=category,nextDate=Dates.iso(next),enabled=end==null || next<=end,
        ))
        return id
    }

    suspend fun confirmRecurring(ruleId:Long, expected:LocalDate?=null):Long {
        val db=database()
        val id=db.withTransaction {
            val rule=requireNotNull(db.recurringDao().byId(ruleId)) { "周期规则不存在" }
            require(rule.enabled) { "周期规则已暂停" }
            require(expected==null || Dates.iso(expected)==rule.nextDate) { "该期已处理或日期已变更，请刷新" }
            postOccurrence(db,rule)
        } ?: error("规则已到期或账户不可用，已暂停")
        check(id>0) { "该期已入账" }
        return id
    }

    suspend fun dismissedReminderKeys(): Set<String> = database().reminderDao().dismissedKeys().toSet()

    suspend fun dismissReminder(key: String) {
        database().reminderDao().upsert(
            com.jianzhang.core.database.ReminderDismissalEntity(key, Instant.now().toString()),
        )
    }

    suspend fun clearDismissedReminders() {
        database().reminderDao().clear()
    }

    suspend fun countTransactions(start: String, end: String): Int =
        database().transactionDao().countRange(start, end)

    suspend fun transactionCount(): Int = database().transactionDao().count()

    suspend fun ensureStarterAccounts(): Map<AccountKind, Long> {
        val db = database()
        return db.withTransaction {
            val existing = db.accountDao().all()
            val specs = listOf(
                Triple(AccountKind.WECHAT, "微信", "#07C160"),
                Triple(AccountKind.ALIPAY, "支付宝", "#1677FF"),
                Triple(AccountKind.BANK, "银行卡", "#E9B44C"),
            )
            specs.associate { (kind, name, color) ->
                val matched = existing.firstOrNull {
                    it.name.equals(name, ignoreCase = true) || it.kind.equals(kind.name, ignoreCase = true)
                }
                val id = matched?.id ?: db.accountDao().insert(
                    AccountEntity(
                        name = name,
                        kind = kind.name,
                        icon = "wallet",
                        color = color,
                        initialCents = 0,
                        sort = (db.accountDao().maxSort() ?: -1) + 1,
                        createdAt = Instant.now().toString(),
                    ),
                )
                kind to id
            }
        }
    }

    suspend fun addSampleEntriesIfEmpty(accountId: Long? = null): Int {
        val db = database()
        return db.withTransaction {
            if (db.transactionDao().count() > 0) return@withTransaction 0
            val targetAccount = accountId
                ?: db.accountDao().firstActiveId()
                ?: db.accountDao().firstId()
                ?: return@withTransaction 0
            val expenseCategory = db.categoryDao().findId(TxnType.EXPENSE.name, "餐饮")
                ?: db.categoryDao().findId(TxnType.EXPENSE.name, "其他")
            val incomeCategory = db.categoryDao().findId(TxnType.INCOME.name, "工资")
                ?: db.categoryDao().findId(TxnType.INCOME.name, "其他")
            val today = LocalDate.now()
            val samples = listOf(
                TransactionEntity(
                    type = TxnType.EXPENSE.name,
                    amountCents = 2_800,
                    categoryId = expenseCategory,
                    accountId = targetAccount,
                    note = "示例：早餐",
                    date = Dates.iso(today),
                    createdAt = Instant.now().toString(),
                ),
                TransactionEntity(
                    type = TxnType.EXPENSE.name,
                    amountCents = 600,
                    categoryId = expenseCategory,
                    accountId = targetAccount,
                    note = "示例：地铁",
                    date = Dates.iso(today),
                    createdAt = Instant.now().toString(),
                ),
                TransactionEntity(
                    type = TxnType.INCOME.name,
                    amountCents = 800_000,
                    categoryId = incomeCategory,
                    accountId = targetAccount,
                    note = "示例：工资",
                    date = Dates.iso(today.minusDays(2)),
                    createdAt = Instant.now().toString(),
                ),
            )
            samples.forEach { db.transactionDao().insert(it) }
            samples.size
        }
    }

    suspend fun seedIfEmpty() {
        val db = database()
        if (db.categoryDao().count() == 0) {
            val expense = listOf(
                "餐饮" to "utensils", "交通" to "car", "购物" to "shopping-bag",
                "居住" to "home", "娱乐" to "gamepad-2", "医疗" to "heart-pulse",
                "教育" to "graduation-cap", "人情" to "gift", "其他" to "more-horizontal",
            )
            expense.forEachIndexed { index, (name, icon) ->
                db.categoryDao().insert(
                    CategoryEntity(type = "EXPENSE", name = name, icon = icon, sort = index + 1, builtin = true),
                )
            }
            val income = listOf(
                "工资" to "briefcase", "奖金" to "medal", "理财" to "trending-up",
                "兼职" to "laptop", "其他" to "more-horizontal",
            )
            income.forEachIndexed { index, (name, icon) ->
                db.categoryDao().insert(
                    CategoryEntity(type = "INCOME", name = name, icon = icon, sort = index + 1, builtin = true),
                )
            }
        }
        if (db.accountDao().count() == 0) {
            db.accountDao().insert(
                AccountEntity(name = "默认账户", kind = AccountKind.OTHER.name, icon = "wallet", color = "#E9B44C"),
            )
        }
        if (db.metaDao().get("seeded") != "1") db.metaDao().put(AppMetaEntity("seeded", "1"))
    }

    suspend fun resetAllData() {
        val db = database()
        db.withTransaction {
            db.transactionTagDao().clear()
            db.transactionDao().clear()
            db.transferDao().clear()
            db.recurringDao().clear()
            db.budgetDao().clear()
            db.reminderDao().clear()
            db.tagDao().clear()
            db.categoryDao().let { dao -> dao.all().forEach { dao.delete(it) } }
            db.accountDao().let { dao -> dao.all().forEach { dao.delete(it) } }
            db.metaDao().clear()
        }
        seedIfEmpty()
    }
    // ---------- 备份 / CSV ----------

    suspend fun csvRows(): List<CsvRow> = database().transactionDao().csvRows().map { row ->
        row.toDomain()
    }

    suspend fun csvRows(start: String, end: String): List<CsvRow> =
        database().transactionDao().csvRowsRange(start, end).map { row -> row.toDomain() }

    private fun com.jianzhang.core.database.CsvRowRow.toDomain(): CsvRow = CsvRow(
        id = id,
        date = date,
        type = type,
        category = category,
        account = account,
        amountCents = amountCents,
        note = note,
    )

    suspend fun buildCsv(): String {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.append("日期,类型,分类,账户,金额(元),备注\r\n")
        csvRows().forEach { row ->
            sb.append(csvCell(row.date)).append(',')
                .append(if (row.type == TxnType.INCOME.name) "收入" else "支出").append(',')
                .append(csvCell(row.category)).append(',')
                .append(csvCell(row.account)).append(',')
                .append(row.amountCents / 100).append('.')
                .append((row.amountCents % 100).toString().padStart(2, '0')).append(',')
                .append(csvCell(row.note)).append("\r\n")
        }
        return sb.toString()
    }

    private fun csvCell(value: String): String =
        if (value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }

    suspend fun buildBackupJson(): String {
        val db = database()
        return db.withTransaction { buildSnapshot(db) }
    }

    private suspend fun buildSnapshot(db: AppDatabase): String {
        val root = JSONObject()
        root.put("format", "jianzhang-backup")
        root.put("version", 2)
        root.put("exportedAt", Instant.now().toString())

        root.put("suite", JSONObject().apply {
            db.metaDao().snapshot().forEach { put(it.key.removePrefix("suite:"), it.value) }
        })
        root.put("categories", JSONArray().apply {
            db.categoryDao().all().forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id)
                    put("type", item.type.lowercase())
                    put("name", item.name)
                    put("icon", item.icon)
                    put("sort", item.sort)
                    put("builtin", item.builtin)
                })
            }
        })
        root.put("accounts", JSONArray().apply {
            db.accountDao().all().forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("kind", item.kind)
                    put("icon", item.icon)
                    put("color", item.color)
                    put("initial_cents", item.initialCents)
                    put("sort", item.sort)
                    put("archived", item.archived)
                    put("created_at", item.createdAt)
                })
            }
        })
        root.put("transactions", JSONArray().apply {
            db.transactionDao().all().forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id)
                    put("type", item.type.lowercase())
                    put("amount_cents", item.amountCents)
                    put("category_id", item.categoryId ?: JSONObject.NULL)
                    put("account_id", item.accountId ?: JSONObject.NULL)
                    put("note", item.note)
                    put("merchant", item.merchant)
                    put("date", item.date)
                    put("created_at", item.createdAt)
                    put("recurring_id", item.recurringId ?: JSONObject.NULL)
                })
            }
        })
        root.put("budgets", JSONArray().apply {
            db.budgetDao().all().forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id)
                    put("month", item.month)
                    put("category_id", item.categoryId ?: JSONObject.NULL)
                    put("amount_cents", item.amountCents)
                })
            }
        })
        root.put("transfers", JSONArray().apply {
            db.transferDao().all().forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id)
                    put("from_account_id", item.fromAccountId)
                    put("to_account_id", item.toAccountId)
                    put("amount_cents", item.amountCents)
                    put("fee_cents", item.feeCents)
                    put("note", item.note)
                    put("date", item.date)
                    put("created_at", item.createdAt)
                })
            }
        })
        root.put("tags", JSONArray().apply {
            db.tagDao().all().forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("color", item.color)
                    put("sort", item.sort)
                })
            }
        })
        root.put("transactionTags", JSONArray().apply {
            db.transactionTagDao().all().forEach { link ->
                put(JSONObject().apply {
                    put("transaction_id", link.transactionId)
                    put("tag_id", link.tagId)
                })
            }
        })
        root.put("recurringRules", JSONArray().apply {
            db.recurringDao().all().forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id)
                    put("type", item.type.lowercase())
                    put("amount_cents", item.amountCents)
                    put("category_id", item.categoryId ?: JSONObject.NULL)
                    put("account_id", item.accountId ?: JSONObject.NULL)
                    put("note", item.note)
                    put("frequency", item.frequency)
                    put("interval_count", item.intervalCount)
                    put("weekday", item.weekday ?: JSONObject.NULL)
                    put("day_of_month", item.dayOfMonth ?: JSONObject.NULL)
                    put("month_of_year", item.monthOfYear ?: JSONObject.NULL)
                    put("start_date", item.startDate)
                    put("end_date", item.endDate ?: JSONObject.NULL)
                    put("next_date", item.nextDate)
                    put("auto_create", item.autoCreate)
                    put("enabled", item.enabled)
                    put("created_at", item.createdAt)
                })
            }
        })
        return root.toString(2)
    }

    suspend fun buildEncryptedBackup(password: String): String =
        BackupCrypto.encrypt(buildBackupJson(), password)

    private fun savedId(key: String) = key.substringAfterLast(':').toLong()

    suspend fun importBackup(
        raw: String,
        replace: Boolean,
        password: String? = null,
    ): BackupResult {
        val envelope = runCatching { JSONObject(raw) }.getOrElse {
            throw IllegalArgumentException("无法解析备份文件")
        }
        if (envelope.optString("format") != "jianzhang-backup") {
            throw IllegalArgumentException("文件格式不正确，请选择由简账导出的备份文件")
        }
        val version = envelope.optInt("version", 0)
        val root = when {
            version == 1 || version == 2 -> envelope
            version == BackupCrypto.VERSION -> {
                if (!BackupCrypto.isEncrypted(envelope)) {
                    throw IllegalArgumentException("加密备份文件结构无效")
                }
                if (password.isNullOrEmpty()) throw BackupPasswordRequiredException()
                val plaintext = BackupCrypto.decrypt(envelope.toString(), password)
                runCatching { JSONObject(plaintext) }.getOrElse {
                    throw IllegalArgumentException("备份文件解密后内容无效")
                }
            }
            else -> throw IllegalArgumentException("不支持的备份版本：$version")
        }
        if (root.optString("format") != "jianzhang-backup" || root.optInt("version", 0) !in 1..2) {
            throw IllegalArgumentException("备份文件的内部版本无效")
        }
        val db = database()
        val categories = root.optJSONArray("categories") ?: JSONArray()
        val accounts = root.optJSONArray("accounts") ?: JSONArray()
        val transactions = root.optJSONArray("transactions") ?: JSONArray()
        val budgets = root.optJSONArray("budgets") ?: JSONArray()
        val transfers = root.optJSONArray("transfers") ?: JSONArray()
        val tags = root.optJSONArray("tags") ?: JSONArray()
        val links = root.optJSONArray("transactionTags") ?: JSONArray()
        val recurring = root.optJSONArray("recurringRules") ?: JSONArray()
        val now = Instant.now().toString()

        if (replace) {
            val rawCategories = categories.length()
            if (rawCategories > 0) {
                val valid = (0 until rawCategories).count { i ->
                    val obj = categories.optJSONObject(i) ?: return@count false
                    obj.optLong("id", 0L) > 0L &&
                        obj.optString("name").isNotBlank() &&
                        normalizeType(obj.optString("type", "expense")) != null
                }
                if (valid == 0) throw IllegalArgumentException("备份中的分类数据全部无效，已取消导入")
            }
            val rawAccounts = accounts.length()
            if (rawAccounts > 0) {
                val valid = (0 until rawAccounts).count { i ->
                    val obj = accounts.optJSONObject(i) ?: return@count false
                    obj.optLong("id", 0L) > 0L && obj.optString("name").isNotBlank()
                }
                if (valid == 0) throw IllegalArgumentException("备份中的账户数据全部无效，已取消导入")
            }
            val rawTransactions = transactions.length()
            if (rawTransactions > 0) {
                val valid = (0 until rawTransactions).count { i ->
                    val obj = transactions.optJSONObject(i) ?: return@count false
                    obj.optLong("amount_cents", 0L) > 0L &&
                        runCatching { LocalDate.parse(obj.optString("date")) }.isSuccess
                }
                if (valid == 0) throw IllegalArgumentException("备份中的流水数据全部无效，已取消导入")
            }
        }

        var txCount = 0
        var catCount = 0
        var accountCount = 0
        var budgetCount = 0
        var transferCount = 0
        var tagCount = 0
        var ruleCount = 0
        var skipped = 0

        db.withTransaction {
            if (replace) {
                db.metaDao().clearSuite()
                root.optJSONObject("suite")?.let { options ->
                    options.keys().forEach { key ->
                        // A restored backup must never silently arm a new transfer rule.
                        if(!key.startsWith("saving:")) putOption(key, options.getString(key))
                    }
                }
                db.transactionTagDao().clear()
                db.transferDao().clear()
                db.recurringDao().clear()
                db.reminderDao().clear()
                db.transactionDao().clear()
                db.budgetDao().clear()
                db.tagDao().clear()
                db.accountDao().clear()
                db.categoryDao().all().forEach { db.categoryDao().delete(it) }

                val accountIds = mutableSetOf<Long>()
                for (i in 0 until accounts.length()) {
                    val obj = accounts.optJSONObject(i) ?: continue
                    val id = obj.optLong("id", 0L)
                    if (id <= 0L || obj.optString("name").isBlank()) continue
                    db.accountDao().insert(
                        AccountEntity(
                            id = id,
                            name = obj.optString("name").trim(),
                            kind = normalizeAccountKind(obj.optString("kind", "OTHER")),
                            icon = obj.optString("icon", "wallet"),
                            color = obj.optString("color", "#E9B44C"),
                            initialCents = obj.optLong("initial_cents", 0L),
                            sort = obj.optInt("sort", i),
                            archived = obj.optBoolean("archived", false),
                            createdAt = obj.optString("created_at", now),
                        ),
                    )
                    accountIds += id
                    accountCount++
                }
                if (accountIds.isEmpty()) {
                    accountIds += db.accountDao().insert(
                        AccountEntity(name = "默认账户", kind = AccountKind.OTHER.name, createdAt = now),
                    )
                    accountCount = 1
                }

                val catIds = mutableSetOf<Long>()
                for (i in 0 until categories.length()) {
                    val obj = categories.optJSONObject(i) ?: continue
                    val id = obj.optLong("id", 0L)
                    val name = obj.optString("name").trim()
                    val type = normalizeType(obj.optString("type", "expense")) ?: continue
                    if (id <= 0L || name.isBlank()) continue
                    db.categoryDao().insert(
                        CategoryEntity(
                            id = id,
                            type = type,
                            name = name,
                            icon = obj.optString("icon", "more-horizontal"),
                            sort = obj.optInt("sort", i),
                            builtin = obj.optBoolean("builtin", false),
                        ),
                    )
                    catIds += id
                    catCount++
                }

                val tagIds = mutableSetOf<Long>()
                for (i in 0 until tags.length()) {
                    val obj = tags.optJSONObject(i) ?: continue
                    val id = obj.optLong("id", 0L)
                    val name = obj.optString("name").trim()
                    if (id <= 0L || name.isBlank()) continue
                    db.tagDao().insert(
                        TagEntity(
                            id = id,
                            name = name,
                            color = obj.optString("color", "#E9B44C"),
                            sort = obj.optInt("sort", i),
                        ),
                    )
                    tagIds += id
                    tagCount++
                }

                for (i in 0 until transactions.length()) {
                    val obj = transactions.optJSONObject(i) ?: continue
                    // Replace mode clears the whole ledger first, so original ids can be kept.
                    // Preserving them is required for transactionTags references to stay valid.
                    val oldId = obj.optLong("id", 0L).takeIf { it > 0L }
                    val entity = transactionFromJson(obj, now, catIds, accountIds, oldId) ?: continue
                    db.transactionDao().insert(entity)
                    txCount++
                }

                for (i in 0 until links.length()) {
                    val obj = links.optJSONObject(i) ?: continue
                    val txId = jsonLong(obj, "transaction_id")
                    val tagId = jsonLong(obj, "tag_id")
                    if (txId != null && tagId != null && tagId in tagIds) {
                        runCatching { db.transactionTagDao().insert(TransactionTagEntity(txId, tagId)) }
                    }
                }

                for (i in 0 until transfers.length()) {
                    val obj = transfers.optJSONObject(i) ?: continue
                    val entity = transferFromJson(obj, now, accountIds, preserveId = true) ?: continue
                    db.transferDao().insert(entity)
                    transferCount++
                }

                for (i in 0 until recurring.length()) {
                    val obj = recurring.optJSONObject(i) ?: continue
                    val entity = recurringFromJson(obj, now, catIds, accountIds, preserveId = true) ?: continue
                    db.recurringDao().upsert(entity)
                    ruleCount++
                }

                for (i in 0 until budgets.length()) {
                    val obj = budgets.optJSONObject(i) ?: continue
                    val month = obj.optString("month")
                    val amount = obj.optLong("amount_cents", 0L)
                    if (Dates.parseMonthOrNull(month) == null || amount <= 0L) continue
                    val categoryId = jsonLong(obj, "category_id")?.takeIf { it in catIds }
                    db.budgetDao().upsert(
                        BudgetEntity(month = month, categoryId = categoryId, amountCents = amount),
                    )
                    budgetCount++
                }
            } else {
                val catMap = mutableMapOf<Long, Long>()
                for (i in 0 until categories.length()) {
                    val obj = categories.optJSONObject(i) ?: continue
                    val oldId = obj.optLong("id", 0L)
                    val name = obj.optString("name").trim()
                    val type = normalizeType(obj.optString("type", "expense")) ?: continue
                    if (name.isBlank()) continue
                    val existing = db.categoryDao().findId(type, name)
                    val newId = existing ?: db.categoryDao().insert(
                        CategoryEntity(
                            type = type,
                            name = name,
                            icon = obj.optString("icon", "more-horizontal"),
                            sort = obj.optInt("sort", i),
                            builtin = false,
                        ),
                    )
                    if (oldId > 0L) catMap[oldId] = newId
                    catCount++
                }

                val accountMap = mutableMapOf<Long, Long>()
                val existingAccounts = db.accountDao().all().associateBy { it.name.lowercase() }
                for (i in 0 until accounts.length()) {
                    val obj = accounts.optJSONObject(i) ?: continue
                    val oldId = obj.optLong("id", 0L)
                    val name = obj.optString("name").trim()
                    if (name.isBlank()) continue
                    val existing = existingAccounts[name.lowercase()]
                    val newId = existing?.id ?: db.accountDao().insert(
                        AccountEntity(
                            name = name,
                            kind = normalizeAccountKind(obj.optString("kind", "OTHER")),
                            icon = obj.optString("icon", "wallet"),
                            color = obj.optString("color", "#E9B44C"),
                            initialCents = obj.optLong("initial_cents", 0L),
                            sort = obj.optInt("sort", i),
                            archived = obj.optBoolean("archived", false),
                            createdAt = obj.optString("created_at", now),
                        ),
                    )
                    if (oldId > 0L) accountMap[oldId] = newId
                    accountCount++
                }
                val fallbackAccount = db.accountDao().firstActiveId() ?: db.accountDao().firstId()

                val tagMap = mutableMapOf<Long, Long>()
                for (i in 0 until tags.length()) {
                    val obj = tags.optJSONObject(i) ?: continue
                    val oldId = obj.optLong("id", 0L)
                    val name = obj.optString("name").trim()
                    if (name.isBlank()) continue
                    val existing = db.tagDao().findId(name)
                    val newId = existing ?: db.tagDao().insert(
                        TagEntity(
                            name = name,
                            color = obj.optString("color", "#E9B44C"),
                            sort = obj.optInt("sort", i),
                        ),
                    )
                    if (oldId > 0L) tagMap[oldId] = newId
                    tagCount++
                }

                val recurringMap = mutableMapOf<Long, Long>()
                for (i in 0 until recurring.length()) {
                    val obj = recurring.optJSONObject(i) ?: continue
                    val oldId = obj.optLong("id", 0L)
                    val entity = recurringFromJson(obj, now, catMap.keys, accountMap.keys, preserveId = false)
                        ?: continue
                    val candidate = entity.copy(
                        categoryId = entity.categoryId?.let { catMap[it] },
                        accountId = entity.accountId?.let { accountMap[it] } ?: fallbackAccount,
                    )
                    val existingId = db.recurringDao().findDuplicateId(
                        type = candidate.type,
                        amount = candidate.amountCents,
                        note = candidate.note,
                        frequency = candidate.frequency,
                        interval = candidate.intervalCount,
                        start = candidate.startDate,
                        next = candidate.nextDate,
                        categoryId = candidate.categoryId,
                        accountId = candidate.accountId,
                    )
                    val newId = existingId ?: db.recurringDao().upsert(candidate)
                    if (oldId > 0L) recurringMap[oldId] = newId
                    if (existingId == null) ruleCount++ else skipped++
                }

                val txMap = mutableMapOf<Long, Long>()
                for (i in 0 until transactions.length()) {
                    val obj = transactions.optJSONObject(i) ?: continue
                    val oldId = obj.optLong("id", 0L)
                    val entity = transactionFromJson(obj, now, catMap.keys, accountMap.keys, null) ?: continue
                    val mapped = entity.copy(
                        categoryId = entity.categoryId?.let { catMap[it] },
                        accountId = entity.accountId?.let { accountMap[it] } ?: fallbackAccount,
                        recurringId = entity.recurringId?.let { recurringMap[it] },
                    )
                    val existingId = db.transactionDao().findDuplicateId(
                        date = mapped.date,
                        type = mapped.type,
                        amount = mapped.amountCents,
                        note = mapped.note,
                        createdAt = mapped.createdAt,
                    )
                    val newId = existingId ?: db.transactionDao().insert(mapped)
                    if (oldId > 0L) txMap[oldId] = newId
                    if (existingId == null) txCount++ else skipped++
                }

                for (i in 0 until links.length()) {
                    val obj = links.optJSONObject(i) ?: continue
                    val oldTx = jsonLong(obj, "transaction_id") ?: continue
                    val oldTag = jsonLong(obj, "tag_id") ?: continue
                    val txId = txMap[oldTx] ?: continue
                    val tagId = tagMap[oldTag] ?: continue
                    if (db.tagDao().byId(tagId)?.name?.startsWith("账本·") == true &&
                        tagIds(txId).any { db.tagDao().byId(it)?.name?.startsWith("账本·") == true }) continue
                    db.transactionTagDao().insertAll(listOf(TransactionTagEntity(txId, tagId)))
                }

                for (i in 0 until transfers.length()) {
                    val obj = transfers.optJSONObject(i) ?: continue
                    val entity = transferFromJson(obj, now, accountMap.keys, preserveId = false) ?: continue
                    val mapped = entity.copy(
                        fromAccountId = accountMap[entity.fromAccountId] ?: continue,
                        toAccountId = accountMap[entity.toAccountId] ?: continue,
                    )
                    val existingId = db.transferDao().findDuplicateId(
                        date = mapped.date,
                        fromId = mapped.fromAccountId,
                        toId = mapped.toAccountId,
                        amount = mapped.amountCents,
                        fee = mapped.feeCents,
                        note = mapped.note,
                        createdAt = mapped.createdAt,
                    )
                    if (existingId == null) {
                        db.transferDao().insert(mapped)
                        transferCount++
                    } else {
                        skipped++
                    }
                }

                for (i in 0 until budgets.length()) {
                    val obj = budgets.optJSONObject(i) ?: continue
                    val month = obj.optString("month")
                    val amount = obj.optLong("amount_cents", 0L)
                    if (Dates.parseMonthOrNull(month) == null || amount <= 0L) continue
                    val categoryId = jsonLong(obj, "category_id")?.let { catMap[it] }
                    db.budgetDao().upsert(
                        BudgetEntity(month = month, categoryId = categoryId, amountCents = amount),
                    )
                    budgetCount++
                }
                // Merged rows may have different local ids; never attach a return to an unrelated expense.
                root.optJSONObject("suite")?.let { saved ->
                    saved.keys().forEach { key ->
                        if(key.startsWith("receipt:")) {
                            val dest=txMap[savedId(key)] ?: return@forEach
                            if(receipt(dest)==null) putOption("receipt:$dest",saved.getString(key))
                        }
                        if (key.startsWith("return:")) {
                            val credit = txMap[savedId(key)] ?: return@forEach
                            val source = txMap[saved.getString(key).toLong()] ?: return@forEach
                            val previous = db.metaDao().get("suite:return:$credit")
                            require(previous == null || previous == source.toString())
                            putOption("return:$credit", source.toString())
                        }
                    }
                }
            }
            val linksByExpense = db.metaDao().refundLinks().groupBy { it.value }
            linksByExpense.forEach { (id, linked) ->
                val expense = requireNotNull(db.transactionDao().byId(id.toLong()))
                require(expense.type == "EXPENSE")
                var available = expense.amountCents
                linked.forEach { link ->
                    val income = requireNotNull(db.transactionDao().byId(savedId(link.key)))
                    require(income.type == "INCOME" && income.amountCents in 1..available)
                    available -= income.amountCents
                }
            }
        }

        return BackupResult(
            ok = true,
            message = if (replace) "备份已替换当前账本" else "备份已合并到当前账本",
            categories = catCount,
            transactions = txCount,
            budgets = budgetCount,
            accounts = accountCount.coerceAtLeast(1),
            transfers = transferCount,
            tags = tagCount,
            recurringRules = ruleCount,
            skipped = skipped,
        )
    }

    private fun transactionFromJson(
        obj: JSONObject,
        now: String,
        validCategories: Set<Long>,
        validAccounts: Set<Long>,
        preserveId: Long?,
    ): TransactionEntity? {
        val type = normalizeType(obj.optString("type", "expense")) ?: return null
        val amount = obj.optLong("amount_cents", 0L)
        if (amount <= 0L) return null
        val date = obj.optString("date")
        if (runCatching { LocalDate.parse(date) }.isFailure) return null
        val categoryId = jsonLong(obj, "category_id")?.takeIf { it in validCategories }
        val accountId = jsonLong(obj, "account_id")?.takeIf { it in validAccounts }
        return TransactionEntity(
            id = preserveId ?: 0L,
            type = type,
            amountCents = amount,
            categoryId = categoryId,
            accountId = accountId,
            note = obj.optString("note"),
            merchant = obj.optString("merchant"),
            date = date,
            createdAt = obj.optString("created_at", now),
            recurringId = jsonLong(obj, "recurring_id"),
        )
    }

    private fun transferFromJson(
        obj: JSONObject,
        now: String,
        validAccounts: Set<Long>,
        preserveId: Boolean,
    ): TransferEntity? {
        val from = jsonLong(obj, "from_account_id") ?: return null
        val to = jsonLong(obj, "to_account_id") ?: return null
        if (from == to || from !in validAccounts || to !in validAccounts) return null
        val amount = obj.optLong("amount_cents", 0L)
        if (amount <= 0L) return null
        val date = obj.optString("date")
        if (runCatching { LocalDate.parse(date) }.isFailure) return null
        return TransferEntity(
            id = if (preserveId) obj.optLong("id", 0L) else 0L,
            fromAccountId = from,
            toAccountId = to,
            amountCents = amount,
            feeCents = obj.optLong("fee_cents", 0L),
            note = obj.optString("note"),
            date = date,
            createdAt = obj.optString("created_at", now),
        )
    }

    private fun recurringFromJson(
        obj: JSONObject,
        now: String,
        validCategories: Set<Long>,
        validAccounts: Set<Long>,
        preserveId: Boolean,
    ): RecurringRuleEntity? {
        val type = normalizeType(obj.optString("type", "expense")) ?: return null
        val amount = obj.optLong("amount_cents", 0L)
        if (amount <= 0L) return null
        val start = obj.optString("start_date")
        val next = obj.optString("next_date")
        if (runCatching { LocalDate.parse(start) }.isFailure) return null
        if (runCatching { LocalDate.parse(next) }.isFailure) return null
        val frequency = obj.optString("frequency", "MONTHLY").uppercase()
            .takeIf { it in setOf("DAILY", "WEEKLY", "MONTHLY", "YEARLY") } ?: "MONTHLY"
        return RecurringRuleEntity(
            id = if (preserveId) obj.optLong("id", 0L) else 0L,
            type = type,
            amountCents = amount,
            categoryId = jsonLong(obj, "category_id")?.takeIf { it in validCategories },
            accountId = jsonLong(obj, "account_id")?.takeIf { it in validAccounts },
            note = obj.optString("note"),
            frequency = frequency,
            intervalCount = obj.optInt("interval_count", 1).coerceAtLeast(1),
            weekday = jsonLong(obj, "weekday")?.toInt(),
            dayOfMonth = jsonLong(obj, "day_of_month")?.toInt(),
            monthOfYear = jsonLong(obj, "month_of_year")?.toInt(),
            startDate = start,
            endDate = obj.optString("end_date").takeIf { value ->
                value.isNotBlank() && runCatching { LocalDate.parse(value) }.isSuccess
            },
            nextDate = next,
            autoCreate = obj.optBoolean("auto_create", true),
            enabled = obj.optBoolean("enabled", true),
            createdAt = obj.optString("created_at", now),
        )
    }

    private fun normalizeType(value: String): String? = when (value.uppercase()) {
        "EXPENSE" -> TxnType.EXPENSE.name
        "INCOME" -> TxnType.INCOME.name
        else -> null
    }

    private fun normalizeAccountKind(value: String): String = when (value.uppercase()) {
        "CASH" -> AccountKind.CASH.name
        "BANK" -> AccountKind.BANK.name
        "CREDIT" -> AccountKind.CREDIT.name
        "ALIPAY" -> AccountKind.ALIPAY.name
        "WECHAT" -> AccountKind.WECHAT.name
        else -> AccountKind.OTHER.name
    }

    private fun jsonLong(obj: JSONObject, key: String): Long? {
        if (!obj.has(key) || obj.isNull(key)) return null
        return obj.optLong(key, 0L).takeIf { it > 0L }
    }
}


