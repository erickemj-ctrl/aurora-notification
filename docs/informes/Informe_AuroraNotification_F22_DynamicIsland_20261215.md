# Informe F22 — Modo Dynamic Island seleccionable

**Proyecto:** Aurora Notification · **Fase:** F22 (sobre la investigación F21) · **Fecha:** 2026-12-15
**Backup previo:** `backups\_SNAPSHOT_PRE_F22_20261215_2132` (72 archivos + SHA-256).

## 1. Qué se ha implementado

Nueva opción **Modo de visualización** en Apariencia (Ring ⇄ Dynamic Island), persistida (`ring_display_mode`, por defecto Ring) y aplicada **en vivo** sin reiniciar el servicio:

- **Compacta** (como la isla real): píldora negra centrada arriba con el arco de batería a la izquierda (± % si está activado), **lente de cámara en el centro**, y a la derecha: nota si suena música, glifo Wi‑Fi o etiqueta de red (4G/5G).
- **Minimal**: si llega una notificación, aparece una **burbuja circular separada** a la derecha con el icono de la app (patrón de dos actividades).
- **Expandida** (mantener pulsado): tarjeta que se abre con muelle («Overshoot») con mini-anillo de batería, texto de batería/red y botones **▶ Reproducir/⏸ Pausar** y **Linterna** (reusan las acciones del servicio). Mantener de nuevo la colapsa; tocar fuera de los botones abre la configuración, igual que en el ring.
- **Alerta transitoria**: al conectar el cargador, la píldora se expande con el rayo y «Cargando · N%» y vuelve sola a los ~2,3 s.
- **Morphs**: la píldora crece/encoge con interpolador Overshoot (muelle estilo iOS); la ventana se centra arriba respetando la zona segura (insets de sistema/cámara).
- **Toques transparentes**: fuera de la píldora/burbuja los toques **atraviesan** a la app de debajo (la ventana de trabajo es mayor que la píldora, por lo que sin esto bloquearía la zona superior central).
- El modo isla respeta todo lo ya existente: ocultado manual (tile/widget), horario No molestar, apps ocultas con **retiro de ventana** (fix bancario), gestos desactivados = isla decorativa sin tocar, háptica y publicación de estado compartida (`RingStatus`).

## 2. Cambios técnicos
- `IslandView.kt` (nuevo): medida (máx. 400 dp × 196 dp), dibujo (píldora, cámara, compact/expandida/alerta/burbuja), animadores de expansión/alerta/visibilidad y toque propio (pulsación larga 480 ms, botones por zonas, paso directo fuera de la píldora).
- `RingSettings.kt`: `displayMode`/`setDisplayMode` (`MODE_RING`/`MODE_ISLAND`).
- `RingOverlayService.kt`: `islandView`/`islandParams`, `activeView()/activeParams()/setActiveVisible()`, `attachIsland()`, `applyIslandPosition()`, `switchDisplayMode()` en vivo desde `applyRingSize()`, dispatch de `publish()`/visibilidad/`applyTouchMode` al modo activo y limpieza en `onDestroy`. El camino del ring queda intacto.
- `MainActivity.kt`: selector de modo en Apariencia (dos botones con estado resaltado).

## 3. Verificación
| Prueba | Estado |
|---|---|
| `:app:assembleDebug` compila | ✅ `BUILD SUCCESSFUL` |
| Revisión estática (medida de ventana, paso de toques fuera de la píldora, ciclo de vida attach/detach, cambio de modo en vivo, callbacks) | ✅ realizada (detectó y corrigió el bloqueo de toques en zona transparente: ahora atraviesan fuera de píldora/burbuja) |
| **En dispositivo — Pixel 7 Pro** (instalación sobre la misma clave conservando datos y preferencias) | ✅ **Completada** (ver detalle abajo) |
| Alerta de carga de la isla | ✅ simulada con `dumpsys battery set usb 0/1` (con AC no saltaba: el USB físico la enmascara) |
| Animación de carga del ring (F22b) | ✅ arco ámbar + rayo central tras morph, en su Pixel cargando por USB |

### Detalle de la batería en el Pixel
- Selector de modo en Apariencia → al tocar **Dynamic Island** la ventana del ring se sustituye en vivo por la isla (sin reiniciar servicio ni perder estado).
- **Compacta**: mini-arco ámbar (cargando), lente central, Wi‑Fi a la derecha y **burbuja minimal** con el icono de una notificación real de Ajustes.
- **Expandida**: mantener pulsado en la píldora abre la tarjeta (Batería 42% · Wi‑Fi, botones Reproducir/Linterna); el botón Linterna responde sin crash; mantener de nuevo colapsa. *Bug cazado por la prueba*: la primera versión no expandía (el callback de long-press no estaba conectado en el servicio); corregido en `IslandView` (la isla se expande a sí misma) y reverificado.
- **Alerta**: al simular la conexión USB, la píldora se expandió con ⚡ «Cargando · 43%» y volvió sola.
- **Vuelta a Ring**: el selector restaura el anillo al instante; con el cargador puesto se ven el arco ámbar y el rayo central (tras el morph desde el icono de notificación).
- Incidencia menor de pruebas (no de la app): los gestos estaban desactivados en el Pixel (`NOT_TOUCHABLE`), lo que impedía expandir; se reactivaron desde la propia UI y el cambio en vivo (`applyTouchMode`) funcionó sobre la isla.

## 4. Estado final
- **Verificado en dispositivo (Pixel)**: isla compacta/expandida/minimal/alerta, botones, cambio de modo en vivo y animación de carga del ring.
- La beta pública publicada (v0.2.0) **no se ha tocado**: el APK de `beta/` sigue siendo el de F20. Próximo paso sugerido: preparar la siguiente release (`v0.3.0`?) con isla + carga, actualizando el asset o creando release nueva, cuando el usuario lo autorice.

## Adenda F22b — El ring reacciona al cargador (feedback del usuario)

- **Cambio de color**: mientras `status.charging`, el arco de batería (y el % si se muestra) pasa del color semántico por nivel a **ámbar de carga** (`#FFB84D`), en el ring y en los mini-arcos de la isla.
- **Centro = rayo**: nuevo contenido `Bolt` en `RingView` con prioridad **Notificación > Rayo > Música > Wi‑Fi/Red** (la notificación sigue mandando); el rayo ámbar pulsa suavemente (escala 0,92–1,0).
- **Animación de carga**: bucle de invalidación a 50 ms **solo mientras carga** (sin coste en reposo) que alimenta: glow ámbar pulsante alrededor del arco + un **segmento brillante que recorre el arco** (26°, vuelta continua).
- Verificado: `:app:assembleDebug` ✅. **Pendiente visual en dispositivo** (misma conexión que la isla): conectar el cargador (o `adb shell dumpsys battery set ac 1`) y comprobar arco ámbar, rayo central y el segmento viajero.

## Adenda F23 — Menú propio de la isla, reubicación, tamaño y ocultar en horizontal

- **Selector rediseñado**: en Apariencia, **Ring y Dynamic Island lado a lado**, cada tarjeta con su nombre arriba y una **vista previa real** (RingView e IslandView en miniatura); la seleccionada se marca con borde de acento.
- **Sección propia "Dynamic Island"**: 
  - **Posición**: «Arriba (en la barra)» (y=2 dp, pegada arriba; frame verificado (0,5)) o «Debajo de la barra» (sobre los insets de sistema/cámara, como hasta ahora).
  - **Tamaño**: Pequeño (0,85) / Normal (1,0) / Grande (1,18) — escala toda la isla (verificado por frame: alto 514→607 px al pasar a Grande).
- **Ocultar en horizontal** (nuevo toggle en Comportamiento, aplicable a ring e isla): `DisplayListener` sobre la rotación de pantalla; en horizontal la vista se oculta (con retiro de ventana) y al volver a vertical reaparece. Verificado en el Pixel forzando rotación (`cmd window user-rotation lock 1` con la app en primer plano): sin isla en horizontal y de vuelta en vertical.
- **Bug cazado en la prueba y corregido**: la ventana de la isla medía 196 dp de alto siempre, bloqueando toques/scroll en su zona transparente (Android no deja pasar los toques fuera de la píldora si el gesto *empieza* dentro de la ventana). Ahora la ventana mide **64 dp en compacta** y solo crece (196 dp) al expandirse, con `requestLayout()` al cambiar de estado.
- **Pixel restaurado** a Ring con valores por defecto tras las pruebas (tema y resto de ajustes intactos).

## Adenda F24 — Carga en azul y puntos que se encienden de colores (feedback del usuario)

- **Arco y rayo azules** mientras carga (`#38BDF8`): el arco del ring, el % numérico, el rayo central, el glow pulsante y los mini-arcos de la isla (compacta, expandida y rayo de la alerta). Sustituye al ámbar de F22b.
- **Segmento viajero de vuelta completa**: el destello blanco ahora recorre los **360°** (antes solo el barrido del arco), atraviesa el hueco inferior y ahí **enciende los puntos uno por uno, cada uno de un color** (azul → turquesa → verde → amarillo según la posición), con una estela de 85° que se apaga tras el paso. Solo mientras carga; el bucle de 50 ms sigue activo únicamente en ese estado.
- **Verificado en el Pixel** (cargando por USB): arco y rayo azules en dos fotogramas separados; ráfaga de 4 capturas a ~0,5 s caza el **punto amarillo iluminado** al paso del segmento (frames `31_carga_rafaga_*` en `evidencias/F22_20261215/`).

## Adenda F25 — Isla especial para Android: detrás de la cámara, sin Wi‑Fi, carga con rayo dentro del círculo

- **Alineación con el módulo de cámara**: en posición «En la barra», la ventana se ancla al **centro del recorte real** (`DisplayCutout.boundingRects`, el mayor) calculado con el ancho medido de la vista — la píldora queda detrás del punch-hole/camera module del teléfono (verificado por frame: `(124,0)` TOP START en un Pixel cuyo recorte está centrado en x=540). Sin recorte detectado, recae al centrado actual. Se reajusta tras el primer layout con `view.post`.
- **Sin icono Wi‑Fi** en la isla (la barra del sistema ya lo muestra): la zona trailing queda vacía en Wi‑Fi sin música; en datos móviles sigue la etiqueta 4G/5G. En la expandida, «Wi‑Fi» pasa a «Conectado».
- **Carga con animación (como el ring)**: el mini-arco de la isla ahora tiene **glow azul pulsante + segmento viajero** blanco recorriendo el círculo, y el **rayo azul dentro del círculo** (mini-arco en compacta y círculo grande en expandida). El bucle de invalidación de la isla también corre mientras carga.
- **Verificado en el Pixel**: compacta arriba alineada con la cámara (rayo dentro del mini-círculo, segmento en marcha, sin Wi‑Fi), expandida con rayo dentro del círculo grande («Batería · 68% · Conectado», botones ▶/Linterna) y colapso por pulsación larga. Capturas `40`–`42` en `evidencias/F22_20261215/`.
- El Pixel queda en modo isla, posición barra, tamaño normal (preferencias de las pruebas restauradas a valores por defecto salvo el modo).

## Adenda F28 — Se retira el Dynamic Island por completo (decisión del usuario)

A petición expresa («elimina todo lo que tenga que ver con el Dynamic Island, solo deja lo que hemos hecho con el Ring»), **se ha eliminado la funcionalidad de isla del producto**, conservando intacto el ring:

- **Borrados**: `IslandView.kt`, `res/drawable/island_positions.xml` (el SVG de ChatGPT convertido) y la carpeta `Island/` (ZIP + SVG originales; recuperables de git y del backup `_SNAPSHOT_PRE_F28_*`).
- **Servicio**: fuera `attachIsland/applyIslandPosition/switchDisplayMode`, los campos de isla y el dispatch por modo (`activeView`/`setActiveVisible`); `ensureWindowAttached/detachWindow/publish/applyTouchMode` vuelven a operar solo sobre `ringView`; `attachRing` recupera su guarda original.
- **Ajustes**: fuera `displayMode`, posición/tamaño de isla y posición de cámara de `RingSettings`; **se conserva** «Ocultar en horizontal» (F23, del ring) con su `DisplayListener`.
- **UI**: fuera el selector de modo con tarjetas y la sección «Dynamic Island» de `MainActivity`, y la sección de isla de `ReubicarActivity` (vuelta al layout sin scroll).
- **Bug cazado durante la limpieza**: al ocultar en horizontal, `onEnsureVisible` volvía a mostrar el ring al recrearse la actividad; corregido respetando también la condición de horizontal.
- **Verificación**: `grep` sin referencias a island en código ni recursos; `:app:assembleDebug` ✅; en el Pixel — ring visible con arco azul + rayo + puntos de colores cargando, **oculto en horizontal y de vuelta en vertical** tras el fix. La investigación F21 y las adendas F22–F27 quedan como histórico (el código de la isla sigue en el historial git si se quiere recuperar).

## Adenda F29 — Glow de carga más sutil + destello suave al completar la vuelta

Feedback del usuario: el glow al cargar se veía exagerado, especialmente al completar una vuelta el segmento viajero.

- **Halo reducido**: alfa pulsante de máx. ~0,85 → **0,16 ± 0,10** y grosor de `stroke+3dp` → `stroke+2dp`, con periodo más lento (sin/620 ms).
- **Destello al completar la vuelta**: cuando el segmento viajero envuelve (cada 3,24 s), un barrido blanco fino sobre el arco con alfa decreciente 0,20 → 0 en 450 ms (sustituye al pico de glow anterior). El segmento viajero también es más fino y tenue (20°, alfa 0,55).
- Los puntos de colores al paso del segmento se mantienen (estela de 85°).

## Adenda F31 — 4G centrado, intervalos de 15/30 min y adaptación al fondo

Feedback del usuario tras F30:

- **Etiqueta de red centrada**: la causa era que los destellos (reloj/cuenta atrás) dejaban el `textAlign` del pincel compartido en LEFT, desplazando «4G» y el % a un lado. Corregido restaurando CENTER en los vistazos y forzando CENTER en `drawLabel` y en el % de batería. Verificado: «4G» centrado sin Wi‑Fi (captura `03_etiqueta_red_zoom`).
- **Intervalos de 15 y 30 min**: «Cada cuánto» pasa a 4 botones (15 min / 30 min / 1 hora / 2 horas), además de los de 1–2 h existentes.
- **Adaptación al fondo** (nuevo toggle «Adaptar al fondo», activado por defecto): el servicio de accesibilidad mide la **luminancia media tras el ring** con su captura (`takeScreenshot`, solo al cambiar de app y máx. cada 4 s; la captura se procesa en memoria y se destruye — no se guarda nada) y el ring oscurece sus colores (mezcla 55% hacia tinta oscura) cuando el fondo es claro (umbral 0,62). Verificado en el Pixel forzando modo claro del sistema: sobre fondo blanco el arco pasa a azul oscuro legible; sobre fondos oscuros vuelve a su aspecto normal. Requiere el permiso de accesibilidad ya existente (nuevo atributo `canTakeScreenshot` en su config).
- Pixel restaurado tras las pruebas (Wi‑Fi reactivado, modo noche automático, batería real).

## Adenda F32 — Crash en bucle corregido (bitmap HARDWARE de la captura de accesibilidad)

- **Síntoma** (reportado por el usuario, con diálogo del sistema «Aurora Notification continúa fallando» en pantalla): el proceso crasheaba en bucle.
- **Causa**: `sampleRingAreaLuminance` llamaba a `getPixel()` sobre el bitmap devuelto por `Bitmap.wrapHardwareBuffer(...)`, que es `Config#HARDWARE` y no soporta acceso a píxeles → `IllegalStateException` en el hilo principal del servicio de accesibilidad, al instante de cada reinicio (el servicio se reenlazaba y volvía a muestrear).
- **Arreglo** (`ForegroundAppService`): se copia la captura a un bitmap software `ARGB_8888` antes de muestrear (reciclando ambos) y todo el callback queda envuelto en try/catch — una captura fallida nunca tumba el servicio. El muestreo sigue siendo solo de luminancia en memoria, sin guardar imágenes.
- **Verificado en el Pixel**: sin entradas en el buffer de crash tras reinstalar, varios cambios de app + modo claro/oscuro sin nuevos fallos, diálogo desaparecido y adaptación al fondo operativa.

## Adenda F33 — Nueva identidad: Aurora Ring (sin publicar todavía)

- **Nombre**: la app pasa a llamarse **Aurora Ring** en todas las superficies (nombre en el lanzador/Ajustes, título de la notificación del servicio, etiqueta del listener y del tile de ajustes rápidos).
- **Versión en preparación (NO publicada)**: `versionCode 3`, `versionName 0.3.0-beta` con el nombre largamente reservado de la segunda release: ***First light over the horizon*** (la serie poética queda: v0.1.0/v0.2.0-beta = *Lights dancing in the sky*, v0.3.0-beta = *First light over the horizon*). La beta pública sigue siendo la v0.2.0 ya subida; esta build no se ha subido a ningún sitio.
- **Banner de ajustes sin recorte**: las cabeceras de Ajustes y Reubicar usan `FIT_CENTER` sobre el fondo **totalmente negro** de la pantalla (antes `CENTER_CROP` recortaba la panorámica), con la altura adaptada (190/130 dp). Verificado en el Pixel: bandas de aurora completas sobre negro, título «Aurora Ring» y subtítulo de versión nuevos.
- **Imágenes integradas (F33b)**: el usuario guardó los archivos en `Iconos/banner_aurora.png` (panorámica 2172×724) e `icono_aurora_ring.png` (1269×1240). El banner se redimensionó a 1600 px y sustituye a `res/drawable-nodpi/banner_aurora.png` (se muestra sin recorte sobre negro en Ajustes y Reubicar). El icono nuevo es el **foreground adaptativo** (`ic_launcher_fg_ring`, arte al 66% centrado para que el rótulo «RING» quepa en la zona segura de la máscara circular — verificado en el cajón del Pixel: «Aurora Ri…» con la A arcoíris y RING legible).

## Adenda F34 — Cabecera compacta y línea degradada animada

Feedback del usuario: sobraba espacio entre el banner y el título, y la línea bajo el subtítulo de versión podía animarse cambiando de colores sutilmente (con coste mínimo).

- **Banner más pegado**: la caja bajó de 190 a **132 dp** y el padding superior del título de 18 a **2 dp** (el hueco restante es el primer plano negro de la propia panorámica, que se funde con el fondo). El banner sigue `FIT_CENTER` sin recorte.
- **Línea animada** (`GradientLineView`, nueva): el degradado violeta→cian→verde muta muy despacio (tonos HSV que se desplazan ±30° en un ciclo ida/vuelta de 3,4 s). Coste despreciable: solo se repinta esa vista de 200×3 dp a los refrescos del animador y el animador **vive solo mientras la vista está adjunta** (`onAttachedToWindow`/`onDetachedFromWindow`).
- Verificado en el Pixel: cabecera compacta con el título más arriba y la línea cambiando de tonalidades entre fotogramas (capturas `04`/`05` en `evidencias/F33_20261216/`).
- **F35 (feedback)**: ciclo acelerado (3,4 s → **1,8 s**) y paleta tomada del banner nuevo (magenta 303° → azul 208° → verde 155°, con desplazamiento del degradado a lo largo de la línea, efecto aurora). Verificado en el Pixel con dos fotogramas a 1 s mostrando el desplazamiento de tonos (`evidencias/F35_20261216/`).

## Adenda F36 — Rediseño completo del menú de configuración

A petición del usuario (las 5 mejoras propuestas, en una sola fase). Todo en `MainActivity.kt`; sin cambios de permisos ni de claves de preferencias (los ajustes guardados se conservan; solo cambia cómo se presentan):

