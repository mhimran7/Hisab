package com.hisabnest.app.ai

import com.hisabnest.app.domain.DecimalText
import com.hisabnest.app.domain.JsonMini
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Friendly failure kinds; the UI maps each to a localized message. */
enum class AiErrorKind {
    NO_KEY, CONSENT_REQUIRED, OFFLINE, TIMEOUT, RATE_LIMITED,
    INVALID_KEY, MODEL_UNAVAILABLE, SERVER, EMPTY_RESPONSE, PARSE_FAILED
}

class AiException(
    val kind: AiErrorKind,
    message: String,
    /** HTTP status from Google, when the failure came from a response. */
    val httpStatus: Int? = null,
    /** Short Google error detail for diagnosis; never contains the key. */
    val detail: String? = null
) : Exception(message) {

    /** One-line diagnostic, e.g. "HTTP 503 UNAVAILABLE: model overloaded". */
    fun diagnostic(): String = listOfNotNull(
        httpStatus?.let { "HTTP $it" },
        detail?.takeIf { it.isNotBlank() }
    ).joinToString(" ").ifBlank { message ?: kind.name }
        // User-facing: never name the provider/model.
        .replace(Regex("(?i)gemini[-a-z0-9.]*"), "AI")
        .replace(Regex("(?i)google"), "AI")
}

/**
 * Kit model-speed options (5.16) mapped to current Gemini models.
 * The user can override the exact model name in AI settings because
 * model names change over time.
 */
object AiModels {
    // Dec 2026: the gemini-2.5 family was rerouted/retired and
    // returns model-not-found; gemini-3.8-flash is the current
    // stable model. No current Pro id is assumed, so Deep/Complex
    // use the same stable model rather than an invented id.
    const val BALANCED = "gemini-3.8-flash"
    const val DEEP = "gemini-3.8-flash"
    const val COMPLEX = "gemini-3.8-flash"

    /** Tried in order when the requested model returns 404. */
    val FALLBACKS = listOf(
        "gemini-3.8-flash",
        "gemini-flash-latest",
        "gemini-3.6-flash",
        "gemini-3.5-flash-lite"
    )

    /**
     * Failures where another model may still succeed: a retired
     * model (404), an overloaded model (500/503 SERVER — seen on
     * device for a plain "hello"), a per-model quota, or an empty
     * reply after thinking consumed the output budget. A bad key
     * or a malformed request fails identically on every model, so
     * those surface immediately.
     */
    fun shouldTryNextModel(kind: AiErrorKind): Boolean = kind in setOf(
        AiErrorKind.MODEL_UNAVAILABLE,
        AiErrorKind.SERVER,
        AiErrorKind.RATE_LIMITED,
        AiErrorKind.EMPTY_RESPONSE,
        // A timed-out model is usually overloaded/slow, not a
        // dead request: the next fallback often answers.
        AiErrorKind.TIMEOUT
    )

    /** thinkingLevel exists on Gemini 3+ / flash-latest only. */
    fun supportsThinkingLevel(model: String): Boolean {
        val m = model.trim().removePrefix("models/").lowercase()
        return m.startsWith("gemini-3") || m == "gemini-flash-latest"
    }

    /** One model the saved key can actually call. */
    data class Option(
        val id: String,
        val displayName: String,
        val description: String = ""
    )

    /**
     * Free-tier models only (user direction 2026-12-24: "shudhu
     * free guloi show korbe"): the stable Flash / Flash-Lite
     * family. Paid Pro models and every Preview/Experimental
     * model are hidden, even when the key lists them, so the
     * user can never pick one by mistake and hit a paid/quota
     * wall. Specialised models (image, speech, live, embedding
     * and friends) are excluded too because selecting one would
     * break AI chat. Retired 1.x/2.0/2.5 families stay hidden:
     * they still appear in ListModels but calls return
     * model-not-found (see resolve). ListModels carries no
     * price field, so this name rule is the free-tier test; a
     * future free model outside the Flash family would need a
     * code update to appear.
     */
    fun isFreeTierModel(model: String): Boolean {
        val m = model.trim().removePrefix("models/").lowercase()
        if (!m.startsWith("gemini-")) return false
        if (m.startsWith("gemini-1.") ||
            m.startsWith("gemini-2.0-") ||
            m.startsWith("gemini-2.5-")
        ) {
            return false
        }
        val tokens = m.split('-', '.', '_').toSet()
        if ("flash" !in tokens) return false
        val blocked = setOf(
            "pro", "preview", "exp", "experimental",
            "customtools", "image", "tts", "live", "embedding",
            "audio", "video", "omni", "banana", "transcribe",
            "decision", "robotics", "computer", "thinking"
        )
        return tokens.none { it in blocked }
    }

