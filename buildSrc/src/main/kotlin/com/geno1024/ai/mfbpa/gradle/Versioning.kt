package com.geno1024.ai.mfbpa.gradle

import org.gradle.api.Project
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.util.Properties

data class Stamp(val env: String, val pack: String, val sha8: String) {
    val versionName: String get() = "$BASE_VERSION.$env.$pack.$sha8"
    val versionCode: Int get() = (env.toIntOrNull() ?: 0).coerceAtLeast(1)

    companion object {
        /** Only moves when the capability surface changes. */
        const val BASE_VERSION = "0.1"
    }
}

object Versioning {
    private const val NO_HEAD = "00000000"

    /** Exact name: `build` is aggregate, but as a prefix it would hit `buildEnvironment`. */
    private val PACKAGING_EXACT = setOf("build")

    /** Android: every variant produces its APK/AAB via one of these prefixes. */
    private val ANDROID_PACKAGING_PREFIXES = listOf("assemble", "bundle", "package", "install")

    private val JVM_PACKAGING_EXACT = setOf("assemble", "jar", "installDist", "distTar", "distZip")
    private val JVM_PACKAGING_PREFIXES = listOf("shadowJar", "dist", "publish")

    fun stamp(root: File, project: Project) =
        Stamp(env(root), packOf(root, project), sha8(root))

    /** Read-only: no POST; falls back to pending-log estimate when unreachable. */
    fun current(root: File, project: Project) =
        Stamp(env(root), currentPack(root, project), sha8(root))

    fun env(root: File): String =
        git(root, "rev-list", "--count", "HEAD")
            ?: System.getenv("GITHUB_RUN_NUMBER")
            ?: "0"

    fun sha8(root: File): String =
        git(root, "rev-parse", "--short=8", "HEAD") ?: NO_HEAD

    /**
     * Decides at configuration time whether this is a packaging invocation and
     * POSTs before constructing the Stamp. Failures and cancellations count;
     * pure queries, clean, test/check and --dry-run do not (`pack` = 0).
     */
    private fun packOf(root: File, project: Project): String {
        val params = project.gradle.startParameter
        val forced = params.projectProperties["pack.bump"]?.toBoolean()
        if (forced == false) return params.projectProperties["pack.value"] ?: "0"
        if (params.isDryRun) return "0"
        if (params.taskNames.none { requestsPackaging(project, it) }) return "0"
        return report(root, project)
    }

    private fun report(root: File, project: Project): String {
        val state = CountState(root, project.rootProject.name, moduleName(project))
        var known = state.known
        var pending = state.pending

        while (pending > 0) {
            val total = post(root, project) ?: return defer(project, state, known, pending)
            known = total
            pending -= 1
            state.write(known, pending)
        }

        val total = post(root, project)
        if (total != null) {
            state.write(total, 0)
            return total
        }
        return defer(project, state, known, 0)
    }

    private fun defer(project: Project, state: CountState, known: String, pending: Int): String {
        check(System.getenv("GITHUB_ACTIONS") != "true") {
            "build-count service unreachable, and a CI runner cannot replay the count later; " +
                "fix the service or pass -Ppack.bump=false"
        }
        val next = pending + 1
        state.write(known, next)
        project.logger.warn(
            "build-count service unreachable: counted locally as ${known.toLong() + next} " +
                "($next pending), will replay on the next reachable build",
        )
        return (known.toLong() + next).toString()
    }

    private fun currentPack(root: File, project: Project): String {
        fetch(root, project)?.let { return it }
        val state = CountState(root, project.rootProject.name, moduleName(project))
        return (state.known.toLong() + state.pending).toString()
    }

    private fun post(root: File, project: Project): String? {
        val token = setting(root, "BUILD_COUNT_TOKEN")
            ?: error("BUILD_COUNT_TOKEN is required to count a packaging build: set the " +
                "environment variable or put it in ${File(root, "local.properties").path}")
        val connection = (URI("${url(root, project)}/builds").toURL().openConnection() as HttpURLConnection)
            .apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Authorization", "Bearer $token")
            }

        try {
            connection.outputStream.close()
        } catch (_: IOException) {
            return null
        }

