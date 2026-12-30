// Analyses partagées par les tests et la documentation générée : contrastes, daltonisme.
import { contraste, composer, deltaE2000, luminance, simuler } from './couleur.mjs';
import { couleur } from './jetons.mjs';

/** Toutes les mesures de contraste déclarées dans le contrat, pour un thème. */
export function mesurerContrastes(theme, contrat) {
  const out = [];
  for (const p of contrat.paires) {
    const seuil = contrat.seuils[p.niveau];
    if (seuil == null) throw new Error(`niveau inconnu dans le contrat : ${p.niveau}`);
    for (const fond of p.fonds) {
      const t = couleur(theme, p.texte);
      if (p.verre) {
        const a = theme.get(p.verre.opacite).valeur;
        const teinte = { ...couleur(theme, fond), a };
        for (const dessous of p.verre.dessous) {
          const f = composer(teinte, couleur(theme, dessous));
          const r = contraste(t, f);
          out.push({ texte: p.texte, fond: `${fond} (opacité ${a}) sur ${dessous}`, niveau: p.niveau, seuil, rapport: r, ok: r >= seuil, note: p.note });
        }
      } else {
        const r = contraste(t, couleur(theme, fond));
        out.push({ texte: p.texte, fond, niveau: p.niveau, seuil, rapport: r, ok: r >= seuil, note: p.note });
      }
    }
  }
  // Règle implicite : tout « …on-X » est lu sur son frère « …X » (y compris les jetons ajoutés par une direction).
  const deja = new Set(out.map((m) => `${m.texte}|${m.fond}`));
  for (const j of theme.values()) {
    if (j.type !== 'color' || !j.chemin.startsWith('color.')) continue;
    const m = /^(.*\.)on-([^.]+)$/.exec(j.chemin);
    if (!m || !theme.has(m[1] + m[2])) continue;
    const fond = m[1] + m[2];
    if (deja.has(`${j.chemin}|${fond}`)) continue;
    const niveau = j.chemin.startsWith('color.driving.') ? 'pleinSoleil' : 'texte';
    const seuil = contrat.seuils[niveau];
    const r = contraste(couleur(theme, j.chemin), couleur(theme, fond));
    out.push({ texte: j.chemin, fond, niveau, seuil, rapport: r, ok: r >= seuil, note: 'règle implicite on-X / X' });
  }
  return out;
}

/** Jetons de couleur marqués « aplat » (jamais porteurs de texte). */
export function aplats(theme) {
  return [...theme.values()].filter((j) => j.type === 'color' && j.extensions?.usage === 'aplat').map((j) => j.chemin);
}

/** Distinction par paires après simulation de daltonisme (et en vision typique). */
export function mesurerDaltonisme(theme, contrat) {
  const { deltaE2000Min, rapportLuminanceMin } = contrat.seuils.daltonisme;
  const out = [];
  for (const g of contrat.groupesDaltonisme) {
    for (const sim of ['vision typique', ...contrat.simulations]) {
      const cs = g.couleurs.map((c) => {
        const base = couleur(theme, c);
        return sim === 'vision typique' ? base : simuler(base, sim);
      });
      for (let i = 0; i < cs.length; i++) for (let j = i + 1; j < cs.length; j++) {
        const dE = deltaE2000(cs[i], cs[j]);
        const l1 = luminance(cs[i]), l2 = luminance(cs[j]);
        const rl = (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05);
        out.push({ groupe: g.nom, simulation: sim, a: g.couleurs[i], b: g.couleurs[j], deltaE: dE, rapportLuminance: rl,
          ok: dE >= deltaE2000Min || rl >= rapportLuminanceMin });
      }
    }
  }
  return out;
}
