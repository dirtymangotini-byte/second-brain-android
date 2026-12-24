package com.dirtymangotini.secondbrain.ai

import com.dirtymangotini.secondbrain.domain.ai.AiClient
import com.dirtymangotini.secondbrain.domain.ai.AiConfig
import com.dirtymangotini.secondbrain.domain.ai.AiErrorKind
import com.dirtymangotini.secondbrain.domain.ai.AiPrompt
import com.dirtymangotini.secondbrain.domain.ai.AiProtocols
import com.dirtymangotini.secondbrain.domain.ai.AiResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * The only AI network code. It calls the provider the user picked with the user's key.
 * The key is sent in a header, never in a URL, and is never logged or put in an error.
 * Redirects are not followed, so credentials are never forwarded to another address.
 */
class HttpAiClient : AiClient {

    override suspend fun complete(config: AiConfig, prompt: AiPrompt): AiResult<String> =
        withContext(Dispatchers.IO) {
            val problem = AiProtocols.configProblem(config)
            if (problem != null) {
                return@withContext AiResult.Error(AiErrorKind.NOT_CONFIGURED, problem)
            }
            val spec = AiProtocols.buildRequest(config, prompt)
            try {
                val connection = (URL(spec.url).openConnection() as HttpURLConnection).apply {
                    requestMethod = spec.method
                    connectTimeout = 15_000
                    readTimeout = 60_000
                    instanceFollowRedirects = false
                    doOutput = true
                    setRequestProperty("User-Agent", "Second-Brain-Android")
                    spec.headers.forEach { (name, value) -> setRequestProperty(name, value) }
                }
                try {
                    connection.outputStream.use { out ->
                        out.write(spec.body.toByteArray(Charsets.UTF_8))
                    }
                    val status = connection.responseCode
                    val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                    val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                    if (status in 200..299) {
                        AiProtocols.parseAnswer(config.provider, text)
                    } else {
                        AiProtocols.errorFor(status, text)
                    }
                } finally {
                    connection.disconnect()
                }
            } catch (t: Throwable) {
                AiProtocols.networkError(t)
            }
        }
}
