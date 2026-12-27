package com.flowtap.app.service

import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.app.Application
import android.app.ApplicationExitInfo
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageStatsManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.flowtap.app.R
import com.flowtap.app.ui.FlowDiagnosticsActivity
import com.flowtap.app.util.PermissionChecker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

data class ProcessExitSummary(
    val timestampMs: Long,
    val reasonCode: Int,
    val reasonLabel: String,
    val description: String,
    val importanceLabel: String,
    val likelyCause: String
)

data class HealthSnapshot(
    val accessibilityInSettings: Boolean,
    val accessibilityConnected: Boolean,
    val accessibilityMalfunctioning: Boolean,
    val notificationListenerEnabled: Boolean,
    val keepAliveRunning: Boolean,
    val batteryUnrestricted: Boolean,
    val backgroundRestricted: Boolean,
    val notificationsEnabled: Boolean,
    val standbyBucketLabel: String,
    val isXiaomiDevice: Boolean,
    val lastCrash: String,
    val lastError: String,
    val recentEvents: List<String>,
    val exitHistory: List<ProcessExitSummary>
)

object FlowHealthTracker {

    private const val PREFS_NAME = "flowtap_health_prefs"
    private const val KEY_LAST_CRASH = "last_crash"
    private const val KEY_LAST_ERROR = "last_error"
    private const val KEY_EVENTS = "recent_events"
    private const val MAX_EVENTS = 25

    private val crashHandlerInstalled = AtomicBoolean(false)
    private val lifecycleRegistered = AtomicBoolean(false)
    private val startedActivities = AtomicInteger(0)
    private val promptedMalfunctionThisSession = AtomicBoolean(false)

    val repoIoLock = Any()

