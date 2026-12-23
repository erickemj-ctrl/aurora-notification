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
        // F123 (B9): cambiar de tema invalida la escena activa que mostraban
        // los widgets. `applyPreset` llama a esto y después el llamante vuelve
        // a fijar la escena, así que aplicar una escena sí la conserva.
        prefs(context).edit().putString(KEY_THEME_ID, id)
            .remove(KEY_ACTIVE_SCENE)
            .apply()
    }

    // ---- F123 (B9): escena activa (la muestran los botones de escena) ----
    private const val KEY_ACTIVE_SCENE = "ring_active_scene"

    /** Nombre de la escena aplicada, o "" si no hay. */
    fun activeScene(context: Context): String =
        prefs(context).getString(KEY_ACTIVE_SCENE, "") ?: ""

    fun setActiveScene(context: Context, name: String) {
        prefs(context).edit().putString(KEY_ACTIVE_SCENE, name).apply()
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
        when (id) {
            "custom" -> loadCustomTheme(context)?.let { RingTheme.setCustom(it) }
                ?: RingTheme.select(RingTheme.AURORA.id)
            // F50: Material You se re-resuelve del wallpaper en cada arranque
            "material" -> RingTheme.materialTheme(context)?.let { RingTheme.useTheme(it) }
                ?: RingTheme.select(RingTheme.AURORA.id)
            else -> RingTheme.select(id)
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
    // F40: estilos nuevos
    const val ANIM_SPIN = "spin"
    const val ANIM_SLIDE = "slide"
    const val ANIM_WAVE = "wave"
    const val ANIM_POP = "pop"
    // F98: estilos nuevos (Eclipse, Flujo, Gotas)
    const val ANIM_ECLIPSE = "eclipse"
    const val ANIM_FLOW = "flow"
    const val ANIM_DROPS = "drops"

    const val SPEED_FAST = "fast"
    const val SPEED_NORMAL = "normal"
    const val SPEED_SLOW = "slow"
    const val SPEED_SUPER_SLOW = "superSlow"

    fun animStyle(context: Context): String =
        prefs(context).getString(KEY_ANIM_STYLE, ANIM_UNFOLD) ?: ANIM_UNFOLD

    fun setAnimStyle(context: Context, style: String) {
        prefs(context).edit().putString(KEY_ANIM_STYLE, style).apply()
    }

    // F113: animación al OCULTAR el ring — «folding» (por defecto),
    // «folding2» (plegado mejorado) o «fade» (fundido clásico). Es un
    // ajuste PROPIO: no toca los despliegues folding existentes (media,
    // acciones rápidas, burbuja) ni el estilo de entrada.
    private const val KEY_HIDE_ANIM = "ring_hide_anim"
    const val HIDE_FOLDING = "folding"
    const val HIDE_FOLDING2 = "folding2"
    const val HIDE_FADE = "fade"

    fun hideAnimStyle(context: Context): String =
        prefs(context).getString(KEY_HIDE_ANIM, HIDE_FOLDING) ?: HIDE_FOLDING

    fun setHideAnimStyle(context: Context, value: String) {
        prefs(context).edit().putString(KEY_HIDE_ANIM, value).apply()
    }

    fun animSpeed(context: Context): String =
        prefs(context).getString(KEY_ANIM_SPEED, SPEED_NORMAL) ?: SPEED_NORMAL

    fun setAnimSpeed(context: Context, speed: String) {
        prefs(context).edit().putString(KEY_ANIM_SPEED, speed).apply()
    }

    fun animDurationMs(context: Context): Int = when (animSpeed(context)) {
        SPEED_FAST -> 550
        SPEED_SLOW -> 1500
        SPEED_SUPER_SLOW -> 2600   // F40: velocidad súper lenta
        else -> 950
    }

    // ---- F40: interruptores de animación en Ajustes ----
    private const val KEY_ANIM_ENABLED = "ring_anim_enabled"
    private const val KEY_CHARGE_ANIM = "ring_charge_anim_enabled"

    /** Animaciones de entrada/salida del ring (desactivado = instantáneo). */
    fun animEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ANIM_ENABLED, true)

    fun setAnimEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_ANIM_ENABLED, value).apply()
    }

    /** Pulso + segmento viajero mientras carga (desactivado = arco azul fijo, menos gasto). */
    fun chargingAnimEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_CHARGE_ANIM, true)

    fun setChargingAnimEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_CHARGE_ANIM, value).apply()
    }

    // ---- F40: idioma elegido en la app (sistema/es/en) ----
    private const val KEY_APP_LANG = "ring_app_lang"

    const val LANG_SYSTEM = "system"
    const val LANG_ES = "es"
    const val LANG_EN = "en"

    fun appLang(context: Context): String =
        prefs(context).getString(KEY_APP_LANG, LANG_SYSTEM) ?: LANG_SYSTEM

    fun setAppLang(context: Context, value: String) {
        prefs(context).edit().putString(KEY_APP_LANG, value).apply()
    }

    /** Tag BCP47 a aplicar, o null si sigue al sistema. */
    fun localeTag(context: Context): String? = when (appLang(context)) {
        LANG_ES -> "es"
        LANG_EN -> "en"
        else -> null
    }

    // ---- F60: acento Material You para la UI (independiente del tema del ring) ----
    private const val KEY_UI_MATERIAL = "ring_ui_material_accent"

    fun uiMaterialAccent(context: Context): Boolean =
        prefs(context).getBoolean(KEY_UI_MATERIAL, false)

    fun setUiMaterialAccent(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_UI_MATERIAL, value).apply()
    }

    // ---- F60: escenas automáticas (hora de activación diaria por escena) ----
    private const val KEY_SCENE_SCHED = "ring_scene_schedules"
    private const val KEY_SCENE_SCHED_DONE = "ring_scene_schedules_done"

    /** Programación diaria de una escena ("HH:MM") o null. */
    fun sceneSchedule(context: Context, name: String): String? =
        runCatching {
            val all = org.json.JSONObject(prefs(context).getString(KEY_SCENE_SCHED, "{}") ?: "{}")
            all.optString(name).takeIf { it.isNotEmpty() }
        }.getOrNull()

    fun setSceneSchedule(context: Context, name: String, hhmm: String?) {
        val all = org.json.JSONObject(prefs(context).getString(KEY_SCENE_SCHED, "{}") ?: "{}")
        if (hhmm == null) all.remove(name) else all.put(name, hhmm)
        prefs(context).edit().putString(KEY_SCENE_SCHED, all.toString()).apply()
    }

    /**
     * F60 — Escena que debe aplicarse AHORA (llamado desde el tick de 60 s):
     * si una escena programada coincide con el minuto actual y no se aplicó
     * hoy, devuelve su nombre (y lo marca como aplicada).
     */
    fun dueScene(context: Context): String? = runCatching {
        val sched = org.json.JSONObject(prefs(context).getString(KEY_SCENE_SCHED, "{}") ?: "{}")
        if (sched.length() == 0) return null
        val now = java.util.Calendar.getInstance()
        val hh = "%02d".format(now.get(java.util.Calendar.HOUR_OF_DAY))
        val mm = "%02d".format(now.get(java.util.Calendar.MINUTE))
        val today = "%04d-%02d-%02d".format(
            now.get(java.util.Calendar.YEAR),
            now.get(java.util.Calendar.MONTH) + 1,
            now.get(java.util.Calendar.DAY_OF_MONTH)
        )
        val done = prefs(context).getString(KEY_SCENE_SCHED_DONE, "") ?: ""
        for (key in sched.keys()) {
            if (sched.optString(key) == "$hh:$mm" && !done.contains("$today:$key")) {
                prefs(context).edit()
                    .putString(KEY_SCENE_SCHED_DONE, "$today:$key")
                    .apply()
                return key
            }
        }
        null
    }.getOrNull()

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

    // ---- F81: porcentaje ARRIBA con anillo partido (opción del usuario) ----
    // Default OFF: si el usuario no lo elige, todo sigue igual que siempre.
    private const val KEY_PCT_TOP = "pct_top"

    fun pctTop(context: Context): Boolean =
        prefs(context).getBoolean(KEY_PCT_TOP, false)

    fun setPctTop(context: Context, value: Boolean) {
        android.util.Log.d("AuroraDbg", "setPctTop=$value")
        prefs(context).edit().putBoolean(KEY_PCT_TOP, value).apply()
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

    // ---- F118: gestos avanzados (doble toque + deslizar) ----
    // Doble toque = linterna · deslizar arriba/abajo = volumen ·
    // izquierda/derecha = pista anterior/siguiente. Sin permisos nuevos.
    private const val KEY_GEST2 = "ring_gestures2"

    fun gestures2Enabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_GEST2, true)

    fun setGestures2Enabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_GEST2, value).apply()
    }

    // ---- F121: aviso de accesos (cámara/micro/ubicación de otras apps) ----
    private const val KEY_PRIVACY = "privacy_alert"

    fun privacyAlertEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_PRIVACY, true)

    fun setPrivacyAlertEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_PRIVACY, value).apply()
    }

    // ---- F120: brillo de la linterna (0 = automático, por defecto) ----
    private const val KEY_TORCH_LEVEL = "torch_level"

    fun torchLevel(context: Context): Int =
        prefs(context).getInt(KEY_TORCH_LEVEL, 0)

    fun setTorchLevel(context: Context, value: Int) {
        prefs(context).edit().putInt(KEY_TORCH_LEVEL, value).apply()
    }

    // ---- R2 (Lote A): guía anti-kill — casillas «ya lo hice» ----
    private const val KEY_KILL_DONE = "kill_done"

    fun guideDone(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_KILL_DONE, emptySet()) ?: emptySet()

    fun setGuideDone(context: Context, id: String, done: Boolean) {
        val cur = guideDone(context).toMutableSet()
        if (done) cur.add(id) else cur.remove(id)
        prefs(context).edit().putStringSet(KEY_KILL_DONE, cur).apply()
    }

    // ---- R3: barra de estado (Shizuku) — ocultar iconos nativos ----
    private const val KEY_SB_HIDE_CLOCK = "sb_hide_clock"
    private const val KEY_SB_HIDE_ICONS = "sb_hide_icons"

    fun sbHideClock(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SB_HIDE_CLOCK, false)

    fun setSbHideClock(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_SB_HIDE_CLOCK, value).apply()
    }

    fun sbHideIcons(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SB_HIDE_ICONS, false)

    fun setSbHideIcons(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_SB_HIDE_ICONS, value).apply()
    }

    // ---- F20: guía de inicio (onboarding, solo la primera vez) ----
    private const val KEY_ONBOARDING_DONE = "ring_onboarding_done"

    fun onboardingDone(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ONBOARDING_DONE, false)

    fun setOnboardingDone(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_ONBOARDING_DONE, value).apply()
    }

    // ---- F106: What's new (aviso único tras cada actualización) ----
    private const val KEY_LAST_SEEN_VERSION = "ring_last_seen_version"

    /** Última versión mostrada en «Novedades»; vacío = nunca (instalación limpia). */
    fun lastSeenVersion(context: Context): String =
        prefs(context).getString(KEY_LAST_SEEN_VERSION, "") ?: ""

    fun setLastSeenVersion(context: Context, version: String) {
        prefs(context).edit().putString(KEY_LAST_SEEN_VERSION, version).apply()
    }

    // ---- F23: ocultar en horizontal (se conserva al retirar la isla, F28) ----
    private const val KEY_HIDE_LANDSCAPE = "ring_hide_landscape"

    fun hideInLandscape(context: Context): Boolean =
        prefs(context).getBoolean(KEY_HIDE_LANDSCAPE, false)

    fun setHideInLandscape(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_HIDE_LANDSCAPE, value).apply()
    }

    // ---- F30: modo vistazo (destellos breves en el centro del ring) ----
    private const val KEY_GLANCE_CLOCK = "ring_glance_clock"
    private const val KEY_GLANCE_WEATHER = "ring_glance_weather"
    // F102
    private const val KEY_GLANCE_BT = "ring_glance_bt"
    private const val KEY_GLANCE_INTERVAL = "ring_glance_interval_min"
    private const val KEY_COUNTDOWN_MIN = "ring_countdown_minutes"
    // F61b: duración de la brújula en pantalla (segundos)
    private const val KEY_COMPASS_DUR_S = "ring_compass_duration_s"
    private const val KEY_W_TEMP = "ring_weather_temp"
    private const val KEY_W_CODE = "ring_weather_code"
    private const val KEY_W_AT = "ring_weather_at"

    fun glanceClock(context: Context): Boolean =
        prefs(context).getBoolean(KEY_GLANCE_CLOCK, true)

    fun setGlanceClock(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_GLANCE_CLOCK, value).apply()
    }

    fun glanceWeather(context: Context): Boolean =
        prefs(context).getBoolean(KEY_GLANCE_WEATHER, false)

    fun setGlanceWeather(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_GLANCE_WEATHER, value).apply()
    }

    // F102: destello con la batería del accesorio Bluetooth conectado
    fun glanceBt(context: Context): Boolean =
        prefs(context).getBoolean(KEY_GLANCE_BT, true)

    fun setGlanceBt(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_GLANCE_BT, value).apply()
    }

    // F109: vistazo de pasos del día (sensor TYPE_STEP_COUNTER)
    private const val KEY_GLANCE_STEPS = "ring_glance_steps"

    fun glanceSteps(context: Context): Boolean =
        prefs(context).getBoolean(KEY_GLANCE_STEPS, true)

    fun setGlanceSteps(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_GLANCE_STEPS, value).apply()
    }

    // F112: meta diaria de pasos (arco de progreso del vistazo F109)
    private const val KEY_STEPS_GOAL = "steps_goal"

    // F115: acciones rápidas del RING (máx.4, intercambiables desde Ajustes)
    private const val KEY_QA_ACTIONS = "ring_quick_actions"

    /** Orden canónico (y por defecto: las4 primeras). */
    val QA_IDS = listOf("timer", "compass", "torch", "weather", "app", "dnd", "camera")

    fun quickActions(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_QA_ACTIONS, null)
            ?: QA_IDS.take(4).joinToString(",")
        val sel = raw.split(",").map { it.trim() }.filter { it in QA_IDS }
        // Se devuelven SIEMPRE en orden canónico (solo importa la selección)
        return QA_IDS.filter { it in sel }.take(4)
    }

    fun setQuickActions(context: Context, ids: List<String>) {
        prefs(context).edit()
            .putString(KEY_QA_ACTIONS, ids.filter { it in QA_IDS }.take(4).joinToString(","))
            .apply()
    }

    // F115: app favorita (burbuja 📱 de las acciones rápidas)
    private const val KEY_FAV_APP = "fav_app"

    fun favApp(context: Context): String =
        prefs(context).getString(KEY_FAV_APP, "") ?: ""

    fun setFavApp(context: Context, pkg: String) {
        prefs(context).edit().putString(KEY_FAV_APP, pkg).apply()
    }


    fun stepsGoal(context: Context): Int =
        prefs(context).getInt(KEY_STEPS_GOAL, 10_000)

    fun setStepsGoal(context: Context, value: Int) {
        prefs(context).edit().putInt(KEY_STEPS_GOAL, value).apply()
    }

    // F110: vistazo de almacenamiento libre + RAM
    private const val KEY_GLANCE_STORAGE = "ring_glance_storage"

    fun glanceStorage(context: Context): Boolean =
        prefs(context).getBoolean(KEY_GLANCE_STORAGE, true)

    fun setGlanceStorage(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_GLANCE_STORAGE, value).apply()
    }

    // F109: contador de pasos — día actual + base (valor del sensor al
    // empezar el día). Si el contador baja (reinicio del móvil) se rebase.
    private const val KEY_STEPS_DAY = "steps_day"
    private const val KEY_STEPS_BASE = "steps_base"

    data class StepsState(val day: String, val base: Int)

    fun stepsState(context: Context): StepsState =
        StepsState(
            prefs(context).getString(KEY_STEPS_DAY, "") ?: "",
            prefs(context).getInt(KEY_STEPS_BASE, -1)
        )

    fun setStepsState(context: Context, day: String, base: Int) {
        prefs(context).edit().putString(KEY_STEPS_DAY, day).putInt(KEY_STEPS_BASE, base).apply()
    }

    /**
     * F109: convierte el contador acumulado del sensor (desde el último
     * arranque) en los pasos de HOY. Devuelve también si hubo que rebasear
     * (nuevo día o reinicio) para que el servicio lo registre.
     */
    fun applyStepCounter(context: Context, counter: Int): Int {
        val hoy = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
            .format(java.util.Date())
        val st = stepsState(context)
        val base = when {
            st.day != hoy || st.base < 0 -> counter          // primer lectura del día
            counter < st.base -> counter                    // reinicio: contador a cero
            else -> st.base
        }
        if (base != st.base || st.day != hoy) setStepsState(context, hoy, base)
        return (counter - base).coerceAtLeast(0)
    }

    fun glanceIntervalMin(context: Context): Int =
        prefs(context).getInt(KEY_GLANCE_INTERVAL, 60)

    fun setGlanceIntervalMin(context: Context, value: Int) {
        prefs(context).edit().putInt(KEY_GLANCE_INTERVAL, value).apply()
    }

    fun countdownMinutes(context: Context): Int =
        prefs(context).getInt(KEY_COUNTDOWN_MIN, 5)

    fun setCountdownMinutes(context: Context, value: Int) {
        prefs(context).edit().putInt(KEY_COUNTDOWN_MIN, value).apply()
    }

    // ---- F64/F65: modo de los puntos mientras carga (opcional) ----
    private const val KEY_DOTS_MODE = "dots_mode"

    /**0 = clásico (estela de colores) ·1 = nivel (1 punto por 25 %) ·2 = porcentaje + glow */
    fun dotsMode(context: Context): Int {
        val p = prefs(context)
        if (p.contains(KEY_DOTS_MODE)) return p.getInt(KEY_DOTS_MODE, 0)
        // Migración desde las versiones previas de F64 (booleanos sueltos)
        return when {
            p.getBoolean("dots_pct_charging", false) -> 2
            p.getBoolean("dots_battery_level", false) -> 1
            else -> 0
        }
    }

    fun setDotsMode(context: Context, value: Int) {
        prefs(context).edit().putInt(KEY_DOTS_MODE, value).apply()
    }

    // ---- F67: ajuste fino del porcentaje (solo modo Porcentaje) ----

    /** Tamaño del % como fracción del radio del ring (0,15..0,40; base0,281). */
    fun pctTextSize(context: Context): Float =
        prefs(context).getFloat("pct_text_size", 0.281f).coerceIn(0.15f, 0.40f)

    fun setPctTextSize(context: Context, value: Float) {
        prefs(context).edit().putFloat("pct_text_size", value).apply()
    }

    /** Posición vertical del % como fracción de arcR (0,55..1,00; mayor = más abajo). */
    fun pctTextPos(context: Context): Float =
        prefs(context).getFloat("pct_text_pos", 0.86f).coerceIn(0.55f, 1.00f)

    fun setPctTextPos(context: Context, value: Float) {
        prefs(context).edit().putFloat("pct_text_pos", value).apply()
    }

    /** F85: desplazamiento horizontal del % como fracción de arcR (-0,30..0,30;0 = centrado). */
    fun pctTextX(context: Context): Float =
        prefs(context).getFloat("pct_text_x", 0f).coerceIn(-0.30f, 0.30f)

    fun setPctTextX(context: Context, value: Float) {
        prefs(context).edit().putFloat("pct_text_x", value).apply()
    }

    // ---- F72: paquete de iconos del menú de ajustes ----

    /** "aurora" (Set 2, por defecto) o "eclipse" (Set 1). */
    fun iconPack(context: Context): String =
        prefs(context).getString("icon_pack", "aurora") ?: "aurora"

    fun setIconPack(context: Context, value: String) {
        prefs(context).edit().putString("icon_pack", value).apply()
    }

    /** F61b: cuánto dura la brújula en pantalla (por defecto 8 s — antes 6 fijos). */
    fun compassDurationMs(context: Context): Long =
        prefs(context).getInt(KEY_COMPASS_DUR_S, 8).coerceIn(3, 60) * 1000L

    fun setCompassDurationS(context: Context, value: Int) {
        prefs(context).edit().putInt(KEY_COMPASS_DUR_S, value).apply()
    }

    // ---- F97: tema automático por tramo de hora (Golden hour) ----
    private const val KEY_AUTO_THEME = "ring_auto_theme_enabled"
    private const val KEY_AUTO_THEME_TRAMOS = "ring_auto_theme_tramos"

    /** Temas fijos por tramo (orden: Noche, Amanecer, Día, Hora dorada). */
    private val AUTO_THEME_DEFAULT = "violeta,sol,aurora,fuego"

    fun autoThemeEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_THEME, false)

    fun setAutoThemeEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_THEME, value).apply()
    }

    /** Ids de tema (uno de los10 fijos) por tramo; siempre4 elementos. */
    fun autoThemeTramos(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_AUTO_THEME_TRAMOS, AUTO_THEME_DEFAULT)
            ?: AUTO_THEME_DEFAULT
        val list = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        return if (list.size == 4) list else AUTO_THEME_DEFAULT.split(",")
    }

    fun setAutoThemeTramo(context: Context, index: Int, themeId: String) {
        val cur = autoThemeTramos(context).toMutableList()
        if (index in cur.indices) cur[index] = themeId
        prefs(context).edit()
            .putString(KEY_AUTO_THEME_TRAMOS, cur.joinToString(",")).apply()
    }

    /** F97: tramo para la hora dada —0 Noche22-06 ·1 Amanecer06-10 ·2 Día10-17 ·3 Hora dorada17-22. */
    fun autoThemeTramoIndex(hour: Int): Int = when {
        hour >= 22 || hour < 6 -> 0
        hour < 10 -> 1
        hour < 17 -> 2
        else -> 3
    }

    // ---- F103: anillos de ocasión (fechas elegidas con su color propio) ----
    data class Occasion(val dateMd: String, val themeId: String, val name: String)

    private const val KEY_OCCASIONS = "ring_occasions"
    private const val KEY_OCCASIONS_ENABLED = "ring_occasions_enabled"

    /** Ocasión por defecto: Navidad, Año Nuevo y el cumpleaños del usuario. */
    fun defaultOccasions(context: Context): List<Occasion> = listOf(
        Occasion("25-12", "fuego", context.getString(R.string.occ_xmas)),
        Occasion("01-01", "sol", context.getString(R.string.occ_newyear)),
        Occasion("26-08", "rosa", context.getString(R.string.occ_bday)),
    )

    fun occasionsEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_OCCASIONS_ENABLED, true)

    fun setOccasionsEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_OCCASIONS_ENABLED, value).apply()
    }

    /** Lista de ocasiones (CSV "dd-MM|tema|nombre;…"); si nunca se guardó, las por defecto. */
    fun occasions(context: Context): List<Occasion> {
        val raw = prefs(context).getString(KEY_OCCASIONS, null)
            ?: return defaultOccasions(context)
        return raw.split(";").mapNotNull { entry ->
            val p = entry.split("|")
            if (p.size == 3 && p[0].matches(Regex("""\d{2}-\d{2}"""))) {
                Occasion(p[0], p[1], p[2])
            } else null
        }
    }

    fun saveOccasions(context: Context, list: List<Occasion>) {
        val raw = list.joinToString(";") { o ->
            // sanea separadores del nombre del usuario
            "${o.dateMd}|${o.themeId}|${o.name.replace('|', ' ').replace(';', ' ')}"
        }
        prefs(context).edit().putString(KEY_OCCASIONS, raw).apply()
    }

    /** F103: la ocasión de HOY (dd-MM), o null. Solo lectura local del reloj. */
    fun occasionToday(context: Context): Occasion? {
        if (!occasionsEnabled(context)) return null
        val cal = java.util.Calendar.getInstance()
        val today = "%02d-%02d".format(
            cal.get(java.util.Calendar.DAY_OF_MONTH),
            cal.get(java.util.Calendar.MONTH) + 1
        )
        return occasions(context).firstOrNull { it.dateMd == today }
    }

    // ---- F99: arco de batería con degradado ----
    private const val KEY_ARC_GRADIENT = "ring_arc_gradient"

    /** Por defecto activo: el color semántico aclara a lo largo del arco. */
    fun arcGradientEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ARC_GRADIENT, true)

    fun setArcGradientEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_ARC_GRADIENT, value).apply()
    }

    // ---- F100: modo Ultra ahorro (batería ≤20 %) ----
    private const val KEY_ULTRA_SAVER = "ring_ultra_saver"

    /** Estado en memoria (servicio y accesibilidad comparten proceso). */
    private var memBatteryPct = 100
    private var memCharging = false

    fun updateBatteryState(context: Context, pct: Int, chg: Boolean) {
        val was = ultraSaverActive(context)
        memBatteryPct = pct
        memCharging = chg
        if (was != ultraSaverActive(context)) {
            android.util.Log.d("AuroraDbg", "ultraSaver=${ultraSaverActive(context)} ($pct%)")
        }
    }

    fun ultraSaverEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ULTRA_SAVER, false)

    fun setUltraSaverEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_ULTRA_SAVER, value).apply()
    }

    /** F100: activo si está encendido, ≤20 % y sin cargar (memoria, sin I/O). */
    fun ultraSaverActive(context: Context): Boolean =
        ultraSaverEnabled(context) && !memCharging && memBatteryPct <= 20

    // ---- F63: vista previa de mensajes (opcional, APAGADA por defecto) ----
    private const val KEY_MSG_PREVIEW = "msg_preview_enabled"

    /** Apps cuyo texto se puede previsualizar si el usuario lo activa. */
    val MSG_PREVIEW_APPS = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "com.google.android.apps.messaging",
        "com.android.mms",
        "com.samsung.android.messaging",
    )

    fun msgPreviewEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_MSG_PREVIEW, false)

    fun setMsgPreviewEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_MSG_PREVIEW, value).apply()
    }

    // ---- F74: burbuja de mensajes (cola, gestos y badge) ----

    /** Auto-cierre de la burbuja en segundos; -1 = solo con gesto/tarjeta. */
    fun msgAutoCloseS(context: Context): Int =
        prefs(context).getInt("msg_auto_close_s", 30)

    fun setMsgAutoCloseS(context: Context, value: Int) {
        prefs(context).edit().putInt("msg_auto_close_s", value).apply()
    }

    /** Badge de no leídos en el punto del ring tras cerrar la burbuja. */
    fun msgBadgePersistent(context: Context): Boolean =
        prefs(context).getBoolean("msg_badge_persistent", true)

    fun setMsgBadgePersistent(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("msg_badge_persistent", value).apply()
    }

    fun weatherTemp(context: Context): Float =
        prefs(context).getFloat(KEY_W_TEMP, Float.NaN)

    fun weatherCode(context: Context): Int =
        prefs(context).getInt(KEY_W_CODE, -1)

    /** Marca de tiempo (uptime) de la última lectura del clima. */
    fun weatherFetchedAt(context: Context): Long =
        prefs(context).getLong(KEY_W_AT, 0L)

    fun setWeatherCache(context: Context, tempC: Float, code: Int, atUptime: Long) {
        prefs(context).edit()
            .putFloat(KEY_W_TEMP, tempC)
            .putInt(KEY_W_CODE, code)
            .putLong(KEY_W_AT, atUptime)
            .apply()
    }

    // ---- F31: adaptar colores al fondo — ELIMINADO en F83 (Aurora
    // Ambient es el único sistema; los dos a la vez chocaban) ----

    // ---- F78: Aurora Ambient ----
    private const val KEY_AMBIENT = "aurora_ambient"

    /**
     * Aurora Ambient (sello de Aurora Ring): el ring decide su color según
     * el fondo real (contraste ≥3:1 manteniendo el matiz del tema), en
     * horizontal los puntos se recogen y el anillo se encoge, y las apps
     * elegidas se ocultan SIEMPRE (estricto, aunque auto_hide esté apagado).
     */
    fun ambientEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AMBIENT, false)

    fun setAmbientEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_AMBIENT, value).apply()
    }

    // ---- F79: opciones del menú Aurora Ambient (ON por defecto) ----

    /** Adaptar los colores del anillo al fondo (algoritmo de contraste). */
    fun ambientColor(context: Context): Boolean =
        prefs(context).getBoolean("ambient_color", true)

    fun setAmbientColor(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("ambient_color", value).apply()
    }

    /** Encoger el anillo en horizontal (los puntos se recogen). */
    fun ambientShrink(context: Context): Boolean =
        prefs(context).getBoolean("ambient_shrink", true)

    fun setAmbientShrink(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("ambient_shrink", value).apply()
    }

    /** Ocultado estricto de las apps elegidas (aunque auto_hide esté apagado). */
    fun ambientStrict(context: Context): Boolean =
        prefs(context).getBoolean("ambient_strict", true)

    fun setAmbientStrict(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("ambient_strict", value).apply()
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
            // F81: pctTop NO se guarda en presets — es una elección viva del
            // usuario y la auto-aplicación de presets (widget/escena) la pisaba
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
            // F81: pctTop queda fuera de los presets (si la clave vieja existe
            // en un preset antiguo, tampoco se apaga el % arriba elegido ya)
            applyTheme(context)
        }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
