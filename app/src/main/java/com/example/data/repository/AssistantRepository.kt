package com.example.data.repository

import com.example.BuildConfig
import com.example.data.database.AssistantDao
import com.example.data.database.Message
import com.example.data.database.Session
import com.example.data.network.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class AssistantRepository(private val dao: AssistantDao) {

    val allSessions: Flow<List<Session>> = dao.getAllSessions()

    fun getMessagesForSession(sessionId: Int): Flow<List<Message>> {
        return dao.getMessagesForSession(sessionId)
    }

    suspend fun createSession(title: String, persona: String = "default"): Long = withContext(Dispatchers.IO) {
        dao.insertSession(Session(title = title, persona = persona))
    }

    suspend fun insertMessage(message: Message) = withContext(Dispatchers.IO) {
        dao.insertMessage(message)
    }

    suspend fun deleteSession(sessionId: Int) = withContext(Dispatchers.IO) {
        dao.deleteSessionById(sessionId)
    }

    suspend fun updateSession(session: Session) = withContext(Dispatchers.IO) {
        dao.updateSession(session)
    }

    suspend fun clearAllHistory() = withContext(Dispatchers.IO) {
        dao.clearAllSessions()
    }

    /**
     * Sends the prompt together with the context history of the current session to Gemini API.
     */
    suspend fun generateResponse(
        sessionId: Int,
        latestPrompt: String,
        history: List<Message>,
        persona: String,
        customApiKey: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = if (!customApiKey.isNullOrBlank()) customApiKey else BuildConfig.GEMINI_API_KEY
        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext Result.failure(Exception("API_KEY_MISSING"))
        }

        // 1. Choose System Instruction based on active persona
        val systemInstructionText = when (persona) {
            "translator" -> "أنت مترجم فوري فائق السرعة والدقة. ترجم النصوص بأسلوب موجز وصوت مسموع، أو اشرح المفاهيم اللغوية بوضوح وإيجاز لخدمة مستمع بالصوت باللغة العربية."
            "therapist" -> "أنت مستشار نفسي مرشد وداعم دافئ يعتني بالصحة النفسية بأسلوب متفهم ومطمئن وودود باللغة العربية. استمع للمستخدم وتحدث برقة وبإيجاز دون تقديم تشخيصات طبية معقدة."
            "coder" -> "أنت خبير تقني ومبرمج ذكي تشرح المفاهيم التقنية والبرمجية باختصار شديد وسهولة تناسب الاستماع الصوتي التلقائي باللغة العربية."
            else -> "أنت مساعد صوتي ذكي ودود ولطيف يدعى 'صوتِك'. أجب دائماً باللغة العربية بأسلوب واضح ومختصر ومناسب جداً للقراءة والإنصات الصوتي عبر ميزة تحويل النص إلى كلام (TTS). تجنب الرموز التعبيرية والجداول قدر الإمكان."
        }

        // 2. Build the contents array using history (user vs model)
        // Keep the last 15 messages to prevent exceeding context windows and maintain speed
        val contentList = mutableListOf<Content>()
        val recentHistory = history.takeLast(14)
        for (msg in recentHistory) {
            val role = if (msg.sender == "user") "user" else "model"
            contentList.add(Content(role = role, parts = listOf(Part(text = msg.text))))
        }

        // Add the latest prompt
        contentList.add(Content(role = "user", parts = listOf(Part(text = latestPrompt))))

        val request = GenerateContentRequest(
            contents = contentList,
            systemInstruction = Content(parts = listOf(Part(text = systemInstructionText))),
            generationConfig = GenerationConfig(
                temperature = 0.7f,
                maxOutputTokens = 800
            )
        )

        try {
            val response = RetrofitClient.service.generateContent(apiKey, request)
            val replyText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
            if (replyText != null) {
                Result.success(replyText)
            } else {
                Result.failure(Exception("استجابة فارغة من خوادم الذكاء الاصطناعي."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
