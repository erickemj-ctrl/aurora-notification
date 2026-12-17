package com.auroranotification.ring

import android.app.Notification

/**
 * F63 — Vista previa de mensajes (opcional, APAGADA por defecto).
 *
 * Almacén EXCLUSIVAMENTE EN MEMORIA del último mensaje: nunca se persiste
 * (sin escrituras en disco), nunca sale del proceso y no hay red (la app
 * sigue sin permiso INTERNET). Solo se llena si el usuario activó
 * `RingSettings.msgPreviewEnabled`.
 *
 * `count` = mensajes llegados desde la última apertura de la tarjeta.
 */
object MessageStore {
    @Volatile var appPkg: String = ""
    @Volatile var appLabel: String = ""
    @Volatile var title: String = ""
    @Volatile var text: String = ""
    @Volatile var count: Int = 0
    @Volatile var time: Long = 0L
    @Volatile var notification: Notification? = null

    /** F63b: icono de la app emisora (96×96, solo memoria) para la burbuja/tarjeta. */
    @Volatile var icon: android.graphics.Bitmap? = null

    fun push(
        pkg: String,
        label: String,
        title: String,
        body: String,
        n: Notification,
        icon: android.graphics.Bitmap?,
    ) {
        appPkg = pkg
        appLabel = label
        this.title = title
        text = body
        notification = n
        this.icon = icon
        time = System.currentTimeMillis()
        count += 1
    }

    /** Al abrir la tarjeta se marcan como vistas (el badge desaparece). */
    fun markSeen() {
        count = 0
    }

    fun clear() {
        count = 0
        notification = null
        title = ""
        text = ""
        icon = null
    }
}
