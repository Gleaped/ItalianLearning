import java.io.File
import java.net.URI
import java.security.MessageDigest
import javax.inject.Inject
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// sherpa-onnx (Apache 2.0) runs the optional Parakeet recogniser. Its prebuilt Android libraries are
// fetched from the pinned upstream release, checked against a hash, and packaged for arm64 only.
abstract class FetchSherpaOnnx : DefaultTask() {
    @get:Input abstract val url: Property<String>
    @get:Input abstract val sha256: Property<String>
    @get:OutputDirectory abstract val outputDir: DirectoryProperty
    @get:Internal abstract val archive: RegularFileProperty
    @get:Inject abstract val archives: ArchiveOperations
    @get:Inject abstract val files: FileSystemOperations

    @TaskAction
    fun fetch() {
        val tarball = archive.get().asFile
        fun digest(f: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            f.inputStream().use { input ->
                val buffer = ByteArray(1 shl 16)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    md.update(buffer, 0, n)
                }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
        if (!tarball.isFile || digest(tarball) != sha256.get()) {
            tarball.parentFile.mkdirs()
            URI(url.get()).toURL().openStream().use { input -> tarball.outputStream().use { input.copyTo(it) } }
            val got = digest(tarball)
            check(got == sha256.get()) { "sherpa-onnx download has SHA-256 $got, expected ${sha256.get()}" }
        }
        files.sync {
            from(archives.tarTree(archives.bzip2(tarball))) {
                include("**/arm64-v8a/libonnxruntime.so", "**/arm64-v8a/libsherpa-onnx-jni.so")
                eachFile { path = "arm64-v8a/$name" }
                includeEmptyDirs = false
            }
            into(outputDir)
        }
    }
}

val sherpaOnnxVersion = "2.0.4"
val fetchSherpaOnnx = tasks.register<FetchSherpaOnnx>("fetchSherpaOnnx") {
    url.set("https://github.com/k2-fsa/sherpa-onnx/releases/download/v$sherpaOnnxVersion/sherpa-onnx-v$sherpaOnnxVersion-android.tar.bz2")
    sha256.set("f173fd0253aba5a2258816a72dc2789e34f9a7ac27d29994e347adb9bdfe7305")
    archive.set(layout.buildDirectory.file("sherpa-onnx/sherpa-onnx-v$sherpaOnnxVersion-android.tar.bz2"))
    outputDir.set(layout.buildDirectory.dir("sherpa-onnx/jniLibs"))
}

// CI passes GITHUB_RUN_NUMBER; local builds fall back to 1.
val runNumber: Int = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1

android {
    namespace = "com.gleaped.italianlearning"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.gleaped.italianlearning"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = runNumber
        versionName = "0.1.$runNumber"

        // Whisper and Parakeet (optional on-device recognisers) are native code. 64-bit ARM covers every
        // current phone; other ABIs simply do without them.
        ndk {
            abiFilters += setOf("arm64-v8a")
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }

    // Release signing key comes from the environment (GitHub secrets in CI), never
    // from the repo. Without it the release APK is built unsigned.
    val keystorePath = System.getenv("ITALIANO_KEYSTORE_PATH")
    val keystorePassword = System.getenv("ITALIANO_KEYSTORE_PASSWORD")
    val hasSigningKey = !keystorePath.isNullOrBlank() && !keystorePassword.isNullOrBlank() &&
        file(keystorePath).exists()

    signingConfigs {
        if (hasSigningKey) {
            create("sideload") {
                storeFile = file(keystorePath!!)
                storePassword = keystorePassword
                keyAlias = System.getenv("ITALIANO_KEY_ALIAS") ?: "italiano"
                keyPassword = System.getenv("ITALIANO_KEY_PASSWORD") ?: keystorePassword
            }
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasSigningKey) signingConfig = signingConfigs.getByName("sideload")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        getByName("debug") {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        // The screen tour (ScreenTourTest) runs the real app under Robolectric and needs its assets.
        unitTests.isIncludeAndroidResources = true
        unitTests.all { test ->
            // The tour is slow and only for looking at the UI: it runs with -Pscreenshots=<dir> alone.
            val dir = project.findProperty("screenshots") as String?
            if (dir == null) {
                test.filter.excludeTestsMatching("*ScreenTourTest")
            } else {
                test.systemProperty("screenshots.dir", dir)
                test.systemProperty("screenshots.theme", (project.findProperty("screenshotsTheme") as String?) ?: "light")
                test.filter.includeTestsMatching("*ScreenTourTest")
                test.maxHeapSize = "3g"
            }
        }
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        checkDependencies = false
        // Version-bump nags are not actionable in CI.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }

    sourceSets {
        getByName("main") {
            // Filled by fetchSherpaOnnx, which preBuild depends on.
            jniLibs.directories.add(layout.buildDirectory.dir("sherpa-onnx/jniLibs").get().asFile.path)
        }
    }

    packaging {
        resources {
            excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/*.kotlin_module")
        }
    }
}

tasks.named("preBuild") { dependsOn(fetchSherpaOnnx) }

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.generateKotlin", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    // Streams the Parakeet model's .tar.bz2 straight to disk while downloading.
    implementation(libs.commons.compress)
    // LiteRT-LM (Apache 2.0) runs the optional language model of "Quattro chiacchiere" on the phone.
    implementation(libs.litertlm.android)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
