package com.mailchat.ai

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.audio.AudioSource
import com.google.mlkit.genai.speechrecognition.SpeechRecognition
import com.google.mlkit.genai.speechrecognition.SpeechRecognizer
import com.google.mlkit.genai.speechrecognition.SpeechRecognizerOptions
import com.google.mlkit.genai.speechrecognition.SpeechRecognizerResponse
import com.google.mlkit.genai.speechrecognition.speechRecognizerOptions
import com.google.mlkit.genai.speechrecognition.speechRecognizerRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * On-device speech recognition for recorded audio files.
 *
 * This is deliberately separate from the Prompt API: that API currently exposes text/image
 * parts, while ML Kit's Speech Recognition API accepts AudioSource.fromFile().
 */
object OnDeviceSpeechService {
    private val mutex = Mutex()

    suspend fun transcribeFile(audioFile: File, language: String): String = withContext(Dispatchers.IO) {
        require(audioFile.isFile && audioFile.canRead()) { "Audio file is not readable" }
        val locale = localeForLanguage(language)
        val failures = mutableListOf<String>()
        // Basic works on more devices (API 31+). Advanced is tried as a fallback for languages
        // or devices where the basic model is not available.
        val modes = listOf(
            SpeechRecognizerOptions.Mode.MODE_BASIC to "basic",
            SpeechRecognizerOptions.Mode.MODE_ADVANCED to "advanced"
        )
        for ((mode, modeName) in modes) {
            val recognizer = try {
                SpeechRecognition.getClient(
                    speechRecognizerOptions {
                        this.locale = locale
                        preferredMode = mode
                    }
                )
            } catch (e: Exception) {
                failures += "$modeName: ${e.javaClass.simpleName}"
                continue
            }
            try {
                if (!ensureReady(recognizer)) {
                    failures += "$modeName: model unavailable"
                    continue
                }
                return@withContext mutex.withLock {
                    recognize(recognizer, audioFile)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failures += "$modeName: ${e.javaClass.simpleName}"
            } finally {
                try { recognizer.close() } catch (_: Exception) {}
            }
        }
        throw IllegalStateException(
            "On-device speech recognition is unavailable for this device/language (${failures.joinToString(", ")})"
        )
    }

    private suspend fun ensureReady(recognizer: SpeechRecognizer): Boolean {
        return when (recognizer.checkStatus()) {
            FeatureStatus.AVAILABLE -> true
            FeatureStatus.DOWNLOADABLE -> {
                val result = recognizer.download().first {
                    it is DownloadStatus.DownloadCompleted || it is DownloadStatus.DownloadFailed
                }
                result is DownloadStatus.DownloadCompleted
            }
            else -> false
        }
    }

    private suspend fun recognize(recognizer: SpeechRecognizer, audioFile: File): String {
        val segments = mutableListOf<String>()
        AudioSource.fromFile(audioFile).use { source ->
            val request = speechRecognizerRequest { audioSource = source }
            recognizer.startRecognition(request).collect { response ->
                when (response) {
                    is SpeechRecognizerResponse.FinalTextResponse -> {
                        if (response.text.isNotBlank()) segments += response.text.trim()
                    }
                    is SpeechRecognizerResponse.ErrorResponse -> throw response.e
                    else -> Unit
                }
            }
        }
        return segments.joinToString(" ").trim()
    }

    private fun localeForLanguage(language: String): Locale = when (language.lowercase()) {
        "de" -> Locale.GERMANY
        "en" -> Locale.US
        "es" -> Locale("es", "ES")
        "it" -> Locale.ITALY
        "fr" -> Locale.FRANCE
        "ru" -> Locale("ru", "RU")
        "ko" -> Locale("ko", "KR")
        "ja" -> Locale.JAPAN
        "zh" -> Locale.forLanguageTag("cmn-Hans-CN")
        "hi" -> Locale("hi", "IN")
        "ar" -> Locale("ar", "SA")
        "sv" -> Locale("sv", "SE")
        "da" -> Locale("da", "DK")
        "no" -> Locale.forLanguageTag("nb-NO")
        else -> Locale.getDefault()
    }
}
