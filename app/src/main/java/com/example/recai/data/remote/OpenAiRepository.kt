package com.example.recai.data.remote

import android.content.Context
import com.example.recai.R
import com.example.recai.data.local.preferences.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.inject.Inject

class OpenAiRepository @Inject constructor(
    private val openAiApi: OpenAiApi,
    private val settingsRepository: SettingsRepository,
    @param:ApplicationContext private val context: Context
) {

    suspend fun transcribeFile(file: File): Result<String> = withContext(Dispatchers.IO) {
        try {
            val apiKey = settingsRepository.getOpenAiApiKey()
            if (apiKey.isNullOrBlank()) {
                return@withContext Result.failure(ApiException(context.getString(R.string.error_no_api_key)))
            }
            if (!file.exists()) {
                return@withContext Result.failure(ApiException(context.getString(R.string.error_file_missing)))
            }
            // Whisper odrzuca pliki powyzej 25 MB. Bez tej kontroli uzytkownik
            // czekal na dlugi upload, zeby dostac nieczytelny blad HTTP 413.
            if (file.length() > MAX_UPLOAD_BYTES) {
                return@withContext Result.failure(ApiException(context.getString(R.string.error_file_too_large)))
            }
            ensureActive()

            val requestFile = file.asRequestBody(WAV_MEDIA_TYPE.toMediaTypeOrNull())
            val filePart = MultipartBody.Part.createFormData("file", "audio.wav", requestFile)
            val plainText = "text/plain".toMediaTypeOrNull()

            val response = openAiApi.transcribeAudio(
                authHeader = "Bearer $apiKey",
                file = filePart,
                model = TRANSCRIPTION_MODEL.toRequestBody(plainText),
                language = settingsRepository.getLanguage().toRequestBody(plainText),
                responseFormat = "json".toRequestBody(plainText)
            )
            Result.success(response.text)
        } catch (e: CancellationException) {
            // Musi polecieć dalej, inaczej anulowanie coroutine jest polykane
            // i UI zostaje w stanie "przetwarzanie" na zawsze.
            throw e
        } catch (e: Exception) {
            Result.failure(ApiException(mapErrorMessage(e)))
        }
    }

    suspend fun generateSummary(transcription: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val apiKey = settingsRepository.getOpenAiApiKey()
            if (apiKey.isNullOrBlank()) {
                return@withContext Result.failure(ApiException(context.getString(R.string.error_no_api_key)))
            }
            ensureActive()

            val isEnglish = settingsRepository.getLanguage() == "en"
            val request = ChatRequest(
                model = settingsRepository.getAiModel(),
                messages = listOf(
                    ChatMessage(role = "system", content = systemPrompt(isEnglish)),
                    ChatMessage(role = "user", content = userPrompt(isEnglish, transcription))
                )
            )

            val response = openAiApi.createChatCompletion(
                authHeader = "Bearer $apiKey",
                request = request
            )
            val summary = response.choices.firstOrNull()?.message?.content
            if (summary.isNullOrBlank()) {
                Result.failure(ApiException(context.getString(R.string.error_unknown)))
            } else {
                Result.success(summary)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(ApiException(mapErrorMessage(e)))
        }
    }

    /**
     * Tlumaczy wyjatek na komunikat zrozumialy dla uzytkownika.
     *
     * Wczesniej zwracano wylacznie nazwe klasy wyjatku ("Transcription failed:
     * HttpException"), wiec nie dalo sie odroznic zlego klucza API od braku
     * internetu. Komunikaty celowo nie zawieraja tresci odpowiedzi serwera,
     * zeby nie wyciekl fragment klucza ani transkrypcji.
     */
    private fun mapErrorMessage(e: Exception): String = when (e) {
        is HttpException -> when (e.code()) {
            401, 403 -> context.getString(R.string.error_invalid_api_key)
            413 -> context.getString(R.string.error_file_too_large)
            429 -> context.getString(R.string.error_rate_limit)
            in 500..599 -> context.getString(R.string.error_server, e.code())
            else -> context.getString(R.string.error_server, e.code())
        }
        is SocketTimeoutException -> context.getString(R.string.error_timeout)
        is UnknownHostException -> context.getString(R.string.error_network)
        is IOException -> context.getString(R.string.error_network)
        else -> context.getString(R.string.error_unknown)
    }

    private fun systemPrompt(isEnglish: Boolean): String = if (isEnglish) {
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

    private fun userPrompt(isEnglish: Boolean, transcription: String): String = if (isEnglish) {
        "Here is the full dictaphone transcription to summarize:\n$transcription"
    } else {
        // Wczesniej ten prompt byl zawsze po polsku, nawet przy wybranym
        // jezyku angielskim, co mieszalo jezyki w odpowiedzi modelu.
        "Oto pełna transkrypcja z dyktafonu do podsumowania:\n$transcription"
    }

    companion object {
        private const val TRANSCRIPTION_MODEL = "whisper-1"
        private const val WAV_MEDIA_TYPE = "audio/wav"

        /** Limit Whisper API to 25 MB. */
        const val MAX_UPLOAD_BYTES = 25L * 1024 * 1024
    }
}

/** Blad z gotowym, zlokalizowanym komunikatem dla warstwy prezentacji. */
class ApiException(message: String) : Exception(message)
