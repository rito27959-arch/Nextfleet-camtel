package cm.camtel.nextfleet.mobile.app

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.test.core.app.ApplicationProvider
import cm.camtel.nextfleet.designsystem.NfTokens
import cm.camtel.nextfleet.mobile.NexFleetApp
import cm.camtel.nextfleet.mobile.data.Repository
import cm.camtel.nextfleet.mobile.data.Session
import cm.camtel.nextfleet.mobile.tracking.FixesForCapture
import cm.camtel.nextfleet.mobile.tracking.TrackingState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.max
import kotlin.math.min

/** Règles de la revue QA vérifiées sur le rendu réel (Robolectric, graphismes natifs). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xhdpi")
class ReglesTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05; val lb = b.luminance() + 0.05
        return (max(la, lb) / min(la, lb)).toDouble()
    }

    private fun sameRgb(expected: Color, actual: Color) {
        val e = expected.toArgb(); val a = actual.toArgb()
        for (shift in listOf(16, 8, 0)) {
            val d = kotlin.math.abs(((e shr shift) and 0xFF) - ((a shr shift) and 0xFF))
            assertTrue("couleur rendue ${Integer.toHexString(a)} ≠ attendue ${Integer.toHexString(e)}", d <= 2)
        }
    }

    /** B1 : en conduite, la pilule d'action est la mandarine de nuit (driving.action) et son texte fait ≥ 7:1. */
    @Test
    fun pilluleDeConduiteEnMandarineDeNuit() {
        for (dark in listOf(false, true)) {
            val values = if (dark) NfTokens.Dark else NfTokens.Light
            assertTrue(contrast(values.colors.drivingOnAction, values.colors.drivingAction) >= 7.0)
        }
        rule.setContent {
            NexFleetTheme(ThemeState(ThemeChoice.CLAIR) {}, forceDark = false) {
                androidx.compose.foundation.layout.Column {
                    CompositionLocalProvider(LocalDriving provides true) {
                        PillButton("Arrivé à Obala", Modifier.testTag("conduite"), kind = PillKind.ACTION, height = Target.driving) {}
                    }
                    PillButton("Démarrer", Modifier.testTag("arret"), kind = PillKind.ACTION, height = Target.field) {}
                }
            }
        }
        rule.waitForIdle()
        // rendu logiciel de la fenêtre (Robolectric, graphismes natifs), puis lecture du pixel dans chaque pilule
        val root = rule.activity.window.decorView
        val bmp = android.graphics.Bitmap.createBitmap(root.width, root.height, android.graphics.Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { root.draw(android.graphics.Canvas(bmp)) }
        fun pixel(tag: String): Color {
            val b = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInWindow
            return Color(bmp.getPixel(b.center.x.toInt(), (b.top + b.height / 8).toInt()))
        }
        sameRgb(NfTokens.Light.colors.drivingAction, pixel("conduite"))
        sameRgb(NfTokens.Light.colors.expressiveMandarine, pixel("arret"))
    }

    private fun login(who: String): Session {
        FixesForCapture.status(0, 0)
        val app = NexFleetApp.get()
        app.logout()
        val s = app.repository(true, "").login(who, "demo".toCharArray())
        app.setSession(s)
        return s
    }

    /** B2 : mission en cours + missions illisibles (réseau) → « Ouvrir la conduite » et « Terminer » restent là. */
    @Test
    fun conduiteAccessibleMalgreUneErreurReseau() {
        val s = login("conducteur")
        val repo = NexFleetApp.get().repository()
        val st = TrackingState.of(ApplicationProvider.getApplicationContext())
        val r = repo.start("m-015", NOTICE, st.deviceId(), 61204.0)
        st.begin(r.mission.id, r.mission.reference, r.mission.startedAt, r.missionToken, r.gatewayUrl, true)
        var flow: MissionFlow? = null
        rule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                NexFleetTheme(ThemeState(ThemeChoice.CLAIR) {}, forceDark = false) {
                    val f = rememberMissionFlow(s, false); flow = f
                    DriverHome(s, f, {}, {}, { _, _ -> })
                }
            }
        }
        Thread.sleep(300); shadowOf(Looper.getMainLooper()).idle(); rule.waitForIdle()
        rule.runOnUiThread {
            flow!!.missions = null
            flow!!.failure = Repository.RepositoryException(Repository.RepositoryException.Kind.NETWORK, "Réseau indisponible")
            flow!!.error = "Réseau indisponible"
        }
        rule.waitForIdle()
        rule.onNodeWithText("Ouvrir la conduite").assertExists()
        rule.onNodeWithText("Terminer").assertExists()
        rule.onNodeWithText("La mission en cours reste accessible.").assertExists()
    }

    /** NF-70 et M2 : la prise en main ne demande AUCUNE autorisation (ni localisation, ni notifications). */
    @Test
    fun priseEnMainSansDemandeDAutorisation() {
        val src = File("src/main/java/cm/camtel/nextfleet/mobile/app/Onboarding.kt").readText()
        assertFalse(src.contains("rememberLauncherForActivityResult"))
        assertFalse(src.contains("RequestPermission"))
        assertFalse(src.contains("POST_NOTIFICATIONS"))
        assertFalse(src.contains("notifications vous préviennent", ignoreCase = true))
        assertEquals(true, src.contains("Ask.LATER"))
    }
}
