package com.auroranotification.ring

import android.graphics.Color

/**
 * F6 / REQ-009 — Tema visual de Aurora Notification.
 *
 * Combinación acordada por el usuario:
 * - Estructura fiel a la referencia (iPhone Duo): arco + 4 puntos + glifos blancos.
 * - Piel Aurora neón: acentos verde Aurora → cian (carga con degradado, glow
 *   sutil) y pantallas de la app en oscuro con acentos neón.
 *
 * Todos los colores del producto viven aquí: cambiar un tono es cambiar una línea.
 */
object RingTheme {

    // --- Ring (estructura fiel a la referencia) ---
    const val GLYPH = Color.WHITE
    const val BATTERY_FILL = Color.WHITE
    val BATTERY_TRACK: Int = Color.argb(60, 255, 255, 255)
    val SIGNAL_OFF: Int = Color.argb(60, 255, 255, 255)

    // --- Acentos Aurora neón ---
    val ACCENT_GREEN: Int = Color.rgb(87, 230, 166)    // verde Aurora
    val ACCENT_CYAN: Int = Color.rgb(53, 217, 255)     // cian Aurora
    val ACCENT_VIOLET: Int = Color.rgb(167, 139, 250)  // violeta Aurora (toques)
    val CHARGING_START: Int = ACCENT_GREEN              // degradado de carga
    val CHARGING_END: Int = ACCENT_CYAN
    val GLOW: Int = Color.argb(46, 87, 230, 166)        // glow sutil del ring

    // --- Pantallas de la app (oscuro Aurora) ---
    val SCREEN_BG: Int = Color.rgb(16, 20, 26)
    val SURFACE: Int = Color.rgb(26, 32, 40)            // tarjetas/botones
    val TEXT_PRIMARY: Int = Color.rgb(232, 238, 242)
    val TEXT_SECONDARY: Int = Color.argb(178, 232, 238, 242)

    // --- Pantalla del mockup (Reubicar) ---
    val MOCKUP_SCREEN: Int = Color.rgb(18, 26, 34)
}
