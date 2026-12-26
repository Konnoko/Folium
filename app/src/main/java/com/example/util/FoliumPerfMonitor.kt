package com.example.util

import android.app.Activity
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.FrameMetrics
import android.view.Window
import com.example.BuildConfig

/**
 * Lightweight debug-only frame jank and page-turn timing monitor.
 * Compiled down to no-ops in release builds.
 */
object FoliumPerfMonitor {

    private const val TAG = "FoliumPerf"
    private const val JANK_THRESHOLD_NS = 16_666_667L // ~60 Hz budget

    private val lock = Any()
    private var metricsThread: HandlerThread? = null
    private var metricsHandler: Handler? = null
    private var activeWindow: Window? = null
    private var activeListener: Window.OnFrameMetricsAvailableListener? = null
    private var activeLabel: String = ""
    private val frameDurationsNs = ArrayList<Long>(128)

    fun startTabTransition(activity: Activity?, label: String) {
        if (!BuildConfig.DEBUG || activity == null) return
        val window = activity.window ?: return
        synchronized(lock) {
            stopLocked()
            val handler = metricsHandler ?: HandlerThread("FoliumFrameMetrics").let { thread ->
                thread.start()
                metricsThread = thread
                Handler(thread.looper).also { metricsHandler = it }
            }
            activeLabel = label
            activeWindow = window
            frameDurationsNs.clear()
            val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
                val totalNs = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
                if (totalNs > 0L) {
                    synchronized(lock) {
                        frameDurationsNs.add(totalNs)
                    }
                }
            }
            activeListener = listener
            runCatching { window.addOnFrameMetricsAvailableListener(listener, handler) }
        }
    }

    fun stopTabTransition() {
        if (!BuildConfig.DEBUG) return
        synchronized(lock) {
            stopLocked()
        }
    }

    private fun stopLocked() {
        val window = activeWindow
        val listener = activeListener
        activeWindow = null
        activeListener = null
        if (window != null && listener != null) {
            runCatching { window.removeOnFrameMetricsAvailableListener(listener) }
        }
        if (frameDurationsNs.isNotEmpty()) {
            val sorted = frameDurationsNs.sorted()
            val total = sorted.size
            val janky = sorted.count { it > JANK_THRESHOLD_NS }
            val p90Ms = sorted[((total - 1) * 9 / 10).coerceIn(0, total - 1)] / 1_000_000.0
            val maxMs = sorted.last() / 1_000_000.0
            Log.d(
                TAG,
                String.format(
                    "Tab[%s]: frames=%d janky=%d (%.1f%%) p90=%.1fms max=%.1fms",
                    activeLabel,
                    total,
                    janky,
                    janky * 100.0 / total,
                    p90Ms,
                    maxMs
                )
            )
            frameDurationsNs.clear()
        }
    }

    fun logPdfPageTurn(pageIndex: Int, totalPages: Int, durationMs: Long, cacheHit: Boolean) {
        if (!BuildConfig.DEBUG) return
        Log.d(
            TAG,
            "PDF page=${pageIndex + 1}/$totalPages renderMs=$durationMs cacheHit=$cacheHit"
        )
    }
}
