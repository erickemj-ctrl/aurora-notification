# Investigación F21 — Dynamic Island de Apple (todo lo que hay que saber)

**Proyecto:** Aurora Notification · **Fase:** F21 (investigación previa a la siguiente fase)
**Fecha:** 2026-12-15 · **Fuentes:** Apple HIG (Human Interface Guidelines — Live Activities), WWDC23 «Design dynamic Live Activities», guías de AppleInsider/MacRumors/9to5Mac y mediciones publicadas. Las cifras en puntos (pt) son oficiales salvo donde se indica «medido/estimado».

---

## 1. Qué es

Dynamic Island convierte el recorte de hardware superior del iPhone (cámara frontal + sensores TrueDepth de Face ID) en una **superficie de UI fluida**: un área negra (OLED apagado alrededor de los sensores) que el sistema expande, encoge, divide y deforma para mostrar alertas, indicadores y actividades en curso llamadas **Live Activities**. Presentada en **septiembre de 2022 con iPhone 14 Pro/Pro Max**, llegó a toda la gama con iPhone 15 (2023), iPhone 16 (2024) e iPhone 17 (2025).

Idea clave de diseño (Apple): el hueco deja de ser un «agujero» para camuflar y pasa a ser un **espacio vivo y unificado** que actúa como hogar de alertas e indicadores en todo el sistema (Dynamic Island, pantalla de bloqueo, StandBy, CarPlay, Watch, Mac).

## 2. Hardware: qué hay dentro de la píldora

- Cámara frontal de 12 MP (el círculo visible a la derecha dentro de la píldora).
- Sistema TrueDepth: cámara IR, proyector de puntos, iluminador infrarrojo, sensor de luz ambiental/proximidad.
- El resto de la píldora es **OLED negro controlado por software** — por eso puede «crecer» más allá del hardware.
- **Radio de esquina: 44 pt**, coincidente con la forma redondeada que envuelve la cámara TrueDepth (HIG).

## 3. Dimensiones (oficiales, HIG)

### 3.1 Tamaño de la isla por estado y modelo

| Presentación | Modelos 6,1″/6,3″ (393×852 pt) | Modelos 6,7″/6,9″ (430×932 pt) |
|---|---|---|
| Compacta / Minimal (ancho total) | 230 pt | 250 pt |
| Expandida (ancho) | 371 pt | 408 pt |
| Expandida (alto) | 84–160 pt | 84–160 pt |
| Lock Screen (alto) | 84–160 pt | 84–160 pt |

Modelos 6,1/6,3: iPhone 14 Pro, 15, 15 Pro, 16, 16 Pro, 17, 17 Pro. Modelos 6,7/6,9: 14 Pro Max, 15 Plus, 15 Pro Max, 16 Plus, 16 Pro Max, 17 Pro Max, iPhone Air.

### 3.2 Anatomía interna por estado

| Estado | Leading (izq.) | Trailing (der.) | Minimal | Expandida |
|---|---|---|---|---|
| **Compact** | 52,33 × 36,67 pt (6,1″) · 62,33 × 36,67 pt (6,7″) | igual que leading | — | — |
| **Minimal** (varias actividades) | 36,67–45 × 36,67 pt conectada a la cámara | burbuja separada circular/ovalada (≈37 pt Ø, hasta 45 pt ancho) | sí | — |
| **Expanded** | 371 × 84–160 pt (según contenido, crece en alto) | — | — | sí |

Notas prácticas de la guía WWDC23/HIG:
- Los elementos leading/trailing deben leerse como **una sola pieza** (mismo color/tipografía), «pegados» a la cámara (sin padding vacío entre contenido y sensor).
- Iconos/imágenes ≈ **24 pt** (caja 24–28 pt); texto ≈ 14–15 pt, interlineado 22 pt; peso medio o superior para legibilidad.
- En Dynamic Island **el fondo es negro opaco y no personalizable**; se usa color en texto/iconos y el «key line» (borde) se tiñe a juego. El color personalizado solo aplica en Lock Screen.
- La píldora de hardware en reposo mide en la práctica ≈ **22–26 mm de ancho × ~6 mm de alto** (mediciones de prensa); al expandirse llega a ~7 cm × ~3 cm.

