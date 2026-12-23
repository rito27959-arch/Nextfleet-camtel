package cm.camtel.nextfleet.designsystem.verif

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import cm.camtel.nextfleet.designsystem.NfTokens
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Les valeurs COMPILÉES (Kotlin généré) sont identiques aux valeurs résolues depuis la source DTCG. */
class JetonsCompilesTest {
    private fun resolu(theme: String): JSONObject {
        val dir = System.getProperty("nf.resolu") ?: error("propriété nf.resolu absente")
        return JSONObject(File(dir, "jetons-$theme.json").readText())
    }

    private fun hexVersCouleur(hex: String): Color {
        val h = hex.removePrefix("#")
        val rgb = h.substring(0, 6).toLong(16)
        val a = if (h.length == 8) h.substring(6, 8).toLong(16) else 0xFF
        return Color((a shl 24 or rgb).toInt())
    }

    @Test
    fun couleursIdentiquesALaSource() {
        for ((theme, valeurs) in listOf("clair" to NfTokens.Light, "sombre" to NfTokens.Dark)) {
            val json = resolu(theme)
            var n = 0
            for (nom in NfTokens.colorNames) {
                val attendu = hexVersCouleur(json.getString(nom))
                val compile = NfTokens.colorByName(valeurs.colors, nom)
                assertNotNull("$theme : $nom absent du Kotlin", compile)
                assertEquals("$theme : $nom", attendu, compile)
                n++
            }
            val couleursSource = json.keys().asSequence().count { it.startsWith("color.") }
            assertEquals("$theme : nombre de couleurs", couleursSource, n)
        }
    }

    @Test
    fun ciblesEtEspacements() {
        val json = resolu("clair")
        fun dp(nom: String) = Dp(json.getDouble(nom).toFloat())
        assertEquals(dp("size.target.standard"), NfTokens.Size.Target.standard)
        assertEquals(dp("size.target.field"), NfTokens.Size.Target.field)
        assertEquals(dp("size.target.driving"), NfTokens.Size.Target.driving)
        assertTrue(NfTokens.Size.Target.standard >= Dp(48f))
        assertTrue(NfTokens.Size.Target.field >= Dp(56f))
        assertTrue(NfTokens.Size.Target.driving >= Dp(76f))
        assertEquals(dp("space.4"), NfTokens.Space.s4)
    }

    @Test
    fun statutsOntFormeEtLibelle() {
        assertEquals(4, NfTokens.Status.all.size)
        assertEquals(4, NfTokens.Status.all.map { it.label }.toSet().size)
        assertEquals(4, NfTokens.Status.all.map { it.svgPath }.toSet().size)
        NfTokens.Status.all.forEach { assertTrue(it.label.isNotBlank() && it.svgPath.isNotBlank()) }
    }
}
