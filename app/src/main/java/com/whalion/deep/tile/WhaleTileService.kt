package com.whalion.deep.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.whalion.deep.MainActivity
import com.whalion.deep.data.ProfileRepository
import com.whalion.deep.data.Schedule

@RequiresApi(Build.VERSION_CODES.N)
class WhaleTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        update()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            action = "com.whalion.deep.DAILY"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 9200, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun update() {
        val tile = qsTile ?: return
        val profile = runCatching { ProfileRepository(this).profile.value }.getOrDefault(null)
        tile.label = "Whale dive"
        tile.state = Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (profile != null) {
                val done = (profile.days[Schedule.todayIndex()]?.answered ?: 0) > 0
                if (done) "Dived today" else "Dive today"
            } else "Dive today"
        }
        tile.updateTile()
    }
}