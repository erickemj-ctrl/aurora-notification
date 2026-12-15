package com.auroranotification.ring

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.BatteryManager
import android.widget.RemoteViews

/**
 * F17 — Widget de pantalla de inicio.
 *
 * Miniatura estática del ring con los colores del tema actual + atajos:
 *   · 🎲 tema aleatorio (misma mecánica que el botón de la configuración)
 *   · Escena ▸ — recorre las escenas guardadas por nombre
 * Tocar la miniatura abre la configuración. Todo local: sin permisos nuevos
 * ni conexión (la batería se lee con BatteryManager).
 */
class AuroraWidget : AppWidgetProvider() {

    companion object {
        const val ACTION_RANDOM = "com.auroranotification.ring.WIDGET_RANDOM"
        const val ACTION_NEXT_SCENE = "com.auroranotification.ring.WIDGET_NEXT_SCENE"
        private const val WIDGET_PREFS = "aurora_widget"
        private const val KEY_SCENE_IDX = "scene_idx"

        /** Redibuja todos los widgets colocados (tema actual + batería real). */
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, AuroraWidget::class.java))
            if (ids.isEmpty()) return
            mgr.updateAppWidget(ids, buildViews(context))
        }

        private fun buildViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_aurora)
            views.setImageViewBitmap(R.id.widget_preview, drawPreview(context))
            views.setTextViewText(R.id.widget_title, context.getString(R.string.widget_title))

            val open = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_preview, open)
            views.setOnClickPendingIntent(R.id.widget_title, open)
            views.setOnClickPendingIntent(
                R.id.widget_btn_theme, actionPending(context, ACTION_RANDOM, 1)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_scene, actionPending(context, ACTION_NEXT_SCENE, 2)
            )
            return views
        }

        private fun actionPending(context: Context, action: String, req: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context, req,
                Intent(context, AuroraWidget::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

        /** Tema actual resuelto SIN mutar el global (evita recursión con applyTheme). */
        private fun themeData(context: Context): RingThemeData {
            val id = RingSettings.themeId(context)
            return if (id == "custom") {
                RingSettings.loadCustomTheme(context) ?: RingTheme.AURORA
            } else {
                RingTheme.ALL.firstOrNull { it.id == id } ?: RingTheme.AURORA
            }
        }

        /** Miniatura del ring: pista + arco de batería (color semántico) + puntos. */
        private fun drawPreview(context: Context): Bitmap {
            val size = 256
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val t = themeData(context)

            val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val pct = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                .takeIf { it in 0..100 } ?: 100

            val stroke = 22f
            val pad = stroke / 2 + 8f
            val rect = RectF(pad, pad, size - pad, size - pad)

            val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                color = t.batteryTrack
            }
            val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                color = RingTheme.batteryColorFor(pct)
            }
            canvas.drawArc(rect, 0f, 360f, false, track)
            canvas.drawArc(rect, -90f, 360f * pct / 100f, false, arc)

            // 4 puntos de señal en la parte baja del interior (como el ring real).
            val dotR = 9f
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val cx = size / 2f
            val cy = size / 2f + 52f
            for (i in 0..3) {
                val x = cx - 45f + i * 30f
                dotPaint.color = if (i < 3) t.dotOn else t.dotOff
                canvas.drawCircle(x, cy, dotR, dotPaint)
            }

            // Glifo central (punto suave del color del tema).
            val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = t.glyph }
            canvas.drawCircle(cx, cy - 42f, 22f, glyph)
            return bmp
        }
    }

    override fun onUpdate(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray
    ) {
        updateAll(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_RANDOM -> {
                val t = RingTheme.randomCustom()
                RingTheme.setCustom(t)
                RingSettings.saveCustomTheme(context, t)
                RingSettings.setThemeId(context, "custom")
                RingEvents.onSettingsChanged?.invoke()
                updateAll(context)
                return
            }
            ACTION_NEXT_SCENE -> {
                val names = RingSettings.presetNames(context)
                if (names.isEmpty()) {
                    // Sin escenas guardadas: abre la configuración para crear una.
                    runCatching {
                        context.startActivity(
                            Intent(context, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                    return
                }
                val prefs = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
                val idx = (prefs.getInt(KEY_SCENE_IDX, -1) + 1) % names.size
                prefs.edit().putInt(KEY_SCENE_IDX, idx).apply()
                RingSettings.getPreset(context, names[idx])?.let {
                    RingSettings.applyPreset(context, it)
                    RingEvents.onSettingsChanged?.invoke()
                }
                updateAll(context)
                return
            }
        }
        super.onReceive(context, intent)
    }
}
