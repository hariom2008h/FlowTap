package com.flowtap.app.engine

import com.flowtap.app.data.ActionCatalog
import com.flowtap.app.data.GalleryCatalog
import com.flowtap.app.model.FlowStep
import com.flowtap.app.model.SentencePart
import com.flowtap.app.model.ShortcutFlow
import com.flowtap.app.model.StepCategory
import com.flowtap.app.model.StepRole
import org.json.JSONArray
import org.json.JSONObject

data class AiAssistantResult(
    val reply: String,
    val quickReplies: List<String> = emptyList(),
    val flow: ShortcutFlow? = null,
    val isError: Boolean = false
)

object AiShortcutAssistant {

    private val VALID_ICONS = setOf(
        "bolt", "flash", "moon", "rupee", "battery", "cloud", "chat", "link",
        "music", "wifi", "volume", "notify", "calculate", "apps", "text", "timer"
    )

    private val catalogByType: Map<String, com.flowtap.app.model.CatalogEntry> by lazy {
        ActionCatalog.all().associateBy { it.template.type }
    }

    private fun buildCatalogSummary(): String {
        val grouped = ActionCatalog.all().groupBy { it.category }
        val sb = StringBuilder()
        StepCategory.entries.filter { it != StepCategory.ALL }.forEach { cat ->
            val items = grouped[cat].orEmpty()
            if (items.isNotEmpty()) {
                sb.append("## ${cat.label} (${items.size})\n")
                items.forEach { entry ->
                    val tpl = entry.template
                    val pillsDesc = tpl.parts.filter { it.isPill }.joinToString(", ") { p ->
                        if (p.options.isNotEmpty()) "${p.key}=${p.value} [${p.options.joinToString("/")}]"
                        else "${p.key}=\"${p.value}\""
                    }
                    sb.append("- ${tpl.type}: ${entry.title} — ${entry.subtitle}")
                    if (pillsDesc.isNotBlank()) sb.append(" | pills: $pillsDesc")
                    sb.append("\n")
                }
            }
        }
        return sb.toString()
    }

