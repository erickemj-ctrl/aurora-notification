/* Aurora Notification — ÚNICO ring interactivo de la landing.
 *
 * COPIA FIEL del RingView de la app (misma geometría y mismas fórmulas de
 * animación por estilo):
 *   - Arco: inicio -210.8°, barrido 241.6°, grosor 6.7% del diámetro.
 *   - Puntos de señal: 4, sobre el radio central del arco, en 60°+20°·i
 *     (en el hueco inferior), radio 4.375% del diámetro.
 *   - Glifo Wi‑Fi: caja de diseño 64 unidades, arcos de 90° desde -135°.
 *   - "appear" con DecelerateInterpolator (1-(1-t)^2), como en Android.
 *
 * Mejoras de la landing premium:
 *   - Nitidez: bitmap a devicePixelRatio (máx.2) vía ResizeObserver.
 *   - Rendimiento: se pausa con IntersectionObserver (fuera de pantalla),
 *     con visibilitychange (pestaña oculta) y con prefers-reduced-motion.
 *   - Interacción: parallax suave hacia el puntero + toque/clic para
 *     avanzar de animación (los botones siguen siendo el control a11y).
 */
(function () {
  "use strict";

  /* --- Liénzos destino (.aurora-ring) --- */
  var targets = [];
  Array.prototype.forEach.call(document.querySelectorAll("canvas.aurora-ring"), function (cv) {
    if (cv.getContext) targets.push({ cv: cv, ctx: cv.getContext("2d") });
  });
  if (!targets.length) return;
  var buttons = Array.prototype.slice.call(document.querySelectorAll(".ring-controls button"));

  var PCT = 86;                            // batería de la demo
  var STYLES = ["folding", "suave", "circulo", "rebote", "giro", "desliza", "onda", "pop"];

  /* Temas (colores literales de RingTheme.kt): glifo + rgb de puntos/pista
     (en la app la pista comparte el rgb de dotOn) y su alfa (50 o 60).
     El arco de batería NO cambia: es semántico por nivel, en todos los temas. */
  var THEMES = {
    aurora:  { glyph: "#ffffff", rgb: "255,255,255", a: 60 },
    neon:    { glyph: "#d2f8ff", rgb: "53,217,255",  a: 50 },
    fiel:    { glyph: "#ffffff", rgb: "255,255,255", a: 60 },
    violeta: { glyph: "#f1ecff", rgb: "167,139,250", a: 50 },
    sol:     { glyph: "#fff4e0", rgb: "255,184,77",  a: 50 },
    fuego:   { glyph: "#ffedee", rgb: "255,92,122",  a: 50 },
    oceano:  { glyph: "#eaf4ff", rgb: "79,168,255",  a: 50 },
    lima:    { glyph: "#f4ffe6", rgb: "184,241,74",  a: 50 },
    rosa:    { glyph: "#ffedf8", rgb: "255,122,217", a: 50 },
    hielo:   { glyph: "#f0fcff", rgb: "191,239,255", a: 50 }
  };
  var THEME = THEMES.aurora;

  var current = 0;
  var raf = null;
  var running = false;
  var reduced = window.matchMedia("(prefers-reduced-motion: reduce)");

  /* Parallax: objetivo (normalizado -1..1) y valor actual (lerp) */
  var pTarget = { x: 0, y: 0 };
  var pCur = { x: 0, y: 0 };

  function clamp01(v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
  function decelerate(t) { return 1 - (1 - t) * (1 - t); } // DecelerateInterpolator(1.0)
  function timeMap(t) {
    var s = t * t * (3 - 2 * t); // smoothstep
    return decelerate(s);
  }

  function setActive(i) {
    buttons.forEach(function (b, j) { b.classList.toggle("active", j === i); });
  }

  /* Nitidez: bitmap = CSS × DPR (máx.2). Cambiar width/height BORRA el
     lienzo → si no está corriendo, redibujamos el fotograma fijo. */
  function fit() {
    var dpr = Math.min(window.devicePixelRatio || 1, 2);
    targets.forEach(function (t) {
      var cssW = t.cv.clientWidth || 360;
      var px = Math.max(1, Math.round(cssW * dpr));
      if (t.cv.width !== px || t.cv.height !== px) {
        t.cv.width = px;
        t.cv.height = px;
      }
    });
    if (!running) draw(STYLES[current], 1, 1);
  }

  /* Parámetros por estilo — fórmulas literales de RingView.onDraw */
  function params(style, appear) {
    var p = { sweepIn: 1, ringAlpha: 1, dotsAlpha: 1, iconAlpha: 1, scale: 1, gapClose: 0, seed: false, perDot: false, rotation: 0, transY: 0, waveDot: false };
    if (style === "suave") {
      p.scale = 0.8 + 0.2 * appear;
      p.ringAlpha = appear;
      p.dotsAlpha = appear;
      p.iconAlpha = clamp01((appear - 0.4) / 0.6);
    } else if (style === "circulo") {
      var a = Math.min(1, appear / 0.3);
      p.scale = 0.55 + 0.45 * a;
      p.ringAlpha = a;
      p.dotsAlpha = clamp01((appear - 0.45) / 0.35);
      p.iconAlpha = clamp01((appear - 0.55) / 0.45);
      p.gapClose = clamp01((0.6 - appear) / 0.6);
    } else if (style === "rebote") {
      var bounce = Math.sin(appear * Math.PI);
      p.scale = 0.6 + 0.4 * appear + bounce * 0.12;
      p.ringAlpha = Math.min(1, appear * 1.6);
      p.dotsAlpha = appear;
      p.iconAlpha = clamp01((appear - 0.5) / 0.5);
    } else if (style === "giro") {        // F43: rotación hasta encajar (como la app)
      p.rotation = (1 - appear) * -150 * Math.PI / 180;
      p.sweepIn = clamp01(appear / 0.75);
      p.scale = 0.85 + 0.15 * p.sweepIn;
      p.ringAlpha = Math.min(1, appear * 1.5);
      p.dotsAlpha = clamp01((p.sweepIn - 0.5) / 0.5);
      p.iconAlpha = clamp01((appear - 0.55) / 0.45);
    } else if (style === "desliza") {     // F43: entra desde arriba (transY en drawOne, con el tamaño del lienzo)
      p.ringAlpha = Math.min(1, appear * 1.5);
      p.dotsAlpha = clamp01((appear - 0.35) / 0.5);
      p.iconAlpha = clamp01((appear - 0.45) / 0.55);
    } else if (style === "onda") {        // F43: respiración + cascada
      p.scale = 1 + Math.sin(appear * Math.PI * 2) * (1 - appear) * 0.06;
      p.ringAlpha = Math.min(1, appear * 2);
      p.iconAlpha = clamp01((appear - 0.3) / 0.7);
      p.waveDot = true;
    } else if (style === "pop") {         // F43: de golpe con overshoot
      var bounce2 = Math.sin(appear * Math.PI);
      p.scale = 0.55 + 0.45 * appear + bounce2 * 0.16;
      p.sweepIn = clamp01(appear / 0.35);
      p.ringAlpha = Math.min(1, appear * 2.5);
      p.dotsAlpha = clamp01((appear - 0.2) / 0.5);
      p.iconAlpha = clamp01((appear - 0.25) / 0.4);
    } else { // folding (unfold)
      p.sweepIn = clamp01(appear / 0.7);
      p.scale = 0.85 + 0.15 * p.sweepIn;
      p.iconAlpha = clamp01((appear - 0.68) / 0.32);
      p.perDot = true;               // aparecen uno a uno
      p.seed = p.sweepIn <= 0.02;    // "nace de un punto"
    }
    return p;
  }

  function drawOne(t, style, appear, globalAlpha) {
    var SIZE = t.cv.width;            // píxeles de dispositivo
    var C = SIZE / 2;
    var STROKE = SIZE * 0.067;        // strokeRatio
    var ARC_R = C - STROKE / 2;
    var ARC_START = -210.8 * Math.PI / 180;
    var ARC_SWEEP = 241.6 * Math.PI / 180;
    var DOT_R = SIZE * 0.04375;
    var UNIT = SIZE / 64;
    var ctx = t.ctx;
    var p = params(style, appear);
    if (style === "desliza") p.transY = -(1 - appear) * SIZE * 0.35;

    ctx.clearRect(0, 0, SIZE, SIZE);
    ctx.save();
    ctx.globalAlpha = globalAlpha;
    /* Parallax magnético: ≤2% del tamaño, ya suavizado (lerp) */
    ctx.translate(pCur.x * SIZE * 0.02, pCur.y * SIZE * 0.02);
    ctx.translate(C, C);
    ctx.scale(p.scale, p.scale);
    if (p.rotation) ctx.rotate(p.rotation);
    if (p.transY) ctx.translate(0, p.transY);
    ctx.translate(-C, -C);
    ctx.lineCap = "round";

    if (p.seed) {
      ctx.beginPath();
      ctx.arc(C + ARC_R * Math.cos(ARC_START), C + ARC_R * Math.sin(ARC_START), STROKE * 0.6, 0, Math.PI * 2);
      ctx.fillStyle = "rgb(" + THEME.rgb + ")";
      ctx.fill();
      ctx.restore();
      return;
    }

    // 1. Pista de batería
    ctx.beginPath();
    ctx.arc(C, C, ARC_R, ARC_START, ARC_START + ARC_SWEEP * p.sweepIn);
    ctx.strokeStyle = "rgba(" + THEME.rgb + "," + (THEME.a / 255 * p.ringAlpha).toFixed(3) + ")";
    ctx.lineWidth = STROKE;
    ctx.stroke();

    // 2. Batería (color semántico por nivel; aqui 86% → verde)
    var sweep = Math.min(ARC_SWEEP * PCT / 100, ARC_SWEEP * p.sweepIn);
    if (sweep > 0.0005) {
      ctx.beginPath();
      ctx.arc(C, C, ARC_R, ARC_START, ARC_START + sweep);
      ctx.strokeStyle = "rgba(80,220,130," + p.ringAlpha.toFixed(3) + ")";
      ctx.lineWidth = STROKE;
      ctx.stroke();
    }

    // 3. Puntos de señal — sobre el radio central, en el hueco inferior
    for (var i = 0; i < 4; i++) {
      var a = (60 + i * 20) * Math.PI / 180;
      var da = p.perDot
        ? clamp01((p.sweepIn - (0.5 + i * 0.12)) / 0.12)
        : (p.waveDot ? clamp01((appear - (0.25 + i * 0.11)) / 0.14) : p.dotsAlpha);
      if (da <= 0.01) continue;
      ctx.beginPath();
      ctx.arc(C + ARC_R * Math.cos(a), C + ARC_R * Math.sin(a), DOT_R, 0, Math.PI * 2);
      ctx.fillStyle = i < 3
        ? "rgba(" + THEME.rgb + "," + da.toFixed(3) + ")"
        : "rgba(" + THEME.rgb + "," + (THEME.a / 255 * da).toFixed(3) + ")";
      ctx.fill();
    }

    // 3b. Estilo "circle": el hueco se cierra con el acento del tema
    if (p.gapClose > 0) {
      ctx.beginPath();
      ctx.arc(C, C, ARC_R, ARC_START + ARC_SWEEP, ARC_START + ARC_SWEEP + (Math.PI * 2 - ARC_SWEEP));
      ctx.strokeStyle = "rgba(" + THEME.rgb + "," + (0.35 * p.gapClose * p.ringAlpha).toFixed(3) + ")";
      ctx.lineWidth = STROKE * 0.9;
      ctx.stroke();
    }

    // 4. Glifo Wi‑Fi central (caja 64, como drawWifi)
    if (p.iconAlpha > 0.01) {
      var k = 0.85 + 0.15 * p.iconAlpha;
      var baseY = C + 5 * UNIT;
      ctx.globalAlpha = globalAlpha * p.iconAlpha;
      ctx.strokeStyle = THEME.glyph;
      ctx.lineWidth = 2.2 * UNIT * k;
      [4.2, 7.8, 11.4].forEach(function (r) {
        var rr = r * UNIT * k;
        ctx.beginPath();
        ctx.arc(C, baseY, rr, -135 * Math.PI / 180, (-135 + 90) * Math.PI / 180);
        ctx.stroke();
      });
      ctx.fillStyle = THEME.glyph;
      ctx.beginPath();
      ctx.arc(C, baseY, 1.7 * UNIT * k, 0, Math.PI * 2);
      ctx.fill();
      ctx.globalAlpha = globalAlpha;
    }

    ctx.restore();
  }

  function draw(style, appear, globalAlpha) {
    /* Lerp del parallax (0.08 ≈ suave,60 y144 Hz dan el mismo resultado) */
    pCur.x += (pTarget.x - pCur.x) * 0.08;
    pCur.y += (pTarget.y - pCur.y) * 0.08;
    targets.forEach(function (t) { drawOne(t, style, appear, globalAlpha); });
  }

  /* Secuencia suave: entra lento → descansa → se desvanece → siguiente */
  var DUR = 3600, HOLD = 2500, FADE = 850;
  function play(index) {
    current = index;
    setActive(index);
    if (raf) cancelAnimationFrame(raf);
    var style = STYLES[index];
    var start = null;

    function step(ts) {
      if (!running) return;
      if (start === null) start = ts;
      var el = ts - start;
      if (el < DUR) {
        draw(style, timeMap(el / DUR), 1);
        raf = requestAnimationFrame(step);
      } else if (el < DUR + HOLD) {
        draw(style, 1, 1);
        raf = requestAnimationFrame(step);
      } else if (el < DUR + HOLD + FADE) {
        var fp = (el - DUR - HOLD) / FADE;
        var fade = 1 - fp * fp * (3 - 2 * fp);
        draw(style, 1, fade);
        raf = requestAnimationFrame(step);
      } else {
        play((index + 1) % STYLES.length);
      }
    }
    raf = requestAnimationFrame(step);
  }

  function start() {
    if (running || reduced.matches || document.hidden) return;
    running = true;
    play(current);
  }
  function stop() {
    if (!running) return;
    running = false;
    if (raf) cancelAnimationFrame(raf);
    draw(STYLES[current], 1, 1);   // fotograma fijo tras pausar
  }

  /* Pausa cuando nadie lo mira (fuera de pantalla / pestaña oculta / RM) */
  if ("IntersectionObserver" in window) {
    var io = new IntersectionObserver(function (entries) {
      entries.forEach(function (e) { e.isIntersecting ? start() : stop(); });
    }, { rootMargin: "100px", threshold: 0.15 });
    io.observe(targets[0].cv);
  }
  document.addEventListener("visibilitychange", function () {
    document.hidden ? stop() : start();
  });
  if (reduced.addEventListener) reduced.addEventListener("change", function () {
    reduced.matches ? stop() : start();
  });

  /* Nitidez en resize (ResizeObserver dispara también al mostrar el panel) */
  if ("ResizeObserver" in window) {
    new ResizeObserver(function () { fit(); }).observe(targets[0].cv);
  } else {
    window.addEventListener("resize", fit);
  }

  /* --- Interacción --- */
  // Parallax magnético hacia el puntero (el toque también lo mueve un poco)
  function setPointer(e) {
    var r = targets[0].cv.getBoundingClientRect();
    pTarget.x = ((e.clientX - r.left) / r.width - 0.5) * 2;
    pTarget.y = ((e.clientY - r.top) / r.height - 0.5) * 2;
  }
  targets.forEach(function (t) {
    t.cv.addEventListener("pointermove", setPointer);
    t.cv.addEventListener("pointerleave", function () { pTarget.x = 0; pTarget.y = 0; });
    /* Tocar/clic = avanzar de animación */
    t.cv.addEventListener("click", function () {
      var next = (current + 1) % STYLES.length;
      if (running) { play(next); }
      else { current = next; setActive(next); draw(STYLES[next], 1, 1); }
    });
  });

  buttons.forEach(function (b, i) {
    b.addEventListener("click", function () {
      if (running) { play(i); }
      else { current = i; setActive(i); draw(STYLES[i], 1, 1); }
    });
  });

  /* Selector de temas: cambia los colores y repite la animación actual. */
  var themeButtons = Array.prototype.slice.call(
    document.querySelectorAll(".ring-themes button[data-theme]")
  );
  var playBtn = document.getElementById("playThemes");
  var THEME_ORDER = ["aurora", "neon", "fiel", "violeta", "sol", "fuego", "oceano", "lima", "rosa", "hielo"];
  var themeTimer = null, themePlayIdx = 0;

  function isEn() { return window.__auroraLang === "en"; }
  function applyTheme(name) {
    var t = THEMES[name];
    if (!t) return;
    THEME = t;
    themeButtons.forEach(function (x) {
      x.classList.toggle("active", x.dataset.theme === name);
    });
    var accent = "";
    var btn = document.querySelector('.ring-themes button[data-theme="' + name + '"]');
    if (btn) accent = getComputedStyle(btn).getPropertyValue("--accent").trim();
    targets.forEach(function (tg) {
      if (accent) tg.cv.style.filter = "drop-shadow(0 0 30px " + accent + "66)";
    });
    if (!running) draw(STYLES[current], 1, 1);
  }

  function stopThemePlay() {
    if (themeTimer) { clearInterval(themeTimer); themeTimer = null; }
    if (playBtn) {
      playBtn.classList.remove("active");
      playBtn.textContent = isEn() ? "▶ Play all themes" : "▶ Ver los temas";
    }
  }

  themeButtons.forEach(function (b) {
    b.addEventListener("click", function () {
      stopThemePlay();
      applyTheme(b.dataset.theme);
    });
  });

  if (playBtn) {
    playBtn.addEventListener("click", function () {
      if (themeTimer) { stopThemePlay(); return; }
      playBtn.classList.add("active");
      playBtn.textContent = isEn() ? "⏸ Pause themes" : "⏸ Pausar temas";
      applyTheme(THEME_ORDER[themePlayIdx % THEME_ORDER.length]);
      themePlayIdx++;
      themeTimer = setInterval(function () {
        applyTheme(THEME_ORDER[themePlayIdx % THEME_ORDER.length]);
        themePlayIdx++;
      }, 2400);
    });
  }

  /* Arranque */
  fit();
  setActive(0);
  if (reduced.matches) {
    draw("folding", 1, 1);
  } else {
    start();
  }
})();
