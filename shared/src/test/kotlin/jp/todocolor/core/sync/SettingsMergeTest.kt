package jp.todocolor.core.sync

import jp.todocolor.core.model.DeviceInfo
import jp.todocolor.core.model.DeviceType
import jp.todocolor.core.model.ListSetting
import jp.todocolor.core.model.MainDevice
import jp.todocolor.core.model.Settings
import jp.todocolor.core.model.TaskMeta
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsMergeTest {

    private fun meta(id: String, favorite: Boolean, at: Long) = TaskMeta(id, "L", favorite = favorite, updatedAt = at)

    @Test
    fun `newer meta wins on each side independently`() {
        val local = Settings(metas = mapOf("a" to meta("a", true, 20), "b" to meta("b", false, 10)))
        val remote = Settings(metas = mapOf("a" to meta("a", false, 10), "b" to meta("b", true, 30)))

        val merged = SettingsMerge.merge(local, remote)

        assertEquals(true, merged.metas.getValue("a").favorite)
        assertEquals(true, merged.metas.getValue("b").favorite)
    }

    @Test
    fun `items only on one side are kept`() {
        val local = Settings(lists = mapOf("L1" to ListSetting("L1", "#111111", 5)))
        val remote = Settings(lists = mapOf("L2" to ListSetting("L2", "#222222", 5)))
        assertEquals(setOf("L1", "L2"), SettingsMerge.merge(local, remote).lists.keys)
    }

    @Test
    fun `tie keeps the local copy`() {
        val local = Settings(lists = mapOf("L" to ListSetting("L", "#111111", 5)))
        val remote = Settings(lists = mapOf("L" to ListSetting("L", "#222222", 5)))
        assertEquals("#111111", SettingsMerge.merge(local, remote).lists.getValue("L").color)
    }

    @Test
    fun `list order and main device follow their own timestamps`() {
        val local = Settings(listOrder = listOf("a", "b"), listOrderUpdatedAt = 1, mainDevice = MainDevice("pc", 9))
        val remote = Settings(listOrder = listOf("b", "a"), listOrderUpdatedAt = 2, mainDevice = MainDevice("phone", 3))

        val merged = SettingsMerge.merge(local, remote)

        assertEquals(listOf("b", "a"), merged.listOrder)
        assertEquals("pc", merged.mainDevice?.deviceId)
    }

    @Test
    fun `merging is symmetric for distinct timestamps`() {
        val a = Settings(
            metas = mapOf("x" to meta("x", true, 3)),
            devices = mapOf("p" to DeviceInfo("Pixel", DeviceType.ANDROID, 7)),
        )
        val b = Settings(
            metas = mapOf("x" to meta("x", false, 4)),
            devices = mapOf("p" to DeviceInfo("Pixel", DeviceType.ANDROID, 9)),
        )
        assertEquals(SettingsMerge.merge(a, b).copy(updatedAt = 0), SettingsMerge.merge(b, a).copy(updatedAt = 0))
    }
}
