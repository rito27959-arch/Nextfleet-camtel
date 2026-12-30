package cm.camtel.nextfleet.desktop.map3d;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Copie la page 3D embarquée dans un dossier local (une page file:// est nécessaire à Chromium). */
public final class Map3DPage {

    static final String[] FILES = {"index.html", "nextfleet-map.js", "nextfleet-map.css", "style-jour.js", "style-sombre.js",
            "vendor/maplibre-gl.js", "vendor/maplibre-gl.css", "vendor/LICENSE-maplibre-gl.txt"};

    private Map3DPage() { }

    public static String url(boolean reducedMotion) throws IOException {
        return url(reducedMotion, false);
    }

    /** {@code dark} : style « Haute tension » sombre au premier affichage (ensuite {@code nf.setTheme}). */
    public static String url(boolean reducedMotion, boolean dark) throws IOException {
        Path dir = Path.of(System.getProperty("user.home"), ".nexfleet", "map3d-" + cm.camtel.nextfleet.desktop.AppVersion.CURRENT);
        for (String f : FILES) {
            Path target = dir.resolve(f);
            Files.createDirectories(target.getParent());
            try (InputStream in = Map3DPage.class.getResourceAsStream("/cm/camtel/nextfleet/desktop/map3d/" + f)) {
                if (in == null) throw new IOException("ressource manquante : " + f);
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        return dir.resolve("index.html").toUri() + "?theme=" + (dark ? "sombre" : "jour") + (reducedMotion ? "&reduced=1" : "");
    }
}
