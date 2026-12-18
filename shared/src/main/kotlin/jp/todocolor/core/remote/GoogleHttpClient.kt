package jp.todocolor.core.remote

import jp.todocolor.core.time.ServerClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class HttpException(val code: Int, message: String) : IOException("HTTP $code: $message")

/** Kept separate from [HttpException] so callers handling API errors don't swallow it. */
class UnauthorizedException : IOException("Unauthorized")

/**
 * Minimal REST client for Google APIs. The three APIs this app needs are small enough that
 * the official client libraries (and their size) aren't worth it.
 */
class GoogleHttpClient(private val accessToken: String) {

    suspend fun get(url: String): JSONObject = JSONObject(request("GET", url))

    suspend fun send(method: String, url: String, body: JSONObject? = null): JSONObject {
        val text = request(method, url, body?.toString())
        return if (text.isBlank()) JSONObject() else JSONObject(text)
    }

    suspend fun delete(url: String, ignore: Set<Int> = emptySet()) {
        try {
            request("DELETE", url)
        } catch (e: HttpException) {
            if (e.code !in ignore) throw e
        }
    }

    /** Follows `nextPageToken` and returns every element of [field]. */
    suspend fun getAll(url: String, field: String = "items"): List<JSONObject> {
        val result = mutableListOf<JSONObject>()
        var pageToken: String? = null
        do {
            val pageUrl = pageToken?.let { url.withQuery("pageToken", it) } ?: url
            val page = get(pageUrl)
            val items = page.optJSONArray(field) ?: JSONArray()
            for (i in 0 until items.length()) result += items.getJSONObject(i)
            pageToken = page.optString("nextPageToken").ifEmpty { null }
        } while (pageToken != null)
        return result
    }

    suspend fun request(
        method: String,
        url: String,
        body: String? = null,
        contentType: String = "application/json; charset=UTF-8",
    ): String = withContext(Dispatchers.IO) {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            // HttpURLConnection rejects PATCH; Google APIs accept the override header instead.
            if (method == "PATCH") {
                conn.requestMethod = "POST"
                conn.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            } else {
                conn.requestMethod = method
            }
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.setRequestProperty("Authorization", "Bearer $accessToken")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", contentType)
                conn.outputStream.use { it.write(body.toByteArray()) }
            }

            val code = conn.responseCode
            conn.date.takeIf { it > 0 }?.let(ServerClock::observe)
            if (code == HttpURLConnection.HTTP_UNAUTHORIZED) throw UnauthorizedException()
            val ok = code in 200..299
            val text = (if (ok) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (!ok) throw HttpException(code, text.take(300))
            text
        } finally {
            conn.disconnect()
        }
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 20_000
        const val READ_TIMEOUT_MS = 30_000
    }
}

internal fun String.urlEncoded(): String = URLEncoder.encode(this, "UTF-8").replace("+", "%20")

internal fun String.withQuery(name: String, value: String): String {
    val sep = if ('?' in this) '&' else '?'
    return "$this$sep$name=${value.urlEncoded()}"
}
