package com.flowtap.app.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.flowtap.app.util.VoiceHelper
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.flowtap.app.model.PromptRequest
import com.flowtap.app.model.PromptType
import kotlinx.coroutines.launch

@Composable
fun FlowTapApp(viewModel: FlowViewModel, incomingSharedText: String = "") {
    val state by viewModel.uiState.collectAsState()
    val dark = isAppDark(state.themeMode)
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(incomingSharedText) {
        if (incomingSharedText.isNotBlank()) {
            val shareFlow = state.shortcuts.firstOrNull { it.triggerLabel.contains("Share", true) }
            if (shareFlow != null) {
                viewModel.runShortcut(shareFlow, sharedText = incomingSharedText, showConsole = true)
            }
        }
    }

    val editingFlow = state.shortcuts.firstOrNull { it.id == state.editingShortcutId }

    when {
        state.showSettings -> SettingsScreen(
            permissions = state.permissions,
            themeMode = state.themeMode,
            dark = dark,
            geminiApiKey = state.geminiApiKey,
            geminiModel = state.geminiModel,
            keepAliveEnabled = state.keepAliveEnabled,
            onToggleKeepAlive = viewModel::setKeepAliveEnabled,
            onSaveGeminiConfig = viewModel::saveGeminiConfig,
            onRefreshPermissions = viewModel::refreshPermissions,
            onSelectTheme = viewModel::setThemeMode,
            onImportJson = { raw ->
                val ok = viewModel.importShortcutJson(raw)
                if (ok) scope.launch { snackbarHostState.showSnackbar("Shortcut imported!") }
                ok
            },
            onBack = { viewModel.setShowSettings(false) }
        )

        editingFlow != null -> EditorScreen(
            flow = editingFlow,
            dark = dark,
            runningStepIndex = state.runningStepIndex,
            onBack = { viewModel.closeEditor() },
            onSave = { updated ->
                viewModel.updateShortcut(updated)
                scope.launch { snackbarHostState.showSnackbar("Saved on device") }
            },
            onTest = { updated ->
                viewModel.updateShortcut(updated)
                viewModel.runShortcut(updated, showConsole = true)
            },
            onOpenAiChat = { draft -> viewModel.openAiChatWithFlow(draft) },
            snackbarHostState = snackbarHostState
        )

        else -> Scaffold(
            containerColor = MaterialTheme.colorScheme.surface,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (state.activeTab == 0) {
                    ExtendedFloatingActionButton(
                        onClick = { viewModel.createNewShortcut() },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text("Create") }
                    )
                }
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 0.dp
                ) {
                    val items = listOf(
                        Triple("Shortcuts", Icons.Rounded.GridView, 0),
                        Triple("AI Chat", Icons.Rounded.AutoAwesome, 1),
                        Triple("Gallery", Icons.Rounded.Explore, 2),
                        Triple("Activity", Icons.Rounded.History, 3)
                    )
                    items.forEach { (label, icon, idx) ->
                        NavigationBarItem(
                            selected = state.activeTab == idx,
                            onClick = { viewModel.selectTab(idx) },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (state.activeTab) {
                    0 -> HomeScreen(
                        state = state,
                        dark = dark,
                        onSearch = viewModel::updateHomeSearch,
                        onFilter = viewModel::updateHomeFilter,
                        onToggleAuto = { sc ->
                            viewModel.toggleAutomation(sc.id)
                            scope.launch {
                                snackbarHostState.showSnackbar("${sc.title} turned ${if (!sc.enabled) "on" else "off"}")
                            }
                        },
                        onQuickRun = { sc ->
                            viewModel.runShortcut(sc, showConsole = false) { res ->
                                scope.launch { snackbarHostState.showSnackbar("${sc.title}: ${res.summary}") }
                            }
                        },
                        onOpenEditor = viewModel::openEditor,
                        onDuplicate = { sc ->
                            viewModel.duplicateShortcut(sc)
                            scope.launch { snackbarHostState.showSnackbar("Duplicated ${sc.title}") }
                        },
                        onCopyJson = { sc ->
                            viewModel.copyShortcutJson(sc)
                            scope.launch { snackbarHostState.showSnackbar("Copied JSON to clipboard") }
                        },
                        onDelete = { sc ->
                            viewModel.deleteShortcut(sc.id)
                            scope.launch { snackbarHostState.showSnackbar("Deleted ${sc.title}") }
                        },
                        onPinHome = { sc ->
                            val ok = viewModel.pinToHomeScreen(sc)
                            scope.launch { snackbarHostState.showSnackbar(if (ok) "Pinned '${sc.title}' to Home Screen" else "Launcher pinning not supported") }
                        },
                        onBindTile = { slot, sc, iconKey ->
                            viewModel.bindQuickTile(slot, sc, iconKey)
                            scope.launch { snackbarHostState.showSnackbar("Tile $slot updated with '${sc.title}' & custom icon!") }
                        },
                        onSetSingleWidget = { sc ->
                            val pinned = viewModel.setSingleWidgetShortcut(sc)
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (pinned) "Adding 1-Tap Widget for '${sc.title}'…"
                                    else "Set '${sc.title}' as 1-Tap Widget (add from Home Screen → Widgets)"
                                )
                            }
                        },
                        onPinWidget = { kind ->
                            val ok = viewModel.pinWidget(kind)
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (ok) "Adding FlowTap widget to Home Screen…"
                                    else "Long-press Home Screen → Widgets → FlowTap to add"
                                )
                            }
                        },
                        onOpenSettings = { viewModel.setShowSettings(true) }
                    )

                    1 -> AiChatScreen(
                        messages = state.aiMessages,
                        isThinking = state.aiThinking,
                        geminiApiKey = state.geminiApiKey,
                        geminiModel = state.geminiModel,
                        dark = dark,
                        onSendMessage = viewModel::sendAiMessage,
                        onResetChat = viewModel::resetAiChat,
                        onSaveFlow = { msgId, flow, openEditor ->
                            val saved = viewModel.saveAiFlow(msgId, flow, openEditor)
                            if (!openEditor) {
                                scope.launch {
                                    val res = snackbarHostState.showSnackbar("Saved '${saved.title}'", "View")
                                    if (res == SnackbarResult.ActionPerformed) viewModel.selectTab(0)
                                }
                            }
                        },
                        onTestFlow = { flow ->
                            viewModel.runShortcut(flow, showConsole = true)
                        },
                        onOpenSettings = { viewModel.setShowSettings(true) }
                    )

                    2 -> GalleryScreen(
                        state = state,
                        onSearch = viewModel::updateGallerySearch,
                        onCategory = viewModel::updateGalleryCat,
                        onTryNow = { tpl ->
                            viewModel.runShortcut(tpl.flow, showConsole = true)
                        },
                        onImport = { tpl ->
                            viewModel.importTemplate(tpl)
                            scope.launch {
                                val res = snackbarHostState.showSnackbar("Added ${tpl.title}", "View")
                                if (res == SnackbarResult.ActionPerformed) viewModel.selectTab(0)
                            }
                        }
                    )

                    3 -> ActivityScreen(
                        logs = state.logs,
                        dark = dark,
                        onClearLogs = viewModel::clearLogs,
                        onFixPermission = { viewModel.setShowSettings(true) }
                    )
                }
            }
        }
    }

    // Live Interactive Mid-Flow Prompt (Ask for Input / Choose Menu / Alert / Confirm)
    state.activePrompt?.let { req ->
        LivePromptDialog(
            request = req,
            onResult = viewModel::submitPromptResponse
        )
    }

    // Live Execution Result Console Sheet
    state.lastExecution?.let { exec ->
        ExecutionConsoleSheet(
            title = state.lastExecutionTitle,
            result = exec,
            dark = dark,
            onDismiss = viewModel::dismissExecutionConsole
        )
    }
}

