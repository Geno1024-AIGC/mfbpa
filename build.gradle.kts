plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
}

/**
 * Read-only inspection of the stamp. Uses Versioning.current, which only GETs
 * the build-count total and never POSTs or bumps a counter. Releases must still
 * read the stamp out of the built APK (aapt2 dump badging), never from here.
 */
tasks.register("printVersionName") {
    val root = rootDir
    val app = project(":app")
    doLast {
        println(com.geno1024.ai.mfbpa.gradle.Versioning.current(root, app).versionName)
    }
}
