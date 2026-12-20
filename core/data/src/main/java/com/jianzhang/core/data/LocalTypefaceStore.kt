package com.jianzhang.core.data

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import javax.inject.Inject
import javax.inject.Singleton

internal const val PERSONAL_TYPEFACE_DIRECTORY = "fonts"
internal const val PERSONAL_TYPEFACE_FILENAME = "private_default.otf"

/** Imported fonts stay private and take precedence over an optional personal-build asset. */
@Singleton
class LocalTypefaceStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val mutex = Mutex()
    private val directory get() = File(context.noBackupFilesDir, "typefaces")
    private val installed get() = File(directory, "local.sfnt")
    private var loaded = false
    private val _typeface = MutableStateFlow<Typeface?>(null)
    val typeface = _typeface.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (loaded) return@withLock
            val file = installed
            val local = if (file.isFile && file.length() in 12L..MAX_LOCAL_FONT_BYTES.toLong()) {
                runCatching { Typeface.Builder(file).build() }.getOrNull()
            } else null
            _typeface.value = local ?: runCatching {
                Typeface.Builder(context.assets, "$PERSONAL_TYPEFACE_DIRECTORY/$PERSONAL_TYPEFACE_FILENAME").build()
            }.getOrNull()
            loaded = true
        }
    }

    suspend fun importFont(uri: Uri) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val dir = directory
            if (!dir.isDirectory && !dir.mkdirs()) throw IOException("无法打开本地字体目录。")
            val pending = File.createTempFile("import-", ".tmp", dir)
            try {
                val input = context.contentResolver.openInputStream(uri) ?: throw IOException("无法打开所选字体文件。")
                input.use { stream ->
                    pending.outputStream().buffered().use { output ->
                        copySfntFont(stream, output, checkpoint = { ensureActive() })
                    }
                }
                val face = runCatching { Typeface.Builder(pending).build() }.getOrNull()
                    ?: throw IllegalArgumentException("该字体无法由 Android 读取，请选用有效的 TTF 或 OTF 文件。")
                ensureActive()
                // Never replace the previous font until validation and the full copy have succeeded.
                Files.move(pending.toPath(), installed.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
                _typeface.value = face
                loaded = true
            } finally {
                pending.delete()
            }
        }
    }
}
