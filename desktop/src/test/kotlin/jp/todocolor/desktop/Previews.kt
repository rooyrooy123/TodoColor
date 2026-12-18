package jp.todocolor.desktop

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import jp.todocolor.core.model.Cache
import jp.todocolor.core.model.CachedList
import jp.todocolor.core.model.CachedTask
import jp.todocolor.core.model.DeviceInfo
import jp.todocolor.core.model.DeviceType
import jp.todocolor.core.model.ListSetting
import jp.todocolor.core.model.Recurrence
import jp.todocolor.core.model.RecurrenceType
import jp.todocolor.core.model.Reminder
import jp.todocolor.core.model.Settings
import jp.todocolor.core.model.TaskMeta
import jp.todocolor.core.model.WIDGET_ALL_LISTS
import jp.todocolor.core.store.AppStore
import jp.todocolor.desktop.platform.AppDirs
import jp.todocolor.desktop.ui.MainScreen
import jp.todocolor.desktop.ui.QuickAddBox
import jp.todocolor.desktop.ui.SettingsScreen
import jp.todocolor.desktop.ui.TodayPopup
import jp.todocolor.desktop.ui.TodoColorTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

/** Renders screens with made-up sample data; run with `./gradlew :desktop:renderPreviews`. */
fun main(args: Array<String>) {
    val out = File(args.first()).apply { mkdirs() }
    File(AppDirs.data, "oauth-client.json").writeText("""{"installed":{"client_id":"sample","client_secret":"sample"}}""")
    AppStore.init(AppDirs.data)
    seed()

    val app = AppController(CoroutineScope(Dispatchers.Unconfined))
    render(out, "main-all", 1200, 780) { MainScreen(app) }
    app.select("assignments")
    render(out, "main-list", 1200, 780) { MainScreen(app) }
    app.open("t2")
    app.edit { it.withDueTime(LocalTime.of(16, 30)) }
    render(out, "editor", 1200, 900) { MainScreen(app) }
    app.closeEditor()
    render(out, "settings", 640, 1500) { SettingsScreen(app) {} }
    render(out, "quick-add", 620, 118) { QuickAddBox(app) {} }
    render(out, "today", 360, 460) { TodayPopup(app) }
    println("Wrote previews to $out")
}

private fun render(dir: File, name: String, width: Int, height: Int, content: @Composable () -> Unit) {
    val scene = ImageComposeScene(width, height, Density(1f)) { TodoColorTheme(content) }
    scene.render() // first frame lays out; the second has settled text and fonts
    val image = scene.render(1_000_000_000L)
    File(dir, "$name.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
    scene.close()
}

private fun seed() {
    val today = LocalDate.now()
    fun d(days: Long) = today.plusDays(days).toString()
    val lists = listOf(
        CachedList("mine", "マイタスク"),
        CachedList("assignments", "課題"),
        CachedList("tests", "テスト"),
        CachedList("classes", "授業コマ"),
        CachedList("club", "サークル"),
    )
    val tasks = listOf(
        CachedTask("t1", "assignments", "線形代数 レポート", "第5章の演習 3, 7, 12", d(-1)),
        CachedTask("t2", "assignments", "英語エッセイ 下書き", "800語以上", d(0)),
        CachedTask("t3", "tests", "英語期末試験", "", d(0)),
        CachedTask("t4", "mine", "歯医者", "", d(1)),
        CachedTask("t5", "club", "冬合宿", "集合 8:00 駅前", d(3)),
        CachedTask("t6", "classes", "データ構造 補講", "", d(3)),
        CachedTask("t7", "assignments", "プログラミング演習 提出", "GitHub のリンクを送る", d(5)),
        CachedTask("t8", "tests", "統計学 小テスト", "", d(12)),
        CachedTask("t9", "mine", "定期の更新", "", d(20)),
        CachedTask("t10", "mine", "本を返す", ""),
        CachedTask("t11", "assignments", "読書ノート", "", d(-3), completed = true),
    )
    AppStore.updateCache { Cache(lists, tasks) }
    val colors = mapOf("mine" to "#F6BF26", "assignments" to "#3F51B5", "tests" to "#D50000", "classes" to "#33B679", "club" to "#8E24AA")
    AppStore.replaceSettings(
        Settings(
            lists = colors.mapValues { (id, c) -> ListSetting(id, c) },
            metas = mapOf(
                "t2" to TaskMeta("t2", "assignments", reminders = listOf(Reminder())),
                "t3" to TaskMeta("t3", "tests", favorite = true, dueTime = "10:40", reminders = listOf(Reminder(), Reminder(0, 10, 10, auto = true))),
                "t4" to TaskMeta("t4", "mine", dueTime = "16:30", reminders = listOf(Reminder(0, 16, 0, auto = true))),
                "t5" to TaskMeta("t5", "club", endDate = d(5), reminders = listOf(Reminder(2, 21, 0))),
                "t6" to TaskMeta("t6", "classes", recurrence = Recurrence(RecurrenceType.WEEKLY, weekdays = listOf(today.plusDays(3).dayOfWeek.value))),
            ),
            devices = mapOf(
                "phone" to DeviceInfo("Pixel 9a", DeviceType.ANDROID, System.currentTimeMillis()),
                AppStore.deviceId to DeviceInfo("DESKTOP-PC", DeviceType.DESKTOP, System.currentTimeMillis()),
            ),
        ),
    )
    AppStore.updateLocal { it.copy(loggedIn = true, lastSync = System.currentTimeMillis(), selectedList = WIDGET_ALL_LISTS) }
}

