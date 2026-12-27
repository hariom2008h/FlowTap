package com.flowtap.app.util

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.flowtap.app.model.PermissionStatus
import com.flowtap.app.service.FlowAccessibilityService

object PermissionChecker {
    fun checkAll(context: Context): PermissionStatus {
        val inSettings = isAccessibilityEnabledInSettings(context)
        val bound = isAccessibilityBound(context)
        return PermissionStatus(
            accessibilityEnabled = inSettings && bound,
            accessibilityMalfunctioning = inSettings && !bound,
            notificationListenerEnabled = isNotificationListenerEnabled(context),
            postNotificationsGranted = isPostNotificationsGranted(context),
            batteryOptimizationIgnored = isIgnoringBatteryOptimizations(context),
            dndAccessGranted = isDndAccessGranted(context)
        )
    }

    fun isAccessibilityEnabledInSettings(context: Context): Boolean = runCatching {
        val expected = ComponentName(context, FlowAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        enabled.split(':').any {
            it.equals(expected, ignoreCase = true) ||
                it.contains(FlowAccessibilityService::class.java.simpleName)
        }
    }.getOrDefault(false)

    fun isAccessibilityBound(context: Context): Boolean = runCatching {
        if (FlowAccessibilityService.isConnected) return@runCatching true
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return@runCatching false
        am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any { info ->
            val si = info.resolveInfo?.serviceInfo
            si?.packageName == context.packageName &&
                si.name.orEmpty().endsWith(FlowAccessibilityService::class.java.simpleName)
        }
    }.getOrDefault(FlowAccessibilityService.isConnected)

    fun isAccessibilityEnabled(context: Context): Boolean =
        isAccessibilityEnabledInSettings(context) && isAccessibilityBound(context)

    fun isNotificationListenerEnabled(context: Context): Boolean = runCatching {
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }.getOrDefault(false)

    fun isPostNotificationsGranted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean = runCatching {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.isIgnoringBatteryOptimizations(context.packageName)
    }.getOrDefault(false)

    fun isDndAccessGranted(context: Context): Boolean = runCatching {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.isNotificationPolicyAccessGranted
    }.getOrDefault(false)
}
