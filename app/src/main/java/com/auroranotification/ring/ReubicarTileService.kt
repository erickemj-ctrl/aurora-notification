package com.auroranotification.ring

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * F4 — Acceso directo en acciones rápidas (Quick Settings) a la pantalla
 * "Reubicar ring".
 */
class ReubicarTileService : TileService() {

    private fun refreshTile() {
        qsTile?.apply {
            label = getString(R.string.tile_label)
            icon = Icon.createWithResource(this@ReubicarTileService, R.drawable.ic_stat_ring)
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
        val intent = Intent(this, ReubicarActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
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
    }
}
