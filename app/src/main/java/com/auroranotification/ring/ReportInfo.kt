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
        return """
            Aurora Notification v$version · $codename
            Android: $android
            Dispositivo: $device
            Idioma: $lang

            ¿Qué pasó?
            (Describe aquí el problema y qué esperabas)

            Enlace del grupo de testers: $TELEGRAM_URL
        """.trimIndent()
    }

    fun copyToClipboard(context: Context) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Aurora — reporte", buildText(context)))
        Toast.makeText(
            context,
            "Reporte copiado: pégalo en el grupo de Telegram",
            Toast.LENGTH_LONG
        ).show()
    }
}
