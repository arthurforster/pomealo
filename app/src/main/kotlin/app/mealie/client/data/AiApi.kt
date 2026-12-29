package app.mealie.client.data

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** The AI providers of the group. */
interface AiApi : DirectApi {
    suspend fun aiSettings(): AiSettings = net.get("groups/ai-providers/settings")

    suspend fun saveAiSettings(s: AiSettings): AiSettings =
        net.parse(
            net.send(
                "PUT",
                "groups/ai-providers/settings",
                json(
                    "defaultProviderId" to s.defaultProviderId,
                    "audioProviderId" to s.audioProviderId,
                    "imageProviderId" to s.imageProviderId,
                    "enrichNonAiImports" to s.enrichNonAiImports,
                ),
            )
        )

    /** Without the key, which Mealie never hands out. */
    suspend fun aiProvider(id: String): JsonObject = one("groups/ai-providers/providers/$id")

    /** Older servers can't test in advance; there an error only shows with the first recipe. */
    suspend fun testAiProvider(
        name: String,
        baseUrl: String?,
        key: String,
        model: String,
    ): AiTestResult {
        if (!(net.server supports Feature.AiProviderTest)) return AiTestResult(true)
        val body = newProvider(name, baseUrl, key, model)
        return testResult(callLong("POST", "groups/ai-providers/providers/test", body))
    }

    /**
     * Tests a saved provider with the values in [body]. If "apiKey" is missing there, the saved key
     * is used.
     */
    suspend fun testAiProvider(id: String, body: JsonObject): AiTestResult =
        testResult(callLong("POST", "groups/ai-providers/providers/$id/test", body))

    suspend fun createAiProvider(
        name: String,
        baseUrl: String?,
        key: String,
        model: String,
    ): AiProviderSummary {
        val body = newProvider(name, baseUrl, key, model)
        return net.parse(net.send("POST", "groups/ai-providers/providers", body))
    }

    suspend fun saveAiProvider(id: String, body: JsonObject) {
        call("PUT", "groups/ai-providers/providers/$id", body)
    }

    suspend fun deleteAiProvider(id: String) {
        net.send("DELETE", "groups/ai-providers/providers/$id")
    }

    private fun testResult(answer: JsonElement) =
        MealieJson.decodeFromJsonElement(AiTestResult.serializer(), answer)

    private fun newProvider(name: String, baseUrl: String?, key: String, model: String) =
        json(
            "name" to name,
            "baseUrl" to baseUrl,
            "apiKey" to key,
            "model" to model,
            "timeout" to 300,
            "requestHeaders" to json(),
            "requestParams" to json(),
        )
}
