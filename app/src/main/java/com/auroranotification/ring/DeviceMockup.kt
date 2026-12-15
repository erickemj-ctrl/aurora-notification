package com.auroranotification.ring

import android.content.Context
import android.os.Build
import org.json.JSONObject

/**
 * F5 — Mockups de dispositivos.
 *
 * Carga `assets/modelos/screen_coordinates.json` (geometría por modelo) y
 * resuelve el mockup correspondiente al dispositivo actual vía [Build.MODEL],
 * con emparejamiento por familia y respaldo genérico.
 */
object DeviceMockup {

    /** Geometría en coordenadas del viewBox (0 0 1200 2400) del mockup. */
    data class Info(
        val drawableName: String,
        val screenX: Float,
        val screenY: Float,
        val screenW: Float,
        val screenH: Float,
        val screenR: Float,
        /** false = el modelo real no está en la lista y se usa un marco genérico. */
        val exact: Boolean,
    )

    fun resolve(context: Context): Info? = runCatching {
        val text = context.assets.open("modelos/screen_coordinates.json")
            .bufferedReader().use { it.readText() }
        val models = JSONObject(text).getJSONObject("models")
        val key = pickKey(Build.MODEL, models)
        val model = models.getJSONObject(key)
        val screen = model.getJSONObject("screen")
        Info(
            drawableName = "mockup_" + key.removeSuffix(".svg"),
            screenX = screen.getDouble("x").toFloat(),
            screenY = screen.getDouble("y").toFloat(),
            screenW = screen.getDouble("width").toFloat(),
            screenH = screen.getDouble("height").toFloat(),
            screenR = screen.getDouble("radius").toFloat(),
            exact = key == normalize(Build.MODEL) + ".svg",
        )
    }.getOrNull()

    private fun normalize(model: String): String =
        model.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')

    /**
     * Coincidencia exacta primero; después por familia; al final, un marco
     * neutro como respaldo.
     */
    private fun pickKey(model: String, models: JSONObject): String {
        val exact = normalize(model) + ".svg"
        if (models.has(exact)) return exact

        val m = model.lowercase()
        val candidates = models.keys().asSequence().toList()
        fun firstOrNull(vararg prefixes: String): String? = candidates.firstOrNull { k ->
            prefixes.any { k.startsWith(it) }
        }

        val family = when {
            m.contains("redmi note") -> firstOrNull("redmi_note")
            m.contains("redmi") -> firstOrNull("redmi_")
            m.contains("poco") -> firstOrNull("poco_")
            m.contains("mix fold") -> firstOrNull("xiaomi_mix_fold")
            m.contains("xiaomi") -> firstOrNull("xiaomi_")
            m.contains("fold") && m.contains("pixel") -> firstOrNull("pixel_9_pro_fold")
            m.contains("flip") && (m.contains("galaxy") || m.contains("samsung")) ->
                firstOrNull("samsung_z_flip")
            m.contains("fold") && (m.contains("galaxy") || m.contains("samsung")) ->
                firstOrNull("samsung_z_fold")
            m.contains("galaxy s") && m.contains("ultra") -> firstOrNull("samsung_s2")
            m.contains("galaxy s") -> firstOrNull("samsung_s2")
            m.contains("galaxy a") -> firstOrNull("samsung_a")
            m.contains("pixel") -> firstOrNull("pixel_")
            else -> null
        }
        return family ?: "pixel_10.svg"   // respaldo neutro (tipología T2)
    }
}
