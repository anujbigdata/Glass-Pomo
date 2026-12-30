package com.glasspomo.feature.stats.data

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.glasspomo.core.domain.util.Result
import com.glasspomo.feature.stats.domain.error.BackupError
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

class ContentResolverBackupDataSourceTest {

    @Test
    fun `readUtf8Bounded reads payload within limit`() {
        val payload = "{\"format\":\"glasspomo-backup\",\"version\":1,\"sessions\":[]}"
        val bytes = payload.toByteArray(StandardCharsets.UTF_8)

        val result = ContentResolverBackupDataSource.readUtf8Bounded(
            input = ByteArrayInputStream(bytes),
            maxBytes = bytes.size.toLong(),
        )
        assertThat(result).isEqualTo(Result.Success(payload))
    }

    @Test
    fun `readUtf8Bounded rejects stream exceeding byte limit without OOM`() {
        val bytes = ByteArray(100) { 'a'.code.toByte() }

        val result = ContentResolverBackupDataSource.readUtf8Bounded(
            input = ByteArrayInputStream(bytes),
            maxBytes = 99L,
        )
        assertThat(result).isEqualTo(Result.Error(BackupError.FILE_TOO_LARGE))
    }

    @Test
    fun `readUtf8Bounded reads empty stream cleanly`() {
        val result = ContentResolverBackupDataSource.readUtf8Bounded(
            input = ByteArrayInputStream(ByteArray(0)),
            maxBytes = ContentResolverBackupDataSource.MAX_BACKUP_BYTES,
        )
        assertThat(result).isEqualTo(Result.Success(""))
    }
}
