package com.glasspomo.feature.stats.presentation

import com.glasspomo.core.presentation.UiText
import com.glasspomo.feature.stats.domain.error.BackupError

fun BackupError.toUiText(): UiText = when (this) {
    BackupError.INVALID_FORMAT -> UiText.StringResource(R.string.error_backup_invalid_format)
    BackupError.UNSUPPORTED_VERSION -> UiText.StringResource(R.string.error_backup_unsupported_version)
    BackupError.MALFORMED_DATA -> UiText.StringResource(R.string.error_backup_malformed_data)
    BackupError.FILE_TOO_LARGE -> UiText.StringResource(R.string.error_backup_file_too_large)
    BackupError.STORAGE_READ_FAILED -> UiText.StringResource(R.string.error_backup_read_failed)
    BackupError.STORAGE_WRITE_FAILED -> UiText.StringResource(R.string.error_backup_write_failed)
    BackupError.PERSIST_FAILED -> UiText.StringResource(R.string.error_backup_persist_failed)
}
