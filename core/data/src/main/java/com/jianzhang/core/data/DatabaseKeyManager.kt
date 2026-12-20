package com.jianzhang.core.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.secretDataStore by preferencesDataStore(name = "jianzhang-secrets")

class DatabaseKeyManager(
    private val context: Context,
    private val secretStore: SecretStore,
) {
    private val key = stringPreferencesKey("database_passphrase")

    suspend fun passphrase(): ByteArray {
        val stored = context.secretDataStore.data.first()[key]
        if (stored != null) {
            return runCatching { secretStore.decrypt(stored, DB_ALIAS) }
                .getOrElse { throw IllegalStateException("数据库密钥无法解密，已停止启动以保护本地数据", it) }
        }
        // Never replace missing key material when encrypted files already exist.
        requireNewStore(context)
        val generated = secretStore.randomBytes(32)
        context.secretDataStore.edit { it[key] = secretStore.encrypt(generated, DB_ALIAS) }
        return generated
    }

    companion object {
        internal fun requireNewStore(context: Context) {
            val main = context.getDatabasePath(com.jianzhang.core.database.AppDatabase.NAME)
            val hasBooks = context.databaseList().any { file ->
                file.startsWith("book-") && file.endsWith(".db") &&
                    runCatching { java.util.UUID.fromString(file.removePrefix("book-").removeSuffix(".db")) }.isSuccess
            }
            check(!main.exists() && !hasBooks) {
                "检测到已有加密账本，但未找到原数据库密钥。已停止初始化，请保留应用数据与备份。"
            }
        }

        private const val DB_ALIAS = "jianzhang.database.key.v1"
    }
}