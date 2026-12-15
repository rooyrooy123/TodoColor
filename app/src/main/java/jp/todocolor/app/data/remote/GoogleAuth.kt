package jp.todocolor.app.data.remote

import android.app.PendingIntent
import android.content.Context
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import jp.todocolor.app.data.local.AppStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException

/** The user has to go through the consent UI (first login, revoked access, expired session). */
class NeedsLoginException(val resolution: PendingIntent? = null) : Exception("Login required")

/**
 * Authorization via Identity's AuthorizationClient. The OAuth client is matched by package name and
 * signing certificate, so no client id is bundled with the app.
 */
object GoogleAuth {
    private val scopes = listOf(
        Scope("https://www.googleapis.com/auth/tasks"),
        Scope("https://www.googleapis.com/auth/calendar"),
        Scope("https://www.googleapis.com/auth/drive.appdata"),
    )

    val request: AuthorizationRequest
        get() = AuthorizationRequest.builder().setRequestedScopes(scopes).build()

    /** Gets a token without UI, or throws [NeedsLoginException]. */
    suspend fun accessToken(context: Context): String {
        val result = try {
            Identity.getAuthorizationClient(context).authorize(request).await()
        } catch (e: Exception) {
            throw IOException("Authorization failed: ${e.message}", e)
        }
        val token = result.accessToken
        if (result.hasResolution() || token == null) {
            AppStore.updateLocal { it.copy(needsLogin = true) }
            throw NeedsLoginException(result.pendingIntent)
        }
        markLoggedIn()
        return token
    }

    fun markLoggedIn() {
        val local = AppStore.local.value
        if (!local.loggedIn || local.needsLogin) {
            AppStore.updateLocal { it.copy(loggedIn = true, needsLogin = false) }
        }
    }

    /**
     * Runs [block] with fresh API clients. Play services may hand back a cached token that the
     * server already rejected, so on 401 the token is cleared and the block retried once.
     */
    suspend fun <T> withApis(context: Context, block: suspend (GoogleApis) -> T): T {
        val token = accessToken(context)
        return try {
            block(GoogleApis(token))
        } catch (e: UnauthorizedException) {
            withContext(Dispatchers.IO) { runCatching { GoogleAuthUtil.clearToken(context, token) } }
            block(GoogleApis(accessToken(context)))
        }
    }
}
