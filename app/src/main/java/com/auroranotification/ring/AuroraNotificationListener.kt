package com.auroranotification.ring

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Listener de notificaciones (F1B: esqueleto para solicitar el permiso).
 *
 * Alcance autorizado en F1B: solo declarar el servicio y permitir que el usuario
 * conceda el acceso. La lógica de F2 (mostrar el icono de la app emisora ~4 s en
 * el centro del ring) se implementará con autorización de esa fase.
 *
 * PRIVACIDAD (REQ-007): F2 solo leerá el paquete/icono de la notificación;
 * título y cuerpo se descartarán y no se almacenarán ni enviarán nunca.
 */
class AuroraNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        // F2: notificar al servicio del ring con el paquete emisor (sin contenido).
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        // F2: sin uso previsto.
    }
}
