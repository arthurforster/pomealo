package app.mealie.client.ui.screens

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.mealie.client.data.Page
import app.mealie.client.data.RecipeQuery
import app.mealie.client.data.RecipeSummary
import app.mealie.client.data.Store
import app.mealie.client.data.attempt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** An endless list of recipes. A new request cancels the job, which discards outdated answers. */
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

    var total by mutableIntStateOf(0)
        private set

    /** The query [items] and [total] belong to. Stays put until the next answer is here. */
    var shown by mutableStateOf<RecipeQuery?>(null)
        private set

    private var page = 0
    private var last = 1
    private var job: Job? = null
    private var query = RecipeQuery()

    fun load(new: RecipeQuery, keepOld: Boolean = true) {
        query = new
        job?.cancel()
        refreshing = false
        if (!keepOld) items = emptyList()
        loading = true
        job = scope.launch {
            val cached = Page.serializer(RecipeSummary.serializer())
            if (items.isEmpty() && cacheKey != null)
                store.read(cacheKey, cached)?.let { items = it.items }
            fetch(1)
            if (cacheKey != null && error == null)
                store.write(cacheKey, cached, Page(items = items.take(30)))
        }
    }

    fun refresh(quiet: Boolean = false) {
        if (refreshing) return
        refreshing = !quiet
        job?.cancel()
        job = scope.launch {
            // Stay visible for a moment so that the ring does not just flash up.
            val seen = if (quiet) null else launch { delay(650) }
            fetch(1)
            seen?.join()
            refreshing = false
        }
    }

    fun more() {
        if (loading || page >= last || job?.isActive == true) return
        loading = true
        job = scope.launch { fetch(page + 1) }
    }

    private suspend fun fetch(number: Int) {
        attempt {
            val answer = store.api.recipes(query, number)
            page = number
            last = answer.totalPages
            total = answer.total
            shown = query
            items = if (number == 1) answer.items else (items + answer.items).distinctBy { it.id }
            error = null
        }
            .onFailure { error = it }
        // Not reached when cancelled, on purpose: the request that took over is still loading.
        loading = false
    }

    fun drop(id: String) {
        items = items.filterNot { it.id == id }
    }
}
