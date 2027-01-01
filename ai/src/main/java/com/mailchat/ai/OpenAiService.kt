package com.mailchat.ai

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object OpenAiService {

    private var logContext: Context? = null

    fun setContext(context: Context) {
        logContext = context
    }

    private fun log(msg: String) {
        logContext?.let { AppLogger.log(it, msg) }
    }

    suspend fun chat(
        endpoint: String,
        apiKey: String,
        model: String,
        prompt: String,
        systemPrompt: String = "",
        allowLocalHttp: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        try {
            val result = executeChat(endpoint, apiKey, model, prompt, systemPrompt, null, allowLocalHttp)
            log("Result received")
            result
        } catch (e: Exception) {
            // Do not log response bodies, prompts, API keys, or exception messages that may
            // contain a user-supplied URL or server data.
            log("FAILED: ${e.javaClass.simpleName}")
            throw e
        }
    }

    /**
     * Multimodal chat (vision): sends an image (base64, JPEG/PNG) together with a text prompt.
     * [imageBase64] must NOT include the data-URL prefix.
     */
    suspend fun chatWithImage(
        endpoint: String,
        apiKey: String,
        model: String,
        prompt: String,
        imageBase64: String,
        systemPrompt: String = "",
        allowLocalHttp: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        try {
            val result = executeChat(endpoint, apiKey, model, prompt, systemPrompt, imageBase64, allowLocalHttp)
            log("Result received")
            result
        } catch (e: Exception) {
            log("FAILED: ${e.javaClass.simpleName}")
            throw e
        }
    }

    /** Transcribes an audio file through an OpenAI-compatible audio transcription endpoint. */
    suspend fun transcribeAudio(
        endpoint: String,
        apiKey: String,
        model: String,
        audioFile: java.io.File,
        allowLocalHttp: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        try {
            val trimmedEndpoint = endpoint.trim().trimEnd('/')
            val trimmedModel = model.trim()
            val trimmedKey = apiKey.trim()
            require(trimmedModel.isNotBlank()) { "Audio model is not configured" }
            if (trimmedKey.any { it == '\r' || it == '\n' }) {
                throw IllegalArgumentException("Invalid API key")
            }
            val requestUri = NetworkSecurity.validateHttpUrl(
                "$trimmedEndpoint/audio/transcriptions",
                allowLocalHttp
            ) ?: throw IllegalArgumentException("Invalid or insecure AI endpoint")
            val boundary = "----MailchatAudio-${System.nanoTime()}"
            val mimeType = java.net.URLConnection.guessContentTypeFromName(audioFile.name)
                ?.takeIf { it.startsWith("audio/") } ?: "application/octet-stream"
            val safeFileName = audioFile.name.replace(Regex("[\\r\\n\"]"), "_")
            val body = java.io.ByteArrayOutputStream().use { output ->
                fun field(name: String, value: String) {
                    output.write(
                        "--$boundary\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$value\r\n"
                            .toByteArray(Charsets.UTF_8)
                    )
                }
                field("model", trimmedModel)
                field("response_format", "json")
                output.write(
                    ("--$boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"$safeFileName\"\r\n" +
                        "Content-Type: $mimeType\r\n\r\n").toByteArray(Charsets.UTF_8)
                )
                output.write(audioFile.readBytes())
                output.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
                output.toByteArray()
            }
            val headers = mutableMapOf(
                "Accept" to "application/json",
                "Content-Type" to "multipart/form-data; boundary=$boundary"
            )
            if (trimmedKey.isNotBlank()) headers["Authorization"] = "Bearer $trimmedKey"
            log("Request: ${NetworkSecurity.logSafeUrl(requestUri)}")
            val response = HttpTransport.execute(
                uri = requestUri,
                method = "POST",
                headers = headers,
                body = body,
                allowLocalHttp = allowLocalHttp,
                connectTimeoutMs = 60000,
                readTimeoutMs = 180000,
                maxResponseBytes = 10 * 1024 * 1024
            )
            log("Response code: ${response.statusCode}")
            if (response.statusCode != 200) throw Exception("HTTP ${response.statusCode}")
            val json = JSONObject(String(response.body, Charsets.UTF_8))
            json.optString("text").trim().ifBlank { throw Exception("Empty transcription") }
        } catch (e: Exception) {
            // Never log audio contents, response bodies, API keys or user-specific URLs.
            log("FAILED: ${e.javaClass.simpleName}")
            throw e
        }
    }

    /**
     * Loads the list of available models from an OpenAI-compatible endpoint
     * (GET /models). Returns the model IDs sorted alphabetically. Used by the
     * "Load models" button in the settings so the user can pick a model instead
     * of typing the ID manually.
     */
    suspend fun listModels(
        endpoint: String,
        apiKey: String,
        allowLocalHttp: Boolean = false
    ): List<String> = withContext(Dispatchers.IO) {
        try {
            val trimmedEndpoint = endpoint.trim().trimEnd('/')
            val trimmedKey = apiKey.trim()
            if (trimmedKey.any { it == '\r' || it == '\n' }) {
                throw IllegalArgumentException("Invalid API key")
            }
            val requestUri = NetworkSecurity.validateHttpUrl(
                "$trimmedEndpoint/models",
                allowLocalHttp
            ) ?: throw IllegalArgumentException("Invalid or insecure AI endpoint")

            val headers = mutableMapOf("Accept" to "application/json")
            if (trimmedKey.isNotBlank()) headers["Authorization"] = "Bearer $trimmedKey"

            log("Request: ${NetworkSecurity.logSafeUrl(requestUri)}")
            val response = HttpTransport.execute(
                uri = requestUri,
                method = "GET",
                headers = headers,
                body = null,
                allowLocalHttp = allowLocalHttp,
                connectTimeoutMs = 30000,
                readTimeoutMs = 60000,
                maxResponseBytes = 5 * 1024 * 1024
            )
            log("Response code: ${response.statusCode}")
            if (response.statusCode != 200) throw Exception("HTTP ${response.statusCode}")

            val json = JSONObject(String(response.body, Charsets.UTF_8))
            val data = json.optJSONArray("data") ?: JSONArray()
            val models = mutableListOf<String>()
            for (i in 0 until data.length()) {
                val id = data.optJSONObject(i)?.optString("id").orEmpty()
                if (id.isNotBlank()) models.add(id)
            }
            models.sort()
            log("Loaded ${models.size} models")
            models
        } catch (e: Exception) {
            // Do not log response bodies or exception messages that may contain server data.
            log("FAILED: ${e.javaClass.simpleName}")
            throw e
        }
    }

    private fun executeChat(
        endpoint: String,
        apiKey: String,
        model: String,
        prompt: String,
        systemPrompt: String,
        imageBase64: String?,
        allowLocalHttp: Boolean
    ): String {
        val trimmedModel = model.trim()
        val trimmedEndpoint = endpoint.trim().trimEnd('/')
        val trimmedKey = apiKey.trim()
        if (trimmedKey.any { it == '\r' || it == '\n' }) {
            throw IllegalArgumentException("Invalid API key")
        }
        val requestUri = NetworkSecurity.validateHttpUrl(
            "$trimmedEndpoint/chat/completions",
            allowLocalHttp
        ) ?: throw IllegalArgumentException("Invalid or insecure AI endpoint")

        val messages = JSONArray()
        if (systemPrompt.isNotBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", systemPrompt))
        }
        if (imageBase64 == null) {
            messages.put(JSONObject().put("role", "user").put("content", prompt))
        } else {
            val contentParts = JSONArray()
            contentParts.put(JSONObject().put("type", "text").put("text", prompt))
            contentParts.put(
                JSONObject().put("type", "image_url").put(
                    "image_url",
                    JSONObject().put("url", "data:image/jpeg;base64,$imageBase64")
                )
            )
            messages.put(JSONObject().put("role", "user").put("content", contentParts))
        }
        val body = JSONObject()
            .put("model", trimmedModel)
            .put("messages", messages)
            .put("max_tokens", 2048)
            .put("temperature", 0.7)
            .toString()
            .toByteArray(Charsets.UTF_8)
        val headers = mutableMapOf(
            "Accept" to "application/json",
            "Content-Type" to "application/json; charset=utf-8"
        )
        if (trimmedKey.isNotBlank()) headers["Authorization"] = "Bearer $trimmedKey"

        log("Request: ${NetworkSecurity.logSafeUrl(requestUri)}")
        val response = HttpTransport.execute(
            uri = requestUri,
            method = "POST",
            headers = headers,
            body = body,
            allowLocalHttp = allowLocalHttp,
            connectTimeoutMs = 60000,
            readTimeoutMs = 180000,
            maxResponseBytes = 10 * 1024 * 1024
        )
        log("Response code: ${response.statusCode}")
        if (response.statusCode != 200) throw Exception("HTTP ${response.statusCode}")

        val json = JSONObject(String(response.body, Charsets.UTF_8))
        val choices = json.getJSONArray("choices")
        if (choices.length() == 0) return ""
        return choices.getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
            .trim()
    }
}
