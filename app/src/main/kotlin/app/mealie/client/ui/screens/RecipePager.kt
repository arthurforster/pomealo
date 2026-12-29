package app.mealie.client.ui.screens

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.mealie.client.data.Page
import app.mealie.client.data.RecipeQuery
import app.mealie.client.data.RecipeSummary
import app.mealie.client.data.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Endlose Rezeptliste. Veraltete Antworten werden über den Job verworfen. */
@Stable
class RecipePager(
    private val store: Store,
    private val scope: CoroutineScope,
    private val cacheKey: String? = null,
) {
    var items by mutableStateOf<List<RecipeSummary>>(emptyList())
        private set

    var loading by mutableStateOf(true)
        private set

    var refreshing by mutableStateOf(false)
        private set

    var error by mutableStateOf<Throwable?>(null)
        private set

    var total by mutableStateOf(0)
        private set

    /**
     * Die Anfrage, zu der [items] und [total] gehören. Bleibt stehen, bis die nächste Antwort da
     * ist.
     */
    var shown by mutableStateOf<RecipeQuery?>(null)
        private set

    private var page = 0
    private var last = 1
    private var job: Job? = null
    private var query = RecipeQuery()

    fun load(q: RecipeQuery, keepOld: Boolean = true) {
        query = q
        job?.cancel()
        if (!keepOld) items = emptyList()
        loading = true
        job = scope.launch {
            if (items.isEmpty() && cacheKey != null) {
                store.read(cacheKey, Page.serializer(RecipeSummary.serializer()))?.let {
                    items = it.items
                }
            }
            fetch(1)
            if (cacheKey != null && error == null)
                store.write(
                    cacheKey,
                    Page.serializer(RecipeSummary.serializer()),
                    Page(items = items.take(30)),
                )
        }
    }

    fun refresh(quiet: Boolean = false) {
        if (refreshing) return
        refreshing = !quiet
        job?.cancel()
        job = scope.launch {
            // Kurz sichtbar bleiben, damit der Kreis nicht nur aufblitzt.
            val seen = if (quiet) null else launch { delay(650) }
            fetch(1)
            seen?.join()
            refreshing = false
        }
        job?.invokeOnCompletion { refreshing = false }
    }

    fun more() {
        if (loading || page >= last || job?.isActive == true) return
        loading = true
        job = scope.launch { fetch(page + 1) }
    }

    private suspend fun fetch(n: Int) {
        try {
            val r = store.api.recipes(query, n)
            page = n
            last = r.totalPages
            total = r.total
            shown = query
            items = if (n == 1) r.items else (items + r.items).distinctBy { it.id }
            error = null
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e
        }
        loading = false
    }

    fun drop(id: String) {
        items = items.filterNot { it.id == id }
    }
}
