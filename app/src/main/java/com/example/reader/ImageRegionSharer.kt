package com.example.reader

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream

enum class ExternalImageTarget(val packageName: String) {
    GOOGLE_TRANSLATE("com.google.android.apps.translate"),
    GOOGLE_LENS("com.google.ar.lens")
}

sealed class ImageShareResult {
    data object Launched : ImageShareResult()
    data object LaunchedFallbackChooser : ImageShareResult()
    data class Error(val message: String) : ImageShareResult()
}

/**
 * Exports a high-resolution manga/PDF crop region as a single reusable lossless PNG inside cacheDir
 * and hands it directly to Google Translate or Google Lens via FileProvider.
 */
object ImageRegionSharer {

    private const val SHARED_DIR_NAME = "shared_ocr"
    private const val SHARED_FILE_NAME = "folium_crop.png"
    private const val GOOGLE_APP_PACKAGE = "com.google.android.googlequicksearchbox"

    suspend fun saveCropAsPng(context: Context, bitmap: Bitmap): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(!bitmap.isRecycled && bitmap.width > 0 && bitmap.height > 0) {
                    "Image is empty or unavailable"
                }
                val needsCopy = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    bitmap.config == Bitmap.Config.HARDWARE
                val writable = if (needsCopy) {
                    bitmap.copy(Bitmap.Config.ARGB_8888, false)
                        ?: throw IllegalStateException("Could not copy image")
                } else {
                    bitmap
                }
                try {
                    val dir = File(context.cacheDir, SHARED_DIR_NAME).apply { mkdirs() }
                    val outFile = File(dir, SHARED_FILE_NAME)
                    BufferedOutputStream(FileOutputStream(outFile, false), 64 * 1024).use { out ->
                        check(writable.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                            "Could not compress PNG"
                        }
                        out.flush()
                    }
                    outFile
                } finally {
                    if (writable !== bitmap && !writable.isRecycled) {
                        writable.recycle()
                    }
                }
            }
        }

    fun shareCropImage(
        context: Context,
        pngFile: File,
        target: ExternalImageTarget,
        chooserTitle: String
    ): ImageShareResult {
        val uri: Uri = runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pngFile)
        }.getOrElse { err ->
            return ImageShareResult.Error(err.localizedMessage ?: "FileProvider error")
        }

        val pm = context.packageManager

        fun buildBaseIntent(): Intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("Folium", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        fun tryLaunchPackage(pkg: String): Boolean {
            val intent = buildBaseIntent().apply { setPackage(pkg) }
            if (intent.resolveActivity(pm) == null) return false
            return runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }

        fun tryLaunchLensInsideGoogleApp(): Boolean {
            val probe = buildBaseIntent().apply { setPackage(GOOGLE_APP_PACKAGE) }
            val matches = runCatching {
                pm.queryIntentActivities(probe, 0)
            }.getOrDefault(emptyList())
            val lensActivity = matches.firstOrNull { info ->
                val className = info.activityInfo?.name.orEmpty().lowercase()
                val label = runCatching { info.loadLabel(pm).toString().lowercase() }.getOrDefault("")
                className.contains("lens") || label.contains("lens")
            } ?: return false

            val explicit = buildBaseIntent().apply {
                setClassName(lensActivity.activityInfo.packageName, lensActivity.activityInfo.name)
            }
            return runCatching {
                context.startActivity(explicit)
                true
            }.getOrDefault(false)
        }

        return when (target) {
            ExternalImageTarget.GOOGLE_TRANSLATE -> {
                if (tryLaunchPackage(target.packageName)) {
                    ImageShareResult.Launched
                } else {
                    launchChooserFallback(context, buildBaseIntent(), chooserTitle)
                }
            }
            ExternalImageTarget.GOOGLE_LENS -> {
                if (tryLaunchPackage(target.packageName) || tryLaunchLensInsideGoogleApp()) {
                    ImageShareResult.Launched
                } else {
                    launchChooserFallback(context, buildBaseIntent(), chooserTitle)
                }
            }
        }
    }

    private fun launchChooserFallback(
        context: Context,
        baseIntent: Intent,
        chooserTitle: String
    ): ImageShareResult = runCatching {
        val chooser = Intent.createChooser(baseIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
        ImageShareResult.LaunchedFallbackChooser
    }.getOrElse { err ->
        ImageShareResult.Error(err.localizedMessage ?: "No app available to open image")
    }
}