    /**
     * Parses the provider ListModels response and keeps only
     * free-tier text/multimodal models usable through
     * generateContent (see [isFreeTierModel]). The exact id
     * is preserved; only the friendly name uses AI wording.
     */
    fun parseAvailableModels(root: Any?): List<Option> {
        val models = (root as? Map<*, *>)?.get("models") as? List<*>
            ?: return emptyList()
        val options = models.mapNotNull { entry ->
            val model = entry as? Map<*, *> ?: return@mapNotNull null
            val id = (model["name"] as? String)
                ?.trim()?.removePrefix("models/")
                ?.takeIf { it.isNotEmpty() }
                ?: return@mapNotNull null
            val methods = (model["supportedGenerationMethods"]
                as? List<*>)?.filterIsInstance<String>().orEmpty()
            if ("generateContent" !in methods) {
                return@mapNotNull null
            }
            if (!isFreeTierModel(id)) {
                return@mapNotNull null
            }
            val rawName = (model["displayName"] as? String)
                ?.trim()?.takeIf { it.isNotEmpty() } ?: id
            Option(
                id = id,
                displayName = rawName
                    .replace(Regex("(?i)gemini"), "AI"),
                description = ((model["description"] as? String)
                    ?.trim().orEmpty())
                    .replace(Regex("(?i)gemini"), "AI")
                    .take(180)
            )
        }.distinctBy { it.id }
        val preferred = FALLBACKS.withIndex()
            .associate { it.value to it.index }
        return options.sortedWith(
            compareBy<Option> { preferred[it.id] ?: Int.MAX_VALUE }
                .thenBy { it.displayName.lowercase() }
                .thenBy { it.id }
        )
    }

    fun resolve(speed: String, customModel: String): String {
        val custom = customModel.trim().removePrefix("models/")
        // Only a free-tier model may run: a saved or hand-typed
        // Pro/Preview/retired id (e.g. picked from the old
        // unfiltered list) migrates to the current free default
        // instead of silently calling a paid/quota/dead model.
        if (custom.isNotEmpty() && isFreeTierModel(custom)) {
            return custom
        }
        return when (speed.uppercase()) {
            "DEEP" -> DEEP
            "COMPLEX" -> COMPLEX
            else -> BALANCED
        }
    }
}

/**
 * Minimal Gemini REST client (kit 5.16, no new dependency): plain
 * HttpURLConnection to the v1beta generateContent endpoint. The API
 * key travels in the x-goog-api-key header only — never in the URL,
 * never logged. Callers must check consent and key presence first;
 * this client also refuses a blank key.
 */
@Singleton
class GeminiClient @Inject constructor() {

    suspend fun generateText(
        apiKey: String,
        model: String,
        systemInstruction: String,
        userText: String,
        jsonMode: Boolean = false
    ): String = generate(
        apiKey = apiKey,
        model = model,
        systemInstruction = systemInstruction,
        parts = listOf(mapOf("text" to userText)),
        jsonMode = jsonMode
    ).text

    /**
     * Streaming chat call: same model, same prompt, same
     * thinking level and output budget as [generateText] -
     * quality is identical - but [onPartial] receives the
     * cumulative answer as tokens arrive, so the user reads
     * the first lines in seconds instead of staring at a
     * spinner for the whole generation (20s+ on device).
     * Falls back to the next model on the same failures as
     * the non-streaming path; a retry replaces the partial.
     */
    suspend fun generateTextStreaming(
        apiKey: String,
        model: String,
        systemInstruction: String,
        userText: String,
        onPartial: (String) -> Unit
    ): String {
        val candidates = (listOf(model) + AiModels.FALLBACKS)
            .map { it.trim().removePrefix("models/") }
            .filter { it.isNotEmpty() }
            .distinct()
        var lastError: AiException? = null
        val deadline = System.currentTimeMillis() + 110_000
        for ((index, candidate) in candidates.withIndex()) {
            val remaining = deadline - System.currentTimeMillis()
            if (index > 0 && remaining < 12_000) break
            val readMs = if (index == 0) {
                50_000
            } else {
                remaining.coerceIn(12_000, 45_000).toInt()
            }
            try {
                return generateOnceStreaming(
                    apiKey, candidate, systemInstruction,
                    userText, readMs, onPartial
                )
            } catch (e: AiException) {
                if (!AiModels.shouldTryNextModel(e.kind)) throw e
                lastError = e
            }
        }
        throw lastError ?: AiException(
            AiErrorKind.MODEL_UNAVAILABLE, "No AI model available"
        )
    }

