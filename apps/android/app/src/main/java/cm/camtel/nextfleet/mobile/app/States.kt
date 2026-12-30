package cm.camtel.nextfleet.mobile.app

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import cm.camtel.nextfleet.designsystem.Nf
import cm.camtel.nextfleet.designsystem.illustrations.NfEtatIllustration
import cm.camtel.nextfleet.designsystem.illustrations.NfIllustration
import cm.camtel.nextfleet.mobile.data.Repository
import org.json.JSONObject

/*
 * États illustrés (hors-ligne, serveur injoignable, synchro en attente, liste vide, aucun message, recherche sans
 * résultat, erreur, accès refusé) : illustrations GÉNÉRÉES du design system (design-system/illustrations, module
 * :designsystem) et textes de illustrations.json, copié tel quel dans les assets à la construction.
 */

/** Identifiant de illustrations.json pour chaque état. */
val NfEtatIllustration.id: String
    get() = when (this) {
        NfEtatIllustration.HorsLigne -> "hors-ligne"
        NfEtatIllustration.ServeurInjoignable -> "serveur-injoignable"
        NfEtatIllustration.SynchroEnAttente -> "synchro-en-attente"
        NfEtatIllustration.ListeVide -> "liste-vide"
        NfEtatIllustration.AucunMessage -> "aucun-message"
        NfEtatIllustration.RechercheVide -> "recherche-vide"
        NfEtatIllustration.ErreurInattendue -> "erreur-inattendue"
        NfEtatIllustration.AccesRefuse -> "acces-refuse"
    }

class EtatTextes(val titre: String, val texte: String, val action: String?, val secondaire: String?, val citron: Boolean)

object EtatsTextes {
    @Volatile private var cache: Map<String, EtatTextes>? = null

    fun of(ctx: Context, etat: NfEtatIllustration): EtatTextes? {
        val all = cache ?: runCatching {
            val json = JSONObject(ctx.assets.open("illustrations.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
            val arr = json.getJSONArray("illustrations")
            (0 until arr.length()).associate { i ->
                val o = arr.getJSONObject(i)
                o.getString("id") to EtatTextes(o.getString("titre"), o.getString("texte"),
                    o.optJSONObject("action")?.optString("libelle"), o.optJSONObject("action_secondaire")?.optString("libelle"),
                    o.optBoolean("contient_citron"))
            }
        }.getOrNull()?.also { cache = it }
        return all?.get(etat.id)
    }
}

/** Remplace les variables {…} du JSON (heure, n, jour, requete, code, role). */
private fun String.fill(vars: Map<String, String>): String = vars.entries.fold(this) { acc, (k, v) -> acc.replace("{$k}", v) }

/** L'état illustré à afficher pour une erreur du dépôt. */
fun Throwable.etat(): NfEtatIllustration = when ((this as? Repository.RepositoryException)?.kind) {
    Repository.RepositoryException.Kind.NETWORK -> NfEtatIllustration.HorsLigne
    Repository.RepositoryException.Kind.SERVER -> NfEtatIllustration.ServeurInjoignable
    Repository.RepositoryException.Kind.FORBIDDEN, Repository.RepositoryException.Kind.UNAUTHORIZED -> NfEtatIllustration.AccesRefuse
    else -> NfEtatIllustration.ErreurInattendue
}

/** Code court à citer en cas de signalement (type d'erreur + empreinte du message). */
fun Throwable.code(): String = "E-" + ((this as? Repository.RepositoryException)?.kind?.ordinal ?: 9) +
    "%03d".format(kotlin.math.abs((message ?: javaClass.simpleName).hashCode()) % 1000)

/**
 * État illustré : illustration (240 dp, décorative), titre, texte, action principale en mandarine (l'unique de la
 * vue), action secondaire en lien. Animée seulement hors conduite et si les animations ne sont pas réduites.
 * Si l'illustration contient du citron, l'écran ne doit pas afficher d'autre surface citron (voir [citronFor]).
 */
@Composable
fun EtatIllustre(
    etat: NfEtatIllustration, modifier: Modifier = Modifier, vars: Map<String, String> = emptyMap(),
    onAction: (() -> Unit)? = null, onSecondaire: (() -> Unit)? = null, detail: String? = null,
    /** ACTION (mandarine) si c'est l'unique action de la vue ; QUIET si l'écran porte déjà son action principale. */
    actionKind: PillKind = PillKind.ACTION,
) {
    val c = Nf.colors
    val ctx = LocalContext.current
    val t = remember(etat) { EtatsTextes.of(ctx, etat) }
    Column(modifier.fillMaxWidth().padding(vertical = Space.s4), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.s3)) {
        NfIllustration(etat, sombre = LocalDark.current, modifier = Modifier.size(width = IllustrationWidth, height = IllustrationHeight),
            animer = motionOn())
        Text(t?.titre?.fill(vars) ?: "", style = Nf.type.title, color = c.textPrimary, textAlign = TextAlign.Center)
        Text(t?.texte?.fill(vars) ?: "", style = Nf.type.body, color = c.textSecondary, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = Space.s2))
        if (detail != null) Text(detail, style = Nf.type.caption, color = c.textTertiary, textAlign = TextAlign.Center)
        if (onAction != null && t?.action != null) {
            Spacer(Modifier.height(Space.s1))
            PillButton(t.action, Modifier.fillMaxWidth(), kind = actionKind, height = Target.field, onClick = onAction)
        }
        if (onSecondaire != null && t?.secondaire != null) TextLink(t.secondaire, onClick = onSecondaire)
    }
}

/** Taille conseillée par illustrations.json (240 dp, cadre 320 × 240). */
val IllustrationWidth = Target.driving * 3 + Space.s3
val IllustrationHeight = Target.driving * 2 + Space.s6 + Space.s1

/** L'illustration de cet état contient-elle du citron ? (Alors l'écran n'a pas d'autre surface citron.) */
fun citronFor(ctx: Context, etat: NfEtatIllustration): Boolean = EtatsTextes.of(ctx, etat)?.citron ?: false
