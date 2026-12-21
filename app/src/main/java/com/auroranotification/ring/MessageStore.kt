package com.auroranotification.ring

import android.app.Notification

/**
 * F63/F74 — Vista previa de mensajes (opcional, APAGADA por defecto).
 *
 * F74: cola de hasta **5 hilos** en memoria (varios remitentes a la vez);
 * `threads[0]` es el más reciente (el que muestra la burbuja) y la tarjeta
 * puede listarlos todos. `count` = mensajes llegados desde la última
 * apertura de la tarjeta; `muted` = apps silenciadas durante la sesión.
 *
 * PRIVACIDAD (REQ-007): almacén EXCLUSIVAMENTE EN MEMORIA — nunca se
 * persiste (sin escrituras en disco), nunca sale del proceso y no hay red
 * (la app sigue sin permiso INTERNET). Solo se llena si el usuario activó
 * `RingSettings.msgPreviewEnabled`.
 */
object MessageStore {
    /** Un hilo de conversación reciente (solo memoria). */
    data class Msg(
        val pkg: String,
        val appLabel: String,
        val title: String,
        val text: String,
        val time: Long,
        val icon: android.graphics.Bitmap?,
        val notification: Notification,
        /** clave StatusBarNotification para cancelar/responder (F74). */
        val key: String,
    )

    @Volatile
    var threads: List<Msg> = emptyList()
        private set

    @Volatile
    var count: Int = 0

    /** Apps silenciadas desde la tarjeta (sesión, sin persistir). */
    val muted: MutableSet<String> =
        java.util.Collections.synchronizedSet(mutableSetOf<String>())

    /** El hilo más reciente (el que ve la burbuja). */
    val latest: Msg? get() = threads.firstOrNull()

    /** F108b: ¿este mensaje permite respuesta inline (acción con RemoteInput)? */
    fun hasReply(msg: Msg): Boolean =
        msg.notification.actions?.any { !it.remoteInputs.isNullOrEmpty() } == true

    fun push(
        pkg: String,
        label: String,
        title: String,
        body: String,
        n: Notification,
        icon: android.graphics.Bitmap?,
        key: String,
    ) {
        if (pkg in muted) return
        val msg = Msg(pkg, label, title, body, System.currentTimeMillis(), icon, n, key)
        // F108b: un resumen («N mensajes nuevos», SIN acciones) NO debe
        // reemplazar al hilo del chat individual que sí tiene «Responder»:
        // si el hilo actual de esa app permite responder y el nuevo no, se
        // conserva el actual (el chat individual se sigue actualizando con
        // cada mensaje, así que el texto no se queda cortado).
        val actual = threads.firstOrNull { it.pkg == pkg }
        val conservar = actual != null && hasReply(actual) && !hasReply(msg)
        val lista = if (conservar) {
            listOf(actual) + threads.filter { it.pkg != pkg }
        } else {
            (listOf(msg) + threads.filter { it.pkg != pkg })
        }
        threads = lista.take(5)
        count += 1
    }

    /** Al abrir la tarjeta se marcan como vistas (el badge desaparece). */
    fun markSeen() {
        count = 0
    }

    /** F74: quita un hilo (marcar leído / silenciar / responder). */
    fun removeThread(key: String) {
        threads = threads.filter { it.key != key }
    }

    /** F74: deja de mostrar la app durante la sesión. */
    fun mute(pkg: String) {
        muted.add(pkg)
    }

    fun clear() {
        threads = emptyList()
        count = 0
    }
}
