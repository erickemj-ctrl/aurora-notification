package com.auroranotification.ring

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import android.widget.Toast

/**
 * F124 — Widget MAESTRO: todas las funciones de Aurora en un solo widget.
 *
 * Cabecera con la miniatura fiel del ring + tema/batería + estado en vivo
 * (oculto · ▶ sonando · 🔦), y 12 botones:
 *
 *  🎲 Tema · 🎬 Escena · 👁 Ocultar/Mostrar · ▶/⏸ Media
 *  🔦 Linterna · ⏱ Temporizador · 🧭 Brújula · 🌤 Clima
 *  📱 App · 🔕 No Molestes · 📷 Cámara · ⚙ Ajustes
 *
 * Las acciones del ring (media, linterna, y las 6 del panel de burbujas) se
 * despachan por RingEvents.onQuickAction con la MISMA lógica que el ring;
 * tema/escena/ocultar se aplican aquí igual que en los widgets compactos.
 * Todo local: sin permisos nuevos ni conexión (REQ-007).
 */
class AuroraMasterWidget : AppWidgetProvider() {

    companion object {
        const val ACTION = "com.auroranotification.ring.WIDGET_MASTER"
        private const val EXTRA_CMD = "cmd"

        /** (vista, comando) de los 12 botones. */
        private val BUTTONS = listOf(
            R.id.master_btn_theme to "theme",
            R.id.master_btn_scene to "scene",
            R.id.master_btn_toggle to "toggle",
            R.id.master_btn_media to "media",
            R.id.master_btn_torch to "torch",
            R.id.master_btn_timer to "timer",
            R.id.master_btn_compass to "compass",
            R.id.master_btn_weather to "weather",
            R.id.master_btn_app to "app",
            R.id.master_btn_dnd to "dnd",
            R.id.master_btn_camera to "camera",
            R.id.master_btn_settings to "settings",
        )

        fun update(context: Context, mgr: AppWidgetManager) {
            val ids = WidgetCommon.ids(context, AuroraMasterWidget::class.java)
            if (ids.isEmpty()) return
            val views = RemoteViews(context.packageName, R.layout.widget_master)

            // --- Cabecera: miniatura + tema/batería + estado en vivo ---
            views.setImageViewBitmap(R.id.master_ring, WidgetCommon.drawRing(context))
            val t = WidgetCommon.themeData(context)
            val pct = WidgetCommon.batteryPct(context)
            views.setTextViewText(
                R.id.master_status,
                context.getString(R.string.master_status, t.name, pct)
            )
            val hidden = RingSettings.userHidden(context)
            val parts = mutableListOf(
                context.getString(if (hidden) R.string.master_hidden else R.string.master_visible)
            )
            if (WidgetCommon.mediaPlaying) parts += context.getString(R.string.master_playing)
            if (WidgetCommon.torchOn) parts += context.getString(R.string.master_torch_on)
            views.setTextViewText(R.id.master_sub, parts.joinToString(" · "))

            // --- Botones con estado ---
            views.setTextViewText(
                R.id.master_lbl_toggle,
                context.getString(if (hidden) R.string.master_show else R.string.master_hide)
            )
            // F123 (B9): el botón de escena muestra la escena activa si la hay.
            val activeScene = RingSettings.activeScene(context)
            views.setTextViewText(
                R.id.master_lbl_scene,
                if (activeScene.isNotEmpty()) context.getString(R.string.scene_active, activeScene)
                else context.getString(R.string.master_scene)
            )
            views.setTextViewText(
                R.id.master_lbl_media,
                context.getString(
                    if (WidgetCommon.mediaPlaying) R.string.master_pause else R.string.master_play
                )
            )
            views.setTextViewText(
                R.id.master_ico_media,
                if (WidgetCommon.mediaPlaying) "⏸" else "▶"
            )
            views.setTextViewText(
                R.id.master_lbl_torch,
                context.getString(
                    if (WidgetCommon.torchOn) R.string.master_torch_off else R.string.master_torch
                )
            )
            // F123: TODAS las etiquetas se resuelven aquí (y no en el layout).
            // El layout lo infla el launcher con SU locale, mientras que
            // getString usa el de la app → si difieren, el widget mezclaba
            // idiomas (p. ej. "Hide" junto a "Temporizador").
            views.setTextViewText(R.id.master_lbl_theme, context.getString(R.string.master_theme))
            views.setTextViewText(R.id.master_lbl_scene, context.getString(R.string.master_scene))
            views.setTextViewText(R.id.master_lbl_timer, context.getString(R.string.master_timer))
            views.setTextViewText(R.id.master_lbl_compass, context.getString(R.string.master_compass))
            views.setTextViewText(R.id.master_lbl_weather, context.getString(R.string.master_weather))
            views.setTextViewText(R.id.master_lbl_app, context.getString(R.string.master_app))
            views.setTextViewText(R.id.master_lbl_dnd, context.getString(R.string.master_dnd))
            views.setTextViewText(R.id.master_lbl_camera, context.getString(R.string.master_camera))
            views.setTextViewText(R.id.master_lbl_settings, context.getString(R.string.master_settings))

            // --- Toca la miniatura → abre la app ---
            val open = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.master_ring, open)

            // --- Los 12 botones: una ACCIÓN por comando ---
            // La identidad del PendingIntent es (acción + requestCode); con una
            // acción distinta por botón no puede haber colisión ni dependemos
            // del extra (que un PendingIntent inmutable no actualiza).
            BUTTONS.forEachIndexed { i, (view, cmd) ->
                views.setOnClickPendingIntent(
                    view,
                    PendingIntent.getBroadcast(
                        context, 200 + i,
                        Intent(context, AuroraMasterWidget::class.java)
                            .setAction("$ACTION.$cmd"),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
            }
            mgr.updateAppWidget(ids, views)
        }
    }

    override fun onUpdate(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray
    ) {
        update(context, appWidgetManager)
    }

    // F123 (C): re-pintar al redimensionar.
    override fun onAppWidgetOptionsChanged(
        context: Context, appWidgetManager: AppWidgetManager,
        appWidgetId: Int, newOptions: android.os.Bundle
    ) {
        update(context, appWidgetManager)
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val cmd = when {
            action == ACTION -> intent.getStringExtra(EXTRA_CMD) ?: return
            action.startsWith("$ACTION.") -> action.substringAfterLast('.')
            else -> { super.onReceive(context, intent); return }
        }
        android.util.Log.d("AuroraDbg", "F124 widget-maestro cmd=$cmd")
        dispatch(context, cmd)
    }

    /** Ejecuta un comando del widget maestro. */
    private fun dispatch(context: Context, cmd: String) {
        when (cmd) {
            "theme" -> {
                val t = RingTheme.randomCustom()
                RingTheme.setCustom(t)
                RingSettings.saveCustomTheme(context, t)
                RingSettings.setThemeId(context, "custom")
                RingEvents.onSettingsChanged?.invoke()
                WidgetCommon.updateAll(context)
                // F123 (B8): aviso con el nombre del color.
                WidgetCommon.toastRandomTheme(context, t)
            }
            "scene" -> {
                val names = RingSettings.presetNames(context)
                if (names.isEmpty()) {
                    openApp(context)
                    return
                }
                val prefs = context.getSharedPreferences("aurora_widget", Context.MODE_PRIVATE)
                val idx = (prefs.getInt("scene_idx", -1) + 1) % names.size
                prefs.edit().putInt("scene_idx", idx).apply()
                RingSettings.getPreset(context, names[idx])?.let {
                    RingSettings.applyPreset(context, it)
                    // F123 (B9): el botón pasa a mostrar la escena activa.
                    RingSettings.setActiveScene(context, names[idx])
                    RingEvents.onSettingsChanged?.invoke()
                }
                WidgetCommon.updateAll(context)
                Toast.makeText(
                    context,
                    context.getString(R.string.master_toast_scene, names[idx]),
                    Toast.LENGTH_SHORT
                ).show()
            }
            "toggle" -> {
                RingSettings.setUserHidden(context, !RingSettings.userHidden(context))
                RingEvents.onSettingsChanged?.invoke()
                ensureService(context)
                WidgetCommon.updateAll(context)
            }
            "settings" -> openApp(context)
            // media · linterna · temporizador · brújula · clima · app · dnd · cámara
            else -> {
                ensureService(context)
                val handler = android.os.Handler(android.os.Looper.getMainLooper())
                // el servicio tarda un poco en vivir → reintenta como el widget de acciones
                var tries = 0
                val attempt = object : Runnable {
                    override fun run() {
                        val cb = RingEvents.onQuickAction
                        if (cb != null) {
                            cb(cmd)
                            WidgetCommon.updateAll(context)
                        } else if (tries++ < 4) {
                            handler.postDelayed(this, 400L)
                        }
                    }
                }
                handler.postDelayed(attempt, 350L)
            }
        }
    }

    private fun ensureService(context: Context) {
        runCatching {
            val i = Intent(context, RingOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i)
            else context.startService(i)
        }
    }

    private fun openApp(context: Context) {
        runCatching {
            context.startActivity(
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            )
        }
    }
}
