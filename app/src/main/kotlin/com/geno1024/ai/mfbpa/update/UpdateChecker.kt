package com.geno1024.ai.mfbpa.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Reads release metadata exclusively from GitHub's API (never through mirrors).
 * Candidates are ordered by `env` alone; equal `env` is the same build.
 */
class UpdateChecker(
    private val endpoint: String = RELEASES_URL,
) {
    suspend fun latest(prerelease: Boolean = true): ReleaseInfo = withContext(Dispatchers.IO) {
        fetch(prerelease)
    }

    private fun fetch(prerelease: Boolean): ReleaseInfo {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        }
        try {
            val code = try {
                connection.responseCode
            } catch (e: IOException) {
                throw UpdateException(UpdateError.NETWORK, e)
            }
            return when (code) {
                HttpURLConnection.HTTP_OK -> {
                    val body = try {
                        connection.inputStream.bufferedReader().use { it.readText() }
                    } catch (e: IOException) {
                        throw UpdateException(UpdateError.NETWORK, e)
                    }
                    val candidates = ReleaseInfo.parseList(body, prerelease)
                    if (candidates.isEmpty()) throw UpdateException(UpdateError.NO_RELEASE)
                    candidates.maxBy { it.version.env }
                }

                HttpURLConnection.HTTP_NOT_FOUND -> throw UpdateException(UpdateError.NO_RELEASE)
                403, 429 -> throw UpdateException(UpdateError.RATE_LIMIT)
                in 500..599 -> throw UpdateException(UpdateError.NETWORK)
                else -> throw UpdateException(UpdateError.UNREADABLE)
            }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val USER_AGENT = "mfbpa-block-party (https://github.com/Geno1024-AIGC/mfbpa)"
        const val RELEASES_URL =
            "https://api.github.com/repos/Geno1024-AIGC/mfbpa/releases?per_page=30"
    }
}
