package com.auroranotification.ring

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * F3: reinicia el ring tras el arranque del dispositivo, si el permiso de
 * overlay está concedido. En MIUI es necesario que la app tenga permiso de
 * "autoarranque" (documentado en el informe de validación MIUI-1/MIUI-2).
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        if (Settings.canDrawOverlays(context)) {
            RingOverlayService.start(context)
        }
    }
}
