package jp.todocolor.app.data.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/** settings.json is persisted and backed up, so its format has to keep decoding. */
class SettingsSerializationTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test
    fun `decodes a stored settings file`() {
        val stored = """
            {
              "lists": {"L1": {"listId": "L1", "color": "#33B679"}},
              "metas": {
                "T1": {
                  "taskId": "T1", "listId": "L1", "favorite": true,
                  "reminders": [{"daysBefore": 1, "hour": 21, "minute": 30, "auto": false}],
                  "recurrence": {"type": "WEEKLY", "interval": 2, "weekdays": [1, 3], "monthDay": 1,
                                 "endType": "COUNT", "endDate": null, "endCount": 10, "index": 2},
                  "nextCreated": false, "dueTime": "16:30", "createdAt": 1
                }
              },
              "listOrder": ["L1"],
              "updatedAt": 5,
              "removedField": true
            }
        """.trimIndent()

        val settings = json.decodeFromString(Settings.serializer(), stored)

        val meta = settings.metas.getValue("T1")
        assertEquals(RecurrenceType.WEEKLY, meta.recurrence?.type)
        assertEquals(RecurrenceEnd.COUNT, meta.recurrence?.endType)
        assertEquals("16:30", meta.dueTime)
        assertEquals(null, meta.endDate)
        assertEquals("#33B679", settings.lists.getValue("L1").color)
    }

    @Test
    fun `round trips`() {
        val settings = Settings(
            metas = mapOf("T" to TaskMeta("T", "L", recurrence = Recurrence(RecurrenceType.MONTHLY), endDate = "2027-01-02")),
        )
        val encoded = json.encodeToString(Settings.serializer(), settings)
        assertEquals(settings, json.decodeFromString(Settings.serializer(), encoded))
    }
}