    private suspend fun generateOnceStreaming(
        apiKey: String,
        model: String,
        systemInstruction: String,
        userText: String,
        readTimeoutMs: Int,
        onPartial: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            throw AiException(AiErrorKind.NO_KEY, "No API key saved")
        }
        val safeModel = model.trim().removePrefix("models/")
        if (safeModel.isEmpty() ||
            !safeModel.all { it.isLetterOrDigit() || it in "-._" }
        ) {
            throw AiException(
                AiErrorKind.INVALID_KEY, "Model name is invalid"
            )
        }
        val body = JsonMini.write(
            mapOf(
                "systemInstruction" to mapOf(
                    "parts" to listOf(
                        mapOf("text" to systemInstruction)
                    )
                ),
                "contents" to listOf(
                    mapOf(
                        "role" to "user",
                        "parts" to listOf(mapOf("text" to userText))
                    )
                ),
                "generationConfig" to buildMap<String, Any?> {
                    put("maxOutputTokens", 4096)
                    if (AiModels.supportsThinkingLevel(safeModel)) {
                        put(
                            "thinkingConfig",
                            mapOf("thinkingLevel" to "LOW")
                        )
                    }
                }
            )
        )
        val url = URL(
            "https://generativelanguage.googleapis.com/" +
                "v1beta/models/" +
                "$safeModel:streamGenerateContent?alt=sse"
        )
        var connection: HttpURLConnection? = null
        try {
            connection = (url.openConnection()
                as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                // Per-chunk inactivity timeout, not a total
                // cap: a streaming answer may legitimately
                // take longer than one read window.
                readTimeout = readTimeoutMs
                doOutput = true
                setRequestProperty(
                    "Content-Type", "application/json"
                )
                setRequestProperty("Accept", "text/event-stream")
                setRequestProperty("x-goog-api-key", apiKey.trim())
            }
            connection.outputStream.use {
                it.write(body.toByteArray(Charsets.UTF_8))
            }
            val status = connection.responseCode
            if (status !in 200..299) {
                val responseText = runCatching {
                    connection.errorStream
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() } ?: ""
                }.getOrDefault("")
                throw httpError(status, responseText, apiKey)
            }
            val answer = StringBuilder()
            var lastEmitAt = 0L
            var lastEmitLength = 0
            connection.inputStream
                .bufferedReader(Charsets.UTF_8).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        val data = line.trim()
                            .removePrefix("data:").trim()
                        if (data.isEmpty() || data == "[DONE]") {
                            continue
                        }
                        val chunk = extractChunkText(data)
                        if (chunk.isEmpty()) continue
                        answer.append(chunk)
                        val now = System.currentTimeMillis()
                        // Throttle UI updates: at most ~8/s and
                        // only once a visible piece arrived.
                        if (answer.length - lastEmitLength >= 24 &&
                            now - lastEmitAt >= 120
                        ) {
                            lastEmitAt = now
                            lastEmitLength = answer.length
                            onPartial(answer.toString())
                        }
                    }
                }
            val text = answer.toString().trim()
            if (text.isEmpty()) {
                throw AiException(
                    AiErrorKind.EMPTY_RESPONSE,
                    "AI returned no text"
                )
            }
            onPartial(text)
            text
        } catch (e: AiException) {
            throw e
        } catch (e: SocketTimeoutException) {
            throw AiException(
                AiErrorKind.TIMEOUT, "AI request timed out"
            )
        } catch (e: UnknownHostException) {
            throw AiException(
                AiErrorKind.OFFLINE, "No internet connection"
            )
        } catch (e: IOException) {
            throw AiException(
                AiErrorKind.OFFLINE,
                "Network error while contacting AI"
            )
        } finally {
            connection?.disconnect()
        }
    }

    /** One streamed chunk's visible text (thought parts skipped). */
    private fun extractChunkText(data: String): String {
        val root = runCatching { JsonMini.parse(data) }.getOrNull()
            as? Map<*, *> ?: return ""
        val candidates = root["candidates"] as? List<*>
        val first = candidates?.firstOrNull() as? Map<*, *>
        val content = first?.get("content") as? Map<*, *>
        val parts = content?.get("parts") as? List<*>
        return parts.orEmpty().mapNotNull { part ->
            val map = part as? Map<*, *> ?: return@mapNotNull null
            if (map["thought"] == true) {
                null
            } else {
                map["text"] as? String
            }
        }.joinToString("")
    }

    /**
     * Vision call: [userText] plus one image as inlineData.
     * Callers downscale/compress first (see the receipt scanner
     * and AI chat photo upload, both max 1600px JPEG) so a full
     * camera photo never goes over the wire. [jsonMode] defaults
     * to the strict-JSON contract the receipt/photo parsers use.
     */
    suspend fun generateWithImage(
        apiKey: String,
        model: String,
        systemInstruction: String,
        userText: String,
        jpegBase64: String,
        jsonMode: Boolean = true,
        mimeType: String = "image/jpeg"
    ): String {
        if (jpegBase64.isBlank()) {
            throw AiException(
                AiErrorKind.PARSE_FAILED, "Photo data is empty"
            )
        }
        return generate(
            apiKey = apiKey,
            model = model,
            systemInstruction = systemInstruction,
            parts = listOf(
                mapOf("text" to userText),
                mapOf(
                    "inlineData" to mapOf(
                        "mimeType" to mimeType,
                        "data" to jpegBase64
                    )
                )
            ),
            jsonMode = jsonMode
        ).text
    }

    /** Text plus the model that actually answered (for test-key). */
    data class GeminiResult(val text: String, val model: String)

    suspend fun testConnection(apiKey: String, model: String): String =
        generate(
            apiKey = apiKey,
            model = model,
            systemInstruction = "Reply with the single word OK.",
            parts = listOf(mapOf("text" to "ping")),
            jsonMode = false
        ).model

    /**
     * Lists models available to this exact key, following
     * pagination. No user data is sent; the key travels only
     * in the header, exactly like generateContent calls.
     */
    suspend fun listAvailableModels(
        apiKey: String
    ): List<AiModels.Option> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            throw AiException(AiErrorKind.NO_KEY, "No API key saved")
        }
        val all = mutableListOf<AiModels.Option>()
        var pageToken: String? = null
        repeat(5) {
            val tokenPart = pageToken?.let {
                "&pageToken=" + URLEncoder.encode(it, "UTF-8")
            }.orEmpty()
            val url = URL(
                "https://generativelanguage.googleapis.com/" +
                    "v1beta/models?pageSize=1000" + tokenPart
            )
            var connection: HttpURLConnection? = null
            try {
                connection = (url.openConnection()
                    as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty(
                        "x-goog-api-key", apiKey.trim()
                    )
                }
                val status = connection.responseCode
                val responseText = runCatching {
                    val stream = if (status in 200..299) {
                        connection.inputStream
                    } else {
                        connection.errorStream
                    }
                    stream?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() } ?: ""
                }.getOrDefault("")
                if (status !in 200..299) {
                    val detail = runCatching {
                        val root = JsonMini.parse(responseText)
                            as? Map<*, *>
                        val error = root?.get("error") as? Map<*, *>
                        listOfNotNull(
                            error?.get("status") as? String,
                            error?.get("message") as? String
                        ).joinToString(" ")
                    }.getOrDefault("")
                    val shortDetail = detail
                        .replace(apiKey.trim(), "")
                        .replace(Regex("\\s+"), " ")
                        .trim().take(180).ifBlank { null }
                    throw when {
                        status == 429 -> AiException(
                            AiErrorKind.RATE_LIMITED,
                            "AI quota/rate limit reached (HTTP $status)",
                            httpStatus = status,
                            detail = shortDetail
                        )
                        status == 401 || status == 403 ||
                            status == 400 -> AiException(
                            AiErrorKind.INVALID_KEY,
                            "AI rejected the key (HTTP $status)",
                            httpStatus = status,
                            detail = shortDetail
                        )
                        else -> AiException(
                            AiErrorKind.SERVER,
                            "AI server error (HTTP $status)",
                            httpStatus = status,
                            detail = shortDetail
                        )
                    }
                }
                val root = runCatching {
                    JsonMini.parse(responseText)
                }.getOrNull() as? Map<*, *>
                    ?: throw AiException(
                        AiErrorKind.PARSE_FAILED,
                        "Unreadable AI model list"
                    )
                all += AiModels.parseAvailableModels(root)
                pageToken = (root["nextPageToken"] as? String)
                    ?.takeIf { it.isNotBlank() }
                if (pageToken == null) {
                    return@withContext all.distinctBy { it.id }
                }
            } catch (e: AiException) {
                throw e
            } catch (e: SocketTimeoutException) {
                throw AiException(
                    AiErrorKind.TIMEOUT, "AI request timed out"
                )
            } catch (e: UnknownHostException) {
                throw AiException(
                    AiErrorKind.OFFLINE, "No internet connection"
                )
            } catch (e: IOException) {
                throw AiException(
                    AiErrorKind.OFFLINE,
                    "Network error while contacting AI"
                )
            } finally {
                connection?.disconnect()
            }
        }
        all.distinctBy { it.id }
    }

    private suspend fun generate(
        apiKey: String,
        model: String,
        systemInstruction: String,
        parts: List<Map<String, Any?>>,
        jsonMode: Boolean
    ): GeminiResult {
        // Retired (404) or overloaded (503) model: retry the next
        // fallback model instead of failing the whole request.
        val candidates = (listOf(model) + AiModels.FALLBACKS)
            .map { it.trim().removePrefix("models/") }
            .filter { it.isNotEmpty() }
            .distinct()
        var lastError: AiException? = null
        // Overall budget so a slow first model still leaves time
        // for a fallback instead of dying on one 60s timeout.
        val deadline = System.currentTimeMillis() + 110_000
        for ((index, candidate) in candidates.withIndex()) {
            val remaining = deadline - System.currentTimeMillis()
            if (index > 0 && remaining < 12_000) break
            // First model gets the longest window (quality);
            // fallbacks share what is left.
            val readMs = if (index == 0) {
                50_000
            } else {
                remaining.coerceIn(12_000, 45_000).toInt()
            }
            try {
                return GeminiResult(
                    generateOnce(
                        apiKey, candidate, systemInstruction,
                        parts, jsonMode, readMs
                    ),
                    candidate
                )
            } catch (e: AiException) {
                if (!AiModels.shouldTryNextModel(e.kind)) throw e
                lastError = e
            }
        }
        throw lastError ?: AiException(
            AiErrorKind.MODEL_UNAVAILABLE, "No AI model available"
        )
    }

    private suspend fun generateOnce(
        apiKey: String,
        model: String,
        systemInstruction: String,
        parts: List<Map<String, Any?>>,
        jsonMode: Boolean,
        readTimeoutMs: Int = 50_000
    ): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            throw AiException(AiErrorKind.NO_KEY, "No API key saved")
        }
        val safeModel = model.trim().removePrefix("models/")
        if (safeModel.isEmpty() ||
            !safeModel.all { it.isLetterOrDigit() || it in "-._" }
        ) {
            throw AiException(AiErrorKind.INVALID_KEY, "Model name is invalid")
        }
        val body = JsonMini.write(
            mapOf(
                "systemInstruction" to mapOf(
                    "parts" to listOf(mapOf("text" to systemInstruction))
                ),
                "contents" to listOf(
                    mapOf("role" to "user", "parts" to parts)
                ),
                "generationConfig" to buildMap<String, Any?> {
                    // No temperature: ignored on Gemini 3.6+ and
                    // Google advises the default on Gemini 3.
                    // maxOutputTokens includes thinking tokens, so
                    // keep headroom and think LOW for chat speed.
                    put("maxOutputTokens", 4096)
                    if (AiModels.supportsThinkingLevel(safeModel)) {
                        put(
                            "thinkingConfig",
                            mapOf("thinkingLevel" to "LOW")
                        )
                    }
                    if (jsonMode) put("responseMimeType", "application/json")
                }
            )
        )
        val url = URL(
            "https://generativelanguage.googleapis.com/v1beta/models/" +
                "$safeModel:generateContent"
        )
        var connection: HttpURLConnection? = null
        try {
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = readTimeoutMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("x-goog-api-key", apiKey.trim())
            }
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val responseText = runCatching {
                val stream = if (status in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }
                stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: ""
            }.getOrDefault("")
            if (status !in 200..299) {
                throw httpError(status, responseText, apiKey)
            }
            extractText(responseText)
        } catch (e: AiException) {
            throw e
        } catch (e: SocketTimeoutException) {
            throw AiException(AiErrorKind.TIMEOUT, "AI request timed out")
        } catch (e: UnknownHostException) {
            throw AiException(AiErrorKind.OFFLINE, "No internet connection")
        } catch (e: IOException) {
            throw AiException(
                AiErrorKind.OFFLINE,
                "Network error while contacting AI"
            )
        } finally {
            connection?.disconnect()
        }
    }

    /** Maps an HTTP failure to the friendly error kinds. */
    private fun httpError(
        status: Int,
        responseText: String,
        apiKey: String
    ): AiException {
        val detail = runCatching {
            val root = JsonMini.parse(responseText) as? Map<*, *>
            val error = root?.get("error") as? Map<*, *>
            listOfNotNull(
                error?.get("status") as? String,
                error?.get("message") as? String
            ).joinToString(" ")
        }.getOrDefault("")
        val lower = detail.lowercase()
        val shortDetail = detail
            .replace(apiKey.trim(), "")
            .replace(Regex("\\s+"), " ")
            .trim().take(180).ifBlank { null }
        return when {
            status == 429 || "quota" in lower ||
                "resource_exhausted" in lower -> AiException(
                AiErrorKind.RATE_LIMITED,
                "AI quota/rate limit reached (HTTP $status)",
                httpStatus = status, detail = shortDetail
            )
            status == 404 || "not found" in lower ||
                "not supported" in lower -> AiException(
                AiErrorKind.MODEL_UNAVAILABLE,
                "AI model unavailable (HTTP $status)",
                httpStatus = status, detail = shortDetail
            )
            "api key" in lower || "api_key" in lower ||
                status == 401 || status == 403 -> AiException(
                AiErrorKind.INVALID_KEY,
                "AI rejected the key (HTTP $status)",
                httpStatus = status, detail = shortDetail
            )
            status == 400 -> AiException(
                AiErrorKind.INVALID_KEY,
                "AI rejected the request (HTTP $status)",
                httpStatus = status, detail = shortDetail
            )
            else -> AiException(
                AiErrorKind.SERVER,
                "AI server error (HTTP $status)",
                httpStatus = status, detail = shortDetail
            )
        }
    }

    private fun extractText(responseText: String): String {
        val root = runCatching { JsonMini.parse(responseText) }.getOrNull()
            as? Map<*, *>
            ?: throw AiException(
                AiErrorKind.PARSE_FAILED, "Unreadable AI response"
            )
        val candidates = root["candidates"] as? List<*>
        val first = candidates?.firstOrNull() as? Map<*, *>
        val content = first?.get("content") as? Map<*, *>
        val parts = content?.get("parts") as? List<*>
        val text = parts.orEmpty()
            .mapNotNull { part ->
                val map = part as? Map<*, *>
                    ?: return@mapNotNull null
                if (map["thought"] == true) {
                    null
                } else {
                    map["text"] as? String
                }
            }
            .joinToString("")
            .trim()
        if (text.isEmpty()) {
            throw AiException(
                AiErrorKind.EMPTY_RESPONSE, "AI returned no text"
            )
        }
        return text
    }
}

