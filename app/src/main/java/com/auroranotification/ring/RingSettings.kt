package com.auroranotification.ring

import android.content.Context

/**
 * Ajustes persistentes del ring (F2B/F4).
 * Solo SharedPreferences privadas de la app; sin permisos ni red.
 */
object RingSettings {
    private const val PREFS_NAME = "aurora_ring_settings"
    private const val KEY_SIZE_DP = "ring_size_dp"
    private const val KEY_POS_X = "ring_pos_x"
    private const val KEY_POS_Y = "ring_pos_y"
    private const val KEY_THEME_ID = "ring_theme_id"
    private const val KEY_GLYPH_SCALE = "ring_glyph_scale"
    private const val KEY_CUSTOM_THEME = "ring_custom_theme"

    const val MIN_SIZE_DP = 36f
    const val MAX_SIZE_DP = 80f

    /** Por defecto 54 dp: el usuario indicó que el tamaño original (64 dp) era muy grande. */
    const val DEFAULT_SIZE_DP = 54f

    /** Posición por defecto: esquina superior derecha con margen (comportamiento clásico). */
    const val DEFAULT_POS = -1f

    fun sizeDp(context: Context): Float =
        prefs(context).getFloat(KEY_SIZE_DP, DEFAULT_SIZE_DP)

    fun setSizeDp(context: Context, value: Float) {
        prefs(context).edit()
            .putFloat(KEY_SIZE_DP, value.coerceIn(MIN_SIZE_DP, MAX_SIZE_DP))
            .apply()
    }

    /**
     * Posición del centro del ring como fracción de la pantalla (0..1).
     * [DEFAULT_POS] en cualquiera de las dos = esquina superior derecha.
     */
    fun posX(context: Context): Float = prefs(context).getFloat(KEY_POS_X, DEFAULT_POS)
    fun posY(context: Context): Float = prefs(context).getFloat(KEY_POS_Y, DEFAULT_POS)

    fun setPosition(context: Context, x: Float, y: Float) {
        prefs(context).edit()
            .putFloat(KEY_POS_X, x.coerceIn(0f, 1f))
            .putFloat(KEY_POS_Y, y.coerceIn(0f, 1f))
            .apply()
    }

    fun resetPosition(context: Context) {
        prefs(context).edit()
            .remove(KEY_POS_X)
            .remove(KEY_POS_Y)
            .apply()
    }

    /** F7: tema visual persistido. */
    fun themeId(context: Context): String =
        prefs(context).getString(KEY_THEME_ID, RingTheme.AURORA.id) ?: RingTheme.AURORA.id

    fun setThemeId(context: Context, id: String) {
        prefs(context).edit().putString(KEY_THEME_ID, id).apply()
    }

    /** F8: escala del icono central (0,5–1,5). */
    const val MIN_GLYPH_SCALE = 0.5f
    const val MAX_GLYPH_SCALE = 1.5f
    const val DEFAULT_GLYPH_SCALE = 1.0f

    fun glyphScale(context: Context): Float =
        prefs(context).getFloat(KEY_GLYPH_SCALE, DEFAULT_GLYPH_SCALE)

    fun setGlyphScale(context: Context, value: Float) {
        prefs(context).edit()
            .putFloat(KEY_GLYPH_SCALE, value.coerceIn(MIN_GLYPH_SCALE, MAX_GLYPH_SCALE))
            .apply()
    }

    /** F8: tema personalizado (combinación aleatoria) persistido como CSV de colores. */
    fun saveCustomTheme(context: Context, t: RingThemeData) {
        prefs(context).edit()
            .putString(KEY_CUSTOM_THEME, listOf(
                t.glyph, t.dotOn, t.dotOff, t.batteryTrack, t.glow, t.accent
            ).joinToString(","))
            .apply()
    }

    fun loadCustomTheme(context: Context): RingThemeData? = runCatching {
        val csv = prefs(context).getString(KEY_CUSTOM_THEME, null) ?: return null
        val c = csv.split(",").map { it.toInt() }
        RingThemeData(
            id = "custom", name = "Personalizado",
            glyph = c[0], dotOn = c[1], dotOff = c[2],
            batteryTrack = c[3], glow = c[4], accent = c[5],
        )
    }.getOrNull()

    /** Aplica el tema persistido (incluido el personalizado) al arrancar. */
    fun applyTheme(context: Context) {
        val id = themeId(context)
        if (id == "custom") {
            loadCustomTheme(context)?.let { RingTheme.setCustom(it) }
                ?: RingTheme.select(RingTheme.AURORA.id)
        } else {
            RingTheme.select(id)
        }
    }

    // ---- F11: ocultado automático por app ----
    private const val KEY_HIDDEN_APPS = "ring_hidden_apps"
    private const val KEY_AUTO_HIDE = "ring_auto_hide"

    /** Apps donde el ring se oculta automáticamente (paquetes separados por coma). */
    const val DEFAULT_HIDDEN_APPS =
        "com.android.settings,com.android.permissioncontroller,com.miui.securitycenter"

    fun hiddenApps(context: Context): Set<String> =
        (prefs(context).getString(KEY_HIDDEN_APPS, DEFAULT_HIDDEN_APPS) ?: DEFAULT_HIDDEN_APPS)
            .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun setHiddenApps(context: Context, apps: Set<String>) {
        prefs(context).edit().putString(KEY_HIDDEN_APPS, apps.joinToString(",")).apply()
    }

    fun autoHideEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_HIDE, true)

    fun setAutoHideEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_HIDE, enabled).apply()
    }

    // ---- F13: arranque automático ----
    private const val KEY_AUTO_START = "ring_auto_start"

    fun autoStartEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_START, true)

    fun setAutoStartEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_START, enabled).apply()
    }

    // ---- F15: estilo y velocidad de animación ----
    private const val KEY_ANIM_STYLE = "ring_anim_style"
    private const val KEY_ANIM_SPEED = "ring_anim_speed"

    const val ANIM_UNFOLD = "unfold"
    const val ANIM_SOFT = "soft"
    const val ANIM_CIRCLE = "circle"
    const val ANIM_SPRING = "spring"

    const val SPEED_FAST = "fast"
    const val SPEED_NORMAL = "normal"
    const val SPEED_SLOW = "slow"

    fun animStyle(context: Context): String =
        prefs(context).getString(KEY_ANIM_STYLE, ANIM_UNFOLD) ?: ANIM_UNFOLD

    fun setAnimStyle(context: Context, style: String) {
        prefs(context).edit().putString(KEY_ANIM_STYLE, style).apply()
    }

    fun animSpeed(context: Context): String =
        prefs(context).getString(KEY_ANIM_SPEED, SPEED_NORMAL) ?: SPEED_NORMAL

    fun setAnimSpeed(context: Context, speed: String) {
        prefs(context).edit().putString(KEY_ANIM_SPEED, speed).apply()
    }

    fun animDurationMs(context: Context): Int = when (animSpeed(context)) {
        SPEED_FAST -> 420
        SPEED_SLOW -> 1200
        else -> 750
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