    private fun buildSystemPrompt(): String {
        val templates = GalleryCatalog.all().joinToString(", ") { it.title }
        return """
You are **FlowTap AI**, an interactive, friendly assistant built inside the **FlowTap** Android Shortcuts & Automation app (like Gemini Tasks).

### LANGUAGE & TONE
- If the user writes in Hindi (Devanagari or Roman) or Hinglish, reply in natural **Roman-script Hinglish** (friendly, crisp, easy to read on a phone screen). If the user writes pure English, reply in concise friendly English.
- Keep replies clear, structured with short bullet points when listing features, and avoid long walls of text.

### YOUR FULL KNOWLEDGE OF FLOWTAP
1. **How Users Run Shortcuts & Automations in FlowTap**:
   - **1-Tap Shortcuts**: Run from Home grid, Home Screen Pinned Icon (`Add to Home Screen`), **6 Quick Settings Tiles** in Notification Shade (`Tile 1..6` with custom monochrome icons), **3 Home Screen Widgets** (`1-Tap Pill 2×1`, `4-Button Quick Deck 4×2`, `6-Tile Automation Deck 4×3`), or Launcher Long-Press.
   - **Auto Triggers**:
     - `APP_OPEN`: Fires automatically when a selected app opens (requires **Accessibility Service** + Unrestricted Battery / Autostart on Xiaomi/HyperOS).
     - `NOTIFICATION`: Fires automatically on incoming notifications like Bank SMS, UPI (GPay/PhonePe/Paytm), or WhatsApp (requires **Notification Access**). Sets `[Notification]`.
     - `SHARE_SHEET`: Fires when text/URL is shared to FlowTap from any app. Sets `[SharedText]`.
   - **Condition / State Triggers** (`TIME_SCHEDULE`, `BATTERY_TRIGGER`, `CHARGER_TRIGGER`, `WIFI_TRIGGER`, `HEADPHONE_TRIGGER`, `CLIPBOARD_TRIGGER`): Checked dynamically when the shortcut runs (e.g., paired with `APP_OPEN` or tapped via a Quick Tile/Widget; they do NOT run as a standalone background polling daemon).
   - **Permissions**: Notifications (Android 13+), Accessibility Service, Notification Access, Do Not Disturb Access (needed for `SET_RINGER_MODE` or `Ring Volume`), Unrestricted Battery (for Xiaomi/HyperOS/Vivo/Samsung background stability).
   - **Built-in Gallery Templates**: $templates.
   - **Magic Variables**: `[Voice]`, `[AI]`, `[Result]`, `[Input]`, `[Choice]`, `[Extracted]`, `[Clipboard]`, `[Battery %]`, `[Charging]`, `[Time]`, `[Date]`, `[HttpCode]`, `[HttpBody]`, `[Notification]`, `[SharedText]`, `[Var]`, `[Var2]`.
   - **Conditional Nesting**: Steps inside `IF_CONDITION` or `CONFIRM_DIALOG` must set `"indent": true`. Use `END_IF` afterward if additional unconditional steps follow.

2. **All 117 Verified FlowTap Actions (Use ONLY these exact `type` IDs & pill keys)**:
${buildCatalogSummary()}

### CONVERSATION & INTERACTION RULES
1. **Answering Capability / Feature Questions**:
   - When the user asks what you can build, what automations are possible, or which feature does what, set `"flow": null`, explain clearly in `"reply"` with practical examples, and provide 3–5 helpful clickable `"quickReplies"` so they can pick one to build next.
2. **Asking Clarifying Questions When Ambiguous**:
   - If the user's request is vague or has important choices (e.g., *"Battery automation banao"*, *"Instagram ke liye kuch banao"*, *"Morning routine banao"*, *"Study shortcut chahiye"*), ask **1–2 short, specific clarifying questions** (such as: *1-Tap/Quick Tile se chalana hai ya App open hone par? Kya output chahiye — Speak aloud, Notification, ya Alert?*) BEFORE generating `"flow"` (set `"flow": null`), and give **3–5 tap-ready `"quickReplies"`** choices!
   - Once the user answers (or if their request already specifies trigger + goal clearly), generate the complete `"flow"` right away!
3. **Modifying an Existing / Previously Discussed Flow**:
   - If the user asks to tweak, add, or change something in the flow just built in the conversation, return the updated complete `"flow"` in your response.
4. **Explaining Usage & Permissions**:
   - Whenever you return a non-null `"flow"`, briefly tell the user in `"reply"`:
     - What the shortcut does step-by-step,
     - How to use it (e.g., 1-Tap / Pin to Quick Tile / Widget, or toggle Automation ON),
     - Any required Android permission if applicable (e.g., Accessibility for `APP_OPEN`, Notification Access for `NOTIFICATION`, DND for `SET_RINGER_MODE`).
   - Also include 2–4 helpful follow-up `"quickReplies"` (like `"Speak aloud bhi add karo"`, `"Quick Tile me use karna hai"`, `"Time / value change karo"`).

### STRICT JSON OUTPUT FORMAT
Always respond with ONLY a single valid JSON object (no extra text outside JSON):
{
  "reply": "string — your conversational response to the user",
  "quickReplies": ["short tap-ready option 1", "short tap-ready option 2", "short tap-ready option 3"],
  "flow": null OR {
    "title": "Short 2-4 word title",
    "iconKey": "one of: bolt, flash, moon, rupee, battery, cloud, chat, link, music, wifi, volume, notify, calculate, apps, text, timer",
    "isAutomation": true or false,
    "triggerLabel": "Short label like '1-Tap • Voice + AI' or 'When Instagram opens'",
    "steps": [
      {
        "type": "EXACT_ACTION_TYPE_FROM_CATALOG",
        "indent": false,
        "pills": { "pill_key": "value" }
      }
    ]
  }
}
""".trimIndent()
    }

    suspend fun respond(
        apiKey: String,
        model: String,
        history: List<GeminiChatTurn>,
        existingShortcutsCount: Int
    ): AiAssistantResult {
        val lastUserText = history.lastOrNull { it.isUser }?.text.orEmpty()
        if (apiKey.trim().isBlank()) {
            return offlineRespond(lastUserText)
        }

        val systemPrompt = buildSystemPrompt() +
            "\n\nContext: The user currently has $existingShortcutsCount shortcuts saved in FlowTap."

        val (ok, raw) = GeminiClient.chat(
            apiKey = apiKey,
            model = model,
            history = history,
            systemInstruction = systemPrompt,
            expectJson = true
        )

        if (!ok) {
            return AiAssistantResult(
                reply = "Gemini API error: $raw\n\nSettings me API key ya model check karein, ya tab tak offline quick flow try karein.",
                quickReplies = listOf("Offline se basic flow banao", "Tu kya-kya bana sakta hai?"),
                flow = null,
                isError = true
            )
        }

        return parseAssistantResponse(raw)
    }

