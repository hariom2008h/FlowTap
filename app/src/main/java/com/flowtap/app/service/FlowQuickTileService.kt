package com.flowtap.app.service

import android.app.PendingIntent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.flowtap.app.data.FlowRepository
import com.flowtap.app.util.SystemIntegration

abstract class BaseFlowQuickTileService(private val slot: Int) : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        runCatching {
            val tile = qsTile ?: return@runCatching
            val repo = FlowRepository(applicationContext)
            val shortcuts = repo.loadShortcuts()
            val savedId = SystemIntegration.getQuickTileShortcut(applicationContext, slot)
            val sc = shortcuts.firstOrNull { it.id == savedId }
                ?: shortcuts.getOrNull(slot - 1)
                ?: shortcuts.firstOrNull()

            val iconKey = SystemIntegration.getQuickTileIcon(applicationContext, slot)
                ?: sc?.iconKey
                ?: "bolt"

            tile.icon = Icon.createWithResource(applicationContext, SystemIntegration.tileIconRes(iconKey))
            tile.label = sc?.title?.take(18) ?: "FlowTap $slot"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = if (sc != null) "FlowTap" else "Tap to assign"
            }
            tile.state = if (sc != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        runCatching {
            val repo = FlowRepository(applicationContext)
            val shortcuts = repo.loadShortcuts()
            val savedId = SystemIntegration.getQuickTileShortcut(applicationContext, slot)
            val sc = shortcuts.firstOrNull { it.id == savedId }
                ?: shortcuts.getOrNull(slot - 1)
                ?: shortcuts.firstOrNull()
            if (sc == null) return@runCatching

            val intent = SystemIntegration.buildRunnerIntent(applicationContext, sc.id)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pi = PendingIntent.getActivity(
                    applicationContext,
                    700 + slot,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                startActivityAndCollapse(pi)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }
    }
}

class FlowQuickTile1Service : BaseFlowQuickTileService(slot = 1)
class FlowQuickTile2Service : BaseFlowQuickTileService(slot = 2)
class FlowQuickTile3Service : BaseFlowQuickTileService(slot = 3)
class FlowQuickTile4Service : BaseFlowQuickTileService(slot = 4)
class FlowQuickTile5Service : BaseFlowQuickTileService(slot = 5)
class FlowQuickTile6Service : BaseFlowQuickTileService(slot = 6)
