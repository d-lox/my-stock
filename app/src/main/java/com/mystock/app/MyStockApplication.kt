package com.mystock.app

import android.app.Application
import android.content.Intent
import android.os.Process
import java.io.File

class MyStockApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val report = buildString {
                append("MyStock crash on ").append(thread.name).append('\n')
                append(throwable.stackTraceToString())
            }
            runCatching {
                File(filesDir, "crash_log.txt").writeText(report)
                val intent = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    putExtra(MainActivity.EXTRA_CRASH_REPORT, report)
                }
                startActivity(intent)
            }
            Process.killProcess(Process.myPid())
            kotlin.system.exitProcess(10)
        }
    }
}
