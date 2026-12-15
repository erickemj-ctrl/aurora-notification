package com.auroranotification.ring

import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * F4 → F17 — Tile de Ajustes rápidos.
 *
 * F17: el toque YA NO abre la app; ahora es un interruptor que muestra/oculta
 * el ring de un toque (estado del tile: activo = ring visible, inactivo =
 * oculto por el usuario). Mantener pulsado abre la configuración, vía el
 * intent QS_TILE_PREFERENCES declarado en MainActivity.
 *
 * Nota de compatibilidad (I-011): al no lanzar ninguna actividad desde aquí,
 * la incompatibilidad de MIUI con `startActivityAndCollapse` deja de aplicar.
 */
class ReubicarTileService : TileService() {

    private fun refreshTile() {
        qsTile?.apply {
            label = getString(R.string.tile_label)
            icon = Icon.createWithResource(this@ReubicarTileService, R.drawable.ic_tile_ring)
            val hidden = RingSettings.userHidden(this@ReubicarTileService)
            state = if (hidden) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
            if (Build.VERSION.SDK_INT >= 30) {
                stateDescription = getString(
                    if (hidden) R.string.tile_state_hidden else R.string.tile_state_visible
                )
            }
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
        RingSettings.setUserHidden(this, !RingSettings.userHidden(this))
        refreshTile()
        // Avisa al servicio en vivo (si corre) y lo arranca (si no) para que
        // aplique el estado de visibilidad.
        RingEvents.onSettingsChanged?.invoke()
        runCatching {
            val i = Intent(this, RingOverlayService::class.java)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        }
    }
}
