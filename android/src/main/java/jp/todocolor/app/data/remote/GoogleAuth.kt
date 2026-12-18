package jp.todocolor.app.data.remote

import android.content.Context
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import jp.todocolor.core.remote.ApiAccess
import jp.todocolor.core.remote.GoogleApis
import jp.todocolor.core.remote.NeedsLoginException
import jp.todocolor.core.remote.TokenApiAccess
import jp.todocolor.core.store.AppStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException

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

    fun access(context: Context): ApiAccess = PlayServicesAccess(context.applicationContext)

    suspend fun <T> withApis(context: Context, block: suspend (GoogleApis) -> T): T = access(context).withApis(block)

    fun markLoggedIn() {
        val local = AppStore.local.value
        if (!local.loggedIn || local.needsLogin) {
            AppStore.updateLocal { it.copy(loggedIn = true, needsLogin = false) }
        }
    }

    private class PlayServicesAccess(private val context: Context) : TokenApiAccess() {
        override suspend fun accessToken(): String {
            val result = try {
                Identity.getAuthorizationClient(context).authorize(request).await()
            } catch (e: Exception) {
                throw IOException("Authorization failed: ${e.message}", e)
            }
            val token = result.accessToken
            if (result.hasResolution() || token == null) {
                AppStore.updateLocal { it.copy(needsLogin = true) }
                throw NeedsLoginException()
            }
            markLoggedIn()
            return token
        }

        override suspend fun invalidate(token: String) {
            withContext(Dispatchers.IO) { runCatching { GoogleAuthUtil.clearToken(context, token) } }
        }
    }
}
