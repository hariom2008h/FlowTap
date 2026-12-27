package com.flowtap.app.data

import android.content.Context
import com.flowtap.app.engine.GeminiClient
import com.flowtap.app.model.*
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class FlowRepository(context: Context) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val shortcutsFile = File(context.filesDir, "flowtap_shortcuts_v3.json")
    private val logsFile = File(context.filesDir, "flowtap_logs_v3.json")
    private val prefs = context.getSharedPreferences("flowtap_prefs", Context.MODE_PRIVATE)

    fun loadThemeMode(): ThemeMode = runCatching {
        ThemeMode.valueOf(prefs.getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
    }.getOrDefault(ThemeMode.SYSTEM)

    fun saveThemeMode(mode: ThemeMode) {
        prefs.edit().putString("theme_mode", mode.name).apply()
    }

    fun loadGeminiApiKey(): String = prefs.getString("gemini_api_key", "") ?: ""

    fun saveGeminiApiKey(key: String) {
        prefs.edit().putString("gemini_api_key", key.trim()).apply()
    }

    fun loadGeminiModel(): String {
        val saved = prefs.getString("gemini_model", GeminiClient.DEFAULT_MODEL)
            ?: GeminiClient.DEFAULT_MODEL
        val normalized = GeminiClient.normalizeModel(saved)
        if (normalized != saved) {
            prefs.edit().putString("gemini_model", normalized).apply()
        }
        return normalized
    }

    fun saveGeminiModel(model: String) {
        prefs.edit().putString("gemini_model", GeminiClient.normalizeModel(model)).apply()
    }

    fun isKeepAliveEnabled(): Boolean = prefs.getBoolean("keep_alive_enabled", true)

    fun setKeepAliveEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("keep_alive_enabled", enabled).apply()
    }

    fun loadShortcuts(): List<ShortcutFlow> = synchronized(com.flowtap.app.service.FlowHealthTracker.repoIoLock) {
        if (!shortcutsFile.exists()) return defaultShortcuts()
        return runCatching {
            json.decodeFromString<List<ShortcutFlow>>(shortcutsFile.readText())
        }.getOrElse { defaultShortcuts() }
    }

    fun saveShortcuts(list: List<ShortcutFlow>) = synchronized(com.flowtap.app.service.FlowHealthTracker.repoIoLock) {
        runCatching {
            val tmp = File(shortcutsFile.parentFile, "${shortcutsFile.name}.tmp")
            tmp.writeText(json.encodeToString(list))
            if (!tmp.renameTo(shortcutsFile)) {
                shortcutsFile.writeText(tmp.readText())
                tmp.delete()
            }
        }
    }

    fun exportShortcutJson(flow: ShortcutFlow): String = json.encodeToString(flow)

    fun importShortcutJson(raw: String, idSuffix: Long = System.currentTimeMillis()): ShortcutFlow? =
        parseShortcutJson(raw, json)?.copy(id = "json-$idSuffix")

    fun loadLogs(): List<ActivityLog> {
        if (!logsFile.exists()) return defaultLogs()
        return runCatching {
            json.decodeFromString<List<ActivityLog>>(logsFile.readText())
        }.getOrElse { defaultLogs() }
    }

    fun saveLogs(logs: List<ActivityLog>) {
        runCatching { logsFile.writeText(json.encodeToString(logs.take(80))) }
    }

    companion object {
        private val defaultJson = Json { ignoreUnknownKeys = true; prettyPrint = true }

        fun parseShortcutJson(raw: String, parser: Json = defaultJson): ShortcutFlow? = runCatching {
            val cleaned = raw.trim().removePrefix("\uFEFF").let { text ->
                val fence = Regex("```(?:json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE).find(text)
                fence?.groupValues?.getOrNull(1)?.trim() ?: text
            }
            if (cleaned.isBlank()) return@runCatching null
            val element = parser.parseToJsonElement(cleaned)
            val obj = when (element) {
                is kotlinx.serialization.json.JsonArray -> element.firstOrNull()
                else -> element
            } ?: return@runCatching null
            parser.decodeFromJsonElement(ShortcutFlow.serializer(), obj)
        }.getOrNull()

        fun stepCatalog(): List<CatalogEntry> = ActionCatalog.all()
        fun galleryTemplates(): List<GalleryTemplate> = GalleryCatalog.all()

        fun defaultShortcuts(): List<ShortcutFlow> = listOf(
            ShortcutFlow(
                id = "torch-pulse",
                title = "Quick Torch",
                iconKey = "flash",
                isAutomation = false,
                enabled = false,
                triggerLabel = "1-Tap • Hardware",
                steps = listOf(
                    FlowStep("tp1", StepRole.ACTION, "Flashlight", "FLASHLIGHT", parts = listOf(
                        SentencePart(false, value = "Flashlight"),
                        SentencePart(true, "mode", "Toggle", listOf("Toggle", "Turn ON", "Turn OFF"))
                    )),
                    FlowStep("tp2", StepRole.ACTION, "Vibrate", "VIBRATE", parts = listOf(
                        SentencePart(false, value = "Vibrate"),
                        SentencePart(true, "pattern", "Short Tap", listOf("Short Tap", "Double Pulse", "Long Buzz", "SOS"))
                    ))
                )
            ),
            GalleryCatalog.all()[1].flow.copy(id = "live-weather"),
            GalleryCatalog.all()[2].flow.copy(id = "gst-calc"),
            GalleryCatalog.all()[3].flow.copy(id = "pomodoro-25"),
            ShortcutFlow(
                id = "night-study",
                title = "Night Study Guard",
                iconKey = "moon",
                isAutomation = true,
                enabled = true,
                triggerLabel = "Instagram • After 11 PM",
                steps = listOf(
                    FlowStep("ns1", StepRole.TRIGGER, "Starter", "APP_OPEN", parts = listOf(
                        SentencePart(false, value = "When"),
                        SentencePart(true, "app", "Instagram", listOf("Instagram", "YouTube", "Chrome", "WhatsApp")),
                        SentencePart(false, value = "opens")
                    )),
                    FlowStep("ns2", StepRole.LOGIC, "If", "IF_CONDITION", parts = listOf(
                        SentencePart(false, value = "If"),
                        SentencePart(true, "cond", "Time", listOf("Time", "Battery %", "Charging", "Clipboard")),
                        SentencePart(true, "op", "is after", listOf("is after", "is before", "is below", "is above")),
                        SentencePart(true, "val", "23:00", freeText = true)
                    )),
                    FlowStep("ns3", StepRole.ACTION, "Volume", "SET_VOLUME", indent = true, parts = listOf(
                        SentencePart(false, value = "Set"),
                        SentencePart(true, "prop", "Media Volume", listOf("Media Volume", "Ring Volume", "Alarm Volume")),
                        SentencePart(false, value = "to"),
                        SentencePart(true, "lvl", "10%", listOf("0%", "10%", "25%", "50%"))
                    )),
                    FlowStep("ns4", StepRole.ACTION, "Speak", "SPEAK_TEXT", indent = true, parts = listOf(
                        SentencePart(false, value = "Speak"),
                        SentencePart(true, "msg", "Night study mode is active", freeText = true),
                        SentencePart(false, value = "at"),
                        SentencePart(true, "speed", "Normal", listOf("Slow", "Normal", "Fast"))
                    ))
                )
            ),
            GalleryCatalog.all()[8].flow.copy(id = "device-health")
        )

        fun defaultLogs(): List<ActivityLog> = listOf(
            ActivityLog("l1", "FlowTap v3.0 Ultra", "Ready", true, "112 real Android actions & interactive prompts ready to test")
        )
    }
}