/** Why a message is sent to Gemini for record interpretation. */
enum class GeminiRecordReason {
    /** Statement understood except its amount; it may be spelled out. */
    PENDING_AMOUNT,

    /** Local candidate exists but the statement is ambiguous. */
    AMBIGUOUS_STATEMENT,

    /** Money statement the on-device parser did not turn into a record. */
    UNPARSED_MONEY_TEXT,

    /** Action request missing a detail the statement may still carry. */
    ACTION_NEEDS_INFO,

    /** Correction/follow-up of the previous statement, not read locally. */
    CORRECTION_CONTEXT
}

/** Outcome of reading one Gemini record-interpretation reply. */
sealed interface GeminiInterpretation {
    /** One locally validated candidate for the permission card. */
    data class Record(val candidate: ParsedCandidate) :
        GeminiInterpretation

    /** Gemini answered cleanly: no single record to propose. */
    object NotRecord : GeminiInterpretation

    /** Reply was unusable (bad JSON, invented/unsafe values). */
    data class Invalid(val reason: String) : GeminiInterpretation
}

/**
 * Which advisor messages may go to Gemini chat when the user
 * has a key + consent. Everything except the exact/private
 * on-device intents: greetings and smalltalk stay instant,
 * clear record statements and action requests stay on-device
 * so the Allow/Cancel permission card is exact and never
 * blocked by a server, and memory teaching/forget stays
 * private. Feature how-to, help, unknown and every analytic
 * question go to Gemini with the feature map + aggregates.
 */
