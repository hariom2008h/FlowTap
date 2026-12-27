package com.flowtap.app.util

import android.content.Intent
import android.speech.RecognizerIntent
import java.util.Locale

object VoiceHelper {
    fun buildListenIntent(prompt: String): Intent {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, prompt.ifBlank { "Speak now..." })
        return i
    }

    fun extractSpokenText(data: Intent?): String? {
        val matches = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        return matches?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
    }
}
