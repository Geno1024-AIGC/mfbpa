package com.geno1024.ai.mfbpa.update

import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * Channel A update flow (RULES/VERSION.md §4 and RULES/IN_APP_UPDATES.md):
 * - checks in `init` and on `recheckIfStale()` (30-minute minimum gap);
 * - single-flight while checking or downloading;
 * - compares `env` of PackageManager's installed `versionName` against the
 *   candidate's `env`, never BuildConfig or `pack`;
 * - `dismissedVersion` suppresses the badge without blocking install on the
 *   update page.
 */
class UpdateViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val checker = UpdateChecker()
    private val downloader = UpdateDownloader()

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val _prerelease = MutableStateFlow(prefs.getBoolean(KEY_PRERELEASE, true))
    val prerelease: StateFlow<Boolean> = _prerelease.asStateFlow()

    private val _mirrorPrefix = MutableStateFlow(prefs.getString(KEY_MIRROR_PREFIX, "") ?: "")
    val mirrorPrefix: StateFlow<String> = _mirrorPrefix.asStateFlow()

    private val _dismissedVersion = MutableStateFlow(prefs.getString(KEY_DISMISSED, "") ?: "")
    val dismissedVersion: StateFlow<String> = _dismissedVersion.asStateFlow()

    private val _installMessage = MutableStateFlow<String?>(null)
    val installMessage: StateFlow<String?> = _installMessage.asStateFlow()

    private val _badgeVisible = MutableStateFlow(false)
    val badgeVisible: StateFlow<Boolean> = _badgeVisible.asStateFlow()

    private var lastCheckWallMs: Long = prefs.getLong(KEY_LAST_CHECK, 0L)

    init {
        refreshBadge()
        check()
    }

    /** Raw installed versionName from PackageManager, for display only. */
    fun installedVersionName(): String? = rawInstalledVersionName()

    private fun rawInstalledVersionName(): String? {
        val ctx = getApplication<Application>()
        return try {
            @Suppress("DEPRECATION")
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }

    private fun installedEnv(): Long? {
        val name = rawInstalledVersionName() ?: return null
        return AppVersion.parse(name)?.env
    }

    fun check() {
        when (_state.value) {
            is UpdateState.Checking, is UpdateState.Downloading -> return
            else -> Unit
        }
        launchCheck()
    }

    /** Entry to the update page; does not re-hit the network within 30 minutes. */
    fun recheckIfStale() {
        when (_state.value) {
            is UpdateState.Checking, is UpdateState.Downloading -> return
            else -> Unit
        }
        val elapsed = System.currentTimeMillis() - lastCheckWallMs
        if (lastCheckWallMs > 0L && elapsed in 0 until STALE_MS) {
            refreshBadge()
            return
        }
        launchCheck()
    }

    private fun launchCheck() {
        val targetPrerelease = _prerelease.value
        _state.value = UpdateState.Checking
        viewModelScope.launch {
            lastCheckWallMs = System.currentTimeMillis()
            prefs.edit().putLong(KEY_LAST_CHECK, lastCheckWallMs).apply()
            try {
                val release = checker.latest(prerelease = targetPrerelease)
                val installed = installedEnv()
                if (installed == null) {
                    _state.value = UpdateState.Failed(UpdateError.VERSION)
                } else if (release.version.env > installed) {
                    _state.value = UpdateState.Available(release)
                } else {
                    _state.value = UpdateState.UpToDate(release)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: UpdateException) {
                _state.value = UpdateState.Failed(e.error)
            } catch (_: Exception) {
                _state.value = UpdateState.Failed(UpdateError.UNREADABLE)
            }
            if (targetPrerelease == _prerelease.value) refreshBadge()
        }
    }

    fun setPrerelease(prerelease: Boolean) {
        if (_prerelease.value == prerelease) return
        _prerelease.value = prerelease
        prefs.edit().putBoolean(KEY_PRERELEASE, prerelease).apply()
        check()
    }

    fun setMirrorPrefix(prefix: String) {
        val trimmed = prefix.trim()
        _mirrorPrefix.value = trimmed
        prefs.edit().putString(KEY_MIRROR_PREFIX, trimmed).apply()
    }

    fun dismissCurrent() {
        val current = _state.value
        if (current is UpdateState.Available) {
            val stamp = current.release.version.stamp
            _dismissedVersion.value = stamp
            prefs.edit().putString(KEY_DISMISSED, stamp).apply()
            refreshBadge()
        }
    }

    fun clearInstallMessage() {
        _installMessage.value = null
    }

    private fun refreshBadge() {
        val s = _state.value
        _badgeVisible.value = s is UpdateState.Available &&
            s.release.version.stamp != _dismissedVersion.value
    }

    fun download() {
        val release = when (val current = _state.value) {
            is UpdateState.Available -> current.release
            is UpdateState.Failed -> current.release ?: return
            is UpdateState.Ready -> return
            is UpdateState.UpToDate -> current.release ?: return
            else -> return
        }
        if (_state.value is UpdateState.Downloading) return
        val mirrors = Mirrors.candidates(_mirrorPrefix.value)
        _state.value = UpdateState.Downloading(release, 0)
        viewModelScope.launch {
            try {
                val dir = File(getApplication<Application>().cacheDir, "update")
                val apk = downloader.download(
                    asset = release.asset,
                    directory = dir,
                    mirrors = mirrors,
                    onProgress = { percent ->
                        if (_state.value is UpdateState.Downloading) {
                            _state.value = UpdateState.Downloading(release, percent)
                        }
                    },
                )
                val needsPerm = !UpdateInstaller.canInstallDirectly(getApplication())
                _state.value = UpdateState.Ready(release, apk, needsPermission = needsPerm)
                refreshBadge()
            } catch (e: CancellationException) {
                throw e
            } catch (e: UpdateException) {
                _state.value = UpdateState.Failed(e.error, release = release)
            } catch (_: Exception) {
                _state.value = UpdateState.Failed(UpdateError.DOWNLOAD, release = release)
            }
        }
    }

    fun installReady() {
        val current = _state.value as? UpdateState.Ready ?: return
        val ctx = getApplication<Application>()
        _state.value = current.copy(needsPermission = false)
        when (UpdateInstaller.install(ctx, current.apk)) {
            InstallOutcome.LAUNCHED -> {
                _installMessage.value = "已调起系统安装器，请在系统界面确认安装。"
            }

            InstallOutcome.NEEDS_PERMISSION -> {
                _state.value = current.copy(needsPermission = true)
                _installMessage.value = "请先允许本应用「安装未知应用」，返回后再点「安装」。"
            }

            InstallOutcome.NO_INSTALLER -> {
                _state.value = current
                _installMessage.value = "设备上没有可处理 APK 的安装应用，或安装包不可读。"
            }
        }
    }

    /** Called when host resumes (e.g. returning from unknown-sources settings). */
    fun onHostResumed() {
        val current = _state.value
        if (current is UpdateState.Ready && current.needsPermission &&
            UpdateInstaller.canInstallDirectly(getApplication())
        ) {
            _state.value = current.copy(needsPermission = false)
            _installMessage.value = "已获得安装权限，点击「安装」继续。"
        }
        refreshBadge()
    }

    companion object {
        private const val PREFS_NAME = "mfbpa_update"
        private const val KEY_PRERELEASE = "prerelease"
        private const val KEY_MIRROR_PREFIX = "mirror_prefix"
        private const val KEY_DISMISSED = "dismissed_version"
        private const val KEY_LAST_CHECK = "last_check_ms"
        private const val STALE_MS = 30L * 60L * 1000L
    }
}
