// Calculs de couleur sans dépendance : conversions DTCG ⇄ hex, composition alpha, luminance et contraste
// WCAG 2.2, CIELAB / CIEDE2000, simulation de daltonisme (Machado, Oliveira & Fernandes 2009, sévérité 1,0).

/** Couleur DTCG 2025.10 ({colorSpace, components, alpha?, hex?}) → {r, g, b, a} en sRGB gamma, composantes 0..1. */
export function depuisDtcg(v) {
  if (!v || typeof v !== 'object' || v.colorSpace !== 'srgb' || !Array.isArray(v.components) || v.components.length !== 3) {
    throw new Error(`couleur DTCG invalide (seul colorSpace "srgb" à 3 composantes est accepté) : ${JSON.stringify(v)}`);
  }
  const [r, g, b] = v.components;
  return { r, g, b, a: v.alpha ?? 1 };
}

/** "#RRGGBB" ou "#RRGGBBAA" → objet DTCG 2025.10. */
export function versDtcg(hex) {
  const c = depuisHex(hex);
  const arr = (x) => Math.round(x * 10000) / 10000;
  const o = { colorSpace: 'srgb', components: [arr(c.r), arr(c.g), arr(c.b)] };
  if (c.a < 1) o.alpha = Math.round(c.a * 1000) / 1000;
  o.hex = versHex({ ...c, a: 1 });
  return o;
}

export function depuisHex(hex) {
  const m = /^#([0-9a-f]{6})([0-9a-f]{2})?$/i.exec(hex);
  if (!m) throw new Error(`hex invalide : ${hex}`);
  const n = parseInt(m[1], 16);
  return { r: ((n >> 16) & 255) / 255, g: ((n >> 8) & 255) / 255, b: (n & 255) / 255, a: m[2] ? parseInt(m[2], 16) / 255 : 1 };
}

const octet = (x) => Math.max(0, Math.min(255, Math.round(x * 255)));
const h2 = (x) => octet(x).toString(16).padStart(2, '0').toUpperCase();

/** {r,g,b,a} → "#RRGGBB" (alpha ignoré) ou "#RRGGBBAA" si avecAlpha et a < 1. */
export function versHex(c, avecAlpha = false) {
  return `#${h2(c.r)}${h2(c.g)}${h2(c.b)}${avecAlpha && c.a < 1 ? h2(c.a) : ''}`;
}

/** Entier ARGB pour Compose (0xAARRGGBB). */
export function versArgb(c) {
  return `0x${h2(c.a)}${h2(c.r)}${h2(c.g)}${h2(c.b)}`;
}

/** rgba() CSS ; hex si opaque. */
export function versCss(c) {
  if (c.a >= 1) return versHex(c);
  return `rgba(${octet(c.r)}, ${octet(c.g)}, ${octet(c.b)}, ${Math.round(c.a * 1000) / 1000})`;
}

/** Composition « source over » dans l'espace sRGB gamma (comportement des navigateurs, de Compose et de JavaFX). */
export function composer(dessus, dessous) {
  const a = dessus.a;
  const base = dessous.a < 1 ? composer(dessous, { r: 1, g: 1, b: 1, a: 1 }) : dessous;
  return { r: dessus.r * a + base.r * (1 - a), g: dessus.g * a + base.g * (1 - a), b: dessus.b * a + base.b * (1 - a), a: 1 };
}

const lin = (c) => (c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4);
const gam = (c) => (c <= 0.0031308 ? 12.92 * c : 1.055 * c ** (1 / 2.4) - 0.055);

/** Luminance relative WCAG 2.2. */
export function luminance(c) {
  return 0.2126 * lin(c.r) + 0.7152 * lin(c.g) + 0.0722 * lin(c.b);
}

/** Rapport de contraste WCAG 2.2 (texte composé sur le fond s'il a de l'alpha). */
export function contraste(texte, fond) {
  const f = fond.a < 1 ? composer(fond, { r: 1, g: 1, b: 1, a: 1 }) : fond;
  const t = texte.a < 1 ? composer(texte, f) : texte;
  const l1 = luminance(t), l2 = luminance(f);
  return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05);
}

