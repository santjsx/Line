import java.security.KeyStore
import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

val releaseStorePath = providers.environmentVariable("AURA_RELEASE_KEYSTORE").orNull?.trim()?.takeIf { it.isNotEmpty() }
val releaseStorePassword = providers.environmentVariable("AURA_RELEASE_STORE_PASSWORD").orNull
val releaseKeyAlias = providers.environmentVariable("AURA_RELEASE_KEY_ALIAS").orNull?.trim()?.takeIf { it.isNotEmpty() }
val releaseKeyPassword = providers.environmentVariable("AURA_RELEASE_KEY_PASSWORD").orNull
val resolvedReleaseStoreFile = releaseStorePath?.let { path ->
    File(path).takeIf { it.isAbsolute } ?: rootProject.file(path)
}
val hasCompleteReleaseSigning =
    resolvedReleaseStoreFile != null &&
        !releaseStorePassword.isNullOrEmpty() &&
        releaseKeyAlias != null &&
        !releaseKeyPassword.isNullOrEmpty()

android {
    namespace = "com.aura.phone"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aura.phone"
        minSdk = 29
        targetSdk = 36
        versionCode = 49
        versionName = "1.0.16"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    base {
        archivesName.set("line-${defaultConfig.versionName}")
    }

    signingConfigs {
        if (hasCompleteReleaseSigning) {
            create("release") {
                storeFile = resolvedReleaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.findByName("release")
        }
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi"
        )
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    packaging {
        resources {
            // Java 9 OSGi metadata from FreeMarker and JSpecify is unused on Android.
            excludes += "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/LICENSE.md"
            excludes += "META-INF/LICENSE-notice.md"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    // Share the FlowRow API between the app and its independently compiled test APK.
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.text.google.fonts)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    // Only VisualVerificationCaptureTest needs the extended icon set. Keep its
    // dex out of the app Android must load for a cold incoming call.
    androidTestImplementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.libphonenumber)
    implementation(libs.ezvcard)
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.mockk)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.foundation)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

tasks.register("generateReleaseUpdateManifest") {
    group = "publishing"
    description = "Writes reproducible update-manifest.json beside the signed release APK."
    val appId = android.defaultConfig.applicationId ?: "com.aura.phone"
    val verCode = android.defaultConfig.versionCode ?: 1
    val verName = android.defaultConfig.versionName ?: "1.0.0"
    val minSdkVer = android.defaultConfig.minSdk ?: 29
    val apkDir = layout.buildDirectory.dir("outputs/apk/release")
    inputs.property("appId", appId)
    inputs.property("verCode", verCode)
    inputs.property("verName", verName)
    inputs.property("minSdkVer", minSdkVer)
    outputs.file(layout.buildDirectory.file("outputs/apk/release/update-manifest.json"))
    doLast {
        val dir = apkDir.get().asFile
        val builtApk = dir.listFiles()?.firstOrNull {
            it.isFile && it.name.endsWith("-release.apk", ignoreCase = true) && !it.name.contains("unsigned", ignoreCase = true)
        } ?: dir.listFiles()?.firstOrNull {
            it.isFile && it.name.endsWith(".apk") && !it.name.contains("unsigned", ignoreCase = true) && !it.name.startsWith("Line-v")
        }
        val publicApkName = "Line-v$verName.apk"
        val apkFile = if (builtApk != null && builtApk.exists()) {
            val named = File(dir, publicApkName)
            if (builtApk.absolutePath != named.absolutePath) {
                builtApk.copyTo(named, overwrite = true)
            }
            named
        } else {
            null
        }
        if (apkFile == null || !apkFile.exists()) {
            throw GradleException(
                "No signed release APK found in ${dir.absolutePath}. Configure AURA_RELEASE_* env vars and run assembleRelease."
            )
        }
        val expectedCertSha = project.findProperty("auraReleaseCertSha256")?.toString()?.trim()?.lowercase()
        if (!expectedCertSha.isNullOrBlank() && hasCompleteReleaseSigning && resolvedReleaseStoreFile != null) {
            val ks = KeyStore.getInstance(resolvedReleaseStoreFile, releaseStorePassword!!.toCharArray())
            val cert = ks.getCertificate(releaseKeyAlias)
                ?: throw GradleException("Release alias '$releaseKeyAlias' not found in ${resolvedReleaseStoreFile.name}.")
            val certSha = MessageDigest.getInstance("SHA-256").digest(cert.encoded).joinToString("") { "%02x".format(it) }
            if (certSha != expectedCertSha) {
                throw GradleException(
                    "Release signing certificate SHA-256 ($certSha) does not match expected auraReleaseCertSha256 ($expectedCertSha)."
                )
            }
        }
        val digest = MessageDigest.getInstance("SHA-256")
        apkFile.inputStream().use { input ->
            val buf = ByteArray(32 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        val shaHex = digest.digest().joinToString("") { "%02x".format(it) }
        val manifestFile = File(dir, "update-manifest.json")
        manifestFile.writeText(
            """
            {
              "schemaVersion": 1,
              "packageName": "$appId",
              "versionCode": $verCode,
              "versionName": "$verName",
              "minSdk": $minSdkVer,
              "abi": "universal",
              "assetName": "${apkFile.name}",
              "sizeBytes": ${apkFile.length()},
              "sha256": "$shaHex"
            }
            """.trimIndent() + "\n"
        )
    }
}

gradle.taskGraph.whenReady {
    val releaseTasks = allTasks.filter {
        it.name in setOf("packageRelease", "assembleRelease", "bundleRelease", "generateReleaseUpdateManifest")
    }
    if (releaseTasks.isNotEmpty()) {
        if (!hasCompleteReleaseSigning) {
            throw GradleException(
                "Release signing is not configured. Set AURA_RELEASE_KEYSTORE, " +
                    "AURA_RELEASE_STORE_PASSWORD, AURA_RELEASE_KEY_ALIAS, and AURA_RELEASE_KEY_PASSWORD " +
                    "(debug keystore fallback is disabled for release builds)."
            )
        }
        if (resolvedReleaseStoreFile?.isFile != true) {
            throw GradleException(
                "AURA_RELEASE_KEYSTORE file does not exist: ${resolvedReleaseStoreFile?.absolutePath}"
            )
        }
    }
}

tasks.configureEach {
    if (name == "assembleRelease") {
        finalizedBy("generateReleaseUpdateManifest")
    }
}
