package jp.todocolor.app.data.remote

import org.json.JSONObject

/** https://developers.google.com/tasks/reference/rest */
class TasksApi(private val http: GoogleHttpClient) {

    suspend fun lists(): List<JSONObject> = http.getAll("$BASE/users/@me/lists?maxResults=100")

    suspend fun insertList(title: String): JSONObject =
        http.send("POST", "$BASE/users/@me/lists", JSONObject().put("title", title))

    suspend fun renameList(listId: String, title: String): JSONObject =
        http.send("PATCH", listUrl(listId), JSONObject().put("title", title))

    suspend fun deleteList(listId: String) = http.delete(listUrl(listId))

    suspend fun tasks(listId: String): List<JSONObject> =
        http.getAll("$BASE/lists/${listId.urlEncoded()}/tasks?maxResults=100&showCompleted=true&showHidden=true")

    suspend fun insert(listId: String, body: JSONObject): JSONObject =
        http.send("POST", "$BASE/lists/${listId.urlEncoded()}/tasks", body)

    suspend fun patch(listId: String, taskId: String, body: JSONObject): JSONObject =
        http.send("PATCH", taskUrl(listId, taskId), body)

    suspend fun move(listId: String, taskId: String, destinationListId: String): JSONObject =
        http.send("POST", "${taskUrl(listId, taskId)}/move".withQuery("destinationTasklist", destinationListId))

    suspend fun delete(listId: String, taskId: String) = http.delete(taskUrl(listId, taskId))

    private fun listUrl(listId: String) = "$BASE/users/@me/lists/${listId.urlEncoded()}"
    private fun taskUrl(listId: String, taskId: String) =
        "$BASE/lists/${listId.urlEncoded()}/tasks/${taskId.urlEncoded()}"

    private companion object {
        const val BASE = "https://tasks.googleapis.com/tasks/v1"
    }
}
