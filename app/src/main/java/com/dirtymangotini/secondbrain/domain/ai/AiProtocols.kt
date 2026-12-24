package com.dirtymangotini.secondbrain.domain.ai

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.util.Locale
import javax.net.ssl.SSLException

/** A plain HTTP request description. No key is ever placed in a URL. */
data class HttpSpec(
    val method: String,
    val url: String,
    val headers: Map<String, String>,
    val body: String
)

/**
 * Pure request builders, response readers and error mappers for the three provider
 * families. Keeping this code free of Android and network calls lets unit tests check
 * every request and every error without contacting a real provider.
 */
object AiProtocols {

    const val ANTHROPIC_VERSION = "2023-06-01"
    private const val JSON_TYPE = "application/json"

    /** Returns a plain-English problem with the base URL, or null when it is usable. */
    fun validateBaseUrl(raw: String): String? {
        val value = raw.trim()
        if (value.isEmpty()) return "Enter a base URL in AI settings."
        if (value.any { it.isWhitespace() }) return "The base URL must not contain spaces."
        if (!value.startsWith("https://", ignoreCase = true)) {
            return "The base URL must start with https:// so your key is not sent unencrypted."
        }
        val uri = runCatching { URI(value) }.getOrNull() ?: return "The base URL is not valid. Check it for typos."
        if (uri.host.isNullOrBlank()) return "The base URL is not valid. Check it for typos."
        if (!uri.query.isNullOrEmpty() || !uri.fragment.isNullOrEmpty()) {
            return "The base URL must not contain a query or fragment. Use only the API address."
        }
        return null
    }

    /** Returns a plain-English problem with the config, or null when a call can be made. */
    fun configProblem(provider: AiProvider, baseUrl: String, model: String, apiKey: String): String? {
        val baseProblem = validateBaseUrl(baseUrl)
        if (baseProblem != null) return baseProblem
        if (model.trim().isEmpty()) return "Enter a model name in AI settings."
        if (apiKey.trim().isEmpty()) return "Enter an API key in AI settings."
        return null
    }

    fun configProblem(config: AiConfig): String? =
        configProblem(config.provider, config.baseUrl, config.model, config.apiKey)

    /** Builds the provider endpoint from the user's base URL. Never adds the key to it. */
    fun endpoint(provider: AiProvider, baseUrl: String, model: String): String {
        val base = baseUrl.trim().trimEnd('/')
        return when (provider) {
            AiProvider.OPENAI_COMPATIBLE -> "$base/chat/completions"
            AiProvider.ANTHROPIC ->
                if (base.endsWith("/v1")) "$base/messages" else "$base/v1/messages"
            AiProvider.GEMINI -> {
                val cleanModel = model.trim().removePrefix("models/")
                val versioned = if (base.endsWith("/v1beta")) base else "$base/v1beta"
                "$versioned/models/$cleanModel:generateContent"
            }
        }
    }

