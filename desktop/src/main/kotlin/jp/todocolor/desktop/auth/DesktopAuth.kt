package jp.todocolor.desktop.auth

import jp.todocolor.core.remote.NeedsLoginException
import jp.todocolor.core.remote.TokenApiAccess
import jp.todocolor.core.store.AppStore
import jp.todocolor.desktop.platform.AppDirs
import jp.todocolor.desktop.platform.SecretStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.awt.Desktop
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * Google sign-in for an installed desktop app: the browser opens Google's consent page and
 * redirects back to a one-shot server on 127.0.0.1 (the loopback flow, with PKCE). The refresh
 * token is kept encrypted with DPAPI.
 *
 * The OAuth client comes from the JSON file Google Cloud gives out for a "Desktop app" client.
 * Google treats that secret as public; it is still kept out of the repository.
 */
object DesktopAuth : TokenApiAccess() {
    private val scopes = listOf(
        "https://www.googleapis.com/auth/tasks",
        "https://www.googleapis.com/auth/calendar",
        "https://www.googleapis.com/auth/drive.appdata",
    )
    private const val AUTH_URI = "https://accounts.google.com/o/oauth2/v2/auth"
    private const val TOKEN_URI = "https://oauth2.googleapis.com/token"

    private val clientFile = File(AppDirs.data, "oauth-client.json")
    private val refreshToken = SecretStore(File(AppDirs.data, "refresh-token.bin"))

    private data class Client(val id: String, val secret: String)
    private data class Cached(val token: String, val expiresAt: Long)

    @Volatile private var cached: Cached? = null

    val hasClient: Boolean get() = client() != null
    val isSignedIn: Boolean get() = refreshToken.read() != null

    /** Copies the client JSON downloaded from Google Cloud; false if it isn't one. */
    fun importClient(file: File): Boolean {
        val parsed = runCatching { parseClient(file.readText()) }.getOrNull() ?: return false
        clientFile.writeText(JSONObject().put("installed", JSONObject().put("client_id", parsed.id).put("client_secret", parsed.secret)).toString())
        return true
    }

    /** Opens the browser and waits for Google to redirect back. */
    suspend fun signIn() = withContext(Dispatchers.IO) {
        val client = client() ?: throw IOException("ログイン用のファイルが読み込まれていません")
        val verifier = randomToken(64)
        val challenge = base64Url(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
        val state = randomToken(16)

        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            server.soTimeout = SIGN_IN_TIMEOUT_MS
            val redirect = "http://127.0.0.1:${server.localPort}"
            val url = AUTH_URI + "?" + form(
                "client_id" to client.id,
                "redirect_uri" to redirect,
                "response_type" to "code",
                "scope" to scopes.joinToString(" "),
                "code_challenge" to challenge,
                "code_challenge_method" to "S256",
                "state" to state,
                "access_type" to "offline",
                "prompt" to "consent",
            )
            Desktop.getDesktop().browse(URI(url))

            val query = server.accept().use { socket ->
                val requestLine = socket.getInputStream().bufferedReader().readLine().orEmpty()
                val params = requestLine.substringAfter("?", "").substringBefore(" ").split("&")
                    .mapNotNull { it.split("=", limit = 2).takeIf { p -> p.size == 2 } }
                    .associate { (k, v) -> k to URLDecoder.decode(v, "UTF-8") }
                val ok = params["code"] != null && params["state"] == state
                val page = if (ok) "ログインしました。このタブを閉じて TodoColor に戻ってください。" else "ログインできませんでした。TodoColor からやり直してください。"
                val body = "<!doctype html><meta charset=utf-8><title>TodoColor</title><body style=\"font-family:sans-serif;padding:3em\">$page</body>"
                socket.getOutputStream().write(
                    ("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nConnection: close\r\n\r\n$body").toByteArray(),
                )
                params
            }
            if (query["state"] != state) throw IOException("ログインの応答が正しくありません")
            val code = query["code"] ?: throw IOException("ログインがキャンセルされました")

            val response = postForm(
                "code" to code,
                "client_id" to client.id,
                "client_secret" to client.secret,
                "redirect_uri" to redirect,
                "grant_type" to "authorization_code",
                "code_verifier" to verifier,
            )
            val refresh = response.optString("refresh_token").ifEmpty { throw IOException("ログインの情報を受け取れませんでした") }
            refreshToken.write(refresh)
            remember(response)
        }
        AppStore.updateLocal { it.copy(loggedIn = true, needsLogin = false, lastError = null) }
    }

    fun signOut() {
        refreshToken.clear()
        cached = null
        AppStore.updateLocal { it.copy(loggedIn = false) }
    }

    override suspend fun accessToken(): String = withContext(Dispatchers.IO) {
        cached?.takeIf { it.expiresAt > System.currentTimeMillis() + EXPIRY_MARGIN_MS }?.let { return@withContext it.token }
        val client = client() ?: throw NeedsLoginException()
        val refresh = refreshToken.read() ?: throw NeedsLoginException()
        val response = try {
            postForm(
                "refresh_token" to refresh,
                "client_id" to client.id,
                "client_secret" to client.secret,
                "grant_type" to "refresh_token",
            )
        } catch (e: TokenRejected) {
            // Revoked, or unused for six months: only a new sign-in helps.
            refreshToken.clear()
            AppStore.updateLocal { it.copy(needsLogin = true) }
            throw NeedsLoginException()
        }
        remember(response)
    }

    override suspend fun invalidate(token: String) {
        if (cached?.token == token) cached = null
    }

    private fun remember(response: JSONObject): String {
        val token = response.getString("access_token")
        cached = Cached(token, System.currentTimeMillis() + response.optLong("expires_in", 3_600) * 1_000)
        return token
    }

    private class TokenRejected : IOException("Token rejected")

    private fun postForm(vararg fields: Pair<String, String>): JSONObject {
        val conn = URL(TOKEN_URI).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            conn.outputStream.use { it.write(form(*fields).toByteArray()) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code == 400 && text.contains("invalid_grant")) throw TokenRejected()
            if (code !in 200..299) throw IOException("HTTP $code: ${text.take(200)}")
            return JSONObject(text)
        } finally {
            conn.disconnect()
        }
    }

    private fun client(): Client? = runCatching { parseClient(clientFile.readText()) }.getOrNull()

    private fun parseClient(json: String): Client {
        val root = JSONObject(json)
        val section = root.optJSONObject("installed") ?: root.optJSONObject("web") ?: root
        return Client(section.getString("client_id"), section.getString("client_secret"))
    }

    private fun form(vararg fields: Pair<String, String>) =
        fields.joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }

    private fun randomToken(bytes: Int) = base64Url(ByteArray(bytes).also { SecureRandom().nextBytes(it) })

    private fun base64Url(bytes: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    private const val SIGN_IN_TIMEOUT_MS = 5 * 60 * 1000
    private const val EXPIRY_MARGIN_MS = 60_000L
}
