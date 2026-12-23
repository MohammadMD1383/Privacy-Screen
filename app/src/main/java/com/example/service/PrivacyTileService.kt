package com.example.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.example.MainActivity
import com.example.R

/**
 * Android Quick Settings / Control Center Tile for one-tap activation of Privacy Screen
 * from anywhere on the device. Unlocking via the tile still requires biometric/PIN verification.
 */
@RequiresApi(Build.VERSION_CODES.N)
class PrivacyTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTileVisualState()
    }

    override fun onTileAdded() {
        super.onTileAdded()
        refreshTileVisualState()
    }

    override fun onClick() {
        super.onClick()
        val isCurrentlyLocked = OverlayRuntimeState.state.value.isLocked

        if (!Settings.canDrawOverlays(this)) {
            val setupIntent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            launchActivityAndCollapseCompat(setupIntent, requestCode = 201)
            return
        }

        if (isCurrentlyLocked) {
            // Require biometric/PIN authentication even when tapped from Quick Settings
            val unlockIntent = Intent(this, BiometricUnlockActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                )
            }
            launchActivityAndCollapseCompat(unlockIntent, requestCode = 202)
        } else {
            PrivacyOverlayService.startLock(this)
            refreshTileVisualState(forceActive = true)
            // Collapse Quick Settings shade seamlessly via translucent trampoline if needed
            val collapseIntent = Intent(this, BiometricUnlockActivity::class.java).apply {
                putExtra(BiometricUnlockActivity.EXTRA_COLLAPSE_ONLY, true)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                )
            }
            launchActivityAndCollapseCompat(collapseIntent, requestCode = 203)
        }
    }

    private fun refreshTileVisualState(forceActive: Boolean? = null) {
        val tile = qsTile ?: return
        val locked = forceActive ?: OverlayRuntimeState.state.value.isLocked
        tile.label = getString(R.string.qs_tile_label)
        tile.state = if (locked) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(
                if (locked) R.string.qs_tile_subtitle_active else R.string.qs_tile_subtitle_inactive
            )
        }
        tile.updateTile()
    }

    private fun launchActivityAndCollapseCompat(intent: Intent, requestCode: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
