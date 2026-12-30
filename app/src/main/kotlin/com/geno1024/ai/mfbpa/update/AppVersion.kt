package com.geno1024.ai.mfbpa.update

/**
 * Five-segment build stamp `<major>.<minor>.<env>.<pack>.<sha8>` from
 * `RULES/VERSION.md`.
 *
 * Only `env` orders (`compareTo`). `base` is matched as text (`\d+\.\d+`), never
 * pinned to `0.1`, and `pack` / `sha8` never vote on whether an update exists.
 */
data class AppVersion(
    val base: String,
    val env: Long,
    val pack: Long,
    val sha8: String,
) : Comparable<AppVersion> {

    val stamp: String get() = "$base.$env.$pack.$sha8"

    override fun compareTo(other: AppVersion): Int = env.compareTo(other.env)

    override fun equals(other: Any?): Boolean =
        other is AppVersion && env == other.env

    override fun hashCode(): Int = env.hashCode()

    companion object {
        /** Fixed shape from RULES/VERSION.md §3. */
        private val STAMP = Regex("""(\d+\.\d+)\.(\d+)\.(\d+)\.([0-9a-fA-F]{8})""")

        /**
         * Finds a stamp anywhere in [raw] (release title, tag or APK file name,
         * optionally followed by `-debug`). Returns null when nothing matches.
         */
        fun parse(raw: String): AppVersion? {
            val match = STAMP.find(raw) ?: return null
            val base = match.groupValues[1]
            val env = match.groupValues[2].toLongOrNull() ?: return null
            val pack = match.groupValues[3].toLongOrNull() ?: return null
            val sha8 = match.groupValues[4].lowercase()
            return AppVersion(base = base, env = env, pack = pack, sha8 = sha8)
        }
    }
}
