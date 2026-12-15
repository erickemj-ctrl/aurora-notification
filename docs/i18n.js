/* Aurora Notification — idiomas completos ES / EN (F19h).
 *
 * Una versión TODO en español y otra TODO en inglés. El selector ES/EN
 * (esquina superior) cambia cada cadena marcada con data-i18n, recuerda la
 * elección (localStorage) y acepta ?lang=en|es en la URL. El ring en vivo
 * escucha el evento "aurora-lang-change" para traducir sus captions.
 */
(function () {
  "use strict";

  var DICT = {
    es: {
      tagline: "Tu estado, en un anillo.",
      download: "⬇ Descargar APK",
      join_group: "💬 Unirme al grupo de Telegram",
      hero_note: "Android 12+ · Sin Internet · Sin rastreo",
      anim_folding: "Folding", anim_soft: "Suave", anim_circle: "Círculo", anim_bounce: "Rebote",
      theme_aurora: "Aurora", theme_neon: "Neón", theme_fiel: "Fiel Apple", theme_violet: "Violeta",
      theme_sun: "Sol", theme_fire: "Fuego", theme_ocean: "Océano", theme_lime: "Lima",
      theme_rose: "Rosa", theme_ice: "Hielo",
      play_themes: "▶ Ver los temas",
      feat_h: "Un anillo que lo dice todo",
      feat_sub: "Discreto, vivo y completamente tuyo.",
      f1t: "Estado real",
      f1: "Batería con color semántico, señal, red (Wi‑Fi / 4G / 5G), música sonando y el ícono de la app que notifica — todo en un anillo.",
      f2t: "10 temas + aleatorio",
      f2: "Elige tu estilo o lanza los dados 🎲: combinaciones infinitas con un toque.",
      f3t: "Escenas favoritas",
      f3: "Guarda tu combinación perfecta (tema, tamaño, animación, posición) con un nombre y actívala cuando quieras.",
      f4t: "Gestos opcionales",
      f4: "Tocar abre la configuración; mantener muestra acciones rápidas (▶/⏸ y linterna). ¿Prefieres solo decoración? Desactívalos.",
      f5t: "Ocultado inteligente",
      f5: "Se esconde en tus apps bancarias, con horario \"No molestar\" y sin dejar ventanas que detectar.",
      f6t: "Tile y 3 widgets",
      f6: "Un toque en Ajustes rápidos para mostrar/ocultar el ring, y widgets en el escritorio: miniatura del ring, interruptor y acciones.",
      f7t: "Animaciones",
      f7: "El ring se despliega al arrancar con 4 estilos de animación y 3 velocidades.",
      f8t: "Detalles finos",
      f8: "Zona segura (nunca tapa la barra de estado), feedback háptico y porcentaje de batería opcional.",
      live_h: "El ring, vivo",
      live_sub: "El centro cambia con lo que pasa a tu alrededor.",
      st_wifi: "Wi‑Fi", st_music: "Música", st_whatsapp: "WhatsApp", st_net: "Red 4G", st_settings: "Ajustes",
      cfg_h: "Dentro de la configuración",
      cfg_sub: "Todo se ajusta desde la app — sin menús eternos.",
      cfg_c1: "Permisos y ajustes principales",
      cfg_c2: "Apariencia, temas y escenas",
      cfg_c3: "Comportamiento del ring",
      priv_h: "Privacidad sin letra pequeña",
      p1t: "Sin permiso de Internet", p1: "— la app no puede enviar nada a ninguna parte.",
      p2t: "Sin analítica ni cuentas", p2: "— ni un tracker, ni un registro.",
      p3t: "No leemos el contenido de tus notificaciones", p3: "— solo el nombre de la app emisora (para su ícono).",
      p4t: "Todo se guarda en tu teléfono", p4: "— preferencias locales, punto.",
      beta_h: "Estás viendo la beta",
      beta_sub: "v0.2.0-beta · Lights dancing in the sky — el primer verso de la serie.",
      s1: "Descarga e instala el APK (permite instalar de orígenes desconocidos).",
      s2: "Concede los permisos que te pide la app (te explica para qué sirve cada uno).",
      s3: "Únete al grupo de Telegram y cuéntanos cómo se ve en tu móvil.",
      miui_t: "¿Xiaomi / MIUI?",
      miui: "Tras instalar o reiniciar, reactiva \"Dibujar sobre otras apps\" en Ajustes → Apps → Aurora Notification, y permite el autoarranque. La app te lo avisa dentro.",
      ft_code: "Código en GitHub", ft_dl: "Descargas",
      ft_note: "Hecho con ✨ para Android · Requiere Android 12+"
    },
    en: {
      tagline: "Your status, in one ring.",
      download: "⬇ Download the APK",
      join_group: "💬 Join the Telegram group",
      hero_note: "Android 12+ · No internet · No tracking",
      anim_folding: "Folding", anim_soft: "Soft", anim_circle: "Circle", anim_bounce: "Bounce",
      theme_aurora: "Aurora", theme_neon: "Neon", theme_fiel: "Faithful Apple", theme_violet: "Violet",
      theme_sun: "Sun", theme_fire: "Fire", theme_ocean: "Ocean", theme_lime: "Lime",
      theme_rose: "Rose", theme_ice: "Ice",
      play_themes: "▶ Play all themes",
      feat_h: "One ring that says it all",
      feat_sub: "Discreet, alive and entirely yours.",
      f1t: "Real status",
      f1: "Battery with semantic color, signal, network (Wi‑Fi / 4G / 5G), music playing and the icon of the app that notified you — all in one ring.",
      f2t: "10 themes + random",
      f2: "Pick your style or roll the dice 🎲: endless combinations with one tap.",
      f3t: "Favorite scenes",
      f3: "Save your perfect combination (theme, size, animation, position) with a name and activate it whenever you like.",
      f4t: "Optional gestures",
      f4: "Tap opens settings; long-press shows quick actions (▶/⏸ and torch). Prefer pure decoration? Turn gestures off.",
      f5t: "Smart hiding",
      f5: "It hides in your banking apps, on a \"Do not disturb\" schedule, and without leaving any windows to detect.",
      f6t: "Tile & 3 widgets",
      f6: "One tap in Quick Settings to show/hide the ring, plus home-screen widgets: ring preview, switch and actions.",
      f7t: "Animations",
      f7: "The ring unfolds at startup with 4 animation styles and 3 speeds.",
      f8t: "Fine details",
      f8: "Safe zone (never covers the status bar), haptic feedback and optional battery percentage.",
      live_h: "The ring, alive",
      live_sub: "The center changes with what's happening around you.",
      st_wifi: "Wi‑Fi", st_music: "Music", st_whatsapp: "WhatsApp", st_net: "4G network", st_settings: "Settings",
      cfg_h: "Inside the settings",
      cfg_sub: "Everything is set from the app — no endless menus.",
      cfg_c1: "Permissions and main settings",
      cfg_c2: "Appearance, themes and scenes",
      cfg_c3: "Ring behavior",
      priv_h: "Privacy with no fine print",
      p1t: "No internet permission", p1: "— the app cannot send anything anywhere.",
      p2t: "No analytics or accounts", p2: "— not a single tracker, not a single log.",
      p3t: "We don't read your notification content", p3: "— only the sending app's name (for its icon).",
      p4t: "Everything stays on your phone", p4: "— local preferences, period.",
      beta_h: "You're looking at the beta",
      beta_sub: "v0.2.0-beta · Lights dancing in the sky — the first verse of the series.",
      s1: "Download and install the APK (allow installs from unknown sources).",
      s2: "Grant the permissions the app asks for (it explains what each one is for).",
      s3: "Join the Telegram group and tell us how it looks on your phone.",
      miui_t: "Xiaomi / MIUI?",
      miui: "After installing or restarting, turn \"Draw over other apps\" back on in Settings → Apps → Aurora Notification, and allow autostart. The app will warn you inside.",
      ft_code: "Code on GitHub", ft_dl: "Downloads",
      ft_note: "Made with ✨ for Android · Requires Android 12+"
    }
  };

  var TITLES = {
    es: "Aurora Notification — Tu estado, en un anillo",
    en: "Aurora Notification — Your status, in one ring"
  };

  /* F19i: el idioma POR DEFECTO es inglés. La preferencia guardada manda
     (clave v2: la antigua de las pruebas ya no cuenta). */
  var STORAGE_KEY = "aurora-lang-v2";
  function initialLang() {
    var q = new URLSearchParams(window.location.search).get("lang");
    if (q === "en" || q === "es") return q;
    var saved = null;
    try { saved = window.localStorage.getItem(STORAGE_KEY); } catch (e) { /* sin storage */ }
    return saved === "es" ? "es" : "en";
  }

  function apply(lang) {
    var dict = DICT[lang] || DICT.es;
    document.querySelectorAll("[data-i18n]").forEach(function (el) {
      var v = dict[el.getAttribute("data-i18n")];
      if (typeof v === "string") el.textContent = v;
    });
    document.documentElement.lang = lang;
    document.title = TITLES[lang];
    var bEs = document.getElementById("langEs");
    var bEn = document.getElementById("langEn");
    if (bEs) bEs.classList.toggle("active", lang === "es");
    if (bEn) bEn.classList.toggle("active", lang === "en");
    try { window.localStorage.setItem(STORAGE_KEY, lang); } catch (e) { /* sin storage */ }
    window.__auroraLang = lang;
    window.dispatchEvent(new CustomEvent("aurora-lang-change", { detail: lang }));
  }

  var bEs = document.getElementById("langEs");
  var bEn = document.getElementById("langEn");
  if (bEs) bEs.addEventListener("click", function () { apply("es"); });
  if (bEn) bEn.addEventListener("click", function () { apply("en"); });

  apply(initialLang());
})();
