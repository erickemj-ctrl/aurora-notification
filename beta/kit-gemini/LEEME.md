# 🎬 Kit para el vídeo publicitario — Aurora Ring v0.4.0

> *Golden hour over the hills*

Este kit es para **grabar el anillo real** y pasárselo a Gemini (o a cualquier editor)
con todo lo necesario para montar el vídeo **sin que el anillo se parezca a otro**.

---

## Por qué grabas tú y no lo genera Gemini desde cero

Gemini **no ejecuta HTML**: si solo le pasas el código, el vídeo saldrá de su
imaginación y el anillo no se parecerá al de la app. En cambio, si le pasas
**clips reales del simulador** (que es1:1 con `RingView.kt`), él solo pone
fondo, música, textos y montaje. **El anillo es tuyo; el envoltorio, suyo.**

---

## Paso1 · Grabar los clips (5 minutos)

Abre `beta\simulador-ring.html` en Edge/Chrome. Cada toma es una **URL**: pégala
en la barra de direcciones y se configura sola (el anillo queda **animando** y
en **modo presentación**, sin paneles).

| # | URL (pégala entera) | Duración | Qué se ve | Texto en pantalla sugerido |
|---|---|---|---|---|
|1|`…simulador-ring.html#st,present` |5 s | Anillo base: arco verde al86 %,4 puntos, Wi‑Fi | *Tu teléfono, con estilo* |
|2|`…#st,chg,dots2,present` |6 s | **Carga azul** + rayo viajero + glow + «64 %» abajo | *Carga con color: azul rgb(56,189,248)* |
|3|`…#st,pcttop,chg,present` |6 s | **% arriba** que rueda por el arco hasta abajo (F81) | *El % se mueve contigo* |
|4|`…#st,eta,chg,present` |6 s | **ETA bajo el %**: «≈39 min» baja y se queda10 s | *¿Cuánto falta? Ya lo ves* |
|5|`…#st,glclock,present` |3 s | **Vistazo**: reloj con manecillas + hora | *Info sin abrir la app* |
|6|`…#st,glwx,present` |3 s | **Vistazo**: nube + «23°» | *El clima, de un vistazo* |
|7|`…#st,qa,present` |5 s | **Acciones rápidas**: los puntos bajan y se abren como ⏱ y 🧭 | *Temporizador y brújula a un toque* |
|8|`…#st,notif,present` |3 s | **Notificación** en el centro + badge | *Cada aviso, en su sitio* |
|9|`…#demo,present` |63 s | **Demo completo**:11 estilos,10 temas, vistazos, música, badge, ambient | *11 estilos ·10 temas · infinitas combinaciones* |
|10|`…simulador-ring.html` (sin hash) → pulsa **🎬 Escena final** |6 s | **CTA + caja de logos** (arrastra tus PNGs antes de grabar) | *Descarga gratis · únete a la comunidad* |

> Las URLs de arriba empiezan por la ruta de tu PC; cópialas así:
> `file:///C:/Users/erick/Desktop/Aurora%20Notificaciones/beta/simulador-ring.html#st,present`
> (el `%20` es el espacio de «Aurora Notificaciones»).

### Tips de grabación
- **Windows + G** (Xbox Game Bar) → capturar vídeo, o **OBS** en1920×1080.
- Ventana recomendada: **1400×1150** (el anillo se ve entero con las burbujas).
- **Sin audio** (luego le pones música libre a Gemini).
- Espera **1 s antes de empezar** a mover el ratón (que no entre el cursor).
- En la toma10, arrastra antes los logos a las cajas: `Logos\EMJ_Apps_ideas_de_logo\`
  (`01_…` o `06_… luminoso` para el final) y el de Aurora si lo tienes.

---

## Paso2 · Adjuntar a Gemini

1. Los **MP4** grabados (numéralos01…10 para que los ordene).
2. **`aurora_ring_spec.json`** → colores y geometría exactos.
3. **`prompt_gemini.txt`** → pégame como primer mensaje.
4. Los **logos**: `Logos\EMJ_Apps_ideas_de_logo\*.png`.
5. (Opcional) el propio `simulador-ring.html` como especificación visual.

---

## Paso3 · El prompt

Pega el contenido de **`prompt_gemini.txt`** y adjunta todo lo del Paso2.
Al final del prompt tienes la lista de comprobación para pedir la segunda
versión si algo no cuadra.

---

## Enlaces oficiales (para el CTA)

| | |
|---|---|
| Descarga APK | `https://github.com/erickemj-ctrl/aurora-notification/releases/latest` |
| Telegram | `https://t.me/+aqNAxPRv4L0wZWIx` |
| Código | `https://github.com/erickemj-ctrl/aurora-notification` |
