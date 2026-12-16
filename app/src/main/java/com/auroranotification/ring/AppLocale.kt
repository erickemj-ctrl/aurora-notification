package com.auroranotification.ring

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * F40 — Idioma elegido en la app (Sistema/Español/English), aplicado al instante.
 *
 * - API 33+ (la mayoría): LocaleManager del sistema por-app vía reflexión
 *   (sin referencia directa a la clase, para no romper en API 31/32) — cubre
 *   también widgets, tile y etiquetas del sistema.
 * - API 31/32 y como refuerzo: contexto envuelto con la configuración del
 *   idioma en `attachBaseContext` de cada actividad.
 */
object AppLocale {

    /** Envuelve el contexto base con el idioma elegido (si hay elección propia). */
    fun wrap(base: Context): Context {
        val tag = RingSettings.localeTag(base) ?: return base
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }

    /** Aplica la elección al LocaleManager del sistema (API 33+); sin efecto en 31/32. */
    fun refresh(base: Context) {
        if (Build.VERSION.SDK_INT < 33) return
        runCatching {
            val manager = base.getSystemService("locale") ?: return
            val tag = RingSettings.localeTag(base)
            val list: LocaleList = if (tag == null) {
                LocaleList.getEmptyLocaleList()
            } else {
                LocaleList(Locale.forLanguageTag(tag))
            }
            manager.javaClass
                .getMethod("setApplicationLocales", LocaleList::class.java)
                .invoke(manager, list)
        }
    }
}
