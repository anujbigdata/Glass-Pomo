package com.glasspomo.feature.stats.domain.datasource

import com.glasspomo.core.domain.util.EmptyResult
import com.glasspomo.core.domain.util.Result
import com.glasspomo.feature.stats.domain.error.BackupError

interface BackupStorageDataSource {
    suspend fun writeText(uriString: String, content: String): EmptyResult<BackupError>
    suspend fun readText(uriString: String): Result<String, BackupError>
}
