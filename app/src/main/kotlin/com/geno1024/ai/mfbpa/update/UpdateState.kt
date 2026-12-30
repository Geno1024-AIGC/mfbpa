package com.geno1024.ai.mfbpa.update

import java.io.File

/** Explicitly separate UI states; failures are never silent. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState

    data class UpToDate(val release: ReleaseInfo?) : UpdateState
    data class Available(val release: ReleaseInfo) : UpdateState

    data class Downloading(val release: ReleaseInfo, val percent: Int) : UpdateState

    data class Ready(
        val release: ReleaseInfo,
        val apk: File,
        val needsPermission: Boolean = false,
    ) : UpdateState

    data class Failed(
        val error: UpdateError,
        /** Non-null when a specific release's download failed, enabling retry. */
        val release: ReleaseInfo? = null,
    ) : UpdateState
}
