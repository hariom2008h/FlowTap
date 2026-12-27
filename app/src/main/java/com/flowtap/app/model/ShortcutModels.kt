package com.flowtap.app.model

import kotlinx.serialization.Serializable

@Serializable
enum class StepRole { TRIGGER, LOGIC, ACTION, WEB }

enum class StepCategory(val label: String) {
    ALL("All"),
    TRIGGERS("Triggers"),
    AI_VOICE("AI & Voice"),
    INTERACTIVE("Prompts"),
    DEVICE("Device"),
    SETTINGS("Settings"),
    SCRIPTING("Scripting"),
    MATH("Math"),
    TEXT("Text"),
    DATETIME("Clock"),
    APPS("Apps"),
    WEB_FILES("Web & Files")
}

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class PromptType { INPUT, MENU, ALERT, CONFIRM, VOICE }

data class PromptRequest(
    val type: PromptType,
    val title: String,
    val message: String = "",
    val defaultValue: String = "",
    val options: List<String> = emptyList()
)

@Serializable
data class SentencePart(
    val isPill: Boolean = false,
    val key: String = "",
    val value: String = "",
    val options: List<String> = emptyList(),
    val freeText: Boolean = false
)

@Serializable
data class FlowStep(
    val id: String,
    val role: StepRole,
    val badge: String,
    val type: String,
    val indent: Boolean = false,
    val parts: List<SentencePart> = emptyList()
)

@Serializable
data class ShortcutFlow(
    val id: String,
    val title: String,
    val iconKey: String = "bolt",
    val isAutomation: Boolean = false,
    val enabled: Boolean = true,
    val triggerLabel: String = "1-Tap shortcut",
    val runCount: Int = 0,
    val lastRunAt: String = "",
    val steps: List<FlowStep> = emptyList()
)

data class StepTrace(
    val stepIndex: Int,
    val badge: String,
    val success: Boolean,
    val skipped: Boolean = false,
    val output: String,
    val durationMs: Long
)

data class ExecutionResult(
    val success: Boolean,
    val summary: String,
    val traces: List<StepTrace> = emptyList(),
    val variables: Map<String, String> = emptyMap()
)

@Serializable
data class ActivityLog(
    val id: String,
    val shortcutTitle: String,
    val timestamp: String,
    val success: Boolean,
    val detail: String,
    val fixablePermission: Boolean = false
)

data class GalleryTemplate(
    val id: String,
    val title: String,
    val category: String,
    val iconKey: String,
    val description: String,
    val flow: ShortcutFlow
)

data class CatalogEntry(
    val title: String,
    val subtitle: String,
    val category: StepCategory,
    val iconKey: String,
    val template: FlowStep
)

data class PermissionStatus(
    val accessibilityEnabled: Boolean = false,
    val accessibilityMalfunctioning: Boolean = false,
    val notificationListenerEnabled: Boolean = false,
    val postNotificationsGranted: Boolean = true,
    val batteryOptimizationIgnored: Boolean = false,
    val dndAccessGranted: Boolean = false
) {
    val activeCount: Int
        get() = listOf(
            accessibilityEnabled,
            notificationListenerEnabled,
            postNotificationsGranted,
            batteryOptimizationIgnored,
            dndAccessGranted
        ).count { it }
}

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val flow: ShortcutFlow? = null,
    val quickReplies: List<String> = emptyList(),
    val savedFlowId: String? = null,
    val isError: Boolean = false
)
