package com.example.reader

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Immutable

enum class TranslatorTarget(val displayName: String, val packageName: String) {
    DEEPL("DeepL", "com.deepl.mobiletranslator"),
    GOOGLE_TRANSLATE("Google Traductor", "com.google.android.apps.translate")
}

@Immutable
data class TranslatorAvailability(
    val deeplInstalled: Boolean,
    val googleInstalled: Boolean
)

sealed interface TranslatorLaunchResult {
    data object Launched : TranslatorLaunchResult
    data class AppNotInstalled(val target: TranslatorTarget) : TranslatorLaunchResult
    data class Error(val message: String) : TranslatorLaunchResult
}

object TranslatorLauncher {

    fun checkAvailability(context: Context): TranslatorAvailability {
        return TranslatorAvailability(
            deeplInstalled = isPackageInstalled(context, TranslatorTarget.DEEPL.packageName),
            googleInstalled = isPackageInstalled(context, TranslatorTarget.GOOGLE_TRANSLATE.packageName)
        )
    }

    private fun isPackageInstalled(context: Context, packageName: String): Boolean {
        val pm = context.packageManager
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun launchTranslator(
        context: Context,
        text: String,
        target: TranslatorTarget
    ): TranslatorLaunchResult {
        val cleanText = text.trim()
        if (cleanText.isBlank()) {
            return TranslatorLaunchResult.Error("Selecciona una palabra o frase primero.")
        }

        val pm = context.packageManager
        val installed = isPackageInstalled(context, target.packageName)
        if (!installed) {
            return TranslatorLaunchResult.AppNotInstalled(target)
        }

        // 1. Prefer ACTION_PROCESS_TEXT (used by DeepL and Google Translate selection menus)
        val processTextIntent = Intent(Intent.ACTION_PROCESS_TEXT).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_PROCESS_TEXT, cleanText)
            putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
            setPackage(target.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (processTextIntent.resolveActivity(pm) != null) {
            return runCatching {
                context.startActivity(processTextIntent)
                TranslatorLaunchResult.Launched
            }.getOrElse { TranslatorLaunchResult.Error("No se pudo abrir ${target.displayName}.") }
        }

        // 2. Try ACTION_TRANSLATE (supported by Google Translate)
        if (target == TranslatorTarget.GOOGLE_TRANSLATE) {
            val translateIntent = Intent("android.intent.action.TRANSLATE").apply {
                putExtra(Intent.EXTRA_TEXT, cleanText)
                setPackage(target.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (translateIntent.resolveActivity(pm) != null) {
                return runCatching {
                    context.startActivity(translateIntent)
                    TranslatorLaunchResult.Launched
                }.getOrElse { TranslatorLaunchResult.Error("No se pudo abrir ${target.displayName}.") }
            }
        }

        // 3. Fallback to ACTION_SEND targeted explicitly at the translator package
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, cleanText)
            setPackage(target.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (sendIntent.resolveActivity(pm) != null) {
            return runCatching {
                context.startActivity(sendIntent)
                TranslatorLaunchResult.Launched
            }.getOrElse { TranslatorLaunchResult.Error("No se pudo abrir ${target.displayName}.") }
        }

        // 4. Last-resort launch of the app directly after copying or chooser
        val launchIntent = pm.getLaunchIntentForPackage(target.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (launchIntent != null) {
            return runCatching {
                context.startActivity(launchIntent)
                TranslatorLaunchResult.Launched
            }.getOrElse { TranslatorLaunchResult.Error("No se pudo abrir ${target.displayName}.") }
        }

        return TranslatorLaunchResult.AppNotInstalled(target)
    }

    fun launchSystemTextChooser(context: Context, text: String) {
        val cleanText = text.trim()
        if (cleanText.isBlank()) return
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, cleanText)
        }
        val chooser = Intent.createChooser(sendIntent, "Traducir con…").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun openWebTranslator(context: Context, text: String, target: TranslatorTarget) {
        val encoded = Uri.encode(text.trim())
        val url = when (target) {
            TranslatorTarget.DEEPL -> "https://www.deepl.com/translator#auto/es/$encoded"
            TranslatorTarget.GOOGLE_TRANSLATE -> "https://translate.google.com/?sl=auto&tl=es&text=$encoded"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openInPlayStore(context: Context, target: TranslatorTarget) {
        val marketIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=${target.packageName}")
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=${target.packageName}")
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

        runCatching { context.startActivity(marketIntent) }
            .onFailure { runCatching { context.startActivity(webIntent) } }
    }
}