object GeminiChatRouting {
    fun shouldUseGemini(intent: AdvisorIntent): Boolean =
        intent !in setOf(
            AdvisorIntent.GREETING,
            AdvisorIntent.SMALLTALK,
            AdvisorIntent.RECORD_STATEMENT,
            AdvisorIntent.MEMORY,
            AdvisorIntent.FORGET_MEMORY,
            AdvisorIntent.ACTION
        )
}

/**
 * Pure routing + validation for Gemini record interpretation.
 * No Android, no network: unit-tested directly.
 *
 * Routing contract (key + consent are checked by the caller;
 * without them nothing here is ever sent):
 *  - Greeting, smalltalk, memory, forget and feature help stay
 *    on-device by design: they are exact or private, and Gemini
 *    adds nothing but latency.
 *  - A clear record statement with a local candidate stays
 *    on-device: the confirm card is never blocked by a server,
 *    and a deterministic parse is not second-guessed.
 *  - Gemini interprets only what the on-device parser failed
 *    or read ambiguously: a pending amount that may be spelled
 *    out, an ambiguous statement (both directions, transfer,
 *    loan/refund/split, negation, several amounts), a money
 *    statement that produced no candidate at all, an action
 *    request missing a detail, or a correction/follow-up the
 *    local context handling did not resolve.
 * Whatever Gemini returns is only ever a [ParsedCandidate] for
 * the existing Allow/Cancel card; nothing is saved here.
 */
