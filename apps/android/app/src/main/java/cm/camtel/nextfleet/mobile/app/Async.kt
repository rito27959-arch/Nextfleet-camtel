package cm.camtel.nextfleet.mobile.app

import cm.camtel.nextfleet.mobile.NexFleetApp
import cm.camtel.nextfleet.mobile.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Appel bloquant du dépôt (réseau) hors du fil d'interface ; l'erreur est rendue lisible. */
suspend fun <T> io(block: (Repository) -> T): Result<T> = withContext(Dispatchers.IO) {
    try {
        val repo = NexFleetApp.get().repository() ?: throw IllegalStateException("Session expirée : reconnectez-vous.")
        Result.success(block(repo))
    } catch (e: Exception) {
        Result.failure(e)
    }
}

fun Throwable.readable(): String = message?.takeIf { it.isNotBlank() } ?: "Une erreur est survenue. Réessayez."
