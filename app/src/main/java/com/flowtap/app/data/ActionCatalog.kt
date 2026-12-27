package com.flowtap.app.data

import com.flowtap.app.model.*

object ActionCatalog {
    private var seq = 1
    private fun id() = "cat_${seq++}"

    private fun part(text: String) = SentencePart(false, value = text)
    private fun pick(key: String, def: String, vararg opts: String) =
        SentencePart(true, key, def, opts.toList(), freeText = false)
    private fun free(key: String, def: String) =
        SentencePart(true, key, def, emptyList(), freeText = true)

    fun all(): List<CatalogEntry> {
        seq = 1
        return listOf(
            // ================= 1. TRIGGERS & STARTERS (10) =================
            CatalogEntry("App Opened", "Run automatically when a chosen app opens", StepCategory.TRIGGERS, "apps",
                FlowStep(id(), StepRole.TRIGGER, "Starter", "APP_OPEN", parts = listOf(
                    part("When"), pick("app", "Instagram", "Instagram", "YouTube", "Chrome", "WhatsApp", "Spotify", "GPay", "PhonePe"), part("opens")
                ))),
            CatalogEntry("Notification Received", "Trigger on UPI, Bank SMS, WhatsApp, or any alert", StepCategory.TRIGGERS, "notify",
                FlowStep(id(), StepRole.TRIGGER, "Starter", "NOTIFICATION", parts = listOf(
                    part("When alert from"), pick("app", "GPay / PhonePe", "GPay / PhonePe", "Paytm", "Bank SMS", "WhatsApp", "Any App")
                ))),
            CatalogEntry("Share Sheet Input", "Run when text or link is shared to FlowTap", StepCategory.TRIGGERS, "share",
                FlowStep(id(), StepRole.TRIGGER, "Starter", "SHARE_SHEET", parts = listOf(
                    part("When"), pick("type", "Text / URL", "Text / URL", "Any Link"), part("is shared to FlowTap")
                ))),
            CatalogEntry("Time of Day Check", "Trigger / gate after or before a specific hour", StepCategory.TRIGGERS, "timer",
                FlowStep(id(), StepRole.TRIGGER, "Schedule", "TIME_SCHEDULE", parts = listOf(
                    part("When time is"), pick("op", "after", "after", "before"), pick("val", "22:00", "07:00", "09:00", "18:00", "21:00", "22:00", "23:00")
                ))),
            CatalogEntry("Battery Level Trigger", "Check battery % below or above threshold", StepCategory.TRIGGERS, "battery",
                FlowStep(id(), StepRole.TRIGGER, "Battery", "BATTERY_TRIGGER", parts = listOf(
                    part("When battery is"), pick("op", "below", "below", "above"), pick("val", "20%", "15%", "20%", "30%", "80%", "95%")
                ))),
            CatalogEntry("Charger State Trigger", "Check if charger is connected or unplugged", StepCategory.TRIGGERS, "battery",
                FlowStep(id(), StepRole.TRIGGER, "Power", "CHARGER_TRIGGER", parts = listOf(
                    part("When charger is"), pick("state", "Connected", "Connected", "Disconnected")
                ))),
            CatalogEntry("Wi-Fi State Trigger", "Check if device is on Wi-Fi or Mobile Data", StepCategory.TRIGGERS, "wifi",
                FlowStep(id(), StepRole.TRIGGER, "Network", "WIFI_TRIGGER", parts = listOf(
                    part("When network is"), pick("state", "Wi-Fi", "Wi-Fi", "Mobile Data", "Offline")
                ))),
            CatalogEntry("Headphones / Audio Trigger", "Check if wired or Bluetooth audio is connected", StepCategory.TRIGGERS, "music",
                FlowStep(id(), StepRole.TRIGGER, "Audio", "HEADPHONE_TRIGGER", parts = listOf(
                    part("When audio device is"), pick("state", "Connected", "Connected", "Disconnected")
                ))),
            CatalogEntry("Clipboard Contains", "Trigger when clipboard matches keyword", StepCategory.TRIGGERS, "copy",
                FlowStep(id(), StepRole.TRIGGER, "Clipboard", "CLIPBOARD_TRIGGER", parts = listOf(
                    part("When clipboard contains"), free("kw", "http")
                ))),
            CatalogEntry("1-Tap Quick Starter", "Manual 1-tap shortcut launcher header", StepCategory.TRIGGERS, "bolt",
                FlowStep(id(), StepRole.TRIGGER, "1-Tap", "MANUAL_QUICK", parts = listOf(
                    part("Run on 1-Tap with label"), free("lbl", "Quick Run")
                ))),

            // ================= 1B. GEMINI AI & VOICE (5) =================
            CatalogEntry("Voice Input (Mic)", "Speak in Hindi/Hinglish/English → [Voice] & [Input]", StepCategory.AI_VOICE, "speak",
                FlowStep(id(), StepRole.LOGIC, "Voice", "VOICE_INPUT", parts = listOf(
                    part("Listen via mic:"), free("prompt", "Bol kar batao...")
                ))),
            CatalogEntry("Ask Gemini AI", "Send prompt or [Voice] / [Clipboard] to Gemini → [AI]", StepCategory.AI_VOICE, "bolt",
                FlowStep(id(), StepRole.WEB, "Gemini", "GEMINI_ASK", parts = listOf(
                    part("Ask Gemini:"), free("prompt", "[Voice]")
                ))),
            CatalogEntry("Gemini Summarize", "Summarize [Clipboard] or [Notification] into short points → [AI]", StepCategory.AI_VOICE, "regex",
                FlowStep(id(), StepRole.WEB, "Summarize", "GEMINI_SUMMARIZE", parts = listOf(
                    part("Summarize"), free("text", "[Clipboard]")
                ))),
            CatalogEntry("Gemini Translate", "Translate [Voice] or [Clipboard] into chosen language → [AI]", StepCategory.AI_VOICE, "text",
                FlowStep(id(), StepRole.WEB, "Translate", "GEMINI_TRANSLATE", parts = listOf(
                    part("Translate"), free("text", "[Voice]"), part("to"), pick("lang", "English", "English", "Hinglish", "Hindi", "Spanish")
                ))),
            CatalogEntry("Gemini Smart Reply", "Draft quick reply to [Notification] or [Clipboard] → [AI]", StepCategory.AI_VOICE, "chat",
                FlowStep(id(), StepRole.WEB, "AI Reply", "GEMINI_REPLY", parts = listOf(
                    part("Draft"), pick("tone", "Polite", "Polite", "Casual", "Professional", "Short Hinglish"), part("reply to"), free("text", "[Notification]")
                ))),

            // ================= 2. INTERACTIVE PROMPTS & MENUS (6) =================
            CatalogEntry("Ask for Input", "Popup dialog asking user for text or number → [Input]", StepCategory.INTERACTIVE, "chat",
                FlowStep(id(), StepRole.LOGIC, "Prompt", "ASK_INPUT", parts = listOf(
                    part("Ask user"), free("prompt", "Enter value"), part("default"), free("def", "")
                ))),
            CatalogEntry("Choose from Menu", "Popup sheet letting user pick an option → [Choice]", StepCategory.INTERACTIVE, "logic",
                FlowStep(id(), StepRole.LOGIC, "Menu", "CHOOSE_MENU", parts = listOf(
                    part("Choose from"), free("title", "Pick an option"), part(":"), free("opts", "Work Mode, Study Mode, Chill Mode")
                ))),
            CatalogEntry("Show Alert Dialog", "Display modal alert with Title & Message", StepCategory.INTERACTIVE, "notify",
                FlowStep(id(), StepRole.ACTION, "Alert", "SHOW_ALERT", parts = listOf(
                    part("Alert"), free("title", "FlowTap Result"), part(":"), free("msg", "[Result]")
                ))),
            CatalogEntry("Confirm Yes / No", "Ask confirmation before running nested steps", StepCategory.INTERACTIVE, "logic",
                FlowStep(id(), StepRole.LOGIC, "Confirm", "CONFIRM_DIALOG", parts = listOf(
                    part("Confirm"), free("title", "Proceed?"), part(":"), free("msg", "Continue running next steps?")
                ))),
            CatalogEntry("Quick Look Preview", "Show formatted output card for [Result] / [HttpBody]", StepCategory.INTERACTIVE, "regex",
                FlowStep(id(), StepRole.ACTION, "Quick Look", "SHOW_RESULT_CARD", parts = listOf(
                    part("Quick Look"), free("title", "Preview"), part(":"), free("content", "[Result]")
                ))),
            CatalogEntry("Show Toast", "Quick floating overlay toast anywhere on screen", StepCategory.INTERACTIVE, "chat",
                FlowStep(id(), StepRole.ACTION, "Toast", "SHOW_TOAST", parts = listOf(
                    part("Show toast"), free("msg", "[Result]")
                ))),

            // ================= 3. DEVICE, HARDWARE & SENSORS (16) =================
            CatalogEntry("Flashlight (Torch)", "Turn ON, OFF, or Toggle camera LED torch", StepCategory.DEVICE, "flash",
                FlowStep(id(), StepRole.ACTION, "Flashlight", "FLASHLIGHT", parts = listOf(
                    part("Flashlight"), pick("mode", "Toggle", "Toggle", "Turn ON", "Turn OFF")
                ))),
            CatalogEntry("Flashlight Blink Signal", "Blink camera torch N times as signal/alert", StepCategory.DEVICE, "flash",
                FlowStep(id(), StepRole.ACTION, "Blink Torch", "FLASH_BLINK", parts = listOf(
                    part("Blink torch"), pick("times", "3", "2", "3", "5", "8"), part("times")
                ))),
            CatalogEntry("Vibrate / Haptics", "Play tactile pulse, double tap, long buzz, or SOS", StepCategory.DEVICE, "vibrate",
                FlowStep(id(), StepRole.ACTION, "Vibrate", "VIBRATE", parts = listOf(
                    part("Vibrate"), pick("pattern", "Double Pulse", "Short Tap", "Double Pulse", "Triple Tap", "Long Buzz", "SOS")
                ))),
            CatalogEntry("Set Volume", "Set Media, Ring, Alarm, or Notification volume %", StepCategory.DEVICE, "volume",
                FlowStep(id(), StepRole.ACTION, "Volume", "SET_VOLUME", parts = listOf(
                    part("Set"), pick("prop", "Media Volume", "Media Volume", "Ring Volume", "Alarm Volume", "Notification"),
                    part("to"), pick("lvl", "25%", "0%", "10%", "25%", "50%", "75%", "100%")
                ))),
            CatalogEntry("Adjust Volume Step", "Step volume Up, Down, or Toggle Mute", StepCategory.DEVICE, "volume",
                FlowStep(id(), StepRole.ACTION, "Vol Step", "ADJUST_VOLUME", parts = listOf(
                    part("Media volume"), pick("dir", "Up", "Up", "Down", "Mute", "Unmute")
                ))),
            CatalogEntry("Set Ringer Mode", "Switch device to Silent, Vibrate, or Normal", StepCategory.DEVICE, "volume",
                FlowStep(id(), StepRole.ACTION, "Ringer", "SET_RINGER_MODE", parts = listOf(
                    part("Set ringer to"), pick("mode", "Vibrate", "Silent", "Vibrate", "Normal")
                ))),
            CatalogEntry("Media Playback Control", "Play/Pause, Next, Previous, or Stop active music", StepCategory.DEVICE, "music",
                FlowStep(id(), StepRole.ACTION, "Media", "MEDIA_CONTROL", parts = listOf(
                    part("Media"), pick("cmd", "Play / Pause", "Play / Pause", "Next Track", "Previous Track", "Stop")
                ))),
            CatalogEntry("Speak Text (TTS)", "Read text and variables aloud with speed control", StepCategory.DEVICE, "speak",
                FlowStep(id(), StepRole.ACTION, "Speak", "SPEAK_TEXT", parts = listOf(
                    part("Speak"), free("msg", "Battery is [Battery %]"), part("at"), pick("speed", "Normal", "Slow", "Normal", "Fast")
                ))),
            CatalogEntry("Stop Speaking", "Immediately stop any active TTS voice output", StepCategory.DEVICE, "speak",
                FlowStep(id(), StepRole.ACTION, "Stop TTS", "STOP_SPEAKING", parts = listOf(
                    part("Stop Text-to-Speech output")
                ))),
            CatalogEntry("Play System Sound / Beep", "Play crisp Beep, Chime, or Alert tone", StepCategory.DEVICE, "music",
                FlowStep(id(), StepRole.ACTION, "Tone", "PLAY_BEEP", parts = listOf(
                    part("Play sound"), pick("tone", "Beep", "Beep", "Double Beep", "Chime", "Alert")
                ))),
            CatalogEntry("Get Battery Details", "Read Battery %, Charging & Status → [Result]", StepCategory.DEVICE, "battery",
                FlowStep(id(), StepRole.ACTION, "Battery Info", "GET_BATTERY_INFO", parts = listOf(
                    part("Get full battery report into [Result]")
                ))),
            CatalogEntry("Get Device Info", "Read Phone Model, Android Version & RAM → [Result]", StepCategory.DEVICE, "apps",
                FlowStep(id(), StepRole.ACTION, "Device Info", "GET_DEVICE_INFO", parts = listOf(
                    part("Get device hardware & Android info into [Result]")
                ))),
            CatalogEntry("Get Free Storage", "Read available & total GB internal storage → [Result]", StepCategory.DEVICE, "apps",
                FlowStep(id(), StepRole.ACTION, "Storage Info", "GET_STORAGE_INFO", parts = listOf(
                    part("Get free internal storage GB into [Result]")
                ))),
            CatalogEntry("Get Network Status", "Check Wi-Fi / Cellular / Offline status → [Result]", StepCategory.DEVICE, "wifi",
                FlowStep(id(), StepRole.ACTION, "Network Info", "GET_NETWORK_INFO", parts = listOf(
                    part("Get active network connection type into [Result]")
                ))),
            CatalogEntry("Post Android Notification", "Send persistent notification with variables", StepCategory.DEVICE, "notify",
                FlowStep(id(), StepRole.ACTION, "Notify", "SHOW_NOTIFICATION", parts = listOf(
                    part("Notify"), free("title", "FlowTap Alert"), part(":"), free("body", "[Result]")
                ))),
            CatalogEntry("Brightness & Display", "Open Display & Brightness controls directly", StepCategory.DEVICE, "flash",
                FlowStep(id(), StepRole.ACTION, "Display", "OPEN_DISPLAY_SETTINGS", parts = listOf(
                    part("Open Display & Brightness settings")
                ))),

            // ================= 4. SYSTEM SETTINGS & PANELS (10) =================
            CatalogEntry("Wi-Fi Floating Panel", "Open native Android floating Wi-Fi control sheet", StepCategory.SETTINGS, "wifi",
                FlowStep(id(), StepRole.ACTION, "Wi-Fi", "OPEN_WIFI_PANEL", parts = listOf(part("Open Wi-Fi floating panel")))),
            CatalogEntry("Internet / Data Panel", "Open native Internet & Mobile Data panel", StepCategory.SETTINGS, "wifi",
                FlowStep(id(), StepRole.ACTION, "Internet", "OPEN_INTERNET_PANEL", parts = listOf(part("Open Internet & Mobile Data panel")))),
            CatalogEntry("Volume Sliders Panel", "Open native Android floating Volume sliders", StepCategory.SETTINGS, "volume",
                FlowStep(id(), StepRole.ACTION, "Vol Panel", "OPEN_VOLUME_PANEL", parts = listOf(part("Open Volume sliders panel")))),
            CatalogEntry("Bluetooth Settings", "Jump directly to Bluetooth pairing & devices", StepCategory.SETTINGS, "wifi",
                FlowStep(id(), StepRole.ACTION, "Bluetooth", "OPEN_BLUETOOTH_SETTINGS", parts = listOf(part("Open Bluetooth settings")))),
            CatalogEntry("Hotspot & Tethering", "Open Wireless / Hotspot settings", StepCategory.SETTINGS, "wifi",
                FlowStep(id(), StepRole.ACTION, "Hotspot", "OPEN_HOTSPOT_SETTINGS", parts = listOf(part("Open Wireless & Hotspot settings")))),
            CatalogEntry("Airplane Mode Settings", "Open Airplane Mode toggle screen", StepCategory.SETTINGS, "wifi",
                FlowStep(id(), StepRole.ACTION, "Airplane", "OPEN_AIRPLANE_SETTINGS", parts = listOf(part("Open Airplane Mode settings")))),
            CatalogEntry("Battery Saver Settings", "Open Android Battery Saver controls", StepCategory.SETTINGS, "battery",
                FlowStep(id(), StepRole.ACTION, "Battery", "OPEN_BATTERY_SAVER", parts = listOf(part("Open Battery Saver settings")))),
            CatalogEntry("Do Not Disturb Settings", "Open DND & notification policy settings", StepCategory.SETTINGS, "moon",
                FlowStep(id(), StepRole.ACTION, "DND", "OPEN_DND_SETTINGS", parts = listOf(part("Open Do Not Disturb settings")))),
            CatalogEntry("Sound & Vibration", "Open Android Sound & Vibration settings", StepCategory.SETTINGS, "volume",
                FlowStep(id(), StepRole.ACTION, "Sound", "OPEN_SOUND_SETTINGS", parts = listOf(part("Open Sound settings")))),
            CatalogEntry("Open App Info", "Open Android App Info screen for any app", StepCategory.SETTINGS, "apps",
                FlowStep(id(), StepRole.ACTION, "App Info", "OPEN_APP_SETTINGS", parts = listOf(
                    part("Open App Info for"), pick("app", "Instagram", "Instagram", "WhatsApp", "YouTube", "Chrome", "FlowTap")
                ))),

            // ================= 5. SCRIPTING, LOGIC & VARIABLES (12) =================
            CatalogEntry("If Condition", "Run nested indented blocks only if condition matches", StepCategory.SCRIPTING, "logic",
                FlowStep(id(), StepRole.LOGIC, "If", "IF_CONDITION", parts = listOf(
                    part("If"), pick("cond", "Time", "Time", "Battery %", "Charging", "Clipboard", "Input", "Result", "Var"),
                    pick("op", "is after", "is after", "is before", "is below", "is above", "contains", "equals", "not empty"),
                    free("val", "22:00")
                ))),
            CatalogEntry("End If Block", "Reset If branch so following steps always run", StepCategory.SCRIPTING, "logic",
                FlowStep(id(), StepRole.LOGIC, "End If", "END_IF", parts = listOf(part("End If condition block")))),
            CatalogEntry("Wait / Delay", "Pause workflow execution for 1–60 seconds", StepCategory.SCRIPTING, "timer",
                FlowStep(id(), StepRole.LOGIC, "Wait", "WAIT_DELAY", parts = listOf(
                    part("Wait"), pick("sec", "2s", "1s", "2s", "3s", "5s", "10s", "30s", "60s")
                ))),
            CatalogEntry("Set Variable [Var]", "Store text, expression, or output into [Var]", StepCategory.SCRIPTING, "logic",
                FlowStep(id(), StepRole.LOGIC, "Set Var", "SET_VARIABLE", parts = listOf(
                    part("Set"), pick("slot", "[Var]", "[Var]", "[Var2]"), part("to"), free("val", "[Result]")
                ))),
            CatalogEntry("Append to Variable", "Append text to existing [Var] with separator", StepCategory.SCRIPTING, "logic",
                FlowStep(id(), StepRole.LOGIC, "Append Var", "APPEND_VARIABLE", parts = listOf(
                    part("Append"), free("val", "[Result]"), part("to [Var]")
                ))),
            CatalogEntry("Get Clipboard", "Load latest clipboard text into [Result]", StepCategory.SCRIPTING, "copy",
                FlowStep(id(), StepRole.ACTION, "Clipboard", "GET_CLIPBOARD", parts = listOf(part("Get clipboard text into [Result]")))),
            CatalogEntry("Copy to Clipboard", "Copy text or Magic Variables to clipboard", StepCategory.SCRIPTING, "copy",
                FlowStep(id(), StepRole.ACTION, "Copy", "COPY_CLIPBOARD", parts = listOf(
                    part("Copy"), free("text", "[Result]")
                ))),
            CatalogEntry("Random Number", "Generate random integer between Min and Max → [Result]", StepCategory.SCRIPTING, "calculate",
                FlowStep(id(), StepRole.LOGIC, "Random #", "RANDOM_NUMBER", parts = listOf(
                    part("Random number from"), free("min", "1"), part("to"), free("max", "100")
                ))),
            CatalogEntry("Random Choice (Dice/Coin)", "Pick 1 random item from comma-separated list", StepCategory.SCRIPTING, "logic",
                FlowStep(id(), StepRole.LOGIC, "Random Pick", "RANDOM_CHOICE", parts = listOf(
                    part("Pick randomly from"), free("list", "Heads, Tails")
                ))),
            CatalogEntry("Stop Shortcut", "Stop execution immediately with status message", StepCategory.SCRIPTING, "logic",
                FlowStep(id(), StepRole.LOGIC, "Stop", "STOP_SHORTCUT", parts = listOf(
                    part("Stop shortcut:"), free("msg", "Stopped early")
                ))),
            CatalogEntry("Comment Note", "Add readable documentation note inside your flow", StepCategory.SCRIPTING, "text",
                FlowStep(id(), StepRole.LOGIC, "Note", "COMMENT_NOTE", parts = listOf(
                    part("Note:"), free("note", "Explain what the next steps do")
                ))),
            CatalogEntry("Repeat Last Alert/Buzz", "Repeat beep or vibrate N times", StepCategory.SCRIPTING, "timer",
                FlowStep(id(), StepRole.LOGIC, "Repeat", "REPEAT_PULSE", parts = listOf(
                    part("Repeat"), pick("act", "Vibrate", "Vibrate", "Beep"), pick("count", "3", "2", "3", "4", "5"), part("times")
                ))),

            // ================= 6. MATH, FINANCE & CONVERSIONS (12) =================
            CatalogEntry("Math Calculator", "Calculate +, -, ×, ÷, % of, or Power ^", StepCategory.MATH, "calculate",
                FlowStep(id(), StepRole.LOGIC, "Math", "MATH_CALC", parts = listOf(
                    part("Calculate"), free("a", "[Input]"), pick("op", "×", "+", "-", "×", "÷", "% of", "^"), free("b", "1.18")
                ))),
            CatalogEntry("Round / Sqrt / Abs", "Round, Floor, Ceil, Absolute, or Square Root", StepCategory.MATH, "calculate",
                FlowStep(id(), StepRole.LOGIC, "Math Func", "MATH_ROUND", parts = listOf(
                    pick("fn", "Round", "Round", "Floor", "Ceil", "Abs", "Square Root"), part("of"), free("val", "[Result]")
                ))),
            CatalogEntry("Indian GST Calculator", "Add or Remove 5%, 12%, 18%, or 28% GST → [Result]", StepCategory.MATH, "rupee",
                FlowStep(id(), StepRole.LOGIC, "GST Calc", "GST_CALC", parts = listOf(
                    pick("mode", "Add GST", "Add GST", "Remove GST"), pick("rate", "18%", "5%", "12%", "18%", "28%"), part("on ₹"), free("amt", "[Input]")
                ))),
            CatalogEntry("Bill & Tip Splitter", "Split total bill equally among N people", StepCategory.MATH, "rupee",
                FlowStep(id(), StepRole.LOGIC, "Split Bill", "TIP_SPLIT", parts = listOf(
                    part("Split ₹"), free("total", "[Input]"), part("among"), free("people", "4"), part("people")
                ))),
            CatalogEntry("Discount Price Calculator", "Compute final price after X% discount", StepCategory.MATH, "rupee",
                FlowStep(id(), StepRole.LOGIC, "Discount", "PERCENTAGE_CALC", parts = listOf(
                    part("Price ₹"), free("price", "[Input]"), part("minus"), free("disc", "20"), part("% off")
                ))),
            CatalogEntry("Loan EMI Calculator", "Monthly EMI from Principal, Annual Rate %, Months", StepCategory.MATH, "rupee",
                FlowStep(id(), StepRole.LOGIC, "EMI Calc", "EMI_CALC", parts = listOf(
                    part("EMI on ₹"), free("p", "100000"), part("at"), free("r", "10.5"), part("% for"), free("m", "12"), part("mo")
                ))),
            CatalogEntry("BMI Calculator", "Calculate Body Mass Index from kg & cm", StepCategory.MATH, "calculate",
                FlowStep(id(), StepRole.LOGIC, "BMI", "BMI_CALC", parts = listOf(
                    part("BMI for"), free("kg", "60"), part("kg &"), free("cm", "180"), part("cm")
                ))),
            CatalogEntry("Length Converter", "Convert km↔mi, cm↔in, m↔ft", StepCategory.MATH, "calculate",
                FlowStep(id(), StepRole.LOGIC, "Length", "UNIT_LENGTH", parts = listOf(
                    part("Convert"), free("val", "[Input]"), pick("dir", "km → miles", "km → miles", "miles → km", "cm → inches", "inches → cm", "m → feet", "feet → m")
                ))),
            CatalogEntry("Weight Converter", "Convert kg↔lbs or g↔oz", StepCategory.MATH, "calculate",
                FlowStep(id(), StepRole.LOGIC, "Weight", "UNIT_WEIGHT", parts = listOf(
                    part("Convert"), free("val", "[Input]"), pick("dir", "kg → lbs", "kg → lbs", "lbs → kg", "g → oz")
                ))),
            CatalogEntry("Temperature Converter", "Convert °C ↔ °F ↔ Kelvin", StepCategory.MATH, "calculate",
                FlowStep(id(), StepRole.LOGIC, "Temp", "UNIT_TEMP", parts = listOf(
                    part("Convert"), free("val", "[Input]"), pick("dir", "°C → °F", "°C → °F", "°F → °C", "°C → K")
                ))),
            CatalogEntry("Data Size Converter", "Convert MB ↔ GB or KB ↔ MB", StepCategory.MATH, "calculate",
                FlowStep(id(), StepRole.LOGIC, "Data Size", "UNIT_DATA", parts = listOf(
                    part("Convert"), free("val", "[Input]"), pick("dir", "MB → GB", "MB → GB", "GB → MB", "KB → MB")
                ))),
            CatalogEntry("Format Indian ₹ Currency", "Format number with Indian commas (e.g. ₹1,25,000)", StepCategory.MATH, "rupee",
                FlowStep(id(), StepRole.LOGIC, "Format ₹", "NUMBER_FORMAT", parts = listOf(
                    part("Format"), free("val", "[Result]"), part("as Indian ₹")
                ))),

            // ================= 7. TEXT, STRINGS & REGEX (14) =================
            CatalogEntry("Change Text Case", "UPPERCASE, lowercase, Title Case, or Sentence case", StepCategory.TEXT, "text",
                FlowStep(id(), StepRole.LOGIC, "Text Case", "TEXT_CASE", parts = listOf(
                    pick("mode", "Title Case", "UPPERCASE", "lowercase", "Title Case", "Sentence case"), part("on"), free("src", "[Clipboard]")
                ))),
            CatalogEntry("Clean & Trim Text", "Trim spaces, collapse whitespace, or remove blank lines", StepCategory.TEXT, "text",
                FlowStep(id(), StepRole.LOGIC, "Clean Text", "TEXT_TRIM_CLEAN", parts = listOf(
                    pick("mode", "Trim & Collapse", "Trim & Collapse", "Remove Blank Lines", "Digits Only"), part("on"), free("src", "[Clipboard]")
                ))),
            CatalogEntry("Find & Replace Text", "Replace matching words or phrases in text", StepCategory.TEXT, "text",
                FlowStep(id(), StepRole.LOGIC, "Replace", "TEXT_REPLACE", parts = listOf(
                    part("In"), free("src", "[Clipboard]"), part("replace"), free("find", "old"), part("with"), free("rep", "new")
                ))),
            CatalogEntry("Split Text & Get Item", "Split text by delimiter and pick Nth item", StepCategory.TEXT, "text",
                FlowStep(id(), StepRole.LOGIC, "Split", "TEXT_SPLIT_GET", parts = listOf(
                    part("Split"), free("src", "[Clipboard]"), part("by"), pick("sep", "Space", "Space", "Comma", "Newline"), part("get #"), free("idx", "1")
                ))),
            CatalogEntry("Count Words / Chars / Lines", "Count words, characters, or lines in text", StepCategory.TEXT, "text",
                FlowStep(id(), StepRole.LOGIC, "Count", "TEXT_COUNT", parts = listOf(
                    part("Count"), pick("what", "Words", "Words", "Characters", "Lines"), part("in"), free("src", "[Clipboard]")
                ))),
            CatalogEntry("Reverse Text", "Reverse characters or line order", StepCategory.TEXT, "text",
                FlowStep(id(), StepRole.LOGIC, "Reverse", "TEXT_REVERSE", parts = listOf(
                    part("Reverse"), pick("mode", "Characters", "Characters", "Lines"), part("of"), free("src", "[Clipboard]")
                ))),
            CatalogEntry("Regex Extract", "Extract OTP, ₹ Amount, URL, Phone, Email, or Hashtags", StepCategory.TEXT, "regex",
                FlowStep(id(), StepRole.LOGIC, "Extract", "REGEX_EXTRACT", parts = listOf(
                    part("Extract"), pick("pattern", "OTP Code", "OTP Code", "₹ Amount", "URL", "Phone Number", "Email", "Hashtags"),
                    part("from"), pick("source", "[Clipboard]", "[Clipboard]", "[Notification]", "[SharedText]", "[Input]")
                ))),
            CatalogEntry("Clean Tracking URL", "Strip ?utm_, ?si=, ?igshid= tracking tags from link", StepCategory.TEXT, "link",
                FlowStep(id(), StepRole.LOGIC, "Clean URL", "CLEAN_URL", parts = listOf(
                    part("Strip tracking tags from"), pick("src", "[Clipboard]", "[Clipboard]", "[SharedText]", "[Input]")
                ))),
            CatalogEntry("URL Encode / Decode", "Percent-encode or decode URL strings", StepCategory.TEXT, "link",
                FlowStep(id(), StepRole.LOGIC, "URL Codec", "URL_ENCODE_DECODE", parts = listOf(
                    pick("mode", "Encode", "Encode", "Decode"), free("src", "[Clipboard]")
                ))),
            CatalogEntry("Base64 Encode / Decode", "Convert text to Base64 or decode Base64", StepCategory.TEXT, "text",
                FlowStep(id(), StepRole.LOGIC, "Base64", "BASE64_CODEC", parts = listOf(
                    pick("mode", "Encode", "Encode", "Decode"), free("src", "[Clipboard]")
                ))),
            CatalogEntry("Crypto Hash (SHA-256 / MD5)", "Generate SHA-256, SHA-1, or MD5 checksum", StepCategory.TEXT, "regex",
                FlowStep(id(), StepRole.LOGIC, "Hash", "HASH_TEXT", parts = listOf(
                    pick("algo", "SHA-256", "SHA-256", "MD5", "SHA-1"), part("hash of"), free("src", "[Clipboard]")
                ))),
            CatalogEntry("Password & UUID Generator", "Generate secure 16-char password or UUID v4", StepCategory.TEXT, "bolt",
                FlowStep(id(), StepRole.LOGIC, "Generate", "UUID_GENERATE", parts = listOf(
                    part("Generate"), pick("type", "Strong Password (16)", "Strong Password (16)", "PIN (6-digit)", "UUID v4")
                ))),
            CatalogEntry("Strip Markdown to Plain", "Remove **bold**, ## headers, and markdown links", StepCategory.TEXT, "text",
                FlowStep(id(), StepRole.LOGIC, "Plain Text", "MARKDOWN_TO_PLAIN", parts = listOf(
                    part("Strip Markdown from"), free("src", "[Clipboard]")
                ))),
            CatalogEntry("Join Lines", "Join multiline text with comma or space", StepCategory.TEXT, "text",
                FlowStep(id(), StepRole.LOGIC, "Join", "TEXT_JOIN", parts = listOf(
                    part("Join lines in"), free("src", "[Clipboard]"), part("with"), pick("sep", ", ", ", ", " ", " | ")
                ))),

            // ================= 8. DATE, TIME, ALARMS & CALENDAR (10) =================
            CatalogEntry("Get Current Date/Time", "Format current date, time, day, or Unix epoch", StepCategory.DATETIME, "timer",
                FlowStep(id(), StepRole.LOGIC, "Date/Time", "GET_DATETIME", parts = listOf(
                    part("Format now as"), pick("fmt", "dd MMM yyyy, hh:mm a", "dd MMM yyyy, hh:mm a", "yyyy-MM-dd", "EEEE (Day)", "HH:mm:ss", "Unix Timestamp")
                ))),
            CatalogEntry("Add / Subtract Days", "Calculate date N days from today → [Result]", StepCategory.DATETIME, "timer",
                FlowStep(id(), StepRole.LOGIC, "Date Math", "DATE_MATH", parts = listOf(
                    part("Today"), pick("op", "+ Days", "+ Days", "- Days"), free("n", "7")
                ))),
            CatalogEntry("Days Until Target Date", "Countdown days left until YYYY-MM-DD", StepCategory.DATETIME, "timer",
                FlowStep(id(), StepRole.LOGIC, "Countdown", "DAYS_UNTIL", parts = listOf(
                    part("Days until"), free("date", "2027-01-01")
                ))),
            CatalogEntry("Set Android Alarm", "Create a real system Alarm in Clock app", StepCategory.DATETIME, "timer",
                FlowStep(id(), StepRole.ACTION, "Set Alarm", "SET_ALARM", parts = listOf(
                    part("Set alarm at"), free("time", "06:30"), part("label"), free("lbl", "FlowTap Wakeup")
                ))),
            CatalogEntry("Start Countdown Timer", "Start a real system Timer in Android Clock", StepCategory.DATETIME, "timer",
                FlowStep(id(), StepRole.ACTION, "Start Timer", "SET_TIMER", parts = listOf(
                    part("Start timer for"), free("mins", "25"), part("min •"), free("lbl", "Focus Session")
                ))),
            CatalogEntry("Open Clock Alarms", "Open Android Clock Alarms screen", StepCategory.DATETIME, "timer",
                FlowStep(id(), StepRole.ACTION, "Alarms", "SHOW_ALARMS", parts = listOf(part("Open Clock Alarms")))),
            CatalogEntry("Create Calendar Event", "Launch Google Calendar with pre-filled event", StepCategory.DATETIME, "timer",
                FlowStep(id(), StepRole.ACTION, "Calendar", "CREATE_CALENDAR_EVENT", parts = listOf(
                    part("Calendar event"), free("title", "Study Session"), part("at"), free("loc", "Home")
                ))),
            CatalogEntry("25-Min Pomodoro Starter", "Starts 25m Clock Timer + Vibrate + Notification", StepCategory.DATETIME, "timer",
                FlowStep(id(), StepRole.ACTION, "Pomodoro", "POMODORO_TIMER", parts = listOf(
                    part("Start Pomodoro for"), pick("mins", "25", "15", "25", "45", "50"), part("minutes")
                ))),
            CatalogEntry("Unix Timestamp to Date", "Convert epoch seconds to readable date", StepCategory.DATETIME, "timer",
                FlowStep(id(), StepRole.LOGIC, "Epoch", "TIMESTAMP_CONVERT", parts = listOf(
                    part("Convert Unix timestamp"), free("ts", "[Clipboard]")
                ))),
            CatalogEntry("Age Calculator", "Calculate exact age from birth year", StepCategory.DATETIME, "timer",
                FlowStep(id(), StepRole.LOGIC, "Age Calc", "AGE_CALCULATOR", parts = listOf(
                    part("Calculate age for birth year"), free("year", "2008")
                ))),

            // ================= 9. APPS, COMMUNICATION & INTENTS (12) =================
            CatalogEntry("Launch Any App", "Open WhatsApp, Instagram, YouTube, Maps, GPay, etc.", StepCategory.APPS, "apps",
                FlowStep(id(), StepRole.ACTION, "Launch App", "LAUNCH_APP", parts = listOf(
                    part("Open app"), pick("app", "WhatsApp", "WhatsApp", "Instagram", "YouTube", "Chrome", "Maps", "Spotify", "Telegram", "GPay", "PhonePe", "Paytm", "Gmail")
                ))),
            CatalogEntry("WhatsApp Direct Chat", "Message any number on WhatsApp without saving contact", StepCategory.APPS, "chat",
                FlowStep(id(), StepRole.ACTION, "WhatsApp", "WHATSAPP_CHAT", parts = listOf(
                    part("WhatsApp +91"), free("phone", "[Input]"), part("text"), free("msg", "Hello!")
                ))),
            CatalogEntry("Compose SMS", "Open Messages app pre-filled with number & text", StepCategory.APPS, "chat",
                FlowStep(id(), StepRole.ACTION, "SMS", "COMPOSE_SMS", parts = listOf(
                    part("SMS to"), free("phone", "[Input]"), part(":"), free("msg", "On my way!")
                ))),
            CatalogEntry("Compose Email", "Open Gmail/Email pre-filled with To, Subject & Body", StepCategory.APPS, "chat",
                FlowStep(id(), StepRole.ACTION, "Email", "COMPOSE_EMAIL", parts = listOf(
                    part("Email"), free("to", "example@gmail.com"), part("subj"), free("subj", "Quick Update"), part("body"), free("body", "[Result]")
                ))),
            CatalogEntry("Dial Phone Number", "Open Phone Dialer with number ready to call", StepCategory.APPS, "chat",
                FlowStep(id(), StepRole.ACTION, "Dial", "DIAL_NUMBER", parts = listOf(
                    part("Dial number"), free("phone", "[Input]")
                ))),
            CatalogEntry("Google Maps Navigation", "Open Maps search or turn-by-turn navigation", StepCategory.APPS, "link",
                FlowStep(id(), StepRole.ACTION, "Maps", "OPEN_MAPS_NAV", parts = listOf(
                    part("Navigate in Maps to"), free("place", "[Input]")
                ))),
            CatalogEntry("Open URL / Deep Link", "Open any https://, tel:, or custom URI", StepCategory.APPS, "link",
                FlowStep(id(), StepRole.ACTION, "Open URL", "OPEN_URL", parts = listOf(
                    part("Open URL"), free("url", "https://google.com")
                ))),
            CatalogEntry("Instant Web Search", "Search Google, YouTube, Amazon, or Wikipedia", StepCategory.APPS, "link",
                FlowStep(id(), StepRole.ACTION, "Search", "WEB_SEARCH", parts = listOf(
                    part("Search"), pick("engine", "Google", "Google", "YouTube", "Amazon India", "Wikipedia"), part("for"), free("q", "[Input]")
                ))),
            CatalogEntry("Share via Android Sheet", "Share text or variables to any installed app", StepCategory.APPS, "share",
                FlowStep(id(), StepRole.ACTION, "Share", "SHARE_TEXT", parts = listOf(
                    part("Share"), free("text", "[Result]")
                ))),
            CatalogEntry("UPI Payment Intent", "Launch GPay/PhonePe/Paytm with UPI ID & amount", StepCategory.APPS, "rupee",
                FlowStep(id(), StepRole.ACTION, "UPI Pay", "UPI_PAY_LINK", parts = listOf(
                    part("UPI pay to"), free("pa", "merchant@upi"), part("₹"), free("amt", "[Input]")
                ))),
            CatalogEntry("Open Camera", "Launch native Camera for Photo or Video capture", StepCategory.APPS, "flash",
                FlowStep(id(), StepRole.ACTION, "Camera", "OPEN_CAMERA", parts = listOf(
                    part("Open Camera in"), pick("mode", "Photo", "Photo", "Video"), part("mode")
                ))),
            CatalogEntry("Open Play Store App", "Open any app listing on Google Play Store", StepCategory.APPS, "apps",
                FlowStep(id(), StepRole.ACTION, "Play Store", "OPEN_PLAY_STORE", parts = listOf(
                    part("Search Play Store for"), free("q", "[Input]")
                ))),

            // ================= 10. WEB APIs, JSON & LOCAL FILES (10) =================
            CatalogEntry("HTTP Request (GET/POST)", "Call any REST API or Webhook → [HttpCode], [HttpBody]", StepCategory.WEB_FILES, "cloud",
                FlowStep(id(), StepRole.WEB, "HTTP API", "HTTP_REQUEST", parts = listOf(
                    pick("method", "GET", "GET", "POST", "PUT", "DELETE"), free("url", "https://api.ipify.org?format=json")
                ))),
            CatalogEntry("JSON Key Extract", "Read nested key (e.g. ip or data.price) from JSON", StepCategory.WEB_FILES, "cloud",
                FlowStep(id(), StepRole.WEB, "JSON", "JSON_EXTRACT", parts = listOf(
                    part("Get JSON key"), free("key", "ip"), part("from"), pick("source", "[HttpBody]", "[HttpBody]", "[Clipboard]")
                ))),
            CatalogEntry("Format / Prettify JSON", "Format raw JSON string with clean indentation", StepCategory.WEB_FILES, "cloud",
                FlowStep(id(), StepRole.WEB, "Pretty JSON", "JSON_PRETTY", parts = listOf(
                    part("Prettify JSON in"), pick("source", "[HttpBody]", "[HttpBody]", "[Clipboard]")
                ))),
            CatalogEntry("Check Website Speed", "Ping any URL and measure HTTP status + latency ms", StepCategory.WEB_FILES, "cloud",
                FlowStep(id(), StepRole.WEB, "Ping Site", "CHECK_WEBSITE", parts = listOf(
                    part("Check website status"), free("url", "https://google.com")
                ))),
            CatalogEntry("Fetch Public IP", "1-tap fetch your device's live public IPv4 address", StepCategory.WEB_FILES, "cloud",
                FlowStep(id(), StepRole.WEB, "Public IP", "FETCH_PUBLIC_IP", parts = listOf(
                    part("Fetch live public IP address into [Result]")
                ))),
            CatalogEntry("Fetch Live City Weather", "1-tap live weather via wttr.in (no API key needed)", StepCategory.WEB_FILES, "cloud",
                FlowStep(id(), StepRole.WEB, "Weather", "FETCH_WEATHER", parts = listOf(
                    part("Get live weather for"), free("city", "Jaipur")
                ))),
            CatalogEntry("Fetch USD → INR Rate", "Fetch live USD to INR exchange rate via public API", StepCategory.WEB_FILES, "rupee",
                FlowStep(id(), StepRole.WEB, "FX Rate", "FETCH_FX_INR", parts = listOf(
                    part("Fetch live USD to INR rate into [Result]")
                ))),
            CatalogEntry("Save to Local Note File", "Append or write text to a persistent FlowTap note", StepCategory.WEB_FILES, "text",
                FlowStep(id(), StepRole.ACTION, "Save Note", "SAVE_NOTE_FILE", parts = listOf(
                    pick("mode", "Append", "Append", "Overwrite"), free("text", "[Date] [Time]: [Result]"), part("to"), free("file", "notes.txt")
                ))),
            CatalogEntry("Read Local Note File", "Read contents of a saved FlowTap note → [Result]", StepCategory.WEB_FILES, "text",
                FlowStep(id(), StepRole.ACTION, "Read Note", "READ_NOTE_FILE", parts = listOf(
                    part("Read note file"), free("file", "notes.txt")
                ))),
            CatalogEntry("List Saved Note Files", "List all local notes saved by FlowTap → [Result]", StepCategory.WEB_FILES, "text",
                FlowStep(id(), StepRole.ACTION, "List Notes", "LIST_NOTE_FILES", parts = listOf(
                    part("List all saved FlowTap note files into [Result]")
                )))
        )
    }
}
