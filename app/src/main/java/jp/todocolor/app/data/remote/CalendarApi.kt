package jp.todocolor.app.data.remote

import org.json.JSONObject

/** https://developers.google.com/calendar/api/v3/reference */
class CalendarApi(private val http: GoogleHttpClient) {

    suspend fun calendarList(): List<JSONObject> =
        http.getAll("$BASE/users/me/calendarList?maxResults=250&showHidden=true")

    suspend fun createCalendar(summary: String, description: String, timeZone: String): String {
        val body = JSONObject()
            .put("summary", summary)
            .put("description", description)
            .put("timeZone", timeZone)
        return http.send("POST", "$BASE/calendars", body).getString("id")
    }

    suspend fun renameCalendar(calendarId: String, summary: String) {
        http.send("PATCH", calendarUrl(calendarId), JSONObject().put("summary", summary))
    }

    /** `colorRgbFormat=true` allows arbitrary #RRGGBB instead of the fixed palette. */
    suspend fun setColor(calendarId: String, background: String, foreground: String) {
        val body = JSONObject()
            .put("backgroundColor", background)
            .put("foregroundColor", foreground)
            .put("selected", true)
        http.send("PATCH", "$BASE/users/me/calendarList/${calendarId.urlEncoded()}?colorRgbFormat=true", body)
    }

    suspend fun deleteCalendar(calendarId: String) = http.delete(calendarUrl(calendarId))

    suspend fun events(calendarId: String): List<JSONObject> =
        http.getAll("${calendarUrl(calendarId)}/events?maxResults=2500&showDeleted=false")

    suspend fun insertEvent(calendarId: String, body: JSONObject): JSONObject =
        http.send("POST", "${calendarUrl(calendarId)}/events", body)

    suspend fun patchEvent(calendarId: String, eventId: String, body: JSONObject): JSONObject =
        http.send("PATCH", eventUrl(calendarId, eventId), body)

    suspend fun moveEvent(calendarId: String, eventId: String, destinationId: String): JSONObject =
        http.send("POST", "${eventUrl(calendarId, eventId)}/move".withQuery("destination", destinationId))

    suspend fun deleteEvent(calendarId: String, eventId: String) =
        http.delete(eventUrl(calendarId, eventId), ignore = setOf(404, 410))

    private fun calendarUrl(id: String) = "$BASE/calendars/${id.urlEncoded()}"
    private fun eventUrl(calendarId: String, eventId: String) =
        "${calendarUrl(calendarId)}/events/${eventId.urlEncoded()}"

    private companion object {
        const val BASE = "https://www.googleapis.com/calendar/v3"
    }
}
