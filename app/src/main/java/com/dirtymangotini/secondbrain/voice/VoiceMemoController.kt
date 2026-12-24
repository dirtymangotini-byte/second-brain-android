package com.dirtymangotini.secondbrain.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi
import com.dirtymangotini.secondbrain.domain.VoiceText

/**
 * On-device speech recognition for voice memos. It never creates a network recognizer:
 * if on-device speech is missing (or the phone is older than Android 12), it reports a
 * plain message and the user types instead.
 */
class VoiceMemoController(private val context: Context) : RecognitionListener {

    private var recognizer: SpeechRecognizer? = null

    var onText: ((String) -> Unit)? = null
    var onStatus: ((String) -> Unit)? = null

    var listening: Boolean = false
        private set

    /** True only when Android reports an on-device recognition service and API 31+ is present. */
    val isAvailable: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)

    fun start() {
        if (listening) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            onStatus?.invoke("On-device speech needs Android 12 or newer. Type instead. No cloud speech is used.")
            return
        }
        if (!isAvailable) {
            onStatus?.invoke("On-device speech is not available on this phone. Type instead. No cloud speech is used.")
            return
        }
        runCatching { startOnDevice() }.onFailure {
            listening = false
            onStatus?.invoke("On-device speech could not start. Type instead. No cloud speech was used.")
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun startOnDevice() {
        val engine = recognizer ?: SpeechRecognizer.createOnDeviceSpeechRecognizer(context).also {
            recognizer = it
        }
        engine.setRecognitionListener(this)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        listening = true
        onStatus?.invoke("Listening… Tap Voice memo again to stop.")
        engine.startListening(intent)
    }

    /** Stops listening without cancelling the result that may already be on its way. */
    fun stop() {
        if (!listening) return
        runCatching { recognizer?.stopListening() }
        listening = false
        onStatus?.invoke("Stopped. You can type or tap Voice memo again.")
    }

    fun destroy() {
        listening = false
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    override fun onReadyForSpeech(params: Bundle?) {
        onStatus?.invoke("Listening… Tap Voice memo again to stop.")
    }

    override fun onBeginningOfSpeech() = Unit

    override fun onRmsChanged(rmsdB: Float) = Unit

    override fun onBufferReceived(buffer: ByteArray?) = Unit

    override fun onEndOfSpeech() = Unit

    override fun onError(error: Int) {
        listening = false
        onStatus?.invoke(VoiceText.messageForError(error))
    }

    override fun onResults(results: Bundle?) {
        listening = false
        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.firstOrNull()
            ?.trim()
            .orEmpty()
        if (text.isEmpty()) {
            onStatus?.invoke("No speech was recognised. Tap Voice memo and try again, or type instead.")
        } else {
            onText?.invoke(text)
            onStatus?.invoke("Voice text added. Edit it before saving if you need to.")
        }
    }

    override fun onPartialResults(partialResults: Bundle?) = Unit

    override fun onEvent(eventType: Int, params: Bundle?) = Unit
}
