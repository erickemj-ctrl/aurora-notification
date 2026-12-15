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

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
