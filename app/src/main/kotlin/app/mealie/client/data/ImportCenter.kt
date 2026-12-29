package app.mealie.client.data

import android.util.Log
import app.mealie.client.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface ImportState {
    data object Idle : ImportState

    data class Working(val message: Txt, val stage: Int) : ImportState

    data class Done(val recipe: Recipe) : ImportState

    data class Failed(val message: Txt) : ImportState
}

/** Imports go on whatever screen is open; the dock shows how far they are. */
class ImportCenter(private val store: Store, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow<ImportState>(ImportState.Idle)
    val state: StateFlow<ImportState> = _state
    private var job: Job? = null

    val busy
        get() = _state.value is ImportState.Working

    fun start(intro: Txt, events: suspend () -> Flow<ImportEvent>) {
        if (busy) return
        _state.value = ImportState.Working(intro, 0)
        job = scope.launch {
            // Even the preparation can fail, for example if a file can't be read. Nothing was sent
            // then.
            attempt { events() }
                .onSuccess { follow(it) }
                .onFailure {
                    Log.w("Import", "File not readable", it)
                    _state.value = ImportState.Failed(txt(R.string.import_file_unreadable))
                }
        }
    }

    private suspend fun follow(events: Flow<ImportEvent>) {
        var started = false
        var finished = false
        attempt {
            events.collect { event ->
                started = true
                if (event !is ImportEvent.Progress) finished = true
                show(event)
            }
            if (!finished) _state.value = ImportState.Failed(txt(R.string.import_connection_lost))
        }
            .onFailure { e ->
                Log.w("Import", "Import failed", e)
                val cutOff = started && !finished && e !is ApiException
                _state.value =
                    ImportState.Failed(
                        if (cutOff) txt(R.string.import_connection_lost) else e.readable()
                    )
                // Mealie may have created the recipe all the same.
                store.touchRecipes()
            }
    }

    private suspend fun show(event: ImportEvent) {
        when (event) {
            is ImportEvent.Progress -> {
                val stage = (_state.value as? ImportState.Working)?.stage ?: 0
                _state.value = ImportState.Working(plain(event.message), stage + 1)
            }
            is ImportEvent.Done -> {
                _state.value = ImportState.Done(store.recipe(event.slug))
                store.touchRecipes()
            }
            is ImportEvent.Failed -> _state.value = ImportState.Failed(event.message)
        }
    }

    fun reset() {
        job?.cancel()
        job = null
        _state.value = ImportState.Idle
    }
}
