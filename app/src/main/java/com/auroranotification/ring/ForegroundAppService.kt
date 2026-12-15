package com.auroranotification.ring

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * F11 — Detección de la app en primer plano para ocultar/mostrar el ring
 * con animación al entrar en apps protegidas o elegidas.
 *
 * PRIVACIDAD: solo escucha eventos de ventana (qué app está en primer plano).
 * NO lee contenido de pantalla (canRetrieveWindowContent = false).
 */
class ForegroundAppService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            event.packageName?.toString()?.let { pkg ->
                RingEvents.onForegroundApp?.invoke(pkg)
            }
        }
    }

    override fun onInterrupt() {}
}
