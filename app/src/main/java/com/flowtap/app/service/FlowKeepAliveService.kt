package com.flowtap.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.flowtap.app.MainActivity
import com.flowtap.app.R
import com.flowtap.app.data.FlowRepository
import com.flowtap.app.util.PermissionChecker

/**
 * Lightweight silent foreground service that prevents Android's
 * BIND_FOREGROUND_SERVICE_WHILE_AWAKE priority drop and OEM (Xiaomi HyperOS/MIUI,
 * Vivo, Samsung) background kills from breaking FlowAccessibilityService.
 */
class FlowKeepAliveService : Service() {

    companion object {
        private const val CHANNEL_ID = "flowtap_keepalive"
        private const val NOTIF_ID = 4102

        @Volatile
        var isRunning: Boolean = false

        fun sync(context: Context) {
            runCatching {
                val appCtx = context.applicationContext
                val repo = FlowRepository(appCtx)
                val shouldRun = repo.isKeepAliveEnabled() && (
                    PermissionChecker.isAccessibilityEnabledInSettings(appCtx) ||
                        PermissionChecker.isNotificationListenerEnabled(appCtx)
                    )
                val intent = Intent(appCtx, FlowKeepAliveService::class.java)
                if (shouldRun) {
                    ContextCompat.startForegroundService(appCtx, intent)
                } else {
                    appCtx.stopService(intent)
                }
            }
        }

        fun stop(context: Context) {
            runCatching {
                val appCtx = context.applicationContext
                appCtx.stopService(Intent(appCtx, FlowKeepAliveService::class.java))
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        ensureForeground()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureForeground()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isRunning = false
        super.onDestroy()
    }

    private fun ensureForeground() {
        runCatching {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Background Automation Keep-Alive",
                    NotificationManager.IMPORTANCE_MIN
                ).apply {
                    setShowBadge(false)
                    setSound(null, null)
                    enableVibration(false)
                }
                nm.createNotificationChannel(ch)
            }

            val openIntent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            val pi = PendingIntent.getActivity(
                this,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notif = Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_tile_bolt)
                .setContentTitle("FlowTap Automations Active")
                .setContentText("App & notification triggers ready")
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pi)
                .build()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIF_ID, notif)
            }
            isRunning = true
        }
    }
}