- **Vista previa en vivo**: tarjeta bajo la cabecera con un `RingView` real (ampliado ×1,9) que sigue en directo tema, tamaño, escala de icono, % de batería y estilo/velocidad de animación. Botones de simulación **Normal / ⚡ Cargando / 🔋 Baja** (el de carga reproduce el arco azul con rayo y segmento viajero) y botón **▶ Reproducir animación** que repite la animación de aparición elegida también en el ring real.
- **Interruptores modernos**: nueva `toggleRow` con `Switch` y pill del acento del tema (drawables propios, porque el tinte del framework quedaba lavado por el alfa del track); toda la fila es tocable. Sustituye a los botones «Activar/Desactivar» en los 12 ajustes booleanos propios (% batería, adaptar al fondo, háptica, mostrar ring, horizontal, gestos, ocultado en apps, autoarranque, No molestar, hora/alarma, clima y momentos). Los permisos del sistema conservan su fila con botón («Abrir ajustes»/«Conceder»). Al activar el clima sigue pidiéndose la ubicación.
- **Reordenación por intención** (con icono por sección): **🎨 Personalizar** (Apariencia + Animación + Escenas fusionadas en una tarjeta con divisores) · **⚙️ Comportamiento** · **👀 De un vistazo** · **🔐 Permisos** (recibe la detección de apps por accesibilidad y la cámara, antes en Comportamiento) · **📍 Posición y control** (Reubicar + Iniciar/Detener fusionados) · **ℹ️ Información**.
- **Look renovado**: tarjetas con degradado vertical sutil y borde del acento del tema; sliders teñidos del acento (antes rosa por defecto); selectores de tema/animación/velocidad como **chips** con el seleccionado en acento; **cabecera pegajosa mini** («✦ Aurora Ring · v…») que aparece arriba al bajar (la grande se va con el scroll).
- **Buscador de ajustes**: campo arriba del todo que filtra filas/secciones por texto (insensible a acentos/mayúsculas; el índice se construye de los textos visibles de cada tarjeta). Sin resultados muestra un aviso.
- **Verificado en el Pixel** (`evidencias/F36_20261216/`): preview con tema Hielo→Aurora (puntos/etiqueta/chip cambian al instante), simulación de carga (arco azul + rayo), toggle de % reflejado también en el ring real («96» esquina superior), switches ON del acento, mini-cabecera al hacer scroll, orden nuevo con Permisos tras De un vistazo, y buscador «clima» dejando solo su fila. Sin entradas nuevas en el buffer de crash. Tras las pruebas se restauró el tema Hielo y el % oculto en el dispositivo; la accesibilidad se reactivó **después** del force-stop (si se activa antes, el force-stop la limpia de la lista del sistema).

## Adenda F37 — Fix de scroll + píldoras de tema y switches pulidos

Feedback del usuario tras F36: «no puedo dar scroll, me devuelve al principio» y petición de mejorar estéticamente botones de temas y switches.

- **Causa del salto de scroll**: la mini-cabecera pegajosa de F36 era un hijo más del `LinearLayout` exterior: al aparecer cambiaba la altura del viewport del `ScrollView` en mitad del gesto y el scroll se reiniciaba al principio (los flings rápidos de adb no lo reproducían; el arrastre lento sí).
- **Fix**: la mini-barra pasa a ser **overlay** en un `FrameLayout` (el `ScrollView` siempre ocupa toda la pantalla, nunca cambia de tamaño), con aparición por fundido de alfa. Además, `RingView` ya no consume toques cuando no tiene callbacks (`onTouchEvent` devuelve por defecto), para que ni siquiera la preview pueda agarrar un gesto de scroll. Verificado con tres arrastres lentos (900 ms) cruzando el umbral: la posición se mantiene y se llega hasta Comportamiento sin saltos.
- **Píldoras de tema nuevas**: cada tema es una píldora con las dos bolitas de **sus** colores (acento+puntos solapadas) junto a su nombre; la seleccionada lleva borde grueso de su color, fondo teñido de su color y nombre en negrita blanco. Tocar aplica al instante (preview incluida).
- **Switches pulidos**: píldora más fina (48×28 dp) con **degradado vertical** (acento→acento oscurecido al estar ON; gris azulado en OFF) y thumb de 22 dp con degradado y borde sutil, con tamaño fijo de layout (50×30 dp) para que nada baile al repintar.
- **Todo sigue al tema en directo**: mini-cabecera, sliders y títulos de sección/divisores se registran y se re-tiñen en `refreshStates()` al cambiar de tema (antes conservaban el acento de arranque). Verificado en el Pixel con Violeta y Sol (`evidencias/F37_20261216/`).
- **Dispositivo**: tras las pruebas se restauró el tema **Personalizado** que el usuario tenía activo (preferencia `ring_theme_id=custom` reescrita con la app parada y verificada por lectura; primer intento machacado por el proceso resucitado — incidente I-016 —, segundo con verificación de persistencia correcto), y la accesibilidad quedó reactivada sin force-stop posterior. Sin crashes nuevos en el buffer.

## Adenda F38 — Frase de identidad: «Inspired by iPhone · Designed for Android»

El usuario propuso usar una frase de identidad en la app («Aurora RING Inspired by apple, designed for Android»). Se pulió la redacción (corrección ortográfica y «iPhone» en lugar de «Apple» por precisión — la inspiración es el indicador del iPhone — sin implicar afiliación) y el usuario eligió la versión en inglés para cabecera y Acerca de:

- **Recurso nuevo** `app_tagline` = `Inspired by iPhone · Designed for Android` en `strings.xml`.
- **Cabecera de Ajustes**: línea pequeña (11sp, gris atenuado, leve tracking) bajo `v0.3.0-beta · First light over the horizon` y sobre la línea degradada animada.
- **Acerca de**: misma línea bajo la versión; de paso se actualizaron dos literales viejos con el nombre anterior («Aurora Notification») al nombre actual mediante `app_name`.
- **Verificado en el Pixel** (`evidencias/F38_20261216/`): frase visible en ambas pantallas con el tema de acento aplicado a la versión y la frase en gris sutil. Sin crashes nuevos. (El tema activo en el dispositivo es «Aurora» — elección del usuario entre fases probando las píldoras de F37; la combinación Personalizado sigue guardada en preferencias.)

## Adenda F39 — QA, limpieza de marca, inglés en la app, widgets y batería

Fase múltiple elegida por el usuario (todo excepto preparar la release, que queda para cuando él autorice):

- **Limpieza de marca residual**: fuera los últimos «Aurora Notification» visibles (título de onboarding y del widget, descripción de accesibilidad, cabecera del reporte de problemas —ahora con `app_name`— y dos comentarios). El `applicationId` no se toca.
- **Inglés completo en la app (ES/EN)**: nuevo `values-en/strings.xml` con la traducción de todos los recursos, y migración de los literales a mano de Ajustes/Acerca de/Onboarding/servicio a ~100 recursos nuevos (`values` + `values-en` en paridad). El buscador de ajustes indexa los textos ya localizados, así que buscar «weather» en inglés funciona igual que «clima» en español. Los nombres de tema (Aurora, Neón, Violeta…) quedan como nombres propios sin traducir. Verificado en el Pixel con locale por-app (`cmd locale set-app-locales … en-US`): ajustes, switches, onboarding p.1 y p.2 (con estados Enabled/Granted) enteros en inglés; restaurado `es-US` al terminar y reverificado en español.
- **Widgets renovados**: fondo degradado con borde fino, píldoras de botón con degradado+bordes y halo ovalado tras el ring/icono; botones en negrita y «🔦 Linterna/Torch». Verificado en el Pixel el widget **Interruptor** en el inicio (con su texto en inglés «Hide ring»). Los widgets Ring y Acciones comparten los mismos drawables nuevos pero **no están colocados** en la pantalla de inicio: su aspecto final queda sin verificar visualmente.
- **Auditoría de batería**: el gasto real estaba en el muestreo de fondo de F31 — copiaba la pantalla entera (~10 MB) a software en cada cambio de app (≥4 s) para leer la zona del ring. Ahora: (1) **recorta primero** la zona del ring (~200×200 px, con fallback a pantalla completa si el recorte falla) y copia a software solo eso; (2) throttle 4 s → **8 s**; (3) guardas nuevas: sin servicio de overlay activo u oculto por el usuario ni se muestrea. El resto de bucles auditados queda como estaba por coste despreciable y solo bajo demanda: tick de vistazos cada 60 s, cuenta atrás a 250 ms solo mientras corre, repintado de carga a 50 ms solo cargando, y la línea animada de cabecera solo con la pantalla adjunta. Sin crashes nuevos; el muestreo se ejercitó con varios cambios de app sin tumbar el servicio (la captura sobre fondo claro no quedó concluyente esta ronda porque Ajustes del sistema estaba en modo oscuro).
- **QA en dispositivos**: Pixel 7 Pro completo (ES + EN, scroll, switches, preview, widgets en inicio, cambios de app). **Xiaomi/MIUI: NO probado** — no estaba conectado (`adb devices` solo Pixel); queda pendiente para cuando el usuario lo conecte (overlay/autoarranque/accesibilidad MIUI son justo lo que hay que mirar ahí). Accesibilidad reactivada tras el último force-stop y locale del dispositivo restaurado.

## Adenda F40 — Animaciones: switches, 4 estilos nuevos, súper lenta + selector de idioma en la app

Feedback del usuario: añadir switches en Animaciones, más animaciones, una velocidad súper lenta, y que no encontraba cómo cambiar el idioma EN↔ES desde la app (F39 lo permitía solo vía locale del sistema/por-app con adb).

- **Interruptores en Animaciones** (arriba de la sección, en Personalizar): **Animaciones** (maestro: desactivado, el `setRingVisible` del `RingView` se vuelve instantáneo) y **Animación de carga** (desactivado: sin pulso/glow/segmento viajero ni repintado a 50 ms — arco azul fijo, menos gasto; el rayo central se mantiene). Persisten en `RingSettings` (`ring_anim_enabled`, `ring_charge_anim_enabled`, por defecto activados).
- **Cuatro estilos nuevos** (8 en total, rejilla 4×2): **Giro** (el ring rota −150° hasta encajar mientras se despliega), **Desliza** (entra desde arriba), **Onda** (respiración suave de escala + puntos en cascada) y **Pop** (despliegue rápido con overshoot). Implementados con los parámetros existentes del dibujo (`rotation`/`transY` nuevos en el transform del canvas).
- **Velocidad súper lenta**: `SPEED_SUPER_SLOW` = **2600 ms** (frente a 550/950/1500); las velocidades pasan a rejilla 2×2.
- **Selector de idioma visible**: en **Información**, chips **Sistema / Español / English** (endónimos, buscables en ambos idiomas). Persiste `ring_app_lang`; se aplica al instante con `AppLocale.refresh()` (LocaleManager por-app vía reflexión en API 33+, sin referencia directa a la clase para no romper en API 31/32) y con contexto envuelto en `attachBaseContext` de las 5 actividades (refuerzo y camino en API <33). «Sistema» limpia el locale por-app (`LocaleList` vacío) y vuelve al idioma del teléfono.
- **Verificado en el Pixel** (`evidencias/F40_20261216/`): switches ON/OFF (el maestro apagado se ve en la captura), rejilla de 8 estilos + 4 velocidades, captura en curso del **Giro** a velocidad súper lenta (arco rotado y aún a medio desplegar a media animación), selector ES→EN al instante, EN→ES, y vuelta a **Sistema** (preferencia `ring_app_lang=system` verificada por lectura). Sin crashes nuevos. Tras las pruebas se restauraron estilo Folding, velocidad Normal, ambos interruptores activados y la accesibilidad quedó puesta.

## Adenda F41/F42 — QA en Xiaomi (MIUI 14, Android 12) y dos arreglos

El usuario conectó el Redmi Note 9 Pro (`bab28ac9`, MIUI 14.0.3, API 31) y se repitió la QA de F39/F40 **en el Xiaomi** con la build firmada beta (`assembleRelease`, versión 0.3.0-beta código 3 — el APK debug no vale ahí porque el Xiaomi tenía instalada la beta pública con otra clave; la actualización conservó los datos):

- **Funciona en MIUI**: ajustes completos en español, ring real visible (cargando, 97%), animaciones F40 (rejilla 4×2 + súper lenta + switches), y la app de Ajustes de MIUI oculta el ring correctamente vía accesibilidad. El panel QS llevó el tile añadido temporalmente con `cmd statusbar add-tile`: «Aurora Ring» activo en la primera página, primer toque oculta el ring y segundo lo muestra (tras la prueba el tile se retiró del panel, dejándolo como estaba; el usuario puede añadirlo editando el panel).
- **Idioma en API 31**: el selector ES→EN→ES→Sistema funciona con el respaldo por `attachBaseContext` (sin LocaleManager, que es API 33+): la captura en inglés es completa en Android 12. Nota MIUI: los botones se renderizan en MAYÚSCULAS por el tema del sistema (también pasaba con «ENGLISH»/«ESPAÑOL» en los chips).
- **F42 fix — estado «Ring: detenido» pegado**: tras el autoarranque al abrir Ajustes, el texto de estado se leía antes de que el servicio ejecutara su `onCreate` y quedaba desfasado aunque el ring estuviera visible. Ahora `onResume` refresca de nuevo a los 700 ms; verificado en el Xiaomi («Ring: activo»).
- **F42 fix — muestreo adaptativo robusto**: en la primera pasada el ring **no** se oscurecía sobre fondos claros en el Xiaomi. Diagnóstico con telemetría temporal (`AuroraSample`, se queda: máximo un par de líneas cada ≥8 s solo con el adaptativo activo): el servicio de accesibilidad ni siquiera estaba enlazado en ese momento (MIUI había vaciado `enabled_accessibility_services` tras reinstalar+forzar parada; re-dado de alta por adb quedó enlazado y el muestreo disparó al instante: recorte 187×222, luminancia 0,84 en la Calculadora). Además: si copiar el recorte a software falla, ahora se reintenta con la pantalla completa (camino F32) antes de rendirse, y el reciclado de bitmaps ya no deja fugas cuando recorte==copia. Verificado: sobre la Calculadora blanca el ring se ve ahora oscurecido (arco azul marino, rayo y puntos grises).
- **Ojo MIUI**: el alta de accesibilidad por `settings put` deja **solo** nuestro servicio en la lista de habilitados; si el usuario usaba TalkBack u otro servicio en el Xiaomi, debe reactivarlo en Ajustes > Accesibilidad (no se restauró automáticamente porque añadir servicios a ciegas podría activar TalkBack sin querer).
- Capturas en `evidencias/F41_Xiaomi_20261216/` (01–17). Sin crashes en el buffer. Queda sin verificar en MIUI: widgets en el launcher de MIUI (no colocados) y el tile en uso normal a largo plazo (presencia en el panel depende de que el usuario lo añada).

## Adenda F43 — Preparación de la release 0.3.0-beta y página rehecha (SIN publicar)

A petición del usuario: preparar la segunda release y rehacer la web, **dejándole verla antes de subir nada**. Nada se ha subido a GitHub en esta fase.

- **APK firmado listo**: `beta/aurora-ring-0.3.0-beta.apk` (8,38 MB) desde `assembleRelease` con la clave beta; verificado con `apksigner` (esquema v2 ✔), `aapt` confirma `versionCode 3 / versionName 0.3.0-beta` y etiqueta «Aurora Ring». El `.apk` está en `.gitignore` (como la 0.2.0): vive en la carpeta `beta/` local. Actualiza sobre la 0.2.0 conservando datos (misma firma).
- **`beta/` al día**: `CHANGELOG.md` con la sección 0.3.0 (identidad, ajustes nuevos, De un vistazo, animaciones, adaptativo, inglés en la app, QA Pixel+Xiaomi) y la 0.2.0/0.1.0 debajo; `GUIA_TESTER.md` reescrita (qué probar: clima opcional, fondo claro, súper lenta, idioma, batería, MIUI); `README.md` con el APK nuevo en la tabla.
- **Página rehecha** (`docs/`): marca Aurora Ring en todo (título, meta/OG/Twitter, favicon y logo nuevos desde `Iconos/icono_aurora_ring.png`, hero con la panorámica nueva y el logo, frase *Inspired by iPhone · Designed for Android* como tagline, verso *v0.3.0-beta · First light over the horizon*), **canvas del hero con las 8 animaciones** (Giro/Desliza/Onda/Pop implementadas en `ring.js` con las mismas fórmulas que la app), tarjetas nuevas (Destellos útiles, Se adapta al fondo), sección de capturas con imágenes reales de F39/F40/F41 (settings Pixel, animaciones, Xiaomi), privacidad honesta («Sin Internet por defecto… solo si activas el clima»), OG regenerado (1200×630 con logo+frase), y botón de descarga apuntando a `releases/tag/v0.3.0-beta` (404 hasta publicar, esperado en la vista previa).
- **Vista previa**: página abierta en el navegador en local (sin errores de consola ni desbordamiento horizontal; ES/EN conmutando bien). Queda en `docs/index.html` para que el usuario la revise y pida ajustes **antes** de cualquier publicación.

## Adenda F44 — Sección «Novedades de la 0.3.0» en la web + estado de carga en vivo

A petición del usuario tras ver la vista previa: añadir una sección con todo lo actualizado de esta versión (qué incluye, qué se corrigió), las animaciones nuevas, los temas y la animación de carga.

- **Sección nueva en `docs/index.html`** (entre Características y el ring en vivo, fondo oscuro): «Novedades de la 0.3.0» en 4 columnas — **Nuevo en esta versión** (identidad, ajustes rehechos con vista previa/buscador/switches, De un vistazo, adaptación al fondo, inglés completo con selector, widgets/tile), **Animaciones nuevas** (Giro, Desliza, Onda, Pop descritos uno a uno + súper lenta e interruptores), **Temas renovados** (los 10 temas como píldoras de color reutilizando las claves `theme_*` del hero + aleatorio/Escenas) con sub-bloque **Animación de carga** (arco azul con pulso y destello por vuelta, segmento viajero que enciende los puntos, interruptor de ahorro), y **Corregido** (salto de scroll, crash de accesibilidad, estado «Ring: activo», etiqueta 4G centrada, muestreo más eficiente). Textos en `i18n.js` (ES/EN, ~25 claves nuevas `news_*`/`nw*`/`na*`/`nt*`/`nc*`/`nf*` + `st_charging`) y estilos `.news-grid/.news-col/.news-themes` en `styles.css`.
- **Ring en vivo con estado «⚡ Cargando»**: nuevo sexto estado en `live-ring.js` fiel a la app — arco azul eléctrico con glow pulsante, segmento viajero blanco de 20° recorriendo el círculo y estela que enciende los 4 puntos con sus colores (mezcla por intensidad con caída de 85°, como en `RingView`), más el rayo central con su pulso. Botón nuevo en la sección y caption localizada; entra también en el ciclo automático.
- **Verificado en el navegador** (local, sin publicar): sección completa en inglés y español (conmutación ES/EN correcta), estado de carga activo con el botón resaltado y el rayo visible, sin errores de consola. Sigue sin subirse nada: la publicación espera la aprobación del usuario tras ver la página.

## Adenda F45 — Publicación de la 0.3.0-beta (release + web) y textos de anuncio preparados

Con la aprobación del usuario («Publicala»), se publicó la segunda release. Nada de esto toca el `main` local (que sigue divergente por diseño): la web se subió desde un worktree temporal sobre `origin/main`, copiando solo `docs/` (raíz e `img/`), `beta/*.md` y el `README.md` raíz (reescrito: estaba desfasado desde la F2).

