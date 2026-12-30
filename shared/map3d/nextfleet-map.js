/*
 * NexFleet — carte 3D (MapLibre GL JS). Pilotée par l'application hôte (bureau JCEF) via window.nf.* ;
 * les clics sur un véhicule remontent par window.cefQuery({request: "select:<id>"}) quand il existe.
 * Les données affichées sont celles fournies par l'hôte (positions de mission autorisées) : la page n'appelle
 * aucune API NexFleet elle-même et ne stocke rien.
 */
(function () {
  "use strict";
  // Formes d'état identiques à la carte 2D : ● en mouvement, ■ à l'arrêt, ◆ à vérifier, ○ signal ancien.
  const SHAPES = { EN_MOUVEMENT: "moving", ARRET: "stopped", A_VERIFIER: "check", SIGNAL_ANCIEN: "stale" };
  const params = new URLSearchParams(location.search);
  // Thème « Haute tension » : jour ou sombre, choisi par l'hôte (?theme=sombre puis nf.setTheme) ; couleurs = jetons map.*
  let theme = params.get("theme") === "sombre" ? "sombre" : "jour";
  function styleOf(t) { return (window.NF_STYLES && window.NF_STYLES[t]) || window.NF_STYLE; }
  function ink() { return (styleOf(theme).metadata || {})["nexfleet:surcouches"] || {}; }
  function applyCssTheme() {
    const c = ink(), r = document.documentElement.style;
    for (const k of Object.keys(c)) r.setProperty("--nf-" + k, c[k]);
    document.documentElement.dataset.theme = theme;
  }
  applyCssTheme();
  const reduced = params.get("reduced") === "1" || matchMedia("(prefers-reduced-motion: reduce)").matches;
  const status = document.getElementById("status");
  function say(text) { status.textContent = text; status.classList.toggle("hidden", !text); }
  function toHost(msg) {
    if (window.cefQuery) window.cefQuery({ request: msg, persistent: false, onSuccess() {}, onFailure() {} });
    else console.log("[nf] " + msg);
  }

  const map = new maplibregl.Map({
    container: "map",
    style: styleOf(theme),
    center: [12.35, 6.0], zoom: 5.4, pitch: 48, bearing: -12,
    maxPitch: 78, antialias: true, attributionControl: { compact: true }, fadeDuration: 200
  });
  window.nfMap = map;
  let ready = false;
  const vehicles = new Map();   // id -> {marker, el, data}
  const trails = new Map();
  let selected = null;
  let padding = { top: 40, right: 40, bottom: 40, left: 40 };
  let lastTrack = [];

  map.on("error", (e) => {
    const m = (e && e.error && e.error.message) || "";
    if (/Failed to fetch|NetworkError|load/i.test(m)) say("Réseau indisponible : fond 3D partiel");
  });

  /** Surcouches NexFleet (trajets, trace) : recréées à chaque changement de style, aux couleurs du jeton map.route. */
  function addOverlays() {
    const c = ink();
    try { map.setTerrain({ source: "terrain", exaggeration: 1.2 }); } catch (err) { /* relief facultatif */ }
    if (!map.getSource("trails")) map.addSource("trails", { type: "geojson", data: trailsData(), lineMetrics: true });
    if (!map.getSource("track")) map.addSource("track", { type: "geojson", data: trackData(), lineMetrics: true });
    const route = c.route || "#3A1FD1";
    map.addLayer({ id: "trails", type: "line", source: "trails", layout: { "line-cap": "round", "line-join": "round" },
      paint: { "line-width": 3, "line-dasharray": [0.1, 2], "line-color": route, "line-opacity": 0.75 } });
    map.addLayer({ id: "track-casing", type: "line", source: "track", layout: { "line-cap": "round", "line-join": "round" },
      paint: { "line-width": 9, "line-color": c.outline || "#FFFFFF", "line-opacity": 0.9 } });
    map.addLayer({ id: "track", type: "line", source: "track", layout: { "line-cap": "round", "line-join": "round" },
      paint: { "line-width": 5, "line-color": route } });
  }

  map.on("style.load", () => {
    addOverlays();
    if (!ready) {
      ready = true;
      flushQueue();
      toHost("ready");
      if (!reduced && !params.has("still")) {
        map.easeTo({ zoom: 6.1, pitch: 55, bearing: 8, duration: 4200, easing: (t) => 1 - Math.pow(1 - t, 3) });
      }
    }
  });

  // Après un vol, les tuiles et le relief du point d'arrivée se chargent (plusieurs secondes en rendu logiciel) :
  // la vue n'est jamais un aplat muet, on dit ce qui se passe jusqu'à l'état « idle ».
  let loadingSaid = false;
  map.on("moveend", () => {
    if (!map.areTilesLoaded()) { loadingSaid = true; say("Chargement du fond et du relief…"); }
  });
  map.on("idle", () => {
    if (loadingSaid) { loadingSaid = false; say(""); }
    toHost("idle");
  });

  function empty() { return { type: "FeatureCollection", features: [] }; }
  function trackData() {
    return lastTrack.length > 1 ? { type: "Feature", properties: {}, geometry: { type: "LineString", coordinates: lastTrack } } : empty();
  }
  function trailsData() {
    const features = [];
    trails.forEach((coords) => { if (coords.length > 1) features.push({ type: "Feature", properties: {}, geometry: { type: "LineString", coordinates: coords } }); });
    return { type: "FeatureCollection", features };
  }
  const queue = [];
  function whenReady(fn) { if (ready) fn(); else queue.push(fn); }
  function flushQueue() { while (queue.length) queue.shift()(); }

  function markerEl(v) {
    const el = document.createElement("div");
    el.className = "nf-veh";
    el.innerHTML = '<div class="halo"></div><div class="cone"></div><div class="core"></div><div class="tag"></div>';
    el.addEventListener("click", (ev) => { ev.stopPropagation(); toHost("select:" + v.id); });
    return el;
  }
  function paintMarker(rec) {
    const v = rec.data, el = rec.el;
    for (const k of Object.values(SHAPES)) el.classList.toggle(k, SHAPES[v.state] === k);
    el.classList.toggle("selected", v.id === selected);
    const cone = el.querySelector(".cone");
    const showCone = v.state === "EN_MOUVEMENT" && typeof v.bearing === "number";
    cone.style.display = showCone ? "block" : "none";
    if (showCone) cone.style.transform = "rotate(" + (v.bearing - map.getBearing()) + "deg)";
    el.querySelector(".tag").innerHTML = escapeHtml(v.registration) + (v.state === "EN_MOUVEMENT" && v.speed != null ? "<i>" + Math.round(v.speed) + " km/h</i>" : "");
    el.title = v.registration + " — " + (v.stateLabel || "");
  }
  function escapeHtml(s) { return String(s).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c])); }

  // Glissement doux d'une position à la suivante (900 ms), pour que le véhicule « roule » sur la carte.
  function glide(rec, to) {
    const from = rec.marker.getLngLat();
    if (reduced) { rec.marker.setLngLat(to); return; }
    const t0 = performance.now(), d = 900;
    cancelAnimationFrame(rec.anim);
    const step = (now) => {
      const k = Math.min(1, (now - t0) / d), e = k < 0.5 ? 2 * k * k : 1 - Math.pow(-2 * k + 2, 2) / 2;
      rec.marker.setLngLat([from.lng + (to[0] - from.lng) * e, from.lat + (to[1] - from.lat) * e]);
      if (k < 1) rec.anim = requestAnimationFrame(step);
    };
    rec.anim = requestAnimationFrame(step);
  }

  map.on("rotate", () => vehicles.forEach(paintMarker));

  function redrawTrails() {
    const src = map.getSource("trails");
    if (src) src.setData(trailsData());
  }

  window.nf = {
    /** Liste complète des véhicules en mission : [{id, registration, lat, lon, speed, bearing, state, stateLabel}] */
    setVehicles(list) {
      whenReady(() => {
        const keep = new Set();
        for (const v of list) {
          keep.add(v.id);
          let rec = vehicles.get(v.id);
          if (!rec) {
            const el = markerEl(v);
            const marker = new maplibregl.Marker({ element: el, anchor: "center" }).setLngLat([v.lon, v.lat]).addTo(map);
            rec = { el, marker, data: v };
            vehicles.set(v.id, rec);
          } else {
            const moved = rec.data.lat !== v.lat || rec.data.lon !== v.lon;
            rec.data = v;
            if (moved) glide(rec, [v.lon, v.lat]);
          }
          paintMarker(rec);
        }
        for (const [id, rec] of vehicles) if (!keep.has(id)) { rec.marker.remove(); vehicles.delete(id); trails.delete(id); }
        redrawTrails();
      });
    },
    /** Positions récentes d'un véhicule [[lat, lon], …] (de la plus ancienne à la plus récente). */
    setTrail(id, latLons) {
      whenReady(() => { trails.set(id, latLons.map((p) => [p[1], p[0]])); redrawTrails(); });
    },
    /** Trace complète de la mission sélectionnée [[lat, lon], …] */
    setTrack(latLons) {
      whenReady(() => {
        const coords = latLons.map((p) => [p[1], p[0]]);
        lastTrack = coords;
        const src = map.getSource("track");
        if (src) src.setData(trackData());
      });
    },
    /** Sélectionne un véhicule ; fly = vol de caméra 3D vers lui. */
    select(id, fly) {
      whenReady(() => {
        selected = id;
        vehicles.forEach(paintMarker);
        const rec = vehicles.get(id);
        if (rec && fly) {
          const b = Number.isFinite(rec.data.bearing) ? rec.data.bearing : map.getBearing();
          // Zoom 14 au plus : niveau maximal des tuiles vectorielles et du relief servis ; au-delà, sur un rendu
          // logiciel, la vue d'arrivée restait vide (tuiles sur-agrandies non chargées sous un relief incliné).
          map.flyTo({ center: [rec.data.lon, rec.data.lat], zoom: 14, pitch: 55, bearing: b - 25, padding,
            duration: reduced ? 0 : 3200, curve: 1.6, essential: true });
        }
      });
    },
    /** Vue d'ensemble de tous les véhicules, inclinée. */
    fitAll() {
      whenReady(() => {
        if (!vehicles.size) return;
        const b = new maplibregl.LngLatBounds();
        vehicles.forEach((r) => b.extend([r.data.lon, r.data.lat]));
        map.fitBounds(b, { padding, maxZoom: 12.5, pitch: 50, bearing: 0, duration: reduced ? 0 : 2400 });
      });
    },
    /** Cadre la trace de mission (inclinée) ; sans trace, ne fait rien. */
    fitTrack() {
      whenReady(() => {
        const coords = lastTrack;
        if (!coords || coords.length < 2) return;
        const b = new maplibregl.LngLatBounds();
        coords.forEach((c) => b.extend(c));
        map.fitBounds(b, { padding, maxZoom: 16, pitch: 58, bearing: -20, duration: reduced ? 0 : 2600 });
      });
    },
    /** Marges réservées aux panneaux de l'hôte posés sur la carte. */
    setPadding(top, right, bottom, left) { padding = { top, right, bottom, left }; },
    setView(lat, lon, zoom, pitch, bearing) { whenReady(() => map.jumpTo({ center: [lon, lat], zoom, pitch, bearing })); },
    zoomBy(d) { map.easeTo({ zoom: map.getZoom() + d, duration: reduced ? 0 : 400 }); },
    resetNorth() { map.easeTo({ bearing: 0, pitch: 0, duration: reduced ? 0 : 600 }); },
    tilt() { map.easeTo({ pitch: map.getPitch() > 30 ? 0 : 60, duration: reduced ? 0 : 700 }); },
    /** Thème de l'application : "jour" ou "sombre" (même jetons map.* que la carte 2D). */
    setTheme(t) {
      const next = t === "sombre" ? "sombre" : "jour";
      if (next === theme) return;
      theme = next;
      applyCssTheme();
      map.setStyle(styleOf(theme), { diff: false });   // les surcouches sont recréées par « style.load »
    },
    isReady() { return ready; }
  };
})();
