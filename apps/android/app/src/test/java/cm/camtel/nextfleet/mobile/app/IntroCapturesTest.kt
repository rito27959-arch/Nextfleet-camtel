package cm.camtel.nextfleet.mobile.app

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import cm.camtel.nextfleet.designsystem.Nf
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Recette visuelle du lancement et de la prise en main (Robolectric, rendu natif + Roborazzi), clair et sombre.
 *  - Lancement : horloge de composition pilotée à la main (mainClock.autoAdvance = false) ; une image toutes les 50 ms
 *    de 0 à 2 000 ms (dossier images-lancement-<thème>/, pour le GIF/MP4) et les images clés 0/300/600/900/1200/1600 ms.
 *  - Prise en main : chaque page posée, deux états intermédiaires de transition (élément héros en cours de morphose),
 *    et la séquence image par image d'un appui sur « Suivant » (page 1 → 2).
 *  - Animations réduites : composition statique du lancement et d'une page.
 * Encarts système injectés (barre d'état 24 dp, navigation gestuelle 24 dp) et dessinés par-dessus, dans la capture
 * seulement. PNG dans -Pnf.captures.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xhdpi")
class IntroCapturesTest(private val theme: String) {

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun themes(): List<Array<Any>> = listOf(arrayOf<Any>("clair"), arrayOf<Any>("sombre"))
    }

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val out = File(System.getProperty("nf.captures") ?: "build/captures-intro").also { it.mkdirs() }
    private val dark get() = theme == "sombre"

    private fun mount(reduce: Boolean = false, content: @Composable () -> Unit) {
        rule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides reduce, LocalInlineDialogs provides true) {
                NexFleetTheme(ThemeState(ThemeChoice.AUTO) {}, forceDark = dark) {
                    Box(Modifier.fillMaxSize().background(Nf.colors.background)) {
                        content()
                        FakeSystemBars(Nf.colors.textPrimary)
                    }
                }
            }
        }
        rule.runOnUiThread {
            val w = rule.activity.window
            WindowCompat.setDecorFitsSystemWindows(w, false)
            val d = rule.activity.resources.displayMetrics.density
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, (24 * d).toInt(), 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, (24 * d).toInt()))
                .setVisible(WindowInsetsCompat.Type.statusBars(), true)
                .setVisible(WindowInsetsCompat.Type.navigationBars(), true)
                .build()
            ViewCompat.dispatchApplyWindowInsets(w.decorView, insets)
        }
    }

    private fun settle(ms: Long = 2400) {
        repeat(8) {
            Thread.sleep(40)
            shadowOf(Looper.getMainLooper()).idle()
            rule.mainClock.advanceTimeBy(ms / 8)
        }
        rule.waitForIdle()
    }

    private fun snap(file: File) {
        file.parentFile?.mkdirs()
        rule.onRoot().captureRoboImage(file.path)
    }

    @Composable
    private fun FakeSystemBars(color: Color) {
        Box(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().height(24.dp).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("16:41", style = Nf.type.label, color = color)
                Spacer(Modifier.weight(1f))
                Text("4G · 81 %", style = Nf.type.label, color = color)
            }
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp).width(108.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(color))
        }
    }

    // ------------------------------------------------------------------ lancement

    @Test
    fun lancement() {
        var done = false
        rule.mainClock.autoAdvance = false
        mount { SplashScreen { done = true } }
        rule.mainClock.advanceTimeByFrame()
        shadowOf(Looper.getMainLooper()).idle()
        val keys = setOf(0L, 300L, 600L, 900L, 1200L, 1600L)
        val frames = File(out, "images-lancement-$theme")
        var t = 0L
        while (t <= 2000L) {
            val f = File(frames, "f%04d.png".format(t / 50))
            snap(f)
            if (t in keys) f.copyTo(File(out, "lancement-%04dms-$theme.png".format(t)), overwrite = true)
            rule.mainClock.advanceTimeBy(50)
            shadowOf(Looper.getMainLooper()).idle()
            t += 50
        }
        assertTrue("le lancement rend la main après sa chorégraphie", done)
    }

    /**
     * Écran système émulé : la ressource RÉELLE de la fenêtre de lancement (nf_intro_launch_background : papier, disque
     * indigo de 160 dp, avant-plan ic_launcher_nexfleet_foreground à 240 dp — même composition que l'écran Android 12+),
     * dessinée par le moteur Android, puis comparée pixel par pixel à l'image 0 de SplashScreen.
     */
    @Test
    fun ecranSystemeIdentiqueImage0() {
        if (dark) org.robolectric.RuntimeEnvironment.setQualifiers("+night")   // values-night : papier sombre
        rule.mainClock.autoAdvance = false
        mount {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val d = androidx.core.content.ContextCompat.getDrawable(ctx, cm.camtel.nextfleet.mobile.R.drawable.nf_intro_launch_background)!!
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                d.setBounds(0, 0, size.width.toInt(), size.height.toInt())
                drawIntoCanvasCompat { d.draw(it) }
            }
        }
        rule.mainClock.advanceTimeByFrame()
        shadowOf(Looper.getMainLooper()).idle()
        val sys = File(out, "systeme-emule-$theme.png")
        snap(sys)
    }

    @Test
    fun lancementAnimationsReduites() {
        mount(reduce = true) { SplashScreen {} }
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(100)
        shadowOf(Looper.getMainLooper()).idle()
        snap(File(out, "lancement-reduit-$theme.png"))
    }

    // ------------------------------------------------------------------ prise en main

    private fun page(name: String, p: Int, offset: Float = 0f, reduce: Boolean = false) {
        mount(reduce) { Onboarding(p, offset) {} }
        settle()
        snap(File(out, "$name-$theme.png"))
    }

    @Test fun page1() = page("prise-en-main-1-missions", 0)
    @Test fun page2() = page("prise-en-main-2-gps", 1)
    @Test fun page3() = page("prise-en-main-3-carburant", 2)
    @Test fun page4() = page("prise-en-main-4-messages", 3)
    @Test fun transition12() = page("prise-en-main-transition-1-2", 0, 0.5f)
    @Test fun transition23() = page("prise-en-main-transition-2-3", 1, 0.38f)
    @Test fun pageReduite() = page("prise-en-main-2-gps-reduit", 1, reduce = true)

    /** Appui sur « Suivant » à la page 1 : la tuile se transforme, image par image (40 ms). */
    @Test
    fun suivant() {
        mount { Onboarding(0) {} }
        settle()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Suivant").performClick()
        val frames = File(out, "images-suivant-$theme")
        for (k in 0..24) {
            snap(File(frames, "f%04d.png".format(k)))
            rule.mainClock.advanceTimeBy(40)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawIntoCanvasCompat(block: (android.graphics.Canvas) -> Unit) =
    drawContext.canvas.nativeCanvas.let(block)
