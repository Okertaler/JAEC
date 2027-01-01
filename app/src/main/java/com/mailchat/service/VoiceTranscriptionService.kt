package com.mailchat.service

import android.content.Context
import com.mailchat.data.model.Attachment
import com.mailchat.data.model.Message
import com.mailchat.util.AttachmentUtils
import com.mailchat.util.EmailStatusText
import com.mailchat.util.SettingsUtils
import kotlinx.coroutines.CancellationException

/** Optional AI transcription and translation for incoming audio messages. */
object VoiceTranscriptionService {
    suspend fun process(
        context: Context,
        message: Message,
        attachments: List<Attachment>
    ): Message {
        if (!SettingsUtils.getAiEnabled(context) || !SettingsUtils.isVoiceTranscriptionEnabled(context) ||
            message.transcription.isNotBlank()
        ) return message
        val audio = attachments.firstOrNull { attachment ->
            attachment.mimeType.startsWith("audio/", ignoreCase = true) ||
                attachment.fileName.substringAfterLast('.', "").lowercase() in setOf("m4a", "mp3", "wav", "ogg", "aac", "amr")
        } ?: return message
        val file = AttachmentUtils.resolveFile(context, audio) ?: return message
        return try {
            val language = SettingsUtils.getTranslationLanguage(context)
            val onDevice = SettingsUtils.getAiProvider(context) == SettingsUtils.AI_PROVIDER_ON_DEVICE
            val rawTranscript = if (onDevice) {
                // On-device provider: use ML Kit's local file recognizer. Never silently send
                // the recording to a cloud provider when this provider is selected.
                com.mailchat.ai.OnDeviceSpeechService.transcribeFile(file, language).trim()
            } else {
                com.mailchat.util.AiEngine.configureAndInitialize(context)
                // The API transcription path also performs the requested translation.
                com.mailchat.ai.GeminiService.transcribeAudio(file, language).trim()
            }
            if (rawTranscript.isBlank()) return message
            val transcript = if (onDevice) {
                // Speech recognition produces the source-language text. Translate it separately;
                // no additional AI summary is generated for a voice message.
                try {
                    com.mailchat.util.AiEngine.configureAndInitialize(context)
                    com.mailchat.ai.GeminiService.translate(rawTranscript, language).trim()
                        .ifBlank { rawTranscript }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    com.mailchat.ai.AppLogger.log(
                        context,
                        "Voice translation failed for '${message.subject.take(40)}': ${e.javaClass.simpleName}"
                    )
                    rawTranscript
                }
            } else rawTranscript
            val quotedTranscript = EmailStatusText.quotedTranscription(transcript)
            message.copy(
                // A voice-only email has no text body. Keep any existing textual body intact.
                body = if (message.body.isBlank()) quotedTranscript else message.body,
                bodyFull = if (message.bodyFull.isBlank()) quotedTranscript else message.bodyFull,
                transcription = transcript,
                transcriptionLanguage = language,
                // Voice messages use the quoted transcript itself, not an AI summary.
                summary = "",
                summaryLanguage = ""
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Do not invent a transcript or replace the audio message with an error placeholder.
            com.mailchat.ai.AppLogger.log(
                context,
                "Voice transcription failed for '${message.subject.take(40)}': ${e.javaClass.simpleName}: ${e.message}"
            )
            message
        }
    }
}
