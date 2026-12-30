package com.geno1024.ai.mfbpa.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import java.io.File

enum class InstallOutcome {
    /** System installer screen was opened. */
    LAUNCHED,

    /** User must grant "install unknown apps" first; sent to that settings page. */
    NEEDS_PERMISSION,

    /** No app on the device could open an APK, or the APK is missing/unreadable. */
    NO_INSTALLER,
}

object UpdateInstaller {
    private const val APK_TYPE = "application/vnd.android.package-archive"

    fun canInstallDirectly(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun openPermissionSettings(context: Context): Boolean {
        val perApp = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            "package:${context.packageName}".toUri(),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(perApp) }.isSuccess) return true
        return runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.isSuccess
    }

    fun install(context: Context, apk: File): InstallOutcome {
        if (!apk.isFile || apk.length() == 0L) return InstallOutcome.NO_INSTALLER

        if (!context.packageManager.canRequestPackageInstalls()) {
            return if (openPermissionSettings(context)) {
                InstallOutcome.NEEDS_PERMISSION
            } else {
                InstallOutcome.NO_INSTALLER
            }
        }

        val uri = try {
            FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        } catch (_: IllegalArgumentException) {
            return InstallOutcome.NO_INSTALLER
        }

        // ACTION_VIEW first, ACTION_INSTALL_PACKAGE fallback for OEM installers.
        val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, APK_TYPE)
        val fallback = @Suppress("DEPRECATION")
        Intent(Intent.ACTION_INSTALL_PACKAGE).setDataAndType(uri, APK_TYPE)
        for (intent in listOf(view, fallback)) {
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
                return InstallOutcome.LAUNCHED
            } catch (_: ActivityNotFoundException) {
                // Try next action.
            } catch (_: SecurityException) {
                // Try next action.
            }
        }
        return InstallOutcome.NO_INSTALLER
    }
}
