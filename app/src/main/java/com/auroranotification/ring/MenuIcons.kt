package com.auroranotification.ring

import android.content.Context

/**
 * F72/F80 — Paquetes de iconos del menú de ajustes (nombres reales).
 *
 * Cinco sets elegibles en Ajustes → Apariencia → «Iconos del menú»:
 *  - **eclipse** → Set 1 «Eclipse5.0»       (`ic_eclipse_*`)
 *  - **aurora**  → Set 2 «Aurora Ring»      (`ic_aurora_*`)   [por defecto]
 *  - **set3**    → Set 3 «Aurora Ring v2»   (`ic_set3_*`)
 *  - **set4**    → Set 4 «Aurora Origin8.0» (`ic_set4_*`)
 *  - **set6**    → Set 6 «Aurora Singularity7.0» (`ic_set6_*`)
 *
 * El «Set 5» recibido es una copia BYTE-IDÉNTICA del Set1 (Eclipse5.0,
 * mismo SHA256) — no se duplica en el selector.
 *
 * Solo se usan las variantes monocromas (tinte del tema); los sets traen
 * también variantes glow que quedan en `Iconos/` por si se ofrecen luego.
 * Los nombres coinciden con el catálogo de27 iconos de los sets originales.
 */
object MenuIcons {

    private fun map(
        a: Int, an: Int, ac: Int, b: Int, p: Int, pv: Int, i: Int, g: Int,
        m: Int, s: Int, c: Int, t: Int, msg: Int, d: Int, pl: Int, pa: Int,
        pr: Int, nx: Int, fl: Int, bell: Int, th: Int, ch: Int, bc: Int,
        se: Int, bk: Int, cl: Int, ck: Int,
    ): Map<String, Int> = mapOf(
        "appearance" to a, "animations" to an, "actions" to ac, "behavior" to b,
        "position" to p, "privacy" to pv, "info" to i, "glance" to g,
        "media" to m, "skip" to s, "compass" to c, "timer" to t,
        "message" to msg, "demo" to d, "play" to pl, "pause" to pa,
        "prev" to pr, "next" to nx, "flash" to fl, "bell" to bell,
        "theme" to th, "charging" to ch, "bolt_center" to bc, "search" to se,
        "back" to bk, "close" to cl, "check" to ck,
    )

    /** Set2 — Aurora Ring (por defecto). */
    private val SET_AURORA = map(
        R.drawable.ic_aurora_appearance, R.drawable.ic_aurora_animations,
        R.drawable.ic_aurora_actions, R.drawable.ic_aurora_behavior,
        R.drawable.ic_aurora_position, R.drawable.ic_aurora_privacy,
        R.drawable.ic_aurora_info, R.drawable.ic_aurora_glance,
        R.drawable.ic_aurora_media, R.drawable.ic_aurora_skip,
        R.drawable.ic_aurora_compass, R.drawable.ic_aurora_timer,
        R.drawable.ic_aurora_message, R.drawable.ic_aurora_demo,
        R.drawable.ic_aurora_play, R.drawable.ic_aurora_pause,
        R.drawable.ic_aurora_prev, R.drawable.ic_aurora_next,
        R.drawable.ic_aurora_flash, R.drawable.ic_aurora_bell,
        R.drawable.ic_aurora_theme, R.drawable.ic_aurora_charging,
        R.drawable.ic_aurora_bolt_center, R.drawable.ic_aurora_search,
        R.drawable.ic_aurora_back, R.drawable.ic_aurora_close,
        R.drawable.ic_aurora_check,
    )

    /** Set1 — Eclipse5.0. */
    private val SET_ECLIPSE = map(
        R.drawable.ic_eclipse_appearance, R.drawable.ic_eclipse_animations,
        R.drawable.ic_eclipse_actions, R.drawable.ic_eclipse_behavior,
        R.drawable.ic_eclipse_position, R.drawable.ic_eclipse_privacy,
        R.drawable.ic_eclipse_info, R.drawable.ic_eclipse_glance,
        R.drawable.ic_eclipse_media, R.drawable.ic_eclipse_skip,
        R.drawable.ic_eclipse_compass, R.drawable.ic_eclipse_timer,
        R.drawable.ic_eclipse_message, R.drawable.ic_eclipse_demo,
        R.drawable.ic_eclipse_play, R.drawable.ic_eclipse_pause,
        R.drawable.ic_eclipse_prev, R.drawable.ic_eclipse_next,
        R.drawable.ic_eclipse_flash, R.drawable.ic_eclipse_bell,
        R.drawable.ic_eclipse_theme, R.drawable.ic_eclipse_charging,
        R.drawable.ic_eclipse_bolt_center, R.drawable.ic_eclipse_search,
        R.drawable.ic_eclipse_back, R.drawable.ic_eclipse_close,
        R.drawable.ic_eclipse_check,
    )