    fun buildRequest(config: AiConfig, prompt: AiPrompt): HttpSpec {
        val url = endpoint(config.provider, config.baseUrl, config.model)
        val headers = linkedMapOf(
            "Content-Type" to JSON_TYPE,
            "Accept" to JSON_TYPE
        )
        val body = when (config.provider) {
            AiProvider.OPENAI_COMPATIBLE -> {
                headers["Authorization"] = "Bearer ${config.apiKey}"
                val messages = JSONArray()
                    .put(JSONObject().put("role", "system").put("content", prompt.system))
                    .put(JSONObject().put("role", "user").put("content", prompt.user))
                JSONObject()
                    .put("model", config.model.trim())
                    .put("messages", messages)
                    .put("temperature", prompt.temperature)
                    .put("max_tokens", prompt.maxTokens)
                    .toString()
            }
            AiProvider.ANTHROPIC -> {
                headers["x-api-key"] = config.apiKey
                headers["anthropic-version"] = ANTHROPIC_VERSION
                val messages = JSONArray().put(
                    JSONObject().put("role", "user").put("content", prompt.user)
                )
                JSONObject()
                    .put("model", config.model.trim())
                    .put("max_tokens", prompt.maxTokens)
                    .put("temperature", prompt.temperature)
                    .put("system", prompt.system)
                    .put("messages", messages)
                    .toString()
            }
            AiProvider.GEMINI -> {
                // The key goes in a header, not the URL, so it cannot leak into logs.
                headers["x-goog-api-key"] = config.apiKey
                val system = JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", prompt.system))
                )
                val contents = JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", prompt.user)))
                )
                val generation = JSONObject()
                    .put("temperature", prompt.temperature)
                    .put("maxOutputTokens", prompt.maxTokens)
                JSONObject()
                    .put("system_instruction", system)
                    .put("contents", contents)
                    .put("generationConfig", generation)
                    .toString()
            }
        }
        return HttpSpec(method = "POST", url = url, headers = headers, body = body)
    }

    /** Reads the assistant text out of a successful provider response. */
    fun parseAnswer(provider: AiProvider, body: String): AiResult<String> {
        val text = try {
            when (provider) {
                AiProvider.OPENAI_COMPATIBLE -> parseOpenAi(body)
                AiProvider.ANTHROPIC -> parseAnthropic(body)
                AiProvider.GEMINI -> parseGemini(body)
            }
        } catch (e: JSONException) {
            return AiResult.Error(
                AiErrorKind.BAD_RESPONSE,
                "The provider answered, but the reply could not be read. Check the base URL and model name."
            )
        } catch (e: RuntimeException) {
            return AiResult.Error(
                AiErrorKind.BAD_RESPONSE,
                "The provider answered, but the reply could not be read. Check the base URL and model name."
            )
        }
        val clean = text.trim()
        if (clean.isEmpty()) {
            return AiResult.Error(
                AiErrorKind.BAD_RESPONSE,
                "The provider returned no text. The model may be wrong, or it blocked the answer."
            )
        }
        return AiResult.Ok(clean)
    }

    private fun parseOpenAi(body: String): String {
        val root = JSONObject(body)
        root.optJSONArray("choices")?.optJSONObject(0)?.let { choice ->
            val message = choice.optJSONObject("message") ?: return ""
            if (!message.has("content") || message.isNull("content")) return ""
            return message.optString("content", "")
        }
        return ""
    }

    private fun parseAnthropic(body: String): String {
        val root = JSONObject(body)
        val content = root.optJSONArray("content") ?: return ""
        val out = StringBuilder()
        for (i in 0 until content.length()) {
            val item = content.optJSONObject(i) ?: continue
            if (item.optString("type") == "text") out.append(item.optString("text", ""))
        }
        return out.toString()
    }

    private fun parseGemini(body: String): String {
        val root = JSONObject(body)
        val feedback = root.optJSONObject("promptFeedback")
        if (feedback != null && !feedback.optString("blockReason").isNullOrBlank()) return ""
        val candidates = root.optJSONArray("candidates") ?: return ""
        val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: return ""
        val out = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            if (part.has("text")) out.append(part.optString("text", ""))
        }
        return out.toString()
    }

    /** Turns a non-2xx HTTP status and its body into a short, honest message. */
    fun errorFor(status: Int, body: String): AiResult.Error {
        val lower = body.lowercase(Locale.ROOT)
        val mentionsModel = lower.contains("model")
        val modelMissing = mentionsModel && (
            lower.contains("not found") ||
                lower.contains("not_found") ||
                lower.contains("not exist") ||
                lower.contains("does not exist") ||
                lower.contains("doesn't exist") ||
                lower.contains("unknown model") ||
                lower.contains("invalid model") ||
                lower.contains("not supported")
            )
        return when {
            status == 401 || status == 403 -> AiResult.Error(
                AiErrorKind.BAD_KEY,
                "The provider rejected the API key. Check the key in AI settings and try again."
            )
            status == 429 -> AiResult.Error(
                AiErrorKind.RATE_LIMIT,
                "The provider says you are sending too many requests or the quota is used up. Wait a little and try again."
            )
            status in 300..399 -> AiResult.Error(
                AiErrorKind.WRONG_URL,
                "The base URL redirected somewhere else. Use the final https:// address in AI settings."
            )
            status == 404 && modelMissing -> modelNotFound()
            status == 404 -> AiResult.Error(
                AiErrorKind.WRONG_URL,
                "The provider did not find that address (HTTP 404). Check the base URL in AI settings."
            )
            (status == 400 || status == 422) && modelMissing -> modelNotFound()
            status == 400 || status == 422 -> AiResult.Error(
                AiErrorKind.BAD_RESPONSE,
                "The provider rejected the request (HTTP $status). Check the model name and base URL in AI settings."
            )
            status in 500..599 -> AiResult.Error(
                AiErrorKind.PROVIDER_ERROR,
                "The provider had a server problem (HTTP $status). Try again later."
            )
            else -> AiResult.Error(
                AiErrorKind.BAD_RESPONSE,
                "The provider could not answer (HTTP $status). Check the base URL and model name in AI settings."
            )
        }
    }

    private fun modelNotFound(): AiResult.Error = AiResult.Error(
        AiErrorKind.MODEL_NOT_FOUND,
        "The provider does not have that model. Check the model name in AI settings."
    )

    /** Maps a network exception to a plain message. Never includes a key or raw URL data. */
    fun networkError(t: Throwable): AiResult.Error = when (t) {
        is SocketTimeoutException -> AiResult.Error(
            AiErrorKind.NO_NETWORK,
            "The provider did not answer in time. Check your network and try again."
        )
        is UnknownHostException -> AiResult.Error(
            AiErrorKind.NO_NETWORK,
            "Could not find the provider's address. Check the base URL and your internet connection."
        )
        is MalformedURLException -> AiResult.Error(
            AiErrorKind.WRONG_URL,
            "The base URL is not valid. Check the base URL in AI settings."
        )
        is SSLException -> AiResult.Error(
            AiErrorKind.NO_NETWORK,
            "Could not make a secure connection to the provider. Check the base URL and your network."
        )
        is java.net.ConnectException -> AiResult.Error(
            AiErrorKind.NO_NETWORK,
            "Could not connect to the provider. Check your internet connection and the base URL."
        )
        is java.io.IOException -> AiResult.Error(
            AiErrorKind.NO_NETWORK,
            "No network connection to the provider. Check Wi-Fi or mobile data and try again."
        )
        else -> AiResult.Error(
            AiErrorKind.UNKNOWN,
            "The provider call failed. Check the base URL and try again."
        )
    }
}
