package com.flowtap.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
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
import java.util.concurrent.ConcurrentHashMap

class FlowAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var isConnected: Boolean = false

        private const val COOLDOWN_MS = 3000L
        private val IGNORED_PACKAGES = setOf(
            "com.android.systemui",
            "com.google.android.inputmethod.latin",
            "com.touchtype.swiftkey",
            "com.xiaomi.inputmethod"
        )
    }

    private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val repo by lazy { FlowRepository(applicationContext) }
    private val runMutex = Mutex()
    private val lastTriggeredAt = ConcurrentHashMap<String, Long>()
    @Volatile
    private var sharedEngine: ShortcutEngine? = null
    @Volatile
    private var lastPackage = ""

    override fun onServiceConnected() {
        runCatching {
            super.onServiceConnected()
            lastPackage = ""
            isConnected = true
            FlowKeepAliveService.sync(applicationContext)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        runCatching {
            if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return@runCatching
            val pkg = event.packageName?.toString()?.trim()?.takeIf { it.isNotBlank() } ?: return@runCatching
            if (pkg == packageName || pkg in IGNORED_PACKAGES || pkg.contains("inputmethod", true)) return@runCatching
            if (pkg == lastPackage) return@runCatching
            lastPackage = pkg

            scope.launch {
                runCatching {
                    val matching = repo.loadShortcuts().filter { sc ->
                        sc.isAutomation && sc.enabled && sc.steps.any { st ->
                            st.type == "APP_OPEN" && st.parts.any { p ->
                                if (!p.isPill) false else {
                                    val target = p.value.trim()
                                    if (target.isBlank()) false else {
                                        val mappedPkg = ShortcutEngine.APP_PACKAGES[target]
                                        (mappedPkg != null && pkg.equals(mappedPkg, ignoreCase = true)) ||
                                            pkg.contains(target, ignoreCase = true)
                                    }
                                }
                            }
                        }
                    }
                    if (matching.isNotEmpty()) {
                        val now = SystemClock.elapsedRealtime()
                        val due = matching.filter { sc ->
                            val prev = lastTriggeredAt[sc.id] ?: 0L
                            now - prev >= COOLDOWN_MS
                        }
                        if (due.isNotEmpty()) {
                            runMutex.withLock {
                                val engine = sharedEngine ?: ShortcutEngine(applicationContext).also { sharedEngine = it }
                                due.forEach { sc ->
                                    lastTriggeredAt[sc.id] = SystemClock.elapsedRealtime()
                                    runCatching { engine.runFlow(sc) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        isConnected = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        isConnected = false
        runCatching { sharedEngine?.shutdown() }
        sharedEngine = null
        runCatching { scope.cancel() }
        super.onDestroy()
    }
}
