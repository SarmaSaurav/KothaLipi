package com.axomiya.tinyasr.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.axomiya.tinyasr.KothaLipiApp
import com.axomiya.tinyasr.MainActivity
import com.axomiya.tinyasr.asr.EnginePhase
import com.axomiya.tinyasr.i18n.stringsFor

/**
 * Quick Settings tile for one-tap Assamese dictation from anywhere.
 */
class DictationTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileState()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        val app = application as KothaLipiApp
        if (app.speechEngine.state.value.phase == EnginePhase.LISTENING) {
            app.stopDictationService()
            syncTileState()
            return
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_START_MIC, true)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                42,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(launchIntent)
        }
    }

    private fun syncTileState() {
        val tile = qsTile ?: return
        val app = application as KothaLipiApp
        val strings = stringsFor(app.currentUiLanguage())
        val isListening = app.speechEngine.state.value.phase == EnginePhase.LISTENING

        tile.label = strings.appTitle
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (isListening) strings.statusListening else strings.startListening
        }
        tile.state = if (isListening) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
