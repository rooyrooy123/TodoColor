package jp.todocolor.desktop.platform

import jp.todocolor.core.model.AlertStyle
import java.util.Base64
import kotlin.concurrent.thread

/**
 * Windows toast notifications. The JVM has no WinRT bindings, so a short PowerShell script
 * builds the toast. Buttons are todocolor:// links that Windows hands back to the app.
 */
object Toasts {

    data class Toast(
        val tag: String,
        val title: String,
        val body: String,
        val style: AlertStyle,
        val openUri: String,
        val completeUri: String,
        val snoozeUri: String,
    )

    fun show(toast: Toast) {
        val xml = buildString {
            append("<toast activationType=\"protocol\" launch=\"${esc(toast.openUri)}\" scenario=\"reminder\">")
            append("<visual><binding template=\"ToastGeneric\">")
            append("<text>${esc(toast.title)}</text><text>${esc(toast.body)}</text>")
            append("</binding></visual>")
            append("<actions>")
            append("<action content=\"完了\" activationType=\"protocol\" arguments=\"${esc(toast.completeUri)}\"/>")
            append("<action content=\"10分後\" activationType=\"protocol\" arguments=\"${esc(toast.snoozeUri)}\"/>")
            append("</actions>")
            append(if (toast.style == AlertStyle.SOUND) "<audio src=\"ms-winsoundevent:Notification.Reminder\"/>" else "<audio silent=\"true\"/>")
            append("</toast>")
        }
        run(
            """
            $LOAD
            ${'$'}doc = New-Object Windows.Data.Xml.Dom.XmlDocument
            ${'$'}doc.LoadXml(${psString(xml)})
            ${'$'}toast = [Windows.UI.Notifications.ToastNotification]::new(${'$'}doc)
            ${'$'}toast.Tag = ${psString(toast.tag)}
            ${'$'}toast.Group = 'reminders'
            ${'$'}toast.SuppressPopup = ${if (toast.style == AlertStyle.LIST_ONLY) "${'$'}true" else "${'$'}false"}
            [Windows.UI.Notifications.ToastNotificationManager]::CreateToastNotifier('${WindowsRegistry.APP_ID}').Show(${'$'}toast)
            """,
        )
    }

    /** Removes toasts for a task from the screen and the notification center. */
    fun remove(tags: Collection<String>) {
        if (tags.isEmpty()) return
        val removes = tags.joinToString("\n") {
            "[Windows.UI.Notifications.ToastNotificationManager]::History.Remove(${psString(it)}, 'reminders', '${WindowsRegistry.APP_ID}')"
        }
        run("$LOAD\n$removes")
    }

    private const val LOAD = """
        [Windows.UI.Notifications.ToastNotificationManager, Windows.UI.Notifications, ContentType = WindowsRuntime] > ${'$'}null
        [Windows.Data.Xml.Dom.XmlDocument, Windows.Data.Xml.Dom.XmlDocument, ContentType = WindowsRuntime] > ${'$'}null
    """

    private fun run(script: String) {
        // -EncodedCommand takes UTF-16LE Base64, which sidesteps every quoting problem.
        val encoded = Base64.getEncoder().encodeToString(script.trimIndent().toByteArray(Charsets.UTF_16LE))
        thread(isDaemon = true, name = "toast") {
            runCatching {
                ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-EncodedCommand", encoded)
                    .redirectErrorStream(true)
                    .start()
                    .apply { inputStream.readAllBytes() }
                    .waitFor()
            }
        }
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    /** A single-quoted PowerShell string literal. */
    private fun psString(s: String) = "'" + s.replace("'", "''") + "'"
}
