# Anuncio v0.3.1-beta — textos listos para publicar (NO publicados automáticamente)

> Copia y pega cada bloque tal cual. Enlaces:
> - **Web:** https://erickemj-ctrl.github.io/aurora-notification/
> - **Release:** https://github.com/erickemj-ctrl/aurora-notification/releases/tag/v0.3.1-beta
> - **APK directo:** https://github.com/erickemj-ctrl/aurora-notification/releases/download/v0.3.1-beta/app-release.apk
> - **Telegram:** https://t.me/+aqNAxPRv4L0wZWIx
> - **Repo:** https://github.com/erickemj-ctrl/aurora-notification
>
> Sugerencia visual: adjunta el **banner nuevo** (ver prompt para ChatGPT abajo) o
> `docs/img/og.jpg` / `beta/Aurora sobre valles al amanecer (1).png`.

---

## 🐦 X / Twitter — hilo (6 tuits)

**1/6**
🌅 ¡Nueva versión! Aurora Ring v0.3.1-beta «Colors painting the morning» ya está aquí 🎨

Inspired by iPhone · Designed for Android

⬇️ https://github.com/erickemj-ctrl/aurora-notification/releases/tag/v0.3.1-beta
🌐 https://erickemj-ctrl.github.io/aurora-notification/

**2/6**
✨ Bienvenida con video: en la primera instalación aparece un popup con la aurora animada, «Bienvenido a Aurora Ring» y música suave 🎵 — se reproduce una vez y la ventana se cierra sola. Y puedes repetirla desde Acerca de.

**3/6**
🔋 Tu batería, a tu manera: % arriba del ring con anillo partido que rueda hasta su sitio — con slider para moverlo horizontalmente. Opcional, como siempre.

**4/6**
🎨81 iconos nuevos (Sets3-6), About con la identidad EMJ Apps y la serie de versiones donde cada versión despliega sus features.
⚙️ Ajustes más claros: adaptación unificada, «Ocultar en horizontal» en Ambient y vista previa sin chips cortados.

**5/6**
🛠️ Además: reubicar con coordenadas y sliders X/Y (¡llega hasta el borde de la barra!), y la burbuja de mensajes sigue siendo clickeable aunque desactives los gestos del ring.
🌐 Web renovada: pestañas, video de fondo y contadores de visitas y descargas.

**6/6**
🔒 Sin Internet por defecto. Sin rastreo. Sin cuentas.
Android12+ · probada en Pixel y Xiaomi ✅

⬇️ https://github.com/erickemj-ctrl/aurora-notification/releases/tag/v0.3.1-beta
💬 https://t.me/+aqNAxPRv4L0wZWIx

#Android #OpenSource

---

## 🧵 Threads — publicación única

🎨 ¡Nueva versión de Aurora Ring! ✨

**v0.3.1-beta · Colors painting the morning**
*Inspired by iPhone · Designed for Android*

El ring de estado para tu pantalla, ahora con:

🎬 **Bienvenida con video** — en la primera instalación, un popup con la aurora animada, «Bienvenido a Aurora Ring» y música suave; se cierra solo cuando termina y puedes repetirlo desde Acerca de
🔋 **Tu batería a tu manera** — % arriba del ring con anillo partido que rueda hasta su sitio + slider horizontal (opcional)
🎨 **81 iconos nuevos** (Sets3-6) + About con la identidad EMJ Apps y la serie de versiones desplegable
⚙️ **Ajustes más claros** — adaptación unificada (Fijo · Suave · Desactivado), «Ocultar en horizontal» en Ambient, vista previa sin chips cortados
🧭 **Reubicar** con coordenadas visibles y sliders X/Y
🛠️ **Fix**: la burbuja de mensajes sigue siendo clickeable con los gestos del ring desactivados

🔒 Sin Internet por defecto · Sin rastreo · Sin cuentas
📱 Android12+ · probada en Pixel y Xiaomi ✅

⬇️ Descarga: https://github.com/erickemj-ctrl/aurora-notification/releases/tag/v0.3.1-beta
🌐 En vivo: https://erickemj-ctrl.github.io/aurora-notification/
💬 Testers: https://t.me/+aqNAxPRv4L0wZWIx

¿La pruebas y me cuentas cómo se ve en tu móvil? 🌌

#Android #OpenSource

---

## ✈️ WhatsApp — estado

**Opción A (imagen del banner + caption):**
🎨 Aurora Ring v0.3.1-beta — *Colors painting the morning*
✨ Bienvenida con video y música · % de batería a tu manera ·81 iconos nuevos
⬇️ https://github.com/erickemj-ctrl/aurora-notification/releases/tag/v0.3.1-beta

**Opción B (texto corto):**
✨ Ya está Aurora Ring v0.3.1-beta — Colors painting the morning 🎨
⬇️ https://github.com/erickemj-ctrl/aurora-notification/releases/tag/v0.3.1-beta

---

