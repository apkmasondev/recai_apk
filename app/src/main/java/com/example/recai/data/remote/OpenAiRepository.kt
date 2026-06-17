package com.example.recai.data.remote

import com.example.recai.data.local.preferences.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import javax.inject.Inject

class OpenAiRepository @Inject constructor(
    private val openAiApi: OpenAiApi,
    private val settingsRepository: SettingsRepository
) {
    suspend fun transcribeFile(file: File): Result<String> = withContext(Dispatchers.IO) {
        try {
            val apiKey = settingsRepository.getOpenAiApiKey()
            if (apiKey.isNullOrBlank()) {
                return@withContext Result.failure(Exception("Brak klucza API w ustawieniach."))
            }
            ensureActive()

            val requestFile = file.asRequestBody("audio/wav".toMediaTypeOrNull())
            val filePart = MultipartBody.Part.createFormData("file", "audio.wav", requestFile)
            val modelPart = "whisper-1".toRequestBody("text/plain".toMediaTypeOrNull())
            val currentLang = settingsRepository.getLanguage()
            val languagePart = currentLang.toRequestBody("text/plain".toMediaTypeOrNull())
            val responseFormatPart = "json".toRequestBody("text/plain".toMediaTypeOrNull())

            val response = openAiApi.transcribeAudio(
                authHeader = "Bearer $apiKey",
                file = filePart,
                model = modelPart,
                language = languagePart,
                responseFormat = responseFormatPart
            )
            Result.success(response.text)
        } catch (e: Exception) {
            Result.failure(Exception("Transcription failed: ${e.javaClass.simpleName}"))
        }
    }

    suspend fun generateSummary(transcription: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val apiKey = settingsRepository.getOpenAiApiKey()
            if (apiKey.isNullOrBlank()) {
                return@withContext Result.failure(Exception("Brak klucza API w ustawieniach."))
            }

            val currentModel = settingsRepository.getAiModel()
            val systemPrompt = if (settingsRepository.getLanguage() == "en") {
                "You are an expert assistant who creates concise and highly useful summaries of voice notes. " +
                "Use the following format:\n" +
                "### Subject: (very short, accurate title)\n" +
                "🎯 **Key points**:\n" +
                "- (most important facts)\n" +
                "✅ **Action items** (only if tasks/agreements emerge from the text, otherwise skip this section):\n" +
                "- (short action items)"
            } else {
                "Jesteś ekspertem-asystentem, który tworzy zwięzłe i niezwykle użyteczne podsumowania notatek głosowych w języku polskim. " +
                "Zastosuj następujący format:\n" +
                "### Temat: (bardzo krótki, celny tytuł)\n" +
                "🎯 **Główne punkty**:\n" +
                "- (najważniejsze fakty)\n" +
                "✅ **Akcje do wykonania** (tylko jeśli z tekstu wynikają jakieś zadania/ustalenia, w przeciwnym razie pomiń tę sekcję):\n" +
                "- (krótkie action items)"
            }

            val request = ChatRequest(
                model = currentModel,
                messages = listOf(
                    ChatMessage(
                        role = "system",
                        content = systemPrompt
                    ),
                    ChatMessage(
                        role = "user",
                        content = "Oto pełna transkrypcja z dyktafonu do podsumowania:\n$transcription"
                    )
                )
            )

            val response = openAiApi.createChatCompletion(
                authHeader = "Bearer $apiKey",
                request = request
            )
            val summaryText = response.choices.firstOrNull()?.message?.content ?: "Brak podsumowania"
            Result.success(summaryText)
        } catch (e: Exception) {
            Result.failure(Exception("Summary generation failed: ${e.javaClass.simpleName}"))
        }
    }
}
