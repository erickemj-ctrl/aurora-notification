package com.auroranotification.ring

/**
 * Puente de eventos entre componentes de la misma app (F2/F2B).
 *
 * - onAppNotification: el listener avisa de una notificación, pasando SOLO el
 *   paquete (nunca el contenido; REQ-007).
 * - onSettingsChanged: MainActivity avisa al servicio de un cambio de ajustes
 *   (p. ej. tamaño del ring) para aplicarlo en vivo.
 */
object RingEvents {
    @Volatile
    var onAppNotification: ((String) -> Unit)? = null

    @Volatile
    var onSettingsChanged: (() -> Unit)? = null
}
