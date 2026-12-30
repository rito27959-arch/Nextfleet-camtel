package cm.camtel.nextfleet.designsystem.illustrations

// Généré par design-system/illustrations/source/genere.py : ne pas modifier à la main.
// Dépendance supplémentaire pour l'animation : androidx.compose.animation:animation-graphics (BOM Compose).

import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import cm.camtel.nextfleet.designsystem.R
import kotlinx.coroutines.delay

/** Les 8 illustrations d'états. Les ids correspondent à `illustrations.json`. */
enum class NfEtatIllustration(
    @DrawableRes val clair: Int,
    @DrawableRes val sombre: Int,
    @DrawableRes val animeClair: Int? = null,
    @DrawableRes val animeSombre: Int? = null,
    val cycleMs: Long = 0,
) {
    HorsLigne(R.drawable.nf_illu_hors_ligne_clair, R.drawable.nf_illu_hors_ligne_sombre, R.drawable.nf_illu_hors_ligne_anime_clair, R.drawable.nf_illu_hors_ligne_anime_sombre, 2400),
    ServeurInjoignable(R.drawable.nf_illu_serveur_injoignable_clair, R.drawable.nf_illu_serveur_injoignable_sombre),
    SynchroEnAttente(R.drawable.nf_illu_synchro_en_attente_clair, R.drawable.nf_illu_synchro_en_attente_sombre, R.drawable.nf_illu_synchro_en_attente_anime_clair, R.drawable.nf_illu_synchro_en_attente_anime_sombre, 2800),
    ListeVide(R.drawable.nf_illu_liste_vide_clair, R.drawable.nf_illu_liste_vide_sombre),
    AucunMessage(R.drawable.nf_illu_aucun_message_clair, R.drawable.nf_illu_aucun_message_sombre),
    RechercheVide(R.drawable.nf_illu_recherche_vide_clair, R.drawable.nf_illu_recherche_vide_sombre),
    ErreurInattendue(R.drawable.nf_illu_erreur_inattendue_clair, R.drawable.nf_illu_erreur_inattendue_sombre),
    AccesRefuse(R.drawable.nf_illu_acces_refuse_clair, R.drawable.nf_illu_acces_refuse_sombre);
}

/**
 * Illustration d'état. Décorative (`contentDescription = null`) : le titre affiché dessous porte le sens.
 * @param sombre passer `LocalDark.current` de l'app (le thème est choisi dans l'app, pas par le système).
 * @param animer `false` en conduite. L'animation est aussi coupée si « Supprimer les animations » est actif.
 */
@OptIn(ExperimentalAnimationGraphicsApi::class)
@Composable
fun NfIllustration(etat: NfEtatIllustration, sombre: Boolean, modifier: Modifier = Modifier, animer: Boolean = true) {
    val ctx = LocalContext.current
    val reduites = remember {
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val anime = if (sombre) etat.animeSombre else etat.animeClair
    if (!animer || reduites || anime == null) {
        Image(painterResource(if (sombre) etat.sombre else etat.clair), null, modifier, contentScale = ContentScale.Fit)
        return
    }
    // Un cycle AVD commence et finit dans le même état : on le rejoue en recréant le peintre à chaque tour.
    val image = AnimatedImageVector.animatedVectorResource(anime)
    var tour by remember { mutableIntStateOf(0) }
    key(tour) {
        var auBout by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            auBout = true
            delay(etat.cycleMs)
            tour++
        }
        Image(rememberAnimatedVectorPainter(image, auBout), null, modifier, contentScale = ContentScale.Fit)
    }
}
