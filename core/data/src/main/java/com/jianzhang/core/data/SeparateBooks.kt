package com.jianzhang.core.data

import androidx.room.withTransaction
import com.jianzhang.core.database.AppMetaEntity
import com.jianzhang.core.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class BookPage(val title: String, val accounts: List<AccountBalance>, val categories: List<Category>,
    val summary: MonthSummary, val rows: List<TxnWithCategory>, val limit: Long)

internal suspend fun LedgerRepository.bookPage(title: String, month: YearMonth) =
    BookPage(title,accountBalances.first().filterNot { it.account.archived },categories.first(),
        observeSums(month).first(),observeTransactions(month).first(),
        observeBudgets(month).first().firstOrNull { it.categoryId==null }?.amountCents ?: 0L)

// Only opaque IDs ever reach the filesystem. No process-wide switch: workers always use the main ledger.
@Singleton
class SeparateBooks @Inject constructor(private val bootstrap: DatabaseBootstrap) {
    private val lock = Mutex()
    private val active = kotlinx.coroutines.flow.MutableStateFlow<Pair<UUID,String>?>(null)
    val current: kotlinx.coroutines.flow.StateFlow<Pair<UUID,String>?> = active
    @Volatile private var selectedDb: com.jianzhang.core.database.AppDatabase? = null
    internal fun foreground() = selectedDb?.let { LedgerRepository(it,true) }

    suspend fun select(id:UUID?) = withContext(Dispatchers.IO) {
        lock.withLock {
            if(id == active.value?.first) return@withLock
            val old=selectedDb
            if(id==null) {
                selectedDb=null
                active.value=null
            } else {
                require(id in bootstrap.bookFiles())
                val opened=bootstrap.openBook(id)
                try {
                    val title=requireNotNull(opened.metaDao().get("bookTitle"))
                    selectedDb=opened
                    active.value=id to title
                } catch(e:Throwable) { opened.close();throw e }
            }
            old?.close()
        }
    }

    private suspend fun <T> withDatabase(id: UUID, block: suspend (com.jianzhang.core.database.AppDatabase) -> T): T {
        val live=selectedDb
        if(live!=null && active.value?.first==id) return block(live)
        val database = bootstrap.openBook(id)
        return try { block(database) } finally { database.close() }
    }

    suspend fun runScheduled() = withContext(Dispatchers.IO) {
        lock.withLock {
            var failure:Exception?=null
            for(id in bootstrap.bookFiles()) try {
                withDatabase(id) { db ->
                    if(db.metaDao().get("bookTitle")!=null) {
                        val repo=LedgerRepository(db,true)
                        repo.runRecurring(autoOnly=true)
                        repo.runSavings()
                    }
                }
            } catch(e:CancellationException) {throw e}
            catch(e:Exception){failure=e}
            failure?.let {throw it}
            Unit
        }
    }

    suspend fun titles(): Map<UUID,String> = withContext(Dispatchers.IO) {
        lock.withLock {
            val index = bootstrap.await().metaDao()
            bootstrap.bookFiles().associateWith { id ->
                index.get("book:$id") ?: try {
                    withDatabase(id) { db ->
                        val name = db.metaDao().get("bookTitle") ?: return@withDatabase ""
                        index.put(AppMetaEntity("book:$id",name))
                        name
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { "读取失败 · ${id.toString().take(6)}" }
            }.filterValues { it.isNotBlank() }
        }
    }

    // Called exclusively by the existing confirmed forgotten-password wipe.
    suspend fun resetForLockRecovery(main: LedgerRepository) = withContext(Dispatchers.IO) {
        lock.withLock {
            for(id in bootstrap.bookFiles()) withDatabase(id) { db ->
                db.withTransaction { LedgerRepository(db).resetAllData() }
            }
            selectedDb?.close()
            selectedDb=null
            active.value=null
            main.resetAllData()
        }
    }

    suspend fun create(title: String, encrypted: String? = null, password: String = "") = withContext(Dispatchers.IO) {
        val name = title.trim()
        require(name.length in 1..24)
        val data = encrypted?.let { BackupCrypto.decrypt(it,password) }
        lock.withLock {
            val id = UUID.randomUUID()
            val index = bootstrap.await().metaDao()
            withDatabase(id) { db ->
                db.withTransaction {
                    val repo = LedgerRepository(db)
                    if (data==null) repo.seedIfEmpty() else repo.importBackup(data,replace=true)
                    db.metaDao().put(AppMetaEntity("bookTitle",name))
                }
            }
            index.put(AppMetaEntity("book:$id",name))
            id
        }
    }

    private suspend fun <T> read(id: UUID, block: suspend (LedgerRepository,String) -> T): T = withContext(Dispatchers.IO) {
        lock.withLock {
            require(id in bootstrap.bookFiles())
            withDatabase(id) { db ->
                val title = requireNotNull(db.metaDao().get("bookTitle"))
                block(LedgerRepository(db),title)
            }
        }
    }

    suspend fun page(id: UUID, month: YearMonth) = read(id) { repo,name -> repo.bookPage(name,month) }
    suspend fun export(id: UUID, password: String) = read(id) { repo,_ -> repo.buildEncryptedBackup(password) }
    suspend fun account(id: UUID, name: String, initial: Long) = read(id) { repo,_ ->
        require(name.trim().length in 1..24)
        repo.saveAccount(null,NewAccount(name.trim(),AccountKind.CASH,initial))
    }
    suspend fun budget(id: UUID, month: YearMonth, amount: Long) = read(id) { repo,_ ->
        require(amount>0)
        repo.saveBudget(month,null,amount)
    }
    suspend fun record(id: UUID, input: NewTransaction) = read(id) { repo,_ ->
        require(repo.accountBalances.first().any { it.account.id == input.accountId && !it.account.archived })
        require(repo.categories.first().any { it.id == input.categoryId && it.type == input.type })
        repo.saveTransaction(null,input)
    }
}
