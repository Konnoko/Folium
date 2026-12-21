package com.example

import android.app.Application
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Records the last unexpected uncaught exception into private internal storage
 * (`filesDir/last_crash.txt`) so startup bugs on physical devices can be diagnosed
 * without requiring extra permissions or external SDKs.
 */
class FoliumApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val report = "Folium Crash [$stamp] thread=${thread.name}\n$sw"
                File(filesDir, "last_crash.txt").writeText(report.take(16_000))
                Log.e("FoliumCrash", report)
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }
}
