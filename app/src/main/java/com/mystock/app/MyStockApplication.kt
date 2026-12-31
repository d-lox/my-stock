package com.mystock.app

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.mystock.app.data.db.MyStockDatabase

class MyStockApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Keep locales synchronized with the app_prefs selection on cold start.
        Thread {
            val saved = runCatching {
                MyStockDatabase.getInstance(this).prefsDao().getAllPrefs()
                    .firstOrNull { it.key == "language" }?.value ?: "hi"
            }.getOrDefault("hi")
            Handler(Looper.getMainLooper()).post {
                runCatching {
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(saved))
                }
            }
        }.start()
    }
}
