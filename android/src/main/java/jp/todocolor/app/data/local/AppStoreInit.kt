package jp.todocolor.app.data.local

import android.content.Context
import jp.todocolor.core.store.AppStore

fun AppStore.init(context: Context) = init(context.filesDir)