    /** Set3 — Aurora Ring v2 (variantes anim/ring del set, no usadas). */
    private val SET_3 = map(
        R.drawable.ic_set3_appearance, R.drawable.ic_set3_animations,
        R.drawable.ic_set3_actions, R.drawable.ic_set3_behavior,
        R.drawable.ic_set3_position, R.drawable.ic_set3_privacy,
        R.drawable.ic_set3_info, R.drawable.ic_set3_glance,
        R.drawable.ic_set3_media, R.drawable.ic_set3_skip,
        R.drawable.ic_set3_compass, R.drawable.ic_set3_timer,
        R.drawable.ic_set3_message, R.drawable.ic_set3_demo,
        R.drawable.ic_set3_play, R.drawable.ic_set3_pause,
        R.drawable.ic_set3_prev, R.drawable.ic_set3_next,
        R.drawable.ic_set3_flash, R.drawable.ic_set3_bell,
        R.drawable.ic_set3_theme, R.drawable.ic_set3_charging,
        R.drawable.ic_set3_bolt_center, R.drawable.ic_set3_search,
        R.drawable.ic_set3_back, R.drawable.ic_set3_close,
        R.drawable.ic_set3_check,
    )

    /** Set4 — Aurora Origin8.0 (extras: copy/home/plus/reset/ring/trash). */
    private val SET_4 = map(
        R.drawable.ic_set4_appearance, R.drawable.ic_set4_animations,
        R.drawable.ic_set4_actions, R.drawable.ic_set4_behavior,
        R.drawable.ic_set4_position, R.drawable.ic_set4_privacy,
        R.drawable.ic_set4_info, R.drawable.ic_set4_glance,
        R.drawable.ic_set4_media, R.drawable.ic_set4_skip,
        R.drawable.ic_set4_compass, R.drawable.ic_set4_timer,
        R.drawable.ic_set4_message, R.drawable.ic_set4_demo,
        R.drawable.ic_set4_play, R.drawable.ic_set4_pause,
        R.drawable.ic_set4_prev, R.drawable.ic_set4_next,
        R.drawable.ic_set4_flash, R.drawable.ic_set4_bell,
        R.drawable.ic_set4_theme, R.drawable.ic_set4_charging,
        R.drawable.ic_set4_bolt_center, R.drawable.ic_set4_search,
        R.drawable.ic_set4_back, R.drawable.ic_set4_close,
        R.drawable.ic_set4_check,
    )

    /** Set6 — Aurora Singularity7.0 (catálogo de34, mismas27 claves). */
    private val SET_6 = map(
        R.drawable.ic_set6_appearance, R.drawable.ic_set6_animations,
        R.drawable.ic_set6_actions, R.drawable.ic_set6_behavior,
        R.drawable.ic_set6_position, R.drawable.ic_set6_privacy,
        R.drawable.ic_set6_info, R.drawable.ic_set6_glance,
        R.drawable.ic_set6_media, R.drawable.ic_set6_skip,
        R.drawable.ic_set6_compass, R.drawable.ic_set6_timer,
        R.drawable.ic_set6_message, R.drawable.ic_set6_demo,
        R.drawable.ic_set6_play, R.drawable.ic_set6_pause,
        R.drawable.ic_set6_prev, R.drawable.ic_set6_next,
        R.drawable.ic_set6_flash, R.drawable.ic_set6_bell,
        R.drawable.ic_set6_theme, R.drawable.ic_set6_charging,
        R.drawable.ic_set6_bolt_center, R.drawable.ic_set6_search,
        R.drawable.ic_set6_back, R.drawable.ic_set6_close,
        R.drawable.ic_set6_check,
    )

    /** Orden del selector (nombres reales en strings icon_pack_*). */
    val ORDER = listOf("eclipse", "aurora", "set3", "set4", "set6")

    private val PACKS = mapOf(
        "aurora" to SET_AURORA,
        "eclipse" to SET_ECLIPSE,
        "set3" to SET_3,
        "set4" to SET_4,
        "set6" to SET_6,
    )

    /** Recurso drawable del icono [name] para el paquete activo. */
    fun res(context: Context, name: String): Int {
        val pack = RingSettings.iconPack(context)
        return PACKS[pack]?.get(name) ?: SET_AURORA.getValue(name)
    }
}
