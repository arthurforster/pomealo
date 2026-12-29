package app.mealie.client.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface ImportState {
    data object Idle : ImportState
    data class Working(val message: String, val stage: Int) : ImportState
    data class Done(val recipe: Recipe) : ImportState
    data class Failed(val message: String) : ImportState
}

/** Importe laufen unabhängig vom Screen weiter; die Insel zeigt den Stand überall an. */
class ImportCenter(private val store: Store, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow<ImportState>(ImportState.Idle)
    val state: StateFlow<ImportState> = _state
    private var job: Job? = null

    val busy get() = _state.value is ImportState.Working

    fun start(intro: String, events: suspend () -> Flow<ImportEvent>) {
        if (busy) return
        _state.value = ImportState.Working(intro, 0)
        job = scope.launch {
            var finished = false
            try {
                events().collect { e ->
                    when (e) {
                        is ImportEvent.Progress -> {
                            val stage = (_state.value as? ImportState.Working)?.stage ?: 0
                            _state.value = ImportState.Working(e.message, stage + 1)
                        }
                        is ImportEvent.Done -> {
                            finished = true
                            _state.value = ImportState.Done(store.recipe(e.slug))
                            store.touchRecipes()
                        }
                        is ImportEvent.Failed -> { finished = true; _state.value = ImportState.Failed(e.message) }
                    }
                }
                if (!finished) _state.value = ImportState.Failed(LOST)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = ImportState.Failed(if (e is ApiException || finished) e.readable() else LOST)
                store.touchRecipes()
            }
        }
    }

    fun reset() { job?.cancel(); job = null; _state.value = ImportState.Idle }

    private companion object {
        const val LOST = "Die Verbindung ist abgerissen. Mealie arbeitet auf dem Server weiter, das Rezept taucht gleich in deiner Liste auf."
    }
}
