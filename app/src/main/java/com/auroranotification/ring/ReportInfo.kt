package com.auroranotification.ring

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import java.util.Locale

/**
 * F20 — "Reportar un problema": copia un diagnóstico mínimo y local
 * (versión de la app, Android y modelo) listo para pegar en el grupo de
 * Telegram. Sin telemetría ni conexión: solo el portapapeles del teléfono.
 */
object ReportInfo {

    private const val TELEGRAM_URL = "https://t.me/+aqNAxPRv4L0wZWIx"

    fun buildText(context: Context): String {
        val version = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "?"
        val codename = context.getString(R.string.version_codename)
        val device = listOf(Build.MANUFACTURER, Build.BRAND, Build.MODEL)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
        val android = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        val lang = Locale.getDefault().toLanguageTag()
        // F39: marca actual + textos localizados (diagnóstico para pegar tal cual)
        return listOf(
            "${context.getString(R.string.app_name)} v$version · $codename",
            "Android: $android",
            "${context.getString(R.string.report_device)}: $device",
            "${context.getString(R.string.report_language)}: $lang",
            "",
            context.getString(R.string.report_what_happened),
            context.getString(R.string.report_describe),
            "",
            context.getString(R.string.report_link, TELEGRAM_URL)
        ).joinToString("\n")
    }

    fun copyToClipboard(context: Context) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(
            ClipData.newPlainText(context.getString(R.string.report_clip_label), buildText(context))
        )
        Toast.makeText(
            context,
            context.getString(R.string.report_copied),
            Toast.LENGTH_LONG
        ).show()
    }
}
