package com.auroranotification.ring

/**
 * Puente de eventos entre procesos/servicios de la misma app (F2).
 *
 * El NotificationListenerService avisa al servicio del ring de que una app
 * ha notificado, pasando SOLO el nombre de paquete. Nunca se transmite
 * contenido de la notificación (REQ-007).
 */
object RingEvents {
    @Volatile
    var onAppNotification: ((String) -> Unit)? = null
}
