package jp.todocolor.desktop.platform

import com.sun.jna.platform.win32.Crypt32Util
import java.io.File

/**
 * Small secrets encrypted with Windows DPAPI: only this Windows user on this PC can decrypt them,
 * so a copied file is useless elsewhere.
 */
class SecretStore(private val file: File) {

    fun read(): String? = runCatching {
        file.takeIf { it.exists() }?.readBytes()?.let { String(Crypt32Util.cryptUnprotectData(it), Charsets.UTF_8) }
    }.getOrNull()

    fun write(value: String) {
        file.writeBytes(Crypt32Util.cryptProtectData(value.toByteArray(Charsets.UTF_8)))
    }

    fun clear() {
        file.delete()
    }
}
