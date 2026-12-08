package cm.camtel.nextfleet.mobile.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import cm.camtel.nextfleet.domain.security.Role;
import cm.camtel.nextfleet.mobile.NexFleetApp;
import cm.camtel.nextfleet.mobile.R;
import cm.camtel.nextfleet.mobile.data.Models;
import cm.camtel.nextfleet.mobile.data.Repository;

/**
 * Connexion (NF-01) au serveur NexFleet (HTTPS, adresse de production livrée, modifiable). Le mode démonstration (données
 * fictives) n'est plus proposé : il reste accessible pour les formations en touchant sept fois l'icône.
 * Message d'échec générique ; le mot de passe n'est jamais conservé.
 */
public final class LoginActivity extends Activity {

    private EditText server, login, password;
    private TextView error;
    private Button submit, modeDemo, modeServer;
    private boolean demo = false;
    private int taps;
    private LinearLayout segRow, demoBlock;
    private TextView serverLine;

    @Override
    protected void onCreate(Bundle state) {
        setTheme(cm.camtel.nextfleet.mobile.R.style.Theme_NexFleet);   // fin de l'écran de lancement
        super.onCreate(state);
        if (android.os.Build.VERSION.SDK_INT >= 31 && Motion.enabled()) {
            // sortie de l'écran de lancement : le logo grandit et s'efface pendant que la connexion apparaît
            getSplashScreen().setOnExitAnimationListener(view -> view.animate().alpha(0f).scaleX(1.18f).scaleY(1.18f)
                    .setDuration(320).setInterpolator(Motion.EASE_OUT).withEndAction(view::remove).start());
        }
        // Recette visuelle automatisée (CI, APK de débogage UNIQUEMENT) : connexion de démonstration par intention.
        String auto = isDebuggable() ? getIntent().getStringExtra("captureDemoLogin") : null;
        if (auto != null && Models.demoLogins().contains(auto)) {
            NexFleetApp.get().logout();
            NexFleetApp.get().setSession(NexFleetApp.get().repository(true, "").login(auto, "demo".toCharArray()));
            startActivity(new Intent(this, MainActivity.class).putExtra("captureTab", getIntent().getIntExtra("captureTab", 0))
                    .putExtra("captureThread", getIntent().getStringExtra("captureThread"))
                    .putExtra("captureModel", getIntent().getStringExtra("captureModel")));
            finish();
            return;
        }
        if (NexFleetApp.get().session() != null) {
            open();
            return;
        }
        AppUpdater.check(this);   // mise à jour annoncée par le serveur, avant même la connexion
        LinearLayout col = Ui.column(this, 14);
        col.setPadding(Ui.dp(this, 24), Ui.dp(this, 28), Ui.dp(this, 24), Ui.dp(this, 24));

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.mipmap.ic_launcher);
        icon.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 72), Ui.dp(this, 72)));
        icon.setBackground(Ui.rounded(this, Ui.NAVY, 20));
        icon.setClipToOutline(true);
        icon.setElevation(Ui.dp(this, 6));
        icon.setOnClickListener(v -> {
            if (++taps == 7) {
                segRow.setVisibility(View.VISIBLE);
                android.widget.Toast.makeText(this, "Mode démonstration (formation) disponible.", android.widget.Toast.LENGTH_SHORT).show();
            }
        });
        col.addView(brandHero(icon));
        col.addView(Ui.largeTitle(this, "Bienvenue"));
        col.addView(Ui.muted(this, "NexFleet CAMTEL — missions, carburant, atelier, messages et suivi du parc.", 15));

        LinearLayout seg = Ui.row(this, 0);
        seg.setBackground(Ui.rounded(this, Ui.FILL, 999));
        seg.setPadding(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
        modeDemo = segment("Démonstration", v -> setMode(true));
        modeServer = segment("Serveur NexFleet", v -> setMode(false));
        seg.addView(modeDemo, new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f));
        seg.addView(modeServer, new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f));
        segRow = seg;
        seg.setVisibility(View.GONE);
        col.addView(seg);

        server = field("Adresse du serveur (https://…)", InputType.TYPE_TEXT_VARIATION_URI);
        server.setText(cm.camtel.nextfleet.mobile.data.ServerConfig.url(this));
        serverLine = Ui.muted(this, "", 13);
        serverLine.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        serverLine.setOnClickListener(v -> {
            server.setVisibility(server.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            if (server.getVisibility() == View.VISIBLE) server.requestFocus();
        });
        serverLine.setContentDescription("Modifier l'adresse du serveur");
        col.addView(serverLine);
        login = field("Identifiant", InputType.TYPE_TEXT_VARIATION_NORMAL);
        password = field("Mot de passe", InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setImeOptions(EditorInfo.IME_ACTION_DONE);
        password.setOnEditorActionListener((v, id, e) -> {
            attempt();
            return true;
        });
        col.addView(server);
        LinearLayout group = Ui.group(this);
        group.addView(login);
        View hair = new View(this);
        hair.setBackgroundColor(Ui.SEPARATOR);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1);
        hp.leftMargin = Ui.dp(this, 16);
        group.addView(hair, hp);
        group.addView(password);
        col.addView(group);

        error = Ui.text(this, "", 13, Ui.RED, NexFleetApp.get().regular());
        error.setVisibility(View.GONE);
        col.addView(error);
        submit = Ui.button(this, "Se connecter", Ui.Style.FILLED, v -> attempt());
        col.addView(submit);

        demoBlock = Ui.column(this, 6);
        TextView demoHeader = Ui.text(this, "COMPTES DE DÉMONSTRATION · MOT DE PASSE « demo »", 13, Ui.MUTED, NexFleetApp.get().regular());
        demoHeader.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), 0, 0);
        demoBlock.addView(demoHeader);
        LinearLayout accounts = Ui.group(this);
        String[][] demoRoles = {{"conducteur", "DRIVER"}, {"gestionnaire", "FLEET_MANAGER"}, {"maintenance", "MAINTENANCE"}, {"controleur", "CONTROLLER"}};
        for (String[] a : demoRoles) {
            if (!Models.demoLogins().contains(a[0])) continue;
            Role r = Role.valueOf(a[1]);
            if (accounts.getChildCount() > 0) accounts.addView(Ui.separator(this, 16));
            LinearLayout row = Ui.row(this, 12);
            row.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            row.setMinimumHeight(Ui.dp(this, 56));
            LinearLayout txt = Ui.column(this, 2);
            txt.addView(Ui.headline(this, r.label));
            txt.addView(Ui.muted(this, a[0], 12));
            row.addView(txt, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Ui.text(this, "›", 22, Ui.TERTIARY, NexFleetApp.get().regular()));
            row.setOnClickListener(v -> {
                setMode(true);
                login.setText(a[0]);
                password.setText("demo");
                attempt();
            });
            row.setContentDescription("Se connecter avec le compte de démonstration " + r.label);
            accounts.addView(row);
        }
        demoBlock.addView(accounts);
        col.addView(demoBlock);
        TextView forgot = Ui.text(this, "Mot de passe oublié ?", 15, Ui.ACCENT_TEXT, NexFleetApp.get().regular());
        forgot.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), 0, Ui.dp(this, 6));
        forgot.setOnClickListener(v -> Ui.alert(this, "Mot de passe oublié", "Contactez l'administrateur NexFleet de votre direction : "
                + "il vous remet un mot de passe provisoire, que vous remplacez à la première connexion.", null, "OK", null));
        col.addView(forgot);
        col.addView(Ui.muted(this, "Compte remis par l'administrateur NexFleet de votre direction.", 12));

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.addView(col);
        sv.setBackground(Ui.backdrop());
        Ui.applyInsets(sv, true, true);
        setContentView(sv);
        setMode(false);
    }

    /** Bandeau de marque CAMTEL : dégradé encre → bleu, itinéraires animés, logo CAMTEL officiel s'il est fourni. */
    private View brandHero(ImageView icon) {
        android.widget.FrameLayout hero = new android.widget.FrameLayout(this);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR, new int[]{Ui.INK, Ui.NAVY, 0xFF0047A0});
        g.setCornerRadius(Ui.dp(this, 28));
        hero.setBackground(g);
        hero.setClipToOutline(true);
        hero.setElevation(Ui.dp(this, 8));
        hero.addView(new RouteFieldView(this, 11, 6), new android.widget.FrameLayout.LayoutParams(-1, -1));
        LinearLayout in = Ui.column(this, 10);
        in.setPadding(Ui.dp(this, 22), Ui.dp(this, 22), Ui.dp(this, 22), Ui.dp(this, 20));
        in.addView(icon);
        TextView pitch = Ui.text(this, "Votre flotte,\nen un regard.", 28, android.graphics.Color.WHITE, NexFleetApp.get().display());
        in.addView(pitch);
        in.addView(camtelMark());
        hero.addView(in);
        return hero;
    }

    /** Logo officiel (res/drawable/camtel_logo_blanc.png) s'il a été déposé, sinon le mot « CAMTEL » en texte. */
    private View camtelMark() {
        int id = getResources().getIdentifier("camtel_logo_blanc", "drawable", getPackageName());
        if (id != 0) {
            ImageView v = new ImageView(this);
            v.setImageResource(id);
            v.setAdjustViewBounds(true);
            v.setContentDescription("CAMTEL");
            v.setLayoutParams(new LinearLayout.LayoutParams(-2, Ui.dp(this, 22)));
            return v;
        }
        TextView t = Ui.text(this, "CAMTEL  ·  Business Unit Transport", 12, 0xFFA9C7EA, NexFleetApp.get().semibold());
        return t;
    }

    private Button segment(String label, View.OnClickListener l) {
        Button b = Ui.button(this, label, Ui.Style.PLAIN, l);
        b.setTextSize(13);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        return b;
    }

    private void setMode(boolean d) {
        demo = d;
        server.setVisibility(View.GONE);
        serverLine.setVisibility(d ? View.GONE : View.VISIBLE);
        demoBlock.setVisibility(d ? View.VISIBLE : View.GONE);
        String host = android.net.Uri.parse(server.getText().toString().trim()).getHost();
        serverLine.setText("Serveur : " + (host == null ? "non configuré" : host) + " · Modifier");
        modeDemo.setBackground(d ? Ui.rounded(this, Ui.SURFACE, 999) : null);
        modeServer.setBackground(!d ? Ui.rounded(this, Ui.SURFACE, 999) : null);
        modeDemo.setElevation(d ? Ui.dp(this, 2) : 0);
        modeServer.setElevation(!d ? Ui.dp(this, 2) : 0);
        modeDemo.setTextColor(Ui.TEXT);
        modeServer.setTextColor(Ui.TEXT);
    }

    private EditText field(String hint, int variation) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | variation);
        e.setTypeface(NexFleetApp.get().regular());
        e.setTextSize(16);
        e.setTextColor(Ui.TEXT);
        e.setHintTextColor(Ui.TERTIARY);
        e.setBackground(null);
        e.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        e.setMinHeight(Ui.dp(this, 52));
        e.setGravity(Gravity.CENTER_VERTICAL);
        if (variation == InputType.TYPE_TEXT_VARIATION_URI) e.setBackground(Ui.rounded(this, Ui.SURFACE, 16));
        return e;
    }

    private void attempt() {
        String l = login.getText().toString().trim();
        char[] p = password.getText().toString().toCharArray();
        String url = server.getText().toString().trim().replaceAll("/+$", "");
        if (l.isEmpty() || p.length == 0 || (!demo && !cm.camtel.nextfleet.mobile.data.ServerConfig.valid(url))) {
            showError(!demo && !cm.camtel.nextfleet.mobile.data.ServerConfig.valid(url) ? "Indiquez l'adresse HTTPS du serveur NexFleet."
                    : "Renseignez l'identifiant et le mot de passe.");
            if (!demo) server.setVisibility(View.VISIBLE);
            return;
        }
        if (!demo) cm.camtel.nextfleet.mobile.data.ServerConfig.save(this, url);
        error.setVisibility(View.GONE);
        submit.setEnabled(false);
        submit.setText("Connexion…");
        Repository repo = NexFleetApp.get().repository(demo, url);
        Ui.async(() -> repo.login(l, p), s -> {
            NexFleetApp.get().setSession(s);
            password.setText("");
            if (s.mustChangePassword) {
                startActivity(new Intent(this, ChangePasswordActivity.class).putExtra("forced", true));
                finish();
            } else {
                open();
            }
        }, e -> {
            submit.setEnabled(true);
            submit.setText("Se connecter");
            password.setText("");
            boolean network = e instanceof Repository.RepositoryException
                    && ((Repository.RepositoryException) e).kind == Repository.RepositoryException.Kind.NETWORK;
            showError(network ? e.getMessage() : "Identifiant ou mot de passe incorrect.");
        });
    }

    private void showError(String m) {
        error.setText(m);
        error.setVisibility(View.VISIBLE);
        // refus : secousse du formulaire et vibration de refus, comme un mot de passe erroné sur iOS
        View target = password != null && password.getParent() instanceof View ? (View) password.getParent() : error;
        Motion.reject(target);
        Motion.shake(target);
    }

    private boolean isDebuggable() {
        return (getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0;
    }

    private void open() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
