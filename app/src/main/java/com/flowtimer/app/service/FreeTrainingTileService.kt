package com.flowtimer.app.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import com.flowtimer.app.R
import com.flowtimer.app.ui.ACTION_START_FREE_TRAINING

/**
 * Quick-settings tile: one tap from anywhere starts a training (V4 §3.6).
 *
 * The tile is the most literal expression of the app's promise — it is reachable
 * without opening the app at all. It deliberately does **not** run a session in
 * the tile process: it hands the intent to `MainActivity` (the session lives in
 * a view model plus a foreground service, not in a tile) and never starts the
 * foreground service from here.
 *
 * Locked devices are handled explicitly, because tapping it would launch an
 * activity the user cannot see yet — for a workout start that is worse than
 * nothing. (No `@RequiresApi` guard: minSdk 26 already covers `TileService`.)
 */
class FreeTrainingTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            label = getString(R.string.tile_train_label)
            state = android.service.quicksettings.Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) {
            // Unlock first; the tile stays available in the shade.
            unlockAndRun { launchApp() }
        } else {
            launchApp()
        }
    }

    // The deprecated overload is the only one that exists below Android 14;
    // the version check above picks it exactly there, so the finding is
    // knowingly accepted rather than worked around.
    @Suppress("StartActivityAndCollapseDeprecated")
    private fun launchApp() {
        val intent = Intent(this, com.flowtimer.app.MainActivity::class.java).apply {
            action = ACTION_START_FREE_TRAINING
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // TileService runs without an activity; Android 14+ requires the
            // starter to grant the launch explicitly, otherwise the tap is
            // silently dropped.
            val pending = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

}
