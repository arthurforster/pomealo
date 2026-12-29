package app.mealie.client.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.mealie.client.data.HomeNetwork
import kotlinx.coroutines.CompletableDeferred

/**
 * Asks for access to the home network and waits for the answer. Calls made while the question is
 * still open share its answer.
 */
@Composable
fun rememberHomeAccess(): suspend () -> Boolean {
    val pending = remember { arrayOfNulls<CompletableDeferred<Boolean>>(1) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            pending[0]?.complete(it)
            pending[0] = null
        }
    return remember(launcher) {
        {
            val answer =
                pending[0]
                    ?: CompletableDeferred<Boolean>().also {
                        pending[0] = it
                        launcher.launch(HomeNetwork.PERMISSION)
                    }
            answer.await()
        }
    }
}
