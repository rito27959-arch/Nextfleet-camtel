package cm.camtel.nextfleet.desktop;

import cm.camtel.nextfleet.desktop.ui.AppShell;
import cm.camtel.nextfleet.desktop.ui.Theme;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** Intégration du design system « Haute tension » dans le client bureau. */
class DesignSystemTest {

    private static final Path APP = locate();
    private static final Path RES = APP.resolve("src/main/resources/cm/camtel/nextfleet/desktop");
    private static final Path DS = APP.resolve("../../design-system/build/javafx").normalize();

    private static Path locate() {
        Path p = Path.of("").toAbsolutePath();
        if (Files.isDirectory(p.resolve("apps/desktop-javafx"))) return p.resolve("apps/desktop-javafx");
        return p;
    }

    @Test
    @DisplayName("Jetons, polices et illustrations du bureau = copies exactes du design system (aucune retouche)")
    void tokensAreTheGeneratedOnes() throws IOException {
        assertArrayEquals(Files.readAllBytes(DS.resolve("nexfleet-jetons.css")), Files.readAllBytes(RES.resolve("ds/nexfleet-jetons.css")));
        for (String f : cm.camtel.nextfleet.designsystem.NfJetons.POLICES) {
            assertArrayEquals(Files.readAllBytes(DS.resolve("polices/" + f)), Files.readAllBytes(RES.resolve("ds/polices/" + f)), f);
        }
        assertArrayEquals(Files.readAllBytes(DS.resolve("cm/camtel/nextfleet/designsystem/NfJetons.java")),
                Files.readAllBytes(APP.resolve("src/main/java/cm/camtel/nextfleet/designsystem/NfJetons.java")));
        Path illu = DS.resolve("../../illustrations").normalize();
        assertArrayEquals(Files.readAllBytes(illu.resolve("bureau/java/cm/camtel/nextfleet/designsystem/illustrations/NfIllustrations.java")),
                Files.readAllBytes(APP.resolve("src/main/java/cm/camtel/nextfleet/designsystem/illustrations/NfIllustrations.java")));
        assertArrayEquals(Files.readAllBytes(illu.resolve("illustrations.json")), Files.readAllBytes(RES.resolve("ds/illustrations/illustrations.json")));
    }

    @Test
    @DisplayName("Feuille de l'application : aucune couleur littérale, uniquement les variables -nf-color-…")
    void stylesheetUsesOnlyTokens() throws IOException {
        String css = Files.readString(RES.resolve("nextfleet.css")).replaceAll("(?s)/\\*.*?\\*/", "");
        Matcher hex = Pattern.compile("#[0-9A-Fa-f]{3,8}\\b|rgba?\\(|hsla?\\(|\\b(white|black)\\b").matcher(css);
        assertFalse(hex.find(), () -> "couleur littérale : " + hex.group());
        Matcher var = Pattern.compile("-nf-[a-z0-9-]+").matcher(css);
        String tokens = Files.readString(RES.resolve("ds/nexfleet-jetons.css"));
        while (var.find()) assertTrue(tokens.contains(var.group() + ":"), "variable inconnue : " + var.group());
    }

    @Test
    @DisplayName("Mandarine et citron ne sont jamais une couleur de texte (aplats uniquement)")
    void flatColoursNeverText() throws IOException {
        String css = Files.readString(RES.resolve("nextfleet.css"));
        Matcher m = Pattern.compile("-fx-(text-fill|fill)\\s*:\\s*-nf-color-(expressive-(mandarine|citron)|driving-highlight)\\s*;").matcher(css);
        // -fx-fill n'est autorisé que sur des formes (disques, barres), jamais sur du texte : on contrôle le sélecteur
        while (m.find()) {
            String before = css.substring(0, m.start());
            String selector = before.substring(before.lastIndexOf('}') + 1, before.lastIndexOf('{')).trim();
            assertFalse(m.group(1).equals("text-fill"), "aplat en texte : " + selector);
            assertFalse(selector.matches(".*(label|title|text|caption|kicker).*"), "aplat sur un sélecteur de texte : " + selector);
        }
    }

    @Test
    @DisplayName("Thème Auto : clair de 6 h à 18 h 30, sombre ensuite")
    void autoTheme() {
        assertTrue(Theme.darkAt(LocalTime.of(5, 59)));
        assertFalse(Theme.darkAt(LocalTime.of(6, 0)));
        assertFalse(Theme.darkAt(LocalTime.of(18, 29)));
        assertTrue(Theme.darkAt(LocalTime.of(18, 30)));
        assertTrue(Theme.darkAt(LocalTime.of(23, 0)));
    }

    @Test
    @DisplayName("Navigation en pilules : chaque écran appartient à exactement une rubrique")
    void everySectionHasARubrique() {
        for (AppShell.Section s : AppShell.Section.values()) {
            long n = java.util.Arrays.stream(AppShell.Rubrique.values()).filter(r -> AppShell.screensOf(r).contains(s)).count();
            assertEquals(1, n, s.name());
        }
        assertEquals(AppShell.Rubrique.CARTE, AppShell.rubriqueOf(AppShell.Section.TRACKING));
        assertEquals(AppShell.Rubrique.PLANNING, AppShell.rubriqueOf(AppShell.Section.BOOKINGS));
        assertEquals(AppShell.Rubrique.ATELIER, AppShell.rubriqueOf(AppShell.Section.STOCK));
        assertEquals(AppShell.Rubrique.REGLAGES, AppShell.rubriqueOf(AppShell.Section.AUDIT));
    }
}
