package com.flowtap.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flowtap.app.data.FlowRepository
import com.flowtap.app.engine.SmartFlowParser
import com.flowtap.app.model.*
import com.flowtap.app.ui.theme.GoogleM3Colors
import kotlinx.coroutines.launch

private val RESULT_STEP_TYPES = setOf(
    "SHOW_TOAST",
    "SHOW_NOTIFICATION",
    "SHOW_ALERT",
    "SHOW_RESULT_CARD",
    "SPEAK_TEXT",
    "COPY_CLIPBOARD",
    "SHARE_TEXT"
)

private val RESULT_PICKER_TYPES = setOf(
    "SHOW_TOAST",
    "SHOW_NOTIFICATION",
    "SHOW_ALERT",
    "SHOW_RESULT_CARD",
    "SPEAK_TEXT",
    "COPY_CLIPBOARD",
    "SHARE_TEXT",
    "VIBRATE"
)

private data class FlowPartitions(
    val triggerIndices: List<Int>,
    val actionIndices: List<Int>,
    val resultIndices: List<Int>
)

private fun partitionFlowSteps(steps: List<FlowStep>): FlowPartitions {
    val triggerIdx = mutableListOf<Int>()
    val nonTriggerIdx = mutableListOf<Int>()
    steps.forEachIndexed { i, st ->
        if (st.role == StepRole.TRIGGER) triggerIdx.add(i) else nonTriggerIdx.add(i)
    }
    val trailingResults = mutableListOf<Int>()
    var cursor = nonTriggerIdx.lastIndex
    while (cursor >= 0 && steps[nonTriggerIdx[cursor]].type in RESULT_STEP_TYPES) {
        trailingResults.add(0, nonTriggerIdx[cursor])
        cursor--
    }
    val actionIdx = if (cursor >= 0) nonTriggerIdx.subList(0, cursor + 1).toList() else emptyList()
    return FlowPartitions(triggerIdx, actionIdx, trailingResults)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    flow: ShortcutFlow,
    dark: Boolean,
    runningStepIndex: Int,
    onBack: () -> Unit,
    onSave: (ShortcutFlow) -> Unit,
    onTest: (ShortcutFlow) -> Unit,
    onOpenAiChat: ((ShortcutFlow) -> Unit)? = null,
    snackbarHostState: SnackbarHostState
) {
    var draft by remember(flow.id) { mutableStateOf(flow) }
    var dirty by remember(flow.id) { mutableStateOf(false) }
    var showSmartBar by remember { mutableStateOf(false) }
    var aiPrompt by remember { mutableStateOf("") }

    // 3 Dedicated Stage Sheets (Zero confusion: Trigger vs Actions vs Result)
    var showTriggerSheet by remember { mutableStateOf(false) }
    var showActionSheet by remember { mutableStateOf(false) }
    var showResultSheet by remember { mutableStateOf(false) }

    var showDetailsSheet by remember { mutableStateOf(false) }
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var editingPill by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    val scope = rememberCoroutineScope()
    val catalog = remember { FlowRepository.stepCatalog() }
    val partitions = remember(draft.steps) { partitionFlowSteps(draft.steps) }

    fun rebuild(
        triggers: List<FlowStep>,
        actions: List<FlowStep>,
        results: List<FlowStep>,
        isAuto: Boolean = draft.isAutomation,
        trigLabel: String = draft.triggerLabel
    ) {
        draft = draft.copy(
            steps = triggers + actions + results,
            isAutomation = isAuto,
            triggerLabel = trigLabel
        )
        dirty = true
    }

    fun currentTriggers() = partitions.triggerIndices.map { draft.steps[it] }
    fun currentActions() = partitions.actionIndices.map { draft.steps[it] }
    fun currentResults() = partitions.resultIndices.map { draft.steps[it] }

    fun setTriggerEntry(entry: CatalogEntry?) {
        if (entry == null) {
            rebuild(
                triggers = emptyList(),
                actions = currentActions(),
                results = currentResults(),
                isAuto = false,
                trigLabel = "1-Tap shortcut"
            )
        } else {
            val isManual = entry.template.type == "MANUAL_QUICK"
            val newTrig = entry.template.copy(id = "trig-${System.currentTimeMillis()}")
            rebuild(
                triggers = if (isManual) emptyList() else listOf(newTrig),
                actions = currentActions(),
                results = currentResults(),
                isAuto = !isManual,
                trigLabel = if (isManual) "1-Tap shortcut" else entry.title
            )
        }
    }

    fun addActionEntry(entry: CatalogEntry) {
        val newStep = entry.template.copy(id = "act-${System.currentTimeMillis()}")
        rebuild(
            triggers = currentTriggers(),
            actions = currentActions() + newStep,
            results = currentResults()
        )
    }

    fun addResultEntry(entry: CatalogEntry) {
        val newStep = entry.template.copy(id = "res-${System.currentTimeMillis()}")
        rebuild(
            triggers = currentTriggers(),
            actions = currentActions(),
            results = currentResults() + newStep
        )
    }

    fun addQuickResultByType(type: String) {
        val entry = catalog.firstOrNull { it.template.type == type } ?: return
        addResultEntry(entry)
    }

    fun addQuickActionByType(type: String) {
        val entry = catalog.firstOrNull { it.template.type == type } ?: return
        addActionEntry(entry)
    }

    fun applySmartPrompt(promptText: String) {
        if (promptText.isBlank()) return
        val generated = SmartFlowParser.parseHinglishPrompt(promptText)
        val genTriggers = generated.filter { it.role == StepRole.TRIGGER }
        val genNonTriggers = generated.filter { it.role != StepRole.TRIGGER }
        val newTriggers = if (genTriggers.isNotEmpty()) genTriggers else currentTriggers()
        rebuild(
            triggers = newTriggers,
            actions = currentActions() + genNonTriggers,
            results = currentResults(),
            isAuto = draft.isAutomation || genTriggers.isNotEmpty()
        )
        aiPrompt = ""
        showSmartBar = false
        scope.launch { snackbarHostState.showSnackbar("Added ${generated.size} step(s) to flow") }
    }

    val trigBg = if (dark) GoogleM3Colors.DarkPrimaryContainer else GoogleM3Colors.LightPrimaryContainer
    val trigFg = if (dark) GoogleM3Colors.DarkOnPrimaryContainer else GoogleM3Colors.LightOnPrimaryContainer
    val actBg = if (dark) GoogleM3Colors.DarkSuccessContainer else GoogleM3Colors.LightSuccessContainer
    val actFg = if (dark) GoogleM3Colors.DarkOnSuccessContainer else GoogleM3Colors.LightOnSuccessContainer
    val resBg = if (dark) GoogleM3Colors.DarkWarningContainer else GoogleM3Colors.LightWarningContainer
    val resFg = if (dark) GoogleM3Colors.DarkOnWarningContainer else GoogleM3Colors.LightOnWarningContainer

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = { if (dirty) showUnsavedDialog = true else onBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showDetailsSheet = true }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(iconForKey(draft.iconKey), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(draft.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "Tap name to rename & icon",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showSmartBar = !showSmartBar }) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = "Quick prompt",
                            tint = if (showSmartBar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = { onTest(draft) },
                        enabled = draft.steps.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (runningStepIndex >= 0) "Running" else "Test")
                    }
                    TextButton(onClick = { onSave(draft); dirty = false }) {
                        Text("Save", fontWeight = FontWeight.SemiBold)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Top 3-Stage Stepper Bar (1. Trigger -> 2. Actions -> 3. Result)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StageChip(
                    number = "1",
                    label = if (partitions.triggerIndices.isEmpty()) "1-Tap" else "Auto",
                    bg = trigBg,
                    fg = trigFg,
                    modifier = Modifier.weight(1f),
                    onClick = { showTriggerSheet = true }
                )
                Icon(Icons.Rounded.ChevronRight, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                StageChip(
                    number = "2",
                    label = "Do (${partitions.actionIndices.size})",
                    bg = actBg,
                    fg = actFg,
                    modifier = Modifier.weight(1f),
                    onClick = { showActionSheet = true }
                )
                Icon(Icons.Rounded.ChevronRight, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                StageChip(
                    number = "3",
                    label = if (partitions.resultIndices.isEmpty()) "Silent" else "Result (${partitions.resultIndices.size})",
                    bg = resBg,
                    fg = resFg,
                    modifier = Modifier.weight(1f),
                    onClick = { showResultSheet = true }
                )
            }

            // Collapsible Smart Hinglish/English Prompt Bar
            AnimatedVisibility(visible = showSmartBar) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Column(Modifier.padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (aiPrompt.isEmpty()) {
                                    Text(
                                        "Type in Hinglish/English (e.g. torch on + vibrate)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = aiPrompt,
                                    onValueChange = { aiPrompt = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            IconButton(onClick = { applySmartPrompt(aiPrompt) }) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Generate", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (onOpenAiChat != null) {
                                item {
                                    AssistChip(
                                        onClick = {
                                            showSmartBar = false
                                            onOpenAiChat(draft)
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(14.dp))
                                        },
                                        label = { Text("Chat with AI", style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                            items(listOf("Torch on + vibrate", "Battery notify", "OTP copy", "Wi-Fi panel")) { sample ->
                                SuggestionChip(
                                    onClick = { applySmartPrompt(sample) },
                                    label = { Text(sample, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }

            // Main 3-Stage Vertical Step-by-Step Pipeline
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp)
            ) {
                // =========================================================
                // STAGE 1: WHEN · TRIGGER
                // =========================================================
                item(key = "stage_1_header") {
                    StageHeaderRow(
                        stepNum = "1",
                        title = "WHEN · Trigger",
                        subtitle = "Choose how this shortcut starts",
                        badgeBg = trigBg,
                        badgeFg = trigFg,
                        actionLabel = "Change",
                        onAction = { showTriggerSheet = true }
                    )
                    Spacer(Modifier.height(8.dp))
                }

                if (partitions.triggerIndices.isEmpty()) {
                    item(key = "stage_1_manual") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .clickable { showTriggerSheet = true }
                        ) {
                            Row(
                                Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(trigBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.TouchApp, null, tint = trigFg, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("Manual 1-Tap Shortcut", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Runs from Home Screen icon, Widget, Quick Tile, or FlowTap",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(Icons.Rounded.SwapHoriz, null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                } else {
                    items(partitions.triggerIndices, key = { "trig_${draft.steps[it].id}" }) { realIdx ->
                        val step = draft.steps[realIdx]
                        val isRunning = runningStepIndex == realIdx
                        StepPipelineCard(
                            badgeText = step.badge,
                            badgeBg = trigBg,
                            badgeFg = trigFg,
                            step = step,
                            isRunning = isRunning,
                            dark = dark,
                            showReorder = false,
                            onEditPill = { pIdx -> editingPill = realIdx to pIdx },
                            onDelete = { setTriggerEntry(null) }
                        )
                    }
                }

                // Visual Flow Connector: Trigger -> Actions
                item(key = "connector_1_to_2") {
                    FlowStageConnector(label = "THEN DO")
                }

                // =========================================================
                // STAGE 2: DO · STEP-BY-STEP ACTIONS
                // =========================================================
                item(key = "stage_2_header") {
                    StageHeaderRow(
                        stepNum = "2",
                        title = "DO · Step-by-Step Actions",
                        subtitle = "Runs in order from top to bottom",
                        badgeBg = actBg,
                        badgeFg = actFg,
                        actionLabel = "+ Add Action",
                        onAction = { showActionSheet = true }
                    )
                    Spacer(Modifier.height(8.dp))
                }

                if (partitions.actionIndices.isEmpty()) {
                    item(key = "stage_2_empty") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text("Add your first action", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Pick a quick action below or browse all 100+ device, app, prompt & math actions.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(12.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "VOICE_INPUT" to "Voice (Mic)",
                                        "GEMINI_ASK" to "Ask Gemini",
                                        "ASK_INPUT" to "Ask Input",
                                        "FLASHLIGHT" to "Flashlight",
                                        "SET_VOLUME" to "Set Volume",
                                        "OPEN_APP" to "Open App",
                                        "SET_RINGER_MODE" to "Silent / Vibrate",
                                        "WHATSAPP_MSG" to "WhatsApp"
                                    ).forEach { (type, label) ->
                                        AssistChip(
                                            onClick = { addQuickActionByType(type) },
                                            label = { Text(label) },
                                            leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(16.dp)) }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Button(
                                    onClick = { showActionSheet = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Browse All Actions")
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(partitions.actionIndices, key = { _, realIdx -> "act_${draft.steps[realIdx].id}" }) { localIdx, realIdx ->
                        val step = draft.steps[realIdx]
                        val isRunning = runningStepIndex == realIdx
                        val (roleBg, roleFg) = GoogleM3Colors.roleColors(step.role, dark)

                        Column {
                            if (localIdx > 0) {
                                StepChainArrow(indent = step.indent)
                            }
                            StepPipelineCard(
                                badgeText = "Step ${localIdx + 1} · ${step.badge}",
                                badgeBg = roleBg,
                                badgeFg = roleFg,
                                step = step,
                                isRunning = isRunning,
                                dark = dark,
                                showReorder = true,
                                canMoveUp = localIdx > 0,
                                canMoveDown = localIdx < partitions.actionIndices.lastIndex,
                                onEditPill = { pIdx -> editingPill = realIdx to pIdx },
                                onToggleIndent = {
                                    val list = draft.steps.toMutableList()
                                    list[realIdx] = step.copy(indent = !step.indent)
                                    draft = draft.copy(steps = list); dirty = true
                                },
                                onMoveUp = {
                                    if (localIdx > 0) {
                                        val acts = currentActions().toMutableList()
                                        val tmp = acts[localIdx - 1]
                                        acts[localIdx - 1] = acts[localIdx]
                                        acts[localIdx] = tmp
                                        rebuild(currentTriggers(), acts, currentResults())
                                    }
                                },
                                onMoveDown = {
                                    if (localIdx < partitions.actionIndices.lastIndex) {
                                        val acts = currentActions().toMutableList()
                                        val tmp = acts[localIdx + 1]
                                        acts[localIdx + 1] = acts[localIdx]
                                        acts[localIdx] = tmp
                                        rebuild(currentTriggers(), acts, currentResults())
                                    }
                                },
                                onDelete = {
                                    val acts = currentActions().toMutableList()
                                    val removed = acts.removeAt(localIdx)
                                    rebuild(currentTriggers(), acts, currentResults())
                                    scope.launch {
                                        val res = snackbarHostState.showSnackbar("Action removed", "Undo")
                                        if (res == SnackbarResult.ActionPerformed) {
                                            val restored = currentActions().toMutableList()
                                            restored.add(localIdx.coerceAtMost(restored.size), removed)
                                            rebuild(currentTriggers(), restored, currentResults())
                                        }
                                    }
                                }
                            )
                        }
                    }

                    item(key = "stage_2_add_more") {
                        Spacer(Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = { showActionSheet = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Next Action")
                        }
                    }
                }

                // Visual Flow Connector: Actions -> Result
                item(key = "connector_2_to_3") {
                    FlowStageConnector(label = "FINALLY · RESULT")
                }

                // =========================================================
                // STAGE 3: RESULT · OUTPUT & FINISH
                // =========================================================
                item(key = "stage_3_header") {
                    StageHeaderRow(
                        stepNum = "3",
                        title = "RESULT · Finish & Output",
                        subtitle = "Show, speak, copy, or share the final result",
                        badgeBg = resBg,
                        badgeFg = resFg,
                        actionLabel = if (partitions.resultIndices.isEmpty()) "+ Add Result" else "+ More",
                        onAction = { showResultSheet = true }
                    )
                    Spacer(Modifier.height(8.dp))
                }

                if (partitions.resultIndices.isEmpty()) {
                    item(key = "stage_3_silent") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(resBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.NotificationsOff, null, tint = resFg, modifier = Modifier.size(20.dp))
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("Silent Finish", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Runs quietly without a popup. Tap below to show a result:",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "SHOW_TOAST" to "Toast",
                                        "SHOW_NOTIFICATION" to "Notification",
                                        "SHOW_ALERT" to "Alert Popup",
                                        "SPEAK_TEXT" to "Speak Aloud",
                                        "COPY_CLIPBOARD" to "Copy",
                                        "SHARE_TEXT" to "Share"
                                    ).forEach { (type, label) ->
                                        AssistChip(
                                            onClick = { addQuickResultByType(type) },
                                            label = { Text(label) },
                                            leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(16.dp)) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(partitions.resultIndices, key = { _, realIdx -> "res_${draft.steps[realIdx].id}" }) { localIdx, realIdx ->
                        val step = draft.steps[realIdx]
                        val isRunning = runningStepIndex == realIdx
                        Column {
                            if (localIdx > 0) Spacer(Modifier.height(8.dp))
                            StepPipelineCard(
                                badgeText = "Result · ${step.badge}",
                                badgeBg = resBg,
                                badgeFg = resFg,
                                step = step,
                                isRunning = isRunning,
                                dark = dark,
                                showReorder = false,
                                onEditPill = { pIdx -> editingPill = realIdx to pIdx },
                                onDelete = {
                                    val resList = currentResults().toMutableList()
                                    resList.removeAt(localIdx)
                                    rebuild(currentTriggers(), currentActions(), resList)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // =========================================================================
    // PARAMETER PILL EDITOR SHEET
    // =========================================================================
    editingPill?.let { (sIdx, pIdx) ->
        val part = draft.steps.getOrNull(sIdx)?.parts?.getOrNull(pIdx) ?: return@let
        var freeVal by remember(sIdx, pIdx) { mutableStateOf(part.value) }
        ModalBottomSheet(onDismissRequest = { editingPill = null }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("Edit parameter", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(14.dp))
                if (part.options.isNotEmpty() && !part.freeText) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        part.options.forEach { opt ->
                            FilterChip(
                                selected = opt == part.value,
                                onClick = {
                                    val steps = draft.steps.toMutableList()
                                    val parts = steps[sIdx].parts.toMutableList()
                                    parts[pIdx] = part.copy(value = opt)
                                    steps[sIdx] = steps[sIdx].copy(parts = parts)
                                    draft = draft.copy(steps = steps); dirty = true; editingPill = null
                                },
                                label = { Text(opt) }
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = freeVal,
                        onValueChange = { freeVal = it },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        label = { Text("Value or Magic Variable") }
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Insert previous step output", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("[Voice]", "[AI]", "[Result]", "[Input]", "[Choice]", "[Extracted]", "[Clipboard]", "[Battery %]", "[Time]", "[Date]", "[HttpBody]", "[Notification]", "[Var]")) { v ->
                            AssistChip(onClick = { freeVal = "$freeVal $v".trim() }, label = { Text(v) })
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            val steps = draft.steps.toMutableList()
                            val parts = steps[sIdx].parts.toMutableList()
                            parts[pIdx] = part.copy(value = freeVal)
                            steps[sIdx] = steps[sIdx].copy(parts = parts)
                            draft = draft.copy(steps = steps); dirty = true; editingPill = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Apply") }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // =========================================================================
    // SHEET 1: TRIGGER-ONLY PICKER (NO ACTIONS OR RESULTS MIXED IN)
    // =========================================================================
    if (showTriggerSheet) {
        val triggerEntries = remember(catalog) {
            catalog.filter { it.category == StepCategory.TRIGGERS && it.template.type != "MANUAL_QUICK" }
        }
        ModalBottomSheet(onDismissRequest = { showTriggerSheet = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text("Step 1 · Choose Trigger", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 4.dp))
                Text(
                    "Decide whether to run manually in 1 tap or automatically in the background.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.heightIn(max = 440.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    item {
                        PickerOptionCard(
                            title = "Manual 1-Tap (Recommended)",
                            subtitle = "Run via Home Screen icon, Quick Deck Widget, or Quick Tile",
                            iconKey = "bolt",
                            accentBg = trigBg,
                            accentFg = trigFg,
                            onClick = {
                                setTriggerEntry(null)
                                showTriggerSheet = false
                            }
                        )
                    }
                    items(triggerEntries) { entry ->
                        PickerOptionCard(
                            title = entry.title,
                            subtitle = entry.subtitle,
                            iconKey = entry.iconKey,
                            accentBg = trigBg,
                            accentFg = trigFg,
                            onClick = {
                                setTriggerEntry(entry)
                                showTriggerSheet = false
                            }
                        )
                    }
                }
            }
        }
    }

    // =========================================================================
    // SHEET 2: ACTION-ONLY PICKER (TRIGGERS EXCLUDED, RESULT BLOCKS SEPARATED)
    // =========================================================================
    if (showActionSheet) {
        val actionCategories = remember {
            StepCategory.entries.filter { it != StepCategory.TRIGGERS }
        }
        var cat by remember { mutableStateOf(StepCategory.ALL) }
        var blockQuery by remember { mutableStateOf("") }
        val actionCatalog = remember(catalog) {
            catalog.filter { it.category != StepCategory.TRIGGERS }
        }
        val filtered = actionCatalog.filter { entry ->
            val matchesCat = cat == StepCategory.ALL || entry.category == cat
            val matchesQuery = blockQuery.isBlank() || entry.title.contains(blockQuery, true) || entry.subtitle.contains(blockQuery, true)
            // Keep pure output blocks out of default browse unless user explicitly searches for them
            val hideResultInDefaultBrowse = blockQuery.isBlank() && entry.template.type in RESULT_STEP_TYPES
            matchesCat && matchesQuery && !hideResultInDefaultBrowse
        }

        ModalBottomSheet(onDismissRequest = { showActionSheet = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text("Step 2 · Add Action", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 4.dp))
                Text(
                    "Actions run one-by-one. Add Toast, Alert, or Notification in Step 3: Result.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
                Spacer(Modifier.height(8.dp))
                GoogleSearchPill(query = blockQuery, onQueryChange = { blockQuery = it }, placeholder = "Search actions: flashlight, GST, weather, WhatsApp…")
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(actionCategories) { c ->
                        FilterChip(
                            selected = cat == c,
                            onClick = { cat = c },
                            label = { Text(if (c == StepCategory.ALL) "All Actions" else c.label) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    items(filtered) { entry ->
                        PickerOptionCard(
                            title = entry.title,
                            subtitle = entry.subtitle,
                            iconKey = entry.iconKey,
                            accentBg = actBg,
                            accentFg = actFg,
                            onClick = {
                                addActionEntry(entry)
                                showActionSheet = false
                            }
                        )
                    }
                }
            }
        }
    }

    // =========================================================================
    // SHEET 3: RESULT-ONLY PICKER (ONLY OUTPUT / DELIVERY BLOCKS)
    // =========================================================================
    if (showResultSheet) {
        val resultEntries = remember(catalog) {
            catalog.filter { it.template.type in RESULT_PICKER_TYPES }
        }
        ModalBottomSheet(onDismissRequest = { showResultSheet = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text("Step 3 · Choose Result", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 4.dp))
                Text(
                    "Pick how to display, speak, copy, or share the output of your steps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.heightIn(max = 440.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    if (partitions.resultIndices.isNotEmpty()) {
                        item {
                            PickerOptionCard(
                                title = "Silent Finish (Clear Results)",
                                subtitle = "Remove output blocks and finish quietly in background",
                                iconKey = "notify",
                                accentBg = MaterialTheme.colorScheme.surfaceContainerHigh,
                                accentFg = MaterialTheme.colorScheme.onSurfaceVariant,
                                onClick = {
                                    rebuild(currentTriggers(), currentActions(), emptyList())
                                    showResultSheet = false
                                }
                            )
                        }
                    }
                    items(resultEntries) { entry ->
                        PickerOptionCard(
                            title = entry.title,
                            subtitle = entry.subtitle,
                            iconKey = entry.iconKey,
                            accentBg = resBg,
                            accentFg = resFg,
                            onClick = {
                                addResultEntry(entry)
                                showResultSheet = false
                            }
                        )
                    }
                }
            }
        }
    }

    // =========================================================================
    // SHORTCUT DETAILS SHEET (RENAME, ICON, LABEL)
    // =========================================================================
    if (showDetailsSheet) {
        var titleInput by remember { mutableStateOf(draft.title) }
        var iconInput by remember { mutableStateOf(draft.iconKey) }
        var isAutoInput by remember { mutableStateOf(draft.isAutomation) }
        var labelInput by remember { mutableStateOf(draft.triggerLabel) }

        ModalBottomSheet(onDismissRequest = { showDetailsSheet = false }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("Shortcut details", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = labelInput,
                    onValueChange = { labelInput = it },
                    label = { Text("Subtitle / Trigger note") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Background Automation", style = MaterialTheme.typography.titleMedium)
                        Text("Shows ON/OFF toggle instead of Play button", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = isAutoInput, onCheckedChange = { isAutoInput = it })
                }
                Spacer(Modifier.height(12.dp))
                Text("Icon", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(availableIcons) { (key, label) ->
                        FilterChip(
                            selected = iconInput == key,
                            onClick = { iconInput = key },
                            leadingIcon = { Icon(iconForKey(key), null, Modifier.size(18.dp)) },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        draft = draft.copy(
                            title = titleInput.ifBlank { draft.title },
                            iconKey = iconInput,
                            isAutomation = isAutoInput,
                            triggerLabel = labelInput.ifBlank { if (isAutoInput) "Auto trigger" else "1-Tap shortcut" }
                        )
                        dirty = true
                        showDetailsSheet = false
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Update details") }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showUnsavedDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedDialog = false },
            title = { Text("Unsaved changes") },
            text = { Text("Save your edits to '${draft.title}' before leaving?") },
            confirmButton = { Button(onClick = { onSave(draft); showUnsavedDialog = false; onBack() }) { Text("Save & leave") } },
            dismissButton = { TextButton(onClick = { showUnsavedDialog = false; onBack() }) { Text("Discard") } }
        )
    }
}

@Composable
private fun StageChip(
    number: String,
    label: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                "$number.",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = fg
            )
            Spacer(Modifier.width(4.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StageHeaderRow(
    stepNum: String,
    title: String,
    subtitle: String,
    badgeBg: Color,
    badgeFg: Color,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Text(stepNum, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = badgeFg)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
            Text(actionLabel, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun FlowStageConnector(label: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.width(2.dp).height(10.dp).background(MaterialTheme.colorScheme.outlineVariant))
            Icon(Icons.Rounded.ArrowDownward, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun StepChainArrow(indent: Boolean) {
    Row(
        modifier = Modifier.padding(start = if (indent) 36.dp else 18.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.ArrowDownward, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.width(6.dp))
        Text(
            "passes [Result]",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepPipelineCard(
    badgeText: String,
    badgeBg: Color,
    badgeFg: Color,
    step: FlowStep,
    isRunning: Boolean,
    dark: Boolean,
    showReorder: Boolean,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onEditPill: (Int) -> Unit,
    onToggleIndent: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (step.indent) 18.dp else 0.dp),
        shape = RoundedCornerShape(22.dp),
        color = if (isRunning) {
            if (dark) GoogleM3Colors.DarkSuccessContainer else GoogleM3Colors.LightSuccessContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        }
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = badgeBg) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (step.indent) {
                        Spacer(Modifier.width(6.dp))
                        Text("Inside If", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showReorder && onToggleIndent != null) {
                        IconButton(onClick = onToggleIndent, modifier = Modifier.size(28.dp)) {
                            Icon(
                                if (step.indent) Icons.Rounded.FormatIndentDecrease else Icons.Rounded.FormatIndentIncrease,
                                contentDescription = "Nest",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (showReorder && onMoveUp != null) {
                        IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.KeyboardArrowUp, null, Modifier.size(18.dp))
                        }
                    }
                    if (showReorder && onMoveDown != null) {
                        IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.size(18.dp))
                        }
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                step.parts.forEachIndexed { pIdx, part ->
                    if (!part.isPill) {
                        Text(
                            part.value,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onEditPill(pIdx) }
                        ) {
                            Text(
                                part.value.ifBlank { "Tap to set" },
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerOptionCard(
    title: String,
    subtitle: String,
    iconKey: String,
    accentBg: Color,
    accentFg: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(iconForKey(iconKey), null, tint = accentFg, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}
