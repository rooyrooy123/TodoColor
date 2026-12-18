package jp.todocolor.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import jp.todocolor.desktop.AppController
import jp.todocolor.desktop.auth.DesktopAuth
import kotlinx.coroutines.launch
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

@Composable
fun SignInScreen(app: AppController, expired: Boolean) {
    val scope = rememberCoroutineScope()
    var hasClient by remember { mutableStateOf(DesktopAuth.hasClient) }
    var working by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    Box(Modifier.fillMaxSize().background(Palette.paper), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 480.dp).padding(32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("TodoColor", style = Type.title.copy(fontFamily = Faces.figures, fontWeight = FontWeight.SemiBold))
            if (!hasClient) {
                Text("パソコンで Google にログインするための設定ファイルを読み込みます。", style = Type.body)
                Text(
                    "Google Cloud の「認証情報」で作った「デスクトップ アプリ」の OAuth クライアントから、JSON ファイルをダウンロードして選んでください。",
                    style = Type.small.copy(color = Palette.pencil),
                )
                PrimaryButton("JSON ファイルを選ぶ") {
                    val dialog = FileDialog(null as Frame?, "ログイン用の JSON ファイルを選ぶ", FileDialog.LOAD).apply {
                        file = "*.json"
                        isVisible = true
                    }
                    val chosen = dialog.file?.let { File(dialog.directory, it) } ?: return@PrimaryButton
                    if (DesktopAuth.importClient(chosen)) {
                        hasClient = true
                        message = null
                    } else {
                        message = "このファイルはログイン用の JSON ではありません。Google Cloud からダウンロードしたファイルを選んでください。"
                    }
                }
            } else {
                Text(if (expired) "ログインが切れました。もう一度ログインしてください。" else "Google アカウントでログインすると、スマホと同じタスクが表示されます。", style = Type.body)
                Text(
                    "ブラウザが開きます。「Google はこのアプリを確認していません」と出たら、「詳細」から TodoColor に進んでください。",
                    style = Type.small.copy(color = Palette.pencil),
                )
                PrimaryButton(if (working) "ブラウザでログインしています" else "ブラウザでログイン", enabled = !working) {
                    working = true
                    message = null
                    scope.launch {
                        try {
                            DesktopAuth.signIn()
                            app.sync.syncNow()
                        } catch (e: Exception) {
                            message = "ログインできませんでした: ${e.message}"
                        } finally {
                            working = false
                        }
                    }
                }
            }
            message?.let { Text(it, style = Type.small.copy(color = Palette.overdue)) }
        }
    }
}

@Composable
fun PrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Palette.ink, contentColor = Palette.surface),
    ) { Text(text, style = Type.small.copy(fontWeight = FontWeight.Bold)) }
}