        val code = try {
            connection.responseCode
        } catch (e: IOException) {
            throw IllegalStateException(lostResponse(root, project), e)
        }
        if (code != HttpURLConnection.HTTP_CREATED) {
            val body = connection.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
            error("build-count service returned HTTP $code: $body")
        }
        val pack = try {
            connection.inputStream.bufferedReader().use { it.readText() }.trim()
        } catch (e: IOException) {
            throw IllegalStateException(lostResponse(root, project), e)
        }
        require(pack.matches(Regex("\\d+"))) {
            "build-count service returned a non-numeric pack: $pack"
        }
        return pack
    }

    private fun lostResponse(root: File, project: Project) =
        "build-count POST was sent but no response came back; the count may or may not have been " +
            "recorded. Check GET ${url(root, project)} before rebuilding."

    private fun fetch(root: File, project: Project): String? {
        val connection = (URI(url(root, project)).toURL().openConnection() as HttpURLConnection)
            .apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
            }

        val code = try {
            connection.responseCode
        } catch (_: IOException) {
            return null
        }
        // Modules are created implicitly on their first POST; before that a
        // read-only GET gets 404, which simply means zero builds so far.
        if (code == HttpURLConnection.HTTP_NOT_FOUND) return "0"
        if (code != HttpURLConnection.HTTP_OK) {
            val body = connection.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
            error("build-count service returned HTTP $code: $body")
        }
        val json = try {
            connection.inputStream.bufferedReader().use { it.readText() }
        } catch (_: IOException) {
            return null
        }
        return Regex("\"total\"\\s*:\\s*(\\d+)").find(json)?.groupValues?.get(1)
            ?: error("build-count service returned no total: $json")
    }

    private fun url(root: File, project: Project): String {
        val base = setting(root, "BUILD_COUNT_URL")
            ?: error(
                "BUILD_COUNT_URL is required to count a packaging build: set the " +
                    "environment variable or put it in ${File(root, "local.properties").path}",
            )
        return "$base/projects/${segment(project.rootProject.name)}" +
            "/modules/${segment(moduleName(project))}"
    }

    private fun setting(root: File, key: String): String? =
        System.getenv(key)?.takeIf { it.isNotBlank() } ?: localProperty(root, key)

    private fun localProperty(root: File, key: String): String? {
        val file = File(root, "local.properties")
        if (!file.isFile) return null
        val properties = Properties()
        try {
            file.inputStream().use { properties.load(it) }
        } catch (e: IOException) {
            error("cannot read ${file.path}: ${e.message}")
        }
        return properties.getProperty(key)?.takeIf { it.isNotBlank() }
    }

    private fun moduleName(project: Project): String =
        project.path.removePrefix(":").replace(':', '.').ifEmpty { project.name }

    private fun segment(value: String): String {
        require(value.matches(Regex("[A-Za-z0-9._-]{1,64}"))) {
            "build-count segment must match [A-Za-z0-9._-]{1,64}: $value"
        }
        return value
    }

    private fun requestsPackaging(project: Project, taskName: String): Boolean {
        val name = taskName.substringAfterLast(':')
        if (!packagesAnything(project, name)) return false
        if (!taskName.contains(':')) return true
        val path = taskName.removePrefix(":")
        val owner = if (path.contains(':')) ":" + path.substringBeforeLast(':') else ":"
        return owner == project.path
    }

    private fun packagesAnything(project: Project, name: String): Boolean {
        if (name in PACKAGING_EXACT) return true
        val android = project.plugins.hasPlugin("com.android.application") ||
            project.plugins.hasPlugin("com.android.library")
        return if (android) {
            ANDROID_PACKAGING_PREFIXES.any(name::startsWith)
        } else {
            name in JVM_PACKAGING_EXACT || JVM_PACKAGING_PREFIXES.any(name::startsWith)
        }
    }

    private fun git(root: File, vararg args: String): String? = try {
        val p = ProcessBuilder(listOf("git", "-C", root.absolutePath) + args).start()
        val out = p.inputStream.bufferedReader().readText().trim()
        if (p.waitFor() == 0 && out.isNotEmpty()) out else null
    } catch (_: Exception) {
        null
    }
}

private class CountState(root: File, project: String, module: String) {
    private val file = File(File(root, ".gradle/build-count/$project"), "$module.state")

    val known: String
    val pending: Int

    init {
        val fields = if (file.isFile) {
            file.readText().trim().split(' ').filter { it.isNotEmpty() }
        } else {
            emptyList()
        }
        known = fields.getOrNull(0)?.takeIf { it.matches(Regex("\\d+")) } ?: "0"
        pending = fields.getOrNull(1)?.toIntOrNull() ?: 0
    }

    fun write(known: String, pending: Int) {
        file.parentFile.mkdirs()
        file.writeText("$known $pending\n")
    }
}
