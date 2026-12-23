package com.auroranotification.ring

/**
 * Puente de eventos entre componentes de la misma app (F2/F2B/F4).
 *
 * - onAppNotification: el listener avisa de una notificación, pasando SOLO el
 *   paquete (REQ-007: el contenido nunca viaja por aquí).
 * - onMessagePosted (F63): solo si el usuario activó la vista previa de
 *   mensajes, avisa de que hay un mensaje nuevo; el texto vive en
 *   [MessageStore] (memoria, sin persistencia ni red).
 * - onSettingsChanged: avisa de cambios de ajustes (tamaño, posición).
 * - onRingVisibility: oculta/muestra el ring durante la reubicación (F4).
 */
object RingEvents {
    @Volatile
    var onAppNotification: ((String) -> Unit)? = null

    /** F63: llegó un mensaje de una app permitida (vista previa activada). */
    @Volatile
    var onMessagePosted: ((String) -> Unit)? = null

    /** F74: cancelar una notificación desde la tarjeta (Marcar leído/Silenciar). */
    @Volatile
    var onCancelNotification: ((String) -> Unit)? = null

    @Volatile
    var onSettingsChanged: (() -> Unit)? = null

    @Volatile
    var onRingVisibility: ((Boolean) -> Unit)? = null

    /** F11: paquete de la app que pasa a primer plano. */
    @Volatile
    var onForegroundApp: ((String) -> Unit)? = null

    /** F15: previsualizar la animación (ocultar y mostrar el ring). */
    @Volatile
    var onPreviewAnimation: (() -> Unit)? = null

    /** F15: asegurar que el ring esté visible/adjunto (p. ej. al abrir la app). */
    @Volatile
    var onEnsureVisible: (() -> Unit)? = null

    /** F18: acciones rápidas desde el widget (reproducir/pausar). */
    var onQuickMedia: (() -> Unit)? = null

    /** F18: acciones rápidas desde el widget (linterna). */
    var onQuickTorch: (() -> Unit)? = null

    /**
     * F124: widget maestro — acción rápida genérica por id
     * (timer|compass|weather|app|dnd|camera). El servicio la despacha con la
     * MISMA lógica que las burbujas del ring; un solo hook en vez de seis.
     */
    @Volatile
    var onQuickAction: ((String) -> Unit)? = null

    /** F30: iniciar la cuenta atrás (panel de acciones rápidas / ajustes). */
    var onQuickCountdown: (() -> Unit)? = null

    /** F107f: la popup eligió el tiempo (minutos) → arrancar la cuenta atrás. */
    var onStartCountdown: ((Int) -> Unit)? = null

    /** F107g: la popup pidió SUMAR tiempo a la cuenta atrás en marcha. */
    var onAddCountdown: ((Int) -> Unit)? = null

    /** F105: notificación con progreso de descarga (paquete, %0-100). */
    @Volatile
    var onDownloadProgress: ((String, Int) -> Unit)? = null

    /** F101b (depuración): forzar el ETA bajo el % del ring. */
    @Volatile
    var onDebugEta: ((String) -> Unit)? = null

    /** F108 (depuración): abrir la tarjeta de mensajes directamente. */
    @Volatile
    var onDebugOpenCard: (() -> Unit)? = null

    /** F108 (depuración): enviar una respuesta al hilo más reciente. */
    @Volatile
    var onDebugReply: ((String) -> Unit)? = null

    /** F102/F109/F110 (depuración): destello BT (nombre:nivel). */
    @Volatile
    var onDebugBt: ((String, Int) -> Unit)? = null

    /** F109/F110 (depuración): forzar un vistazo (steps|storage). */
    @Volatile
    var onDebugGlance: ((String) -> Unit)? = null

    /** F113 (depuración): ocultar/mostrar el ring a pedido (prueba del plegado). */
    @Volatile
    var onDebugHide: ((Boolean) -> Unit)? = null

    /** F117 (depuración): dar un paso del anti burn-in ya. */
    @Volatile
    var onDebugBurn: (() -> Unit)? = null

    /** F119: nombre del llamador (notificación de llamada del marcador). */
    @Volatile
    var onCallName: ((String?) -> Unit)? = null

    /** F133: acciones de la notificación de llamada — (contestar, rechazar).
     *  Son los PendingIntent del propio marcador; solo viven en memoria
     *  (REQ-007) y se envían desde la píldora del ring. */
    @Volatile
    var onCallActions: ((android.app.PendingIntent?, android.app.PendingIntent?) -> Unit)? = null

    /** F119 (depuración): simular una llamada — estado de telefonía + nombre. */
    @Volatile
    var onDebugCall: ((Int, String?) -> Unit)? = null

    /** F121 (depuración): sondeo de isOpActive de otras apps. */
    @Volatile
    var onDebugOpCheck: (() -> Unit)? = null

    /** F122 (depuración): forzar una temperatura de batería (°C). */
    @Volatile
    var onDebugTemp: ((Float) -> Unit)? = null

    /** F134 (depuración): forzar el aviso de accesos 📷/🎤 en el ring. */
    @Volatile
    var onDebugPrivacy: ((String?) -> Unit)? = null

    /** F31: luminancia media (0..1) del fondo tras el ring, medida por accesibilidad. */
    var onBackgroundLuminance: ((Float) -> Unit)? = null
}
