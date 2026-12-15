package jp.todocolor.app.ui.common

import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.auth.api.identity.Identity
import jp.todocolor.app.data.local.AppStore
import jp.todocolor.app.data.remote.GoogleAuth
import jp.todocolor.app.notification.AppNotifications
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Runs the Google consent flow. Registers an activity-result launcher, so it has to be created
 * before the activity reaches STARTED (i.e. as a property initializer).
 */
class GoogleSignInLauncher(
    private val activity: ComponentActivity,
    private val onResult: (success: Boolean, message: String?) -> Unit,
) {
    private val launcher = activity.registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) {
            onResult(false, "ログインがキャンセルされました")
            return@registerForActivityResult
        }
        try {
            val auth = Identity.getAuthorizationClient(activity).getAuthorizationResultFromIntent(result.data)
            if (auth.accessToken != null) onSuccess() else onResult(false, "ログインできませんでした")
        } catch (e: Exception) {
            onResult(false, "ログインできませんでした: ${e.message}")
        }
    }

    fun launch() {
        activity.lifecycleScope.launch {
            try {
                val result = Identity.getAuthorizationClient(activity).authorize(GoogleAuth.request).await()
                val resolution = result.pendingIntent
                if (result.hasResolution() && resolution != null) {
                    launcher.launch(IntentSenderRequest.Builder(resolution.intentSender).build())
                } else {
                    onSuccess()
                }
            } catch (e: Exception) {
                onResult(false, "ログインを開始できませんでした: ${e.message}")
            }
        }
    }

    private fun onSuccess() {
        GoogleAuth.markLoggedIn()
        AppStore.updateLocal { it.copy(lastError = null) }
        AppNotifications.cancelLoginRequired(activity)
        onResult(true, null)
    }
}
