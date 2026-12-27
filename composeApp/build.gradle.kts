import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
}

val rawVersion = providers.gradleProperty("appVersionName").orNull
    ?: libs.versions.appVersionName.get()
// Hard Rule 4: Windows MSI packageVersion must be strictly numeric MAJOR.MINOR.PATCH
val msiVersion = Regex("""^\d+\.\d+\.\d+""").find(rawVersion)?.value ?: "0.1.0"

val osName = System.getProperty("os.name").lowercase()
val javafxPlatform = when {
    osName.contains("win") -> "win"
    osName.contains("mac") -> "mac"
    else -> "linux"
}
val javafxVersion = libs.versions.javafx.get()

kotlin {
    android {
        namespace = "io.github.omkargzp78.pulsewave.shared"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = 1
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
    }

    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.ui.tooling.preview)
            implementation(libs.compose.components.resources)

            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)

            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)

            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor3)
        }

        androidMain.dependencies {
            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.androidx.core.ktx)
            implementation(libs.media3.exoplayer)
            implementation(libs.media3.session)
            implementation(libs.media3.datasource.okhttp)
        }

        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.kotlinx.coroutines.swing)
                implementation(libs.ktor.client.okhttp)
                implementation("org.openjfx:javafx-base:$javafxVersion:$javafxPlatform")
                implementation("org.openjfx:javafx-graphics:$javafxVersion:$javafxPlatform")
                implementation("org.openjfx:javafx-media:$javafxVersion:$javafxPlatform")
            }
        }
    }
}

compose.desktop {
    application {
        mainClass = "io.github.omkargzp78.pulsewave.MainKt"
        jvmArgs += listOf(
            "-Dskiko.rendering.windows.direct3DSynchronousLiveResize=true",
            "-Xmx768m",
        )

        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "PulseWave"
            packageVersion = msiVersion
            description = "PulseWave — Open-source Material 3 music player"
            vendor = "omkargzp78-design"
            copyright = "GPL-3.0 © PulseWave Contributors"
            licenseFile.set(rootProject.file("LICENSE"))

            modules("java.instrument", "java.logging", "java.management", "java.naming", "java.net.http", "java.sql", "jdk.unsupported")

            windows {
                menuGroup = "PulseWave"
                shortcut = true
                dirChooser = true
                upgradeUuid = "8f4b2c71-3d9a-4e65-9c12-7a8e5d0f2b41"
            }
        }
    }
}
