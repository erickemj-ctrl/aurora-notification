package com.auroranotification.ring

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/**
 * F17/F18 — Widget "Aurora ring" (compacto, sin título).
 *
 * Miniatura fiel del ring + atajos: 🎲 tema aleatorio · Escena ▸ (recorre las
 * escenas guardadas; sin escenas abre la app). Tocar la miniatura abre la
 * configuración. Todo local: sin permisos nuevos ni conexión.
 */
class AuroraWidget : AppWidgetProvider() {

    companion object {
        const val ACTION_RANDOM = "com.auroranotification.ring.WIDGET_RANDOM"
        const val ACTION_NEXT_SCENE = "com.auroranotification.ring.WIDGET_NEXT_SCENE"

        fun update(context: Context, mgr: AppWidgetManager) {
            val ids = WidgetCommon.ids(context, AuroraWidget::class.java)
            if (ids.isEmpty()) return
            val views = RemoteViews(context.packageName, R.layout.widget_aurora)
            // F123 (B5): el anillo lleva el % en texto (no cabe una línea más
            // en una fila).
            views.setImageViewBitmap(
                R.id.widget_preview, WidgetCommon.drawRing(context, showPct = true)
            )
            // F123 (B9): si hay escena activa, el botón la muestra.
            // F123: las DOS etiquetas se resuelven aquí — el layout lo infla
            // el launcher con SU locale y getString usa el de la app; si
            // difieren, el widget mezclaba idiomas ("🎲 Tema" junto a "Scene").
            val active = RingSettings.activeScene(context)
            views.setTextViewText(R.id.widget_btn_theme, context.getString(R.string.widget_btn_theme))
            views.setTextViewText(
                R.id.widget_btn_scene,
                if (active.isNotEmpty()) context.getString(R.string.scene_active, active)
                else context.getString(R.string.widget_btn_scene)
            )

            val open = android.app.PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                    android.app.PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_preview, open)
            views.setOnClickPendingIntent(
                R.id.widget_btn_theme,
                WidgetCommon.actionPending(context, AuroraWidget::class.java, ACTION_RANDOM, 1)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_scene,
                WidgetCommon.actionPending(context, AuroraWidget::class.java, ACTION_NEXT_SCENE, 2)
            )
            mgr.updateAppWidget(ids, views)
        }
    }

    override fun onUpdate(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray
    ) {
        update(context, appWidgetManager)
    }

    // F123 (C): al redimensionar se vuelve a pintar (los tamaños del layout
    // dependen de la celda que asigne el launcher).
    override fun onAppWidgetOptionsChanged(
        context: Context, appWidgetManager: AppWidgetManager,
        appWidgetId: Int, newOptions: android.os.Bundle
    ) {
        update(context, appWidgetManager)
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_RANDOM -> {
                val t = RingTheme.randomCustom()
                RingTheme.setCustom(t)
                RingSettings.saveCustomTheme(context, t)
                RingSettings.setThemeId(context, "custom")
                RingEvents.onSettingsChanged?.invoke()
                WidgetCommon.updateAll(context)
                // F123 (B8): aviso con el nombre del color («Personalizado»
                // no decía nada).
                WidgetCommon.toastRandomTheme(context, t)
                return
            }
            ACTION_NEXT_SCENE -> {
                val names = RingSettings.presetNames(context)
                if (names.isEmpty()) {
                    runCatching {
                        context.startActivity(
                            Intent(context, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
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
                return
            }
        }
        super.onReceive(context, intent)
    }
}
