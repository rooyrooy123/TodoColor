import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.multiplatform)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.jna.platform)

    testImplementation(libs.junit)
}

compose.desktop {
    application {
        mainClass = "jp.todocolor.desktop.MainKt"
        jvmArgs += listOf("-Dfile.encoding=UTF-8", "-Dsun.stdout.encoding=UTF-8")

        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "TodoColor"
            packageVersion = "1.0.0"
            description = "TodoColor for Windows"
            vendor = "TodoColor"
            modules("java.desktop", "java.naming", "jdk.crypto.ec", "jdk.unsupported")
            windows {
                menu = true
                shortcut = true
                perUserInstall = true
                dirChooser = false
                menuGroup = "TodoColor"
                upgradeUuid = "6f0e8a52-3c1d-4b7e-9a35-2d8c1f4b7e60"
                iconFile.set(project.file("src/main/resources/icon.ico"))
            }
        }
    }
}

// Renders the main screens with sample data into build/previews (used for the README screenshots).
tasks.register<JavaExec>("renderPreviews") {
    group = "documentation"
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("jp.todocolor.desktop.PreviewsKt")
    val data = layout.buildDirectory.dir("preview-data").get().asFile
    doFirst { data.deleteRecursively() }
    environment("APPDATA", data.absolutePath)
    args(layout.buildDirectory.dir("previews").get().asFile.absolutePath)
}