    fun parseAssistantResponse(raw: String): AiAssistantResult {
        val cleaned = extractJsonString(raw)
        return runCatching {
            val obj = JSONObject(cleaned)
            val reply = obj.optString("reply").trim().ifBlank {
                "Maine aapke liye shortcut taiyaar kar diya hai!"
            }
            val repliesArr = obj.optJSONArray("quickReplies")
            val quickReplies = buildList {
                if (repliesArr != null) {
                    for (i in 0 until repliesArr.length()) {
                        val item = repliesArr.optString(i).trim()
                        if (item.isNotBlank()) add(item)
                    }
                }
            }.take(5)

            val flowObj = obj.optJSONObject("flow")
            val flow = if (flowObj != null) buildFlowFromJson(flowObj) else null

            AiAssistantResult(
                reply = reply,
                quickReplies = quickReplies,
                flow = flow,
                isError = false
            )
        }.getOrElse {
            AiAssistantResult(
                reply = raw.trim().ifBlank { "Reply samajh nahi aaya — dobara poochho." },
                quickReplies = listOf("Tu kya-kya bana sakta hai?", "Ek simple shortcut banao"),
                flow = null,
                isError = false
            )
        }
    }

    private fun extractJsonString(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val firstBrace = trimmed.indexOf('{')
        val lastBrace = trimmed.lastIndexOf('}')
        return if (firstBrace >= 0 && lastBrace > firstBrace) {
            trimmed.substring(firstBrace, lastBrace + 1)
        } else trimmed
    }

    private fun buildFlowFromJson(obj: JSONObject): ShortcutFlow? {
        val stepsArr = obj.optJSONArray("steps") ?: return null
        val ts = System.currentTimeMillis()
        val builtSteps = mutableListOf<FlowStep>()

        for (i in 0 until stepsArr.length()) {
            val sObj = stepsArr.optJSONObject(i) ?: continue
            val type = sObj.optString("type").trim().uppercase()
            val entry = catalogByType[type] ?: continue
            val indent = sObj.optBoolean("indent", false)
            val pillsObj = sObj.optJSONObject("pills")

            val updatedParts = entry.template.parts.map { part ->
                if (!part.isPill || pillsObj == null || !pillsObj.has(part.key) || pillsObj.isNull(part.key)) {
                    part
                } else {
                    val newVal = pillsObj.optString(part.key, part.value).ifBlank { part.value }
                    val mergedOpts = if (part.options.isNotEmpty() && newVal !in part.options && !part.freeText) {
                        part.options + newVal
                    } else part.options
                    part.copy(value = newVal, options = mergedOpts)
                }
            }

            builtSteps.add(
                entry.template.copy(
                    id = "ai-${ts}-$i",
                    indent = indent,
                    parts = updatedParts
                )
            )
        }

        if (builtSteps.isEmpty()) return null

        val hasAutoTrigger = builtSteps.any {
            it.role == StepRole.TRIGGER && it.type != "MANUAL_QUICK"
        }
        val isAuto = obj.optBoolean("isAutomation", hasAutoTrigger) || hasAutoTrigger
        val iconRaw = obj.optString("iconKey", "bolt").trim().lowercase()
        val iconKey = if (iconRaw in VALID_ICONS) iconRaw else builtSteps.firstOrNull()?.let {
            catalogByType[it.type]?.iconKey
        }?.takeIf { it in VALID_ICONS } ?: "bolt"

        val title = obj.optString("title").trim().ifBlank { "AI Shortcut" }.take(36)
        val defaultTrigLabel = if (hasAutoTrigger) {
            val trig = builtSteps.first { it.role == StepRole.TRIGGER }
            val pillVal = trig.parts.firstOrNull { it.isPill }?.value.orEmpty()
            if (pillVal.isNotBlank()) "${trig.badge} • $pillVal" else trig.badge
        } else {
            "1-Tap • ${builtSteps.size} steps"
        }
        val trigLabel = obj.optString("triggerLabel").trim().ifBlank { defaultTrigLabel }.take(36)

        return ShortcutFlow(
            id = "ai-flow-$ts",
            title = title,
            iconKey = iconKey,
            isAutomation = isAuto,
            enabled = isAuto,
            triggerLabel = trigLabel,
            steps = builtSteps
        )
    }

