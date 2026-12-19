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
      tagline: "Inspired by iPhone · Designed for Android",
      download: "⬇ Descargar APK",
      join_group: "💬 Unirme al grupo de Telegram",
      hero_note: "Android 12+ · Sin Internet por defecto · Sin rastreo",
      anim_folding: "Folding", anim_soft: "Suave", anim_circle: "Círculo", anim_bounce: "Rebote",
      anim_spin: "Giro", anim_slide: "Desliza", anim_wave: "Onda", anim_pop: "Pop",
      theme_aurora: "Aurora", theme_neon: "Neón", theme_fiel: "Fiel Apple", theme_violet: "Violeta",
      theme_sun: "Sol", theme_fire: "Fuego", theme_ocean: "Océano", theme_lime: "Lima",
      theme_rose: "Rosa", theme_ice: "Hielo",
      play_themes: "▶ Ver los temas",
      feat_h: "Un anillo que lo dice todo",
      feat_sub: "Discreto, vivo y completamente tuyo.",
      f1t: "Estado real",
      f1: "Batería con color semántico, señal, red (Wi‑Fi / 4G / 5G), música sonando y el ícono de la app que notifica — todo en un anillo.",
      f2t: "Destellos útiles",
      f2: "La hora o tu alarma cada cierto tiempo, el clima (opcional), avisos al cargar y un temporizador visible en el centro — sin abrir la app.",
      f3t: "10 temas + aleatorio",
      f3: "Píldoras con los colores de cada tema, combinaciones 🎲 infinitas y Escenas con nombre para guardar tus favoritas.",
      f4t: "Animaciones",
      f4: "8 estilos (Folding, Suave, Círculo, Rebote, Giro, Desliza, Onda, Pop) y 4 velocidades, hasta la súper lenta — con interruptores maestro y de carga.",
      f5t: "Gestos opcionales",
      f5: "Tocar abre la configuración; mantener muestra acciones rápidas (▶/⏸, linterna y temporizador). ¿Prefieres solo decoración? Desactívalos.",
      f6t: "Ocultado inteligente",
      f6: "Se esconde en tus apps bancarias, con horario \"No molestar\" y en horizontal — sin dejar ventanas que detectar.",
      f7t: "Tile y 3 widgets",
      f7: "Un toque en Ajustes rápidos para mostrar/ocultar el ring, y widgets renovados en el escritorio: miniatura del ring, interruptor y acciones.",
      f8t: "Se adapta al fondo",
      f8: "Oscurece sus colores sobre apps claras para verse siempre bien. Zona segura, feedback háptico, % de batería opcional y app en español e inglés.",
      live_h: "El ring, vivo",
      live_sub: "El centro cambia con lo que pasa a tu alrededor.",
      st_wifi: "Wi‑Fi", st_music: "Música", st_whatsapp: "WhatsApp", st_net: "Red 4G", st_settings: "Ajustes",
      cfg_h: "Dentro de la configuración",
      cfg_sub: "Todo se ajusta desde la app — sin menús eternos.",
      cfg_c1: "Configuración nueva: vista previa en vivo y buscador",
      cfg_c2: "Animaciones: interruptores, 8 estilos y súper lenta",
      cfg_c3: "Probado en Pixel y en Xiaomi/MIUI, en español e inglés",
      priv_h: "Privacidad sin letra pequeña",
      p1t: "Sin Internet por defecto", p1: "— la app funciona offline; solo si activas el clima pide Internet y ubicación, y solo para eso.",
      p2t: "Sin analítica ni cuentas", p2: "— ni un tracker, ni un registro.",
      p3t: "Por defecto no leemos el contenido de tus notificaciones", p3: "— solo el nombre de la app emisora (para su ícono). La vista previa de mensajes es opcional y apagada por defecto.",
      p4t: "Todo se guarda en tu teléfono", p4: "— preferencias locales, punto.",
      beta_h: "Estás viendo la beta",
      beta_sub: "v0.3.1-beta · Colors painting the morning — la tercera entrega de la serie.",
      s1: "Descarga e instala el APK (permite instalar de orígenes desconocidos).",
      s2: "Concede los permisos que te pide la app (te explica para qué sirve cada uno).",
      s3: "Únete al grupo de Telegram y cuéntanos cómo se ve en tu móvil.",
      miui_t: "¿Xiaomi / MIUI?",
      miui: "Tras instalar o reiniciar, reactiva \"Dibujar sobre otras apps\" en Ajustes → Apps → Aurora Ring, y permite el autoarranque. La app te lo avisa dentro.",
      ft_code: "Código en GitHub", ft_dl: "Descargas",
      ft_note: "Hecho con ✨ para Android · Requiere Android 12+",
      news_h: "Novedades de la 0.3.0",
      news_sub: "First light over the horizon — todo lo que trae el segundo verso.",
      news_new_t: "Nuevo en esta versión",
      nw1: "Identidad Aurora Ring: banner, icono y frase nuevos",
      nw2: "Ajustes rehechos: vista previa en vivo, buscador y switches",
      nw3: "De un vistazo: hora, alarma, clima opcional, momentos y temporizador",
      nw4: "Se adapta a fondos claros y oscuros (solo mide el brillo)",
      nw5: "App completa en español e inglés, con selector en Información",
      nw6: "Widgets renovados y tile «Aurora Ring» en Ajustes rápidos",
      news_anim_t: "Animaciones nuevas",
      na1: "Giro — el ring rota hasta encajar al desplegarse",
      na2: "Desliza — entra desde arriba, suave",
      na3: "Onda — respiración suave y puntos en cascada",
      na4: "Pop — aparece de golpe con un pelín de overshoot",
      na5: "Velocidad súper lenta (2,6 s) + interruptores maestro y de carga",
      news_theme_t: "Temas renovados",
      nt1: "Los 10 temas con píldoras de color en vivo: ves sus colores antes de tocar",
      nt2: "Combinación aleatoria 🎲 y Escenas con nombre para las tuyas",
      news_charge_t: "Animación de carga",
      nc1: "Arco azul eléctrico con pulso suave y destello al completar la vuelta",
      nc2: "Segmento viajero que enciende los 4 puntos de señal con sus colores",
      nc3: "Interruptor en Animaciones para apagarla y ahorrar batería",
      news_fix_t: "Corregido",
      nf1: "El scroll de Ajustes ya no salta al principio",
      nf2: "Crash en bucle del servicio de accesibilidad (pantalla segura)",
      nf3: "El estado «Ring: activo» ya no se queda pegado tras arrancar",
      nf4: "Etiqueta 4G/5G siempre centrada tras los destellos",
      nf5: "Muestreo de fondo más eficiente (recorte previo, menos gasto)",
      n31_h: "Novedades de la 0.3.1",
      n31_sub: "Nuevos iconos, tu batería a tu manera y ajustes más claros.",
      n31_icons_t: "Nuevos sets de iconos",
      n31_i1: "Sets 3, 4, 5 y 6: 81 iconos nuevos + kit de botones para el hub",
      n31_i2: "Mismo trazo y brillo que el Set 1: la familia completa, unida",
      n31_pct_t: "Tu batería, a tu manera",
      n31_p1: "Porcentaje arriba del ring con anillo partido y número que rueda hasta su sitio (opcional)",
      n31_p2: "Slider para mover el % horizontalmente, hasta donde quieras",
      n31_p3: "«Reubicar» con coordenadas visibles y sliders X/Y — sin adivinar",
      n31_set_t: "Ajustes más claros",
      n31_s1: "About Aurora Ring con la identidad EMJ Apps",
      n31_s2: "«Adaptar al fondo» unificado: Fijo · Suave · Desactivado",
      n31_s3: "«Ocultar en horizontal» junto al resto de reglas de Ambient",
      n31_s4: "Vista previa reordenada y con espacio: los chips ya no se cortan",
      n31_fix_t: "Corregido",
      n31_f1: "Los presets ya no apagan el porcentaje",
      n31_f2: "El número ya no se sale de la pantalla al girar el móvil",
      n31_f3: "La vista previa ya no desborda en Xiaomi/MIUI",
      phone_h: "Así se ve en tu pantalla",
      phone_sub: "La misma animación y los mismos temas, flotando sobre tu móvil — como en la app.",
      phone_date: "Sábado, 19 de diciembre",
      phone_note: "Los botones de arriba cambian el estilo y el tema también aquí: pruébalos.",
      st_visits: "Visitas",
      st_downloads: "Descargas",
      emj_t: "Creado por EMJ Apps",
      emj_d: "EMJ Apps es la identidad personal detrás de Aurora Ring: proyectos Android independientes, hechos con cuidado, sin cuentas y sin rastreo.",
      st_charging: "Cargando"
    },
    en: {
      tagline: "Inspired by iPhone · Designed for Android",
      download: "⬇ Download the APK",
      join_group: "💬 Join the Telegram group",
      hero_note: "Android 12+ · Offline-first · No tracking",
      anim_folding: "Folding", anim_soft: "Soft", anim_circle: "Circle", anim_bounce: "Bounce",
      anim_spin: "Spin", anim_slide: "Slide", anim_wave: "Wave", anim_pop: "Pop",
      theme_aurora: "Aurora", theme_neon: "Neon", theme_fiel: "Faithful Apple", theme_violet: "Violet",
      theme_sun: "Sun", theme_fire: "Fire", theme_ocean: "Ocean", theme_lime: "Lime",
      theme_rose: "Rose", theme_ice: "Ice",
      play_themes: "▶ Play all themes",
      feat_h: "One ring that says it all",
      feat_sub: "Discreet, alive and entirely yours.",
      f1t: "Real status",
      f1: "Battery with semantic color, signal, network (Wi‑Fi / 4G / 5G), music playing and the icon of the app that notified you — all in one ring.",
      f2t: "Useful glances",
      f2: "The time or your alarm every so often, the weather (optional), charging moments and a countdown in the center — without opening the app.",
      f3t: "10 themes + random",
      f3: "Color pills for every theme, endless 🎲 combos and named Scenes to save your favorites.",
      f4t: "Animations",
      f4: "8 styles (Folding, Soft, Circle, Bounce, Spin, Slide, Wave, Pop) and 4 speeds up to super slow — with master and charging switches.",
      f5t: "Optional gestures",
      f5: "Tap opens settings; long-press shows quick actions (▶/⏸, torch and timer). Prefer pure decoration? Turn gestures off.",
      f6t: "Smart hiding",
      f6: "It hides in your banking apps, on a \"Do not disturb\" schedule and in landscape — without leaving any windows to detect.",
      f7t: "Tile & 3 widgets",
      f7: "One tap in Quick Settings to show/hide the ring, plus refreshed home-screen widgets: ring preview, switch and actions.",
      f8t: "Adapts to any background",
      f8: "Darkens its colors over light apps so it always stays readable. Safe zone, haptic feedback, optional battery % and the app in English and Spanish.",
      live_h: "The ring, alive",
      live_sub: "The center changes with what's happening around you.",
      st_wifi: "Wi‑Fi", st_music: "Music", st_whatsapp: "WhatsApp", st_net: "4G network", st_settings: "Settings",
      cfg_h: "Inside the settings",
      cfg_sub: "Everything is set from the app — no endless menus.",
      cfg_c1: "New settings: live preview and search",
      cfg_c2: "Animations: switches, 8 styles and super slow",
      cfg_c3: "Tested on Pixel and Xiaomi/MIUI, in English and Spanish",
      priv_h: "Privacy with no fine print",
      p1t: "No internet by default", p1: "— the app works offline; only if you enable weather does it ask for internet and location, and only for that.",
      p2t: "No analytics or accounts", p2: "— not a single tracker, not a single log.",
      p3t: "By default we don't read your notification content", p3: "— only the sending app's name (for its icon). The message preview is optional and off by default.",
      p4t: "Everything stays on your phone", p4: "— local preferences, period.",
      beta_h: "You're looking at the beta",
      beta_sub: "v0.3.1-beta · Colors painting the morning — the third installment of the series.",
      s1: "Download and install the APK (allow installs from unknown sources).",
      s2: "Grant the permissions the app asks for (it explains what each one is for).",
      s3: "Join the Telegram group and tell us how it looks on your phone.",
      miui_t: "Xiaomi / MIUI?",
      miui: "After installing or restarting, turn \"Draw over other apps\" back on in Settings → Apps → Aurora Ring, and allow autostart. The app will warn you inside.",
      ft_code: "Code on GitHub", ft_dl: "Downloads",
      ft_note: "Made with ✨ for Android · Requires Android 12+",
      news_h: "What's new in 0.3.0",
      news_sub: "First light over the horizon — everything in the second verse.",
      news_new_t: "New in this version",
      nw1: "Aurora Ring identity: new banner, icon and tagline",
      nw2: "Rebuilt settings: live preview, search and switches",
      nw3: "At a glance: clock, alarm, optional weather, special moments and timer",
      nw4: "Adapts to light and dark backgrounds (brightness only)",
      nw5: "Full app in English and Spanish, with a selector in Information",
      nw6: "Refreshed widgets and the “Aurora Ring” Quick Settings tile",
      news_anim_t: "New animations",
      na1: "Spin — the ring rotates into place as it unfolds",
      na2: "Slide — glides in from above",
      na3: "Wave — gentle breathing with cascading dots",
      na4: "Pop — pops in with a touch of overshoot",
      na5: "Super slow speed (2.6 s) + master and charging switches",
      news_theme_t: "Refreshed themes",
      nt1: "All 10 themes as live color pills: see their colors before you tap",
      nt2: "Random 🎲 combinations and named Scenes for your own",
      news_charge_t: "Charging animation",
      nc1: "Electric blue arc with a soft pulse and a flash each lap",
      nc2: "Traveling segment that lights up the 4 signal dots in their colors",
      nc3: "A switch in Animations to turn it off and save battery",
      news_fix_t: "Fixed",
      nf1: "Settings scroll no longer jumps back to the top",
      nf2: "Accessibility service crash loop (secure screens)",
      nf3: "“Ring: active” status no longer gets stuck after startup",
      nf4: "4G/5G label stays centered after glances",
      nf5: "Background sampling is lighter (cropped first, less battery)",
      n31_h: "What's new in 0.3.1",
      n31_sub: "New icons, your battery your way and clearer settings.",
      n31_icons_t: "New icon sets",
      n31_i1: "Sets 3, 4, 5 and 6: 81 new icons + a button kit for the hub",
      n31_i2: "Same stroke and glow as Set 1: the whole family, united",
      n31_pct_t: "Your battery, your way",
      n31_p1: "Battery % above the ring with a split arc and a number that rolls into place (optional)",
      n31_p2: "Slider to move the % horizontally, wherever you want",
      n31_p3: "“Reposition” with visible coordinates and X/Y sliders — no guessing",
      n31_set_t: "Clearer settings",
      n31_s1: "About Aurora Ring with the EMJ Apps identity",
      n31_s2: "Unified “Adapt to background”: Fixed · Smooth · Off",
      n31_s3: "“Hide in landscape” next to the rest of the Ambient rules",
      n31_s4: "Reordered and roomier preview: chips no longer get cut off",
      n31_fix_t: "Fixed",
      n31_f1: "Presets no longer switch the battery % off",
      n31_f2: "The number no longer overflows when you rotate the phone",
      n31_f3: "Preview no longer overflows on Xiaomi/MIUI",
      phone_h: "This is how it looks on your screen",
      phone_sub: "The same animation and themes, floating over your phone — just like in the app.",
      phone_date: "Saturday, December 19",
      phone_note: "The buttons above change the style and theme here too: try them.",
      st_visits: "Visits",
      st_downloads: "Downloads",
      emj_t: "Created by EMJ Apps",
      emj_d: "EMJ Apps is the personal identity behind Aurora Ring: independent Android projects, made with care, no accounts and no tracking.",
      st_charging: "Charging"
    }
  };

  var TITLES = {
    es: "Aurora Ring — Inspired by iPhone, designed for Android",
    en: "Aurora Ring — Inspired by iPhone, designed for Android"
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
