package com.flowtap.app.service

import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.flowtap.app.data.FlowRepository
import com.flowtap.app.engine.ShortcutEngine
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class FlowNotificationListener : NotificationListenerService() {
    private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val repo by lazy { FlowRepository(applicationContext) }
    private val runMutex = Mutex()
    @Volatile
    private var sharedEngine: ShortcutEngine? = null
    @Volatile
    private var lastText = ""
    @Volatile
    private var lastAt = 0L

    override fun onListenerConnected() {
        runCatching {
            super.onListenerConnected()
            FlowKeepAliveService.sync(applicationContext)
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        runCatching {
            if (sbn?.packageName == packageName) return@runCatching
            val extras = sbn?.notification?.extras ?: return@runCatching
            val title = extras.getString("android.title").orEmpty()
            val text = extras.getCharSequence("android.text")?.toString().orEmpty()
            val combined = "$title $text".trim()
            if (combined.isBlank()) return@runCatching

            val now = SystemClock.elapsedRealtime()
            if (combined == lastText && now - lastAt < 2000L) return@runCatching
            lastText = combined
            lastAt = now

            scope.launch {
                runCatching {
                    val matching = repo.loadShortcuts().filter { sc ->
                        sc.isAutomation && sc.enabled && sc.steps.any { it.type == "NOTIFICATION" }
                    }
                    if (matching.isNotEmpty()) {
                        runMutex.withLock {
                            val engine = sharedEngine ?: ShortcutEngine(applicationContext).also { sharedEngine = it }
                            matching.forEach { runCatching { engine.runFlow(it, notificationText = combined) } }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        runCatching { sharedEngine?.shutdown() }
        sharedEngine = null
        runCatching { scope.cancel() }
        super.onDestroy()
    }
}
