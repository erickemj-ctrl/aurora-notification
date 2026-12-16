package com.auroranotification.ring

import android.graphics.Color

/**
 * F7 / REQ-009 — Temas visuales de Aurora Ring.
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

    val SOL = RingThemeData(
        id = "sol", name = "Sol",
        glyph = Color.rgb(255, 244, 224),
        dotOn = Color.rgb(255, 184, 77),
        dotOff = Color.argb(50, 255, 184, 77),
        batteryTrack = Color.argb(50, 255, 184, 77),
        glow = Color.argb(55, 255, 159, 67),
        accent = Color.rgb(255, 184, 77),
    )

    val FUEGO = RingThemeData(
        id = "fuego", name = "Fuego",
        glyph = Color.rgb(255, 237, 238),
        dotOn = Color.rgb(255, 92, 122),
        dotOff = Color.argb(50, 255, 92, 122),
        batteryTrack = Color.argb(50, 255, 92, 122),
        glow = Color.argb(55, 255, 92, 122),
        accent = Color.rgb(255, 92, 122),
    )

    val OCEANO = RingThemeData(
        id = "oceano", name = "Océano",
        glyph = Color.rgb(234, 244, 255),
        dotOn = Color.rgb(79, 168, 255),
        dotOff = Color.argb(50, 79, 168, 255),
        batteryTrack = Color.argb(50, 79, 168, 255),
        glow = Color.argb(55, 79, 168, 255),
        accent = Color.rgb(79, 168, 255),
    )

    val LIMA = RingThemeData(
        id = "lima", name = "Lima",
        glyph = Color.rgb(244, 255, 230),
        dotOn = Color.rgb(184, 241, 74),
        dotOff = Color.argb(50, 184, 241, 74),
        batteryTrack = Color.argb(50, 184, 241, 74),
        glow = Color.argb(55, 184, 241, 74),
        accent = Color.rgb(184, 241, 74),
    )

    val ROSA = RingThemeData(
        id = "rosa", name = "Rosa",
        glyph = Color.rgb(255, 237, 248),
        dotOn = Color.rgb(255, 122, 217),
        dotOff = Color.argb(50, 255, 122, 217),
        batteryTrack = Color.argb(50, 255, 122, 217),
        glow = Color.argb(55, 255, 122, 217),
        accent = Color.rgb(255, 122, 217),
    )

    val HIELO = RingThemeData(
        id = "hielo", name = "Hielo",
        glyph = Color.rgb(240, 252, 255),
        dotOn = Color.rgb(191, 239, 255),
        dotOff = Color.argb(50, 191, 239, 255),
        batteryTrack = Color.argb(50, 191, 239, 255),
        glow = Color.argb(55, 150, 220, 255),
        accent = Color.rgb(150, 220, 255),
    )

    /** Todos los temas fijos, en el orden del selector. */
    val ALL = listOf(AURORA, NEON, FIEL, VIOLETA, SOL, FUEGO, OCEANO, LIMA, ROSA, HIELO)

    /** Tema personalizado (combinación aleatoria, F8). */
    @Volatile
    var custom: RingThemeData? = null
        private set

    fun setCustom(data: RingThemeData) {
        custom = data
        current = data
    }

    /** Tema activo (persistido en RingSettings; por defecto Aurora). */
    @Volatile
    var current: RingThemeData = AURORA
        private set

    fun select(id: String) {
        current = when {
            id == custom?.id -> custom ?: AURORA
            else -> ALL.firstOrNull { it.id == id } ?: AURORA
        }
    }

    /** F50: fija un tema resuelto fuera (p. ej. Material You dinámico). */
    fun useTheme(data: RingThemeData) {
        current = data
    }

    /**
     * F50 — Tema Material You: acento tomado del color primario del wallpaper
     * del sistema (WallpaperColors, API 27+; el fallback es null y quien
     * llama usa Aurora). Se re-resuelve al abrir Ajustes por si cambia el fondo.
     */
    fun materialTheme(context: android.content.Context): RingThemeData? = runCatching {
        if (android.os.Build.VERSION.SDK_INT < 31) return@runCatching null
        val wm = android.app.WallpaperManager.getInstance(context)
        val colors = wm.getWallpaperColors(android.app.WallpaperManager.FLAG_SYSTEM)
            ?: return@runCatching null
        val primary = colors.primaryColor.toArgb()
        val secondary = colors.secondaryColor?.toArgb() ?: primary
        // Glifo: versión casi blanca del primario (misma idea que randomCustom)
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(primary, hsv)
        RingThemeData(
            id = "material", name = "Material",
            glyph = android.graphics.Color.HSVToColor(
                floatArrayOf(hsv[0], hsv[1] * 0.25f, 1f)
            ),
            dotOn = primary,
            dotOff = android.graphics.Color.argb(
                50, android.graphics.Color.red(primary),
                android.graphics.Color.green(primary), android.graphics.Color.blue(primary)
            ),
            batteryTrack = android.graphics.Color.argb(
                50, android.graphics.Color.red(primary),
                android.graphics.Color.green(primary), android.graphics.Color.blue(primary)
            ),
            glow = android.graphics.Color.argb(
                55, android.graphics.Color.red(secondary),
                android.graphics.Color.green(secondary), android.graphics.Color.blue(secondary)
            ),
            accent = primary,
        )
    }.getOrNull()

    /** F50: tema creado por el usuario desde el creador (mismas reglas que randomCustom). */
    fun customFromHues(hueA: Float, hueG: Float, sat: Float): RingThemeData {
        val dotOn = android.graphics.Color.HSVToColor(floatArrayOf(hueA, sat, 0.95f))
        val glowC = android.graphics.Color.HSVToColor(floatArrayOf(hueG, sat * 0.97f, 0.95f))
        return RingThemeData(
            id = "custom", name = "Personalizado",
            glyph = android.graphics.Color.HSVToColor(
                floatArrayOf(hueA, sat * 0.25f, 1f)
            ),
            dotOn = dotOn,
            dotOff = android.graphics.Color.argb(
                50, android.graphics.Color.red(dotOn),
                android.graphics.Color.green(dotOn), android.graphics.Color.blue(dotOn)
            ),
            batteryTrack = android.graphics.Color.argb(
                50, android.graphics.Color.red(dotOn),
                android.graphics.Color.green(dotOn), android.graphics.Color.blue(dotOn)
            ),
            glow = android.graphics.Color.argb(
                55, android.graphics.Color.red(glowC),
                android.graphics.Color.green(glowC), android.graphics.Color.blue(glowC)
            ),
            accent = dotOn,
        )
    }

    /**
     * F8: combinación aleatoria de colores (misma semántica de batería).
     * Dos tonos relacionados: uno para puntos/acento, otro para el glow.
     */
    fun randomCustom(): RingThemeData {
        val r = java.util.Random()
        val h1 = r.nextFloat() * 360f
        val h2 = (h1 + 40f + r.nextFloat() * 140f) % 360f
        val dotOn = Color.HSVToColor(floatArrayOf(h1, 0.72f, 0.95f))
        val glowC = Color.HSVToColor(floatArrayOf(h2, 0.70f, 0.95f))
        return RingThemeData(
            id = "custom", name = "Personalizado",
            glyph = Color.HSVToColor(floatArrayOf(h1, 0.18f, 1.0f)),
            dotOn = dotOn,
            dotOff = Color.argb(50, Color.red(dotOn), Color.green(dotOn), Color.blue(dotOn)),
            batteryTrack = Color.argb(50, Color.red(dotOn), Color.green(dotOn), Color.blue(dotOn)),
            glow = Color.argb(55, Color.red(glowC), Color.green(glowC), Color.blue(glowC)),
            accent = dotOn,
        )
    }

    // ---- Constantes de pantallas (comunes) ----
    val SCREEN_BG: Int = Color.BLACK   // F10: negro puro
    val TEXT_PRIMARY: Int = Color.rgb(232, 238, 242)
    val TEXT_SECONDARY: Int = Color.argb(178, 232, 238, 242)
    val MOCKUP_SCREEN: Int = Color.rgb(18, 26, 34)
}
