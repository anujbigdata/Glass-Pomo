package com.glasspomo.feature.stats.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.glasspomo.core.domain.util.EmptyResult
import com.glasspomo.core.domain.util.Result
import com.glasspomo.feature.stats.domain.datasource.BackupStorageDataSource
import com.glasspomo.feature.stats.domain.error.BackupError
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedWriter
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import kotlin.coroutines.coroutineContext

class ContentResolverBackupDataSource(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BackupStorageDataSource {

    override suspend fun writeText(uriString: String, content: String): EmptyResult<BackupError> =
        withContext(ioDispatcher) {
            try {
                val uri = Uri.parse(uriString)
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: return@withContext Result.Error(BackupError.STORAGE_WRITE_FAILED)
                stream.use { output ->
                    BufferedWriter(OutputStreamWriter(output, StandardCharsets.UTF_8)).use { writer ->
                        writer.write(content)
                    }
                }
                Result.Success(Unit)
            } catch (e: Exception) {
                coroutineContext.ensureActive()
                Result.Error(BackupError.STORAGE_WRITE_FAILED)
            }
        }

    override suspend fun readText(uriString: String): Result<String, BackupError> =
        withContext(ioDispatcher) {
            try {
                val uri = Uri.parse(uriString)
                val declaredSize = queryDeclaredSize(uri)
                if (declaredSize != null && declaredSize > MAX_BACKUP_BYTES) {
                    return@withContext Result.Error(BackupError.FILE_TOO_LARGE)
                }
                val initialCapacity = declaredSize
                    ?.coerceIn(BUFFER_BYTES.toLong(), MAX_BACKUP_BYTES)
                    ?.toInt()
                    ?: BUFFER_BYTES
                val stream = context.contentResolver.openInputStream(uri)
                    ?: return@withContext Result.Error(BackupError.STORAGE_READ_FAILED)
                val activeContext = coroutineContext
                stream.use { input ->
                    readUtf8Bounded(
                        input = input,
                        maxBytes = MAX_BACKUP_BYTES,
                        initialCapacity = initialCapacity,
                        onChunk = { activeContext.ensureActive() },
                    )
                }
            } catch (e: Exception) {
                coroutineContext.ensureActive()
                Result.Error(BackupError.STORAGE_READ_FAILED)
            }
        }

    private fun queryDeclaredSize(uri: Uri): Long? {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                val colIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (colIndex >= 0 && cursor.moveToFirst() && !cursor.isNull(colIndex)) {
                    cursor.getLong(colIndex)
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    internal companion object {
        const val MAX_BACKUP_BYTES = 50L * 1024L * 1024L
        private const val BUFFER_BYTES = 8 * 1024

        /**
         * Reads UTF-8 text from [input] without exceeding [maxBytes], avoiding OOM on
         * arbitrarily large documents opened via Storage Access Framework.
         */
        fun readUtf8Bounded(
            input: InputStream,
            maxBytes: Long,
            initialCapacity: Int = BUFFER_BYTES,
            onChunk: () -> Unit = {},
        ): Result<String, BackupError> {
            val out = ByteArrayOutputStream(initialCapacity.coerceAtLeast(BUFFER_BYTES))
            val buffer = ByteArray(BUFFER_BYTES)
            var total = 0L
            while (true) {
                onChunk()
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) {
                    return Result.Error(BackupError.FILE_TOO_LARGE)
                }
                out.write(buffer, 0, read)
            }
            return Result.Success(out.toString(StandardCharsets.UTF_8.name()))
        }
    }
}
