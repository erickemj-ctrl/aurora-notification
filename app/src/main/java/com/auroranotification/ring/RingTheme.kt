package com.auroranotification.ring

import android.graphics.Color

/**
 * F7 / REQ-009 — Temas visuales de Aurora Notification.
 *
 * - El color del arco de batería es SEMÁNTICO por nivel (siempre):
 *   100–50% verde · 50–25% amarillo · <25% rojo.
 * - Cada tema define los colores "decorativos": puntos de señal, glifos,
 *   acentos, glow y degradado de carga. Añadir un tema = añadir un objeto.
 */
data class RingThemeData(
    val id: String,
    val name: String,
    /** Glifos del centro (Wi-Fi, 4G/5G, nota). */
    val glyph: Int,
    /** Puntos de señal: encendidos / apagados. */
    val dotOn: Int,
    val dotOff: Int,
    /** Pista (arco apagado) de batería. */
    val batteryTrack: Int,
    /** Glow sutil mientras carga. */
    val glow: Int,
    /** Acento de pantallas y punto de reubicación. */
    val accent: Int,
)

object RingTheme {

    // ---- Semántica de nivel de batería (común a todos los temas) ----
    val BATTERY_GOOD: Int = Color.rgb(80, 220, 130)    // 100–50 %
    val BATTERY_MID: Int = Color.rgb(255, 197, 61)     // 50–25 %
    val BATTERY_LOW: Int = Color.rgb(255, 107, 107)    // < 25 %

    fun batteryColorFor(pct: Int): Int = when {
        pct > 50 -> BATTERY_GOOD
        pct > 25 -> BATTERY_MID
        else -> BATTERY_LOW
    }

    // ---- Temas ----
    val AURORA = RingThemeData(
        id = "aurora", name = "Aurora",
        glyph = Color.WHITE,
        dotOn = Color.WHITE,
        dotOff = Color.argb(60, 255, 255, 255),
        batteryTrack = Color.argb(60, 255, 255, 255),
        glow = Color.argb(46, 87, 230, 166),
        accent = Color.rgb(87, 230, 166),
    )

    val NEON = RingThemeData(
        id = "neon", name = "Neón",
        glyph = Color.rgb(210, 248, 255),
        dotOn = Color.rgb(53, 217, 255),
        dotOff = Color.argb(50, 53, 217, 255),
        batteryTrack = Color.argb(50, 53, 217, 255),
        glow = Color.argb(60, 53, 217, 255),
        accent = Color.rgb(53, 217, 255),
    )

    val FIEL = RingThemeData(
        id = "fiel", name = "Fiel Apple",
        glyph = Color.WHITE,
        dotOn = Color.WHITE,
        dotOff = Color.argb(60, 255, 255, 255),
        batteryTrack = Color.argb(60, 255, 255, 255),
        glow = Color.argb(26, 255, 255, 255),
        accent = Color.rgb(232, 238, 242),
    )

    val VIOLETA = RingThemeData(
        id = "violeta", name = "Violeta",
        glyph = Color.rgb(241, 236, 255),
        dotOn = Color.rgb(167, 139, 250),
        dotOff = Color.argb(50, 167, 139, 250),
        batteryTrack = Color.argb(50, 167, 139, 250),
        glow = Color.argb(55, 167, 139, 250),
        accent = Color.rgb(167, 139, 250),
    )

    /** Todos los temas, en el orden del selector. */
    val ALL = listOf(AURORA, NEON, FIEL, VIOLETA)

    /** Tema activo (persistido en RingSettings; por defecto Aurora). */
    @Volatile
    var current: RingThemeData = AURORA
        private set

    fun select(id: String) {
        current = ALL.firstOrNull { it.id == id } ?: AURORA
    }

    // ---- Constantes de pantallas (comunes) ----
    val SCREEN_BG: Int = Color.rgb(16, 20, 26)
    val TEXT_PRIMARY: Int = Color.rgb(232, 238, 242)
    val TEXT_SECONDARY: Int = Color.argb(178, 232, 238, 242)
    val MOCKUP_SCREEN: Int = Color.rgb(18, 26, 34)
}
