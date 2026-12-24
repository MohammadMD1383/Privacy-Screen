package com.example.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Android Quick Settings / Control Center Tile for one-tap activation of Privacy Screen
 * from anywhere on the device. Unlocking via the tile still requires biometric/PIN verification.
 */
class PrivacyTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        refreshTileVisualState()
    }

    override fun onTileAdded() {
        super.onTileAdded()
        refreshTileVisualState()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onClick() {
        super.onClick()
        when {
            // Unlocking from the tile still requires biometric or PIN verification.
            OverlayRuntimeState.state.value.isLocked -> PrivacyLockService.requestUnlock()
            isLocked -> unlockAndRun(::startLock)
            else -> startLock()
        }
    }

    private fun startLock() {
        scope.launch {
            if (PrivacyLockService.startLock() == PrivacyLockService.StartResult.LOCKED) {
                refreshTileVisualState()
            } else {
                // Setup is incomplete, and the app shows what is missing.
                openAppAndCollapse()
            }
        }
    }

    private fun refreshTileVisualState() {
        val tile = qsTile ?: return
        val locked = OverlayRuntimeState.state.value.isLocked
        tile.label = getString(R.string.qs_tile_label)
        tile.state = if (locked) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(
                if (locked) R.string.qs_tile_subtitle_active else R.string.qs_tile_subtitle_inactive
            )
        }
        tile.updateTile()
    }

    // Below Android 14 there is only the variant that takes an Intent.
    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openAppAndCollapse() {
        val intent = Intent(this, MainActivity::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
