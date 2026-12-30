package com.geno1024.ai.mfbpa.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Streams an APK into `cacheDir/update/`. Only file transfers use mirrors;
 * the candidate list must come from `Mirrors.candidates(selected)`.
 *
 * Writes `<name>.part` first and promotes it with an atomic move only after the
 * length and ZIP header pass; failed sources delete their `.part` and move on
 * to the next mirror.
 */
class UpdateDownloader(
    private val userAgent: String = UpdateChecker.USER_AGENT,
) {
    private val safeNamePattern = Regex("""[A-Za-z0-9._-]+\.apk""")
    private val fallbackName = "mfbpa-update.apk"

    /** Allow-list: only [A-Za-z0-9._-], length <= 128, `.apk` suffix. */
    internal fun safeAssetName(raw: String): String =
        raw.takeIf {
            it.length <= 128 && it.isNotBlank() && safeNamePattern.matches(it)
        } ?: fallbackName

    suspend fun download(
        asset: ReleaseAsset,
        directory: File,
        mirrors: List<Mirror>,
        onProgress: (percent: Int) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        directory.mkdirs()
        // Keep the cache tidy so old rolling APKs and dead .part files never pile up.
        directory.listFiles()?.forEach { old ->
            if (old.name.endsWith(".part") || old.name.endsWith(".apk")) old.delete()
        }

        val payload = asset.copy(name = safeAssetName(asset.name))
        val candidates = mirrors.distinctBy { it.prefix.trimEnd('/') }.ifEmpty { listOf(Mirrors.DIRECT) }
        var failure: Throwable? = null
        for (mirror in candidates) {
            try {
                return@withContext fetch(mirror.wrap(payload.downloadUrl), payload, directory, onProgress)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = e
            }
        }
        throw failure as? UpdateException ?: UpdateException(UpdateError.DOWNLOAD, failure)
    }

    private fun fetch(
        url: String,
        asset: ReleaseAsset,
        directory: File,
        onProgress: (Int) -> Unit,
    ): File {
        val target = File(directory, asset.name)
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept", "application/octet-stream")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw UpdateException(UpdateError.DOWNLOAD)
            // API assets[].size is authoritative; mirror Content-Length only fills
            // in for progress when the API omitted size.
            val expected = if (asset.sizeBytes > 0) asset.sizeBytes else connection.contentLengthLong
            connection.inputStream.use { input ->
                return writeAtomically(input, target, expected, onProgress)
            }
        } catch (e: UpdateException) {
            throw e
        } catch (e: IOException) {
            throw UpdateException(UpdateError.DOWNLOAD, e)
        } finally {
            connection.disconnect()
        }
    }

    internal fun writeAtomically(
        input: InputStream,
        target: File,
        expectedBytes: Long,
        onProgress: (percent: Int) -> Unit,
    ): File {
        target.parentFile?.mkdirs()
        val partial = File(target.parentFile, target.name + ".part")
        partial.delete()
        try {
            var copied = 0L
            var reported = -1
            partial.outputStream().buffered().use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    copied += read
                    if (expectedBytes > 0) {
                        val percent = (copied * 100 / expectedBytes).toInt().coerceIn(0, 99)
                        if (percent != reported) {
                            reported = percent
                            onProgress(percent)
                        }
                    }
                }
            }
            // Non-empty check when API gave no size and mirror gave no length.
            if (copied <= 0L) throw UpdateException(UpdateError.DOWNLOAD)
            if (expectedBytes > 0L && copied != expectedBytes) {
                throw UpdateException(UpdateError.DOWNLOAD)
            }
            if (!isZip(partial)) throw UpdateException(UpdateError.DOWNLOAD)
            atomicReplace(partial, target)
        } catch (e: UpdateException) {
            partial.delete()
            throw e
        } catch (e: Exception) {
            partial.delete()
            throw UpdateException(UpdateError.DOWNLOAD, e)
        }
        onProgress(100)
        return target
    }

    private fun atomicReplace(source: File, target: File) {
        try {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } catch (e: IOException) {
            throw UpdateException(UpdateError.DOWNLOAD, e)
        }
    }

    private fun isZip(file: File): Boolean = runCatching {
        file.inputStream().use { stream ->
            val header = ByteArray(2)
            stream.read(header) == 2 && header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte()
        }
    }.getOrDefault(false)
}
