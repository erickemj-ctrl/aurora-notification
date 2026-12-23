package com.auroranotification.ring

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * F3: reinicia el ring tras el arranque del dispositivo, si el permiso de
 * overlay está concedido. En MIUI es necesario que la app tenga permiso de
 * "autoarranque" (documentado en el informe de validación MIUI-1/MIUI-2).
 *
 * F123 (A3): también se refrescan los widgets tras un arranque o tras
 * ACTUALIZAR la APK (MY_PACKAGE_REPLACED) — algunos launchers dejan el
 * widget viejo o en blanco hasta que algo lo redibuja.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                // F13: respeta el arranque automático configurable
                if (RingSettings.autoStartEnabled(context) && Settings.canDrawOverlays(context)) {
                    RingOverlayService.start(context)
                }
            }
            Intent.ACTION_MY_PACKAGE_REPLACED -> { /* solo refresco de widgets */ }
            else -> return
        }
        runCatching { WidgetCommon.updateAll(context) }
    }
}
