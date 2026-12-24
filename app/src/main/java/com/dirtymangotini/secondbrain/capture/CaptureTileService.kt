package com.dirtymangotini.secondbrain.capture

import android.annotation.SuppressLint
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.dirtymangotini.secondbrain.R

/** Quick Settings tile: one tap opens Second Brain with the quick capture box ready. */
class CaptureTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            label = getString(R.string.tile_label)
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    // Android 14+ gets the PendingIntent form. Older Android needs the Intent form below.
    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(CaptureEntry.quickCapturePendingIntent(this))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(CaptureEntry.quickCaptureIntent(this))
        }
    }
}