// --- CIELAB (D65) et CIEDE2000
function versLab(c) {
  const R = lin(c.r), G = lin(c.g), B = lin(c.b);
  const X = (0.4124564 * R + 0.3575761 * G + 0.1804375 * B) / 0.95047;
  const Y = 0.2126729 * R + 0.7151522 * G + 0.072175 * B;
  const Z = (0.0193339 * R + 0.119192 * G + 0.9503041 * B) / 1.08883;
  const f = (t) => (t > 216 / 24389 ? Math.cbrt(t) : (24389 / 27 * t + 16) / 116);
  const fx = f(X), fy = f(Y), fz = f(Z);
  return [116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz)];
}

export function deltaE2000(c1, c2) {
  const [L1, a1, b1] = versLab(c1), [L2, a2, b2] = versLab(c2);
  const rad = Math.PI / 180;
  const C1 = Math.hypot(a1, b1), C2 = Math.hypot(a2, b2), Cm = (C1 + C2) / 2;
  const G = 0.5 * (1 - Math.sqrt(Cm ** 7 / (Cm ** 7 + 25 ** 7)));
  const a1p = (1 + G) * a1, a2p = (1 + G) * a2;
  const C1p = Math.hypot(a1p, b1), C2p = Math.hypot(a2p, b2);
  const hp = (b, a) => { if (b === 0 && a === 0) return 0; const h = Math.atan2(b, a) / rad; return h >= 0 ? h : h + 360; };
  const h1p = hp(b1, a1p), h2p = hp(b2, a2p);
  const dLp = L2 - L1, dCp = C2p - C1p;
  let dhp = 0;
  if (C1p * C2p !== 0) { dhp = h2p - h1p; if (dhp > 180) dhp -= 360; else if (dhp < -180) dhp += 360; }
  const dHp = 2 * Math.sqrt(C1p * C2p) * Math.sin((dhp / 2) * rad);
  const Lmp = (L1 + L2) / 2, Cmp = (C1p + C2p) / 2;
  let hmp = h1p + h2p;
  if (C1p * C2p !== 0) { if (Math.abs(h1p - h2p) > 180) hmp += h1p + h2p < 360 ? 360 : -360; hmp /= 2; }
  const T = 1 - 0.17 * Math.cos((hmp - 30) * rad) + 0.24 * Math.cos(2 * hmp * rad) + 0.32 * Math.cos((3 * hmp + 6) * rad) - 0.2 * Math.cos((4 * hmp - 63) * rad);
  const dTheta = 30 * Math.exp(-(((hmp - 275) / 25) ** 2));
  const Rc = 2 * Math.sqrt(Cmp ** 7 / (Cmp ** 7 + 25 ** 7));
  const Sl = 1 + (0.015 * (Lmp - 50) ** 2) / Math.sqrt(20 + (Lmp - 50) ** 2);
  const Sc = 1 + 0.045 * Cmp, Sh = 1 + 0.015 * Cmp * T;
  const Rt = -Math.sin(2 * dTheta * rad) * Rc;
  return Math.sqrt((dLp / Sl) ** 2 + (dCp / Sc) ** 2 + (dHp / Sh) ** 2 + Rt * (dCp / Sc) * (dHp / Sh));
}

// --- Daltonisme : matrices de Machado et al. (2009), sévérité 1,0, appliquées en RVB linéaire.
export const MATRICES_DALTONISME = {
  deuteranopie: [[0.367322, 0.860646, -0.227968], [0.280085, 0.672501, 0.047413], [-0.01182, 0.04294, 0.968881]],
  protanopie: [[0.152286, 1.052583, -0.204868], [0.114503, 0.786281, 0.099216], [-0.003882, -0.048116, 1.051998]],
  tritanopie: [[1.255528, -0.076749, -0.178779], [-0.078411, 0.930809, 0.147602], [0.004733, 0.691367, 0.3039]],
};

export function simuler(c, type) {
  const m = MATRICES_DALTONISME[type];
  if (!m) throw new Error(`simulation inconnue : ${type}`);
  const v = [lin(c.r), lin(c.g), lin(c.b)];
  const o = m.map((l) => Math.max(0, Math.min(1, l[0] * v[0] + l[1] * v[1] + l[2] * v[2])));
  return { r: gam(o[0]), g: gam(o[1]), b: gam(o[2]), a: c.a };
}
