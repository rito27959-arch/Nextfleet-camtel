#!/usr/bin/env node
// Aide à l'édition d'une direction : convertit des couleurs hex en valeurs DTCG 2025.10 (et inversement).
//   node design-system/scripts/couleur.mjs "#3366CC" "#00000080"
//   node design-system/scripts/couleur.mjs --contraste "#5C5C5C" "#F4F4F4"
import { versDtcg, depuisHex, contraste } from './lib/couleur.mjs';
const a = process.argv.slice(2);
if (!a.length) { console.error('usage : couleur.mjs <#RRGGBB[AA]>… | --contraste <texte> <fond>'); process.exit(2); }
if (a[0] === '--contraste') console.log(`${contraste(depuisHex(a[1]), depuisHex(a[2])).toFixed(2)}:1`);
else for (const h of a) console.log(JSON.stringify({ $value: versDtcg(h) }));