### 3.3 Safe area (para no tapar la isla)

| Orientación | Insets |
|---|---|
| Vertical | top **59 pt**, bottom 34 pt, laterales 0 |
| Horizontal | left/right **59 pt**, bottom 21 pt, top 0 |

La barra de estado mide 54 pt de alto en estos modelos (vs 47 pt con notch).

## 4. Los tres estados (y la alerta transitoria)

1. **Compacta** — una sola Live Activity activa: dos zonas (leading/trailing) flanqueando la cámara. Es el estado más común (p. ej. portada del álbum a un lado y ecualizador al otro).
2. **Minimal** — dos actividades a la vez: una conectada a la píldora y la otra en una **burbuja separada** (círculo/ovalo). Ej.: llamada + timer, voz grabando + grabación de pantalla.
3. **Expandida** — versión grande (371/408 × 84–160 pt): se abre al mantener pulsado o automáticamente en alertas importantes. Muestra controles y detalle (mapa en Uber, controles de música, marcador en deportes).
4. **Alerta transitoria** — aparece expandida unos instantes y vuelve a compacta (p. ej. Face ID al desbloquear, Apple Pay, batería baja, AirDrop): el sistema decide, la app no.

## 5. Interacciones / gestos

| Gesto | Resultado |
|---|---|
| Tocar (compact/minimal) | Abre la app en la pantalla relacionada |
| Mantener pulsado | Expande a la vista expandida con controles |
| Deslizar desde el centro hacia un lado | Expande (iOS 26 y anteriores) |
| Deslizar desde un lado hacia el centro | Colapsa |
| Deslizar a través de la isla | Cambia entre actividades cuando hay varias |
| Deslizar hacia arriba la expandida | La colapsa a compacta |
| Reachability (16.1+) | La isla baja con el resto de la UI para alcanzarla con una mano |

Reglas de diseño: las apps **no deben dibujar UI que señale a la isla**; la isla flota sobre las apps y no se interactúa con ella desde dentro de la app.

## 6. Funciones y usos del sistema (alertas e indicadores)

**Actividades en curso (compact/minimal/expandida):**
- Llamadas y FaceTime (en curso y entrantes, con botones responder/rechazar)
- Música/podcasts (portada, ecualizador animado, controles)
- Temporizadores y cronómetros (varios a la vez desde iOS 17)
- Navegación giro a giro (Mapas)
- Grabación de pantalla, notas de voz/memimitos, grabación de audio
- Linterna, modo concentración (Focus), modo avión, interrupción de silencio
- Punto de acceso personal en uso, AirPlay

**Alertas transitorias:**
- Face ID (configuración, éxito/fracaso, con cara animada) y desbloqueo con Apple Watch
- Apple Pay (remolino → ✓ al pagar), CarKey en Wallet
- AirPods/accesorios conectados (con batería), AirDrop (progreso + ✓)
- Carga de batería y batería baja, concentrador/modo silencio, NFC, atajos
- Indicadores de privacidad: **punto naranja = micrófono**, **verde = cámara** (dentro de la propia isla)

**Terceros vía Live Activities (ActivityKit):** Uber/Lyft (conductor/mapa), DoorDash/Uber Eats (pedido), deportes en directo, vuelos, entrenamientos, colas, paquetería, banca… Duración recomendada **< 8 horas**, con inicio/fin definidos; actualizaciones solo cuando cambia el contenido; alertas (encienden la pantalla) solo para lo esencial.

## 7. Live Activities: el sistema completo

