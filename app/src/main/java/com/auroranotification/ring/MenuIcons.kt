package com.auroranotification.ring

import android.content.Context

/**
 * F72 — Paquetes de iconos del menú de ajustes.
 *
 * Dos sets disponibles para elegir en Ajustes → Apariencia → «Iconos del
 * menú» (o en cualquier momento):
 *  - **aurora**   → Set 2 «Aurora Ring»   (`ic_aurora_*`)
 *  - **eclipse**  → Set 1 «Aurora Eclipse» (`ic_eclipse_*`)
 *
 * Solo se usan las variantes monocromas (trazo blanco) porque se tiñen con
 * el color del tema/acentos de la app; las variantes glow (cian fijo)
 * quedan en `Iconos/` por si se quieren ofrecer más adelante.
 *
 * Los nombres coinciden con el catálogo de los dos sets (27 iconos).
 */
object MenuIcons {

    /** Set 1 — Aurora Eclipse 5.0 */
    private val ECLIPSE = mapOf(
        "appearance" to R.drawable.ic_eclipse_appearance,
        "animations" to R.drawable.ic_eclipse_animations,
        "actions" to R.drawable.ic_eclipse_actions,
        "behavior" to R.drawable.ic_eclipse_behavior,
        "position" to R.drawable.ic_eclipse_position,
        "privacy" to R.drawable.ic_eclipse_privacy,
        "info" to R.drawable.ic_eclipse_info,
        "glance" to R.drawable.ic_eclipse_glance,
        "media" to R.drawable.ic_eclipse_media,
        "skip" to R.drawable.ic_eclipse_skip,
        "compass" to R.drawable.ic_eclipse_compass,
        "timer" to R.drawable.ic_eclipse_timer,
        "message" to R.drawable.ic_eclipse_message,
        "demo" to R.drawable.ic_eclipse_demo,
        "play" to R.drawable.ic_eclipse_play,
        "pause" to R.drawable.ic_eclipse_pause,
        "prev" to R.drawable.ic_eclipse_prev,
        "next" to R.drawable.ic_eclipse_next,
        "flash" to R.drawable.ic_eclipse_flash,
        "bell" to R.drawable.ic_eclipse_bell,
        "theme" to R.drawable.ic_eclipse_theme,
        "charging" to R.drawable.ic_eclipse_charging,
        "bolt_center" to R.drawable.ic_eclipse_bolt_center,
        "search" to R.drawable.ic_eclipse_search,
        "back" to R.drawable.ic_eclipse_back,
        "close" to R.drawable.ic_eclipse_close,
        "check" to R.drawable.ic_eclipse_check,
    )

    /** Set 2 — Aurora Ring */
    private val AURORA = mapOf(
        "appearance" to R.drawable.ic_aurora_appearance,
        "animations" to R.drawable.ic_aurora_animations,
        "actions" to R.drawable.ic_aurora_actions,
        "behavior" to R.drawable.ic_aurora_behavior,
        "position" to R.drawable.ic_aurora_position,
        "privacy" to R.drawable.ic_aurora_privacy,
        "info" to R.drawable.ic_aurora_info,
        "glance" to R.drawable.ic_aurora_glance,
        "media" to R.drawable.ic_aurora_media,
        "skip" to R.drawable.ic_aurora_skip,
        "compass" to R.drawable.ic_aurora_compass,
        "timer" to R.drawable.ic_aurora_timer,
        "message" to R.drawable.ic_aurora_message,
        "demo" to R.drawable.ic_aurora_demo,
        "play" to R.drawable.ic_aurora_play,
        "pause" to R.drawable.ic_aurora_pause,
        "prev" to R.drawable.ic_aurora_prev,
        "next" to R.drawable.ic_aurora_next,
        "flash" to R.drawable.ic_aurora_flash,
        "bell" to R.drawable.ic_aurora_bell,
        "theme" to R.drawable.ic_aurora_theme,
        "charging" to R.drawable.ic_aurora_charging,
        "bolt_center" to R.drawable.ic_aurora_bolt_center,
        "search" to R.drawable.ic_aurora_search,
        "back" to R.drawable.ic_aurora_back,
        "close" to R.drawable.ic_aurora_close,
        "check" to R.drawable.ic_aurora_check,
    )

    /** Recurso drawable del icono [name] para el paquete activo. */
    fun res(context: Context, name: String): Int {
        val pack = RingSettings.iconPack(context)
        val map = if (pack == "eclipse") ECLIPSE else AURORA
        return map[name] ?: map.getValue("info")
    }
}
