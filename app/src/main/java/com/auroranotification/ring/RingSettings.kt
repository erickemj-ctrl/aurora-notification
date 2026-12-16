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
        // F17/F18: los widgets del escritorio reflejan el tema actual.
        runCatching { WidgetCommon.updateAll(context) }
    }

    // ---- F17: ocultado manual del ring (tile de ajustes rápidos / widget) ----
    private const val KEY_USER_HIDDEN = "ring_user_hidden"

    /** true = el usuario ocultó el ring (tile); manda sobre todos los demás estados. */
    fun userHidden(context: Context): Boolean =
        prefs(context).getBoolean(KEY_USER_HIDDEN, false)

    fun setUserHidden(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_USER_HIDDEN, value).apply()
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
        SPEED_FAST -> 550
        SPEED_SLOW -> 1500
        else -> 950
    }

    // ---- F16: porcentaje de batería, horario, háptica ----
    private const val KEY_SHOW_PCT = "ring_show_pct"
    private const val KEY_DND_ENABLED = "ring_dnd_enabled"
    private const val KEY_DND_START = "ring_dnd_start"
    private const val KEY_DND_END = "ring_dnd_end"
    private const val KEY_HAPTICS = "ring_haptics"
    private const val KEY_PRESETS = "ring_presets"

    fun showBatteryPct(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SHOW_PCT, false)

    fun setShowBatteryPct(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_SHOW_PCT, value).apply()
    }

    /** Modo "No molestar" por horario (minutos desde medianoche). */
    fun dndEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DND_ENABLED, false)

    fun setDndEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_DND_ENABLED, value).apply()
    }

    fun dndStartMin(context: Context): Int =
        prefs(context).getInt(KEY_DND_START, 22 * 60)

    fun dndEndMin(context: Context): Int =
        prefs(context).getInt(KEY_DND_END, 8 * 60)

    fun setDndRange(context: Context, startMin: Int, endMin: Int) {
        prefs(context).edit()
            .putInt(KEY_DND_START, startMin.coerceIn(0, 1439))
            .putInt(KEY_DND_END, endMin.coerceIn(0, 1439))
            .apply()
    }

    /** ¿Estamos dentro de la ventana de silencio? (admite rangos que cruzan medianoche) */
    fun inDndWindow(context: Context): Boolean {
        if (!dndEnabled(context)) return false
        val now = java.util.Calendar.getInstance()
        val min = now.get(java.util.Calendar.HOUR_OF_DAY) * 60 + now.get(java.util.Calendar.MINUTE)
        val s = dndStartMin(context)
        val e = dndEndMin(context)
        return if (s <= e) min in s until e else (min >= s || min < e)
    }

    fun hapticsEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_HAPTICS, true)

    fun setHapticsEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_HAPTICS, value).apply()
    }

    // ---- F16c: gestos en el ring (opcional) ----
    private const val KEY_TOUCH = "ring_touch_enabled"

    fun touchEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_TOUCH, true)

    fun setTouchEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_TOUCH, value).apply()
    }

    // ---- F20: guía de inicio (onboarding, solo la primera vez) ----
    private const val KEY_ONBOARDING_DONE = "ring_onboarding_done"

    fun onboardingDone(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ONBOARDING_DONE, false)

    fun setOnboardingDone(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_ONBOARDING_DONE, value).apply()
    }

    // ---- F22: modo de visualización (ring clásico / Dynamic Island) ----
    private const val KEY_DISPLAY_MODE = "ring_display_mode"
    const val MODE_RING = "ring"
    const val MODE_ISLAND = "island"

    fun displayMode(context: Context): String =
        prefs(context).getString(KEY_DISPLAY_MODE, MODE_RING) ?: MODE_RING

    fun setDisplayMode(context: Context, value: String) {
        prefs(context).edit().putString(KEY_DISPLAY_MODE, value).apply()
    }

    // ---- F23: posición y tamaño de la isla ----
    private const val KEY_ISLAND_POSITION = "ring_island_position"
    const val ISLAND_POS_BAR = "bar"
    const val ISLAND_POS_BELOW = "below"

    fun islandPosition(context: Context): String =
        prefs(context).getString(KEY_ISLAND_POSITION, ISLAND_POS_BAR) ?: ISLAND_POS_BAR

    fun setIslandPosition(context: Context, value: String) {
        prefs(context).edit().putString(KEY_ISLAND_POSITION, value).apply()
    }

    // ---- F26: posición de la cámara (centro / derecha / izquierda) ----
    private const val KEY_ISLAND_CAM_POS = "ring_island_campos"
    const val ISLAND_CAM_CENTER = "center"
    const val ISLAND_CAM_RIGHT = "right"
    const val ISLAND_CAM_LEFT = "left"

    fun islandCamPos(context: Context): String =
        prefs(context).getString(KEY_ISLAND_CAM_POS, ISLAND_CAM_CENTER) ?: ISLAND_CAM_CENTER

    fun setIslandCamPos(context: Context, value: String) {
        prefs(context).edit().putString(KEY_ISLAND_CAM_POS, value).apply()
    }

    private const val KEY_ISLAND_SCALE = "ring_island_scale"
    const val ISLAND_SCALE_S = 0.85f
    const val ISLAND_SCALE_M = 1f
    const val ISLAND_SCALE_L = 1.18f

    fun islandScale(context: Context): Float =
        prefs(context).getFloat(KEY_ISLAND_SCALE, ISLAND_SCALE_M)

    fun setIslandScale(context: Context, value: Float) {
        prefs(context).edit().putFloat(KEY_ISLAND_SCALE, value).apply()
    }

    // ---- F23: ocultar en horizontal ----
    private const val KEY_HIDE_LANDSCAPE = "ring_hide_landscape"

    fun hideInLandscape(context: Context): Boolean =
        prefs(context).getBoolean(KEY_HIDE_LANDSCAPE, false)

    fun setHideInLandscape(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_HIDE_LANDSCAPE, value).apply()
    }

    // ---- F16: escenas (presets) ----

    /** Guarda una escena con nombre (JSON con todos los ajustes visuales). */
    fun savePreset(context: Context, name: String, data: org.json.JSONObject) {
        val all = org.json.JSONObject(
            prefs(context).getString(KEY_PRESETS, "{}") ?: "{}"
        )
        all.put(name, data)
        prefs(context).edit().putString(KEY_PRESETS, all.toString()).apply()
    }

    fun deletePreset(context: Context, name: String) {
        val all = org.json.JSONObject(
            prefs(context).getString(KEY_PRESETS, "{}") ?: "{}"
        )
        all.remove(name)
        prefs(context).edit().putString(KEY_PRESETS, all.toString()).apply()
    }

    fun presetNames(context: Context): List<String> {
        val all = org.json.JSONObject(
            prefs(context).getString(KEY_PRESETS, "{}") ?: "{}"
        )
        return all.keys().asSequence().toList().sorted()
    }

    fun getPreset(context: Context, name: String): org.json.JSONObject? =
        runCatching {
            val all = org.json.JSONObject(prefs(context).getString(KEY_PRESETS, "{}") ?: "{}")
            all.optJSONObject(name)
        }.getOrNull()

    /** Snapshot de los ajustes visuales actuales como escena. */
    fun currentAsPreset(context: Context): org.json.JSONObject {
        val custom = RingTheme.custom
        return org.json.JSONObject().apply {
            put("themeId", themeId(context))
            if (custom != null) {
                put("custom", listOf(
                    custom.glyph, custom.dotOn, custom.dotOff,
                    custom.batteryTrack, custom.glow, custom.accent
                ).joinToString(","))
            }
            put("size", sizeDp(context).toDouble())
            put("glyph", glyphScale(context).toDouble())
            put("posX", posX(context).toDouble())
            put("posY", posY(context).toDouble())
            put("animStyle", animStyle(context))
            put("animSpeed", animSpeed(context))
            put("showPct", showBatteryPct(context))
        }
    }

    /** Aplica una escena guardada. */
    fun applyPreset(context: Context, data: org.json.JSONObject) {
        runCatching {
            data.optString("custom").takeIf { it.isNotEmpty() }?.let { csv ->
                val c = csv.split(",").map { it.toInt() }
                RingTheme.setCustom(RingThemeData(
                    id = "custom", name = "Personalizado",
                    glyph = c[0], dotOn = c[1], dotOff = c[2],
                    batteryTrack = c[3], glow = c[4], accent = c[5],
                ))
            }
            setThemeId(context, data.optString("themeId", "aurora"))
            setSizeDp(context, data.optDouble("size", DEFAULT_SIZE_DP.toDouble()).toFloat())
            setGlyphScale(context, data.optDouble("glyph", DEFAULT_GLYPH_SCALE.toDouble()).toFloat())
            val px = data.optDouble("posX", -1.0).toFloat()
            val py = data.optDouble("posY", -1.0).toFloat()
            if (px == DEFAULT_POS || py == DEFAULT_POS) resetPosition(context)
            else setPosition(context, px, py)
            setAnimStyle(context, data.optString("animStyle", ANIM_UNFOLD))
            setAnimSpeed(context, data.optString("animSpeed", SPEED_NORMAL))
            setShowBatteryPct(context, data.optBoolean("showPct", false))
            applyTheme(context)
        }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
