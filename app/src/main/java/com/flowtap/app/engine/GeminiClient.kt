package com.flowtap.app.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class GeminiChatTurn(
    val isUser: Boolean,
    val text: String
)

object GeminiClient {
    const val DEFAULT_MODEL = "gemini-3.5-flash-lite"
    val AVAILABLE_MODELS = listOf(
        "gemini-3.5-flash-lite" to "3.5 Flash-Lite (Fast)",
        "gemini-3.8-flash" to "3.8 Flash (Smart)",
        "gemini-helium" to "Gemini Helium"
    )

    fun normalizeModel(model: String): String {
        val clean = model.trim()
        return when {
            clean.isBlank() -> DEFAULT_MODEL
            clean.startsWith("gemini-2.5-pro") -> "gemini-3.8-flash"
            clean.startsWith("gemini-2.5-") -> DEFAULT_MODEL
            clean == "gemini-3.5-flash" -> "gemini-3.6-flash"
            else -> clean
        }
    }

    suspend fun ask(
        apiKey: String,
        model: String = DEFAULT_MODEL,
        prompt: String,
        systemInstruction: String = "You are a concise voice & automation assistant inside an Android shortcuts app. Reply clearly in 1-3 short sentences without markdown symbols."
    ): Pair<Boolean, String> = chat(
        apiKey = apiKey,
        model = model,
        history = listOf(GeminiChatTurn(isUser = true, text = prompt)),
        systemInstruction = systemInstruction,
        expectJson = false
    )

    suspend fun chat(
        apiKey: String,
        model: String = DEFAULT_MODEL,
        history: List<GeminiChatTurn>,
        systemInstruction: String = "",
        expectJson: Boolean = false
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext false to "Gemini API key missing — add it in Settings"
        }
        val cleanTurns = history.filter { it.text.isNotBlank() }
        if (cleanTurns.isEmpty() || !cleanTurns.last().isUser) {
            return@withContext false to "User message required"
        }
        val safeModel = normalizeModel(model)
        runCatching {
            val encodedKey = URLEncoder.encode(cleanKey, "UTF-8")
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent?key=$encodedKey"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 45000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }

            val contentsArr = JSONArray()
            cleanTurns.forEach { turn ->
                contentsArr.put(
                    JSONObject().apply {
                        put("role", if (turn.isUser) "user" else "model")
                        put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
                    }
                )
            }

            val payload = JSONObject().apply {
                if (systemInstruction.isNotBlank()) {
                    put("system_instruction", JSONObject().apply {
                        put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
                    })
                }
                put("contents", contentsArr)
                if (expectJson) {
                    put("generationConfig", JSONObject().apply {
                        put("responseMimeType", "application/json")
                    })
                }
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = if (stream != null) {
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            } else ""
            conn.disconnect()

            if (code !in 200..299) {
                val errMsg = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrDefault("")
                return@runCatching false to (errMsg.ifBlank { "HTTP $code from Gemini API" })
            }

            val root = JSONObject(body)
            val candidates = root.optJSONArray("candidates")
            val firstText = candidates
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                ?.trim()
                .orEmpty()

            if (firstText.isBlank()) {
                false to "Empty response from Gemini"
            } else {
                true to firstText
            }
        }.getOrElse { e ->
            false to "Gemini error: ${e.localizedMessage ?: "Network failed"}"
        }
    }

    suspend fun testConnection(apiKey: String, model: String = DEFAULT_MODEL): Pair<Boolean, String> {
        val (ok, reply) = ask(
            apiKey = apiKey,
            model = model,
            prompt = "Reply with only: Connected",
            systemInstruction = "Reply in 1 word."
        )
        return if (ok) true to "Connected ($model)" else false to reply
    }
}
