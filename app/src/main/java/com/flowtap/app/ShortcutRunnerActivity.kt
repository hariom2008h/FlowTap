package com.flowtap.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.lifecycle.lifecycleScope
import com.flowtap.app.data.FlowRepository
import com.flowtap.app.engine.ShortcutEngine
import com.flowtap.app.model.ActivityLog
import com.flowtap.app.model.PromptRequest
import com.flowtap.app.ui.LivePromptDialog
import com.flowtap.app.ui.theme.FlowTapTheme
import com.flowtap.app.util.SystemIntegration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Transparent headless runner that executes any FlowTap shortcut directly from:
 * - Pinned Home Screen icons
 * - Home Screen Widget buttons
 * - Notification Shade Quick Settings Tiles
 * - Launcher long-press dynamic shortcuts
 * Never opens the full FlowTap app; only floats a Material 3 dialog if the flow asks for input/alert.
 */
class ShortcutRunnerActivity : ComponentActivity() {
    private var engine: ShortcutEngine? = null
    private var promptDeferred: CompletableDeferred<String?>? = null
    private val activePromptState = mutableStateOf<PromptRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val repo = FlowRepository(applicationContext)
        val shortcutId = intent?.getStringExtra(SystemIntegration.EXTRA_SHORTCUT_ID)
        val shortcuts = repo.loadShortcuts()
        val target = shortcuts.firstOrNull { it.id == shortcutId } ?: shortcuts.firstOrNull()

        if (target == null) {
            Toast.makeText(this, "FlowTap: Shortcut not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val themeMode = repo.loadThemeMode()
        setContent {
            FlowTapTheme(themeMode = themeMode) {
                activePromptState.value?.let { req ->
                    LivePromptDialog(
                        request = req,
                        onResult = { value ->
                            val d = promptDeferred
                            promptDeferred = null
                            activePromptState.value = null
                            d?.complete(value)
                        }
                    )
                }
            }
        }

        engine = ShortcutEngine(applicationContext)
        lifecycleScope.launch {
            val result = engine!!.runFlow(
                flow = target,
                onPrompt = { req ->
                    val deferred = CompletableDeferred<String?>()
                    promptDeferred = deferred
                    activePromptState.value = req
                    deferred.await()
                }
            )
            val now = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            val log = ActivityLog(
                id = "bg-${System.currentTimeMillis()}",
                shortcutTitle = target.title,
                timestamp = now,
                success = result.success,
                detail = result.summary
            )
            repo.saveLogs(listOf(log) + repo.loadLogs())
            if (target.steps.none { it.type == "SHOW_TOAST" || it.type == "SHOW_ALERT" }) {
                Toast.makeText(applicationContext, "${target.title}: ${result.summary}", Toast.LENGTH_SHORT).show()
            }
            engine?.shutdown()
            finish()
        }
    }

    override fun onDestroy() {
        promptDeferred?.complete(null)
        engine?.shutdown()
        super.onDestroy()
    }
}
