package com.flowtap.app.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.flowtap.app.engine.AiShortcutAssistant
import com.flowtap.app.engine.GeminiClient
import com.flowtap.app.model.AiChatMessage
import com.flowtap.app.model.ShortcutFlow
import com.flowtap.app.model.StepRole
import com.flowtap.app.ui.theme.GoogleM3Colors
import com.flowtap.app.util.VoiceHelper

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiChatScreen(
    messages: List<AiChatMessage>,
    isThinking: Boolean,
    geminiApiKey: String,
    geminiModel: String,
    dark: Boolean,
    onSendMessage: (String) -> Unit,
    onResetChat: () -> Unit,
    onSaveFlow: (messageId: String, flow: ShortcutFlow, openInEditor: Boolean) -> Unit,
    onTestFlow: (ShortcutFlow) -> Unit,
    onOpenSettings: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val spoken = if (res.resultCode == Activity.RESULT_OK) VoiceHelper.extractSpokenText(res.data) else null
        if (!spoken.isNullOrBlank()) {
            inputText = if (inputText.isBlank()) spoken else "${inputText.trim()} $spoken"
        }
    }

    LaunchedEffect(messages.size, isThinking) {
        if (messages.isNotEmpty()) {
            val targetIdx = if (isThinking) messages.size else messages.lastIndex
            listState.animateScrollToItem(targetIdx.coerceAtLeast(0))
        }
    }

    val hasKey = geminiApiKey.isNotBlank()
    val modelLabel = remember(geminiModel, hasKey) {
        if (!hasKey) "Offline Mode • Add API Key"
        else GeminiClient.AVAILABLE_MODELS.firstOrNull { it.first == GeminiClient.normalizeModel(geminiModel) }?.second
            ?: GeminiClient.normalizeModel(geminiModel)
    }

    fun submit(text: String) {
        val clean = text.trim()
        if (clean.isBlank() || isThinking) return
        if (clean.equals("Open Settings", ignoreCase = true)) {
            onOpenSettings()
            return
        }
        inputText = ""
        onSendMessage(clean)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))

        // Top Header Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("FlowTap AI", style = MaterialTheme.typography.titleLarge)
                    Surface(
                        shape = CircleShape,
                        color = if (hasKey) MaterialTheme.colorScheme.surfaceContainer else {
                            if (dark) GoogleM3Colors.DarkWarningContainer else GoogleM3Colors.LightWarningContainer
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onOpenSettings)
                    ) {
                        Text(
                            text = modelLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasKey) MaterialTheme.colorScheme.onSurfaceVariant else {
                                if (dark) GoogleM3Colors.DarkOnWarningContainer else GoogleM3Colors.LightOnWarningContainer
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (messages.isNotEmpty()) {
                FilledTonalIconButton(onClick = onResetChat) {
                    Icon(Icons.Rounded.AddComment, contentDescription = "New Chat")
                }
            }
            Spacer(Modifier.width(6.dp))
            FilledTonalIconButton(onClick = onOpenSettings) {
                Icon(Icons.Rounded.Tune, contentDescription = "AI & App Settings")
            }
        }

        Spacer(Modifier.height(10.dp))

        // Main Chat Content
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (messages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Namaste! Main FlowTap AI hoon",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Mujhse Gemini Tasks ki tarah chat karke koi bhi shortcut ya automation banwa sakte ho. Agar kuch clear na ho toh main khud option poochhunga — ya poochho FlowTap kya-kya kar sakta hai!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!hasKey) {
                                Spacer(Modifier.height(2.dp))
                                FilledTonalButton(
                                    onClick = onOpenSettings,
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.Key, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Free Gemini API Key in Settings")
                                }
                            }
                        }
                    }

                    Text(
                        "Poochein ya Shuru Karein",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val starterPrompts = listOf(
                        "Tu kya-kya bana sakta hai?",
                        "Kaunsa feature kis kaam ka hai?",
                        "Automations kya-kya ho sakte hain?",
                        "Instagram open hone par volume low",
                        "Voice se Gemini AI assistant",
                        "UPI payment SMS alert logger",
                        "Battery low hone par alert chahiye",
                        "Morning routine shortcut banao"
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        starterPrompts.forEach { prompt ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { submit(prompt) }
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        prompt,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        if (msg.isUser) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.widthIn(max = 300.dp)
                                ) {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp),
                                    color = if (msg.isError) {
                                        if (dark) GoogleM3Colors.DarkErrorContainer else GoogleM3Colors.LightErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Rounded.AutoAwesome,
                                                null,
                                                tint = if (msg.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                "FlowTap AI",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (msg.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                            )
                                        }

                                        Text(
                                            text = formatSimpleBold(msg.text),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (msg.isError) {
                                                if (dark) GoogleM3Colors.DarkOnErrorContainer else GoogleM3Colors.LightOnErrorContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )

                                        msg.flow?.let { flow ->
                                            AiFlowBlueprintCard(
                                                flow = flow,
                                                isSaved = msg.savedFlowId != null,
                                                dark = dark,
                                                onSaveAndEdit = { onSaveFlow(msg.id, flow, true) },
                                                onSaveOnly = { onSaveFlow(msg.id, flow, false) },
                                                onTest = { onTestFlow(flow) },
                                                onOpenSettings = onOpenSettings
                                            )
                                        }
                                    }
                                }

                                if (msg.quickReplies.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        msg.quickReplies.forEach { replyChip ->
                                            Surface(
                                                shape = RoundedCornerShape(16.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .clickable(enabled = !isThinking) { submit(replyChip) }
                                            ) {
                                                Text(
                                                    text = replyChip,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (isThinking) {
                        item(key = "ai_thinking") {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.wrapContentWidth()
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        "FlowTap AI soch raha hai…",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Voice + Chat Composer Pill
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (inputText.isEmpty()) {
                        Text(
                            "Task batao ya kuch poochho…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        maxLines = 4,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                IconButton(
                    onClick = {
                        runCatching {
                            speechLauncher.launch(VoiceHelper.buildListenIntent("FlowTap AI ko bolo..."))
                        }
                    },
                    enabled = !isThinking
                ) {
                    Icon(
                        Icons.Rounded.Mic,
                        contentDescription = "Voice Input",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                val canSend = inputText.isNotBlank() && !isThinking
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (canSend) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                        .clickable(enabled = canSend) { submit(inputText) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send",
                        tint = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiFlowBlueprintCard(
    flow: ShortcutFlow,
    isSaved: Boolean,
    dark: Boolean,
    onSaveAndEdit: () -> Unit,
    onSaveOnly: () -> Unit,
    onTest: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val perms = remember(flow.steps) { AiShortcutAssistant.requiredPermissionsFor(flow) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        iconForKey(flow.iconKey),
                        null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(flow.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${flow.steps.size} steps • ${flow.triggerLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (flow.isAutomation) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        if (flow.isAutomation) "Auto" else "1-Tap",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (flow.isAutomation) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                flow.steps.forEachIndexed { idx, step ->
                    val badgeBg = when (step.role) {
                        StepRole.TRIGGER -> if (dark) GoogleM3Colors.DarkPrimaryContainer else GoogleM3Colors.LightPrimaryContainer
                        StepRole.LOGIC -> if (dark) GoogleM3Colors.DarkWarningContainer else GoogleM3Colors.LightWarningContainer
                        else -> if (dark) GoogleM3Colors.DarkSuccessContainer else GoogleM3Colors.LightSuccessContainer
                    }
                    val badgeFg = when (step.role) {
                        StepRole.TRIGGER -> if (dark) GoogleM3Colors.DarkOnPrimaryContainer else GoogleM3Colors.LightOnPrimaryContainer
                        StepRole.LOGIC -> if (dark) GoogleM3Colors.DarkOnWarningContainer else GoogleM3Colors.LightOnWarningContainer
                        else -> if (dark) GoogleM3Colors.DarkOnSuccessContainer else GoogleM3Colors.LightOnSuccessContainer
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = if (step.indent) 16.dp else 0.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(shape = CircleShape, color = badgeBg) {
                            Text(
                                "${idx + 1}. ${step.badge}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = badgeFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            AiShortcutAssistant.stepPreviewSentence(step),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (perms.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    perms.forEach { perm ->
                        Surface(
                            shape = CircleShape,
                            color = if (dark) GoogleM3Colors.DarkWarningContainer else GoogleM3Colors.LightWarningContainer,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onOpenSettings)
                        ) {
                            Text(
                                "Needs: $perm",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (dark) GoogleM3Colors.DarkOnWarningContainer else GoogleM3Colors.LightOnWarningContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSaveAndEdit,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.weight(1.2f)
                ) {
                    Icon(Icons.Rounded.Edit, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isSaved) "Edit" else "Save & Edit")
                }
                FilledTonalButton(
                    onClick = onSaveOnly,
                    enabled = !isSaved,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.weight(0.9f)
                ) {
                    Icon(if (isSaved) Icons.Rounded.Check else Icons.Rounded.Save, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isSaved) "Saved" else "Save")
                }
                OutlinedButton(
                    onClick = onTest,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("Test")
                }
            }
        }
    }
}

private fun formatSimpleBold(raw: String): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    while (cursor < raw.length) {
        val start = raw.indexOf("**", cursor)
        if (start < 0) {
            append(raw.substring(cursor))
            break
        }
        if (start > cursor) append(raw.substring(cursor, start))
        val end = raw.indexOf("**", start + 2)
        if (end < 0) {
            append(raw.substring(start))
            break
        }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
            append(raw.substring(start + 2, end))
        }
        cursor = end + 2
    }
}
