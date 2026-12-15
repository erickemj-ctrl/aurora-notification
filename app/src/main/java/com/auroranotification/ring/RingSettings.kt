package com.auroranotification.ring

import android.content.Context

/**
 * Ajustes persistentes del ring (F2B).
 * Solo SharedPreferences privadas de la app; sin permisos ni red.
 */
object RingSettings {
    private const val PREFS_NAME = "aurora_ring_settings"
    private const val KEY_SIZE_DP = "ring_size_dp"

    const val MIN_SIZE_DP = 36f
    const val MAX_SIZE_DP = 80f

    /** Por defecto 54 dp: el usuario indicó que el tamaño original (64 dp) era muy grande. */
    const val DEFAULT_SIZE_DP = 54f

    fun sizeDp(context: Context): Float =
        prefs(context).getFloat(KEY_SIZE_DP, DEFAULT_SIZE_DP)

    fun setSizeDp(context: Context, value: Float) {
        prefs(context).edit()
            .putFloat(KEY_SIZE_DP, value.coerceIn(MIN_SIZE_DP, MAX_SIZE_DP))
            .apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
