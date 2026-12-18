package com.simpleelektrocad.app.ai

import android.app.Application
import android.content.Context
import android.net.Uri
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.prompt.Candidate
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import com.simpleelektrocad.app.Photos
import com.simpleelektrocad.core.ai.CompactAi
import com.simpleelektrocad.core.model.Project
import com.simpleelektrocad.core.rules.Finding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Nano app: Gemini Nano on the phone through ML Kit GenAI (Android AICore); no key, no internet for requests. */
object Engines {
    fun create(app: Application, apiKey: () -> String): AiEngine = NanoEngine()
}

private class NanoEngine : AiEngine {
    override val name = "Gemini Nano"
    override val needsKey = false
    private val _status = MutableStateFlow(EngineStatus(ready = false, text = "Проверяю, есть ли Gemini Nano на этом телефоне…"))
    override val status: StateFlow<EngineStatus> = _status

    private val model: GenerativeModel by lazy { Generation.getClient() }
    private var downloadJob: Job? = null

    override fun refresh(scope: CoroutineScope) {
        if (downloadJob?.isActive == true) return
        scope.launch {
            _status.value = try {
                when (model.checkStatus()) {
                    FeatureStatus.AVAILABLE -> EngineStatus(ready = true, text = "Gemini Nano готова: работает на телефоне, без ключа и без интернета.")
                    FeatureStatus.DOWNLOADABLE -> EngineStatus(ready = false, canDownload = true,
                        text = "Модель Gemini Nano нужно один раз скачать на телефон (Wi-Fi, около 1–2 ГБ, загружает система Android).")
                    FeatureStatus.DOWNLOADING -> EngineStatus(ready = false, downloading = true, text = "Модель скачивается системой…")
                    else -> unsupported()
                }
            } catch (e: Exception) {
                unsupported(e.message)
            }
        }
    }

    private fun unsupported(detail: String? = null) = EngineStatus(
        ready = false,
        text = "Gemini Nano недоступна на этом телефоне. Она есть только на части новых моделей (например, Pixel 9/10, " +
            "Galaxy S25/S26) с включённым AICore. Офлайн-сборка из текста, проверка и расчёты работают без неё." +
            (detail?.let { "\n($it)" } ?: ""),
    )

    override fun download(scope: CoroutineScope) {
        if (downloadJob?.isActive == true) return
        downloadJob = scope.launch {
            var total = 0L
            _status.value = EngineStatus(ready = false, downloading = true, text = "Скачивание модели…")
            try {
                model.download().collect { s ->
                    _status.value = when (s) {
                        is DownloadStatus.DownloadStarted -> { total = s.bytesToDownload; EngineStatus(false, "Скачивание модели…", downloading = true, progress = 0f) }
                        is DownloadStatus.DownloadProgress -> EngineStatus(false, "Скачивание модели… ${s.totalBytesDownloaded / 1_000_000} МБ" +
                            (if (total > 0) " из ${total / 1_000_000} МБ" else ""), downloading = true,
                            progress = if (total > 0) (s.totalBytesDownloaded.toFloat() / total).coerceIn(0f, 1f) else null)
                        is DownloadStatus.DownloadCompleted -> EngineStatus(ready = true, text = "Gemini Nano скачана и готова.")
                        is DownloadStatus.DownloadFailed -> EngineStatus(false, "Не удалось скачать модель: ${s.e.message}", canDownload = true)
                        else -> _status.value
                    }
                }
            } catch (e: Exception) {
                _status.value = EngineStatus(false, "Не удалось скачать модель: ${e.message}", canDownload = true)
            }
        }
    }

    private suspend fun ensureReady() {
        val st = try { model.checkStatus() } catch (e: Exception) { throw IllegalStateException(unsupported(e.message).text) }
        when (st) {
            FeatureStatus.AVAILABLE -> Unit
            FeatureStatus.DOWNLOADABLE -> throw IllegalStateException("Сначала скачайте модель Gemini Nano (кнопка в начале экрана).")
            FeatureStatus.DOWNLOADING -> throw IllegalStateException("Модель ещё скачивается, попробуйте позже.")
            else -> throw IllegalStateException(unsupported().text)
        }
    }

    /** Runs one request; the model runs only while the app is in the foreground. */
    private suspend fun run(prompt: String, image: android.graphics.Bitmap? = null, temperature: Float = 0.2f): String {
        ensureReady()
        val request = if (image != null) generateContentRequest(ImagePart(image), TextPart(prompt)) {
            this.temperature = temperature; topK = 16; candidateCount = 1
        } else generateContentRequest(TextPart(prompt)) {
            this.temperature = temperature; topK = 16; candidateCount = 1
        }
        val response = try {
            model.generateContent(request)
        } catch (e: GenAiException) {
            throw IllegalStateException("Gemini Nano: ${e.message ?: "ошибка ${e.errorCode}"}. Приложение должно быть на экране во время запроса.", e)
        }
        val c = response.candidates.firstOrNull() ?: throw IllegalStateException("Gemini Nano не дала ответа.")
        val text = c.text.orEmpty().trim()
        if (text.isEmpty()) throw IllegalStateException("Gemini Nano вернула пустой ответ.")
        if (c.finishReason == Candidate.FinishReason.MAX_TOKENS) return "$text\n"
        return text
    }

    override suspend fun design(description: String): CompactAi.Design =
        CompactAi.parseDesign(run(CompactAi.designPrompt(description)))

    override suspend fun readPhoto(context: Context, uri: Uri, hint: String): CompactAi.PhotoResult {
        val bmp = withContext(Dispatchers.IO) { Photos.toBitmap(context, uri, maxSide = 1024) }
        return CompactAi.parsePhoto(run(CompactAi.photoPrompt(hint), bmp, temperature = 0.1f))
    }

    override suspend fun review(project: Project, findings: List<Finding>, question: String): String =
        run(CompactAi.reviewPrompt(project, findings, question), temperature = 0.3f)
}
