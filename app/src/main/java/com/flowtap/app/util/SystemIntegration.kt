package com.flowtap.app.util

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.flowtap.app.R
import com.flowtap.app.ShortcutRunnerActivity
import com.flowtap.app.model.ShortcutFlow
import com.flowtap.app.service.FlowQuickTile1Service
import com.flowtap.app.service.FlowQuickTile2Service
import com.flowtap.app.service.FlowQuickTile3Service
import com.flowtap.app.service.FlowQuickTile4Service
import com.flowtap.app.service.FlowQuickTile5Service
import com.flowtap.app.service.FlowQuickTile6Service
import com.flowtap.app.widget.FlowTap6GridWidgetProvider
import com.flowtap.app.widget.FlowTapSingleWidgetProvider
import com.flowtap.app.widget.FlowTapWidgetProvider

object SystemIntegration {
    const val ACTION_RUN_SHORTCUT = "com.flowtap.app.ACTION_RUN_SHORTCUT"
    const val EXTRA_SHORTCUT_ID = "extra_shortcut_id"
    private const val PREFS = "flowtap_sys_prefs"

    val TILE_ICON_CHOICES = listOf(
        "bolt" to "Bolt",
        "flash" to "Torch",
        "speak" to "Voice / AI",
        "wifi" to "Wi-Fi",
        "volume" to "Volume",
        "moon" to "Night",
        "timer" to "Timer",
        "battery" to "Battery",
        "rupee" to "Rupee",
        "music" to "Music",
        "apps" to "Apps",
        "chat" to "Chat"
    )

    fun tileIconRes(iconKey: String): Int = when (iconKey) {
        "flash" -> R.drawable.ic_tile_flash
        "speak", "mic" -> R.drawable.ic_tile_mic
        "wifi", "cloud", "link" -> R.drawable.ic_tile_wifi
        "volume", "vibrate" -> R.drawable.ic_tile_volume
        "moon" -> R.drawable.ic_tile_moon
        "timer" -> R.drawable.ic_tile_timer
        "battery" -> R.drawable.ic_tile_battery
        "rupee", "calc" -> R.drawable.ic_tile_rupee
        "music" -> R.drawable.ic_tile_music
        "apps", "logic" -> R.drawable.ic_tile_apps
        "chat", "notify", "share", "copy", "text", "regex" -> R.drawable.ic_tile_chat
        else -> R.drawable.ic_tile_bolt
    }

    private fun buildCustomShortcutIcon(context: Context, iconKey: String): IconCompat {
        return runCatching {
            val size = 192
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0B57D0") }
            canvas.drawRoundRect(RectF(8f, 8f, size - 8f, size - 8f), 48f, 48f, bgPaint)
            val drawable = ContextCompat.getDrawable(context, tileIconRes(iconKey))?.mutate()
            if (drawable != null) {
                drawable.setTint(Color.WHITE)
                val pad = 48
                drawable.setBounds(pad, pad, size - pad, size - pad)
                drawable.draw(canvas)
            }
            IconCompat.createWithBitmap(bmp)
        }.getOrElse {
            IconCompat.createWithResource(context, R.mipmap.ic_launcher)
        }
    }

    fun buildRunnerIntent(context: Context, shortcutId: String): Intent =
        Intent(context, ShortcutRunnerActivity::class.java).apply {
            action = ACTION_RUN_SHORTCUT
            putExtra(EXTRA_SHORTCUT_ID, shortcutId)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        }

    fun pinShortcutToHomeScreen(context: Context, flow: ShortcutFlow): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false
        val info = ShortcutInfoCompat.Builder(context, "pin_${flow.id}_${flow.iconKey}")
            .setShortLabel(flow.title.take(20))
            .setLongLabel(flow.title)
            .setIcon(buildCustomShortcutIcon(context, flow.iconKey))
            .setIntent(buildRunnerIntent(context, flow.id))
            .build()
        return runCatching {
            ShortcutManagerCompat.requestPinShortcut(context, info, null)
        }.getOrDefault(false)
    }

    fun syncDynamicShortcuts(context: Context, shortcuts: List<ShortcutFlow>) {
        runCatching {
            val top = shortcuts.take(4).map { sc ->
                ShortcutInfoCompat.Builder(context, "dyn_${sc.id}")
                    .setShortLabel(sc.title.take(18))
                    .setLongLabel(sc.title)
                    .setIcon(buildCustomShortcutIcon(context, sc.iconKey))
                    .setIntent(buildRunnerIntent(context, sc.id))
                    .build()
            }
            ShortcutManagerCompat.setDynamicShortcuts(context, top)
        }
    }

    private fun tileClassForSlot(slot: Int): Class<*> = when (slot) {
        1 -> FlowQuickTile1Service::class.java
        2 -> FlowQuickTile2Service::class.java
        3 -> FlowQuickTile3Service::class.java
        4 -> FlowQuickTile4Service::class.java
        5 -> FlowQuickTile5Service::class.java
        else -> FlowQuickTile6Service::class.java
    }

    fun setQuickTileShortcut(context: Context, slot: Int, shortcutId: String, iconKey: String? = null) {
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("tile_slot_$slot", shortcutId)
        if (!iconKey.isNullOrBlank()) {
            editor.putString("tile_icon_$slot", iconKey)
        }
        editor.apply()
        runCatching {
            TileService.requestListeningState(context, ComponentName(context, tileClassForSlot(slot)))
        }
    }

    fun getQuickTileShortcut(context: Context, slot: Int): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("tile_slot_$slot", null)

    fun getQuickTileIcon(context: Context, slot: Int): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("tile_icon_$slot", null)

    fun setSingleWidgetShortcut(context: Context, shortcutId: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("single_widget_shortcut", shortcutId)
            .apply()
        refreshWidgets(context)
    }

    fun getSingleWidgetShortcut(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("single_widget_shortcut", null)

    fun requestPinWidget(context: Context, widgetKind: String): Boolean {
        val mgr = AppWidgetManager.getInstance(context)
        if (!mgr.isRequestPinAppWidgetSupported) return false
        val cls = when (widgetKind) {
            "single" -> FlowTapSingleWidgetProvider::class.java
            "grid6" -> FlowTap6GridWidgetProvider::class.java
            else -> FlowTapWidgetProvider::class.java
        }
        return runCatching {
            mgr.requestPinAppWidget(ComponentName(context, cls), null, null)
        }.getOrDefault(false)
    }

    fun refreshWidgets(context: Context) {
        val providers = listOf(
            FlowTapWidgetProvider::class.java,
            FlowTapSingleWidgetProvider::class.java,
            FlowTap6GridWidgetProvider::class.java
        )
        val mgr = AppWidgetManager.getInstance(context)
        providers.forEach { cls ->
            runCatching {
                val ids = mgr.getAppWidgetIds(ComponentName(context, cls))
                if (ids.isNotEmpty()) {
                    val intent = Intent(context, cls).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    }
                    context.sendBroadcast(intent)
                }
            }
        }
    }
}
