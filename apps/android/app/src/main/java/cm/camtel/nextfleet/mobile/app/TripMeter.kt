package cm.camtel.nextfleet.mobile.app

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Compteur de distance de la conduite, robuste aux positions aberrantes du GPS.
 *
 * Constaté sur émulateur (et possible sur téléphone au premier verrouillage) : la toute première position est celle
 * d'un autre lieu (dernière position connue, valeur par défaut du récepteur), puis le vrai point arrive : un « saut »
 * de milliers de kilomètres ajouté d'un coup (« 13 348,3 km parcourus »). Règles :
 *  - le premier point ne compte jamais : il sert seulement d'origine ;
 *  - un point imprécis (précision annoncée au-delà de [maxAccuracyM]) est ignoré ;
 *  - un segment dont la vitesse implicite dépasse [maxSpeedMps] (≈ 250 km/h) est un saut : il n'est pas compté et le
 *    nouveau point devient la nouvelle origine (le véhicule a « réapparu » ailleurs) ;
 *  - un point arrivé dans le désordre (horodatage antérieur) est ignoré.
 */
class TripMeter(private val maxSpeedMps: Double = 70.0, private val maxAccuracyM: Double = 50.0) {
    var meters: Double = 0.0
        private set
    private var lastLat = 0.0
    private var lastLon = 0.0
    private var lastT = 0L
    private var has = false

    /** Ajoute une position ; renvoie vrai si elle a été retenue (origine ou segment compté). */
    fun add(lat: Double, lon: Double, accuracyM: Double, timeMs: Long): Boolean {
        if (accuracyM.isNaN() || accuracyM > maxAccuracyM) return false
        if (!has) { origin(lat, lon, timeMs); return true }
        if (timeMs < lastT) return false
        val d = haversine(lastLat, lastLon, lat, lon)
        val dt = (timeMs - lastT) / 1000.0
        // dt nul ou très court : on tolère 1 s minimum pour ne pas rejeter des positions groupées
        if (d / dt.coerceAtLeast(1.0) > maxSpeedMps) { origin(lat, lon, timeMs); return false }
        meters += d
        origin(lat, lon, timeMs)
        return true
    }

    fun reset() { meters = 0.0; has = false }

    private fun origin(lat: Double, lon: Double, t: Long) { lastLat = lat; lastLon = lon; lastT = t; has = true }

    companion object {
        fun haversine(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6_371_000.0
            val dLat = (lat2 - lat1) * PI / 180
            val dLon = (lon2 - lon1) * PI / 180
            val a = sin(dLat / 2) * sin(dLat / 2) + cos(lat1 * PI / 180) * cos(lat2 * PI / 180) * sin(dLon / 2) * sin(dLon / 2)
            return 2 * r * asin(sqrt(a.coerceIn(0.0, 1.0)))
        }
    }
}

/** Durée en route, lisible d'un coup d'œil : « 12 min », « 1 h 05 ». */
fun durationLabel(seconds: Long): String {
    val m = (seconds / 60).coerceAtLeast(0)
    return if (m < 60) "$m min" else "${m / 60} h %02d".format(m % 60)
}
