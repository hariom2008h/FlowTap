package com.flowtap.app.engine

import com.flowtap.app.model.FlowStep
import com.flowtap.app.model.SentencePart
import com.flowtap.app.model.StepRole

object SmartFlowParser {
    fun parseHinglishPrompt(prompt: String): List<FlowStep> {
        val lower = prompt.lowercase()
        val steps = mutableListOf<FlowStep>()
        var counter = 0
        fun nextId() = "ai-${System.currentTimeMillis()}-${counter++}"

        // Triggers
        if (lower.contains("instagram") && (lower.contains("open") || lower.contains("khul"))) {
            steps.add(FlowStep(nextId(), StepRole.TRIGGER, "Starter", "APP_OPEN", parts = listOf(
                SentencePart(false, value = "When"),
                SentencePart(true, "app", "Instagram", listOf("Instagram", "YouTube", "Chrome", "WhatsApp")),
                SentencePart(false, value = "opens")
            )))
        } else if (lower.contains("youtube") && (lower.contains("open") || lower.contains("khul"))) {
            steps.add(FlowStep(nextId(), StepRole.TRIGGER, "Starter", "APP_OPEN", parts = listOf(
                SentencePart(false, value = "When"),
                SentencePart(true, "app", "YouTube", listOf("Instagram", "YouTube", "Chrome", "WhatsApp")),
                SentencePart(false, value = "opens")
            )))
        }

        // Conditions
        if (lower.contains("11") || lower.contains("night") || lower.contains("raat")) {
            steps.add(FlowStep(nextId(), StepRole.LOGIC, "Condition", "IF_CONDITION", parts = listOf(
                SentencePart(false, value = "If"),
                SentencePart(true, "cond", "Time", listOf("Time", "Battery %", "Charging", "Clipboard")),
                SentencePart(true, "op", "is after", listOf("is after", "is before", "is below", "is above", "contains")),
                SentencePart(true, "val", "23:00", listOf("21:00", "22:00", "23:00", "20%"))
            )))
        } else if (lower.contains("battery") && (lower.contains("low") || lower.contains("kam") || lower.contains("below"))) {
            steps.add(FlowStep(nextId(), StepRole.LOGIC, "Condition", "IF_CONDITION", parts = listOf(
                SentencePart(false, value = "If"),
                SentencePart(true, "cond", "Battery %", listOf("Time", "Battery %", "Charging", "Clipboard")),
                SentencePart(true, "op", "is below", listOf("is below", "is above", "is after", "is before")),
                SentencePart(true, "val", "20%", listOf("15%", "20%", "30%", "80%"))
            )))
        }

        // Device Actions
        if (lower.contains("torch") || lower.contains("flash") || lower.contains("light")) {
            val mode = when {
                lower.contains("off") || lower.contains("band") -> "Turn OFF"
                lower.contains("on") || lower.contains("chalu") || lower.contains("jala") -> "Turn ON"
                else -> "Toggle"
            }
            steps.add(FlowStep(nextId(), StepRole.ACTION, "Flashlight", "FLASHLIGHT", parts = listOf(
                SentencePart(false, value = "Flashlight"),
                SentencePart(true, "mode", mode, listOf("Toggle", "Turn ON", "Turn OFF"))
            )))
        }

        if (lower.contains("vibrate") || lower.contains("haptic") || lower.contains("buzz")) {
            steps.add(FlowStep(nextId(), StepRole.ACTION, "Vibrate", "VIBRATE", parts = listOf(
                SentencePart(false, value = "Vibrate"),
                SentencePart(true, "pattern", "Double Pulse", listOf("Short Tap", "Double Pulse", "Long Buzz", "SOS"))
            )))
        }

        if (lower.contains("volume") || lower.contains("awaz") || lower.contains("study")) {
            val pct = Regex("(\\d{1,3})\\s*%").find(lower)?.groupValues?.get(1)?.let { "$it%" }
                ?: if (lower.contains("mute") || lower.contains("0")) "0%" else "15%"
            steps.add(FlowStep(nextId(), StepRole.ACTION, "Volume", "SET_VOLUME", parts = listOf(
                SentencePart(false, value = "Set"),
                SentencePart(true, "prop", "Media Volume", listOf("Media Volume", "Ring Volume", "Alarm Volume")),
                SentencePart(false, value = "to"),
                SentencePart(true, "lvl", pct, listOf("0%", "15%", "30%", "50%", "80%", "100%"))
            )))
        }

        if (lower.contains("silent") || lower.contains("mute")) {
            steps.add(FlowStep(nextId(), StepRole.ACTION, "Ringer", "SET_RINGER_MODE", parts = listOf(
                SentencePart(false, value = "Set ringer to"),
                SentencePart(true, "mode", "Vibrate", listOf("Silent", "Vibrate", "Normal"))
            )))
        }

        if (lower.contains("next") || lower.contains("pause") || lower.contains("music") || lower.contains("song")) {
            val cmd = if (lower.contains("next")) "Next Track" else "Play / Pause"
            steps.add(FlowStep(nextId(), StepRole.ACTION, "Media", "MEDIA_CONTROL", parts = listOf(
                SentencePart(false, value = "Media"),
                SentencePart(true, "cmd", cmd, listOf("Play / Pause", "Next Track", "Previous Track"))
            )))
        }

        if (lower.contains("otp")) {
            steps.add(FlowStep(nextId(), StepRole.LOGIC, "Extract", "REGEX_EXTRACT", parts = listOf(
                SentencePart(false, value = "Extract"),
                SentencePart(true, "pattern", "OTP Code", listOf("OTP Code", "₹ Amount", "URL", "Phone Number", "Email")),
                SentencePart(false, value = "from"),
                SentencePart(true, "source", "[Clipboard]", listOf("[Clipboard]", "[Notification]", "[SharedText]"))
            )))
            steps.add(FlowStep(nextId(), StepRole.ACTION, "Clipboard", "COPY_CLIPBOARD", parts = listOf(
                SentencePart(false, value = "Copy"),
                SentencePart(true, "text", "[Extracted]", freeText = true)
            )))
        }

        if (lower.contains("wifi") || lower.contains("wi-fi") || lower.contains("bluetooth")) {
            val panel = if (lower.contains("bluetooth")) "Bluetooth" else "Wi-Fi"
            steps.add(FlowStep(nextId(), StepRole.ACTION, "Settings", "OPEN_SETTINGS", parts = listOf(
                SentencePart(false, value = "Open"),
                SentencePart(true, "panel", panel, listOf("Wi-Fi", "Bluetooth", "Display", "Battery", "Sound")),
                SentencePart(false, value = "panel")
            )))
        }

        if (lower.contains("api") || lower.contains("http") || lower.contains("ip")) {
            steps.add(FlowStep(nextId(), StepRole.WEB, "HTTP API", "HTTP_REQUEST", parts = listOf(
                SentencePart(true, "method", "GET", listOf("GET", "POST")),
                SentencePart(true, "url", "https://api.ipify.org?format=json", freeText = true)
            )))
        }

        if (lower.contains("notif") || lower.contains("alert") || lower.contains("remind")) {
            steps.add(FlowStep(nextId(), StepRole.ACTION, "Notify", "SHOW_NOTIFICATION", parts = listOf(
                SentencePart(false, value = "Notify"),
                SentencePart(true, "title", "FlowTap Alert", freeText = true),
                SentencePart(false, value = ":"),
                SentencePart(true, "body", "Battery [Battery %] • [Time]", freeText = true)
            )))
        }

        if (lower.contains("speak") || lower.contains("bol") || lower.contains("say")) {
            steps.add(FlowStep(nextId(), StepRole.ACTION, "Speak", "SPEAK_TEXT", parts = listOf(
                SentencePart(false, value = "Speak"),
                SentencePart(true, "msg", "Battery is [Battery %]", freeText = true)
            )))
        }

        if (steps.isEmpty()) {
            steps.add(FlowStep(nextId(), StepRole.ACTION, "Toast", "SHOW_TOAST", parts = listOf(
                SentencePart(false, value = "Show toast"),
                SentencePart(true, "msg", prompt.trim(), freeText = true)
            )))
        }
        return steps
    }
}
