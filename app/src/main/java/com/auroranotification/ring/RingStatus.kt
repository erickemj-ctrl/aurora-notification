package com.auroranotification.ring

import android.graphics.Bitmap

/**
 * Estado visible del ring (F2).
 *
 * Prioridad del centro: NOTIFICACIÓN (icono de app, ~4 s) >
 * MÚSICA (nota, mientras haya reproducción) > CONECTIVIDAD (Wi-Fi / 4G/5G).
 *
 * @param batteryPct       porcentaje de batería 0..100
 * @param charging         true si está cargando
 * @param onWifi           true si la conexión activa es Wi-Fi
 * @param networkLabel     etiqueta de red móvil ("5G", "4G", "3G", "2G", "•")
 * @param signalLevel      nivel de señal móvil 0..4 (puntos encendidos)
 * @param musicPlaying     true si hay reproducción de audio (USAGE_MEDIA)
 * @param notificationIcon icono de la app que notificó (si != null, manda en el centro)
 */
data class RingStatus(
    val batteryPct: Int = 100,
    val charging: Boolean = false,
    val onWifi: Boolean = true,
    val networkLabel: String = "•",
    val signalLevel: Int = 0,
    val musicPlaying: Boolean = false,
    val notificationIcon: Bitmap? = null,
    /** F30: ms restantes de la cuenta atrás activa (0 = ninguna). */
    val countdownRemainingMs: Long = 0L,
    /** F101: datos de carga para el centro ("≈45 min" o "≈45 min|18W"; null = sin estimación). */
    val chargeEta: String? = null,
    /** F105: icono de la app que está descargando (pulsa en el centro; null = sin descarga). */
    val downloadIcon: Bitmap? = null,
    /** F105: lo que falta ("Faltan45,3 MB · ~4 min" o "Faltan45 %"; null = sin descarga). */
    val downloadText: String? = null,
)