object GeminiRecordRouting {

    /**
     * Same plausible-amount ceiling as the photo path: above
     * 10 crore major units a figure is a phone/account number
     * or a model invention, not a record amount.
     */
    const val MAX_AMOUNT_MINOR = 100_000_000_00L

    fun reasonFor(
        intent: AdvisorIntent,
        hasCandidate: Boolean,
        hasPending: Boolean,
        corrected: Boolean,
        candidateCount: Int,
        actionNeedsInfo: Boolean,
        hasPreviousStatement: Boolean,
        question: String
    ): GeminiRecordReason? {
        val q = normalize(question)
        if (q.isBlank()) return null
        return when (intent) {
            AdvisorIntent.GREETING,
            AdvisorIntent.SMALLTALK,
            AdvisorIntent.MEMORY,
            AdvisorIntent.FORGET_MEMORY,
            AdvisorIntent.FEATURE_HELP -> null

            AdvisorIntent.ACTION ->
                if (actionNeedsInfo && looksLikeMoneyStatement(q)) {
                    // Only a money statement that was read as an
                    // incomplete action. A wallet/budget/goal
                    // request missing its name or amount must
                    // never become a record card instead.
                    GeminiRecordReason.ACTION_NEEDS_INFO
                } else {
                    // An exact proposal is already prepared
                    // on-device; Gemini must not reshape it.
                    null
                }

            AdvisorIntent.RECORD_STATEMENT -> when {
                // Several items already parsed locally, each
                // with its own card flow; do not collapse them.
                candidateCount >= 2 -> null
                hasCandidate && isAmbiguous(q) ->
                    GeminiRecordReason.AMBIGUOUS_STATEMENT
                hasCandidate -> null
                // Pending only when an amount-like token is
                // actually present (spelled out, mixed digits):
                // with no amount stated Gemini may not invent
                // one, so the local "koto taka?" ask is faster
                // and identical.
                hasPending && hasAmount(q) ->
                    GeminiRecordReason.PENDING_AMOUNT
                hasPending -> null
                else -> GeminiRecordReason.UNPARSED_MONEY_TEXT
            }

            else -> when {
                // A correction the local context handling did
                // not resolve ("na oita cash chilo na, bkash
                // chilo"): Gemini reads it against the previous
                // statement, which the caller includes.
                hasPreviousStatement && !corrected &&
                    isCorrectionLike(q) ->
                    GeminiRecordReason.CORRECTION_CONTEXT
                // A money statement misread as a finance topic
                // or unknown: interpretation first, so it can
                // become a permission card instead of prose.
                // Genuine questions keep the chat path.
                looksLikeMoneyStatement(q) ->
                    GeminiRecordReason.UNPARSED_MONEY_TEXT
                else -> null
            }
        }
    }