    private fun timeStr(ms: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(ms))

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun installCrashHandler(context: Context) {
        val appCtx = context.applicationContext
        if (!crashHandlerInstalled.compareAndSet(false, true)) return
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val trace = throwable.stackTrace.take(8).joinToString("\n") { "  at $it" }
                val summary = buildString {
                    append("[${timeStr()}] Thread=${thread.name}\n")
                    append("${throwable.javaClass.name}: ${throwable.message.orEmpty()}\n")
                    throwable.cause?.let { c ->
                        append("Caused by ${c.javaClass.name}: ${c.message.orEmpty()}\n")
                    }
                    append(trace)
                }
                prefs(appCtx).edit()
                    .putString(KEY_LAST_CRASH, summary)
                    .commit()
                appendEvent(appCtx, "CRASH: ${throwable.javaClass.simpleName}: ${throwable.message.orEmpty().take(80)}")
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun registerActivityTracker(context: Context) {
        val app = context.applicationContext as? Application ?: return
        if (!lifecycleRegistered.compareAndSet(false, true)) return
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}

            override fun onActivityStarted(activity: Activity) {
                val count = startedActivities.incrementAndGet()
                if (count > 0) {
                    runCatching { FlowKeepAliveService.sync(activity.applicationContext) }
                }
            }

            override fun onActivityResumed(activity: Activity) {
                runCatching { FlowKeepAliveService.sync(activity.applicationContext) }
                maybePromptMalfunctionFix(activity)
            }

            override fun onActivityPaused(activity: Activity) {}

            override fun onActivityStopped(activity: Activity) {
                if (startedActivities.decrementAndGet() < 0) {
                    startedActivities.set(0)
                }
            }

            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

            override fun onActivityDestroyed(activity: Activity) {}
        })
    }

    fun isAppInForeground(): Boolean = startedActivities.get() > 0

    fun isBatteryOptimizationIgnored(context: Context): Boolean = runCatching {
        val pm = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isIgnoringBatteryOptimizations(context.applicationContext.packageName) == true
    }.getOrDefault(false)

    /**
     * Android 12–16 (targetSdk 35) strictly restricts background startForegroundService().
     * Never start an FGS unless in a genuine foreground state or exempt; otherwise Android can throw
     * ForegroundServiceStartNotAllowedException or ForegroundServiceDidNotStartInTimeException
     * and kill the AccessibilityService process ("This service is malfunctioning.").
     */
    fun canStartForegroundService(context: Context): Boolean {
        if (FlowKeepAliveService.isRunning) return true
        if (isAppInForeground()) return true
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return isBatteryOptimizationIgnored(context)
    }

    fun startKeepAliveForeground(
        service: Service,
        channelId: String,
        notifId: Int
    ): Boolean {
        return runCatching {
            val appCtx = service.applicationContext
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
                val ch = NotificationChannel(
                    channelId,
                    "FlowTap Background Guard",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Keeps FlowTap App Triggers active reliably on MIUI/HyperOS and Android 15"
                    setShowBadge(false)
                    enableVibration(false)
                    setSound(null, null)
                }
                nm.createNotificationChannel(ch)
            }

            val diagIntent = Intent(appCtx, FlowDiagnosticsActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pending = PendingIntent.getActivity(
                appCtx,
                4102,
                diagIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val batteryOk = isBatteryOptimizationIgnored(appCtx)
            val contentText = when {
                !batteryOk && isXiaomiDevice() ->
                    "Tap for HyperOS Anti-Kill setup (set Battery: No restrictions)"
                !batteryOk ->
                    "Active · Tap to exempt Battery Optimization for max stability"
                else ->
                    "App Triggers & Automations ready · Tap for Health & Status"
            }

            val notif = NotificationCompat.Builder(appCtx, channelId)
                .setSmallIcon(R.drawable.ic_tile_bolt)
                .setContentTitle("FlowTap Background Guard")
                .setContentText(contentText)
                .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
                .setOngoing(true)
                .setSilent(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .setContentIntent(pending)
                .build()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                service.startForeground(notifId, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                service.startForeground(notifId, notif)
            }
            true
        }.getOrElse { err ->
            recordError(service.applicationContext, "keepalive_start_fg", err)
            runCatching { service.stopSelf() }
            false
        }
    }

    fun recordEvent(context: Context, event: String) {
        runCatching { appendEvent(context.applicationContext, event) }
    }

    fun recordError(context: Context, tag: String, err: Throwable) {
        runCatching {
            val msg = "[${timeStr()}] $tag: ${err.javaClass.simpleName}: ${err.message.orEmpty()}"
            prefs(context).edit().putString(KEY_LAST_ERROR, msg).apply()
            appendEvent(context.applicationContext, "ERR($tag): ${err.javaClass.simpleName}")
        }
    }

    fun clearLogs(context: Context) {
        runCatching {
            prefs(context).edit()
                .remove(KEY_LAST_CRASH)
                .remove(KEY_LAST_ERROR)
                .remove(KEY_EVENTS)
                .apply()
        }
    }

    private fun appendEvent(context: Context, event: String) {
        synchronized(this) {
            val sp = prefs(context)
            val old = sp.getString(KEY_EVENTS, "") ?: ""
            val list = old.split("\n").filter { it.isNotBlank() }.toMutableList()
            list.add(0, "[${timeStr()}] $event")
            val trimmed = list.take(MAX_EVENTS).joinToString("\n")
            sp.edit().putString(KEY_EVENTS, trimmed).apply()
        }
    }

    fun isXiaomiDevice(): Boolean {
        val m = Build.MANUFACTURER.lowercase(Locale.ROOT)
        val b = Build.BRAND.lowercase(Locale.ROOT)
        return m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") ||
            b.contains("xiaomi") || b.contains("redmi") || b.contains("poco")
    }

    fun getExitHistory(context: Context): List<ProcessExitSummary> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
        return runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return emptyList()
            val reasons = am.getHistoricalProcessExitReasons(context.packageName, 0, 8)
            reasons.map { info ->
                ProcessExitSummary(
                    timestampMs = info.timestamp,
                    reasonCode = info.reason,
                    reasonLabel = mapExitReason(info.reason),
                    description = info.description.orEmpty().ifBlank { "No kernel/system description" },
                    importanceLabel = mapImportance(info.importance),
                    likelyCause = explainExitCause(info.reason, info.description.orEmpty())
                )
            }
        }.getOrDefault(emptyList())
    }

    fun snapshot(context: Context): HealthSnapshot {
        val appCtx = context.applicationContext
        val a11yInSettings = PermissionChecker.isAccessibilityEnabledInSettings(appCtx)
        val a11yConnected = FlowAccessibilityService.isConnected
        val malfunctioning = a11yInSettings && !a11yConnected
        val am = appCtx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val bgRestricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { am?.isBackgroundRestricted == true }.getOrDefault(false)
        } else false

        val bucket = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val usm = appCtx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                when (usm?.appStandbyBucket) {
                    UsageStatsManager.STANDBY_BUCKET_ACTIVE -> "ACTIVE (Best)"
                    UsageStatsManager.STANDBY_BUCKET_WORKING_SET -> "WORKING_SET (Good)"
                    UsageStatsManager.STANDBY_BUCKET_FREQUENT -> "FREQUENT"
                    UsageStatsManager.STANDBY_BUCKET_RARE -> "RARE (OS throttled)"
                    UsageStatsManager.STANDBY_BUCKET_RESTRICTED -> "RESTRICTED (Blocked)"
                    else -> "UNKNOWN"
                }
            }.getOrDefault("UNKNOWN")
        } else "PRE-P"

        val sp = prefs(appCtx)
        val events = (sp.getString(KEY_EVENTS, "") ?: "")
            .split("\n")
            .filter { it.isNotBlank() }

        return HealthSnapshot(
            accessibilityInSettings = a11yInSettings,
            accessibilityConnected = a11yConnected,
            accessibilityMalfunctioning = malfunctioning,
            notificationListenerEnabled = PermissionChecker.isNotificationListenerEnabled(appCtx),
            keepAliveRunning = FlowKeepAliveService.isRunning,
            batteryUnrestricted = isBatteryOptimizationIgnored(appCtx),
            backgroundRestricted = bgRestricted,
            notificationsEnabled = runCatching {
                NotificationManagerCompat.from(appCtx).areNotificationsEnabled()
            }.getOrDefault(true),
            standbyBucketLabel = bucket,
            isXiaomiDevice = isXiaomiDevice(),
            lastCrash = sp.getString(KEY_LAST_CRASH, "") ?: "",
            lastError = sp.getString(KEY_LAST_ERROR, "") ?: "",
            recentEvents = events,
            exitHistory = getExitHistory(appCtx)
        )
    }

    fun getQuickDiagnosisLine(context: Context): String {
        val snap = snapshot(context)
        if (snap.lastCrash.isNotBlank()) {
            return "App crash detected: ${snap.lastCrash.lineSequence().take(2).joinToString(" | ")}"
        }
        val latestExit = snap.exitHistory.firstOrNull()
        if (latestExit != null) {
            return "[${timeStr(latestExit.timestampMs)}] ${latestExit.reasonLabel}: ${latestExit.likelyCause}"
        }
        if (!snap.batteryUnrestricted) {
            return "Battery optimization is still restricting FlowTap in the background."
        }
        return "System killed or disconnected the background service; re-toggle Accessibility & check HyperOS settings."
    }

    fun buildTextReport(context: Context): String {
        val snap = snapshot(context)
        return buildString {
            appendLine("=== FlowTap Service Health Report ===")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})")
            appendLine("A11y In Settings: ${snap.accessibilityInSettings}")
            appendLine("A11y Live Bound: ${snap.accessibilityConnected}")
            appendLine("Malfunctioning: ${snap.accessibilityMalfunctioning}")
            appendLine("Keep-Alive Running: ${snap.keepAliveRunning}")
            appendLine("Notif Listener: ${snap.notificationListenerEnabled}")
            appendLine("Battery Unrestricted: ${snap.batteryUnrestricted}")
            appendLine("Background Restricted: ${snap.backgroundRestricted}")
            appendLine("Notifications Allowed: ${snap.notificationsEnabled}")
            appendLine("App Standby Bucket: ${snap.standbyBucketLabel}")
            appendLine()
            appendLine("--- Last Uncaught Crash ---")
            appendLine(snap.lastCrash.ifBlank { "None recorded" })
            appendLine()
            appendLine("--- Last Non-Fatal Service Error ---")
            appendLine(snap.lastError.ifBlank { "None recorded" })
            appendLine()
            appendLine("--- OS Process Exit History (ApplicationExitInfo) ---")
            if (snap.exitHistory.isEmpty()) {
                appendLine("None / Unsupported API")
            } else {
                snap.exitHistory.take(5).forEach { ex ->
                    appendLine("- ${timeStr(ex.timestampMs)} | ${ex.reasonLabel} (${ex.importanceLabel}) | desc=${ex.description}")
                    appendLine("  Likely: ${ex.likelyCause}")
                }
            }
            appendLine()
            appendLine("--- Recent Lifecycle Events ---")
            if (snap.recentEvents.isEmpty()) {
                appendLine("None")
            } else {
                snap.recentEvents.take(15).forEach { appendLine(it) }
            }
        }
    }

    fun copyReportToClipboard(context: Context) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("FlowTap Health Report", buildTextReport(context)))
            Toast.makeText(context, "Diagnostic report copied!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun maybePromptMalfunctionFix(activity: Activity) {
        if (activity.javaClass.name == FlowDiagnosticsActivity::class.java.name) return
        if (activity.isFinishing || activity.isDestroyed) return
        val a11yInSettings = PermissionChecker.isAccessibilityEnabledInSettings(activity)
        val malfunctioning = a11yInSettings && !FlowAccessibilityService.isConnected
        if (!malfunctioning) return
        if (!promptedMalfunctionThisSession.compareAndSet(false, true)) return

        val summaryLine = getQuickDiagnosisLine(activity)
        runCatching {
            AlertDialog.Builder(activity)
                .setTitle("FlowTap App Triggers Stopped")
                .setMessage(
                    "Android is showing 'This service is malfunctioning.' because the background process was stopped or disconnected.\n\n" +
                        "Reason detected:\n$summaryLine\n\n" +
                        "Open Service Health to see exact HyperOS/Battery steps and toggle Accessibility OFF -> ON once."
                )
                .setPositiveButton("Open Health & Fix") { _, _ ->
                    runCatching {
                        activity.startActivity(Intent(activity, FlowDiagnosticsActivity::class.java))
                    }
                }
                .setNegativeButton("Later", null)
                .show()
        }
    }

    fun openAccessibilitySettings(context: Context) {
        tryLaunchIntents(
            context,
            listOf(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
        )
    }

    fun openBatteryOptimizationDialog(context: Context) {
        val pkg = context.packageName
        tryLaunchIntents(
            context,
            listOf(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$pkg")
                },
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                appDetailsIntent(pkg)
            )
        )
    }

    fun openXiaomiBatterySaver(context: Context) {
        val pkg = context.packageName
        val appLabel = runCatching {
            context.applicationInfo.loadLabel(context.packageManager).toString()
        }.getOrDefault("FlowTap")
        tryLaunchIntents(
            context,
            listOf(
                Intent().apply {
                    component = ComponentName(
                        "com.miui.powerkeeper",
                        "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"
                    )
                    putExtra("package_name", pkg)
                    putExtra("package_label", appLabel)
                },
                Intent().apply {
                    component = ComponentName(
                        "com.miui.powerkeeper",
                        "com.miui.powerkeeper.ui.HiddenAppsContainerManagementActivity"
                    )
                },
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$pkg")
                },
                appDetailsIntent(pkg)
            )
        )
    }

    fun openXiaomiAutostart(context: Context) {
        val pkg = context.packageName
        tryLaunchIntents(
            context,
            listOf(
                Intent().apply {
                    component = ComponentName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.autostart.AutoStartManagementActivity"
                    )
                },
                Intent("miui.intent.action.OP_AUTO_START").apply {
                    addCategory(Intent.CATEGORY_DEFAULT)
                },
                Intent().apply {
                    component = ComponentName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.permissions.PermissionsEditorActivity"
                    )
                    putExtra("extra_pkgname", pkg)
                },
                appDetailsIntent(pkg)
            )
        )
    }

    fun openNotificationSettings(context: Context) {
        val pkg = context.packageName
        tryLaunchIntents(
            context,
            listOf(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
                },
                appDetailsIntent(pkg)
            )
        )
    }

    fun openAppDetails(context: Context) {
        tryLaunchIntents(context, listOf(appDetailsIntent(context.packageName)))
    }

    private fun appDetailsIntent(pkg: String): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", pkg, null)
        }

    private fun tryLaunchIntents(context: Context, intents: List<Intent>) {
        val pm = context.packageManager
        for (intent in intents) {
            runCatching {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (intent.resolveActivity(pm) != null) {
                    context.startActivity(intent)
                    return
                }
            }
        }
        Toast.makeText(context, "Settings page not available on this ROM", Toast.LENGTH_SHORT).show()
    }

    private fun mapExitReason(reason: Int): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return "UNKNOWN"
        return when (reason) {
            ApplicationExitInfo.REASON_CRASH -> "APP_CRASH (Java/Kotlin)"
            ApplicationExitInfo.REASON_CRASH_NATIVE -> "NATIVE_CRASH"
            ApplicationExitInfo.REASON_ANR -> "ANR (App Not Responding)"
            ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY (LMK)"
            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE"
            ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED / Task Removed"
            ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED / Force Stop"
            ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
            ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "INIT_FAILURE"
            ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "PERMISSION_CHANGE"
            ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
            ApplicationExitInfo.REASON_OTHER -> "SYSTEM_OTHER (OEM / Battery Saver kill)"
            14 -> "APP_FREEZER (Cached freezer)"
            15 -> "PACKAGE_STATE_CHANGE (App Update)"
            16 -> "PACKAGE_UPDATED"
            else -> "CODE_$reason"
        }
    }

    private fun mapImportance(importance: Int): String = when (importance) {
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND -> "Foreground"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE -> "ForegroundService"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE -> "Visible"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE -> "BackgroundService"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED -> "Cached"
        ActivityManager.RunningAppProcessInfo.IMPORTANCE_GONE -> "Gone"
        else -> "Imp=$importance"
    }

    private fun explainExitCause(reason: Int, desc: String): String {
        val d = desc.lowercase(Locale.ROOT)
        if (d.contains("lockscreenclean") || d.contains("power") || d.contains("battery")) {
            return "Xiaomi HyperOS/MIUI killed background process (${desc}). Set Battery -> No restrictions & Autostart ON."
        }
        if (d.contains("remove task")) {
            return "Swiped from Recent Apps without padlock. Lock FlowTap in Recents."
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return when (reason) {
                ApplicationExitInfo.REASON_CRASH,
                ApplicationExitInfo.REASON_CRASH_NATIVE -> "Uncaught crash killed process — check Crash section below."
                ApplicationExitInfo.REASON_ANR -> "Main thread froze >5s (ANR)."
                ApplicationExitInfo.REASON_LOW_MEMORY -> "Phone ran low on RAM and killed background services."
                ApplicationExitInfo.REASON_USER_REQUESTED -> "OS/Recents swipe stopped process (enable Autostart & Lock in Recents)."
                ApplicationExitInfo.REASON_USER_STOPPED -> "Force-stopped by user or HyperOS cleaner."
                ApplicationExitInfo.REASON_OTHER -> "Killed by OS / OEM PowerKeeper (${desc.ifBlank { "enable Battery No Restrictions & Autostart" }})."
                else -> "System exit (${desc.ifBlank { "toggle Accessibility OFF -> ON after battery setup" }})."
            }
        }
        return desc
    }
}
