package app.mealie.client.data

import android.util.Log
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
            // Schon das Vorbereiten kann scheitern, etwa bei einer Datei ohne Leserecht: dann war nie etwas unterwegs.
            val flow = try { events() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
                Log.w("Import", "Datei nicht lesbar", e)
                _state.value = ImportState.Failed(UNREADABLE); return@launch
            }
            var started = false
            try {
                flow.collect { e ->
                    started = true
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
                Log.w("Import", "Import abgebrochen", e)
                _state.value = ImportState.Failed(if (e is ApiException || finished || !started) e.readable() else LOST)
                store.touchRecipes()
            }
        }
    }

    fun reset() { job?.cancel(); job = null; _state.value = ImportState.Idle }

    private companion object {
        const val UNREADABLE = "Die Datei ließ sich nicht öffnen. Speichere sie kurz auf dem Handy und wähle sie dann hier aus."
        const val LOST = "Die Verbindung ist abgerissen. Mealie arbeitet auf dem Server weiter, das Rezept taucht gleich in deiner Liste auf."
    }
}
