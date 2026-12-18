package jp.todocolor.core.sync

import jp.todocolor.core.model.DeviceType
import jp.todocolor.core.model.Settings

/**
 * Creating recurring occurrences and writing calendars must happen on one device only, or both
 * would create the same occurrence. That device is the chosen main device, the phone by default.
 * If it has not synced for a day, any other device steps in so nothing stalls.
 */
object MainDevicePolicy {
    const val STALE_AFTER_MS = 24 * 60 * 60 * 1000L

    enum class Role {
        MAIN,

        /** Not the main device, but standing in because the main device is silent. */
        STANDING_IN,
        SECONDARY,
    }

    fun role(settings: Settings, deviceId: String, type: DeviceType, now: Long): Role {
        val chosen = settings.mainDevice?.deviceId
        if (chosen == null && type == DeviceType.ANDROID) return Role.MAIN
        val mainId = chosen ?: mostRecentPhone(settings) ?: return Role.STANDING_IN
        if (mainId == deviceId) return Role.MAIN
        val lastSeen = settings.devices[mainId]?.lastSeen ?: 0
        return if (now - lastSeen > STALE_AFTER_MS) Role.STANDING_IN else Role.SECONDARY
    }

    fun actsAsMain(settings: Settings, deviceId: String, type: DeviceType, now: Long): Boolean =
        role(settings, deviceId, type, now) != Role.SECONDARY

    /** The device id that currently counts as main, for display. */
    fun mainDeviceId(settings: Settings): String? = settings.mainDevice?.deviceId ?: mostRecentPhone(settings)

    private fun mostRecentPhone(settings: Settings): String? =
        settings.devices.filterValues { it.type == DeviceType.ANDROID }.maxByOrNull { it.value.lastSeen }?.key
}
