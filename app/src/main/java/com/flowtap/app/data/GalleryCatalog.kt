package com.flowtap.app.data

import com.flowtap.app.model.*

object GalleryCatalog {
    private fun p(text: String) = SentencePart(false, value = text)
    private fun k(key: String, def: String, vararg opts: String) = SentencePart(true, key, def, opts.toList())
    private fun f(key: String, def: String) = SentencePart(true, key, def, emptyList(), freeText = true)

    fun all(): List<GalleryTemplate> = listOf(
        GalleryTemplate(
            "g1", "Interactive WhatsApp Message", "Apps", "chat",
            "Asks for phone number & message via popups, then opens WhatsApp chat without saving contact.",
            ShortcutFlow("tpl-wa", "WhatsApp Quick", "chat", triggerLabel = "Interactive • 3 blocks", steps = listOf(
                FlowStep("wa1", StepRole.LOGIC, "Prompt", "ASK_INPUT", parts = listOf(p("Ask user"), f("prompt", "Enter 10-digit WhatsApp number"), p("default"), f("def", ""))),
                FlowStep("wa2", StepRole.ACTION, "WhatsApp", "WHATSAPP_CHAT", parts = listOf(p("WhatsApp +91"), f("phone", "[Input]"), p("text"), f("msg", "Hi!")))
            ))
        ),
        GalleryTemplate(
            "g2", "Live City Weather Brief", "Web & API", "cloud",
            "Asks for any city name, fetches live temperature/weather, speaks it aloud & shows an alert.",
            ShortcutFlow("tpl-wx", "Live Weather", "cloud", triggerLabel = "Interactive • Live API", steps = listOf(
                FlowStep("wx1", StepRole.LOGIC, "Prompt", "ASK_INPUT", parts = listOf(p("Ask user"), f("prompt", "Enter city name"), p("default"), f("def", "Jaipur"))),
                FlowStep("wx2", StepRole.WEB, "Weather", "FETCH_WEATHER", parts = listOf(p("Get live weather for"), f("city", "[Input]"))),
                FlowStep("wx3", StepRole.ACTION, "Speak", "SPEAK_TEXT", parts = listOf(p("Speak"), f("msg", "[Result]"), p("at"), k("speed", "Normal", "Slow", "Normal", "Fast"))),
                FlowStep("wx4", StepRole.ACTION, "Alert", "SHOW_ALERT", parts = listOf(p("Alert"), f("title", "Live Weather"), p(":"), f("msg", "[Result]")))
            ))
        ),
        GalleryTemplate(
            "g3", "18% GST Calculator", "Finance", "rupee",
            "Asks for base amount, adds 18% GST, formats in Indian ₹, copies & shows result.",
            ShortcutFlow("tpl-gst", "18% GST Calc", "rupee", triggerLabel = "Interactive • Math", steps = listOf(
                FlowStep("gs1", StepRole.LOGIC, "Prompt", "ASK_INPUT", parts = listOf(p("Ask user"), f("prompt", "Enter amount (₹)"), p("default"), f("def", "1000"))),
                FlowStep("gs2", StepRole.LOGIC, "GST Calc", "GST_CALC", parts = listOf(k("mode", "Add GST", "Add GST", "Remove GST"), k("rate", "18%", "5%", "12%", "18%", "28%"), p("on ₹"), f("amt", "[Input]"))),
                FlowStep("gs3", StepRole.ACTION, "Copy", "COPY_CLIPBOARD", parts = listOf(p("Copy"), f("text", "[Result]"))),
                FlowStep("gs4", StepRole.ACTION, "Alert", "SHOW_ALERT", parts = listOf(p("Alert"), f("title", "GST Result"), p(":"), f("msg", "[Result]")))
            ))
        ),
        GalleryTemplate(
            "g4", "25-Min Pomodoro Study Mode", "Study", "timer",
            "Starts a real 25-min Android Clock timer, sets Media to 0%, vibrates, and posts Focus notification.",
            ShortcutFlow("tpl-pom", "Pomodoro 25m", "timer", triggerLabel = "1-Tap • Study", steps = listOf(
                FlowStep("pm1", StepRole.ACTION, "Volume", "SET_VOLUME", parts = listOf(p("Set"), k("prop", "Media Volume", "Media Volume", "Ring Volume"), p("to"), k("lvl", "0%", "0%", "10%", "25%"))),
                FlowStep("pm2", StepRole.ACTION, "Vibrate", "VIBRATE", parts = listOf(p("Vibrate"), k("pattern", "Double Pulse", "Short Tap", "Double Pulse", "Long Buzz"))),
                FlowStep("pm3", StepRole.ACTION, "Pomodoro", "POMODORO_TIMER", parts = listOf(p("Start Pomodoro for"), k("mins", "25", "15", "25", "45", "50"), p("minutes")))
            ))
        ),
        GalleryTemplate(
            "g5", "Strong Password Generator", "Utility", "bolt",
            "Generates a 16-character cryptographic password, copies it to clipboard, and displays it.",
            ShortcutFlow("tpl-pwd", "Password Gen", "bolt", triggerLabel = "1-Tap • Security", steps = listOf(
                FlowStep("pw1", StepRole.LOGIC, "Generate", "UUID_GENERATE", parts = listOf(p("Generate"), k("type", "Strong Password (16)", "Strong Password (16)", "PIN (6-digit)", "UUID v4"))),
                FlowStep("pw2", StepRole.ACTION, "Copy", "COPY_CLIPBOARD", parts = listOf(p("Copy"), f("text", "[Result]"))),
                FlowStep("pw3", StepRole.ACTION, "Alert", "SHOW_ALERT", parts = listOf(p("Alert"), f("title", "Password Copied"), p(":"), f("msg", "[Result]")))
            ))
        ),
        GalleryTemplate(
            "g6", "Flashlight SOS Beacon", "Device", "flash",
            "Blinks camera torch 5 times with SOS vibration pattern for emergencies.",
            ShortcutFlow("tpl-sos", "Torch SOS", "flash", triggerLabel = "1-Tap • Emergency", steps = listOf(
                FlowStep("so1", StepRole.ACTION, "Blink Torch", "FLASH_BLINK", parts = listOf(p("Blink torch"), k("times", "5", "2", "3", "5", "8"), p("times"))),
                FlowStep("so2", StepRole.ACTION, "Vibrate", "VIBRATE", parts = listOf(p("Vibrate"), k("pattern", "SOS", "Short Tap", "Double Pulse", "SOS")))
            ))
        ),
        GalleryTemplate(
            "g7", "Bill Splitter (Friends)", "Finance", "calculate",
            "Asks total bill amount, splits among 4 friends, and shows exact per-person share.",
            ShortcutFlow("tpl-spl", "Split Bill", "calculate", triggerLabel = "Interactive • Finance", steps = listOf(
                FlowStep("sp1", StepRole.LOGIC, "Prompt", "ASK_INPUT", parts = listOf(p("Ask user"), f("prompt", "Total bill amount (₹)"), p("default"), f("def", "1200"))),
                FlowStep("sp2", StepRole.LOGIC, "Split Bill", "TIP_SPLIT", parts = listOf(p("Split ₹"), f("total", "[Input]"), p("among"), f("people", "4"), p("people"))),
                FlowStep("sp3", StepRole.ACTION, "Alert", "SHOW_ALERT", parts = listOf(p("Alert"), f("title", "Per Person Share"), p(":"), f("msg", "[Result]")))
            ))
        ),
        GalleryTemplate(
            "g8", "Website Speed & Uptime Check", "Web & API", "cloud",
            "Asks for a website URL, pings it live, and reports HTTP status code + latency in ms.",
            ShortcutFlow("tpl-ping", "Site Speed Check", "cloud", triggerLabel = "Interactive • Dev", steps = listOf(
                FlowStep("pg1", StepRole.LOGIC, "Prompt", "ASK_INPUT", parts = listOf(p("Ask user"), f("prompt", "Website URL to ping"), p("default"), f("def", "https://google.com"))),
                FlowStep("pg2", StepRole.WEB, "Ping Site", "CHECK_WEBSITE", parts = listOf(p("Check website status"), f("url", "[Input]"))),
                FlowStep("pg3", StepRole.ACTION, "Alert", "SHOW_ALERT", parts = listOf(p("Alert"), f("title", "Uptime Result"), p(":"), f("msg", "[Result]")))
            ))
        ),
        GalleryTemplate(
            "g9", "Device Health Snapshot", "Device", "battery",
            "Reads live Battery, Free Storage GB, and Network status, then shows a Quick Look card.",
            ShortcutFlow("tpl-hlth", "Device Health", "battery", triggerLabel = "1-Tap • System", steps = listOf(
                FlowStep("hl1", StepRole.ACTION, "Battery Info", "GET_BATTERY_INFO", parts = listOf(p("Get full battery report into [Result]"))),
                FlowStep("hl2", StepRole.LOGIC, "Set Var", "SET_VARIABLE", parts = listOf(p("Set"), k("slot", "[Var]", "[Var]", "[Var2]"), p("to"), f("val", "[Result]"))),
                FlowStep("hl3", StepRole.ACTION, "Storage Info", "GET_STORAGE_INFO", parts = listOf(p("Get free internal storage GB into [Result]"))),
                FlowStep("hl4", StepRole.ACTION, "Alert", "SHOW_ALERT", parts = listOf(p("Alert"), f("title", "Device Health"), p(":"), f("msg", "[Var]\n[Result]")))
            ))
        ),
        GalleryTemplate(
            "g10", "Decision Maker / Coin Flip", "Utility", "logic",
            "Picks randomly between Heads & Tails (or custom choices) with haptic buzz & popup.",
            ShortcutFlow("tpl-coin", "Coin Flip", "logic", triggerLabel = "1-Tap • Fun", steps = listOf(
                FlowStep("cn1", StepRole.LOGIC, "Random Pick", "RANDOM_CHOICE", parts = listOf(p("Pick randomly from"), f("list", "Heads, Tails"))),
                FlowStep("cn2", StepRole.ACTION, "Vibrate", "VIBRATE", parts = listOf(p("Vibrate"), k("pattern", "Short Tap", "Short Tap", "Double Pulse"))),
                FlowStep("cn3", StepRole.ACTION, "Alert", "SHOW_ALERT", parts = listOf(p("Alert"), f("title", "Result"), p(":"), f("msg", "[Result]")))
            ))
        ),
        GalleryTemplate(
            "g11", "Quick Note Logger", "Study", "text",
            "Asks for a quick thought or expense, appends it with timestamp to notes.txt on device.",
            ShortcutFlow("tpl-note", "Quick Note Log", "text", triggerLabel = "Interactive • File", steps = listOf(
                FlowStep("nt1", StepRole.LOGIC, "Prompt", "ASK_INPUT", parts = listOf(p("Ask user"), f("prompt", "Write quick note"), p("default"), f("def", ""))),
                FlowStep("nt2", StepRole.ACTION, "Save Note", "SAVE_NOTE_FILE", parts = listOf(k("mode", "Append", "Append", "Overwrite"), f("text", "[Date] [Time]: [Input]"), p("to"), f("file", "notes.txt"))),
                FlowStep("nt3", StepRole.ACTION, "Toast", "SHOW_TOAST", parts = listOf(p("Show toast"), f("msg", "Saved to notes.txt")))
            ))
        ),
        GalleryTemplate(
            "g12", "Live USD → INR Converter", "Finance", "rupee",
            "Fetches real-time USD to INR exchange rate and shows it in an instant alert.",
            ShortcutFlow("tpl-fx", "USD → INR Live", "rupee", triggerLabel = "1-Tap • Live API", steps = listOf(
                FlowStep("fx1", StepRole.WEB, "FX Rate", "FETCH_FX_INR", parts = listOf(p("Fetch live USD to INR rate into [Result]"))),
                FlowStep("fx2", StepRole.ACTION, "Alert", "SHOW_ALERT", parts = listOf(p("Alert"), f("title", "Live Exchange Rate"), p(":"), f("msg", "[Result]")))
            ))
        ),
        GalleryTemplate(
            "g13", "Auto OTP Extractor", "Finance", "regex",
            "Extracts 4–6 digit OTP from SMS notification or clipboard and copies it immediately.",
            ShortcutFlow("tpl-otp", "Auto OTP Copy", "regex", isAutomation = true, enabled = true, triggerLabel = "SMS Notification", steps = listOf(
                FlowStep("ot1", StepRole.TRIGGER, "Starter", "NOTIFICATION", parts = listOf(p("When alert from"), k("app", "Bank SMS", "Bank SMS", "Any App", "GPay / PhonePe"))),
                FlowStep("ot2", StepRole.LOGIC, "Extract", "REGEX_EXTRACT", parts = listOf(p("Extract"), k("pattern", "OTP Code", "OTP Code", "₹ Amount", "URL"), p("from"), k("source", "[Notification]", "[Notification]", "[Clipboard]"))),
                FlowStep("ot3", StepRole.ACTION, "Copy", "COPY_CLIPBOARD", parts = listOf(p("Copy"), f("text", "[Extracted]"))),
                FlowStep("ot4", StepRole.ACTION, "Toast", "SHOW_TOAST", parts = listOf(p("Show toast"), f("msg", "OTP copied: [Extracted]")))
            ))
        ),
        GalleryTemplate(
            "g14", "Instant YouTube / Google Search", "Apps", "link",
            "Choose search engine from menu, type query, and jump straight to results.",
            ShortcutFlow("tpl-srch", "Multi Search", "link", triggerLabel = "Interactive • Web", steps = listOf(
                FlowStep("sr1", StepRole.LOGIC, "Prompt", "ASK_INPUT", parts = listOf(p("Ask user"), f("prompt", "What do you want to search?"), p("default"), f("def", ""))),
                FlowStep("sr2", StepRole.ACTION, "Search", "WEB_SEARCH", parts = listOf(p("Search"), k("engine", "YouTube", "Google", "YouTube", "Amazon India", "Wikipedia"), p("for"), f("q", "[Input]")))
            ))
        ),
        GalleryTemplate(
            "g15", "Hey Gemini Voice Assistant", "AI & Voice", "speak",
            "1-Tap mic shortcut: speak in Hindi/Hinglish/English, Gemini answers aloud & in an alert.",
            ShortcutFlow("tpl-gem-voice", "Hey Gemini Voice", "speak", triggerLabel = "1-Tap • Voice + AI", steps = listOf(
                FlowStep("gv1", StepRole.LOGIC, "Voice", "VOICE_INPUT", parts = listOf(p("Listen via mic:"), f("prompt", "Gemini se kya poochhna hai?"))),
                FlowStep("gv2", StepRole.WEB, "Gemini", "GEMINI_ASK", parts = listOf(p("Ask Gemini:"), f("prompt", "[Voice]"))),
                FlowStep("gv3", StepRole.ACTION, "Speak", "SPEAK_TEXT", parts = listOf(p("Speak"), f("msg", "[AI]"), p("at"), k("speed", "Normal", "Slow", "Normal", "Fast"))),
                FlowStep("gv4", StepRole.ACTION, "Alert", "SHOW_ALERT", parts = listOf(p("Alert"), f("title", "Gemini AI"), p(":"), f("msg", "[AI]")))
            ))
        ),
        GalleryTemplate(
            "g16", "Voice Translator (Hinglish ↔ English)", "AI & Voice", "text",
            "Speak in Hinglish or Hindi — Gemini translates to clean English, speaks it, and copies it.",
            ShortcutFlow("tpl-gem-trans", "Voice Translator", "text", triggerLabel = "1-Tap • Voice + AI", steps = listOf(
                FlowStep("gt1", StepRole.LOGIC, "Voice", "VOICE_INPUT", parts = listOf(p("Listen via mic:"), f("prompt", "Translate karne ke liye bolo..."))),
                FlowStep("gt2", StepRole.WEB, "Translate", "GEMINI_TRANSLATE", parts = listOf(p("Translate"), f("text", "[Voice]"), p("to"), k("lang", "English", "English", "Hinglish", "Hindi", "Spanish"))),
                FlowStep("gt3", StepRole.ACTION, "Copy", "COPY_CLIPBOARD", parts = listOf(p("Copy"), f("text", "[AI]"))),
                FlowStep("gt4", StepRole.ACTION, "Speak", "SPEAK_TEXT", parts = listOf(p("Speak"), f("msg", "[AI]"), p("at"), k("speed", "Normal", "Slow", "Normal", "Fast")))
            ))
        )
    )
}
