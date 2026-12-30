import com.geno1024.ai.mfbpa.gradle.Versioning
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

// RULES/VERSION.md: pack is POSTed at configuration time before stamp() returns.
val stamp = Versioning.stamp(rootDir, project)

android {
    namespace = "com.geno1024.ai.mfbpa"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.geno1024.ai.mfbpa"
        minSdk = 26
        targetSdk = 37
        versionCode = stamp.versionCode
        versionName = stamp.versionName
        vectorDrawables.useSupportLibrary = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // RULES/KEYSTORE.md: environment first, then git-ignored local.properties.
    val signingProps = Properties().apply {
        val file = rootProject.file("local.properties")
        if (file.exists()) file.inputStream().use { load(it) }
    }
    fun signingSecret(property: String, env: String): String? =
        System.getenv(env)?.takeIf { it.isNotBlank() }
            ?: signingProps.getProperty(property)?.takeIf { it.isNotBlank() }

    val signingStoreFile = signingSecret("keystore.storeFile", "KEYSTORE_STORE_FILE")
        ?: signingProps.getProperty("keystore.file")?.takeIf { it.isNotBlank() }
    val signingStorePassword = signingSecret("keystore.storePassword", "KEYSTORE_STORE_PASSWORD")

    val wantsRelease = gradle.startParameter.taskNames.any { raw ->
        val task = raw.substringAfterLast(':')
        setOf("assemble", "bundle", "package", "install").any {
            task.startsWith(it, ignoreCase = true)
        } && task.contains("Release", ignoreCase = true)
    }
    if (wantsRelease) {
        require(signingStoreFile != null) {
            "KEYSTORE_STORE_FILE / keystore.storeFile is required for a release build (RULES/KEYSTORE.md)"
        }
        require(signingStorePassword != null) {
            "KEYSTORE_STORE_PASSWORD / keystore.storePassword is required for a release build"
        }
    }

    signingConfigs {
        if (signingStoreFile != null && signingStorePassword != null) {
            create("release") {
                storeFile = rootProject.file(signingStoreFile)
                storePassword = signingStorePassword
                keyPassword = signingSecret("keystore.keyPassword", "KEYSTORE_KEY_PASSWORD")
                    ?: signingStorePassword
                keyAlias = signingSecret("keystore.keyAlias", "KEYSTORE_KEY_ALIAS") ?: "geno"
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
            )
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
