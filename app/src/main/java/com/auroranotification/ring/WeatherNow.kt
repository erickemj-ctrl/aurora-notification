package com.auroranotification.ring

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * F30 — Clima opcional para el modo vistazo (Open-Meteo, gratis y sin clave).
 *
 * Solo se usa si el usuario activa el clima en los ajustes (permiso de
 * ubicación concedido por él). La última lectura se cachea en preferencias
 * y el resto de funciones de la app no necesita red ni ubicación.
 */
object WeatherNow {

    fun hasLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /** Última ubicación conocida (GPS/red/pasiva), o null si no hay permiso/datos. */
    fun lastLocation(context: Context): Pair<Double, Double>? {
        if (!hasLocationPermission(context)) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        for (provider in listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )) {
            val loc = try {
                lm.getLastKnownLocation(provider)
            } catch (_: SecurityException) {
                null
            }
            if (loc != null) return loc.latitude to loc.longitude
        }
        return null
    }

    /** Descarga temperatura y código WMO actuales; callback en el hilo principal. */
    fun fetch(lat: Double, lon: Double, callback: (tempC: Float, weatherCode: Int) -> Unit) {
        Thread {
            try {
                val url = URL(
                    "https://api.open-meteo.com/v1/forecast" +
                        "?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&timezone=auto"
                )
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    requestMethod = "GET"
                }
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                val current = JSONObject(text).getJSONObject("current")
                val temp = current.getDouble("temperature_2m").toFloat()
                val code = current.getInt("weather_code")
                Log.d("WeatherNow", "OK $temp C code=$code")
                Handler(Looper.getMainLooper()).post { callback(temp, code) }
            } catch (e: Exception) {
                // Sin red o sin datos: el vistazo usa la caché anterior si existe.
                Log.e("WeatherNow", "fetch failed", e)
            }
        }.start()
    }

    /** Códigos WMO -> tipo de glifo del vistazo. */
    fun kindForCode(code: Int): String = when (code) {
        0 -> "w_clear"
        1, 2 -> "w_partly"
        3 -> "w_cloud"
        45, 48 -> "w_fog"
        51, 53, 55, 61, 63, 65, 66, 67, 80, 81, 82 -> "w_rain"
        71, 73, 75, 77, 85, 86 -> "w_snow"
        95, 96, 99 -> "w_thunder"
        else -> "w_cloud"
    }
}
