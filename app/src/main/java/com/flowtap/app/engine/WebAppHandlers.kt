package com.flowtap.app.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.File
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object WebAppHandlers {
    private val prettyJson = Json { ignoreUnknownKeys = true; prettyPrint = true }

    fun normalizeWhatsAppPhone(input: String): String {
        val rawPhone = input.replace(Regex("[^0-9+]"), "")
        return when {
            rawPhone.startsWith("+") -> rawPhone.removePrefix("+")
            rawPhone.length == 11 && rawPhone.startsWith("0") -> "91${rawPhone.drop(1)}"
            rawPhone.length == 10 -> "91$rawPhone"
            else -> rawPhone
        }
    }

    fun buildWhatsAppUri(normalizedPhone: String, message: String): String? {
        if (normalizedPhone.length < 7) return null
        val rawMsg = message.trim()
        return if (rawMsg.isBlank()) {
            "https://wa.me/$normalizedPhone"
        } else {
            "https://wa.me/$normalizedPhone?text=${URLEncoder.encode(rawMsg, "UTF-8")}"
        }
    }

    private fun launch(context: Context, intent: Intent): Boolean = runCatching {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    suspend fun handle(
        context: Context,
        type: String,
        pill: (String) -> String,
        vars: MutableMap<String, String>
    ): Pair<Boolean, String>? {
        return when (type) {
            // ================= SETTINGS PANELS =================
            "OPEN_WIFI_PANEL" -> {
                val i = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent(Settings.Panel.ACTION_WIFI)
                else Intent(Settings.ACTION_WIFI_SETTINGS)
                val ok = launch(context, i)
                ok to if (ok) "Opened Wi-Fi panel" else "Failed to open Wi-Fi panel"
            }
            "OPEN_INTERNET_PANEL" -> {
                val i = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                else Intent(Settings.ACTION_WIRELESS_SETTINGS)
                val ok = launch(context, i)
                ok to "Opened Internet panel"
            }
            "OPEN_VOLUME_PANEL" -> {
                val i = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent(Settings.Panel.ACTION_VOLUME)
                else Intent(Settings.ACTION_SOUND_SETTINGS)
                val ok = launch(context, i)
                ok to "Opened Volume panel"
            }
            "OPEN_BLUETOOTH_SETTINGS" -> launch(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) to "Opened Bluetooth settings"
            "OPEN_HOTSPOT_SETTINGS" -> launch(context, Intent(Settings.ACTION_WIRELESS_SETTINGS)) to "Opened Wireless/Hotspot settings"
            "OPEN_AIRPLANE_SETTINGS" -> launch(context, Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)) to "Opened Airplane Mode settings"
            "OPEN_BATTERY_SAVER" -> launch(context, Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)) to "Opened Battery Saver settings"
            "OPEN_DND_SETTINGS" -> launch(context, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) to "Opened DND settings"
            "OPEN_DISPLAY_SETTINGS" -> launch(context, Intent(Settings.ACTION_DISPLAY_SETTINGS)) to "Opened Display settings"
            "OPEN_SOUND_SETTINGS" -> launch(context, Intent(Settings.ACTION_SOUND_SETTINGS)) to "Opened Sound settings"
            "OPEN_APP_SETTINGS" -> {
                val app = pill("app")
                val pkg = if (app.equals("FlowTap", true)) context.packageName
                else ShortcutEngine.APP_PACKAGES.entries.firstOrNull { it.key.equals(app, true) }?.value ?: context.packageName
                val ok = launch(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null)))
                ok to "Opened App Info for $app"
            }

            // ================= ALARMS, TIMERS & CALENDAR =================
            "SET_ALARM" -> {
                val timeStr = pill("time").trim()
                val hour = timeStr.substringBefore(":").toIntOrNull()?.coerceIn(0, 23) ?: 7
                val min = timeStr.substringAfter(":", "0").toIntOrNull()?.coerceIn(0, 59) ?: 0
                val lbl = pill("lbl").ifBlank { "FlowTap Alarm" }
                val i = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                    putExtra(AlarmClock.EXTRA_HOUR, hour)
                    putExtra(AlarmClock.EXTRA_MINUTES, min)
                    putExtra(AlarmClock.EXTRA_MESSAGE, lbl)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                }
                val ok = launch(context, i)
                ok to if (ok) "Alarm set for %02d:%02d ($lbl)".format(hour, min) else "No Clock app found"
            }
            "SET_TIMER", "POMODORO_TIMER" -> {
                val mins = pill("mins").replace(Regex("[^0-9]"), "").toIntOrNull()?.coerceIn(1, 360) ?: 25
                val lbl = pill("lbl").ifBlank { "Focus Session ($mins min)" }
                val i = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                    putExtra(AlarmClock.EXTRA_LENGTH, mins * 60)
                    putExtra(AlarmClock.EXTRA_MESSAGE, lbl)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                }
                val ok = launch(context, i)
                ok to if (ok) "Started $mins-min timer ($lbl)" else "No Clock app found"
            }
            "SHOW_ALARMS" -> launch(context, Intent(AlarmClock.ACTION_SHOW_ALARMS)) to "Opened Clock Alarms"
            "CREATE_CALENDAR_EVENT" -> {
                val title = pill("title").ifBlank { "FlowTap Event" }
                val loc = pill("loc")
                val i = Intent(Intent.ACTION_INSERT).apply {
                    data = CalendarContract.Events.CONTENT_URI
                    putExtra(CalendarContract.Events.TITLE, title)
                    putExtra(CalendarContract.Events.EVENT_LOCATION, loc)
                }
                val ok = launch(context, i)
                ok to if (ok) "Opened Calendar for '$title'" else "No Calendar app found"
            }

            // ================= APPS & COMMUNICATION =================
            "LAUNCH_APP" -> {
                val appName = pill("app").trim()
                val pkg = ShortcutEngine.APP_PACKAGES.entries.firstOrNull { it.key.equals(appName, true) }?.value ?: appName
                val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                if (launchIntent != null) {
                    launch(context, launchIntent)
                    true to "Launched $appName"
                } else {
                    false to "App not installed: $appName"
                }
            }
            "WHATSAPP_CHAT" -> {
                val normalized = normalizeWhatsAppPhone(pill("phone"))
                val uriStr = buildWhatsAppUri(normalized, pill("msg"))
                if (uriStr == null) {
                    false to "No WhatsApp number entered — WhatsApp not opened"
                } else {
                    val ok = launch(context, Intent(Intent.ACTION_VIEW, Uri.parse(uriStr)))
                    ok to if (ok) "Opened WhatsApp for $normalized" else "Could not open WhatsApp"
                }
            }
            "COMPOSE_SMS" -> {
                val phone = pill("phone").replace(Regex("[^0-9+]"), "")
                val i = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")).apply {
                    putExtra("sms_body", pill("msg"))
                }
                val ok = launch(context, i)
                ok to "Opened SMS for $phone"
            }
            "COMPOSE_EMAIL" -> {
                val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${pill("to")}")).apply {
                    putExtra(Intent.EXTRA_SUBJECT, pill("subj"))
                    putExtra(Intent.EXTRA_TEXT, pill("body"))
                }
                val ok = launch(context, i)
                ok to "Opened Email compose"
            }
            "DIAL_NUMBER" -> {
                val phone = pill("phone").replace(Regex("[^0-9+*#]"), "")
                val ok = launch(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                ok to "Opened Dialer ($phone)"
            }
            "OPEN_MAPS_NAV" -> {
                val place = URLEncoder.encode(pill("place"), "UTF-8")
                val ok = launch(context, Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$place")))
                ok to "Opened Maps for ${pill("place")}"
            }
            "OPEN_URL" -> {
                val url = pill("url").trim()
                val ok = launch(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                ok to if (ok) "Opened $url" else "Invalid URL: $url"
            }
            "WEB_SEARCH" -> {
                val q = URLEncoder.encode(pill("q"), "UTF-8")
                val url = when (pill("engine")) {
                    "YouTube" -> "https://www.youtube.com/results?search_query=$q"
                    "Amazon India" -> "https://www.amazon.in/s?k=$q"
                    "Wikipedia" -> "https://en.wikipedia.org/wiki/Special:Search?search=$q"
                    else -> "https://www.google.com/search?q=$q"
                }
                val ok = launch(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                ok to "Searched ${pill("engine")} for ${pill("q")}"
            }
            "SHARE_TEXT" -> {
                val send = Intent(Intent.ACTION_SEND).apply {
                    setType("text/plain")
                    putExtra(Intent.EXTRA_TEXT, pill("text"))
                }
                launch(context, Intent.createChooser(send, "Share via FlowTap"))
                true to "Opened Android Share Sheet"
            }
            "UPI_PAY_LINK" -> {
                val pa = URLEncoder.encode(pill("pa").trim(), "UTF-8")
                val amt = pill("amt").replace(Regex("[^0-9.]"), "")
                val ok = launch(context, Intent(Intent.ACTION_VIEW, Uri.parse("upi://pay?pa=$pa&am=$amt&cu=INR")))
                ok to if (ok) "Launched UPI pay (₹$amt)" else "No UPI app installed"
            }
            "OPEN_CAMERA" -> {
                val action = if (pill("mode").contains("Video", true)) MediaStore.INTENT_ACTION_VIDEO_CAMERA
                else MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA
                val ok = launch(context, Intent(action))
                ok to "Opened Camera (${pill("mode")})"
            }
            "OPEN_PLAY_STORE" -> {
                val q = URLEncoder.encode(pill("q"), "UTF-8")
                val ok = launch(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/search?q=$q&c=apps")))
                ok to "Opened Play Store search"
            }

            // ================= WEB APIs, JSON & LOCAL FILES =================
            "HTTP_REQUEST", "HTTP_GET" -> {
                val method = pill("method").ifBlank { "GET" }.uppercase()
                val urlStr = pill("url").trim()
                val (code, body) = httpCall(method, urlStr, pill("body"))
                vars["[HttpCode]"] = code.toString()
                vars["[HttpBody]"] = body
                vars["[Result]"] = body
                (code in 200..299) to "$method $code → ${body.take(65)}"
            }
            "JSON_EXTRACT" -> {
                val keyPath = pill("key").trim()
                val raw = pill("source").ifBlank { vars["[HttpBody]"].orEmpty() }
                val extracted = extractJsonPath(raw, keyPath)
                if (extracted != null) {
                    vars["[Extracted]"] = extracted
                    vars["[Result]"] = extracted
                    true to "$keyPath → $extracted"
                } else {
                    false to "JSON key '$keyPath' not found"
                }
            }
            "JSON_PRETTY" -> {
                val raw = pill("source").ifBlank { vars["[HttpBody]"].orEmpty() }
                val formatted = runCatching {
                    val el = prettyJson.parseToJsonElement(raw)
                    prettyJson.encodeToString(el)
                }.getOrNull()
                if (formatted != null) {
                    vars["[Result]"] = formatted
                    true to "Formatted JSON (${formatted.length} chars)"
                } else false to "Invalid JSON input"
            }
            "CHECK_WEBSITE" -> {
                val urlStr = pill("url").trim().let { if (it.startsWith("http")) it else "https://$it" }
                val t0 = System.currentTimeMillis()
                val (code, _) = httpCall("GET", urlStr, "")
                val ms = System.currentTimeMillis() - t0
                val out = if (code in 200..399) "UP • HTTP $code (${ms}ms)" else "DOWN / Error ($code, ${ms}ms)"
                vars["[HttpCode]"] = code.toString()
                vars["[Result]"] = out
                (code in 200..399) to "$urlStr → $out"
            }
            "FETCH_PUBLIC_IP" -> {
                val (code, body) = httpCall("GET", "https://api.ipify.org?format=json", "")
                val ip = extractJsonPath(body, "ip") ?: body.trim()
                vars["[Result]"] = ip
                (code in 200..299) to "Public IP: $ip"
            }
            "FETCH_WEATHER" -> {
                val city = URLEncoder.encode(pill("city").ifBlank { "Jaipur" }, "UTF-8")
                val (code, body) = httpCall("GET", "https://wttr.in/$city?format=3", "")
                val clean = body.trim()
                vars["[Result]"] = clean
                (code in 200..299) to clean
            }
            "FETCH_FX_INR" -> {
                val (code, body) = httpCall("GET", "https://open.er-api.com/v6/latest/USD", "")
                val inr = extractJsonPath(body, "rates.INR")
                if (code in 200..299 && inr != null) {
                    val out = "1 USD = ₹$inr INR"
                    vars["[Result]"] = out
                    true to out
                } else {
                    false to "Could not fetch live FX rate"
                }
            }
            "SAVE_NOTE_FILE" -> {
                val dir = File(context.filesDir, "flowtap_notes").apply { mkdirs() }
                val safeName = pill("file").replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "notes.txt" }
                val file = File(dir, safeName)
                val text = pill("text")
                if (pill("mode").contains("Overwrite", true)) file.writeText(text)
                else file.appendText("$text\n")
                true to "Saved to $safeName"
            }
            "READ_NOTE_FILE" -> {
                val dir = File(context.filesDir, "flowtap_notes")
                val safeName = pill("file").replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "notes.txt" }
                val file = File(dir, safeName)
                if (file.exists()) {
                    val content = file.readText().trim()
                    vars["[Result]"] = content
                    true to "Read $safeName (${content.length} chars)"
                } else false to "File '$safeName' not found"
            }
            "LIST_NOTE_FILES" -> {
                val dir = File(context.filesDir, "flowtap_notes")
                val files = dir.listFiles()?.map { "${it.name} (${it.length()}B)" }.orEmpty()
                val out = if (files.isEmpty()) "No notes saved yet" else files.joinToString("\n")
                vars["[Result]"] = out
                true to out
            }

            else -> null
        }
    }

    private suspend fun httpCall(method: String, urlStr: String, bodyPayload: String): Pair<Int, String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = 7000
                    readTimeout = 7000
                    setRequestProperty("User-Agent", "FlowTap-Android/3.0")
                    if (method == "POST" || method == "PUT") {
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json")
                        OutputStreamWriter(outputStream).use { it.write(bodyPayload.ifBlank { "{}" }) }
                    }
                }
                val status = conn.responseCode
                val stream = if (status in 200..299) conn.inputStream else conn.errorStream
                val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty().take(3000)
                conn.disconnect()
                status to text
            }.getOrElse { -1 to (it.message ?: "Network error") }
        }

    private fun extractJsonPath(raw: String, path: String): String? = runCatching {
        var current: JsonElement? = prettyJson.parseToJsonElement(raw)
        for (segment in path.split('.')) {
            current = when (val el = current) {
                is JsonObject -> el[segment]
                is JsonArray -> segment.toIntOrNull()?.let { el.getOrNull(it) }
                else -> null
            }
        }
        when (val finalEl = current) {
            is JsonPrimitive -> finalEl.contentOrNull
            null -> null
            else -> finalEl.toString()
        }
    }.getOrNull()
}
