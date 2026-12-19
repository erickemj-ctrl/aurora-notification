/* Aurora Notification — idiomas completos ES / EN.
 *
 * Una versión TODO en español y otra TODO en inglés. El selector ES/EN
 * (navbar) cambia cada cadena marcada con data-i18n, recuerda la elección
 * (localStorage) y acepta ?lang=en|es en la URL. El ring escucha el evento
 * "aurora-lang-change" para traducir sus captions.
 */
(function () {
  "use strict";

  var DICT = {
    es: {
      skip: "Saltar al contenido",
      nav_home: "Inicio", nav_features: "Características", nav_about: "Acerca de",
      nav_dl: "⬇ Descargar",
      tagline: "Inspired by iPhone · Designed for Android",
      download: "⬇ Descargar APK",
      join_group: "💬 Unirme al grupo de Telegram",
      trust1: "Android 12+ · API 31",
      trust2: "Sin Internet por defecto",
      trust3: "Sin rastreo ni cuentas",

      ring_kicker: "Animación en vivo",
      ring_h: "El ring, en tus manos",
      ring_sub: "Tócalo para cambiar de animación y elige tu tema: la misma magia que en tu pantalla.",
      ring_hint: "👆 Toca el ring para avanzar de animación",
      anim_folding: "Folding", anim_soft: "Suave", anim_circle: "Círculo", anim_bounce: "Rebote",
      anim_spin: "Giro", anim_slide: "Desliza", anim_wave: "Onda", anim_pop: "Pop",
      theme_aurora: "Aurora", theme_neon: "Neón", theme_fiel: "Fiel Apple", theme_violet: "Violeta",
      theme_sun: "Sol", theme_fire: "Fuego", theme_ocean: "Océano", theme_lime: "Lima",
      theme_rose: "Rosa", theme_ice: "Hielo",
      play_themes: "▶ Ver los temas",

      see_features: "Ver todas las características →",
      hi1t: "8 estilos, 4 velocidades",
      hi1: "Folding, Suave, Círculo, Rebote, Giro, Desliza, Onda y Pop — desde rápida hasta súper lenta.",
      hi2t: "Se adapta al fondo",
      hi2: "Oscurece sus colores sobre apps claras para verse siempre bien, sin guardar capturas.",
      hi3t: "Privacidad real",
      hi3: "Sin permiso de Internet, sin analítica, sin cuentas. Todo vive en tu teléfono.",

      feat_kicker: "Características",
      feat_h: "Un anillo que lo dice todo",
      feat_sub: "Discreto, vivo y completamente tuyo.",
      bw1t: "Configuración con vista previa en vivo",
      bw1: "Ajustes rehechos con buscador, switches modernos y una vista previa del ring que reacciona al instante mientras cambias tema, tamaño o animación.",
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

      anim_kicker: "Animaciones y temas",
      anim_h: "Ocho formas de desplegarse",
      anim_p: "Cada estilo tiene su personalidad y cuatro velocidades — de la rápida a la súper lenta (2,6 s). Interruptores maestro y de carga para cuando quieres silencio total.",

      cfg_kicker: "Dentro de la app",
      cfg_h: "Todo se ajusta desde la app",
      cfg_sub: "Sin menús eternos — probado en Pixel y Xiaomi/MIUI, en español e inglés.",
      cfg_c2: "Animaciones: interruptores, 8 estilos y súper lenta",
      cfg_c3: "Probado en Pixel y en Xiaomi/MIUI, en español e inglés",
      cfg_c4: "Identidad Aurora Ring: arte del propio proyecto",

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

      beta_kicker: "Beta",
      beta_h: "Estás viendo la beta",
      beta_sub: "v0.3.1-beta · Colors painting the morning — la tercera entrega de la serie.",
      s1: "Descarga e instala el APK (permite instalar de orígenes desconocidos).",
      s2: "Concede los permisos que te pide la app (te explica para qué sirve cada uno).",
      s3: "Únete al grupo de Telegram y cuéntanos cómo se ve en tu móvil.",
      miui_t: "¿Xiaomi / MIUI?",
      miui: "Tras instalar o reiniciar, reactiva \"Dibujar sobre otras apps\" en Ajustes → Apps → Aurora Ring, y permite el autoarranque. La app te lo avisa dentro.",

      about_kicker: "Acerca de",
      about_h: "Sobre Aurora Ring",
      about_slogan: "Una pequeña innovación, mucha imaginación.",
      story_t: "¿Qué es Aurora Ring?",
      story1: "Aurora Ring es un proyecto independiente de Android diseñado para llevar información útil y actividad cotidiana a una experiencia limpia y minimalista.",
      story2: "Reúne información seleccionada — como el estado de la batería, Wi‑Fi, notificaciones y actividad musical — en una experiencia distintiva en la barra de estado.",
      emj_t: "Creado por EMJ Apps",
      emj_full: "Aurora Ring es un proyecto independiente concebido, dirigido y desarrollado bajo EMJ Apps — la identidad personal de desarrollo detrás de este proyecto y otras ideas originales.",
      series_kicker: "Historia",
      series_t: "La serie de versiones",
      series_sub: "Cada versión de Aurora Ring lleva su verso.",
      series_v1: "Lights dancing in the sky — primera versión interna",
      series_v2: "Lights dancing in the sky — primera beta pública",
      series_v3: "First light over the horizon — nueva identidad Aurora Ring",
      series_v4: "Colors painting the morning — próxima versión",
      all_versions: "Ver todas las versiones →",
      tools_kicker: "Cómo se hizo",
      tools_t: "Herramientas de IA y agradecimientos",
      tool1: "Usado para planificación, lluvia de ideas, guía técnica, discusiones de arquitectura y asistencia en el desarrollo.",
      tool2: "Usado para codificación asistida por IA, soporte de implementación y flujos de trabajo de desarrollo de software.",
      stack_t: "Tecnología",
      tools_note: "Estas herramientas apoyaron el proceso de desarrollo. El concepto original, la dirección creativa, las decisiones del proyecto y la responsabilidad final recaen en el creador detrás de EMJ Apps.",
      dev_t: "Dispositivos probados",
      dev_any: "Cualquier Android",
      dev_note: "La app se usa a diario en un Pixel y se verificó en el Xiaomi de la beta; las capturas de la web salen de esos dispositivos.",
      priv_h: "Privacidad sin letra pequeña",
      p1t: "Sin Internet por defecto", p1: "— la app funciona offline; solo si activas el clima pide Internet y ubicación, y solo para eso.",
      p2t: "Sin analítica ni cuentas", p2: "— ni un tracker, ni un registro.",
      p3t: "No leemos el contenido de tus notificaciones", p3: "— solo el nombre de la app emisora (para su ícono).",
      p4t: "Todo se guarda en tu teléfono", p4: "— preferencias locales, punto.",
      cred_t: "Créditos",
      cred1: "Ícono de la app, diseños «Ícono Aurora con anillo de actividad neón» y «Aurora Noti»: autor del proyecto.",
      cred2: "Banner Aurora: arte del autor del proyecto. Mockups de dispositivos: creados para este proyecto (30 modelos).",
      cred3: "Referencia visual: el indicador circular presentado por Apple para el iPhone Duo (2026). La implementación, los glifos y las animaciones son propios; no se usan assets de Apple.",
      lic_t: "Licencia",
      lic1: "Apache License 2.0 — puedes usar, modificar y compartir la app respetando la licencia (archivo LICENSE del proyecto).",
      thanks_t: "Gracias",
      thanks_body: "Gracias por probar Aurora Ring y apoyar el desarrollo independiente. Tus comentarios y sugerencias ayudan a mejorar el proyecto.",
      thanks_slogan: "Ideas que se convierten en aplicaciones.",
      contact_t: "Contacto",
      legal: "Aurora Ring no está afiliado a Apple ni a Google/Android. «Inspired by iPhone» describe la inspiración visual; toda la implementación es original.",

      st_visits: "Visitas", st_downloads: "Descargas",
      ft_code: "Código en GitHub", ft_dl: "Descargas",
      ft_note: "Hecho con ✨ para Android · Requiere Android 12+"
    },

    en: {
      skip: "Skip to content",
      nav_home: "Home", nav_features: "Features", nav_about: "About",
      nav_dl: "⬇ Download",
      tagline: "Inspired by iPhone · Designed for Android",
      download: "⬇ Download the APK",
      join_group: "💬 Join the Telegram group",
      trust1: "Android 12+ · API 31",
      trust2: "Offline by default",
      trust3: "No tracking, no accounts",

      ring_kicker: "Live animation",
      ring_h: "The ring, in your hands",
      ring_sub: "Tap it to change animation and pick your theme: the same magic as on your screen.",
      ring_hint: "👆 Tap the ring to advance the animation",
      anim_folding: "Folding", anim_soft: "Soft", anim_circle: "Circle", anim_bounce: "Bounce",
      anim_spin: "Spin", anim_slide: "Slide", anim_wave: "Wave", anim_pop: "Pop",
      theme_aurora: "Aurora", theme_neon: "Neon", theme_fiel: "Faithful Apple", theme_violet: "Violet",
      theme_sun: "Sun", theme_fire: "Fire", theme_ocean: "Ocean", theme_lime: "Lime",
      theme_rose: "Rose", theme_ice: "Ice",
      play_themes: "▶ Play all themes",

      see_features: "See all features →",
      hi1t: "8 styles, 4 speeds",
      hi1: "Folding, Soft, Circle, Bounce, Spin, Slide, Wave and Pop — from fast to super slow.",
      hi2t: "Adapts to any background",
      hi2: "Darkens its colors over light apps so it always stays readable, without saving screenshots.",
      hi3t: "Real privacy",
      hi3: "No Internet permission, no analytics, no accounts. Everything lives on your phone.",

      feat_kicker: "Features",
      feat_h: "One ring that says it all",
      feat_sub: "Discreet, alive and entirely yours.",
      bw1t: "Settings with a live preview",
      bw1: "Rebuilt settings with search, modern switches and a ring preview that reacts instantly as you change theme, size or animation.",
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

      anim_kicker: "Animations and themes",
      anim_h: "Eight ways to unfold",
      anim_p: "Every style has its own personality and four speeds — from fast to super slow (2.6 s). Master and charging switches for when you want total silence.",

      cfg_kicker: "Inside the app",
      cfg_h: "Everything is set from the app",
      cfg_sub: "No endless menus — tested on Pixel and Xiaomi/MIUI, in English and Spanish.",
      cfg_c2: "Animations: switches, 8 styles and super slow",
      cfg_c3: "Tested on Pixel and on Xiaomi/MIUI, in English and Spanish",
      cfg_c4: "Aurora Ring identity: art from the project itself",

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
      na2: "Slide — glides in from above, soft",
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

      beta_kicker: "Beta",
      beta_h: "You're looking at the beta",
      beta_sub: "v0.3.1-beta · Colors painting the morning — the third installment of the series.",
      s1: "Download and install the APK (allow installs from unknown sources).",
      s2: "Grant the permissions the app asks for (it explains what each one is for).",
      s3: "Join the Telegram group and tell us how it looks on your phone.",
      miui_t: "Xiaomi / MIUI?",
      miui: "After installing or restarting, turn \"Draw over other apps\" back on in Settings → Apps → Aurora Ring, and allow autostart. The app will warn you inside.",

      about_kicker: "About",
      about_h: "About Aurora Ring",
      about_slogan: "A little innovation, a lot of imagination.",
      story_t: "What is Aurora Ring?",
      story1: "Aurora Ring is an independent Android project designed to bring useful information and everyday activity into a clean, minimal experience.",
      story2: "It brings selected information — such as battery status, Wi‑Fi, notifications and music activity — into a distinctive status bar experience.",
      emj_t: "Created by EMJ Apps",
      emj_full: "Aurora Ring is an independent project conceived, directed and developed under EMJ Apps — the personal developer identity behind this project and other original ideas.",
      series_kicker: "History",
      series_t: "The version series",
      series_sub: "Every Aurora Ring version carries its verse.",
      series_v1: "Lights dancing in the sky — first internal version",
      series_v2: "Lights dancing in the sky — first public beta",
      series_v3: "First light over the horizon — new Aurora Ring identity",
      series_v4: "Colors painting the morning — upcoming version",
      all_versions: "See all versions →",
      tools_kicker: "How it was made",
      tools_t: "AI tools & acknowledgments",
      tool1: "Used for planning, brainstorming, technical guidance, architecture discussions and development assistance.",
      tool2: "Used for AI-assisted coding, implementation support and software development workflows.",
      stack_t: "Technology",
      tools_note: "These tools supported the development process. The original concept, creative direction, project decisions and final responsibility remain with the creator behind EMJ Apps.",
      dev_t: "Tested devices",
      dev_any: "Any Android",
      dev_note: "The app is used daily on a Pixel and was verified on the beta's Xiaomi; the website screenshots come from those devices.",
      priv_h: "Privacy with no fine print",
      p1t: "No internet by default", p1: "— the app works offline; only if you enable weather does it ask for internet and location, and only for that.",
      p2t: "No analytics or accounts", p2: "— not a single tracker, not a single log.",
      p3t: "We don't read your notification content", p3: "— only the sending app's name (for its icon).",
      p4t: "Everything stays on your phone", p4: "— local preferences, period.",
      cred_t: "Credits",
      cred1: "App icon and designs “Aurora icon with neon activity ring” and “Aurora Noti”: by the project author.",
      cred2: "Aurora banner: art by the project author. Device mockups: created for this project (30 models).",
      cred3: "Visual reference: the circular indicator presented by Apple for the iPhone Duo (2026). The implementation, glyphs and animations are original; no Apple assets are used.",
      lic_t: "License",
      lic1: "Apache License 2.0 — you can use, modify and share the app while respecting the license (see the project's LICENSE file).",
      thanks_t: "Thank you",
      thanks_body: "Thank you for trying Aurora Ring and supporting independent development. Your feedback and suggestions help make the project better.",
      thanks_slogan: "Ideas that become applications.",
      contact_t: "Contact",
      legal: "Aurora Ring is not affiliated with Apple or Google/Android. “Inspired by iPhone” describes the visual inspiration; the entire implementation is original.",

      st_visits: "Visits", st_downloads: "Downloads",
      ft_code: "Code on GitHub", ft_dl: "Downloads",
      ft_note: "Made with ✨ for Android · Requires Android 12+"
    }
  };

  var TITLES = {
    es: "Aurora Ring — Inspired by iPhone, designed for Android",
    en: "Aurora Ring — Inspired by iPhone, designed for Android"
  };

  /* El idioma POR DEFECTO es inglés. La preferencia guardada manda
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
