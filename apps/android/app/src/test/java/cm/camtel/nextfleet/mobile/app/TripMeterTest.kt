package cm.camtel.nextfleet.mobile.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Distance de conduite : le premier point et les sauts impossibles ne comptent pas (défaut vu sur émulateur). */
class TripMeterTest {

    @Test
    fun premierPointEtSautDeContinentIgnores() {
        val m = TripMeter()
        // position par défaut du récepteur de l'émulateur (Californie), puis le vrai trajet à Yaoundé
        assertTrue(m.add(37.4220, -122.0841, 5.0, 0))
        assertFalse(m.add(3.8667, 11.5167, 5.0, 1_000))
        assertEquals(0.0, m.meters, 1e-9)
        // 40 points à ~15 m/s vers le sud : ≈ 2,4 km
        for (i in 1..40) assertTrue(m.add(3.8667 - i * 0.00055, 11.5167, 5.0, 1_000L + i * 1_000))
        assertEquals(2446.0, m.meters, 30.0)
    }

    @Test
    fun pointImprecisEtDesordreIgnores() {
        val m = TripMeter()
        m.add(3.8667, 11.5167, 5.0, 0)
        assertFalse(m.add(3.8600, 11.5167, 400.0, 1_000))   // précision 400 m
        assertFalse(m.add(3.8660, 11.5167, 5.0, -5))        // horodatage antérieur
        assertTrue(m.add(3.8662, 11.5167, 5.0, 2_000))
        assertEquals(55.6, m.meters, 1.0)
    }

    @Test
    fun dureeLisible() {
        assertEquals("0 min", durationLabel(30))
        assertEquals("43 min", durationLabel(43 * 60))
        assertEquals("1 h 05", durationLabel(65 * 60))
    }
}
