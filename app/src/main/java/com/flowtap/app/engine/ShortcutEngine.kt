package com.flowtap.app.engine

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.view.KeyEvent
import android.widget.Toast
import com.flowtap.app.R
import com.flowtap.app.data.FlowRepository
import com.flowtap.app.model.ExecutionResult
import com.flowtap.app.model.PromptRequest
import com.flowtap.app.model.PromptType
import com.flowtap.app.model.ShortcutFlow
import com.flowtap.app.model.StepTrace
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class ShortcutEngine(private val context: Context) {
    @Volatile
    private var tts: TextToSpeech? = null
    @Volatile
    private var ttsReady = false
    private var ttsInitDeferred: CompletableDeferred<Boolean>? = null

    companion object {
        private const val CHANNEL_ID = "flowtap_alerts"
        private var torchState = false

        val APP_PACKAGES = mapOf(
            "Instagram" to "com.instagram.android",
            "YouTube" to "com.google.android.youtube",
            "WhatsApp" to "com.whatsapp",
            "Chrome" to "com.android.chrome",
            "GPay" to "com.google.android.apps.nbu.paisa.user",
            "PhonePe" to "com.phonepe.app",
            "Paytm" to "net.one97.paytm",
            "Maps" to "com.google.android.apps.maps",
            "Spotify" to "com.spotify.music",
            "Telegram" to "org.telegram.messenger",
            "Gmail" to "com.google.android.gm",
            "Settings" to "com.android.settings"
        )
    }

    init {
        ensureNotificationChannel()
    }

    private suspend fun ensureTtsReady(): Boolean {
        if (ttsReady && tts != null) return true
        val existing = ttsInitDeferred
        if (existing != null) {
            return withTimeoutOrNull(1800L) { existing.await() } ?: false
        }
        val deferred = CompletableDeferred<Boolean>()
        ttsInitDeferred = deferred
        withContext(Dispatchers.Main) {
            runCatching {
                tts = TextToSpeech(context.applicationContext) { status ->
                    val ok = (status == TextToSpeech.SUCCESS)
                    ttsReady = ok
                    if (ok) runCatching { tts?.language = Locale.getDefault() }
                    deferred.complete(ok)
                }
            }.onFailure {
                ttsReady = false
                deferred.complete(false)
            }
        }
        return withTimeoutOrNull(1800L) { deferred.await() } ?: false
    }

    private fun ensureNotificationChannel() {
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(CHANNEL_ID, "FlowTap Automations", NotificationManager.IMPORTANCE_HIGH)
                nm.createNotificationChannel(ch)
            }
        }
    }

    suspend fun runFlow(
        flow: ShortcutFlow,
        sharedText: String = "",
        notificationText: String = "",
        onStepStart: (Int) -> Unit = {},
        onPrompt: (suspend (PromptRequest) -> String?)? = null
    ): ExecutionResult {
        val battery = getBatteryPercent()
        val charging = isCharging()
        val needsClipboard = flow.steps.any { st ->
            st.type == "GET_CLIPBOARD" ||
                st.type == "CLIPBOARD_TRIGGER" ||
                (st.type == "IF_CONDITION" && st.parts.any { it.value.contains("Clipboard", true) }) ||
                st.parts.any { it.value.contains("[Clipboard]") }
        }
        val initialClip = if (needsClipboard) getClipboardText() else ""
        val vars = linkedMapOf(
            "[Battery %]" to "$battery%",
            "[Charging]" to if (charging) "Yes" else "No",
            "[Time]" to SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
            "[Date]" to SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date()),
            "[Clipboard]" to initialClip,
            "[SharedText]" to sharedText,
            "[Notification]" to notificationText,
            "[Input]" to "",
            "[Voice]" to "",
            "[AI]" to "",
            "[Choice]" to "",
            "[Extracted]" to "",
            "[Result]" to "",
            "[HttpCode]" to "",
            "[HttpBody]" to "",
            "[Var]" to "",
            "[Var2]" to ""
        )

        val traces = mutableListOf<StepTrace>()
        var conditionPassed = true
        var lastOutput = "Completed ${flow.steps.size} steps"
        var allSuccess = true

        for ((index, step) in flow.steps.withIndex()) {
            if (step.type == "END_IF") {
                conditionPassed = true
                traces.add(StepTrace(index, step.badge, true, output = "Condition block ended", durationMs = 0))
                continue
            }
            if (step.indent && !conditionPassed) {
                traces.add(StepTrace(index, step.badge, true, skipped = true, output = "Skipped (If was false)", durationMs = 0))
                continue
            }

            onStepStart(index)
            val t0 = System.currentTimeMillis()
            delay(120)

            val pill = { key: String ->
                resolveVars(step.parts.firstOrNull { it.isPill && it.key == key }?.value.orEmpty(), vars)
            }

            var stepOk = true
            var stepOut = "Done"
            var stopNow = false

            // 1. Check Math / Text / DateTime handlers
            val mathTextRes = MathTextHandlers.handle(step.type, pill, vars)
            if (mathTextRes != null) {
                stepOk = mathTextRes.first
                stepOut = mathTextRes.second
            } else {
                // 2. Check Web / App / Settings / Clock / File handlers
                val webAppRes = WebAppHandlers.handle(context, step.type, pill, vars)
                if (webAppRes != null) {
                    stepOk = webAppRes.first
                    stepOut = webAppRes.second
                } else {
                    // 3. Handle Triggers, Interactive Prompts, Hardware & Control Flow
                    when (step.type) {
                        "APP_OPEN", "NOTIFICATION", "SHARE_SHEET", "MANUAL_QUICK", "COMMENT_NOTE" -> {
                            stepOut = "Active (${step.badge})"
                        }
                        "TIME_SCHEDULE" -> {
                            val nowH = SimpleDateFormat("HH", Locale.getDefault()).format(Date()).toIntOrNull() ?: 12
                            val tgtH = pill("val").substringBefore(":").toIntOrNull() ?: 22
                            conditionPassed = if (pill("op").contains("before", true)) nowH < tgtH else nowH >= tgtH
                            stepOut = if (conditionPassed) "Time matched" else "Time condition not met"
                        }
                        "BATTERY_TRIGGER" -> {
                            val thr = pill("val").replace("%", "").toIntOrNull() ?: 20
                            conditionPassed = if (pill("op").contains("above", true)) battery >= thr else battery <= thr
                            stepOut = "Battery $battery% → ${if (conditionPassed) "Matched" else "Not matched"}"
                        }
                        "CHARGER_TRIGGER" -> {
                            val wantConn = pill("state").contains("Conn", true) && !pill("state").contains("Dis", true)
                            conditionPassed = (charging == wantConn)
                            stepOut = "Charging=$charging → ${if (conditionPassed) "Matched" else "Not matched"}"
                        }
                        "WIFI_TRIGGER" -> {
                            val net = getNetworkType()
                            conditionPassed = net.equals(pill("state"), true)
                            stepOut = "Network: $net"
                        }
                        "HEADPHONE_TRIGGER" -> {
                            val connected = isAudioOutputConnected()
                            val want = !pill("state").contains("Dis", true)
                            conditionPassed = (connected == want)
                            stepOut = "External audio: ${if (connected) "Connected" else "Disconnected"}"
                        }
                        "CLIPBOARD_TRIGGER" -> {
                            val kw = pill("kw")
                            conditionPassed = vars["[Clipboard]"].orEmpty().contains(kw, true)
                            stepOut = if (conditionPassed) "Clipboard matched '$kw'" else "Clipboard did not contain '$kw'"
                        }

                        // VOICE & GEMINI AI
                        "VOICE_INPUT" -> {
                            val label = pill("prompt").ifBlank { "Speak now..." }
                            if (onPrompt != null) {
                                val res = onPrompt.invoke(PromptRequest(PromptType.VOICE, label))
                                if (res == null) {
                                    stepOut = "Cancelled by user"
                                    stopNow = true
                                } else {
                                    val spoken = res.trim()
                                    vars["[Voice]"] = spoken
                                    vars["[Input]"] = spoken
                                    vars["[Result]"] = spoken
                                    stepOk = spoken.isNotBlank()
                                    stepOut = if (stepOk) "Voice: \"$spoken\"" else "No voice input"
                                }
                            } else {
                                stepOk = false
                                stepOut = "Prompt unavailable in background"
                                stopNow = true
                            }
                        }
                        "GEMINI_ASK", "GEMINI_SUMMARIZE", "GEMINI_TRANSLATE", "GEMINI_REPLY" -> {
                            val repo = FlowRepository(context)
                            val key = repo.loadGeminiApiKey()
                            val model = repo.loadGeminiModel()
                            val promptText = when (step.type) {
                                "GEMINI_SUMMARIZE" -> "Summarize this concisely in 2-3 short plain lines without markdown:\n" + pill("text")
                                "GEMINI_TRANSLATE" -> "Translate the following into ${pill("lang")} (return only the translation):\n" + pill("text")
                                "GEMINI_REPLY" -> "Write one ${pill("tone")} reply to this message (return only the reply):\n" + pill("text")
                                else -> pill("prompt").ifBlank { vars["[Voice]"].orEmpty().ifBlank { vars["[Input]"].orEmpty() } }
                            }
                            if (promptText.isBlank()) {
                                stepOk = false
                                stepOut = "Empty prompt for Gemini"
                            } else {
                                val (ok, reply) = GeminiClient.ask(key, model, promptText)
                                stepOk = ok
                                if (ok) {
                                    vars["[AI]"] = reply
                                    vars["[Result]"] = reply
                                }
                                stepOut = reply.take(120)
                            }
                        }

                        // INTERACTIVE PROMPTS
                        "ASK_INPUT" -> {
                            val promptTitle = pill("prompt").ifBlank { "Enter value" }
                            val defVal = pill("def")
                            if (onPrompt != null) {
                                val res = onPrompt.invoke(PromptRequest(PromptType.INPUT, promptTitle, defaultValue = defVal))
                                if (res == null) {
                                    stepOut = "Cancelled by user"
                                    stopNow = true
                                } else {
                                    vars["[Input]"] = res
                                    vars["[Result]"] = res
                                    stepOut = "Input: \"$res\""
                                }
                            } else {
                                vars["[Input]"] = defVal
                                vars["[Result]"] = defVal
                                stepOut = "Input: \"$defVal\""
                            }
                        }
                        "CHOOSE_MENU" -> {
                            val opts = pill("opts").split(",").map { it.trim() }.filter { it.isNotEmpty() }
                            if (onPrompt != null) {
                                val res = onPrompt.invoke(PromptRequest(PromptType.MENU, pill("title").ifBlank { "Choose option" }, options = opts))
                                if (res == null) {
                                    stepOut = "Cancelled by user"
                                    stopNow = true
                                } else {
                                    vars["[Choice]"] = res
                                    vars["[Result]"] = res
                                    stepOut = "Selected: $res"
                                }
                            } else {
                                val picked = opts.firstOrNull().orEmpty()
                                vars["[Choice]"] = picked
                                vars["[Result]"] = picked
                                stepOut = "Selected: $picked"
                            }
                        }
                        "SHOW_ALERT", "SHOW_RESULT_CARD" -> {
                            val t = pill("title").ifBlank { flow.title }
                            val m = pill("msg").ifBlank { pill("content").ifBlank { vars["[Result]"].orEmpty() } }
                            onPrompt?.invoke(PromptRequest(PromptType.ALERT, t, message = m))
                            stepOut = "Alert shown: ${m.take(48)}"
                        }
                        "CONFIRM_DIALOG" -> {
                            val ans = onPrompt?.invoke(PromptRequest(PromptType.CONFIRM, pill("title").ifBlank { "Confirm" }, message = pill("msg")))
                            conditionPassed = (ans == "YES")
                            stepOut = if (conditionPassed) "Confirmed YES" else "User tapped NO"
                        }

                        // CONTROL FLOW & VARIABLES
                        "IF_CONDITION", "IF_TIME_AFTER" -> {
                            val cond = pill("cond")
                            val op = pill("op").ifBlank { "is after" }
                            val target = pill("val")
                            conditionPassed = when {
                                cond.contains("Battery", true) -> {
                                    val thr = target.replace("%", "").trim().toIntOrNull() ?: 20
                                    if (op.contains("above", true)) battery >= thr else battery <= thr
                                }
                                cond.contains("Charging", true) -> {
                                    if (target.contains("No", true) || target.contains("Not", true)) !charging else charging
                                }
                                cond.contains("Time", true) -> {
                                    val nowH = SimpleDateFormat("HH", Locale.getDefault()).format(Date()).toIntOrNull() ?: 12
                                    val tgtH = target.substringBefore(":").trim().toIntOrNull() ?: 22
                                    if (op.contains("before", true)) nowH < tgtH else nowH >= tgtH
                                }
                                else -> {
                                    val src = when {
                                        cond.contains("Clipboard", true) -> vars["[Clipboard]"].orEmpty()
                                        cond.contains("Input", true) -> vars["[Input]"].orEmpty()
                                        cond.contains("Result", true) -> vars["[Result]"].orEmpty()
                                        else -> vars["[Var]"].orEmpty()
                                    }
                                    when {
                                        op.contains("not empty", true) -> src.isNotBlank()
                                        op.contains("equals", true) -> src.equals(target, true)
                                        else -> src.contains(target, true)
                                    }
                                }
                            }
                            stepOut = if (conditionPassed) "TRUE → running nested steps" else "FALSE → skipping nested steps"
                        }
                        "WAIT_DELAY" -> {
                            val sec = pill("sec").replace("s", "", true).trim().toLongOrNull()?.coerceIn(1, 60) ?: 2L
                            delay(sec * 1000L)
                            stepOut = "Waited ${sec}s"
                        }
                        "SET_VARIABLE" -> {
                            val slot = pill("slot").ifBlank { "[Var]" }
                            val v = pill("val")
                            vars[slot] = v
                            vars["[Result]"] = v
                            stepOut = "$slot = \"$v\""
                        }
                        "APPEND_VARIABLE" -> {
                            val prev = vars["[Var]"].orEmpty()
                            val v = pill("val")
                            val joined = if (prev.isBlank()) v else "$prev\n$v"
                            vars["[Var]"] = joined
                            vars["[Result]"] = joined
                            stepOut = "Appended to [Var]"
                        }
                        "GET_CLIPBOARD" -> {
                            val clip = getClipboardText()
                            vars["[Clipboard]"] = clip
                            vars["[Result]"] = clip
                            stepOut = "Clipboard: ${clip.take(48)}"
                        }
                        "COPY_CLIPBOARD" -> {
                            val txt = pill("text")
                            withContext(Dispatchers.Main) {
                                runCatching {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("FlowTap", txt))
                                }
                            }
                            vars["[Clipboard]"] = txt
                            stepOut = "Copied: ${txt.take(48)}"
                        }
                        "STOP_SHORTCUT" -> {
                            stepOut = pill("msg").ifBlank { "Stopped" }
                            stopNow = true
                        }
                        "REPEAT_PULSE" -> {
                            val count = pill("count").toIntOrNull()?.coerceIn(1, 5) ?: 3
                            val isBeep = pill("act").contains("Beep", true)
                            repeat(count) {
                                if (isBeep) playTone("Beep") else vibrateDevice("Short Tap")
                                delay(220)
                            }
                            stepOut = "Repeated ${pill("act")} ×$count"
                        }

                        // HARDWARE & DEVICE
                        "FLASHLIGHT" -> {
                            val mode = pill("mode")
                            val targetOn = when {
                                mode.contains("ON", true) -> true
                                mode.contains("OFF", true) -> false
                                else -> !torchState
                            }
                            stepOk = setTorch(targetOn)
                            stepOut = if (stepOk) "Flashlight ${if (targetOn) "ON" else "OFF"}" else "No flash camera found"
                        }
                        "FLASH_BLINK" -> {
                            val times = pill("times").toIntOrNull()?.coerceIn(1, 10) ?: 3
                            repeat(times) {
                                setTorch(true); delay(160)
                                setTorch(false); delay(160)
                            }
                            stepOut = "Blinked torch $times times"
                        }
                        "VIBRATE" -> {
                            vibrateDevice(pill("pattern"))
                            stepOut = "Vibrated (${pill("pattern")})"
                        }
                        "SET_VOLUME" -> {
                            val prop = pill("prop")
                            val pct = pill("lvl").replace("%", "").trim().toIntOrNull()?.coerceIn(0, 100) ?: 30
                            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                            val stream = when {
                                prop.contains("Ring", true) -> AudioManager.STREAM_RING
                                prop.contains("Alarm", true) -> AudioManager.STREAM_ALARM
                                prop.contains("Notif", true) -> AudioManager.STREAM_NOTIFICATION
                                else -> AudioManager.STREAM_MUSIC
                            }
                            val max = audio.getStreamMaxVolume(stream)
                            val targetVol = ((max * pct) / 100.0).roundToInt().coerceIn(0, max)
                            stepOk = runCatching { audio.setStreamVolume(stream, targetVol, 0) }.isSuccess
                            stepOut = if (stepOk) "$prop set to $pct%" else "Grant DND access for $prop"
                        }
                        "ADJUST_VOLUME" -> {
                            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                            val dir = when (pill("dir")) {
                                "Down" -> AudioManager.ADJUST_LOWER
                                "Mute" -> AudioManager.ADJUST_MUTE
                                "Unmute" -> AudioManager.ADJUST_UNMUTE
                                else -> AudioManager.ADJUST_RAISE
                            }
                            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI)
                            stepOut = "Volume: ${pill("dir")}"
                        }
                        "SET_RINGER_MODE" -> {
                            val mode = pill("mode")
                            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                            val target = when {
                                mode.contains("Silent", true) -> AudioManager.RINGER_MODE_SILENT
                                mode.contains("Vibrate", true) -> AudioManager.RINGER_MODE_VIBRATE
                                else -> AudioManager.RINGER_MODE_NORMAL
                            }
                            stepOk = runCatching { audio.ringerMode = target }.isSuccess
                            stepOut = if (stepOk) "Ringer: $mode" else "Grant DND access in Settings"
                        }
                        "MEDIA_CONTROL" -> {
                            val keyCode = when {
                                pill("cmd").contains("Next", true) -> KeyEvent.KEYCODE_MEDIA_NEXT
                                pill("cmd").contains("Prev", true) -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
                                pill("cmd").contains("Stop", true) -> KeyEvent.KEYCODE_MEDIA_STOP
                                else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                            }
                            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
                            audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
                            stepOut = "Media: ${pill("cmd")}"
                        }
                        "SPEAK_TEXT" -> {
                            val msg = pill("msg").trim('"')
                            val rate = when (pill("speed")) {
                                "Slow" -> 0.78f
                                "Fast" -> 1.3f
                                else -> 1.0f
                            }
                            if (msg.isNotBlank() && ensureTtsReady()) {
                                withContext(Dispatchers.Main) {
                                    runCatching {
                                        tts?.setSpeechRate(rate)
                                        tts?.speak(msg, TextToSpeech.QUEUE_FLUSH, null, "ft_${System.currentTimeMillis()}")
                                    }
                                }
                            }
                            stepOut = "Spoke: \"${msg.take(45)}\""
                        }
                        "STOP_SPEAKING" -> {
                            withContext(Dispatchers.Main) {
                                runCatching { tts?.stop() }
                            }
                            stepOut = "Stopped speech"
                        }
                        "PLAY_BEEP" -> {
                            playTone(pill("tone"))
                            stepOut = "Played ${pill("tone")}"
                        }
                        "GET_BATTERY_INFO" -> {
                            val out = "Battery: $battery% • ${if (charging) "Charging" else "Not charging"}"
                            vars["[Result]"] = out
                            stepOut = out
                        }
                        "GET_DEVICE_INFO" -> {
                            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                            val mi = ActivityManager.MemoryInfo()
                            am.getMemoryInfo(mi)
                            val availMb = mi.availMem / (1024 * 1024)
                            val out = "${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} • ${availMb}MB free RAM"
                            vars["[Result]"] = out
                            stepOut = out
                        }
                        "GET_STORAGE_INFO" -> {
                            val stat = StatFs(Environment.getDataDirectory().path)
                            val freeGb = stat.availableBytes / (1024.0 * 1024.0 * 1024.0)
                            val totalGb = stat.totalBytes / (1024.0 * 1024.0 * 1024.0)
                            val out = String.format(Locale.US, "Storage: %.1f GB free / %.1f GB total", freeGb, totalGb)
                            vars["[Result]"] = out
                            stepOut = out
                        }
                        "GET_NETWORK_INFO" -> {
                            val net = getNetworkType()
                            vars["[Result]"] = net
                            stepOut = "Network: $net"
                        }
                        "SHOW_NOTIFICATION" -> {
                            val t = pill("title").ifBlank { flow.title }
                            val b = pill("body").ifBlank { vars["[Result]"].orEmpty().ifBlank { "Done" } }
                            stepOk = postNotification(t, b)
                            stepOut = if (stepOk) "Posted notification: $t" else "Enable Notifications permission"
                        }
                        "SHOW_TOAST" -> {
                            val msg = pill("msg").ifBlank { vars["[Result]"].orEmpty().ifBlank { "Done" } }
                            withContext(Dispatchers.Main) {
                                Toast.makeText(context.applicationContext, msg, Toast.LENGTH_SHORT).show()
                            }
                            stepOut = "Toast: ${msg.take(45)}"
                        }
                    }
                }
            }

            if (!stepOk) allSuccess = false
            lastOutput = stepOut
            traces.add(StepTrace(index, step.badge, stepOk, output = stepOut, durationMs = System.currentTimeMillis() - t0))
            if (stopNow) break
        }

        return ExecutionResult(
            success = allSuccess,
            summary = lastOutput,
            traces = traces,
            variables = vars.filterValues { it.isNotBlank() }
        )
    }

    private fun playTone(kind: String) {
        runCatching {
            val toneType = when {
                kind.contains("Chime", true) -> ToneGenerator.TONE_PROP_ACK
                kind.contains("Alert", true) -> ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD
                kind.contains("Double", true) -> ToneGenerator.TONE_PROP_BEEP2
                else -> ToneGenerator.TONE_PROP_BEEP
            }
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 85)
            tg.startTone(toneType, 220)
        }
    }

    private fun getNetworkType(): String = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return@runCatching "Offline"
        when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
            else -> "Connected"
        }
    }.getOrDefault("Unknown")

    private fun isAudioOutputConnected(): Boolean = runCatching {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
    }.getOrDefault(false)

    private fun setTorch(enable: Boolean): Boolean = runCatching {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = cm.cameraIdList.firstOrNull { cid ->
            val c = cm.getCameraCharacteristics(cid)
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        } ?: cm.cameraIdList.firstOrNull {
            cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return@runCatching false
        cm.setTorchMode(id, enable)
        torchState = enable
        true
    }.getOrDefault(false)

    private fun vibrateDevice(pattern: String) {
        runCatching {
            val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            val effect = when {
                pattern.contains("Double", true) -> VibrationEffect.createWaveform(longArrayOf(0, 70, 90, 70), -1)
                pattern.contains("Triple", true) -> VibrationEffect.createWaveform(longArrayOf(0, 60, 70, 60, 70, 60), -1)
                pattern.contains("Long", true) -> VibrationEffect.createOneShot(450, VibrationEffect.DEFAULT_AMPLITUDE)
                pattern.contains("SOS", true) -> VibrationEffect.createWaveform(longArrayOf(0, 100, 80, 100, 80, 100, 160, 250, 80, 250), -1)
                else -> VibrationEffect.createOneShot(75, VibrationEffect.DEFAULT_AMPLITUDE)
            }
            vibrator.vibrate(effect)
        }
    }

    private fun postNotification(title: String, body: String): Boolean = runCatching {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .build()
        nm.notify((System.currentTimeMillis() % 100000).toInt(), notif)
        true
    }.getOrDefault(false)

    private fun resolveVars(input: String, vars: Map<String, String>): String {
        var out = input
        vars.forEach { (k, v) -> out = out.replace(k, v) }
        return out
    }

    private fun getBatteryPercent(): Int = runCatching {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
    }.getOrDefault(100)

    private fun isCharging(): Boolean = runCatching {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        bm.isCharging
    }.getOrDefault(false)

    private suspend fun getClipboardText(): String = withContext(Dispatchers.Main) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = cm.primaryClip
            if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(context)?.toString().orEmpty() else ""
        }.getOrDefault("")
    }

    fun shutdown() {
        runCatching { ttsInitDeferred?.complete(false) }
        ttsInitDeferred = null
        ttsReady = false
        runCatching { tts?.stop() }
        runCatching { tts?.shutdown() }
        tts = null
    }
}
