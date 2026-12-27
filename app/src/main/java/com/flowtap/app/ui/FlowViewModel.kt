package com.flowtap.app.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.flowtap.app.data.FlowRepository
import com.flowtap.app.engine.GeminiClient
import com.flowtap.app.engine.ShortcutEngine
import com.flowtap.app.model.*
import com.flowtap.app.service.FlowKeepAliveService
import com.flowtap.app.util.PermissionChecker
import com.flowtap.app.util.SystemIntegration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FlowUiState(
    val shortcuts: List<ShortcutFlow> = emptyList(),
    val logs: List<ActivityLog> = emptyList(),
    val gallery: List<GalleryTemplate> = FlowRepository.galleryTemplates(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val geminiApiKey: String = "",
    val geminiModel: String = GeminiClient.DEFAULT_MODEL,
    val keepAliveEnabled: Boolean = true,
    val permissions: PermissionStatus = PermissionStatus(),
    val activeTab: Int = 0,
    val editingShortcutId: String? = null,
    val showSettings: Boolean = false,
    val runningStepIndex: Int = -1,
    val runningShortcutId: String? = null,
    val activePrompt: PromptRequest? = null,
    val lastExecution: ExecutionResult? = null,
    val lastExecutionTitle: String = "",
    val homeQuery: String = "",
    val homeFilter: String = "All",
    val galleryQuery: String = "",
    val galleryCat: String = "All"
)

class FlowViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = FlowRepository(application)
    private val engine = ShortcutEngine(application)
    private var promptDeferred: CompletableDeferred<String?>? = null

    private val _uiState = MutableStateFlow(
        FlowUiState(
            shortcuts = repo.loadShortcuts(),
            logs = repo.loadLogs(),
            themeMode = repo.loadThemeMode(),
            geminiApiKey = repo.loadGeminiApiKey(),
            geminiModel = repo.loadGeminiModel(),
            keepAliveEnabled = repo.isKeepAliveEnabled(),
            permissions = PermissionChecker.checkAll(application)
        )
    )
    val uiState: StateFlow<FlowUiState> = _uiState.asStateFlow()

    fun submitPromptResponse(value: String?) {
        val d = promptDeferred
        promptDeferred = null
        _uiState.update { it.copy(activePrompt = null) }
        d?.complete(value)
    }

    fun refreshPermissions() {
        val app = getApplication<Application>()
        FlowKeepAliveService.sync(app)
        _uiState.update { it.copy(permissions = PermissionChecker.checkAll(app)) }
    }

    fun setKeepAliveEnabled(enabled: Boolean) {
        val app = getApplication<Application>()
        repo.setKeepAliveEnabled(enabled)
        if (enabled) FlowKeepAliveService.sync(app) else FlowKeepAliveService.stop(app)
        _uiState.update { it.copy(keepAliveEnabled = enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        repo.saveThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun saveGeminiConfig(apiKey: String, model: String) {
        val cleanKey = apiKey.trim()
        val cleanModel = GeminiClient.normalizeModel(model)
        repo.saveGeminiApiKey(cleanKey)
        repo.saveGeminiModel(cleanModel)
        _uiState.update { it.copy(geminiApiKey = cleanKey, geminiModel = cleanModel) }
    }

    fun selectTab(tab: Int) {
        _uiState.update { it.copy(activeTab = tab, editingShortcutId = null, showSettings = false) }
    }

    fun openEditor(id: String) {
        _uiState.update { it.copy(editingShortcutId = id, runningStepIndex = -1, showSettings = false) }
    }

    fun closeEditor() {
        _uiState.update { it.copy(editingShortcutId = null, runningStepIndex = -1) }
    }

    fun setShowSettings(show: Boolean) {
        if (show) refreshPermissions()
        _uiState.update { it.copy(showSettings = show) }
    }

    fun dismissExecutionConsole() {
        _uiState.update { it.copy(lastExecution = null) }
    }

    fun updateHomeSearch(q: String) = _uiState.update { it.copy(homeQuery = q) }
    fun updateHomeFilter(f: String) = _uiState.update { it.copy(homeFilter = f) }
    fun updateGallerySearch(q: String) = _uiState.update { it.copy(galleryQuery = q) }
    fun updateGalleryCat(c: String) = _uiState.update { it.copy(galleryCat = c) }

    fun toggleAutomation(id: String) {
        val updated = _uiState.value.shortcuts.map {
            if (it.id == id) it.copy(enabled = !it.enabled) else it
        }
        repo.saveShortcuts(updated); syncSystem(updated)
        _uiState.update { it.copy(shortcuts = updated) }
    }

    fun createNewShortcut(): String {
        val newId = "custom-${System.currentTimeMillis()}"
        val flow = ShortcutFlow(
            id = newId,
            title = "New Shortcut",
            iconKey = "bolt",
            isAutomation = false,
            enabled = false,
            triggerLabel = "1-Tap shortcut",
            steps = emptyList()
        )
        val updated = listOf(flow) + _uiState.value.shortcuts
        repo.saveShortcuts(updated); syncSystem(updated)
        _uiState.update { it.copy(shortcuts = updated, editingShortcutId = newId) }
        return newId
    }

    fun duplicateShortcut(flow: ShortcutFlow) {
        val copy = flow.copy(id = "dup-${System.currentTimeMillis()}", title = "${flow.title} Copy", runCount = 0)
        val updated = listOf(copy) + _uiState.value.shortcuts
        repo.saveShortcuts(updated); syncSystem(updated)
        _uiState.update { it.copy(shortcuts = updated) }
    }

    fun deleteShortcut(id: String) {
        val updated = _uiState.value.shortcuts.filterNot { it.id == id }
        repo.saveShortcuts(updated); syncSystem(updated)
        _uiState.update {
            it.copy(
                shortcuts = updated,
                editingShortcutId = if (it.editingShortcutId == id) null else it.editingShortcutId
            )
        }
    }

    fun copyShortcutJson(flow: ShortcutFlow) {
        val json = repo.exportShortcutJson(flow)
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("FlowTap JSON", json))
    }

    fun importShortcutJson(raw: String): Boolean {
        val parsed = repo.importShortcutJson(raw) ?: return false
        val updated = listOf(parsed) + _uiState.value.shortcuts
        repo.saveShortcuts(updated); syncSystem(updated)
        _uiState.update { it.copy(shortcuts = updated) }
        return true
    }

    fun importTemplate(template: GalleryTemplate) {
        val copy = template.flow.copy(id = "imp-${System.currentTimeMillis()}")
        val updated = listOf(copy) + _uiState.value.shortcuts
        repo.saveShortcuts(updated); syncSystem(updated)
        _uiState.update { it.copy(shortcuts = updated) }
    }

    fun updateShortcut(flow: ShortcutFlow) {
        val updated = _uiState.value.shortcuts.map { if (it.id == flow.id) flow else it }
        repo.saveShortcuts(updated); syncSystem(updated)
        _uiState.update { it.copy(shortcuts = updated) }
    }

    init {
        SystemIntegration.syncDynamicShortcuts(application, _uiState.value.shortcuts)
        SystemIntegration.refreshWidgets(application)
        FlowKeepAliveService.sync(application)
    }

    private fun syncSystem(list: List<ShortcutFlow>) {
        SystemIntegration.syncDynamicShortcuts(getApplication(), list)
        SystemIntegration.refreshWidgets(getApplication())
    }

    fun pinToHomeScreen(flow: ShortcutFlow): Boolean =
        SystemIntegration.pinShortcutToHomeScreen(getApplication(), flow)

    fun bindQuickTile(slot: Int, flow: ShortcutFlow, iconKey: String = flow.iconKey) {
        SystemIntegration.setQuickTileShortcut(getApplication(), slot, flow.id, iconKey)
    }

    fun setSingleWidgetShortcut(flow: ShortcutFlow): Boolean {
        SystemIntegration.setSingleWidgetShortcut(getApplication(), flow.id)
        return SystemIntegration.requestPinWidget(getApplication(), "single")
    }

    fun pinWidget(kind: String): Boolean =
        SystemIntegration.requestPinWidget(getApplication(), kind)

    fun clearLogs() {
        repo.saveLogs(emptyList())
        _uiState.update { it.copy(logs = emptyList()) }
    }

    fun runShortcut(
        flow: ShortcutFlow,
        sharedText: String = "",
        showConsole: Boolean = false,
        onDone: (ExecutionResult) -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(runningShortcutId = flow.id, runningStepIndex = 0) }
            val result = engine.runFlow(
                flow = flow,
                sharedText = sharedText,
                onStepStart = { idx -> _uiState.update { it.copy(runningStepIndex = idx) } },
                onPrompt = { req ->
                    val deferred = CompletableDeferred<String?>()
                    promptDeferred = deferred
                    _uiState.update { it.copy(activePrompt = req) }
                    deferred.await()
                }
            )
            val now = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            val newLog = ActivityLog(
                id = "log-${System.currentTimeMillis()}",
                shortcutTitle = flow.title,
                timestamp = now,
                success = result.success,
                detail = result.summary,
                fixablePermission = !result.success && (result.summary.contains("DND", true) || result.summary.contains("permission", true))
            )
            val updatedLogs = listOf(newLog) + _uiState.value.logs
            val updatedShortcuts = _uiState.value.shortcuts.map {
                if (it.id == flow.id) it.copy(runCount = it.runCount + 1, lastRunAt = now) else it
            }
            repo.saveLogs(updatedLogs)
            repo.saveShortcuts(updatedShortcuts)
            _uiState.update {
                it.copy(
                    runningShortcutId = null,
                    runningStepIndex = -1,
                    activePrompt = null,
                    logs = updatedLogs,
                    shortcuts = updatedShortcuts,
                    lastExecution = if (showConsole) result else it.lastExecution,
                    lastExecutionTitle = if (showConsole) flow.title else it.lastExecutionTitle
                )
            }
            onDone(result)
        }
    }

    override fun onCleared() {
        super.onCleared()
        promptDeferred?.complete(null)
        engine.shutdown()
    }
}