- **Presentaciones:** Dynamic Island (compact/minimal/expandida), Lock Screen (banner inferior; en iPhones sin isla aparece como banner temporal), StandBy (minimal, al tocar escala ×2), Mac (menú, abre iPhone Mirroring), Apple Watch (Smart Stack, fusiona leading+trailing), CarPlay (fusiona compact; elementos interactivos desactivados al conducir).
- **Interactividad:** botones/toggles limitados a lo esencial (pausar, responder, contactar conductor) — idealmente **un solo** elemento interactivo principal.
- **Animación:** transiciones con muelles (spring) entre estados; contenido animable con duración máxima de **2 s**; al expandir se preservan posiciones relativas (los elementos «viajan» a su nuevo sitio en vez de desaparecer/reaparecer).
- **Final:** al terminar, desaparece al instante de la isla (en Lock Screen puede quedarse hasta 4 h; dismiss típico 15–30 min para resúmenes).
- **Buenas prácticas HIG:** sin anuncios/ads, sin datos sensibles visibles (resumen inocuo + detalle en la app), logo sin contenedor (nunca el icono completo de la app), texto grande/pesado, márgenes concéntricos y radio coherente (restar el margen al radio exterior: `ContainerRelativeShape`), contenido «pegado» a la cámara sin huecos vacíos.

## 8. Evolución rápida

| Cuándo | Hito |
|---|---|
| Sep 2022 | iPhone 14 Pro/Pro Max: debut. iOS 16.1: Live Activities (ActivityKit) + Reachability para la isla |
| Sep 2023 | Todos los iPhone 15 con Dynamic Island; iOS 17: varios timers, StandBy |
| Sep 2024 | iPhone 16 (todos) + pantallas Pro mayores (6,3″/6,9″) |
| Sep 2025 | iPhone 17 (todos) + iPhone Air; HIG actualizada (Live Activities en Mac/CarPlay/Watch con más detalle) |

## 9. Qué significa para Aurora (mapa de ideas F21+)

Nuestro ring ya replica intuitivamente varios patrones de la isla; la investigación sugiere estos pasos naturales:

| Patrón Dynamic Island | Aurora hoy | Oportunidad F21 |
|---|---|---|
| Compact leading/trailing | Batería (arco) + señal (puntos) + centro | Mantener; el centro ya cambia (Wi‑Fi/nota/app) |
| Minimal (2 actividades) | Centro único | **Burbuja secundaria** para 2.ª actividad (p. ej. música + timer/notificación) |
| Expandida al mantener | Panel de acciones rápidas (▶ + linterna) | Ampliar a tarjeta (44–160 pt equivalentes) con más controles |
| Alerta transitoria que se expande y vuelve | Entrada animada al mostrar | **Pulso de alerta** (carga completa, llamada, app bancaria) que se expande y colapsa solo |
| Morph con muelles entre estados | Crossfade del centro (280 ms) | Muelles con overshoot sutil entre cambios de centro (ya tenemos Rebote) |
| Indicadores de privacidad | — | Punto naranja/verde en el ring cuando mic/cámara están en uso (vía servicio de accesibilidad… a estudiar viabilidad en Android) |
| Live Activities (≤8 h, eventos con fin) | Estados continuos | «Escenas» como actividades: temporizador visible, cuenta atrás, ETA… (ver F21) |

**Restricciones Android a asumir:** no hay recorte de hardware que rodear en la mayoría de Android (la píldora es overlay), el «hueco» de cámara varía por modelo, y las ventanas overlay tienen límites de toque propios — por eso Aurora usa zona segura y gestos opcionales en vez de copiar la isla 1:1.

## Fuentes
- Apple HIG — Live Activities (developer.apple.com/design/human-interface-guidelines/live-activities) — tablas de tamaños y guía de diseño citadas.
- WWDC23 #10194 «Design dynamic Live Activities».
- iPhone 15 screen sizes / safe areas (useyourloaf.com); mediciones de prensa (TechRadar).
- AppleInsider/MacRumors/9to5Mac: lista de alertas y gestos; iOS 16.1 Reachability.
