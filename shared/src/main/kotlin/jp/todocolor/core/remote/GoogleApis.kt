package jp.todocolor.core.remote

/** All API clients bound to one access token. */
class GoogleApis(accessToken: String) {
    private val http = GoogleHttpClient(accessToken)
    val tasks = TasksApi(http)
    val calendar = CalendarApi(http)
    val drive = DriveApi(http)
}
