# Informe F19 — Preparación de la primera beta (`v0.2.0-beta`)

**Proyecto:** Aurora Notification · **Fase:** F19 · **Fecha:** 2026-12-15
**Backup previo:** `backups\_SNAPSHOT_PRE_F19_20261215_1439` (70 archivos + SHA-256).
**Nota:** nada se ha subido a GitHub todavía (petición expresa del usuario) — todo es local a la espera de su revisión y del enlace de Telegram.

## 1. Entregables

### Carpeta `beta/`
| Pieza | Descripción |
|---|---|
| `aurora-notification-0.2.0-beta.apk` | Release **firmada** con la nueva clave de la beta (9,1 MB). No se versiona en git (se distribuirá por Releases); el archivo vive en `beta/` y `app/build/outputs/`. |
| `README.md` | Instalación rápida, cómo compilar, nota MIUI y aviso del keystore. |
| `GUIA_TESTER.md` | Permisos explicados, ruta de 2 minutos, qué probar y reportar, privacidad. |
| `CHANGELOG.md` | Novedades de la beta y conocidos. |

- **Keystore de la beta** creado (`keystore/aurora-beta.jks` + `keystore.properties`), añadido a `.gitignore` y con **respaldo** en `backups/keystore_respaldo/`. ⚠ Es irrecuperable si se pierde: sin él no se pueden firmar actualizaciones de esta beta.
- **Versión:** `versionCode 2`, `versionName "0.2.0-beta"`, nombre poético **`Lights dancing in the sky`** (el primero). *First light over the horizon* queda reservado para la próxima versión (así consta en "Acerca de" y en el changelog).

### Web para GitHub Pages (`docs/`, lista para publicar)
- **Hero con la imagen de aurora** (`img/aurora-hero.jpg`, optimizada a 83 KB) como fondo.
- **Ring animado en vivo en canvas** (`docs/ring.js`) **en lugar del logo**: reproduce las 4 animaciones reales de la app — **Folding, Suave, Círculo, Rebote** — con botones para elegir estilo; se despliega en bucle cambiando de estilo, con brillo respirando en reposo. Dibuja el ring fiel: arco de batería semántico, pista, glifo Wi‑Fi y los 4 puntos de señal.
- Secciones: funciones (8 tarjetas), "Así se ve" (**capturas provisionales — a sustituir por las nuevas del usuario**), privacidad, pasos de la beta y nota MIUI. Responsive, sin frameworks.
- **Placeholders pendientes del usuario:** `USER/aurora-notification` (usuario de GitHub) y los dos botones de Telegram (`#`), a sustituir por el enlace real cuando lo pase. `.nojekyll` incluido.
- `docs/img/`: imágenes reducidas para web (~9 KB–107 KB c/u).

## 2. Verificación
| # | Prueba | Estado |
|---|---|---|
| 1 | `:app:assembleRelease` con la clave de la beta | **PASS** (`BUILD SUCCESSFUL`) |
| 2 | `apksigner verify --print-certs` → DN `CN=Aurora Notification, OU=Beta…` | **PASS** |
| 3 | Página renderizada en el navegador (hero aurora + ring canvas) | **PASS** (captura de verificación) |
| 4 | Botones de animación del ring (p. ej. "Rebote" se activa y anima) | **PASS** |
| 5 | Consola del navegador sin errores | **PASS** |

## 3. Incidencias
- **I-020 (corregida):** el DSL de Gradle/Kotlin rechazó `java.util.Properties` y el tipo `SigningConfig` sin import; resuelto con lectura manual de `keystore.properties` e inferencia de tipos. Dos intentos de build necesarios.
- Decisión del usuario registrada: **capturas de la web provisionales** (se cambiarán por las definitivas suyas) y **nombre poético de la beta = el primero** (*Lights dancing in the sky*), reservando *First light over the horizon* para la siguiente.

## 4. Pendiente (para publicar)
1. Enlace de **Telegram** (botones de la web + README de la beta).
2. **Usuario/repo de GitHub** para sustituir `USER/aurora-notification` en la web.
3. **Capturas definitivas** de la sección "Así se ve".
4. Subir el repo y activar **GitHub Pages** (carpeta `docs/`) — solo con el visto bueno del usuario.

**Veredicto propuesto: COMPLETADA (preparación local).** La publicación queda en pausa a petición del usuario.

---

## Adenda F19b — Ring web 100% fiel + más suave, sin screenshots (feedback del usuario)

- **`docs/ring.js` reescrito con la geometría literal de `RingView`**: arco con inicio −210,8° y barrido 241,6° (hueco inferior), grosor 6,7% del diámetro, **puntos de señal sobre el radio central del arco en 60°+20°·i** (antes quedaban dentro del aro), glifo Wi‑Fi con su caja de diseño de 64 unidades (arcos desde −135°, barrido 90°) y las **fórmulas exactas por estilo** (incluida la semilla de "Folding" y el cierre del hueco en "Círculo"). El progreso `appear` usa el mismo interpolador Decelerate de Android, pero con duración ampliada (2,6 s + 2,3 s de descanso + desvanecido entre estilos) para un movimiento más suave.
- **Sección de screenshots eliminada** de la web (y sus imágenes de `docs/img/`), a petición del usuario; se añadirán las definitivas cuando las tenga.
- Verificado en el navegador: estados intermedios de Folding (barrido + glifo apareciendo), botón "Círculo" activo, página completa sin la sección de capturas y consola sin errores.

