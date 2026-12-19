/* Aurora Notification — "El ring, vivo": el centro cambia como en la app.
 *
 * Misma geometría del aro que ring.js (copia de RingView). El centro recorre
 * los contenidos reales del slot contextual — Wi‑Fi, nota (música), icono de
 * app notificada (aquí, WhatsApp), etiqueta de red (4G) — más Ajustes a
 * petición del usuario. La transición entre centros replica el morph de la
 * app (280 ms allí; aquí 650 ms para apreciarlo): el anterior se encoge y se
 * desvanece mientras el nuevo crece y aparece.
 */
(function () {
  "use strict";

  var canvas = document.getElementById("liveCanvas");
  if (!canvas || !canvas.getContext) return;
  var ctx = canvas.getContext("2d");
  var caption = document.getElementById("liveCaption");
  var buttons = Array.prototype.slice.call(document.querySelectorAll(".live-states button"));
  var reduced = window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  var SIZE = canvas.width;
  var C = SIZE / 2;
  var STROKE = SIZE * 0.067;
  var ARC_R = C - STROKE / 2;
  var ARC_START = -210.8 * Math.PI / 180;
  var ARC_SWEEP = 241.6 * Math.PI / 180;
  var DOT_R = SIZE * 0.04375;
  var UNIT = SIZE / 64;
  var PCT = 86;

  function clamp01(v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
  function smooth(t) { return t * t * (3 - 2 * t); }

  /* ---------- Aro completo (estado estable de la app) ---------- */
  // F44: estado de carga (arco azul + glow pulsante + segmento viajero que
  // enciende los puntos, como en la app: chargeColor rgb(56,189,248)).
  var CHARGE_BLUE = "56,189,248";
  var CHARGE_DOT_RGB = ["56,189,248", "45,212,191", "74,222,128", "250,204,21"];
  function drawRingBase(charging, now) {
    ctx.beginPath();
    ctx.arc(C, C, ARC_R, ARC_START, ARC_START + ARC_SWEEP);
    ctx.strokeStyle = "rgba(255,255,255,0.235)";
    ctx.lineWidth = STROKE;
    ctx.lineCap = "round";
    ctx.stroke();

    var sweep = ARC_SWEEP * PCT / 100;
    if (charging) {
      var pulse = 0.16 + 0.10 * Math.sin(now / 620);
      ctx.beginPath();
      ctx.arc(C, C, ARC_R, ARC_START, ARC_START + sweep);
      ctx.strokeStyle = "rgba(" + CHARGE_BLUE + "," + pulse.toFixed(3) + ")";
      ctx.lineWidth = STROKE + SIZE * 0.03;
      ctx.stroke();
      // Segmento viajero blanco (20°) recorriendo el círculo completo
      var travel = ((now / 9) % 360) * Math.PI / 180;
      ctx.beginPath();
      ctx.arc(C, C, ARC_R, ARC_START + travel, ARC_START + travel + 20 * Math.PI / 180);
      ctx.strokeStyle = "rgba(255,255,255,0.55)";
      ctx.lineWidth = STROKE * 0.45;
      ctx.stroke();
    }

    ctx.beginPath();
    ctx.arc(C, C, ARC_R, ARC_START, ARC_START + sweep);
    ctx.strokeStyle = charging ? "rgb(" + CHARGE_BLUE + ")" : "#50dc82";
    ctx.lineWidth = STROKE;
    ctx.stroke();

    var travelDeg = (now / 9) % 360;
    var headDeg = ((-210.8 + travelDeg) % 360 + 360) % 360;
    for (var i = 0; i < 4; i++) {
      var angleDeg = 60 + i * 20;
      var a = angleDeg * Math.PI / 180;
      ctx.beginPath();
      ctx.arc(C + ARC_R * Math.cos(a), C + ARC_R * Math.sin(a), DOT_R, 0, Math.PI * 2);
      if (charging) {
        // Estela tras la cabeza del segmento (85°, curva fuerte, como la app)
        var behind = ((headDeg - angleDeg) % 360 + 360) % 360;
        var inten = behind < 85 ? Math.pow(1 - behind / 85, 0.7) : 0;
        if (inten > 0) {
          var cc = CHARGE_DOT_RGB[i].split(",").map(Number);
          var mix = cc.map(function (v) { return Math.round(255 + (v - 255) * inten); });
          ctx.fillStyle = "rgba(" + mix.join(",") + "," + Math.max(i < 3 ? 0.95 : 0.235, inten).toFixed(3) + ")";
        } else {
          ctx.fillStyle = i < 3 ? "rgba(255,255,255,0.95)" : "rgba(255,255,255,0.235)";
        }
      } else {
        ctx.fillStyle = i < 3 ? "rgba(255,255,255,0.95)" : "rgba(255,255,255,0.235)";
      }
      ctx.fill();
    }
  }

  /* F44: rayo de carga central (misma ruta que drawBolt de la app) */
  function drawBolt(now) {
    var pulse = 0.92 + 0.08 * Math.sin(now / 380);
    ctx.save();
    ctx.scale(pulse, pulse);
    ctx.fillStyle = "rgb(" + CHARGE_BLUE + ")";
    ctx.beginPath();
    ctx.moveTo(2.2 * UNIT, -11 * UNIT);
    ctx.lineTo(-4.2 * UNIT, 1.5 * UNIT);
    ctx.lineTo(-0.6 * UNIT, 1.5 * UNIT);
    ctx.lineTo(-2.2 * UNIT, 11 * UNIT);
    ctx.lineTo(5.2 * UNIT, -2 * UNIT);
    ctx.lineTo(1.4 * UNIT, -2 * UNIT);
    ctx.closePath();
    ctx.fill();
    ctx.restore();
  }

  /* ---------- Centros (caja de diseño 64, como en la app) ---------- */
  function drawWifi() {
    var baseY = 5 * UNIT;
    ctx.strokeStyle = "#ffffff";
    ctx.lineWidth = 2.2 * UNIT;
    [4.2, 7.8, 11.4].forEach(function (r) {
      ctx.beginPath();
      ctx.arc(0, baseY, r * UNIT, -135 * Math.PI / 180, -45 * Math.PI / 180);
      ctx.stroke();
    });
    ctx.fillStyle = "#ffffff";
    ctx.beginPath();
    ctx.arc(0, baseY, 1.7 * UNIT, 0, Math.PI * 2);
    ctx.fill();
  }

  function drawNote() {
    // Copia de drawNote de RingView (cabeza rotada, mástil y bandera)
    var headR = 3.6 * UNIT, headCx = -3.2 * UNIT, headCy = 6 * UNIT;
    ctx.save();
    ctx.translate(headCx, headCy);
    ctx.rotate(-20 * Math.PI / 180);
    ctx.fillStyle = "#ffffff";
    ctx.beginPath();
    ctx.ellipse(0, 0, headR, headR * 0.72, 0, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();

    var stemX = headCx + headR * 0.92;
    ctx.strokeStyle = "#ffffff";
    ctx.lineWidth = 2 * UNIT;
    ctx.beginPath();
    ctx.moveTo(stemX, headCy - 1 * UNIT);
    ctx.lineTo(stemX, -9 * UNIT);
    ctx.stroke();
    ctx.beginPath();
    ctx.moveTo(stemX, -9 * UNIT);
    ctx.bezierCurveTo(stemX + 5.5 * UNIT, -7 * UNIT, stemX + 5.5 * UNIT, -3.5 * UNIT, stemX + 2 * UNIT, -1.5 * UNIT);
    ctx.stroke();
  }

  // Icono de WhatsApp aportado por el usuario (img/whatsapp.png, 512×512).
  // Se dibuja tal cual dentro del ring; si aún no cargó, respaldo vectorial.
  var waImg = new Image();
  waImg.src = "img/whatsapp.png";

  function drawWhatsApp(now) {
    var bob = Math.sin(now / 600) * 0.8 * UNIT; // flotación suave al recibir
    if (waImg.complete && waImg.naturalWidth > 0) {
      var s = 25 * UNIT;
      ctx.drawImage(waImg, -s / 2, -s / 2 + bob, s, s);
      return;
    }
    // Respaldo vectorial (burbuja + auricular) mientras carga la imagen
    var r = 11.5 * UNIT;
    var bob = Math.sin(now / 600) * 0.8 * UNIT; // flotación suave al recibir
    ctx.save();
    ctx.translate(0, bob);
    var grad = ctx.createLinearGradient(0, -r, 0, r);
    grad.addColorStop(0, "#25d366");
    grad.addColorStop(1, "#128c7e");
    ctx.beginPath();
    ctx.arc(0, 0, r, 0, Math.PI * 2);
    ctx.fillStyle = grad;
    ctx.fill();
    ctx.clip();

    // Burbuja de chat blanca con rabito
    ctx.fillStyle = "#ffffff";
    ctx.beginPath();
    ctx.ellipse(0, -0.5 * UNIT, 7.6 * UNIT, 6.8 * UNIT, 0, 0, Math.PI * 2);
    ctx.fill();
    ctx.beginPath();
    ctx.moveTo(-6.4 * UNIT, 3.4 * UNIT);
    ctx.lineTo(-8.6 * UNIT, 8.2 * UNIT);
    ctx.lineTo(-3.4 * UNIT, 6.2 * UNIT);
    ctx.closePath();
    ctx.fill();

    // Auricular telefónico dentro de la burbuja (creciente gruesa)
    ctx.strokeStyle = "#128c7e";
    ctx.lineWidth = 2.6 * UNIT;
    ctx.lineCap = "round";
    ctx.beginPath();
    ctx.arc(1.2 * UNIT, -0.6 * UNIT, 4.4 * UNIT, Math.PI * 0.78, Math.PI * 1.62);
    ctx.stroke();
    ctx.restore();
  }

  function drawLabel() {
    ctx.fillStyle = "#ffffff";
    ctx.font = '700 ' + (13.5 * UNIT) + 'px "Arial Narrow", Arial, sans-serif';
    ctx.textAlign = "center";
    ctx.textBaseline = "middle";
    ctx.fillText("4G", 0, 0.5 * UNIT);
  }

  function drawGear(now) {
    // Engranaje de Ajustes que gira muy despacio
    ctx.save();
    ctx.rotate(now / 9000);
    ctx.fillStyle = "#ffffff";
    for (var i = 0; i < 8; i++) {
      ctx.save();
      ctx.rotate(i * Math.PI / 4);
      ctx.fillRect(-2.1 * UNIT, -12.6 * UNIT, 4.2 * UNIT, 6.4 * UNIT);
      ctx.restore();
    }
    ctx.beginPath();
    ctx.arc(0, 0, 8.6 * UNIT, 0, Math.PI * 2);
    ctx.fill();
    ctx.globalCompositeOperation = "destination-out";
    ctx.beginPath();
    ctx.arc(0, 0, 3.9 * UNIT, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();
  }

  var CAPTIONS = {
    es: ["Wi‑Fi conectado", "Música sonando", "Notificación · WhatsApp", "Red móvil · 4G", "Ajustes", "Cargando ⚡"],
    en: ["Wi‑Fi connected", "Music playing", "Notification · WhatsApp", "Mobile network · 4G", "Settings", "Charging ⚡"]
  };
  var lang = "en"; // F19i: por defecto, inglés
  try {
    lang = (window.__auroraLang === "es" || window.localStorage.getItem("aurora-lang-v2") === "es") ? "es" : "en";
  } catch (e) { /* sin storage: inglés por defecto */ }
  function label(i) { return CAPTIONS[lang][i]; }

  var STATES = [
    { draw: drawWifi },
    { draw: drawNote },
    { draw: drawWhatsApp },
    { draw: drawLabel },
    { draw: drawGear },
    { draw: drawBolt }
  ];

  var idx = 0;          // estado actual (completo)
  var from = 0, to = 0; // morph en curso
  var raf = null;

  function setActiveButtons(i) {
    buttons.forEach(function (b, j) { b.classList.toggle("active", j === i); });
  }

  function frame(now, prevIdx, nextIdx, t) {
    ctx.clearRect(0, 0, SIZE, SIZE);
    drawRingBase(nextIdx === 5 || prevIdx === 5, now);   // F44: aro de carga

    ctx.save();
    ctx.translate(C, C);
    if (nextIdx !== prevIdx) {
      // Morph como en la app: anterior se encoge/desvanece, nuevo crece/aparece
      var tp = clamp01(t);
      ctx.save();
      var sPrev = 1 - 0.25 * tp;
      ctx.scale(sPrev, sPrev);
      ctx.globalAlpha = 1 - tp;
      STATES[prevIdx].draw(now);
      ctx.restore();

      ctx.save();
      var sNext = 0.75 + 0.25 * tp;
      ctx.scale(sNext, sNext);
      ctx.globalAlpha = tp;
      STATES[nextIdx].draw(now);
      ctx.restore();
    } else {
      STATES[nextIdx].draw(now);
    }
    ctx.restore();
  }

  var HOLD = 1900, MORPH = 650;
  function goTo(target) {
    if (raf) cancelAnimationFrame(raf);
    from = idx;
    to = ((target % STATES.length) + STATES.length) % STATES.length;
    setActiveButtons(to);
    if (caption) caption.textContent = label(to);

    if (reduced) {
      idx = to;
      frame(performance.now(), idx, idx, 1);
      return;
    }

    var start = null;
    function step(ts) {
      if (start === null) start = ts;
      var el = ts - start;
      if (el < MORPH) {
        frame(ts, from, to, smooth(el / MORPH));
        raf = requestAnimationFrame(step);
      } else if (el < MORPH + HOLD) {
        idx = to;
        frame(ts, idx, idx, 1);
        raf = requestAnimationFrame(step);
      } else {
        goTo(to + 1);
      }
    }
    raf = requestAnimationFrame(step);
  }

  buttons.forEach(function (b) {
    b.addEventListener("click", function () { goTo(parseInt(b.dataset.state, 10)); });
  });

  // Captions en el idioma elegido (evento de i18n.js)
  window.addEventListener("aurora-lang-change", function (e) {
    lang = e.detail === "en" ? "en" : "es";
    var shown = (idx === to) ? to : to;
    if (caption) caption.textContent = label(shown);
  });

  setActiveButtons(0);
  if (reduced) {
    frame(performance.now(), 0, 0, 1);
  } else {
    goTo(0);
  }
})();
