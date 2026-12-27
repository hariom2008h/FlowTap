package com.flowtap.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class FlowBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val appCtx = context.applicationContext
            FlowHealthTracker.recordEvent(
                appCtx,
                if (action == Intent.ACTION_BOOT_COMPLETED) "boot_completed" else "package_replaced"
            )
            // On Android 14–16 (targetSdk 35), starting an FGS from BOOT_COMPLETED without
            // battery exemption triggers ForegroundServiceStartNotAllowedException.
            // Android automatically binds enabled AccessibilityService/NotificationListener after boot/update,
            // so only sync Keep-Alive when safe/exempt (never from un-exempted BOOT_COMPLETED).
            if (action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                FlowKeepAliveService.syncFromBackgroundIfAllowed(appCtx)
            } else {
                FlowKeepAliveService.syncOnBootIfSafe(appCtx)
            }
        }
    }
}
