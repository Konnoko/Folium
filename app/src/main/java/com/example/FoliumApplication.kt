package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.reader.CbzEngine
import com.example.reader.PdfEngine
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
 *
 * Also configures Coil's global ImageLoader and trims bitmap page caches on memory pressure.
 */
class FoliumApplication : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        PdfEngine.configureMemoryBudget(this)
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

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "image_cache"))
                    .maxSizeBytes(48L * 1024L * 1024L)
                    .build()
            }
            .allowRgb565(true)
            .respectCacheHeaders(false)
            .crossfade(false)
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
        ) {
            PdfEngine.trimMemory()
            CbzEngine.trimMemory()
        }
    }
}
