package com.geno1024.ai.mfbpa.update

import java.io.IOException

enum class UpdateError {
    NETWORK,
    RATE_LIMIT,
    /** Nothing published on the selected channel (or release list not found). */
    NO_RELEASE,
    UNREADABLE,
    /** Version stamp missing/unrecognizable (installed or remote). Never guess. */
    VERSION,
    DOWNLOAD,
}

class UpdateException(
    val error: UpdateError,
    cause: Throwable? = null,
) : IOException(cause)
