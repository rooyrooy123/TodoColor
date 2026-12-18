package jp.todocolor.core.remote

import org.json.JSONArray
import org.json.JSONObject

/** Only the hidden appDataFolder is used. */
class DriveApi(private val http: GoogleHttpClient) {

    /** File ids with this name, newest first. */
    suspend fun findAppDataFiles(name: String): List<String> {
        val query = "name = '$name'".urlEncoded()
        return http.getAll(
            "$BASE/files?spaces=appDataFolder&q=$query&orderBy=modifiedTime%20desc&fields=nextPageToken,files(id)",
            field = "files",
        ).map { it.getString("id") }
    }

    suspend fun download(fileId: String): String = http.request("GET", "$BASE/files/${fileId.urlEncoded()}?alt=media")

    suspend fun uploadAppData(name: String, content: String): String {
        val boundary = "boundary${System.currentTimeMillis()}"
        val metadata = JSONObject().put("name", name).put("parents", JSONArray().put("appDataFolder"))
        val body = buildString {
            append("--$boundary\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(metadata).append("\r\n")
            append("--$boundary\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(content).append("\r\n")
            append("--$boundary--\r\n")
        }
        val response = http.request(
            "POST",
            "$UPLOAD/files?uploadType=multipart&fields=id",
            body,
            "multipart/related; boundary=$boundary",
        )
        return JSONObject(response).getString("id")
    }

    /** Replaces the content of an existing file, keeping its id. */
    suspend fun updateContent(fileId: String, content: String) {
        http.request("PATCH", "$UPLOAD/files/${fileId.urlEncoded()}?uploadType=media", content)
    }

    suspend fun delete(fileId: String) = http.delete("$BASE/files/${fileId.urlEncoded()}", ignore = setOf(404))

    private companion object {
        const val BASE = "https://www.googleapis.com/drive/v3"
        const val UPLOAD = "https://www.googleapis.com/upload/drive/v3"
    }
}
