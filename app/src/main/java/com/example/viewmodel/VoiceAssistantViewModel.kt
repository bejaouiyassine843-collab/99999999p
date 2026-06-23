package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.database.Message
import com.example.data.database.Session
import com.example.data.repository.AssistantRepository
import com.example.voice.SpeechRecognizerHelper
import com.example.voice.TextToSpeechHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class VoiceAssistantViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: AssistantRepository
    private var ttsHelper: TextToSpeechHelper? = null
    private var speechHelper: SpeechRecognizerHelper? = null

    // State flows
    val allSessions: StateFlow<List<Session>>
    
    private val _activeSession = MutableStateFlow<Session?>(null)
    val activeSession: StateFlow<Session?> = _activeSession.asStateFlow()

    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages: StateFlow<List<Message>> = _messages.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _rmsDb = MutableStateFlow(0f)
    val rmsDb: StateFlow<Float> = _rmsDb.asStateFlow()

    private val _handsFreeMode = MutableStateFlow(false)
    val handsFreeMode: StateFlow<Boolean> = _handsFreeMode.asStateFlow()

    private val _customApiKey = MutableStateFlow("")
    val customApiKey: StateFlow<String> = _customApiKey.asStateFlow()

    private val _pitch = MutableStateFlow(1.0f)
    val pitch: StateFlow<Float> = _pitch.asStateFlow()

    private val _speed = MutableStateFlow(1.0f)
    val speed: StateFlow<Float> = _speed.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var messagesCollectJob: Job? = null

    init {
        val database = AppDatabase.getDatabase(application)
        repository = AssistantRepository(database.assistantDao())

        // Load all sessions
        allSessions = repository.allSessions
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList()
            )

        // Monitor sessions to auto-create or select the first session
        viewModelScope.launch {
            allSessions.collectLatest { sessions ->
                if (sessions.isEmpty()) {
                    // Create default first session
                    val id = repository.createSession("محادثة جديدة")
                    val newSession = Session(id = id.toInt(), title = "محادثة جديدة")
                    _activeSession.value = newSession
                } else if (_activeSession.value == null) {
                    // Select the most recent session
                    selectSession(sessions.first())
                }
            }
        }

        // Initialize TTS & Speech helpers
        setupVoiceServices()
    }

    private fun setupVoiceServices() {
        ttsHelper = TextToSpeechHelper(
            context = getApplication(),
            onStart = { _isSpeaking.value = true },
            onDone = {
                _isSpeaking.value = false
                // Hands-free mode: Auto trigger listening after speaking is done
                if (_handsFreeMode.value) {
                    viewModelScope.launch {
                        delay(600) // slight pause for natural flow
                        startListening()
                    }
                }
            },
            onError = { err ->
                _isSpeaking.value = false
                _errorMessage.value = err
            }
        )

        speechHelper = SpeechRecognizerHelper(
            context = getApplication(),
            onReady = {
                _isRecording.value = true
                _rmsDb.value = 0f
            },
            onBeginning = {
                // User started speaking
            },
            onRmsChangedCallback = { db ->
                _rmsDb.value = db
            },
            onResults = { result ->
                _isRecording.value = false
                _rmsDb.value = 0f
                sendPrompt(result)
            },
            onError = { err ->
                _isRecording.value = false
                _rmsDb.value = 0f
                _errorMessage.value = err
                // Hands-free mode retry if silence/timeout occurred
                if (_handsFreeMode.value) {
                    viewModelScope.launch {
                        delay(2000)
                        if (_handsFreeMode.value && !_isSpeaking.value && !_isRecording.value) {
                            startListening()
                        }
                    }
                }
            },
            onEndOfSpeech = {
                _isRecording.value = false
            }
        )
    }

    fun selectSession(session: Session) {
        _activeSession.value = session
        // Collect messages for selected session
        messagesCollectJob?.cancel()
        messagesCollectJob = viewModelScope.launch {
            repository.getMessagesForSession(session.id).collect { msgs ->
                _messages.value = msgs
            }
        }
    }

    fun startNewSession(persona: String = "default") {
        viewModelScope.launch {
            val title = when (persona) {
                "translator" -> "ترجمة فورية"
                "therapist" -> "استشارة ومساندة"
                "coder" -> "برمجة وتقنية"
                else -> "محادثة جديدة"
            }
            val id = repository.createSession(title, persona)
            val newSession = Session(id = id.toInt(), title = title, persona = persona)
            _activeSession.value = newSession
            selectSession(newSession)
        }
    }

    fun deleteSession(sessionId: Int) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
            if (_activeSession.value?.id == sessionId) {
                _activeSession.value = null
            }
        }
    }

    fun clearErrorMessage() {
        _errorMessage.value = null
    }

    fun setHandsFreeMode(enabled: Boolean) {
        _handsFreeMode.value = enabled
        if (enabled && !_isRecording.value && !_isSpeaking.value && !_isGenerating.value) {
            startListening()
        } else if (!enabled) {
            stopListening()
        }
    }

    fun updateApiKey(key: String) {
        _customApiKey.value = key
    }

    fun updateVoiceSettings(speed: Float, pitch: Float) {
        _speed.value = speed
        _pitch.value = pitch
        ttsHelper?.setSpeed(speed)
        ttsHelper?.setPitch(pitch)
    }

    fun setPersona(persona: String) {
        val currentSession = _activeSession.value ?: return
        viewModelScope.launch {
            val updated = currentSession.copy(persona = persona)
            repository.updateSession(updated)
            _activeSession.value = updated
        }
    }

    fun startListening() {
        ttsHelper?.stop() // stop speaking if we start listening
        _isSpeaking.value = false
        speechHelper?.startListening()
    }

    fun stopListening() {
        speechHelper?.stopListening()
    }

    fun cancelListening() {
        speechHelper?.cancel()
    }

    fun stopSpeaking() {
        ttsHelper?.stop()
        _isSpeaking.value = false
    }

    fun sendPrompt(prompt: String) {
        if (prompt.trim().isEmpty()) return
        val currentSession = _activeSession.value ?: return

        viewModelScope.launch {
            // 1. Insert user message to Room
            val userMsg = Message(sessionId = currentSession.id, sender = "user", text = prompt)
            repository.insertMessage(userMsg)

            // If session title is still default, update it using first prompt words
            if (currentSession.title == "محادثة جديدة" || currentSession.title == "ترجمة فورية" || currentSession.title == "استشارة ومساندة" || currentSession.title == "برمجة وتقنية") {
                val shortTitle = if (prompt.length > 20) prompt.take(18) + "..." else prompt
                val updatedSession = currentSession.copy(title = shortTitle)
                repository.updateSession(updatedSession)
                _activeSession.value = updatedSession
            }

            // 2. Start Gemini API Loading State
            _isGenerating.value = true

            // Send request to repository
            val result = repository.generateResponse(
                sessionId = currentSession.id,
                latestPrompt = prompt,
                history = _messages.value,
                persona = currentSession.persona,
                customApiKey = _customApiKey.value
            )

            _isGenerating.value = false

            result.fold(
                onSuccess = { responseText ->
                    // 3. Insert assistant message to Room
                    val assistantMsg = Message(sessionId = currentSession.id, sender = "assistant", text = responseText)
                    repository.insertMessage(assistantMsg)

                    // 4. Speak response
                    ttsHelper?.speak(responseText)
                },
                onFailure = { error ->
                    if (error.message == "API_KEY_MISSING") {
                        _errorMessage.value = "مفتاح API الخاص بـ Gemini غير مهيأ. يرجى إضافته في شاشة الإعدادات لتفعيل الخدمة."
                    } else {
                        _errorMessage.value = "فشل الاتصال: ${error.localizedMessage ?: "حدث خطأ غير معروف"}"
                    }
                }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        speechHelper?.destroy()
        ttsHelper?.shutdown()
    }
}