## Adenda F19c — Transición más lenta y fluida, hero en inglés, bloque de la beta corregido

- **Animación más lenta y fluida** (feedback del usuario): entrada de 3,6 s con suavizado temporal extra (smoothstep + Decelerate), descanso de 2,5 s y desvanecido entre estilos de 850 ms con smoothstep; las fórmulas por estilo siguen siendo las literales de `RingView`.
- **Hero (la principal) en inglés**: *Your status, in one ring.* · *Download the APK* · *Join the Telegram group* · *No internet · No tracking*. El resto de la página sigue en español.
- **Bloque inferior de la beta corregido** (estaba mal, señalado por el usuario): una sola línea — `v0.2.0-beta · Lights dancing in the sky — el primer verso de la serie.` — sin mencionar el nombre reservado.
- Verificado en el navegador: hero en inglés con la animación a mitad de despliegue, bloque de la beta limpio y consola sin errores.

## Adenda F19d — Selector de temas en el ring web

- Nueva fila de **10 temas** bajo los botones de animación, con los colores **literales de `RingTheme.kt`** (glifo, puntos/pista y sus alfas): Aurora, Neón, Fiel Apple, Violeta, Sol, Fuego, Océano, Lima, Rosa y Hielo. El arco de batería se mantiene semántico (verde) en todos, como en la app.
- Al elegir tema, el ring se repinta y la animación actual se repite; el resplandor del canvas adopta el color de acento del tema.
- Verificado en el navegador con el tema **Rosa** (puntos/pista rosas, glifo rosado) y sin errores de consola.

## Adenda F19e — Enlace de Telegram y screenshots de la configuración

- **Telegram activo** en la web (hero y bloque de la beta: `https://t.me/+aqNAxPRv4L0wZWIx`, `target=_blank`) y en `beta/README.md` + `beta/GUIA_TESTER.md`. Ya no quedan placeholders de Telegram.
- Nueva sección **"Dentro de la configuración"** con 3 capturas **del interior de la app** (pantalla principal/permisos, apariencia+escenas y comportamiento), optimizadas para web — nada de pantalla de inicio, como pidió el usuario.
- Verificado en el navegador: ambos `href` correctos, sección visible y consola sin errores.
- **Pendiente para publicar:** usuario de GitHub (placeholder `USER/…` en la web) y su visto bueno; nada se ha subido todavía.

## Adenda F19f — Sección "El ring, vivo" (centro cambiante)

- Nuevo segundo canvas (`docs/live-ring.js`) con el arco completo y **el centro recorriendo los estados como en la app**: Wi‑Fi → nota de música (glifo copiado de `drawNote`) → notificación tipo WhatsApp (burbuja con auricular, flotación suave) → etiqueta de red "4G" → engranaje de Ajustes (girando despacio), con caption del estado y botones para saltar a cada uno.
- La transición replica el **morph de la app** (anterior se encoge/desvanece mientras el nuevo crece/aparece; 650 ms aquí para apreciarla) y cada estado descansa 1,9 s antes del siguiente.
- Verificado en el navegador: ciclo automático hasta WhatsApp, salto a Ajustes por botón, consola sin errores.

## Adenda F19g — Icono de WhatsApp real en "El ring, vivo"

- El estado WhatsApp dibuja ahora la imagen oficial aportada por el usuario (`docs/img/whatsapp.png`, 512×512, 22 KB — localizada en su escritorio y copiado tal cual) en lugar del dibujo vectorial aproximado, manteniendo la flotación suave; el vectorial queda como respaldo mientras carga.
- Verificado en el navegador (botón WhatsApp): burbuja y auricular correctos dentro del anillo, consola sin errores.

## Adenda F19h — Dos idiomas completos (ES / EN)

- La web ya no mezcla idiomas: selector **ES | EN** (esquina superior) con diccionario completo (`docs/i18n.js`) — **una versión todo en español y otra todo en inglés**, incluyendo hero, botones de animación/temas, tarjetas, captions del Ring Vivo (evento `aurora-lang-change`), sección de configuración, privacidad, beta y pie. Persiste la elección (`localStorage`) y acepta `?lang=en|es`; el título de la pestaña también se localiza.
- Verificado en el navegador: EN aplica *"Your status, in one ring." / "Privacy with no fine print" / "Wi‑Fi connected"* y ES restaura las cadenas en español; consola sin errores.

## Adenda F19i — El idioma por defecto es inglés

- Por petición del usuario, la web entra **en inglés por defecto** (`initialLang` → `en` sin preferencia guardada ni `?lang=`). La preferencia del visitante (ES/EN) sigue mandando una vez elegida, con clave nueva `aurora-lang-v2` (la anterior, de las pruebas, ya no cuenta). `<html lang>` y el título inicial nacen en inglés.
- Verificado en el navegador: tras recargar entra en inglés (`en | Your status, in one ring. | saved=en`), incluso con el antiguo `aurora-lang=es` presente en el almacenamiento.
