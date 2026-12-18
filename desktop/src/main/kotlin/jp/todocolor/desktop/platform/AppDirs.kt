package jp.todocolor.desktop.platform

import java.io.File

object AppDirs {
    /** %APPDATA%\TodoColor, created on first use. */
    val data: File by lazy {
        val base = System.getenv("APPDATA")?.let(::File) ?: File(System.getProperty("user.home"), ".todocolor")
        File(base, "TodoColor").apply { mkdirs() }
    }

    /** The installed launcher, when running from the MSI install (jpackage sets this). */
    val launcher: String? get() = System.getProperty("jpackage.app-path")
}
