package com.glasspomo.feature.stats.domain.error

import com.glasspomo.core.domain.util.Error

enum class BackupError : Error {
    INVALID_FORMAT,
    UNSUPPORTED_VERSION,
    MALFORMED_DATA,
    FILE_TOO_LARGE,
    STORAGE_READ_FAILED,
    STORAGE_WRITE_FAILED,
    PERSIST_FAILED,
}