@Composable
fun LivePromptDialog(
    request: PromptRequest,
    onResult: (String?) -> Unit
) {
    when (request.type) {
        PromptType.INPUT -> {
            var inputText by remember(request) { mutableStateOf(request.defaultValue) }
            AlertDialog(
                onDismissRequest = { onResult(request.defaultValue) },
                title = { Text(request.title) },
                text = {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(onClick = { onResult(inputText) }) { Text("Continue") }
                },
                dismissButton = {
                    TextButton(onClick = { onResult(request.defaultValue) }) { Text("Cancel") }
                }
            )
        }

        PromptType.MENU -> {
            AlertDialog(
                onDismissRequest = { onResult(null) },
                title = { Text(request.title) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        request.options.forEach { opt ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onResult(opt) }
                            ) {
                                Text(
                                    opt,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { onResult(null) }) { Text("Cancel") }
                }
            )
        }

        PromptType.ALERT -> {
            AlertDialog(
                onDismissRequest = { onResult("OK") },
                title = { Text(request.title) },
                text = { Text(request.message, style = MaterialTheme.typography.bodyLarge) },
                confirmButton = {
                    Button(onClick = { onResult("OK") }) { Text("OK") }
                }
            )
        }

        PromptType.VOICE -> {
            var manualText by remember(request) { mutableStateOf("") }
            var speechError by remember(request) { mutableStateOf(false) }
            val speechLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) { res ->
                val spoken = if (res.resultCode == Activity.RESULT_OK) VoiceHelper.extractSpokenText(res.data) else null
                if (!spoken.isNullOrBlank()) {
                    onResult(spoken)
                } else {
                    speechError = true
                }
            }
            LaunchedEffect(request) {
                runCatching { speechLauncher.launch(VoiceHelper.buildListenIntent(request.title)) }
                    .onFailure { speechError = true }
            }
            AlertDialog(
                onDismissRequest = { onResult(null) },
                title = { Text(request.title.ifBlank { "Voice Input" }) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            if (speechError) "Mic dismissed or unavailable — tap Speak Again or type below:"
                            else "Listening via mic…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = manualText,
                            onValueChange = { manualText = it },
                            placeholder = { Text("Or type your command…") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        if (manualText.isNotBlank()) onResult(manualText.trim())
                        else runCatching { speechLauncher.launch(VoiceHelper.buildListenIntent(request.title)) }
                    }) { Text(if (manualText.isNotBlank()) "Send" else "Speak Again") }
                },
                dismissButton = {
                    TextButton(onClick = { onResult(null) }) { Text("Cancel") }
                }
            )
        }

        PromptType.CONFIRM -> {
            AlertDialog(
                onDismissRequest = { onResult("NO") },
                title = { Text(request.title) },
                text = { Text(request.message, style = MaterialTheme.typography.bodyLarge) },
                confirmButton = {
                    Button(onClick = { onResult("YES") }) { Text("Yes") }
                },
                dismissButton = {
                    TextButton(onClick = { onResult("NO") }) { Text("No") }
                }
            )
        }
    }
}
