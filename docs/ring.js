/* Aurora Notification — ring animado en vivo para la landing.
 *
 * Reproduce en canvas las 4 animaciones de entrada de la app:
 *   folding (Folding) · suave (Suave) · circulo (Círculo) · rebote (Rebote)
 * El ring se redibuja en bucle: se despliega, descansa con un brillo suave
 * y pasa al siguiente estilo (o al elegido con los botones).
 */
(function () {
  "use strict";

  var canvas = document.getElementById("ringCanvas");
  if (!canvas || !canvas.getContext) return;
  var ctx = canvas.getContext("2d");
  var buttons = Array.prototype.slice.call(document.querySelectorAll(".ring-controls button"));

  var SIZE = canvas.width;              // 360 (2x para nitidez)
  var CX = SIZE / 2, CY = SIZE / 2;
  var R = 118;                          // radio del arco
  var STROKE = 26;
  var PCT = 86;                         // batería de la demo (verde semántico)

  var STYLES = ["folding", "suave", "circulo", "rebote"];
  var current = 0;
  var raf = null;
  var reduced = window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  function clamp01(v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
  function easeOutCubic(t) { return 1 - Math.pow(1 - t, 3); }
  function easeOutBack(t) {
    var c = 1.70158, u = t - 1;
    return 1 + (c + 1) * u * u * u + c * u * u;
  }
  function easeOutElastic(t) {
    if (t <= 0) return 0;
    if (t >= 1) return 1;
    var p = 0.45;
    return Math.pow(2, -10 * t) * Math.sin((t - p / 4) * (2 * Math.PI) / p) + 1;
  }

  function setActive(i) {
    buttons.forEach(function (b, j) { b.classList.toggle("active", j === i); });
  }

  function drawSweep(p, grow, glyphAlpha, dotScale, glow) {
    ctx.clearRect(0, 0, SIZE, SIZE);
    ctx.save();
    ctx.translate(CX, CY);
    ctx.scale(grow, grow);
    ctx.lineCap = "round";

    // Pista apagada
    ctx.beginPath();
    ctx.arc(0, 0, R, 0, Math.PI * 2);
    ctx.strokeStyle = "rgba(255,255,255,0.22)";
    ctx.lineWidth = STROKE;
    ctx.stroke();

    // Arco de batería (verde semántico), empieza arriba (-90°)
    if (p > 0.001) {
      var sweep = Math.PI * 2 * (PCT / 100) * p;
      ctx.beginPath();
      ctx.arc(0, 0, R, -Math.PI / 2, -Math.PI / 2 + sweep);
      ctx.strokeStyle = "#50dc82";
      ctx.lineWidth = STROKE;
      ctx.shadowColor = "rgba(80,220,130," + (0.55 * glow).toFixed(3) + ")";
      ctx.shadowBlur = 22 * glow;
      ctx.stroke();
      ctx.shadowBlur = 0;
    }

    // Glifo Wi‑Fi central (2 arcos + punto), como el ring real
    if (glyphAlpha > 0.01) {
      ctx.globalAlpha = glyphAlpha;
      ctx.strokeStyle = "#ffffff";
      ctx.lineWidth = 13;
      var gy = 14;
      [30, 58].forEach(function (r) {
        ctx.beginPath();
        ctx.arc(0, gy, r, Math.PI * 1.14, Math.PI * 1.86);
        ctx.stroke();
      });
      ctx.fillStyle = "#ffffff";
      ctx.beginPath();
      ctx.arc(0, gy, 10, 0, Math.PI * 2);
      ctx.fill();
      ctx.globalAlpha = 1;
    }

    // 4 puntos de señal en el arco inferior interior (3 encendidos + 1 apagado)
    var innerR = R * 0.68;
    for (var i = 0; i < 4; i++) {
      var ang = (52 + i * 25.3) * Math.PI / 180;
      ctx.beginPath();
      ctx.arc(innerR * Math.cos(ang), innerR * Math.sin(ang), 10 * dotScale, 0, Math.PI * 2);
      ctx.fillStyle = i < 3 ? "rgba(255,255,255,0.95)" : "rgba(255,255,255,0.25)";
      ctx.fill();
    }

    ctx.restore();
  }

  function frameParams(style, t) {
    // t: progreso 0..1 de la animación de entrada
    switch (style) {
      case "suave":
        return { p: 1, grow: 0.86 + 0.14 * easeOutCubic(t), glyph: easeOutCubic(clamp01((t - 0.25) / 0.6)), dots: easeOutCubic(clamp01((t - 0.55) / 0.45)), glow: easeOutCubic(t) };
      case "circulo":
        return { p: easeOutCubic(t), grow: 1, glyph: easeOutCubic(clamp01((t - 0.55) / 0.45)), dots: easeOutCubic(clamp01((t - 0.7) / 0.3)), glow: easeOutCubic(t) };
      case "rebote":
        return { p: easeOutCubic(clamp01(t * 1.4)), grow: Math.max(0.05, easeOutElastic(t)), glyph: easeOutElastic(clamp01((t - 0.3) / 0.7)), dots: easeOutElastic(clamp01((t - 0.5) / 0.5)), glow: 1 };
      default: // folding: nace de un punto y se desdobla
        return { p: easeOutCubic(t), grow: 0.35 + 0.65 * easeOutCubic(t), glyph: easeOutCubic(clamp01((t - 0.45) / 0.55)), dots: easeOutCubic(clamp01((t - 0.65) / 0.35)), glow: easeOutCubic(t) };
    }
  }

  var DUR = 1700, HOLD = 1900;
  function play(index) {
    current = index;
    setActive(index);
    if (raf) cancelAnimationFrame(raf);
    var style = STYLES[index];
    var start = null;

    function step(ts) {
      if (start === null) start = ts;
      var el = ts - start;
      if (el < DUR) {
        var prm = frameParams(style, el / DUR);
        drawSweep(prm.p, prm.grow, prm.glyph, Math.max(0.01, prm.dots), prm.glow);
        raf = requestAnimationFrame(step);
      } else {
        // Descanso: ring completo con brillo respirando, luego siguiente estilo
        var pulse = 0.75 + 0.25 * Math.sin((el - DUR) / 300);
        drawSweep(1, 1, 1, 1, pulse);
        if (el < DUR + HOLD) {
          raf = requestAnimationFrame(step);
        } else {
          play((index + 1) % STYLES.length);
        }
      }
    }
    raf = requestAnimationFrame(step);
  }

  buttons.forEach(function (b, i) {
    b.addEventListener("click", function () { play(i); });
  });

  if (reduced) {
    setActive(0);
    drawSweep(1, 1, 1, 1, 0.8);
  } else {
    play(0);
  }
})();
