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
| Revisión estática (medida de ventana, paso de toques fuera de la píldora, ciclo de vida attach/detach, cambio de modo en vivo, callbacks) | ✅ realizada |
| **En dispositivo** (compacta, expandir con mantener, botones, burbuja, alerta de carga, vuelta a Ring) | ⏳ **Pendiente**: sin dispositivos conectados en el momento de la entrega (`adb devices` vacío, sin emuladores). Se ejecutará en cuanto se conecte el Pixel/Xiaomi; la beta pública publicada **no** se ha tocado (el APK de `beta/` sigue siendo la v0.2.0 de F20). |

## 4. Estado final
- Código completo y compilando; **verificación en dispositivo pendiente de conexión** (declarado explícitamente).
- **Veredicto propuesto: IMPLEMENTADA, verificación en dispositivo pendiente.** Próximo paso sugerido: conectar el Pixel para la batería de pruebas de la isla y, si todo pasa, preparar la siguiente release (`v0.3.0`?) actualizando el asset de la beta o creando una nueva.

## Adenda F22b — El ring reacciona al cargador (feedback del usuario)

- **Cambio de color**: mientras `status.charging`, el arco de batería (y el % si se muestra) pasa del color semántico por nivel a **ámbar de carga** (`#FFB84D`), en el ring y en los mini-arcos de la isla.
- **Centro = rayo**: nuevo contenido `Bolt` en `RingView` con prioridad **Notificación > Rayo > Música > Wi‑Fi/Red** (la notificación sigue mandando); el rayo ámbar pulsa suavemente (escala 0,92–1,0).
- **Animación de carga**: bucle de invalidación a 50 ms **solo mientras carga** (sin coste en reposo) que alimenta: glow ámbar pulsante alrededor del arco + un **segmento brillante que recorre el arco** (26°, vuelta continua).
- Verificado: `:app:assembleDebug` ✅. **Pendiente visual en dispositivo** (misma conexión que la isla): conectar el cargador (o `adb shell dumpsys battery set ac 1`) y comprobar arco ámbar, rayo central y el segmento viajero.
