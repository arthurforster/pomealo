package app.mealie.client.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MultipartBody

/** New recipes from links, source text, archives and AI. */
interface ImportApi : DirectApi {
    fun importUrl(link: String, tags: Boolean): Flow<ImportEvent> {
        val body = json("url" to link, "includeTags" to tags, "includeCategories" to tags)
        return if (net.server supports Feature.LinkProgress)
            net.sse("recipes/create/url/stream", body.toBody())
        else withoutProgress { callLong("POST", "recipes/create/url", body) }
    }

    /** [data] is the HTML of a page or a recipe as JSON. */
    fun importCode(data: String, link: String?, tags: Boolean): Flow<ImportEvent> {
        val body =
            json("data" to data, "url" to link, "includeTags" to tags, "includeCategories" to tags)
        return if (net.server supports Feature.LinkProgress)
            net.sse("recipes/create/html-or-json/stream", body.toBody())
        else withoutProgress { callLong("POST", "recipes/create/html-or-json", body) }
    }

    fun importZip(file: PickedFile): Flow<ImportEvent> = withoutProgress {
        upload("POST", "recipes/create/zip", "archive", file.name, file.body())
    }

    fun importAi(
        text: String?,
        link: String?,
        images: List<Upload>,
        documents: List<Upload>,
        language: String?,
        newOrganizers: Boolean,
    ): Flow<ImportEvent> {
        val form = MultipartBody.Builder().setType(MultipartBody.FORM)
        if (!text.isNullOrBlank()) form.addFormDataPart("content", text)
        if (!link.isNullOrBlank()) form.addFormDataPart("url", link)
        if (language != null) form.addFormDataPart("translateLanguage", language)
        form.addFormDataPart("createNewOrganizers", newOrganizers.toString())
        images.forEach { form.addFormDataPart("images", it.name, it.body()) }
        documents.forEach { form.addFormDataPart("documents", it.name, it.body()) }
        return net.sse("recipes/create/ai/stream", form.build())
    }

    /** [create] answers with the slug of the new recipe. */
    private fun withoutProgress(create: suspend () -> JsonElement): Flow<ImportEvent> = flow {
        emit(ImportEvent.Done((create() as JsonPrimitive).content))
    }
}
