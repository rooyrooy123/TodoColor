package jp.todocolor.app

import android.app.Application
import jp.todocolor.app.data.local.init
import jp.todocolor.app.notification.AppNotifications
import jp.todocolor.app.sync.SyncScheduler
import jp.todocolor.core.store.AppStore

class TodoColorApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppStore.init(this)
        AppNotifications.createChannels(this)
        SyncScheduler.start(this)
    }
}
