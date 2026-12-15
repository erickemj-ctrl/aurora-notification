package com.auroranotification.ring

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * F4 — Acceso directo en acciones rápidas (Quick Settings) al menú de
 * configuración de la app (MainActivity).
 *
 * Nota de compatibilidad (I-011): algunos frameworks (MIUI) no incluyen la
 * sobrecarga `startActivityAndCollapse(PendingIntent)` y su llamada lanza
 * NoSuchMethodError. Se usa una cadena de lanzamiento con respaldo y captura
 * de Throwable para que el tile nunca rompa la app.
 */
class ReubicarTileService : TileService() {

    private fun refreshTile() {
        qsTile?.apply {
            label = getString(R.string.tile_label)
            icon = Icon.createWithResource(this@ReubicarTileService, R.drawable.ic_tile_ring)
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onTileAdded() {
        refreshTile()
    }

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val launched = runCatching {
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(intent)
            } else {
                val pending = PendingIntent.getActivity(
                    this, 0, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                @Suppress("DEPRECATION")
                startActivityAndCollapse(pending)
            }
            true
        }.getOrDefault(false)

        // Respaldo (p. ej. MIUI, que puede bloquear o no soportar las vías anteriores).
        if (!launched) {
            runCatching { startActivity(intent) }
        }
    }
}
