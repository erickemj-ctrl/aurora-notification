package com.auroranotification.ring

/**
 * Estado visible del ring (F1).
 *
 * @param batteryPct  porcentaje de batería 0..100
 * @param charging    true si está cargando
 * @param onWifi      true si la conexión activa es Wi-Fi
 * @param networkLabel etiqueta de red móvil ("5G", "4G", "3G", "2G", "•")
 * @param signalLevel nivel de señal móvil 0..4 (puntos encendidos)
 */
data class RingStatus(
    val batteryPct: Int = 100,
    val charging: Boolean = false,
    val onWifi: Boolean = true,
    val networkLabel: String = "•",
    val signalLevel: Int = 0,
)