## 🤖 Prompt + JSON para ChatGPT — banner de publicaciones

**Pega esto en ChatGPT (adjunta antes los3 archivos: `docs/img/logo.jpg` = logo Aurora, `docs/img/emj_logo.png` = logo EMJ Apps, `beta/Aurora sobre valles al amanecer (1).png` = arte de referencia):**

---

Eres diseñador gráfico senior especializado en banners de lanzamiento de apps. Diseña **un banner de publicación** para la release v0.3.1-beta de Aurora Ring, siguiendo EXCLUSIVAMENTE el siguiente JSON y los assets que adjunto (logo Aurora, logo EMJ Apps y el frame de aurora de referencia). No inventes textos, colores ni logos que no estén en el JSON. Devuélveme el arte final en los4 formatos listados, listo para publicar.

```json
{
  "project": {
    "name": "Aurora Ring",
    "tagline": "Inspired by iPhone · Designed for Android",
    "version": "v0.3.1-beta",
    "verse": "Colors painting the morning",
    "creator": "EMJ Apps",
    "footer_line": "Designed by EMJ Apps",
    "links": {
      "download": "https://github.com/erickemj-ctrl/aurora-notification/releases/tag/v0.3.1-beta",
      "web": "https://erickemj-ctrl.github.io/aurora-notification/"
    }
  },
  "outputs": [
    { "id": "x_feed",      "size": [1600, 900],  "use": "X/Twitter e Instagram feed" },
    { "id": "threads",     "size": [1080, 1350], "use": "Threads (4:5)" },
    { "id": "wa_status",   "size": [1080, 1920], "use": "Estado de WhatsApp / historias" },
    { "id": "github_og",   "size": [1200, 630],  "use": "Vista previa al compartir enlance" }
  ],
  "assets": {
    "attach": ["logo_aurora.jpg", "emj_apps_logo.png", "aurora_reference.png"],
    "logo_primary": "logo_aurora.jpg",
    "logo_secondary": "emj_apps_logo.png",
    "background_reference": "aurora_reference.png"
  },
  "palette": {
    "background": "#05070D",
    "surface": "#0B1020",
    "text_primary": "#E8EDF5",
    "text_muted": "#94A3B8",
    "accent_cyan": "#22D3EE",
    "accent_violet": "#A78BFA",
    "accent_mint": "#4ADE80",
    "gradient": ["#22D3EE", "#A78BFA"]
  },
  "typography": {
    "headline": "Space Grotesk Bold (o sans-serif geométrica equivalente)",
    "body": "Inter Regular/Medium",
    "data": "JetBrains Mono (para versión y enlaces)",
    "rules": ["sin Comic ni fuentes decorativas", "máximo2 pesos por familia", "tracking ligeramente negativo en el titular"]
  },
  "copy": {
    "kicker": "NUEVA VERSIÓN",
    "headline": "Aurora Ring v0.3.1-beta",
    "verse": "Colors painting the morning",
    "bullets": [
      "Bienvenida con video y música",
      "% de batería a tu manera",
      "81 iconos nuevos"
    ],
    "badges": ["Android 12+", "Sin Internet por defecto", "Sin rastreo"],
    "cta": "⬇ Descarga ahora",
    "url_text": "github.com/erickemj-ctrl/aurora-notification"
  },
  "composition": {
    "background": "aurora boreal animada/estática tomada de background_reference, oscurecida30-40% con degradado hacia #05070D en los bordes",
    "logo_primary": "esquina superior izquierda, alto5-7% del ancho",
    "logo_secondary": "esquina inferior derecha, alineado con el footer_line",
    "headline": "tercio izquierdo o centro-izquierda, tamaño grande (8-10% del alto)",
    "bullets": "lista compacta con iconos ✓ o • debajo del titular",
    "badges": "píldoras (pill) con borde sutil bajo los bullets",
    "cta": "botón redondeado con el gradiente cyan→violeta, esquina inferior izquierda o bajo el titular",
    "ring_motif": "opcional: un anillo de estado (arco abierto con4 puntos) brillando alrededor o detrás del logo, con glow cyan"
  },
  "style": ["premium", "cinematográfico", "oscuro", "elegante", "minimal", "tecnológico", "aurora boreal"],
  "avoid": [
    "texto deformado o letras inventadas (escribe EXACTAMENTE el copy del JSON)",
    "logos distintos a los adjuntos",
    "marcas de agua de stock",
    "colores fuera de la paleta",
    "interfaz de app falsa o capturas inventadas"
  ]
}
```

**Instrucciones de uso:**
1. Adjunta los3 archivos + pega el prompt con el JSON.
2. Pide los4 tamaños (o empieza por `x_feed`1600×900).
3. Si ChatGPT genera imágenes: revisa el texto pixel a pixel (los modelos a veces deforman letras) — si sale mal, pide «corrige solo el texto, no toques el resto».
4. Resultado ideal: un solo arte adaptable (el1600×900 central) + recortes para cada red.
