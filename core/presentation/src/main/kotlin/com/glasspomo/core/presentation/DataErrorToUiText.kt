package com.glasspomo.core.presentation

import com.glasspomo.core.domain.util.DataError

fun DataError.toUiText(): UiText = when (this) {
    DataError.Local.DISK_FULL -> UiText.StringResource(R.string.error_local_disk_full)
    DataError.Local.NOT_FOUND -> UiText.StringResource(R.string.error_local_not_found)
    DataError.Local.UNKNOWN -> UiText.StringResource(R.string.error_local_unknown)
}