- **Release publicada**: https://github.com/erickemj-ctrl/aurora-notification/releases/tag/v0.3.0-beta — título «Aurora Ring v0.3.0-beta — First light over the horizon», asset `aurora-ring-0.3.0-beta.apk` (firmado, verificado v2 en F43), notas desde el CHANGELOG de la versión. Publicada como release completa (no borrador ni prerelease, como la 0.2.0) para que siga siendo la «Latest». Verificada en vivo (HTTP 200).
- **Web publicada**: push `f9a2fa3..afba5a7` a `main` del remoto solo con los cambios de F43/F44 (index/i18n/styles/ring/live-ring, imágenes nuevas y borrado de las capturas viejas, beta/*.md y README). GitHub Pages sirvió la versión nueva a la segunda comprobación (`Aurora Ring` + «First light over the horizon» en el HTML en vivo). El `main` local **no** se empujó.
- **Textos de anuncio preparados** (sin publicar): `beta/anuncio-0.3.0.md` con el hilo de X/Twitter (6 tuits), la publicación de Threads y el mensaje de Telegram, listos para copiar/pegar con los enlaces definitivos. Se avisa en el propio archivo de no usar el `poster-aurora.gif` antiguo (lleva el nombre anterior).

## Adenda F46 — Banner de publicaciones 1600×900

Petición del usuario tras publicar: una imagen tipo banner para acompañar las publicaciones de X, Threads y Telegram.

- **`beta/banner-0.3.0.jpg`** (1600×900, 16:9, ~178 KB): panorámica nueva a sangre completa con velos oscuros para legibilidad, logo Aurora Ring a la derecha, pastilla «v0.3.0-beta · First light over the horizon», título, frase *Inspired by iPhone · Designed for Android*, línea degradada y titulares «Vistazos · 8 animaciones · Carga azul · 10 temas», más la URL de la web abajo a la izquierda. Composición por código (GDI+) en dos pasadas: la primera reveló un solape del texto de destacados con el logo y una costura del velo horizontal; corregido reduciendo la fuente y extendiendo el degradado a todo el ancho, y retirando la sombra cuadrada del logo. Verificado visualmente.
- El archivo de anuncios (`beta/anuncio-0.3.0.md`) ahora sugiere este banner como imagen principal de las publicaciones. Sin publicar nada nuevo en redes (textos e imagen quedan preparados para que el usuario los lance cuando quiera).
- **F47 (feedback)**: el usuario pidió quitar los bordes negros del icono y dejar solo lo redondeado. Diagnóstico: el PNG original (`Iconos/icono_aurora_ring.png`) trae el cuadrado negro opaco (esquinas A=255, RGB≈0) — no hay alfa que aprovechar. Solución: recortar el logo con **máscara redondeada** al dibujarlo (radio 92 px en el banner con sombra que sigue la curva; radio 56 px en el OG), en vez de intentar limpiar el arte fuente. Verificado visualmente en `beta/banner-0.3.0.jpg` y `docs/img/og.jpg`; el `og.jpg` se actualizó también en Pages (push `afba5a7..f690fe6`). El icono del launcher no cambia (es foreground adaptativo con fondo propio de sistema).

## Adenda F48 — Segundo banner con el ring y sus características

Petición: otra imagen donde se vea el ring y alguna de sus características.

- **`beta/banner-0.3.0-ring.jpg`** (1600×900, ~179 KB): el ring dibujado por código (GDI+) con **la misma geometría que la app** — arco de inicio −210,8° con barrido 241,6°, grosor 6,7%, 4 puntos a 60°+20°·i, glifo Wi‑Fi de caja 64 y % en color semántico. Se compone de dos demos: **estado normal** grande (arco verde al 68%, Wi‑Fi, 3 puntos encendidos + 1 apagado, halo verde de fondo) y **mini estado de carga** etiquetada «⚡ Carga en vivo» (arco azul + glow, segmento viajero, rayo con pulso, primer punto azul). Columna derecha con pastilla de versión, título «El anillo, vivo», línea degradada y 6 características con marcadores de colores de los temas (arco semántico, puntos de señal, centro contextual, carga azul, vistazos/temporizador/adaptación, 10 temas · 8 animaciones · ES/EN), más la URL.
- **Iteraciones**: la primera pasada cortaba el título y varias viñetas en el borde derecho (fuentes fijas demasiado grandes para la columna) — resuelto con `Fit-Font()`, que reduce el cuerpo de la fuente hasta que el texto mide dentro del ancho disponible; y la píldora «⚡ Carga en vivo» se solapaba con el borde inferior del mini-ring (bajada a y=766). Las dos salidas con error de sintaxis/polígono en el rayo se corrigieron con coordenadas en dos arrays separados (PowerShell anidaba los arrays tupla y `FillPolygon` recibía `Object[]`).
- El archivo de anuncio ahora sugiere ambos banners. Nada de redes publicado por el asistente (el usuario lanza los textos + imágenes cuando quiera).

## Adenda F49 — Estreno del verso de la 0.3.1: «Colors painting the morning»

El usuario publicó por su cuenta los anuncios de la 0.3.0 (X/Threads/Telegram) y, tras elegir nombre, confirmó que el nuevo verso estrena en la 4.ª versión: **`0.3.1-beta` (versionCode 4)**. Decisión de alcance de la fase: aplicar solo el nombre ahora; el corte de la release esperará al feedback de testers.

- **`version_codename`** pasa de *First light over the horizon* a **Colors painting the morning** (valores ES/EN).
- **Serie de versiones** en *Acerca de* (ES y EN): v0.3.0 queda como publicada y se añade `v0.3.1-beta — Colors painting the morning (próxima versión)`.
- **Versión**: `build.gradle.kts` → `versionCode 4`, `versionName 0.3.1-beta`. Verificado con `aapt`: paquete `com.auroranotification.ring` (intacto), etiqueta «Aurora Ring».
- **Sin otros hardcodes**: grep de `0.3.0|0.2.0|0.3.1` en `app/src` solo pega en la serie de versiones; el resto de pantallas usan `versionName()`/recursos.
- **Compila** debug + release sin errores. **NO publicado** (ni release ni web): el codename nuevo se verá en la cabecera de ajustes y en *Acerca de* al instalar esta build.
- **⚠ Sin verificar en dispositivo**: no había ningún teléfono conectado (`adb devices` vacío tras reiniciar el daemon) — queda pendiente instalar en el Pixel y, sobre todo, la verificación de los **3 widgets en el launcher de MIUI** en el Xiaomi (el objetivo de esta fase) hasta que el usuario conecte un equipo.

### Ejecución posterior (el Xiaomi apareció y se completó la fase)

- **0.3.1-beta instalada en el Xiaomi** (release firmada, `install -r` conservó datos) — el verso nuevo se ve en la cabecera: **«v0.3.1-beta · Colors painting the morning»**.
- **Incidente I-018 (almacén)**: la primera instalación falló con `no room on allowed volumes` — `/data` estaba **al 100% (104 GB de 105 GB, solo 493 MB libres)**. Se limpiaron las capturas temporales nuestras de `/sdcard` y se ejecutó `pm trim-caches 6G` (cachés del sistema, se regeneran solas): liberó ~3,3 GB (3,8 GB libres) y la instalación entró. **No se tocó contenido del usuario.** Recomendación al usuario: necesita liberar espacio en el teléfono (está al borde).
- **Widgets en MIUI verificados** (objetivo de la fase, hasta ahora pendiente): añadidos los 3 widgets al inicio del Xiaomi desde el selector nativo (la sección «Aurora Ring» queda **al final de la lista** en MIUI 14):
  - **Ring** (4×1): miniatura fiel + píldoras «🎲 Tema» y «Escena ▸» con el look nuevo. ✅
  - **Interruptor** (3×1): píldora «Ocultar ring» con halo. ✅
  - **Acciones** (3×1): «▶/⏸» y «🔦» con el look nuevo. ✅
  - **Funcional**: tap en «🎲 Tema» aplicó un tema aleatorio (el mini-ring cambió a pista magenta en la captura) y tap en el interruptor cambió el texto a **«Mostrar ring»** (ring oculto); ambos estados restaurados después (tema **Aurora** elegido por el usuario de nuevo, ring visible). Un widget duplicado añadido por taps fallidos de automatización se eliminó con el menú contextual (quedaron exactamente 3).
  - **Automatización**: las tarjetas del picker no exponen texto en `uiautomator` (bounds cero); se localizaron por coordenadas de las capturas, y el picker **reabre desde arriba** en cada iteración (dos taps cayeron en «Tiempo» antes de acertar).
- **Incidente I-019 (MIUI)**: durante la sesión, MIUI volvió a **desvincular la accesibilidad** (`enabled_accessibility_services` → `null`) tras reinstalaciones/force-stops; se re-dió de alta y se verificó enlazada en `dumpsys accessibility` («Aurora — detección de apps»). Es la misma naturaleza que el aviso de la sección Permisos.
- **Sin crashes** en el buffer durante toda la fase. **Pendiente**: verificar la 0.3.1 en el Pixel (no conectado en F49) y los widgets en el launcher del Pixel.

### Verificación en el Pixel (el usuario lo conectó al cierre de F49)

- **0.3.1-beta instalada** (debug firmada, `install -r` conservó datos): `versionCode 4 / versionName 0.3.1-beta` confirmado con `dumpsys`.
- **Verso visible en la cabecera de Ajustes**: «v0.3.1-beta · Colors painting the morning» con la preview en vivo y los chips de tema (captura `evidencias/F49_Pixel_20261216/01_verso_031_pixel.png`).
- **Incidente I-019 también en Pixel**: tras la instalación, `enabled_accessibility_services` quedó en `null` (lo mismo que en MIUI); se re-dió de alta y se verificó enlazada («Aurora — detección de apps» en `dumpsys accessibility`).
- **Nota de automatización**: mientras se verificaba, el usuario estaba usando el teléfono en directo (abrió el selector de widgets «Agregar widgets» del Pixel para añadir los suyos), así que las capturas de *Acerca de* y del inicio quedaron interceptadas por su uso. La línea nueva de la serie (`about_series_body` con `v0.3.1-beta — Colors painting the morning (próxima versión)`) usa el mismo recurso que ya se renderizó en F38; queda pendiente solo la captura visual cuando el usuario deje el teléfono. **Los widgets en el Pixel los está añadiendo el propio usuario** (el picker del Pixel los lista sin problema).

## Adenda F50 — Pulso de notificación, previews de widgets, Material You y creador de temas

Lote elegido por el usuario (el CI de releases queda aparcado para más adelante). Todo en local, sin publicar.

- **Pulso al recibir notificación** (`RingView.pulseNotification()` + `showNotificationIcon`): destello del color del tema (alfa 0,55→0 con caída cuadrática, 700 ms) en el arco, repintando a 50 ms solo durante el destello. **Verificado en el Pixel** con `cmd notification post`: captura con el icono de la app en el centro del ring y el halo blanco del pulso sobre el azul de carga.
- **Previews de widgets**: 3 PNG generados con GDI+ con el look F39 (`widget_preview_ring/toggle/actions.png` en `drawable-nodpi`) + `android:previewImage` en los 3 receivers. **En APK verificado** (`aapt dump xmltree` muestra los tres atributos y los drawables). **⚠ No reflejado por el picker del Pixel (Android 17)**: las tarjetas muestran el placeholder blanco con el icono de la app pese a reinstalar y reiniciar el launcher — el PNG está bien en disco (verificado visualmente), así que es comportamiento del picker nuevo (probablemente ignora `previewImage` en tarjetas o cachea el provider info); queda **pendiente de verificar en MIUI/otro launcher**.
- **Tema Material You** (`RingTheme.materialTheme()`): acento tomado de `WallpaperManager.getWallpaperColors(FLAG_SYSTEM)` (primario + secundario; glifo = versión casi blanca del primario), sin dependencias nuevas (se evitó la extensión `toArgb` de androidx con conversión manual a RGB). Se resuelve en `applyTheme`, en `WidgetCommon.themeData`, al tocar el chip y en `onResume` (re-resuelve por si cambia el wallpaper). Chip **Material** (11.º) solo se muestra si hay colores. **Verificado en el Pixel**: chip con las bolitas en terracota del wallpaper, tema aplicado (toda la UI —título, sliders, switches, chips— cambió al acento del wallpaper) y persistencia tras reiniciar la app.
  - **Bug encontrado y corregido**: el chip llamaba a `RingTheme.select(id)`, que solo conoce los 10 fijos y caía a Aurora; ahora usa `useTheme(th)` con el tema resuelto.
- **Creador de temas** (diálogo desde Personalizar): dos bolitas de preview en vivo (acento + luz) con sliders de tono/acento, tono/luz y saturación, siguiendo las reglas de `randomCustom` (`RingTheme.customFromHues()`). Guarda como tema personalizado persistido. **Verificado en el Pixel**: diálogo completo con sliders teñidos, primer guardado aplicado (acento verde), y arrastre real del thumb actualizó la bolita a rojo al instante. Nota: los *taps* programáticos sobre el SeekBar movían el thumb pero no disparaban el listener `fromUser` (artefacto de la automatización); el arrastre —gesto real de usuario— funciona.
- **Incidente I-019 se repite en Pixel** tras cada instalación (accesibilidad → `null`); re-dada de alta y enlazada al final de la fase.
- **Estado al cerrar**: tema **Aurora** restaurado; velocidad **Súper lenta** elegida por el usuario (se respeta); sin crashes en el buffer. Capturas en `evidencias/F50_20261216/`.

## Adenda F51 — Segundo ring de multimedia con «el punto que cae»

Idea del usuario («bien loca»): mientras suena música, un segundo ring aparece debajo del principal con icono ▶; al pulsarlo se transforma en ⏸; si lleva >1 minuto sin sonar desaparece y reaparece cuando vuelva; y el detalle estrella: **uno de los puntos del ring principal baja y se desdobla (folding) en el segundo ring**.

- **Implementación en una sola ventana** (`RingView`): la ventana —anclada arriba— **crece hacia abajo** con `onMeasure` dinámico (ring + gap 10 dp + ring de media al 56%), así el ring principal **nunca se mueve**. `applyRingPosition` ahora calcula el clamp de Y con la altura total para posiciones personalizadas cerca del borde inferior.
- **La animación** (`showMediaRing`, 840 ms en total): el **punto índice 2** (100°, el de abajo) desaparece del ring principal y cae hasta el centro del ring de media con easing cuadrático (gravedad, 380 ms), y ahí el segundo ring se despliega con los parámetros *folding* (barrido+escala+icono, 460 ms). La inversa (`hideMediaRing`, 640 ms): el ring se pliega, el punto vuelve a su sitio y la ventana colapsa.
- **Ring de media**: círculo completo (pista + arco de acento del tema) con icono **▶/⏸** — el icono refleja el estado (▶ reproduciendo, ⏸ pausado, como pidió el usuario) con morph crossfade de 280 ms (mismo patrón que el centro contextual). El toque en la zona inferior de la ventana (reservada a este ring, sin disparar los gestos del principal) llama a `toggleMedia()` existente: pausa/reanuda la sesión multimedia real.
- **Ciclo de vida** (`updateMusicState`): al pasar a `PLAYING` → aparece con la animación de caída; al pasar a parado → temporizador de **60 s** (`mediaHideRunnable`) que pliega todo; si vuelve a sonar antes, se cancela. Limpieza en `onDestroy`. El estado de la vista persiste al ocultar la ventana (apps bancarias) sin desincronizarse.
- **Verificado en el Pixel con Spotify** (`evidencias/F51_20261216/`):
  - Aparece el segundo ring con **▶** bajo el principal mientras reproduce (y el punto ausente del principal). ✅
  - **Toque → icono morph a ⏸** y `dumpsys media_session` confirma **PAUSED** (la reproducción se pausó de verdad). ✅
  - **60 s parado → desaparece** y el punto vuelve al ring principal (4 puntos de nuevo). ✅
  - **Reanudar → reaparece** con la animación (captura intermedia: punto en tránsito, ring aún sin desplegar; después, visible con ▶). ✅
  - Sin crashes; música del usuario devuelta a **pausada** (su estado original).
- **Notas**: con los gestos del ring desactivados (F16c) la ventana es no-tocable y el ring de multimedia también es decorativo (consistente con el ajuste). La vista previa de Ajustes no muestra el ring de multimedia (es estado del servicio). El comando `media dispatch` ya no existe en Android 17; se reanudó con `KEYCODE_MEDIA_PLAY`. **I-019 se repitió** tras la instalación (accesibilidad → null): re-dada de alta y enlazada. **No probado en Xiaomi** (no conectado) ni con posiciones personalizadas cerca del borde inferior (el clamp está implementado pero sin captura).

## Adenda F52 — Iconos convencionales + puntos de skip (⏮/⏭) al mantener pulsado

Feedback del usuario sobre F51: (a) los iconos invertidos — **sonando = ⏸, parado = ▶** (el toque sigue comportándose igual: alterna reproducción); (b) al **mantener pulsado** el ring de media bajan **dos puntos más** desde sus huecos del ring principal y se colocan **debajo** del ring de media como controles de retroceder/adelantar; al dejar de presionar **vuelven a su posición original**.

- **Implementación**: `setMediaPlayingIcon` invierte el mapeo (⏸ mientras suena, ▶ parado, con el mismo morph de 280 ms). Pulsación larga de 480 ms en la zona del ring de media (con háptica) → `showSkipDots()`: los puntos **índices 1 y 3** (80° y 120°) bajan con easing de gravedad (300 ms) a una fila a 14 dp bajo el ring de media; mientras tanto el ring principal deja sus huecos. **Uso con un dedo**: deslizar el dedo sobre un punto y **soltar encima** → `onSkip` → `skipToNext()/skipToPrevious()` de la sesión (controlador refactorizado `mediaController()` compartido con `toggleMedia`). Al soltar siempre: vuelta con smoothstep (300 ms) y la ventana colapsa.
- **Bug encontrado y corregido**: la ventana **recortaba la fila de skip** (la altura solo incluía gap + ring de media); se diagnosticó con la captura de mitad de gesto donde el ring principal mostraba **un solo punto** (la revelación corría, pero los puntos bajos quedaban fuera de la ventana). `mediaExtraPx()` ahora incluye la fila de skip mientras exista, con `requestLayout()` al mostrar y al terminar el repliegue.
- **Corrección de coordenadas**: la pantalla del Pixel es 1080×**2340** (no 2400) y la ventana del overlay resultó más ancha que la vista — las posiciones reales medidas **píxel a píxel** de la captura: puntos skip en **(911, 350)** y **(984, 350)**, centro del ring de media **(948, 267)**. Con esas coordenadas el gesto acierta.
- **Verificado en el Pixel con Spotify** (`evidencias/F52_20261216/`):
  - Iconos: **⏸ con música sonando** (captura 01) y **▶ tras pausar con un toque** (zoom 04) — `dumpsys` en `PAUSED(2)`. ✅
  - Mantener → **dos puntos visibles debajo** del ring de media con la ventana crecida (captura 02, píxeles medidos). ✅
  - Deslizar-soltar sobre el punto derecho → **skip real**: `active item id` **72 → 73** durante el gesto (la canción iba por el segundo 54: imposible final natural). ✅
  - Tras soltar: **puntos de vuelta** en sus huecos del principal (3 visibles + el2 con el ring de media) y ventana colapsada (zoom 03). ✅
  - **Sin crashes**; música del usuario dejada en **pausada**; I-019 otra vez tras instalar → accesibilidad re-dada de alta y enlazada.
- **Notas de automatización**: `input motionevent` no resultó fiable para esta ventana (no disparaba el gesto completo); se usó `input swipe` en segundo plano (mantener-deslizar-soltar), que replica el dedo real. Spotify FREE a veces procesa los cambios de pista con retardo: la verificación se hizo comparando `active item id` con espera de 6 s.

## Adenda F53 — Pila de controles persistente con iconos (adelantar/arriba, atrasar/abajo)

Feedback del usuario sobre F52: los controles **no deben desaparecer al soltar**; deben ir **uno debajo del otro con sus iconos** (adelantar debajo del ring de reproducción, atrasar debajo de este) y quedarse **hasta que se pause y pase el minuto** o **hasta una nueva pulsación larga** en el ring de reproducción.

- **Pila vertical centrada** bajo el ring de media: reproducción (⏸/▶) → **⏭ adelantar** → **⏮ atrasar**, cada control un círculo con borde del color del tema y **icono doble de triángulos** (▶▶ / ◀◀) en el color del glifo (mismo estilo de outline que el ring de media). El punto que baja se transforma en el círculo (radio crece del punto al control) y el icono aparece al final de la caída.
- **PERSISTENTES**: soltar ya no los retrae. Ahora el toque directo sobre un control salta de pista (sin deslizar — el mecanismo de deslizar-soltar de F52 se reemplazó por tap simple con `pendingSkipControl`). La **pulsación larga en el ring de reproducción alterna**: muestra/oculta la pila (con háptica).
- **Desaparición** (como pidió): solo (a) junto al ring de media cuando se pliega por **pausa +60 s** — `hideMediaRing` ahora retrae también la pila al inicio del plegue — o (b) con la pulsación larga. Si se reanuda antes del minuto, siguen ahí.
- **Altura de ventana**: la pila añade `16 dp + 4×ctrlR` de alto mientras sea visible (`mediaExtraPx`), con `requestLayout` al mostrar/retraer — sin recortes.
- **Verificado en el Pixel con Spotify** (`evidencias/F53_20261216/`, posiciones medidas píxel a píxel: controles en **(948, 348)** y **(948, 406)**):
  - Pila con iconos visible **1,2 s después de soltar** (persistencia) — captura 02 con zoom. ✅
  - **Tap en ⏭ → skip real**: `active item id` **75 → 76** con la pista reiniciada (posición 102384 → 69) y **la pila sigue visible** tras el salto (captura 03). ✅
  - **Pulsación larga #1 → pila retraída** (captura 04, solo queda ⏸) y **#2 → pila de vuelta** (captura 05). ✅
  - **Tap ⏸ → pausa** (`PAUSED(2)`): el ring muestra **▶** y **la pila permanece** (captura 06). ✅
  - **65 s después → todo plegado**: sin ring de media ni controles, y el ring principal con **sus 4 puntos de vuelta** (captura 07). ✅
  - Sin crashes; música dejada **pausada**; I-019 al final de la fase → accesibilidad re-dada de alta y enlazada. **Xiaomi sigue sin probar** esta rama.

## Adenda F54/F55 — Pila al tamaño del ring, panel de 2 acciones con iconos reales y brújula

Feedback del usuario: (F54) los controles de skip del mismo tamaño que el de reproducción y arreglar el recorte del control inferior; (F55) iconos de la pila ×1,25; quitar las acciones de la pulsación larga dejando **solo el contador** (icono mejorado) y añadir una **brújula** como botón al lado del contador, con iconos reales.

- **F54 — Tamaños**: nuevo `skipCtrlRadius()` = Ø exterior **igual al ring de reproducción** (msz − borde) y `mediaExtraPx` con margen de **18 dp** para la pila (antes 16 dp: el borde antialias del control inferior se comía 2-3 px). Verificado píxel a píxel: controles **Ø 57 px vs Ø 59 del ring** (el mismo), centros (947,356)/(949,431), el inferior completo con margen de 3 px. ✅
- **F55 — Glifos ×1,25**: ▶/⏸ del ring de media y ▶▶/◀◀ de los controles un 25 % más grandes (constantes de `drawMediaIcon`/`drawSkipGlyph` reescaladas). ✅ visual en capturas.
- **F55 — Panel de larga pulsación** (`QuickActionsView` rehecho): solo **2 botones** — 🕰 **cronómetro** (icono real redibujado: corona sólida, aro, punto central, manecilla, segundero y marca de las 12) y 🧭 **brújula** (aro con aguja **norte roja / sur negra**). Fueron reproducción y linterna del panel (la música vive en su ring; la linterna queda fuera hasta futura vuelta — **cambio de alcance declarado**). Auto-cierre de 6 s intacto. Verificado en el Pixel: panel con los dos iconos reales. ✅
- **F55 — Brújula**: tocar el botón muestra la brújula **dentro del ring, al lado del contador** (`showCompass(6000)`): el contenido central se desplaza 8 dp a la derecha y el compás se dibuja a la izquierda con aguja que apunta al **norte magnético real** (`TYPE_ROTATION_VECTOR`, registrado solo esos 6 s, `SENSOR_DELAY_UI`, sin permisos), con desvanecido en los últimos 500 ms. Verificado: contador **0:59** activo y, tras tocar la brújula, ambos juntos en el ring (aguja roja visible). ✅ El contador de prueba era de 1 min y la build final se reinstaló con force-stop (estado limpio).
- **Re-verificación del salto** con la geometría F54: tap en ⏭ → `active item id` **85 → 86** con la pista reiniciada. ✅
- **Nota de automatización**: la posición real del panel (centros 796/943, y=430) se midió por escaneo de píxeles verdes — mi fórmula previa no coincidía con la posición mostrada en MIUI/Pixel con la pila activa; se usó la medida empírica para los taps.
- Estado final: sin crashes, música en **pausada**, accesibilidad enlazada, pantalla limpia (sin cuenta atrás). **Xiaomi sin probar en esta rama.** Capturas en `evidencias/F54_20261216/` (medidas) y `evidencias/F55_20261216/` (panel, contador, brújula, pila).

## Adenda F56/F57/F58 — Iconos del panel, arco consumido, secuencia de ocultado y burbuja de brújula

Tres piezas de feedback del usuario, todas verificadas en el Pixel:

### F56 — Iconos del panel remozados + arco que se consume
- **Panel** (`QuickActionsView` rehecho de nuevo): panel 152×62 dp con botones r=21 dp e iconos más grandes y detallados — **cronómetro** con corona + botón lateral, aro con marcas de 12 y 6, doble manecilla y punto central; **brújula** con anillo grueso, **N** y aguja norte roja / sur gris. Captura+zoom: legibles y nítidos. ✅
- **Arco consumido** (`mediaProgressTick` + `setMediaProgress`): el arco de la burbuja de música se va acabando con la canción (posición real de `PlaybackState` + duración de `MediaMetadata` cada 800 ms; solo mientras suena y la burbuja existe, parado al pausar). **Medido**: mismos píxeles blancos en la circunferencia → **74 → 56 de 360** en 30 s con la misma pista (item 91 estable). ✅

### F57 — Secuencia correcta al ocultar (bug del widget)
- **Bug**: al ocultar (widget/No molestar/apps), el ring principal se desvanecía mientras el ring de música y la pila seguían desplegados — sin devolver el punto a su hueco.
- **Fix**: `startAnimatedHide()` orquesta — **primero** pliega la pila y la burbuja de música (el punto vuelve, 640 ms), **después** (660 ms) el ring principal se desvanece y se retira la ventana; `overlayHiding` evita que un cambio de canción a mitad re-spawnee el ring de media; `showRingAnimated()` restaura todo al reactivar (la burbuja de música vuelve con su caída a los 600 ms). Aplicado a `applyForeground` y al tick de horarios (DND).
- **Verificado vía broadcast real del widget** (`WIDGET_TOGGLE`): captura a los **0,42 s** → el punto del ring principal **en vuelo de vuelta a su hueco** con el ring aún entero y la pila ya retraída; a los **2,1 s** → todo oculto (ventana retirada); al reactivar → ring + burbuja de música restaurados con su animación. ✅

### F58 — La brújula es ahora un punto que baja
- Reemplaza a la versión pequeña de dentro del ring (eliminada, con su desplazamiento del centro). Al activarla: **el punto índice 0 (60°) baja** (caída gravitacional 380 ms) hasta **una burbuja propia del tamaño del ring principal** y ahí se despliega con *folding* (460 ms), con **pista + arco de acento** como la burbuja de música, y una cara de brújula grande y legible: **N** + aguja norte roja/gris que sigue el sensor real.
- **Apilado según lo pedido**: orden vertical main → música → pila de skip → brújula (`mediaExtraPx` suma todos los slots; la ventana crece para no recortar). Se pliega a los 6 s (fade final 500 ms, el punto vuelve) o en la secuencia de ocultado F57 (el punto vuelve ANTES de que todo desaparezca).
- **Verificado**: captura con la pila completa desplegada y la **brújula debajo, del tamaño del ring, N y aguja roja apuntando al rumbo real**; la pulsación larga en la burbuja de música alterna la pila mientras la brújula sigue ahí; la burbuja de música se consume con la canción (mismo test del arco). ✅
- **Notas**: tocar la zona de la brújula sin ring de música activo solo consume el toque (no abre ajustes); si la música está sonando, el toque sigue siendo el de la burbuja de música. Sin crashes; música pausada; accesibilidad enlazada; Xiaomi sin probar en esta rama. Capturas en `evidencias/F58_20261216/`.

## Adenda F59 — Corrección: el ×1,25 era de los CÍRCULOS, no de los glifos

Feedback del usuario: cuando pidió «25 % más grande» en los controladores de música se refería al **círculo**, no a los iconos dentro — con los glifos agrandados se veían desproporcionados; además pide que los iconos queden **justo en el centro** de la burbuja.

- **Círculos ×1,25**: nueva `mediaBubbleSize()` = **0,70 × ringSize** (el original 0,56 ×1,25) aplicado a la burbuja de música, a los controles de skip (`skipCtrlRadius` sigue igualando su Ø) y a todos los slots (altura de ventana, posición de la pila, apilado de la brújula). Medido en el Pixel: **Ø 71-72 px** (antes 57), centros (947,377)/(949,467) — exactamente los predichos por la geometría.
- **Glifos restaurados** a su proporción original F51/F53 (se revierte el ×1,25 de F55): ▶/⏸ y ▶▶/◀◀ proporcionados dentro del círculo grande. Verificado en zoom: **iconos perfectamente centrados** en las tres burbujas y proporción armónica — hasta se aprecia el arco consumiéndose en el ⏸.
- **Re-verificación del salto** con el hit-test nuevo: tap en ⏭ (947,377) → la pista avanzó (posición 230 → 74 con cambio de item). ✅
- Sin crashes, música pausada, accesibilidad enlazada. Capturas en `evidencias/F59_20261216/`. Xiaomi sigue sin probar en la rama de multimedia.

## Adenda F60 — Acento Material You, escenas automáticas, flash de canción y portada del álbum

Cuatro piezas nuevas (backup `_SNAPSHOT_PRE_F60_20261216_2314`):

- **Acento Material You** (`UiAccent.kt` + pref `ring_ui_material_accent`): interruptor «Acento Material You» en Personalizar que recolorea **toda la UI de ajustes** con los colores del wallpaper **sin tocar el tema del ring** — 28 reemplazos de `RingTheme.current.accent` por `UiAccent.get(ref)` (acepta Context/View con respaldo). `recreate()` al alternar. Verificado: UI en verde Material You mientras el ring seguía en Aurora (captura `09`); restaurado a OFF.
- **Escenas automáticas con hora diaria** (⏰): `RingSettings.sceneSchedule/setSceneSchedule/dueScene` (JSON `ring_scene_schedules` + marcador `ring_scene_schedules_done` por fecha) y botón ⏰ en cada fila de escena que abre `TimePickerDialog` con opción «Quitar programación» (reloj radial de 24 h). El hook está en el `scheduleTick` de 60 s: si la hora coincide y no se aplicó hoy → `applyPreset` + widgets + háptica. **Verificado en vivo**: escena «F60» (Violeta) programada a 07:59 → **07:59:04** el tema pasó de `aurora` a `violeta` solo, con `schedules_done=2026-12-17:F60` (el primer intento a las 01:05 falló por milisegundos: el tick corrió antes de guardar — se reprogramó con margen). Escena y programación de prueba eliminadas después; tema restaurado a Aurora.
- **Flash de canción** (`onMetadataChanged` → `updateSongGlance`): al cambiar de pista el centro muestra «título · artista» en **dos líneas truncadas** durante 4 s (`drawGlance` con caso `"song"`), sin pisar la prioridad de notificación. Verificado al saltar de pista (item 107 → 108): «STAY …» / «The Kid …» legibles dentro del ring (captura `05`).
- **Portada del álbum en la burbuja**: `setAlbumArt()` en `RingView` y rama de portada en `drawMediaLayer` — clip oval (`Path.addOval` + `Direction.CW`; `clipOval` no existe en la API usada) + `drawBitmap` + velo oscuro 105 para que el icono se lea sobre cualquier carátula. Verificado en la burbuja de música y en la pila de skip (capturas `02`/`08`).
- **Icono monochrome Material You**: `ic_launcher_fg_mono.png` generado por umbral de luminancia + `<monochrome>` en `ic_launcher.xml` y `ic_launcher_round.xml` — **verificado en el APK con aapt2** (`E: monochrome`). El render en el launcher depende de los «iconos tematizados» del Pixel, que en este build de Android 17 no están expuestos en Ajustes (pendiente de verificar cuando el usuario los active).
- **Incidencias resueltas en la sesión**: `addOval` exige `Path.Direction` (build roto → arreglado); el interruptor «Gestos en el ring» apareció apagado (toque accidental sobre la zona de ajustes) y se reactivó — queda **ON** a propósito; el botón «Guardar escena actual» cae bajo la barra de gestos (y≥2285) y no recibe toques inyectados, se usó navegación por teclado (Tab + Enter) para guardarlo.
- Sin crashes; estado restaurado (tema Aurora, escenas de prueba borradas, Material You OFF, música pausada, accesibilidad enlazada). Capturas en `evidencias/F60_20261216/`. Xiaomi sigue sin probar en la rama.

## Adenda F61 — Al presionar el ring, dos puntos se separan y se despliegan en burbujas ⏱/🧭

Mejora del panel de larga pulsación (F55/F56): antes aparecía una ventana-panel aparte; ahora **la acción vive en el propio ring** con el mismo lenguaje de animación que la música (F51) y la brújula (F58).

- **Al mantener pulsado el ring principal** (480 ms), los **puntos índices 1 y 3 (80° y 120°) se separan del ring** (desaparecen de su arco) y **bajan con gravedad** (378 ms) hasta debajo de todo; ahí **se desdoblan** con el pliegue *folding* (460 ms, 840 ms en total) en **dos burbujas del tamaño del ring principal** — misma identidad que las demás (pista + arco de acento): ⏱ **cronómetro** (corona, marcas 12/6 y doble manecilla, proporciones del panel F56) y 🧭 **brújula** (N + aguja norte roja con el rumbo fijo norte).
- **Apilado bajo todo lo demás** (música → pila skip → brújula → ⏱/🧭): slot `dp(10) + 2×ring + dp(8)`. Medido en el Pixel: ventana **105 → 362 px** sola, **→ 462 px** con música (105 + 99,75 + 257,25 — exacto).
- **Toques**: tocar ⏱ arranca el contador (verificado: centro pasa a **«1:00» → «0:57»** tiking); tocar 🧭 pliega las burbujas y abre la burbuja de brújula viva de F58 (trazado `q=1`/`q=2`). Pulsación larga repetida = **alterna** (cierra); se cierra **solo a los 6,08 s** (medido) con los puntos **volando de vuelta** a sus huecos; también se pliega en la secuencia de ocultado F57 y al tocar el ring (abre ajustes).
- **Ventana-panel eliminada**: `QuickActionsView` (overlay de152×62 dp) se borra; todo se dibuja en `RingView` (`drawQuickActionsLayer` + `drawStopwatchGlyph`), con `mediaExtraPx()` ampliado y enrutado de toques por prioridad (burbujas qa > skip > media).
- **Verificado en Pixel**: fases de caída y desdoblado capturadas con `animator_duration_scale` 5×/10× (restaurado a 1), puntos 1/3 ausentes del arco medidos por píxeles (solo track gris en 80°/120°), toggle, auto-cierre, apilado con música ( Spotify PLAYING, `active item` avanzando) y 0 crashes. Logs de trazado `AuroraDbg` añadidos para la sesión y **retirados** tras la verificación. Capturas en `evidencias/F61_20261217/` (19 + zooms). Xiaomi sigue sin probar en la rama.

### F61b — Cascada al elegir + duración de la brújula configurable (feedback del usuario)

- **Cascada al tocar una burbuja** (respuesta a «la otra debería enrollarse»): estado de animación ahora **por burbuja** (`qaAppear[2]`/`qaDrop[2]`). Al elegir ⏱ o 🧭, **la NO elegida se enrolla primero con el mismo pliegue algo más lento (900 ms) y la elegida la sigue 300 ms después** (1,2 s en total); si la elegida es 🧭, la brújula viva de F58 se abre **al terminar** la cascada (evita solapes y saltos de posición). ⏱ sigue actuando al instante (el contador arranca en el centro mientras la otra se enrolla). Durante la cascada los toques se ignoran; el auto-cierre y el toggle normal mantienen el pliegue simultáneo de 640 ms.
- **Duración de la brújula configurable**: antes fija en 6 s → **nueva preferencia `ring_compass_duration_s` (por defecto 8 s — «un par más»)** y **fila «Duración de la brújula» en Ajustes → Comportamiento** con botones **6 / 8 / 10 / 15 s** (mismo patrón que la duración del contador). El servicio usa la preferencia para el cierre del ring **y** para apagar el sensor (+500 ms de holgura).
- **Verificado en Pixel**: cascada en ambas direcciones con escala 5× (⏱ elegida: 🧭 se enrolla y desaparece mientras ⏱ sigue en pie, contador «1:00»→«0:54»; 🧭 elegida: ⏱ se enrolla y al terminar se abre la brújula con aguja viva), duración medida ~8 s + pliegue, preferencia conmutada 8→10→8 (`ring_compass_duration_s`), fila visible en el árbol de accesibilidad, 0 crashes. (La captura de pantalla de la fila quedó pendiente: el usuario estaba usando el teléfono en ese momento — el árbol de UI y la pref sí quedaron verificados.) Escala de animaciones y timeout de pantalla restaurados.

## Adenda F62 — Menú por categorías con submenús + vista en vivo con demo y chips

Rediseño completo de la navegación de Ajustes (feedback del usuario: «más refinado, menús por categoría y submenús») y ampliación de la vista en vivo con las animaciones nuevas.

- **Pantalla de categorías (hub)**: la página única de7 secciones pasa a un **hub con6 tarjetas** — 🎨 Apariencia · ✨ Animaciones · ⚡ Acciones · 📍 Posición y control · 🔐 Permisos · ℹ️ Información — cada una con icono en pastilla de acento, título, subtítulo y chevron. La tarjeta gigante «Personalizar» se **troceó en tres secciones** (Apariencia / Animaciones / Acciones) para que cada categoría respire; «De un vistazo» se asigna a Acciones.
- **Submenús**: al pulsar una tarjeta se oculta el hub y se muestran **solo las secciones de esa categoría** con barra **«‹ Título»** arriba (chevron de acento). La vista previa se queda en el hub, Apariencia y Animaciones (donde aporta) y se oculta en el resto. «Atrás» vuelve al hub — con `targetSdk 36` `onBackPressed` ya no se invoca, así que se registra **`OnBackInvokedDispatcher`** (back predictivo) manteniendo el `onBackPressed` clásico para API 31-32.
- **Buscador integrado**: en el hub filtra como antes (secciones que coinciden, tarjetas ocultas) y al limpiar **restaura el hub**; dentro de un submenú el campo queda oculto (la búsqueda es un gesto del hub).
- **Vista en vivo con las animaciones nuevas**: cuatro **chips** — 🎵 Música · ⏭ Saltos · 🧭 Brújula · ⏱ Acciones — que alternan cada estado en la preview (⏭ activa también la música si no está, porque la pila cuelga de su slot) con el chip en verde mientras dure, y el botón **«✨ Demo completa»** que secuencia: *ring → música (portada+arco) → pila de skip → brújula viva → burbujas ⏱/🧭 → cascada F61b (se enrolla la ⏱ primero) → cierre*. Los extras se pliegan solos al salir de Ajustes (`onPause`).
- **Auto-sincronización de chips**: los auto-cierres internos del RingView (brújula a los N s, cascada, auto-cierre F61) no avisaban a la UI y el chip quedaba verde sin burbuja — ticker de1 s en `onResume` que refleja el estado real (verificado: chip 🧭 se apaga solo al plegarse la brújula).
- **Verificado en Pixel**: hub y subscreens capturados (Apariencia con preview, Animaciones, Acciones con Escenas+Vistazos y sin preview), back predictivo → hub, aislamiento de categorías comprobado por árbol («Animación de carga» solo en Animaciones, «Tamaño del ring» no en Acciones), demo en4 fotogramas (música+saltos → pila completa con brújula y acciones → cascada → limpio), chip 🧭 con burbuja desplegada y auto-apagado, buscador «brujula» → «Duración de la brújula» visible → hub restaurado, chips en una línea con ancho repartido (`weight`), 0 crashes. Capturas en `evidencias/F62_20261217/` (19 archivos).
- **Vídeo-tour para redes** (edes/Tour_Aurora_Ring.mp4,66 s,1080×1920@30, h264, sin audio): intro con banner → recorrido pausado por los6 submenús (tomas A y B grabadas con screenrecord y guiones .ps1 por el límite de60 s) → **demo completa** (música+skip+brújula+acciones) → cierre con el icono neón actual. Componentes (intro/tomaA/tomaB/outro.mp4) y scripts de build incluidos para re-edición. Nota: el fix de syncPreviewChips (solo repintar al cambiar el estado) fue lo que devolvió «idle» a la UI para que uiautomator volviera a poder leerla.\n- **Incidente de la sesión**: varias capturas salían con el launcher escribiendo «hy hy hy…» — resultado de **mis propios gestos `adb`** (toques ciegos que abrieron la barra de búsqueda del Pixel y swipes de scroll que tecleaban por deslizamiento sobre el teclado); diagnosticado con `dumpsys` (topResumed/foco/superficies siempre en la app) + prueba SLEEP/WAKE (`screencap` vivo ✓) y resuelto limpiando el estado con BACK/HOME antes de cada prueba. Se instaló ffmpeg (winget) durante el diagnóstico, finalmente innecesario.

## Adenda F63 — Vista previa de mensajes con respuesta inline (opcional, apagada por defecto)

Feedback del usuario: cuando llega un WhatsApp/Mensaje, «que uno de los puntos baje y al tocarlo se abra una ventana con el mensaje y la opción de responderlo». Implica leer el contenido — algo prohibido hasta ahora por REQ-007 — resuelto con una **preferencia opcional APAGADA por defecto** y copy de privacidad actualizado en consecuencia.

- **`MessageStore`** (nuevo): texto del último mensaje SOLO en memoria del proceso — sin escrituras en disco y sin red (la app sigue sin permiso `INTERNET`). Guarda paquete, etiqueta, título, cuerpo, `Notification` (para responder) y un contador de no leídos.
- **Listener** (`AuroraNotificationListener`): sigue transmitiendo SOLO el paquete por defecto; si la preferencia está activa y la app está en la lista permitida (WhatsApp, WA Business, Mensajes Google, SMS y Samsung), extrae `EXTRA_TITLE` + `EXTRA_BIG_TEXT/TEXT` y empuja a `MessageStore`. En builds de depuración también acepta `com.android.shell` para poder probar con `cmd notification post`.
- **Punto 💬 en el ring** (F61b en `RingView`): elige un **slot libre** entre los cuatro puntos (prioridad i2→i1→i3→i0; si música/skip/brújula/acciones ocupan todos, no interrumpe), baja con gravedad y se despliega como las demás burbujas (pista + acento + glifo de burbuja de chat con cola y tres puntos) con **badge de no leídos** (círculo de acento + cifra, «9+» a partir de10). Slot propio al final de la pila; auto-cierre a los30 s.
- **Tarjeta flotante** (servicio): ventana overlay bajo el anillo con app + hora + título + cuerpo (máx6 líneas) y botones **Responder · Abrir · ✕**, condicionales a lo que la notificación exponga (sin acción de respuesta → sin Responder; sin `contentIntent` ni launch intent → sin Abrir). **Responder** muestra un EditText dentro de la propia ventana (la ventana quita `NOT_FOCUSABLE`, gana foco y abre el teclado) y envía por `RemoteInput.addResultsToIntent` + `PendingIntent.send`; **Abrir** lanza el chat real. Se marca como vista al abrir (badge a0), auto-cierre60 s, y se cierra al ocultar el ring o desactivar la preferencia.
- **Prioridades**: no interrumpe música ni acciones rápidas; si el ring está oculto no anima (el icono del centro ya muestra la app).
- **Ajuste**: fila «Vista previa de mensajes» en Acciones, **OFF por defecto**; al apagarlo se pliega la burbuja y se cierra la tarjeta al instante.
- **Copy de privacidad actualizado** (REQ-007 enmendado): `about_privacy_body` y `ob_privacy_body` (ES/EN), `i18n.js` p3t/p3 («por defecto no leemos… la vista previa es opcional y apagada») y los KDoc de listener/eventos/servicio.
- **Verificado en Pixel** con trazas temporales `AuroraDbg` (retiradas tras la prueba): `push t=Maria` → `dot=true count=1` → `DOWN hit=true` → `UP` → `card show title=Maria`; burbuja+badge capturados (badge =1085-1099 px blancos de muestra); tarjeta con «Shell ·15:45 · Maria · Hola! Nos vemos hoy 🎉» renderizada; contador acumulando (1→2→3); auto-cierre de tarjeta a60 s observado; toggle OFF → `enabled=false` sin push ni punto, y toggle ON restaurado; **0 crashes**. Capturas en `evidencias/F63_20261217/` (16 archivos).
- **Pendiente de prueba manual del usuario**: el botón **Responder** con un WhatsApp real (no puedo enviar mensajes remotos; el código de `RemoteInput` está verificado por revisión y la ausencia del botón con notificaciones sin acción de respuesta está verificada en dispositivo). El toggle queda **ACTIVADO** en el Pixel para esa prueba.

### F63b — Icono de la app en la burbuja (feedback del usuario)

- La burbuja 💬 muestra ahora el **icono real de la app emisora** (WhatsApp, Mensajes…) en un disco circular recortado dentro del anillo (patrón de portada F60, con `FILTER_BITMAP` y fundido por `glyphAlpha`), en lugar del glifo genérico de burbuja de chat — que queda como **respaldo** si el icono no se puede obtener. La **cabecera de la tarjeta** también muestra el icono (30 dp) junto al nombre de la app.
- `MessageStore.icon` guarda un bitmap96×96 obtenido con `PackageManager.getApplicationIcon().toBitmap()` en el listener (solo memoria, como el resto del contenido de F63); `RingView.setMessageIcon()` lo pinta y lo limpia al plegar.
- **Verificado en Pixel** con notificación de `com.android.shell`: interior de la burbuja con luminancia media147 y1391 px claros (frente al fondo oscuro del banner) = icono renderizado en el disco circular; badge y anillo intactos. Capturas `17_icono_burbuja.png` / `18_icono_zoom.png`. El icono real de WhatsApp queda a la espera de la misma prueba manual con mensaje real.

### F63c — La burbuja se oculta al abrir la tarjeta (feedback del usuario)

- Al tocar el punto 💬, además de abrirse la tarjeta, **la burbuja se pliega** con su animación de640 ms: la tarjeta nace justo donde estaba la burbuja (los parámetros se calculan con su slot antes de plegarla) y el punto vuelve a su hueco del ring.
- **Verificado en Pixel**: interior de la burbuja **147 → 1 de luminancia** tras el toque (icono+anillo fuera) con la tarjeta presente en la misma captura (1068 px de acento verde +47k de fondo de tarjeta); el árbol de `uiautomator` no siempre incluye la ventana overlay (flakiedad conocida), por lo que la validación fue por píxeles. Capturas `19_oc1.png` / `19_oc2.png`.

### F63d — «Abrir» retira la ventana + diagnóstico de los tests (feedback del usuario)

- El botón **Abrir** ya cerraba la tarjeta (`openMessageApp()` + `hideMessageBox()`), pero `hideMessageBox` tenía un `runCatching` único: si fallaba el `updateViewLayout`, **`removeView` se saltaba y la ventana quedaba zombie**. Reescrito con un `runCatching` por operación (restaurar foco, ocultar teclado, retirar vista): **la ventana se retira siempre**. Se añadió además log de error si `addView` de la tarjeta fallara (nunca se deja una excepción tragada en silencio).
- **Diagnóstico de los tests fallidos de la sesión**: todos los intentos de probar «Abrir» usaban `cmd notification post -c 'activity …'` y **el post fallaba por permisos** (`getIntentSender() … not allowed to send as package android`) — el shell no puede crear PendingIntents como «android». Sin `-c` el post funciona y toda la cadena (punto → toque → tarjeta → auto-cierre a60 s con `hideMessageBox` verificado) queda comprobada: **3 ventanas** (ring + activity + tarjeta) al abrir, **2** tras el cierre. La ventana de la tarjeta con su `ImageView` de icono existe y se retira sola; la validación visual directa del botón «Abrir» queda —junto a Reply— para la **prueba manual con WhatsApp real** (el shell no puede generar notificaciones con `contentIntent`).

## Adenda F64 — Porcentaje en la fila de puntos mientras carga (opción elegible)

Feedback del usuario (tras la primera versión de la fase, que encendía los puntos como indicador): «lo que quiero es que los puntos se transformen en el porcentaje de carga y ese se vea justo ahí donde estaban los puntos, solo cuando cargue el teléfono».

- **Nueva preferencia `dots_pct_charging`** (OFF por defecto — el comportamiento clásico sigue siendo el predeterminado) con **fila «Porcentaje en los puntos» en Apariencia**, junto a «Mostrar porcentaje de batería». La primera versión (`dots_battery_level`) se sustituyó; la clave nueva lee la vieja como respaldo para no perder el estado ya activado.
- **Comportamiento ON**: mientras carga, **la fila de cuatro puntos desaparece y en su lugar aparece el porcentaje** (p. ej. «100%») centrado justo donde estaban los puntos (radio interior, `py = c + arcR·0,72`), con el **color semántico de batería** (la «carga azul» de la app). **El rayo central, el porcentaje del centro y la animación de carga (glow + segmento viajero) no cambian**; fuera de carga los puntos vuelven a los de siempre (señal).
- Se propaga en vivo desde los tres puntos de configuración (`RingView.dotsShowPct` en `refreshPreview`, `createRingView` y `applyRingSize()` — esta la llama `onSettingsChanged`), así que el interruptor actualiza la vista previa y el overlay al instante.
- **Verificado en Pixel** (con carga forzada `dumpsys battery set level`): **100%** → los puntos ausentes (0 px blancos en sus posiciones) y **87 px azules** de texto en la zona exacta de la fila; **55%** → **106 px** (texto distinto = dinámico ✓); batería restaurada. Interruptor conmutado vía UI hasta `dots_pct_charging=true` (queda ON). Capturas `04_porcentaje100.png` / `05_porcentaje55.png` en `evidencias/F64_20261217/`.

### F65 — Glow multicolor al cruzar el rayo + selector de3 modos (feedback del usuario)

- **El % crece un25 %** (`0,155 → 0,19375` del radio del ring) y se recoloca en la senda del rayo (`py = c + arcR·0,86`), de modo que **el segmento viajero atraviesa los números** — para ello el rayo se dibuja **el último** (antes estaba debajo de los puntos): recorre los360° en3,24 s, cruza el porcentaje y **completa el circuito**.
- **Al pasar el rayo por los números** (ventana de±45° sobre90°), el % se enciende con **glow multicolor**: color de matiz que gira (`HSV` a200°/s) superpuesto al color semántico + bloom por `shadowLayer`; al alejarse el rayo el glow vuelve a0 y queda solo el color base.
- **Selector de3 modos** (feedback: «que quien quiera la antigua pueda tenerla o la nueva»): fila **«Puntos mientras carga»** en Apariencia con botones **Clásico · Nivel · Porcentaje** → preferencia `dots_mode` (0/1/2) con **migración** desde las booleanas previas (`dots_pct_charging`→2, `dots_battery_level`→1), así tu elección anterior se conserva. Clásico = estela F24 original; Nivel =1 punto por25 % (F64 v1); Porcentaje = el nuevo con glow.
- **Verificado en Pixel** (cargando al70%): **Porcentaje** →971 px de color en la zona del % con histograma **rosa560 + morado194 + verdes** = glow arcoíris capturado; **Nivel** →3 encendidos (60/80/100°) +1 apagado (120°) = `techo(70/25)=3` ✓; **Clásico** → hash de la zona del ring distinto entre dos capturas2 s separadas = estela en movimiento ✓; vuelta a **Porcentaje** y `dots_mode=2` como estado final. Capturas `06_modo_porcentaje.png` … `11_clasico_b.png`.

### F66 — % +45 %, glow blanco y línea del ring completa (feedback del usuario)

- **Tamaño**: `0,19375 → 0,281` del radio (**+45 %** sobre la versión anterior). Verificado: la franja alta del texto (y197-203) recoge83 px coloreados en F66 vs89 en F65 — y la zona completa pasa de971 px (con arcoíris) a **1528 px de color base solo** (≈2× de área = +45 % de escala ✓).
- **Glow blanco**: se elimina el arcoíris («que los colores no cambian») — el % conserva su color semántico y al cruzar el rayo recibe solo **bloom blanco** (`shadowLayer` + capa blanca al80 %). Verificado: **348-354 px blancos** en las capturas donde el rayo pasa, con la base de color intacta (1390-1528 px).
- **La línea que rodeaba el ring**: en esta fase se había hecho círculo completo, pero el feedback del usuario fue «el ring debe ser igual que antes, no un aro completo» → **revertido**: la pista vuelve a su `arcSweep` original con el hueco (igual que siempre) y sin `strokeCap` añadido (que además afectaba a las pistas de las burbujas). Verificado con captura en modo Nivel: luminancia **0** en el centro del hueco a90° (antes82 con la línea cruzando).
- Estado final: `dots_mode=2` (Porcentaje). Capturas `12_glow_1..3.png`, `13_linea_completa.png`, `16_hueco_restaurado.png` en `evidencias/F64_20261217/`.

### F67 — Dos niveles de ajuste del porcentaje (solo modo Porcentaje)

- Feedback: «para el porcentaje y solo para el porcentaje, diseña dos niveles que permitan cambiar el tamaño y la posición vertical si el usuario lo elige».
- **Fila «Tamaño del porcentaje»** (slider `pct_text_size`, rango **15–40 %** del radio, base **28,1 %**) y **fila «Altura del porcentaje»** (slider `pct_text_pos`, rango **55–100 %** de `arcR`, base **86 %**, «mayor = más abajo»), ambas en Apariencia justo debajo del selector «Puntos mientras carga».
- **Solo en modo Porcentaje**: el bloque de sliders se **oculta automáticamente** al elegir Clásico/Nivel (`syncPctControls` dentro de `refreshDotsMode`) — «solo para el porcentaje».
- Se aplican en vivo (`onSettingsChanged` + `refreshPreview`) y se propagan en los tres puntos (`RingView.pctTextSize/pctTextPos` en `refreshPreview`, `createRingView` y `applyRingSize`).
- **Verificado en Pixel** (cargando al87 %): subiendo tamaño a máximo → **+26 % de px** en las filas del texto (mismo texto, más denso = escala mayor ✓); moviendo la altura de `1,00` a `0,55` → el texto **sube** (termina en la fila211 en vez de223 ✓); visibilidad **False en Clásico / True en Porcentaje** ✓; preferencias leídas del `shared_prefs` en cada paso (`0,4`/`1,0`/`0,55`) y **restauradas a la base** (`0,2825`/`0,8695` ≈ `0,281`/`0,86`). Capturas `17_pct_base.png`, `18_pct_min_pos.png`, `19_pct_max_pos.png` + script `F67_sliders.ps1`.

### F68 — Vuelve el rayo viajero (se había perdido en F65) + glow suave en el %

- Feedback: «recuerdas que antes había un rayo que pasaba por el medio del aro y cuando llegaba a los puntos estos se iluminaban de colores? Vuelve a agregarlo; para el modo porcentaje, cuando llegue al porcentaje este se iluminará con el glow blanco despacio y suave al entrar por un lado y el rayo saldrá por el otro».
- **Diagnóstico**: en F65 el dibujo del segmento viajero se eliminó del bloque de carga y solo se dejó un comentario — **el rayo dejó de dibujarse en todos los modos** (Clásico, Nivel y Porcentaje). Se **restaura** con su aspecto original (segmento blanco de20°, alpha0,55, vuelta cada3,24 s).
- **Dibujado el ÚLTIMO** de la pista (tras el porcentaje y los puntos): entra por un lado de los números, los atraviesa y sale por el otro; en Clásico/Nivel vuelve a encender los puntos con su estela de colores F24 (código no tocado).
- **Glow suave y despacio** (solo modo Porcentaje): envolvente **smoothstep** centrada en el cruce (±45° = ~0,8 s de subida y0,8 s de bajada) sobre el centro del segmento — el % se enciende en blanco gradualmente al entrar por un lado y se apaga al salir, sin golpes de brillo (antes era una potencia cuadrada más seca, y el cálculo de fase tenía un desfase de10° ajeno al rayo dibujado: ahora fase y rayo usan la misma fórmula).
- **Verificado en Pixel** (cargando al96 %, modo Porcentaje): ráfaga de8 capturas — el **pico de brillo barre el ring** (108°→171°→270°→0°→108°→213°→303°→33° = el rayo en movimiento ✓) y en el fotograma en que cruza el porcentaje (@108°) la zona del texto salta de0 a **326 px blancos** (glow encendido) y vuelve a0 al salir ✓. Capturas `20_rayo_1..6.png`, `21_burst_1..8.png`.

### F69 — El % se "come" el rayo (feedback del usuario)

- Feedback: «en el porcentaje, cuando el rayo llegue al número añade una animación como que el % consume el rayo y luego sale del otro lado sin que se vea por atrás del porcentaje».
- **Ventana angular dinámica del %** (`pctWinStart/pctWinEnd`): los extremos del texto medidos con `measureText` proyectados desde el centro (`atan2(dY, tw2)` ±3°) — se recalculan solos si cambian el tamaño (F67) o la altura, o el número de dígitos.
- **El rayo ya no cruza nunca por detrás de los números** (solo en modo Porcentaje): al entrar por un lado **se encoge** dibujando solo la parte anterior a la ventana (se «va comiendo»), **desaparece** mientras el % lo traga y **vuelve a aparecer por el otro lado** con la parte que sobresale — en Clásico/Nivel el rayo sigue cruzando completo como siempre.
- **Glow por fases** (smoothstep en ambos bordes): sube despacio mientras el % consume el rayo → **se mantiene al máximo** mientras lo traga → baja al salir por el otro extremo (~0,4 s de subida, ~0,36 s de bajada a la vuelta de3,24 s).
- **Verificado en Pixel** (cargando al100 %, altura al mínimo para separar el texto de la pista): ráfaga de12 capturas —
  - rayo **visible** (17-21 px blancos en el anillo) solo en ángulos **fuera** de la ventana (192°→270°→348°…);
  - al llegar al %: **1 px de esquirla en el borde** (encogiéndose) con glow naciente (10 px);
  - tragado: **0 px en el anillo** con el % a **628 px blancos** (nada visible por detrás ✓);
  - reaparece por el otro lado y el glow baja a0. Restaurados `pct_text_pos=0,8695`, `pct_text_size=0,2825`. Capturas `22_consume_1..12.png`.

### F70 — El % ya no se corta a la máxima altura (feedback del usuario)

- Feedback: «si llevo el toggle de altura de porcentaje a máximo el porcentaje se corta».
- **Diagnóstico**: la ventana del overlay media `105×105` (frame `[896,118]-[1001,223]`, verificado con `dumpsys window`) y a `pct_text_pos=1,0` la línea base del texto caía en la **229** → **6 px de dígitos cortados** por el borde del canvas. No se puede agrandar la ventana a lo bruto: es *touchable* cuando los gestos del ring están activos (un hueco invisible se comería los toques).
- **Solución**: `RingView.pctExtraPx()` reserva debajo del ring el **peor caso** posible (posición1,0 × tamaño0,40) **+ el bloom del glow + margen** ≈ **30 px**, solo en **modo Porcentaje y mientras carga**; la ventana crece hacia abajo (anclada arriba) con el hueco transparente. `onMeasure` lo suma, el setter de `dotsMode` hace `requestLayout()` y `update()` re-mide al **empezar/parar de cargar**. Además, **clamp de seguridad**: la línea base nunca supera el borde inferior (`min(base, height)`). `applyRingPosition` (clamp `maxY`) y la `y` de la tarjeta de mensaje consideran el hueco.
- **Verificado en Pixel** (cargando al100 %): ventana **105 → 135 px** en Porcentaje ✓; con el slider de altura a **máximo (1,0)** el texto llega a la fila **227** con frame inferior en **253** (antes: corte en223) ✓; al pasar a **Clásico** la ventana vuelve a **105** y a Porcentaje otra vez a **135** ✓ (re-medido en vivo). Preferencias restauradas (`pos=0,8695`, `size=0,2825`, `dots_mode=2`). Captura `23_altura_max.png`.

### F71 — Se elimina el % del destello al conectar/desconectar el cargador

- Feedback: «debajo del rayo aparece, cuando conectas el cargador y cuando lo desconectas, el porcentaje — quítalo, solo debe quedar el que acabamos de diseñar».
- **Qué era**: el sistema F30 de «Momentos especiales» — `triggerGlance("charging", "N%")` al enchufar, `("full","100%")` al llegar al100 % y `("low","N%")` al desconectar con ≤20 %, que dibujaba un rayo + **texto blanco centrado debajo** (`cy + dp(10)`, filas189-204) durante2,6 s, **encima/duplicado** con el % del modo Porcentaje (F64-F70).
- **Eliminado del todo**: los tres disparadores en `publish()` (+ campos `prevChargingSvc/prevPctSvc`), la fila **«Momentos especiales»** de Ajustes, sus strings ES/EN y `glanceMoments/setGlanceMoments/KEY_GLANCE_MOMENTS` de `RingSettings` — **cero referencias residuales** (grep). Los demás vistazos (hora, alarma, clima, cuenta atrás «¡Listo!», canción) **no se tocan**.
- **Verificado en Pixel** con captura **antes/después** de la misma transición (conectar → `dumpsys battery set status`): la recorta central `c_antes.png` muestra **DOS «100%» apilados** (blanco del destello + nuestro azul) y `c_despues.png` **solo el nuestro** ✓; caja central y189-204: **392 px → 70 px** (solo queda la base del rayo central) mientras el % de los puntos sigue vivo (**556 px** coloreados). Capturas `24_glance_antes.png`, `25_glance_despues.png`, `26_noglance_1..4.png`, recortes `c_antes.png`/`c_despues.png`.

### F72 — Paquetes de iconos elegibles en el menú (Sets 1 y 2 del usuario)

- Feedback: «en la carpeta Iconos hay dos carpetas Set 1 y Set 2 … me gustaría que estén disponibles en la app, o sea que el usuario pueda elegir … (solo el menú de configuración)».
- **Origen**: `Iconos/Set 1.zip` = **«Aurora Eclipse 5.0»** (27 iconos ×2: SVG + VectorDrawable, tokens Celestial, `UI_4.md`) y `Iconos/Set 2.zip` = **«Aurora Ring»** (27 iconos ×2 + `AuroraSwitch.kt`/`AuroraThumbDrawable.kt` + preview HTML). Extraídos a carpetas; **solo se integran las variantes mono** (las glow, de cian fijo, quedan en `Iconos/` por si se quieren ofrecer luego).
- **Análisis previo**: `minSdk 31` → VectorDrawable nativo; pathData con arcos `A` soportados; **0 conflictos** de nombres (127 nuevos); `android:tint="?attr/colorControlNormal"` eliminado de las copias de Set 2 para no apagar los glow ni pelear con el tinte de ImageView; licencia libre (sin LICENSE, generado para el proyecto).
- **Integración**:
  - `res/drawable/`: **27 `ic_eclipse_*`** (Set 1 renombrado) + **27 `ic_aurora_*`** (Set 2) + `MenuIcons.kt` (mapa de27 claves ×2 paquetes con fallback).
  - Preferencia **`icon_pack`** (`aurora` por defecto · `eclipse`) en `RingSettings`.
  - **Fila «Iconos del menú»** arriba en Apariencia: botones **Eclipse · Aurora** + **muestra en vivo de5 iconos** — al tocar, `refreshMenuIcons()` cambia **todo el menú al instante** (hub, secciones, chips, botones), sin reiniciar.
  - Sustitución de emojis por `ImageView` vectorial tintado con el acento del tema: **6 tarjetas del hub** (disco de44 dp), **8 títulos de sección** (18 dp + título en fila), **4 chips** de la vista previa (icono compuesto al inicio del texto) y botones **Demo / Reproducir / Crear tema**; strings ES/EN sin emoji (7 por idioma).
  - Los iconos siguen el acento en `refreshStates` (cambio de tema en vivo).
- **Verificado en Pixel**: build ✓ · **0 crashes** · fila y selector visibles (`Iconos del menú`, Eclipse/Aurora) · **preferencia persiste** (`icon_pack=eclipse` tras tocar, vuelve a `aurora` al final) · **el icono del hub cambia** entre paquetes (hash `8451129f…` → `c70aac28…` en la misma caja) con las diferencias **concentradas en las cajas de icono** (37 % del diff total en3 cajas muestreadas, el resto en el header animado) · sección con icono de47 px ✓ · **6 chips/botones sin emoji** y **0 nodos con emoji** en la pantalla · capturas `27_pack_aurora.png`, `29_pack_eclipse_hub.png`, `30_selector_iconos.png`, `31_chips_iconos.png`.

### F73 — Sliders y switch Aurora en el menú de configuración

- Aprobado en el plan de F72: «aplicar `aurora_slider_track/thumb` en `tintSeekBar` y `aurora_switch_*` + `AuroraSwitch`/`AuroraThumbDrawable` en `toggleRow` (con animación y glow), solo en el menú».
- **Componentes portados de Set 2** (package `com.auroranotification.ring`): `AuroraSwitch.kt` (switch auto-dibujado: píldora con degradado, **glow radial** y animación de **200 ms**, variante compacta, estados disabled/pressed, accesibilidad con `className="android.widget.Switch"` por compatibilidad) y `AuroraThumbDrawable.kt` (thumb de **18→22 dp con halo** al arrastrar + extensiones `applyAurora()`/`setAuroraAccent()`).
- **Recursos**: `aurora_slider_track.xml` (layer-list cian→violeta con estados), `aurora_ui_colors.xml` (25 tokens: `aurora_accent`, `aurora_switch_*`…) y `aurora_ui_dimens.xml` (tracks4 dp, thumb18/22, switch44×24…). **No conflictaban** con lo existente (0 definiciones `aurora_*` previas).
- **`tintSeekBar` reescrito**: track Aurora + `AuroraThumbDrawable` (una sola vez por seekbar) y `setAuroraAccent()` en cada refresco → el gradiente **sigue el acento del tema**. Nuevo `seekTouch()` crece el thumb (150 ms) en los4 listeners de arrastre de la app.
- **`toggleRow` reescrito**: `AuroraSwitch` con `check(isOn(), animate=false)` inicial, `onCheckedChange` respetando `syncingSwitches`, fila entera clicable (`sw.check(!sw.checked)`) y tamaño `WRAP_CONTENT` (56×36 dp). Eliminados `applySwitchStyle` y `shadeColor` (sin uso) y el import de `Switch`; `switchProviders` ahora tipado a `AuroraSwitch` y el sync de `refreshStates` usa `sw.check(on, animate=false)`.
- **Verificado en Pixel**: build ✓ · **0 crashes** · `AuroraSwitch` en dump con bounds **147×94 px =56×36 dp** (el viejo era131×78) ✓ · switch **OFF:0 px cyan → ON:4235 px cyan** (degradado + glow) con `ring_show_pct` flipeado y **restaurado** ✓ · track del slider con **gradiente cyan1348 + violeta865 px** y lienzo de38 dp ✓ · drag del slider cambia `ring_glyph_scale` (1,5→1,3→0,5) y **restaurado a1,5** ✓. Capturas `32_aurora_ui_before.png`, `34_switch_off.png`, `35_switch_on.png`.

### F74 — Burbuja de mensajes II: texto, cola, gestos y acciones (feedback del usuario)

- Feedback: elegidas7 mejoras de la lista propuesta — texto dentro de la burbuja · cola de varios remitentes · gestos + auto-cierre configurable · cola/pulso/color de app · acciones en la tarjeta · badge persistente con interruptor («que el usuario elija»); el aviso háptico NO se eligió.
- **Texto en la burbuja**: `drawMsgPanel` dibuja bajo el disco un panel (fondo `#10151F`, borde en color de la app) con **remitente** (color de marca, corte con «…») y **mensaje en2 líneas** con puntos suspensivos — medición manual de líneas (`fitLines`, sin `StaticLayout`: el símbolo `TextPaint` no resolvía en este entorno). `mediaExtraPx` crece +68 dp y `msgHitTest` cubre el panel. Tras ajuste de métrica (pad5 dp, fuentes10,5/10): «Carl… / Hola, / lleg…» a ring de40 dp (el texto completo está en la tarjeta).
- **Cola de remitentes**: `MessageStore` reescrito con **cola de hasta5 hilos** (`Msg` con pkg/título/texto/hora/icono/`Notification`/`key`), mismo emisor actualiza SU hilo y sube al frente; `muted` (set en memoria) para silenciar. El listener pasa `sbn.key` y registra `onCancelNotification`. La tarjeta abre en **lista** («Mensajes recientes»: icono, remitente, texto1 línea, hora por hilo) si hay>1 hilo; tocar una fila → **detalle** con «‹» para volver; si solo queda1 hilo → detalle directo.
- **Gestos**: deslizar **↑ = abrir** (umbral22 dp), **↓ = descartar**, toque = abrir; `msgDownY` + `ACTION_MOVE` consumido. **Cierre automático configurable** (`msg_auto_close_s`:10/30/60 s o «Nunca», default30) en Ajustes → Acciones.
- **Cola/pulso/color**: cola triangular del disco hacia el ring (+12 dp), **destello900 ms** al desplegarse (auto-repinta con `postInvalidateDelayed`), y **color de marca** por paquete (`appColorFor`: WhatsApp #25D366, Telegram #29B9F4, Messages/Samsung azul; si no, acento del tema) aplicado a anillo, badge, cola, borde del panel y remitente.
- **Acciones en la tarjeta**: fila **Leído** (cancela la notificación vía `RingEvents.onCancelNotification` + quita el hilo) · **Copiar** (clipboard + toast) · **Silenciar** (`MessageStore.mute` + cancela; hasta reiniciar) además de Responder/Abrir/✕; tras leer/silenciar vuelve a la lista o cierra.
- **Badge persistente**: al cerrarse la burbuja con no leídos, el punto del slot conserva un **círculo con el contador** (`msgPersist`, solo si la vista previa sigue activa); fila **«Badge de no leídos»** (default ON) en Acciones; `setMessageCount(0)` lo apaga.
- **Ayuda de prueba (solo depuración)**: receiver `DEBUG_PUSH` en el listener (gated por `FLAG_DEBUGGABLE`) que inyecta hilos en `MessageStore` por broadcast — sin disco ni red, inexistente en release.
- **Verificado en Pixel** (0 crashes; prefs sanos al final: `auto_close=30`, `badge=true`, `dots_mode=2`, `icon_pack=default`, `glyph_scale=1.5`):
  - burbuja con panel:974 px de texto, cola blanca255, disco + icono real + badge «1» (recorte visual) ✓; ajuste de métrica tras «Ca…»/«Il…» ✓;
  - **lista de3 hilos** (Carlos/shell, Pedro/Messages, Marta/WA Business con iconos y hora) → fila → **detalle** («‹», cabecera WhatsApp, texto, Abrir) ✓ (verificado por píxeles: los dumps de `uiautomator` **no ven ventanas overlay**);
  - **Leído** → hilo fuera + vuelve a lista ✓ · **Silenciar** → hilo fuera ✓ · **reinyección del paquete silenciado → no vuelve** ✓ · **✕ cierra** ✓;
  - **swipe ↑ abre la tarjeta** (card=37627) ✓ · **swipe ↓ descarta** (panel desaparece + badge) ✓;
  - **auto-cierre10 s**: burbuja visible a los~4 s (panel=1039), **cerrada a los~13 s** (panel=0) con badge OFF → luego ON: badge **estático** (94 px, **0 cambios** entre capturas2,8 s separadas = no es el rayo) ✓;
  - Copiar: fila verificada por Leído/Silenciar (mismo `actRow`); el **toast no se capturó** visualmente (la tarjeta de60 s se cerraba entre comandos) → **prueba manual pendiente**; el destello del pulso tampoco se aisló visualmente (código con auto-repinta).
- Capturas: `36_burbuja_pulso`…`40_burbuja_v2_zoom`, `41_badge_persistente`, `46/47` (lista), `50/51` (detalle), `F74_01..F74_40_*` en `evidencias/F64_20261217/` + scripts `F74_test*.ps1`, `F74_settings.ps1`.

### F75 — El badge se aparta del % mientras carga y vuelve a su punto al desconectar

- Feedback: «el punto se superpone al % de carga; quizás mientras esté cargando quede por debajo del % y cuando el cargador se desconecte tenga una animación de que se mueve a su lugar».
- **Mientras carga** el badge persistente deja su slot (60–120°) y se sitúa **debajo del %**, centrado en90° (`pctPy + glyphHalf + radio +4 dp` — respeta los sliders F67 de tamaño/altura). **Al desconectar se anima de vuelta a su punto** (ValueAnimator650 ms, `DecelerateInterpolator`, `msgBadgeT`0↔1 interpolando posición) y **al reconectar baja otra vez** — animación en ambos sentidos.
- **Espacio en la ventana**: `pctExtraPx()` ahora añade el hueco del badge (peor caso pos1,0 × size0,40) cuando `msgPersist && charging`, además del hueco del % (F70) — la ventana crece/encoge con la carga y con el badge (146 ↔105 px verificados); `setMessageCount(0)` hace `requestLayout` al apagarse. `update()` dispara la animación en el flanco de carga.
- **Ayuda de depuración**: el receiver `DEBUG_PUSH` acepta ahora `posx/posy` (`RingSettings.setPosition`) para reubicar el ring en pruebas.
- **Verificado en Pixel** (0 crashes): cargando → **ventana105×146** + badge a **90 px** en filas231-249 (debajo del %, sin superponerse) ✓; `dumpsys battery set status3` → **ventana105×105** (hueco retirado) + badge **en su slot** (relleno89 px + centro oscuro24 px = dígito) ✓, con **frame intermedio capturado** (filas215-222, a mitad de camino entre234-246 y212-226) ✓; reconectar → **146 + badge abajo otra vez (90 px)** ✓.
- **Incidencia durante las pruebas (F74)**: un toque erróneo aplicó el preset «Favoritah» (size54, glyph1, posición reset) — **restaurado todo**: `ring_size_dp=40.0`, `ring_glyph_scale=1.5`, `ring_pos_x=0.919024` + `ring_pos_y=0.0535` (frame **(896,118) TOP START**, idéntico al original) vía broadcast `posx/posy` tras comprobar que `run-as` no puede reescribir prefs (SELinux). Capturas `F75_01_cargando_badge.png`, `F75_03_slot.png`, `F75_04_vuelve_cargando.png`, `41_anim_mitad.png` + scripts `F75_test.ps1`, `F75_restore.ps1`.

### F76 — Animación del badge más suave y punto sin recortar (feedback del usuario)

- Feedback: «la animación del punto al desconectar que sea suave y orgánica como las demás, no tan rápido y el punto con la notificación se ve cortado un poco».
- **Animación** (`moveBadgeTo`): **650 →1000 ms**, `DecelerateInterpolator` → **`PathInterpolator(0.4,0,0.2,1)`** (el mismo easing orgánico *fast-out-slow-in* del switch Aurora) y **recorrido curvo**: se interpolan **radio y ángulo** (de la posición baja a la del slot siguiendo el arco del ring) en lugar de una recta — el badge se desliza por el anillo. Al terminar hace `requestLayout()` para ajustar la ventana.
- **Punto cortado**: diagnóstico — en el slot de **100°** el borde inferior del badge caía en **106,3 px** contra una ventana de **105** → **1,3 px cortados**. `pctExtraPx()` ahora reserva también el hueco del **slot** (`sin(80°)=0,985`) cuando `msgPersist` aunque **no cargue** (ventana105 → **114**), y durante la animación mantiene el hueco hasta que termina (no debe encoger a mitad de vuelo). Además se encontró y corrigió un **bug de la propia F76**: el hueco «debajo del %» dentro de `msgPersist` quedó sin condicionar a la carga → ventana fantasma de146 sin cargar (`if (status.charging)`).
- **Verificado en Pixel**: sin cargar → **h=114** y **fila224 =84 px visibles** (antes la ventana cortaba en223) ✓; cargando → **h=146** + badge debajo del % (30 px) ✓; al desconectar con captura encadenada → **14 px en filas226-238 a t≈0,3 s** = badge **a mitad de camino** (zona donde solo puede estar él) ✓; final → **h=114** con el badge ya en su slot ✓; **0 crashes**. Capturas `F77_11_slot.png`, `F77_12_abajo.png`, `F77_13_vuelo.png`, `F77_14_final.png` + script `F77_test2.ps1`.

### F77 — La burbuja muestra solo el icono (preview de texto retirado)

- Feedback: «quita el preview del mensaje, solo que salga el icono y que al tocarlo se vea».
- **Retirado**: el panel de texto bajo el disco — `drawMsgPanel()`, `fitLines()`, campos `msgSender/msgBody`, `setMessageText()` (+ su llamada en el servicio), el hit-test del panel y los **+68 dp** de ventana (`mediaExtraPx` vuelve a `dp(10) + ringSizePx`).
- **Se conserva todo lo demás**: la burbuja es el **disco con el icono real de la app + badge + cola + destello** (F63b/F74); **al tocar se abre la tarjeta** con el mensaje completo (lista/detalle, respuestas y acciones F74 intactos); gestos ↑/↓, cierre automático, badge persistente y F75/F76 sin cambios.
- **Verificado en Pixel**: burbuja → **panel bg=0, blancos=0** y **h=266** (antes334 con el panel) ✓; toque → **tarjeta `card=40079`** ✓; ✕ → cerrada (`23520` = fondo de ajustes) ✓; **0 crashes**. Capturas `F77_01_burbuja_sin_panel.png`, `F77_02_tarjeta.png`, `F77_10_burbuja.png`.

### F78 — Aurora Ambient: el anillo se adapta al fondo, se encoge en horizontal y oculta estricto (sello de Aurora Ring)

- Feedback: «que el ring cambie dependiendo del fondo y la aplicación… con fondo blanco o claro el ring debe cambiar a un color contrario y viceversa, ambient debe decidir y adaptar los colores del ring y el tema respetando la selección del usuario… en horizontal una animación donde el anillo consume los puntos y se pone más pequeño… ambient debe ser estricto con las apps elegidas». Se usaron **dos agentes** (investigación web del algoritmo + auditoría del código) como pidió el usuario.
- **Algoritmo** (`AuroraAmbient.kt`, investigado con fuentes WCAG/AOSP/Material):
  - Umbral de fondo oscuro **Y=0,179 (L*=50)** — el midpoint WCAG que usa `ContrastColorUtil` de AOSP (no0,5); ratio **≥3:1** para el anillo (SC1.4.11).
  - **Nunca cambia el matiz del usuario**: `adaptColor()` busca en **LAB** (búsqueda binaria24 pasos, `ColorUtils.colorToLAB/LABToColor/calculateContrast`) el L* más cercano que cumple el ratio, escalando a*,b* (croma ×1,25 en fondo claro para que no se «apague», ×0,92 en oscuro), con **fallback HSL** si el gamut no da.
  - Estabilidad: **EMA τ=300 ms + histeresis ±10 %** sobre muestras ya limitadas a8 s (F39); sin debounce extra (el muestreo es lento) y **caché por color** con clave incluida del tema (se vacía sola al cambiar de tema).
  - En fondo oscuro solo se aclara lo que **no cumple**3:1; los colores translúcidos (tenues por diseño) no se tocan.
- **Medición mejorada (F31)**: el muestreo ** excluye los píxeles del anillo** (máscara anular: interior ≤40 % y exterior ≥57 % del diámetro) → sin bucle de realimentación; gate ampliado a `adaptive || (ambient && color)`.
- **Horizontal**: el `DisplayListener` (F23) ahora se registra también con Ambient → al rotar: los **4 puntos se recogen hacia el centro y se desvanecen** (interpolación `rk=1-shrink` + alpha) y el anillo **escala al55 %** (`canvas.scale`, ValueAnimator700 ms, `PathInterpolator(0.4,0,0.2,1)`), los extras se pliegan, **mensajes/vistazos bloqueados** (`isAmbientShrunk`) y se recalcula la posición (arregla el hueco de bounds del F23 — los metrics pueden llegar en0 a mitad de rotación: guarda + reaplicación a500 ms).
- **Estricto**: condición **única `shouldHide(pkg)`** (antes duplicada en4 sitios) usada en `applyForeground`, `scheduleTick`, `glanceAllowedHere` y **`onEnsureVisible`** (que se salía `hiddenApps`/DND — hueco cerrado); con Ambient, las apps de la lista se ocultan **aunque `auto_hide` esté apagado**. De paso: los toggles `auto_hide` y `adaptar al fondo` ahora disparan `onSettingsChanged` (antes no re-evaluaban).
- **Verificado en Pixel**: fila visible y `aurora_ambient=true` ✓ · fondo **oscuro** → anillo intacto (muestra `0,179` clasificado oscuro) ✓ · fondo **claro** (`cmd uimode night no` + Ajustes) → muestra `0,869` y el trazo **se oscurece** (px oscuros en el anillo `571→886`) ✓ · **horizontal**: ventana en `(2054,84)` (posición recalculada) y **radio28-33 vs51** = encogido ✓, de vuelta a `(896,118)` ✓ · **estricto** con `auto_hide=false`: Play Store → `hide=true … detachWindow ok=true` → anillo fuera; Home → vuelve ✓ · `hide_landscape=true` → ocultado completo (F23 preservado) ✓ · **0 crashes**.
- **Incidencias**: la accesibilidad quedó desactivada por un `am force-stop` de pruebas anteriores (re-activada con `settings put secure enabled_accessibility_services …`); al abrir Ajustes el paquete real es `com.google.android.settings.intelligence` (no está en la lista — hueco de coincidencia exacta conocido, anotado); se añadieron logs `AuroraDbg` (applyForeground/ambientShrink/detach) para diagnóstico. Capturas `F78_01..F78_08_*`, scripts `F78_test*.ps1`.

### F79 — Menú de Aurora Ambient: el usuario elige qué usa y qué no

- Feedback: «crea un menú para ambient así el usuario puede elegir que usar y qué no».
- **`AmbientSettingsActivity`** (nueva, registrada en el manifest, patrón AppPicker con back «‹»):4 filas con **switch Aurora**:
  1. **Activar Aurora Ambient** (maestro `aurora_ambient`) — «las opciones de abajo se aplican solo con este interruptor activado»;
  2. **Adaptar colores al fondo** (`ambient_color`) → gate del algoritmo y del muestreo;
  3. **Encoger en horizontal** (`ambient_shrink`) → gate de la animación de puntos+escala;
  4. **Ocultado estricto de apps** (`ambient_strict`) → gate de `shouldHide`.
  - Cada cambio dispara `onSettingsChanged` → el servicio re-aplica en vivo. Las cuatro claves **default ON**.
- La fila de Personalizar pasó de toggle a **fila de navegación** («Aurora Ambient / Color, horizontal y apps ocultas ›»).
- **Gates re-escritos**: `view.ambientEnabled = master && color`; encogido = `master && shrink && landscape && !hide_landscape`; `shouldHide` usa `autoHide || (master && strict)`; muestreo usa `adaptive || (master && color)`.
- **Verificado en Pixel**: menú abre con las4 filas y **4 switches** ✓ · tocar «Encoger en horizontal» → `ambient_shrink=false→true` persistido ✓ · **gate en horizontal**: log `ambientShrink -> true` + **radio33 sobre fondo negro** (vs51 completo) = encogido controlado desde el menú ✓ · en vertical no encoge (correcto) ✓ · restauración de ajustes: `hide_landscape=true`, `auto_hide=true`, `icon_pack=default(aurora)`, `ring_size_dp=40`, `glyph=1.5`, posición intacta, ambient4×ON · **0 crashes**. Capturas `F79_menu_ambient.png`, `F79_gate_off/on.png`, `F79_shrink_clean.png` + scripts `F79_toggle.ps1`, `F79_restore.ps1`.

### F80 — Sets 3-6 de iconos con sus nombres reales + kit de botones Aurora (feedback del usuario)

- Feedback: «incorporar los Sets 3,4,5 y 6 de iconos a la app y añadir los botones»; tras ver la primera versión: «dentro de los set deben estar sus nombres reales».
- **Análisis de los zips** (extraídos a `Iconos/Set N/`):
  - **Set 3 = «Aurora Ring v2»** (README):141 vectores (variantes `*_anim`/`*_ring` + glow) — se integran solo las27 claves base mono.
  - **Set 4 = «Aurora Origin8.0»** (README.txt):34 iconos (68 SVG +68 VectorDrawable) + **70 componentes UI** (botones/chips heredados de Singularity 7.0).
  - **Set 5 = «Eclipse 5.0»**: **copia BYTE-IDÉNTICA del Set 1** (mismo SHA-256 `603B17EB…`,236 archivos, **0 diferencias**) → **no se duplica** en el selector.
  - **Set 6 = «Aurora Singularity 7.0»**:34 iconos + **70 componentes UI** (origen del kit de botones).
  - Cobertura: los cuatro traen las **27 claves** del catálogo F72 (0 faltantes).
- **Integración**:
  - **81 iconos mono** copiados a `res/drawable/` como `ic_set3_*` / `ic_set4_*` / `ic_set6_*` (27×3; Set 5 descartado por duplicado), con `android:tint="?attr/colorControlNormal"` eliminado de las copias; las variantes **glow quedan en `Iconos/`**.
  - **Kit de botones de Set 6**: `aurora_button_primary/secondary/ghost/danger/icon` (selector + `normal/pressed/disabled` =20 drawables) + `aurora_chip` (+4 estados) — **0 conflictos** con lo existente.
  - `MenuIcons.kt` ampliado a **5 paquetes ×27 claves** (`eclipse`, `aurora`, `set3`, `set4`, `set6`) con `ORDER`/`PACKS` y fallback a Aurora.
  - **Selector con nombres reales en2 filas** (chunked3) en Apariencia → «Iconos del menú»: **Eclipse5.0 · Aurora Ring · Aurora Ring v2** / **Aurora Origin8.0 · Aurora Singularity7.0**; strings ES/EN `icon_pack_*` actualizados (la descripción ya no dice «Eclipse o Aurora»).
  - **`styleKitButton(btn, kind)`** en `MainActivity`: **primary** (degradado cian, texto negro) → botón **Crear tema**; **secondary** (navy + borde cian) → **Reproducir animación** y **Demo completa**; los selectors del kit traen estados pressed/disabled.
- **Verificado en el Xiaomi** (`bab28ac9`, build **release0.3.1-beta** firmado con `aurora-beta.jks`, `install -r` sobre la firma previa = **datos intactos**, versionName0.3.1-beta / lastUpdateTime18/12):
  - **5/5 nombres reales** visibles en las2 filas ✓;
  - tap **Aurora Origin8.0** → el resaltado se mueve y **los5 iconos de muestra cambian** (hash de la zona `0da63047… → 7aa6ce99…`) ✓; tap **Aurora Ring** → vuelve al paquete por defecto ✓ (capturas `12_origin8.png`, `13_restaurado.png`);
  - estilo **secondary**: `navy=106413 + cian=5820 px` en Demo completa ✓; estilo **primary**: `cian=102666` (navy=112) en Crear tema ✓ (captura `15_primary_crear_tema.png`);
  - **0 crashes** en todas las pasadas.
- **Incidencias**:
  - **Set 5 = duplicado exacto del Set 1** (Eclipse5.0): si el usuario quería otro set, falta reenviarlo;
  - MIUI pinta los botones del kit en **MAYÚSCULAS** (`textAllCaps`) → `uiautomator` reporta «SET 4»: regex case-insensitive;
  - el **2º install** limpió la accesibilidad (I-019) → **reactivada** (`settings put secure enabled_accessibility_services …`);
  - el Xiaomi estaba en **horizontal** con auto-rotación → forzado vertical para las pruebas; **`accelerometer_rotation=1` restaurada** al final (el dispositivo queda en landscape físico, como se encontró);
  - en `Iconos/` aparecieron **5 archivos borrados** (banner/ICO/PNG) + los zips sin trackear: **no se tocaron** (limpieza ajena; copias en `backups/_SNAPSHOT_PRE_F6*` y `banner_aurora.png` sigue en `res/drawable-nodpi/`).
- Capturas `evidencias/F80_xiaomi/` (`09_antes`, `11_antes_set3`, `12_origin8`, `13_restaurado`, `15_primary_crear_tema`…) + script `F80_xiaomi_test.ps1` (`evidencias/` está en `.gitignore`).

### F81 — Porcentaje arriba con anillo partido: el número rueda al cargar (feedback del usuario)

- Feedback con imagen de referencia (anillo partido con «16» arriba y arco de nivel rojo): «si el usuario quiere ver el % de batería en el ring se puede poner como está en la imagen, solo el número; si lo eligen, el anillo con una animación suave se parte en2 y aparece el número». Decisiones del usuario: **opt-in en el menú** (si no se elige, todo sigue igual), **siempre visible**, **color semántico** de batería, y al conectar el cargador **el número rueda por el anillo hasta abajo** a su sitio de carga mientras **el aro se come el hueco y vuelve a unirse** (al desconectar, la inversa).
- **Preferencia `pct_top`** (default OFF) + fila **«Porcentaje arriba (anel partido)»** en Apariencia (justo tras los modos de puntos), switch Aurora; aplica al instante (`onSettingsChanged` + `refreshPreview`). **Excluida de presets** (`savePreset`/`applyPreset` no la tocan): la auto-aplicación de presets (widget/escena) pisaba la elección viva del usuario — hallazgo de las pruebas (ver Incidencias).
- **RingView**:
  - **`arcGap()`** (función local): pista, relleno, glow de carga, destello de notificación y halo se dibujan **partidos en el hueco superior**; con la opción OFF `gapHalf=0` → dibujo idéntico al actual (**0 cambios de comportamiento**).
  - **Hueco dinámico**: `gapHalf = max(18°, atan((anchoDelNúmero/2 + stroke +3%·ring) /0,86·arcR)) · pctGap · sweepIn` — el hueco cabe el número con margen y se abre dentro de la animación de aparición.
  - **Número**: solo dígitos, **negrita**, sin símbolo %, centrado a `0,86·arcR` (arriba), tamaño `0,22·ringSize`, color `batteryColor()` semántico + guarda F70 de línea base. Al llegar abajo morfa al tamaño/posición F67 (`pctTextSize`/`pctTextPos`), añade «%» (aparece en `roll>0,75` sin mover los dígitos) y recibe el **glow blanco del rayo** (mismo envolvente smoothstep F69).
  - **Máquina de estados**: `pctGap`/`pctRoll`/`pctNumAlpha` con ValueAnimators `PathInterpolator(0.4,0,0.2,1)` — activar: hueco700ms + número450ms; **flanco de carga en `update()`**: rodada **900ms** por el arco (270°→450° horario, radio morfando a `pctTextPos`) + cierre del hueco550ms; desconectar → inversa. Con `animEnabled=false` (F40) todo instantáneo. `requestLayout` en el setter (la ventana crece con F70/F75).
  - **Sin duplicados**: con `pctTop` activo el % clásico de abajo (dots_mode=2) no se dibuja (mismo sitio/texto), los puntos se ocultan mientras carga y el rayo se «come» la ventana (`bottomPctActive` reutiliza la condición F69).
- **Bug de envoltura de ángulos (capturado en pruebas)**: `arcStart=-210,8` vive en coordenadas negativas mientras el hueco se calculaba en `242°…298°` → `start < g0` siempre cierto → **se dibujaba el arco entero y el corte nunca ocurría** (pese a `gh=27,9°` en logs). Fix: **trasladar el hueco al marco del arco** (`while (g0 < start) g0 +=360°`). Verificado por píxeles: **VACIO en dx−23…+25** (hueco) vs VERDE en dx±33…41 (arco); las cápsulas redondeadas comen ~5px del hueco.
- **Verificado en Xiaomi** (release con `aurora-beta.jks`, **0 crashes**):
  - hashes del anillo: base OFF **`583e92bc`** → ON **`56d2c65b`** → cargando **`4bea083e`** → sin carga **`= ON`** → OFF restaurado **`= base`** (restauración exacta);
  - **OFF = clásico intacto** (arco entero + % de abajo + puntos), **ON sin cargar** = hueco + «84» verde arriba (y «16» **rojo** con nivel16 = réplica de la imagen del usuario), **cargando** = «84%» **abajo en azul con glow del rayo**, anillo unido y ventana crecida `h=148→187` (logs `roll=1.0 ny=133`), **desconectar** → `sync … roll=0.0` de vuelta arriba;
  - capturas/crops en `evidencias/F81/` (`crop_F81_32`, `crop_F81_21`, `state_ring2`, `F81_20_roll`, hashes por zona) + scripts `F81_test.ps1`.
- **Verificado en Pixel** (debug): `pct_top=true` persistido ✓ · **hueco + «96» arriba** en el overlay (crop `crop_F81_px_quadrant`) ✓ · rodada con logs (`sync … anim=true -> roll=0.0` + frames `roll=0,99→0`) ✓ · **0 crashes**.
- **Incidencias**:
  - **DND horario del Pixel (13:00→06:00)**: dentro de la ventana `shouldHide=true` en TODO → el anillo no aparecía (comportamiento correcto, no bug); desactivado «Ocultar por horario» para las pruebas y **queda OFF para que puedas ver la feature** — actívalo cuando quieras.
  - **`setPctTop=false` fantasma en Xiaomi** (8-19s tras activar,2 veces): el culpable más probable era `applyPreset` (presets guardados por builds F81 con `pctTop:false` dentro, auto-aplicados por widget/escena) → **`pctTop` excluido de presets**; queda pendiente una watch-test con stack al reconectar (el comando en background murió con la desconexión).
  - `dumpsys battery unplug` **no cambia el status** en el Xiaomi (deja `UPDATES STOPPED` con status=2) → usar `set status3`; la pantalla se apagaba a mitad de test porque `stayon usb` no aplica sin fuente → timeout forzado (restaurado a60s).
  - `screencap` por `/sdcard` devolvía el **teclado estirado** en el Pixel (buffer stale) → usar **`adb exec-out screencap -p`**; el teclado del buscador tapaba la fila (uiautomator la ve pero el toque iba a Gboard).
- **Pendiente al reconectar Xiaomi**: ~~instalar el build final (fix presets)~~ ✓ **instalado y verificado** (ver despliegue al final de F86); `dumpsys battery reset` ✓ (hecho), timeout60s ✓ (hecho), watch-test del fantasma ✓ (limpio).

### F82 — Sección About Aurora Ring con la identidad EMJ Apps + footer del menú (instrucciones del usuario)

- Feedback: documento `instrucciones_aurora_ring_opencode.md` + zip `Logos/EMJ_Apps_ideas_de_logo.zip` (6 exploraciones + LEEME): sección About con contenido de referencia, crédito **«Designed by EMJ Apps»** al final del menú, logo del creador **sin redibujar**, EMJ Apps como identidad personal (nunca como empresa), textos en inglés de referencia + traducciones, sin enlaces/datos inventados ni cambios de nombre/paquete.
- **Enfoque**: la pantalla About **ya existía** (F16, botón en la categoría Información) → se **actualizó** en lugar de reconstruir (requisito del enunciado): botón + H1 renombrados a **«About Aurora Ring»** (`about_title`, en inglés también en ES según especificación), eslogan nuevo bajo la versión, y **4 cards nuevas delante** de las existentes — Descripción del proyecto, **Creado por EMJ Apps** (con el logo), **Herramientas de IA y agradecimientos** (ChatGPT by OpenAI + OpenCode en negrita con sus usos + nota de atribución) y **Gracias** (firma «EMJ Apps» + «Ideas que se convierten en aplicaciones.» en cursiva). Las secciones F16 (**Serie, Créditos, Privacidad, Licencia, Listo**) **se conservan intactas**.
- **Logo**: elegido por el usuario **01 - Concepto original** (de6; el LEEME pide elegir dirección) → copiado tal cual a `res/drawable-nodpi/emj_apps_logo.png` (1536×1024,1,2 MB, sin recolorear ni recomprimir), `ImageView` con `FIT_CENTER` a150dp de alto dentro de la card de desarrollo (proporción intacta, centrado, aire alrededor) y **`content-desc` = «Logo de EMJ Apps»** para lectores de pantalla. Legible en el tema oscuro de la app (la app no tiene tema claro en menús).
- **Footer**: `TextView` «Designed by EMJ Apps» añadido **dentro de `hubWrap`** tras las6 tarjetas → visible **solo en el menú principal** (se oculta con los submenús), centrado,11sp, `TEXT_SECONDARY` con alpha0,75, padding24/20 de separación — no es botón ni enlace.
- **Localización**:17 strings nuevos en `values/` + `values-en/` (EN = texto de referencia literal; ES = traducción natural conservando Aurora Ring, EMJ Apps, ChatGPT, OpenAI, OpenCode) + `about_title` actualizado en ambos.
- **Verificado en Pixel** (debug, **0 crashes**): footer en `[42,2060][1038,2214]` con captura `01_footer.png` (centrado, sin tapar controles) · About ES completo con captura `04_about_header.png` (encabezado + eslogan + descripción + logo + herramientas) · About **EN** con7/8 textos de referencia en pantalla (el8.º «AI Tools & Acknowledgments» solo fallaba el match por el escape `&amp;` del XML de `uiautomator`; el recurso está correcto) · logo con `content-desc` y bounds902px de ancho ✓ · **back** vuelve a la categoría ✓ · **ES restaurado** tras el test EN (chip «Español») ✓.
- **Incidencias**: el visor de imágenes del entorno quedó atascado mostrando una imagen vieja (verificación de logo por píxeles/`content-desc` + captura final cuando se destrabó); el daemon de adb se reinició a mitad de tests (navegación rehecha).

### F83 — Unificación de la adaptación de fondo + «Ocultar en horizontal» en Ambient + arreglo de la vista previa (feedback del usuario)

- Feedback (3 puntos): «adaptar al fondo y ambient son opciones parecidas y chocan, elimina la adaptar al fondo y mejora ambient pues no funciona bien» · «en posición de control está la opción de ocultar en horizontal, muévela a ambient pues es similar a encoger en horizontal, pero conserva ambas opciones» · «mejora el menú de vista previa en vivo pues los botones se solapan».
- **F83a — Un solo sistema de adaptación (Aurora Ambient)**:
  - **Eliminado «Adaptar al fondo» (F31)**: fila de Apariencia quitada, `adaptive_name/adaptive_desc` fuera de ES/EN, `RingSettings.adaptiveBackground/setAdaptiveBackground` + `KEY_ADAPTIVE_BG` eliminados, **gate de muestreo** = solo `ambient && color` (antes `adaptive || (ambient && color)`), **legacy `lightBg`/blend eliminado de `RingView`** (`adaptColor` = Ambient si está activo, si no color intacto; `setLightBackground` solo alimenta Ambient). Sin los dos sistemas a la vez ya no pueden pelearse.
  - **Diagnóstico del «no funciona bien»**: añadidos logs `AuroraSample: captura solicitada` y `excepcion captura: $e` (antes el catch tragaba todo en silencio — imposible ver por qué dejaba de muestrear). Con ellos se encontró la **causa raíz real: `ambient_color=false`** en el Pixel (preferencia quedada apagada de pruebas anteriores) → el gate cortaba el muestreo y el anillo nunca se adaptaba. **Restaurada a `true` por la UI del menú Ambient** (con `onSettingsChanged` en vivo).
  - **Pipeline verificado con números**: muestras fluyendo `luminance=0.106` (fondo noche) y **`0.907`** (página blanca en Chrome) · con fondo claro el núcleo del trazo del anillo mide `rgb(76,146,190)` vs `chargeColor` base `rgb(56,189,248)` = **trazo oscurecido** ✓ (dirección correcta de adaptación); comparación visual lado a lado pendiente de ojo humano (ver Incidencias).
- **F83b — «Ocultar en horizontal» movido a Aurora Ambient**:
  - Fila **quitada de Posición y control** (verificado: ya no aparece ahí) y **añadida como5.ª opción del menú Ambient** (entre «Encoger en horizontal» y «Ocultado estricto») — **conservada como switch independiente** (no se fusionó con el encogido).
  - **Gate**: `shouldHide` ahora exige `aurora_ambient && hide_landscape && isLandscape` (la fila vive bajo el maestro, como promete su descripción; el maestro default ON ⇒ comportamiento por defecto intacto) y `updateLandscapeListener` se simplifica a `ambientEnabled` (cubre encogido + ocultado).
  - **Prueba end-to-end**: encendido desde la nueva fila (`ring_hide_landscape=true` via switch) → **rotación a horizontal: ventana del anillo DESAPARECE** ✓ → **vuelve al vertical** ✓ → preferencia **restaurada a `false`** (estado previo del Pixel).
- **F83c — Vista previa en vivo sin solapes**:
  - Fila **Normal/Cargando/Baja**: de `WRAP_CONTENT` sin restricción (se desbordaba en pantallas estrechas/fuente grande) a **celdas iguales `weight=1`** (verificado: `Normal` ocupa89-375 = un tercio exacto del contenido) + padding superior10dp.
  - Fila **Música/Saltos/Brújula/Acciones**: `ellipsize=END` (si no cabe, «…» en vez de cortar la letra), padding lateral6→5dp y separación superior10dp. Bounds verificados:4 celdas de214-215px dentro de la tarjeta (89→991), sin desbordes.
- **Verificado en Pixel** (debug, **0 crashes**): «Adaptar al fondo» fuera de Apariencia ✓ · «Ocultar en horizontal» fuera de Posición y control ✓ · menú Ambient con **5 filas** ✓ · muestreo + adaptación activos ✓ · layout de la vista previa sin desbordes ✓ · `cmd uimode` night restaurado a `yes` (estado original), rotación `user_rotation=0` restaurada, `hide_landscape=false` restaurado.
- **Incidencias**:
  - **La captura de pantalla del Pixel quedó defectuosa** a mitad de sesión (devolvía frames viejos o mezclados por ambos caminos — `exec-out` y `/sdcard`) y el visor de imágenes del entorno servía imágenes antiguas → la **comparación visual final de la adaptación queda para ojo humano** (abrir una app blanca y mirar el anillo; los números del pipeline están capturados en `evidencias/F83/`).
  - `am start -S`/force-stop limpia la accesibilidad (I-019) y con `ring_auto_start=false` el overlay **no se relanza solo**: re-activado con `settings put secure enabled_accessibility_services…` + botón «Iniciar ring» (el `am start-foreground-service` desde shell no puede: servicio no exportado).
  - `input keyevent HOME` a veces no navegaba y el intent `VIEW https://…` no abrió Chrome de forma fiable en este entorno; muestras tomadas con Chrome explícito (`com.android.chrome/.ChromeTabbedActivity` como topResumed ✓).
  - Estado preservado: night=yes, rotación vertical, `hide_landscape=false`; corregido (intencionado): `ambient_color=true`.

### F84 — Vista previa en vivo: reorganización y ritmo vertical (feedback del usuario)

- Feedback: «esta parte de la vista previa no está arreglada… todo está muy junto, reorganiza esa sección, dale espaciado y que se vea mejor» (tras F83, que igualó las celdas de las filas pero no tocó el orden ni el aire vertical).
- **Nuevo orden** en la tarjeta (selectores agrupados, después acciones): título → anillo → etiqueta «Tema:…» → **fila de estados** (Normal/Cargando/Baja) → **fila de extras** (Música/Saltos/Brújula/Acciones, movida hacia arriba) → **Reproducir animación** → **Demo completa** → nota al pie. Antes: estados → Reproducir → extras → Demo (selectores mezclados con acciones).
- **Ritmo vertical consistente** con `topMargin` en cada `addView`: etiqueta→estados **16dp** · estados→extras **12dp** · extras→Reproducir **16dp** · Reproducir→Demo **10dp** · Demo→nota **12dp**; padding de la tarjeta14→**18/16**. Sin contenedores ni decoración extra (mismo lenguaje visual).
- **Verificado en Pixel** (debug, **0 crashes**): jerarquía con los gaps exactos (42/31/42/26/31 px ≈16/12/16/10/12 dp) y bounds de las filas (estados y1146-1209, extras y1240-1323, Reproducir y1365-1491, Demo y1517-1643) · **prueba táctil**: tocar «Reproducir» en la posición de la jerarquía arrancó la animación (23 píxeles cambiaron en el anillo) → posiciones reales · el orden del código (`addView`: simRow327 → chipRow330 → Reproducir333 → Demo343 → nota353) coincide.
- **Incidencia**: la captura de pantalla del Pixel sigue devolviendo **frames viejos/mezclados** (bug crónico de la sesión — `screencap` y `exec-out`): las capturas mostraban el orden viejo pese a que la jerarquía y el código daban el nuevo; la verdad se estableció con jerarquía + prueba táctil. Workaround para destrabar la pantalla: **rotar el dispositivo** (ida y vuelta) — tras instalar conviene hacerlo una vez.

### F85 — Slider de posición horizontal para el porcentaje (feedback del usuario)

- Feedback: «en la parte del porcentaje añade un slider para horizontal también» (junto a Tamaño y Altura, en el bloque que solo aparece en el modo Porcentaje).
- **Preferencia `pct_text_x`** (default **0** = centrado, rango **-0,30..0,30** de arcR) + **slider «Posición horizontal del porcentaje»** (tercer `pctSlider` del bloque `pctControls`, tras Tamaño y Altura, con la misma visibilidad sincronizada `syncPctControls` — solo en modo Porcentaje). Valor en pantalla: «Horizontal: % (0 = centro)».
- **Aplicación en `RingView`**:
  - `%` clásico (dots_mode=2): `pctCx = c + arcR·pctTextX` — tanto la base como el glow blanco F66/F69 se desplazan juntos.
  - **Número F81** (anel partido): el offset se aplica **solo al asentarse abajo** (`+ arcR·pctTextX·roll`) — arriba sigue centrado en su hueco (el hueco no se mueve) y durante la rodada el valor morfa de0 al offset.
  - Propagación en los3 puntos de aplicación: `RingOverlayService` (create + applyRingSize) y la vista previa de MainActivity.
- **Verificado en Pixel** (debug, **0 crashes**):
  - Slider localizado por título (el selector por índice fallaba con scroll distinto — un tap erróneo llegó a tocar «Altura»); taps: extremo derecho → `pct_text_x=0.3` ✓, centro → `0.0` ✓ (persistido vía `run-as`).
  - **Render**: con la preview en modo Cargando, centroide azul del % = **x552.7 con +0,30** vs **x531,4 con0** → **desplazamiento de +21,3 px a la derecha** ✓ (magnitud≈0,3·arcR).
  - Restauraciones tras la prueba: `pct_text_pos` a **0,8695 («87%»)** — un tap con bounds de scroll viejo lo había movido a0,775 y se corrigió con drag desde el thumb — y `pct_text_x` a **0**.
- **Incidencias**: en el modo Cargando la etiqueta de la preview cambia a «Simulación: cargando · Aurora» (no «Tema:…») — el localizador de la medición debía aceptar ambos; los chips con emoji («⚡ Cargando») requieren match contains; `input tap` sobre un track del SeekBar a la izquierda del thumb a veces no registra (el drag desde el thumb sí).

### F86 — Reubicar: mapeo por centro, rango hasta la barra de estado, coordenadas en el mockup y sliders X/Y (feedback del usuario)

- Feedback (2 mensajes): «al reubicar el ring queda muy abajo, revisa y añade coordenadas al mockup del móvil y añade dos sliders para poder mover con ellos también los ejes X, Y» · «la Position Y queda muy abajo, quiero poder llevarlo hasta el borde de la barra de notificaciones». También: el usuario descartó **Set5** (no se usará).
- **Causa raíz de «queda muy abajo»** (doble):
  1. **Esquina vs centro**: el mockup colocaba el PUNTO como centro de la fracción, pero `applyRingPosition` mapeaba la **esquina superior** de la ventana (`relY·maxY`) → el ring quedaba hasta **0,45·tamaño (≈70px) más abajo** del punto (y≈70px a la izquierda en el extremo derecho).
  2. **Tope superior**: `coerceIn(topInset +4dp, …)` impedía subir más allá de ~frame y=215 (≈107px por debajo del borde de la barra).
- **Fix1 — mapeo por CENTRO** en `applyRingPosition`: `x = relX·W − R/2`, `y = relY·H − R/2` (misma convención que el punto del mockup) — verificado exacto: Y=50% → `mAttrs y=1111` (=0,5·2340−59) y en la posición del usuario (0,89/0,08) → `frame [902,236]` (=0,89·1080−59=902 ✓,0,08·2340−59+108=236 ✓ — el +108 es el parent-frame que arranca bajo la barra).
- **Fix2 — rango hasta el borde de la barra**: el tope pasa a **`coerceIn(0, maxY)`** → con Y al mínimo el `params.y=0` y el `frame y0=108` = **exactamente el borde inferior de la barra de estado** (el tope viejo era≈215 → **107px de recorrido ganados**). La posición **por defecto sin guardar** (sin `posX/posY`) sigue usando la zona segura `topInset+4dp` — solo cambia la posición elegida por el usuario.
- **Fix3 — mockup WYSIWYG**: `ReubicarMapView` aplica los **mismos clamps** (`clampX/clampY` con las métricas reales + `onPosChanged` desde `onDraw`), de modo que el punto nunca se muestra donde el ring no puede llegar.
- **Fix4 — coordenadas en el mockup**: etiqueta dibujada junto al punto («X:89% · Y:8%») con fondo semitransparente, en vivo mientras se arrastra/sliders, más `contentDescription` del contenido para lectores de pantalla.
- **Fix5 — dos sliders X/Y** debajo del mockup (SeekBar con el estilo Aurora `aurora_slider_track` + thumb): guardan `posX/posY` en vivo, **muestran el ring real moviéndose** (`onSettingsChanged` + `onRingVisibility(true)`), sincronizan con el arrastre del punto (guard `syncingSliders` contra bucles) y muestran el toast al soltar.
- **Fix6 — `ScrollView`**: con los2 sliders nuevos, «Restablecer»/«Listo» se salían de pantalla (la raíz no scrolleaba) → `setContentView(ScrollView{addView(root)})`. Verificado: «Listo visible: True» tras scroll.
- **Verificado en Pixel** (debug, **0 crashes**): coordenadas en el mockup (`content-desc="X:81% · Y:7%"` + píldora dibujada) ✓ · sliders X/Y presentes y funcionales (tap → `pct` cambia: Y=50%→0.5 ✓; drag →0.08 ✓) · **rango superior**: Y mínimo → `frame y0=108` = borde de la barra (antes≈215) ✓ · **mapeo por centro exacto** en dos puntos (1111 y236/902) ✓ · hint actualizado ES/EN («Arrastra el punto o usa los deslizadores…»).
- **Estado restaurado**: `ring_pos_x=0,89` (arrastre del propio usuario, conservado) y `ring_pos_y=0,08` (su original0,0759, ±10px por el paso entero de los sliders).
- **Incidencias**: Android16 no emite `mFrame=` en `dumpsys window windows` (usar `Frames: … frame=[x,y]` o `mAttrs={ (x,y)`) · los taps en el extremo izquierdo del SeekBar a veces no registran (el **drag desde el thumb** siempre funciona) · el botón «Reubicar ring» y la actividad comparten texto (verificar apertura por `content-desc`) · el `screencap` del Pixel siguió devolviendo frames viejos en algunos intentos (la jerarquía mandó).
- **Despliegue en Xiaomi (release con `aurora-beta.jks`)**: instalado **F80-F86 de una pasada** (`install -r`, datos intactos, a11y reactivada) y verificado — footer F82 ✓ · «Adaptar al fondo» fuera de Apariencia ✓ · Ambient con5 filas (incluida «Ocultar en horizontal») ✓ · «Ocultar en horizontal» fuera de Posición y control ✓ · **vista previa: `Normal` x93 (celdas iguales) y chips y1445 ENTRE Normal(1412) y Reproducir(1577)** = F83c+F84 resueltos en el dispositivo de la queja original (captura `evidencias/F87_xiaomi/02_preview_crop.png`; el cuarto chip sale `Accion…` con elipsis en vez de cortarse) · slider F85 presente ✓ · Reubicar F86 con coordenadas +2 sliders + scroll ✓ · **`ambient_color=ON`** aquí (no como en el Pixel) · **0 crashes** · batería restaurada (`status=2` real). **Incidente**: con el Xiaomi **cargando**, `uiautomator dump` falla con *could not get idle state* (el bucle de animación de carga repinta cada50ms y nunca llega a idle) → para medir: `dumpsys battery set status3` y restaurar con `dumpsys battery reset` después.

### F87 — Página GitHub Pages al día: iconos propios, novedades 0.3.1, mockup con la misma animación, EMJ y contadores (preparada, SIN publicar)

- Pedido del usuario: «prepara el Page que subimos a GitHub… usa los iconos que creamos, añade una lista con los cambios que hicimos, una vista previa con la misma animación para que los usuarios puedan ver lo que hace el ring, el logo de EMJ APPS y la información pertinente, además un contador de visitas y uno de descargas». La release es para mañana: **todo queda preparado y commiteado localmente, sin push** (publicar solo con autorización explícita).
- **Reparación / actualización**:
  - Versión en toda la página: `v0.3.0-beta · First light over the horizon` → **`v0.3.1-beta · Colors painting the morning`** (hero y sección beta; textos ES/EN en `i18n.js`).
  - Botón «Descargar APK»: del tag concreto `v0.3.0-beta` (dejaría apuntando a la release vieja) → **`/releases/latest`**; «Descargas» del footer → `/releases`.
  - Verificado: **0 errores de consola, 0 imágenes rotas**, ES/EN completos (todas las claves nuevas traducidas; el `?lang=es` se pierde en `file://` pero en GitHub Pages funciona — se probó con el botón ES).
- **Iconos propios en las tarjetas** (nuestros Sets, en vez de emojis): las8 tarjetas de características usan `img/icons/ic_aurora_*.svg` (`charging`, `glance`, `theme`, `animations`, `actions`, `privacy`, `check`, `brightness`) + tira de10 iconos en la sección de novedades. **15 web-SVG** copiados a `docs/img/icons/` (trazo `currentColor` + glow; copia para la web — las fuentes en `Iconos/` intactas). Galería de elección: `evidencias/page_gallery.png`.
- **Lista de cambios («Novedades de la 0.3.1»)**: sección nueva con4 columnas — *Nuevos sets de iconos* (F80, con tira de muestra), *Tu batería, a tu manera* (F81/F85/F86), *Ajustes más claros* (F82/F83/F84), *Corregido* (presets vs %, desborde al girar, chips MIUI) — claves `n31_*` ES/EN; la sección0.3.0 se conserva como archivo.
- **Vista previa con la misma animación**: nuevo **mockup de móvil** (`.phone`: pantalla con wallpaper aurora, barra de estado, reloj grande, fecha y dock) con `#phoneCanvas` en la parte superior — `ring.js` reescrito para dibujar en **todos los `canvas.aurora-ring`** (hero + móvil) sincronizados: mismo estilo y tema, mismas fórmulas de RingView (parámetros por estilo intactos; el `transY` de «desliza» ahora se calcula con el tamaño de cada lienzo, y el drop-shadow del tema se aplica a ambos lienzos).
- **EMJ Apps en el footer**: bloque con `img/emj_logo.png` (600×400, redimensionado del original **sin redibujar**), «Creado por EMJ Apps» + descripción (ES/EN) y el footer exacto **`Designed by EMJ Apps`** — cadena literal, sin traducir.
- **Contadores**: visitas con **badge externo `visitor-badge.laobi.icu`** (SVG, sin registro, se incrementa por cada carga) y descargas con la **API pública de GitHub Releases** (`docs/stats.js` suma `download_count` de los assets de todos los releases → **35** al momento; fallback `…` si no hay red). Ambos en píldoras en el footer.
- **Verificado** con Edge headless (captura completa `evidencias/page_full.png` + `page_slice0-3.png`; el `screenshot` del navegador en vivo devolvió frames viejos — mismo síntoma que el `screencap` del Pixel): hero0.3.1 con verso nuevo ✓ · tarjetas con iconos propios ✓ · «What's new in 0.3.1» con tira de iconos ✓ · **mockup con el ring animándose sobre la pantalla** ✓ · footer con `Visits` (badge) + `Downloads 35` ✓ · bloque EMJ con logo y frase exacta ✓ · en el navegador:2 canvases,8 `card-ico`, claves ES y EN aplicadas, **0 errores**.
- **Pendiente**: push a `origin/main` cuando el usuario lo autorice (junto con la release de mañana).

## Adenda F30 — Modo vistazo: hora/alarma, clima, momentos especiales y cuenta atrás

Feedback del usuario (tipo «de un vistazo» de Google, con flashes de 2–3 s cada 1–2 h). Elegidos: hora/alarma, clima, momentos y cuenta atrás (no calendario).

- **Sistema de destellos en el ring** (`CenterContent.Glance`): contenido transitorio que se impone al centro durante 2,6 s y revierte con morph al contenido normal. Prioridad del centro: notificación > cuenta atrás > rayo (carga) > música > Wi‑Fi/red; el destello manda sobre todos salvo notificación (no se pisa si ya hay uno activo).
- **Hora / alarma**: cada intervalo (1 h por defecto, selector 1–2 h) el centro muestra la hora actual o la próxima alarma (broadcast pegajoso `NEXT_ALARM`), alternando en la rotación programada (tick de 60 s del servicio, solo si la vista está visible y no lo cubre ninguna condición de ocultado).
- **Clima** (☁️): módulo **opcional apagado por defecto** con `INTERNET` + ubicación **solo al activarlo** (Open-Meteo, sin clave; caché en preferencias, refresco >50 min). Glifos por código WMO: sol, nube+sol, nube, niebla, lluvia, nieve, tormenta (rayo). Verificado: descarga real **23,4 °C código 0** y destello ☀️☁️ «23°» capturado en el ring. La promesa «sin Internet» sigue intacta para quien no lo active (se avisa en la propia fila).
- **Momentos especiales**: destellos al **conectar el cargador** (⚡+%), al llegar al **100%** (arco completo + «100%») y con **batería baja ≤20%** (rayo del ⚡ en rojo + %) — detectados por flancos en `publish()`. Verificado el de 100% en el Pixel (simulación `dumpsys battery`); el de baja quedó tapado por el destello anterior en la misma ráfaga (no se apilan).
- **Cuenta atrás**: duración elegida (1/5/10/15 min), iniciable desde la sección o con el **tercer botón ⏱ del panel de acciones rápidas** (panel ampliado a 196 dp, 3 botones); se ve en el centro (`m:ss`) actualizándose cada 250 ms y al terminar hace destello «✓ ¡Listo!» + háptica. Verificado: «0:57» corriendo en el centro.
- **UI**: nueva sección «De un vistazo» en los ajustes (toggles por función, intervalo 1–2 h, duración del temporizador, botón de inicio). Todo ello sin tocar el ring habitual.
- **Verificado en el Pixel** cargando por USB: halo apenas perceptible alrededor del arco azul, rayo central y puntos encendiéndose en secuencia (ráfaga `70_glow_sutil_*`).

## Adenda F27 — Adiós píldora horizontal: gota siempre, arriba del todo, icono dentro del círculo

Feedback del usuario tras ver F25/F26 en el Pixel:

- **Fuera la isla horizontal**: el estado compacto ya no dibuja la píldora (ni siquiera en centro); la isla es **siempre la gota vertical** saliendo del módulo de cámara. La tarjeta expandida se mantiene (mantener pulsado).
- **Arriba del todo**: en modo «En la barra» la ventana va a **y=0** y el círculo de la gota se centra a 17 dp del borde superior, alineado con el recorte real — la gota *sale* del módulo en vez de quedar debajo de la barra. (En «Debajo de la barra» cuelga justo bajo los insets.)
- **Sin puntos**: eliminada la fila de puntos de colores del cuerpo de la gota (la animación de carga queda en el mini-arco con glow + segmento viajero + rayo dentro del círculo; el % solo si está activado).
- **Sin burbuja separada**: eliminada la burbuja minimal; el icono de notificación cambia **dentro del círculo** como en el ring, con la misma prioridad: *notificación > rayo (carga) > nota (música) > etiqueta de red > lente*. La gota solo se extiende al cargar (para ver la animación), con el cuerpo acortado (18→48 dp).
- **Verificado en el Pixel**: gota centrada arriba del todo con el ⚡ azul dentro del círculo y el segmento en marcha; notificación de prueba (`cmd notification post`) mostrada **dentro** del círculo sobre el arco de carga; expandida/colapsada siguen funcionando. Capturas `60`–`61`.

## Adenda F26 — Isla especial Android: anclaje a la cámara, sin Wi‑Fi, gota lateral y menú en Reubicar

- **Prompt entregado al usuario** para generar el SVG con ChatGPT (tres teléfonos, gota en centro/derecha/izquierda, grupos `pos-center/right/left`). El ZIP recibido (`Island/aurora_svgs.zip`) se convirtió a vector drawable de Android (`res/drawable/island_positions.xml`, mismos ids de grupo); los SVG originales quedan en `Island/svgs/`.
- **Nueva sección «Dynamic Island» en Reubicar** (solo para la isla): el SVG de las tres posiciones + botones **Centro / Derecha / Izquierda** (persistido como `ring_island_campos`). La pantalla pasó a scrollable para alojarla.
- **Anclaje real a la cámara**: en posición «En la barra», el centro de la isla sigue el rectángulo del `DisplayCutout` si existe; si el usuario elige Derecha/Izquierda, se ancla a la fracción de pantalla correspondiente (92% / 8%) con la Y del recorte. La vista recibe `holeLocalX` (centro local del agujero) para dibujar alrededor de él, con corrección tras el primer layout (`view.post { applyIslandPosition() }`).
- **Sin icono Wi‑Fi** en la isla (la barra del sistema ya lo muestra): trailing vacío en Wi‑Fi sin música; en expandida «Wi‑Fi» pasa a «Conectado».
- **Modo gota (cámaras laterales)**: silueta única de lágrima que cuelga del módulo — círculo sobre la lente con mini-arco de batería + **rayo dentro del círculo** mientras carga, y cuerpo vertical que solo se extiende lo necesario al cargar (puntos de colores secuenciales + % opcional) o sonar música (nota). La ventana mide 64 dp en reposo y crece al expandirse (fix de la zona táctil transparente de F23).
- **Animación de carga en la isla** (como el ring): glow azul pulsante + segmento viajero blanco sobre el mini-arco; el bucle de repintado de la vista corre también cargando.
- **Verificado en el Pixel**: sección en Reubicar con el SVG real y los 3 botones; gota a la **derecha** (frame x=573 anclado al 92%) y a la **izquierda** (frame x=0) con rayo/puntos visibles; vuelta a **Centro** restaurada (píldora centrada sobre la cámara). Capturas `50`–`54`.
