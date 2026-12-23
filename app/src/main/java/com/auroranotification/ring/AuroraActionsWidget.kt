package com.auroranotification.ring

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews

/**
 * F18 — Widget "Aurora Acciones": acciones rápidas desde el escritorio sin
 * abrir la app: ▶/⏸ (reproducir/pausar la media activa) y linterna.
 * Requiere que el servicio del ring esté vivo (es su estado el que usa).
 */
class AuroraActionsWidget : AppWidgetProvider() {

    companion object {
        const val ACTION_MEDIA = "com.auroranotification.ring.WIDGET_MEDIA"
        const val ACTION_TORCH = "com.auroranotification.ring.WIDGET_TORCH"

        fun update(context: Context, mgr: AppWidgetManager) {
            val ids = WidgetCommon.ids(context, AuroraActionsWidget::class.java)
            if (ids.isEmpty()) return
            val views = RemoteViews(context.packageName, R.layout.widget_actions)
            // F123 (B6): los botones reflejan el estado real (lo publica el
            // servicio en WidgetCommon) y se tiñen con el acento del tema.
            val accent = WidgetCommon.themeData(context).accent
            views.setTextViewText(
                R.id.widget_btn_media,
                context.getString(
                    if (WidgetCommon.mediaPlaying) R.string.master_pause else R.string.master_play
                )
            )
            views.setTextColor(
                R.id.widget_btn_media,
                if (WidgetCommon.mediaPlaying) accent else 0xFFFFFFFF.toInt()
            )
            views.setTextViewText(
                R.id.widget_btn_torch,
                context.getString(
                    if (WidgetCommon.torchOn) R.string.master_torch_off else R.string.master_torch
                )
            )
            views.setTextColor(
                R.id.widget_btn_torch,
                if (WidgetCommon.torchOn) accent else 0xFFFFFFFF.toInt()
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_media,
                WidgetCommon.actionPending(context, AuroraActionsWidget::class.java, ACTION_MEDIA, 4)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_torch,
                WidgetCommon.actionPending(context, AuroraActionsWidget::class.java, ACTION_TORCH, 5)
            )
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
        when (intent.action) {
            ACTION_MEDIA, ACTION_TORCH -> {
                // Asegura el servicio (su estado de media/linterna es el que se usa).
                runCatching {
                    val i = Intent(context, RingOverlayService::class.java)
                    if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i)
                    else context.startService(i)
                }
                val task = if (intent.action == ACTION_MEDIA) {
                    RingEvents.onQuickMedia
                } else {
                    RingEvents.onQuickTorch
                }
                task?.invoke() ?: android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
                    {
                        if (intent.action == ACTION_MEDIA) RingEvents.onQuickMedia?.invoke()
                        else RingEvents.onQuickTorch?.invoke()
                    },
                    500
                )
                return
            }
        }
        super.onReceive(context, intent)
    }
}
