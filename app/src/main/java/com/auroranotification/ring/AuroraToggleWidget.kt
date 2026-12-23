package com.auroranotification.ring

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews

/**
 * F18 — Widget "Aurora Interruptor": muestra/oculta el ring de un toque,
 * sin abrir la app (misma lógica que el tile de ajustes rápidos). El texto
 * refleja el estado actual: "Ocultar ring" / "Mostrar ring".
 */
class AuroraToggleWidget : AppWidgetProvider() {

    companion object {
        const val ACTION_TOGGLE = "com.auroranotification.ring.WIDGET_TOGGLE"

        fun update(context: Context, mgr: AppWidgetManager) {
            val ids = WidgetCommon.ids(context, AuroraToggleWidget::class.java)
            if (ids.isEmpty()) return
            val hidden = RingSettings.userHidden(context)
            val views = RemoteViews(context.packageName, R.layout.widget_toggle)
            views.setTextViewText(
                R.id.widget_toggle_btn,
                context.getString(if (hidden) R.string.widget_toggle_show else R.string.widget_toggle_hide)
            )
            // F123 (B7): cuando el ring está oculto el botón se tiñe en ámbar
            // y el icono se atenúa — se ve de un vistazo sin leer el texto.
            views.setTextColor(
                R.id.widget_toggle_btn,
                if (hidden) 0xFFFFC53D.toInt() else 0xFFFFFFFF.toInt()
            )
            views.setFloat(
                R.id.widget_toggle_icon, "setAlpha", if (hidden) 0.45f else 1f
            )
            views.setOnClickPendingIntent(
                R.id.widget_toggle_btn,
                WidgetCommon.actionPending(context, AuroraToggleWidget::class.java, ACTION_TOGGLE, 3)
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
        if (intent.action == ACTION_TOGGLE) {
            RingSettings.setUserHidden(context, !RingSettings.userHidden(context))
            RingEvents.onSettingsChanged?.invoke()
            runCatching {
                val i = Intent(context, RingOverlayService::class.java)
                if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i)
                else context.startService(i)
            }
            WidgetCommon.updateAll(context)
            return
        }
        super.onReceive(context, intent)
    }
}