    /**
     * Reads one strict-JSON interpretation reply. Schema errors
     * and unsafe values are [GeminiInterpretation.Invalid] (the
     * caller falls back on-device and says so); an empty
     * records list is a clean [GeminiInterpretation.NotRecord].
     * More than one record is invalid here: this path proposes
     * exactly one card, and collapsing several records into
     * one would lose money silently.
     */
    fun parseInterpretation(
        replyJson: String,
        defaultCurrency: String,
        allowedCurrencies: Set<String>,
        walletLabels: List<String>,
        categoryLabels: List<Pair<String, String>>,
        sourceText: String,
        todayMillis: Long
    ): GeminiInterpretation {
        val records = try {
            AiJsonValidator.parseTextRecords(replyJson, defaultCurrency)
        } catch (e: AiParseException) {
            return GeminiInterpretation.Invalid(
                e.message ?: "Parse failed"
            )
        }
        if (records.isEmpty()) return GeminiInterpretation.NotRecord
        if (records.size > 1) {
            return GeminiInterpretation.Invalid(
                "More than one record in interpretation"
            )
        }
        val validated = validate(
            candidate = records.first(),
            defaultCurrency = defaultCurrency,
            allowedCurrencies = allowedCurrencies,
            walletLabels = walletLabels,
            categoryLabels = categoryLabels,
            sourceText = sourceText,
            todayMillis = todayMillis
        ) ?: return GeminiInterpretation.Invalid(
            "Interpretation failed local validation"
        )
        return GeminiInterpretation.Record(validated)
    }

    /**
     * Local validation of one model-proposed candidate before
     * it may reach the permission card. Fatal problems (bad
     * type, non-positive or implausible amount, a currency the
     * user does not hold) return null. Fixable inventions are
     * dropped, not trusted: a category that is not an existing
     * label of the matching type, a wallet/payee name that
     * appears neither in the labels nor in the user's own
     * words, an out-of-range date. A wallet the user named but
     * does not have yet is kept, so the existing create-wallet
     * permission card can offer it by name; it is never
     * silently substituted.
     */
    fun validate(
        candidate: ParsedCandidate,
        defaultCurrency: String,
        allowedCurrencies: Set<String>,
        walletLabels: List<String>,
        categoryLabels: List<Pair<String, String>>,
        sourceText: String,
        todayMillis: Long
    ): ParsedCandidate? {
        // A clear loan direction in the user's own words beats
        // the model's type: loan principal is a TRANSFER flow
        // (borrow/return IN, lend/repay OUT), never income or
        // expense, whatever the model guessed.
        val loanDirection = LoanDirection.detect(sourceText)
        // Same for gift direction in the user's own words:
        // received is income (Gift), given is expense
        // (Gifts & Charity), whatever the model guessed.
        val giftDirection = if (loanDirection == null) {
            GiftDirection.detect(sourceText)
        } else {
            null
        }
        val type = loanDirection?.type
            ?: giftDirection?.type
            ?: candidate.type.uppercase()
        if (type !in setOf("EXPENSE", "INCOME", "TRANSFER")) {
            return null
        }
        if (candidate.amountMinor !in 1..MAX_AMOUNT_MINOR) {
            return null
        }
        val currency = candidate.currency.uppercase()
        val allowed = allowedCurrencies.map { it.uppercase() }.toSet() +
            defaultCurrency.uppercase()
        if (currency !in allowed) return null

        val source = normalize(sourceText)
        val categoryHint = loanDirection?.category
            ?: giftDirection?.category
            ?: candidate.categoryHint
            ?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { hint ->
                if (type == "TRANSFER") {
                    null
                } else {
                    categoryLabels.firstOrNull { (name, catType) ->
                        name.equals(hint, ignoreCase = true) &&
                            catType.equals(type, ignoreCase = true)
                    }?.first
                }
            }
        val walletHint = candidate.walletHint
            ?.trim()?.take(60)?.takeIf { it.isNotEmpty() }
            ?.let { hint ->
                val known = walletLabels.firstOrNull {
                    it.equals(hint, ignoreCase = true)
                }
                when {
                    known != null -> known
                    // Generic wallet words keep the existing
                    // match-by-type / create-wallet behaviour.
                    hint.lowercase() in GENERIC_WALLETS -> hint
                    // A wallet the user actually named in their
                    // own words may be offered for creation.
                    normalize(hint) in source -> hint
                    else -> null
                }
            }
        val merchant = candidate.merchantOrPayee
            ?.trim()?.take(80)?.takeIf { it.isNotEmpty() }
            ?.takeIf { normalize(it) in source }
        val dayMillis = 24L * 60 * 60 * 1000
        val date = candidate.dateMillis?.takeIf {
            it <= todayMillis + dayMillis &&
                it >= todayMillis - 5L * 365 * dayMillis
        }
        return candidate.copy(
            type = type,
            flowDirection = loanDirection?.flow,
            loanKind = loanDirection?.kind,
            currency = currency,
            merchantOrPayee = merchant,
            dateMillis = date,
            walletHint = walletHint,
            categoryHint = categoryHint,
            note = candidate.note?.trim()?.take(200)
                ?.takeIf { it.isNotEmpty() },
            source = "GEMINI"
        )
    }

    private val GENERIC_WALLETS = setOf(
        "bkash", "nagad", "rocket", "upay", "bank", "card",
        "cash", "বিকাশ", "নগদ", "রকেট", "ব্যাংক", "কার্ড", "ক্যাশ"
    )

    private fun normalize(text: String): String =
        DecimalText.normalizeDigits(text).lowercase().trim()

    private fun tokens(q: String): Set<String> =
        Regex("[a-z]+").findAll(q).map { it.value }.toSet()

