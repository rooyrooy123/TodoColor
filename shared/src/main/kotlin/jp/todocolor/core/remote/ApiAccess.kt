package jp.todocolor.core.remote

/** The user has to go through the sign-in UI again (first login, revoked access, expired session). */
class NeedsLoginException(message: String = "Login required") : Exception(message)

/** Runs API calls with a valid access token; each platform signs in its own way. */
interface ApiAccess {
    suspend fun <T> withApis(block: suspend (GoogleApis) -> T): T
}

/**
 * [ApiAccess] for token-based sign-in. A cached token can be rejected by the server before it
 * expires locally, so a 401 drops the token and retries once.
 */
abstract class TokenApiAccess : ApiAccess {
    protected abstract suspend fun accessToken(): String
    protected abstract suspend fun invalidate(token: String)

    override suspend fun <T> withApis(block: suspend (GoogleApis) -> T): T {
        val token = accessToken()
        return try {
            block(GoogleApis(token))
        } catch (e: UnauthorizedException) {
            invalidate(token)
            block(GoogleApis(accessToken()))
        }
    }
}
