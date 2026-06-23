package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale

class TextToSpeechHelper(
    private val context: Context,
    private val onStart: () -> Unit,
    private val onDone: () -> Unit,
    private val onError: (String) -> Unit
) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private var pitch = 1.0f
    private var speed = 1.0f

    init {
        tts = TextToSpeech(context, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale("ar"))
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                Log.e("TTS", "Arabic is not supported on this device.")
                // Try fallback to system default
                tts?.setLanguage(Locale.getDefault())
                onError("اللغة العربية غير مدعومة بالكامل بمحرك النطق الخاص بجهازك، تم استخدام لغة النظام التلقائية.")
            }
            isInitialized = true
            setupCallbacks()
            applyParameters()
        } else {
            Log.e("TTS", "Initialization failed.")
            onError("فشل تهيئة محرك تحويل النص إلى كلام (TTS).")
        }
    }

    private fun setupCallbacks() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                onStart()
            }

            override fun onDone(utteranceId: String?) {
                onDone()
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                onError("خطأ في نطق النص")
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                onError("حدث خطأ أثناء قراءة النص صوتياً.")
            }
        })
    }

    fun speak(text: String) {
        if (!isInitialized) {
            Log.e("TTS", "TTS not initialized yet.")
            return
        }
        stop()
        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "GeminiVoiceMessage")
        }
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, "GeminiVoiceMessage")
    }

    fun stop() {
        tts?.stop()
    }

    fun setPitch(pitch: Float) {
        this.pitch = pitch
        applyParameters()
    }

    fun setSpeed(speed: Float) {
        this.speed = speed
        applyParameters()
    }

    private fun applyParameters() {
        if (isInitialized) {
            tts?.setPitch(pitch)
            tts?.setSpeechRate(speed)
        }
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
    }
}

class SpeechRecognizerHelper(
    private val context: Context,
    private val onReady: () -> Unit,
    private val onBeginning: () -> Unit,
    private val onRmsChangedCallback: (Float) -> Unit,
    private val onResults: (String) -> Unit,
    private val onError: (String) -> Unit,
    private val onEndOfSpeech: () -> Unit
) {

    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false

    init {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
            setupListener()
        } else {
            onError("ميزة التعرف على الكلام غير متوفرة في هذا الجهاز.")
        }
    }

    private fun setupListener() {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                onReady()
            }

            override fun onBeginningOfSpeech() {
                onBeginning()
            }

            override fun onRmsChanged(rmsdB: Float) {
                // rmsdB typically varies from -2 to 10+ depending on input volume
                // Normalize it slightly for the UI sound waves
                onRmsChangedCallback(rmsdB)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                isListening = false
                onEndOfSpeech()
            }

            override fun onError(error: Int) {
                isListening = false
                val message = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "خطأ في تسجيل الصوت"
                    SpeechRecognizer.ERROR_CLIENT -> "خطأ في الاتصال بالخدمة"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "صلاحية الميكروفون غير متوفرة"
                    SpeechRecognizer.ERROR_NETWORK -> "خطأ في الشبكة"
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "انتهت مهلة اتصال الشبكة"
                    SpeechRecognizer.ERROR_NO_MATCH -> "لم أتمكن من فهم الكلام، يرجى المحاولة مجدداً"
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "محرك التعرف على الكلام مشغول"
                    SpeechRecognizer.ERROR_SERVER -> "خطأ في الخادم"
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "انتهت المهلة، لم يتم اكتشاف أي نطق"
                    else -> "حدث خطأ غير معروف في التعرف على الصوت"
                }
                onError(message)
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    onResults(matches[0])
                } else {
                    onError("لم يتم التعرف على أي كلمات.")
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {}

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
    }

    fun startListening() {
        if (isListening) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar")
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, "ar")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        speechRecognizer?.startListening(intent)
    }

    fun stopListening() {
        speechRecognizer?.stopListening()
        isListening = false
    }

    fun cancel() {
        speechRecognizer?.cancel()
        isListening = false
    }

    fun destroy() {
        speechRecognizer?.destroy()
    }
}
