// Plain JVM module: both the Android app and the desktop app run on the JVM, so no
// multiplatform setup is needed to share this code.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.serialization.json)
    // Android ships org.json in the platform; the Android module excludes this artifact.
    api(libs.org.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