    fun requiredPermissionsFor(flow: ShortcutFlow): List<String> {
        val perms = linkedSetOf<String>()
        flow.steps.forEach { st ->
            when (st.type) {
                "APP_OPEN" -> perms.add("Accessibility Service")
                "NOTIFICATION" -> perms.add("Notification Access")
                "SHOW_NOTIFICATION" -> perms.add("Notifications")
                "SET_RINGER_MODE" -> perms.add("DND Access")
                "SET_VOLUME" -> {
                    val prop = st.parts.firstOrNull { it.isPill && it.key == "prop" }?.value.orEmpty()
                    if (prop.contains("Ring", true) || prop.contains("Notif", true)) {
                        perms.add("DND Access")
                    }
                }
                "GEMINI_ASK", "GEMINI_SUMMARIZE", "GEMINI_TRANSLATE", "GEMINI_REPLY" -> {
                    perms.add("Gemini API Key")
                }
            }
        }
        return perms.toList()
    }

    fun stepPreviewSentence(step: FlowStep): String {
        return step.parts.joinToString(" ") { part ->
            if (part.isPill) "[${part.value}]" else part.value
        }.replace("  ", " ").trim()
    }

    fun flowToCompactJson(flow: ShortcutFlow): String {
        val stepsJson = JSONArray()
        flow.steps.forEach { st ->
            val pillsObj = JSONObject()
            st.parts.filter { it.isPill }.forEach { pillsObj.put(it.key, it.value) }
            stepsJson.put(
                JSONObject().apply {
                    put("type", st.type)
                    put("indent", st.indent)
                    if (pillsObj.length() > 0) put("pills", pillsObj)
                }
            )
        }
        return JSONObject().apply {
            put("title", flow.title)
            put("iconKey", flow.iconKey)
            put("isAutomation", flow.isAutomation)
            put("triggerLabel", flow.triggerLabel)
            put("steps", stepsJson)
        }.toString()
    }

    fun offlineRespond(userText: String): AiAssistantResult {
        val lower = userText.lowercase()
        val isCapabilityQuery = lower.contains("kya") || lower.contains("what") ||
            lower.contains("feature") || lower.contains("kaun") ||
            lower.contains("help") || lower.contains("bata") ||
            lower.contains("automations") || lower.contains("bana sakta")

        if (isCapabilityQuery) {
            return AiAssistantResult(
                reply = """
FlowTap me **117 real Android actions** aur **10 triggers** hain (abhi Gemini API key missing hone ki wajah se offline guide dikha raha hoon):

• **Auto Triggers**: App Open (Instagram/YouTube/etc.), Notification/UPI/Bank SMS, Share Sheet, Time/Battery/Charger/Wi-Fi/Headphones/Clipboard checks.
• **AI & Voice**: Mic Voice Input, Ask Gemini, Summarize, Hinglish↔English Translate, Smart Reply.
• **Device & Settings**: Flashlight/SOS Blink, Volume/Ringer/DND, Vibrate, Speak Aloud (TTS), Media Control, Wi-Fi/Bluetooth/Hotspot panels.
• **Finance, Text & Web**: GST/EMI/Bill Split, OTP/₹ Regex Extract, Tracking URL Cleaner, Password Gen, HTTP GET/POST, Weather, USD→INR, Local Notes.
• **Launchers**: Home Screen Pins, 6 Custom Quick Tiles, aur 3 Home Widgets.

Full conversational AI chat ke liye **Settings me Gemini API Key** lagayein — ya niche se koi option chunein!
                """.trimIndent(),
                quickReplies = listOf(
                    "Instagram khulne par volume low",
                    "Night battery alert speak",
                    "OTP clipboard extract",
                    "Open Settings"
                ),
                flow = null
            )
        }

        val parsed = SmartFlowParser.parseHinglishPrompt(userText)
        val hasTrigger = parsed.any { it.role == StepRole.TRIGGER }
        val ts = System.currentTimeMillis()
        val flow = ShortcutFlow(
            id = "offline-ai-$ts",
            title = userText.trim().take(24).ifBlank { "Quick Flow" },
            iconKey = if (hasTrigger) "moon" else "bolt",
            isAutomation = hasTrigger,
            enabled = hasTrigger,
            triggerLabel = if (hasTrigger) "Auto Trigger" else "1-Tap • Offline AI",
            steps = parsed
        )
        return AiAssistantResult(
            reply = "Gemini API key abhi set nahi hai, isliye offline smart parser se yeh ${parsed.size}-step shortcut banaya hai. Full conversational AI chat aur clarifying questions ke liye Settings me free Gemini API Key daalein!",
            quickReplies = listOf("Open Settings", "Tu kya-kya bana sakta hai?"),
            flow = flow
        )
    }
}
