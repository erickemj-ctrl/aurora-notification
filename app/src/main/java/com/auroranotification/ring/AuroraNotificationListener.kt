package com.auroranotification.ring

import android.app.Notification
import android.content.pm.ApplicationInfo
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.graphics.drawable.toBitmap

/**
 * Listener de notificaciones.
 *
 * PRIVACIDAD (REQ-007, enmendado en F63):
 * - Por defecto se transmite SOLO el nombre de paquete (para el icono ~4 s).
 * - F63 añade la «Vista previa de mensajes»: una preferencia APAGADA por
 *   defecto. Solo si el usuario la activa se lee título/cuerpo de las apps
 *   permitidas, y el texto vive únicamente en [MessageStore] (memoria del
 *   proceso: sin disco, sin red — la app sigue sin permiso INTERNET).
 * - Si la preferencia está apagada, el comportamiento es idéntico al de F2.
 */
class AuroraNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        // F2: se transmite SOLO el nombre de paquete (para mostrar su icono ~4 s).
        RingEvents.onAppNotification?.invoke(pkg)

        // F63: vista previa de mensajes — apagada por defecto.
        if (!RingSettings.msgPreviewEnabled(this)) return
        if (pkg == packageName) return   // nunca nuestras propias notificaciones

        // En builds de depuración se permite el paquete de shell para poder
        // probar la función con `cmd notification post` (no existe en release).
        val debugShell = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0 &&
            pkg == "com.android.shell"
        if (!debugShell && pkg !in RingSettings.MSG_PREVIEW_APPS) return

        val n = sbn.notification ?: return
        val extras = n.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
        val body = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString() ?: return
        val label = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault(pkg)
        // F63b: icono de la app para la burbuja 💬 y la tarjeta (solo memoria)
        val icon = runCatching {
            packageManager.getApplicationIcon(pkg).toBitmap(96, 96)
        }.getOrNull()

        MessageStore.push(pkg, label, title, body, n, icon)
        RingEvents.onMessagePosted?.invoke(pkg)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        // F63: el recuento no se decrementa; se limpia al abrir la tarjeta.
    }
}