    private fun hasWord(q: String, words: List<String>): Boolean {
        val toks = tokens(q)
        return words.any { word ->
            if (word.all { it in 'a'..'z' }) {
                word in toks
            } else {
                word in q
            }
        }
    }

    private fun hasPhrase(q: String, phrases: List<String>): Boolean =
        phrases.any { it in q }

    /** Distinct amount-like numbers in the text ("500", "2.5"). */
    private fun amountCount(q: String): Int =
        Regex("[0-9]+(?:\\.[0-9]+)?").findAll(q)
            .map { it.value }
            .distinct()
            .count()

    private fun hasAmount(q: String): Boolean =
        amountCount(q) > 0 || hasWord(
            q,
            listOf(
                "hajar", "hazar", "thousand", "lakh", "lac",
                "koti", "crore", "shoto", "soto", "hundred",
                "eksho", "duisho", "tinsho", "charsho",
                "panchsho", "satsho", "aatsho", "noysho",
                "dedh", "হাজার", "লাখ", "কোটি", "শত"
            )
        ) || Regex("[0-9]\\s*k(?![a-z])").containsMatchIn(q)

    private val incomeWords = listOf(
        "peyechi", "peyesi", "pelam", "peye", "dhukeche",
        "received", "got", "income", "beton", "salary",
        "পেয়েছি", "পেলাম", "ঢুকেছে", "বেতন"
    )

    private val expenseWords = listOf(
        "kinechi", "kinlam", "diyechi", "disi", "dilam",
        "korechi", "khoroch", "kharcha", "spent", "paid",
        "bought", "কিনেছি", "দিয়েছি", "খরচ"
    )

    /**
     * Signals that a locally parsed statement may still be the
     * wrong record: money moving both ways, own-wallet moves,
     * loans/refunds/splits, a negation or contrast, or several
     * amounts for one candidate. Deliberately conservative: a
     * plain "bazar 500" never matches.
     */
    private fun isAmbiguous(q: String): Boolean {
        if (amountCount(q) >= 2) return true
        val bothWays = hasWord(q, incomeWords) &&
            hasWord(q, expenseWords)
        if (bothWays) return true
        // A clear single-amount loan statement is deterministic
        // on-device (LoanDirection: borrow/repay/lend/return,
        // signed Loan in/out). Sending "4000 tk dhar diyechi
        // Imran k" to Gemini only added a long Thinking wait
        // for a card the phone already parsed exactly, so it
        // stays on-device. Split/share/negation/long clauses
        // below still go to Gemini.
        if (LoanDirection.detect(q) != null &&
            !hasWord(
                q,
                listOf(
                    "vag", "split", "share", "ordhek", "half",
                    "ভাগ"
                )
            ) &&
            !hasPhrase(
                q,
                listOf(
                    "kintu", "tobe", "but ", "na na", "nah",
                    "sorry", "vul", "bhul", "hobe na",
                    "chilo na"
                )
            ) &&
            q.split(Regex("\\s+"))
                .count { it.isNotEmpty() } < 18
        ) {
            return false
        }
        if (hasWord(
                q,
                listOf(
                    "transfer", "ferot", "refund", "dhar",
                    "loan", "baki", "vag", "split", "share",
                    "ordhek", "half", "withdraw", "tulechi",
                    "nilam", "niyechi", "joma", "cashout",
                    "ফেরত", "ধার", "বাকি",
                    "ভাগ", "জমা"
                )
            )
        ) {
            return true
        }
        if (hasPhrase(
                q,
                listOf(
                    "cash out", "cash in", "kintu",
                    "tobe", "but ", "na na", "nah", "sorry",
                    "vul", "bhul", "hobe na", "chilo na"
                )
            )
        ) {
            return true
        }
        // Long, clause-heavy statements are where the local
        // keyword parse most often picks the wrong amount or
        // category; short ones stay deterministic.
        return q.split(Regex("\\s+")).count { it.isNotEmpty() } >= 18
    }

    private fun isCorrectionLike(q: String): Boolean =
        hasPhrase(
            q,
            listOf(
                "na ", "nah", "sorry", "vul", "bhul", "hobe na",
                "chilo na", "oita na", "eita na", "not ", "instead"
            )
        ) || hasWord(
            q,
            listOf("correction", "correct", "change", "bodle")
        )

    /**
     * A statement of money movement, not a question about it:
     * an amount plus a past-tense money verb, with no question
     * shape. "koto khoroch holo?" and "500 taka diye ki kinbo?"
     * stay on the chat path.
     */
    private fun looksLikeMoneyStatement(q: String): Boolean {
        if (!hasAmount(q)) return false
        if ("?" in q) return false
        if (hasWord(
                q,
                listOf(
                    "koto", "keno", "kivabe", "kobe", "kothay",
                    "how", "why", "when", "where", "should",
                    "কত", "কেন", "কীভাবে"
                )
            )
        ) {
            return false
        }
        return hasWord(q, incomeWords) ||
            hasWord(q, expenseWords) ||
            hasWord(
                q,
                listOf(
                    "pathiyechi", "pathalam", "sent", "sold",
                    "bikri", "ferot", "refund", "transfer",
                    "পাঠিয়েছি", "বিক্রি"
                )
            )
    }
}
