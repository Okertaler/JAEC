package com.mailchat.ai

import android.graphics.Bitmap
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.ModelPreference
import com.google.mlkit.genai.prompt.ModelReleaseStage
import com.google.mlkit.genai.prompt.SystemInstruction
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import com.google.mlkit.genai.prompt.generationConfig
import com.google.mlkit.genai.prompt.modelConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Access to Android's AICore system service via the ML Kit GenAI Prompt API.
 *
 * AICore runs Gemma 4 (E2B/E4B) directly on the device NPU, fully system-managed:
 * no model download, no QNN libraries in the APK, and significantly lower power draw
 * than an in-app LiteRT-LM engine. This is the same path the Google AI Edge Gallery
 * uses for its "Gemma 4 (Gemini Nano via AICore)" models.
 *
 * Availability:
 *  - The Gemma 4 preview track requires the AICore Developer Preview (enrolled devices).
 *  - On other AICore-supported devices the stable Gemini Nano track is used as a fallback.
 *  - When neither is available, [isAvailable] returns false and the caller falls back
 *    to the LiteRT-LM engine (GPU).
 *
 * Note: AICore enforces a per-app inference quota and a small context window
 * (~4k tokens, input + output combined). Callers must cap prompts accordingly
 * (see GeminiService.AICORE_CONTEXT_TOKENS).
 */
object AicoreService {

    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var model: GenerativeModel? = null
    private var cachedAvailable: Boolean? = null
    private var cachedTokenLimit: Int = 4_000
    private var activeTrack: String = ""

    /** Human-readable label of the active AICore track (for logs / settings UI). */
    fun getActiveTrack(): String = activeTrack

    /** Total token limit (input + output) reported by AICore, typically ~4000. */
    fun getTokenLimit(): Int = cachedTokenLimit

    /**
     * Checks whether AICore can serve a Gemma 4 (or at least Gemini Nano) model on this
     * device. Tries the Gemma 4 preview track first (E4B "full", then E2B "fast"), then
     * falls back to the stable track. The result is cached.
     */
    suspend fun isAvailable(): Boolean = withContext(Dispatchers.IO) {
        cachedAvailable?.let { return@withContext it }
        val ok = tryProbe(ModelReleaseStage.PREVIEW, ModelPreference.FULL, "preview-full")
            || tryProbe(ModelReleaseStage.PREVIEW, ModelPreference.FAST, "preview-fast")
            || tryProbe(ModelReleaseStage.STABLE, ModelPreference.FULL, "stable")
        cachedAvailable = ok
        ok
    }

    private suspend fun tryProbe(stage: Int, preference: Int, label: String): Boolean {
        return try {
            val m = Generation.getClient(
                generationConfig {
                    modelConfig = modelConfig {
                        releaseStage = stage
                        this.preference = preference
                    }
                }
            )
            // checkStatus() returns an Int; FeatureStatus holds the constants.
            when (m.checkStatus()) {
                FeatureStatus.AVAILABLE -> {
                    // Keep this model instance for inference.
                    model?.close()
                    model = m
                    cachedTokenLimit = try { m.getTokenLimit() } catch (_: Exception) { 4_000 }
                    activeTrack = label
                    true
                }
                FeatureStatus.DOWNLOADABLE -> {
                    // Model not yet on the device: trigger the (system-managed) download
                    // in the background so it is ready next time, but do not block here.
                    scope.launch {
                        try {
                            m.download().collect { /* status updates; system manages the rest */ }
                        } catch (_: Exception) {
                        }
                    }
                    m.close()
                    false
                }
                else -> {
                    m.close()
                    false
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Runs a single generation on AICore. [systemPrompt] may be blank. The prompt is NOT
     * capped here — the caller (GeminiService) is responsible for fitting it into the
     * AICore token limit. Throws on quota / BUSY / safety errors so the caller can fall back.
     */
    suspend fun generate(prompt: String, systemPrompt: String = "", maxOutTokens: Int = 512): String =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val m = model ?: throw IllegalStateException("AICore not initialized")
                val request = if (systemPrompt.isNotBlank()) {
                    generateContentRequest(SystemInstruction(systemPrompt), TextPart(prompt)) {
                        maxOutputTokens = maxOutTokens
                        temperature = 0.7f
                        topK = 40
                    }
                } else {
                    generateContentRequest(TextPart(prompt)) {
                        maxOutputTokens = maxOutTokens
                        temperature = 0.7f
                        topK = 40
                    }
                }
                val response = m.generateContent(request)
                response.candidates.firstOrNull()?.text ?: ""
            }
        }

    /**
     * Runs a single MULTIMODAL generation on AICore: an image plus a text prompt (e.g.
     * handwriting recognition / image description). [systemPrompt] may be blank. Throws on
     * quota / BUSY / safety errors so the caller can fall back to the LiteRT-LM engine.
     */
    suspend fun generateWithImage(
        image: Bitmap,
        prompt: String,
        systemPrompt: String = "",
        maxOutTokens: Int = 512
    ): String =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val m = model ?: throw IllegalStateException("AICore not initialized")
                val request = if (systemPrompt.isNotBlank()) {
                    generateContentRequest(SystemInstruction(systemPrompt), ImagePart(image), TextPart(prompt)) {
                        maxOutputTokens = maxOutTokens
                        temperature = 0.7f
                        topK = 40
                    }
                } else {
                    generateContentRequest(ImagePart(image), TextPart(prompt)) {
                        maxOutputTokens = maxOutTokens
                        temperature = 0.7f
                        topK = 40
                    }
                }
                val response = m.generateContent(request)
                response.candidates.firstOrNull()?.text ?: ""
            }
        }

    /** Warms up the model (loads it into memory) to reduce first-inference latency. */
    suspend fun warmup() = withContext(Dispatchers.IO) {
        try { model?.warmup() } catch (_: Exception) {}
    }

    fun release() {
        try { model?.close() } catch (_: Exception) {}
        model = null
        cachedAvailable = null
        activeTrack = ""
    }
}
