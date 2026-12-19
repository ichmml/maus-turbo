package de.mdm3d.mausturbo

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Schnelleinstellungs-Kachel zum An- und Ausschalten ohne die App zu öffnen. */
class TurboTile : TileService() {

    override fun onStartListening() {
        refresh()
    }

    override fun onClick() {
        Prefs.setEnabled(this, !Prefs.enabled(this))
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val on = Prefs.enabled(this)
        tile.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = if (on) String.format("%.1fx", Prefs.speed(this)) else "Aus"
        tile.updateTile()
    }
}
