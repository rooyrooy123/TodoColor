package jp.todocolor.core.sync

import jp.todocolor.core.model.DeviceInfo
import jp.todocolor.core.model.DeviceType
import jp.todocolor.core.model.MainDevice
import jp.todocolor.core.model.Settings
import jp.todocolor.core.sync.MainDevicePolicy.Role
import org.junit.Assert.assertEquals
import org.junit.Test

class MainDevicePolicyTest {

    private val day = MainDevicePolicy.STALE_AFTER_MS
    private val now = 10 * day
    private val devices = mapOf(
        "phone" to DeviceInfo("Pixel", DeviceType.ANDROID, now - 1_000),
        "pc" to DeviceInfo("PC", DeviceType.DESKTOP, now - 1_000),
    )

    @Test
    fun `phone is main by default`() {
        val settings = Settings(devices = devices)
        assertEquals(Role.MAIN, MainDevicePolicy.role(settings, "phone", DeviceType.ANDROID, now))
        assertEquals(Role.SECONDARY, MainDevicePolicy.role(settings, "pc", DeviceType.DESKTOP, now))
    }

    @Test
    fun `chosen main device wins`() {
        val settings = Settings(devices = devices, mainDevice = MainDevice("pc"))
        assertEquals(Role.MAIN, MainDevicePolicy.role(settings, "pc", DeviceType.DESKTOP, now))
        assertEquals(Role.SECONDARY, MainDevicePolicy.role(settings, "phone", DeviceType.ANDROID, now))
    }

    @Test
    fun `another device stands in after a silent day`() {
        val silent = devices + ("phone" to DeviceInfo("Pixel", DeviceType.ANDROID, now - day - 1))
        assertEquals(Role.STANDING_IN, MainDevicePolicy.role(Settings(devices = silent), "pc", DeviceType.DESKTOP, now))
    }

    @Test
    fun `desktop alone stands in`() {
        val settings = Settings(devices = mapOf("pc" to devices.getValue("pc")))
        assertEquals(Role.STANDING_IN, MainDevicePolicy.role(settings, "pc", DeviceType.DESKTOP, now))
    }
}
