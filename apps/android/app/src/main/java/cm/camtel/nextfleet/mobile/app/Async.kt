package cm.camtel.nextfleet.mobile.app

import cm.camtel.nextfleet.mobile.NexFleetApp
import cm.camtel.nextfleet.mobile.data.Repository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** Appel bloquant du dépôt (réseau) hors du fil d'interface ; l'erreur est rendue lisible. */
suspend fun <T> io(block: (Repository) -> T): Result<T> {
    val r: Result<T> = withContext(Dispatchers.IO) {
        try {
            val repo = NexFleetApp.get().repository() ?: throw IllegalStateException("Session expirée : reconnectez-vous.")
            Result.success(block(repo))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    // 401 sur une vraie session serveur : elle a expiré (NF_SESSION_TTL) ; retour à la connexion, identifiant prérempli
    val e = r.exceptionOrNull()
    if (e is Repository.RepositoryException && e.kind == Repository.RepositoryException.Kind.UNAUTHORIZED) {
        val s = NexFleetApp.get().session()
        if (s != null && !s.demo) { NexFleetApp.get().expireSession(); SessionEvents.expired = true }
    }
    return r
}

/** Événements de session observés par l'activité (expiration constatée pendant l'usage). */
object SessionEvents {
    var expired by androidx.compose.runtime.mutableStateOf(false)
}

fun Throwable.readable(): String = message?.takeIf { it.isNotBlank() } ?: "Une erreur est survenue. Réessayez."
