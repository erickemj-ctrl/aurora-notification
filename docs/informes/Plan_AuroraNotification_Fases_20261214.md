# Plan técnico por fases — Aurora Notification

**Proyecto:** Aurora Notification
**Fecha:** 2026-12-14
**Ruta:** `C:\Users\erick\Desktop\Aurora Notificaciones`
**Documento asociado:** `Informe_AuroraNotification_Investigacion_y_Definicion_20261214.md`

> **ADVERTENCIA DE AUTORIZACIÓN:** este plan NO es una autorización global. Cada fase requiere
> autorización expresa y por escrito del usuario antes de ejecutarse. Ninguna fase se inicia
> automáticamente al terminar la anterior.

---

## F1 — Esqueleto del proyecto y ring base (batería + señal)

- **Objetivo y resultado esperado:** proyecto Android funcional (Kotlin) con un overlay permanente que
  dibuje el ring: arco de batería + 4 puntos de señal. Centro con icono de conectividad (Wi‑Fi / 4G-5G).
- **Dependencias y precondiciones:** autorización expresa; JDK 21 y Android SDK ya instalados; backup
  externo del árbol del proyecto antes de cada sesión de cambios.
- **Archivos/módulos afectados:** todo el árbol del proyecto (creación inicial): `app/`, `gradlew`,
  `settings.gradle`, `AndroidManifest.xml`, servicio de overlay, clases de dibujo del ring.
- **Cambios permitidos:** crear estructura, código del overlay, lectura de batería/Wi‑Fi/señal,
  configuración Gradle. `minSdk 31`, `compileSdk/targetSdk 36`.
- **Cambios prohibidos:** permiso `INTERNET`; acceder a notificaciones; tocar Aurora Music; Git init sin
  autorización; assets de Apple; dependencias no aprobadas.
- **Riesgos:** overlay no visible por permiso no concedido; lectura de señal móvil con permiso restringido.
- **Backup y restauración:** carpeta externa `Aurora Notification\backups\F1_<AAAAMMDD_HHMM>\` con
  estructura relativa y hashes SHA-256; verificación de hashes antes de modificar.
- **Pruebas:** instalación y lanzamiento en Pixel y Xiaomi; captura del ring sobre launcher y sobre una
  app; cambio de red Wi‑Fi → datos para verificar el cambio de icono; carga/descarga para el arco.
- **Evidencias:** capturas, `hashes_antes.txt`, `hashes_despues.txt`, log de instalación, tabla de resultados.
- **Criterios de aceptación:** ring visible y estable en ambos dispositivos; icono de conectividad
  correcto en Wi‑Fi y datos móviles; sin permiso `INTERNET` en el manifiesto.
- **Condiciones de parada:** el overlay no puede mostrarse en un dispositivo tras intentos documentados;
  conflicto con la barra de estado que degrade la experiencia; cualquier necesidad fuera de alcance.

## F2 — Slot contextual: música y notificaciones

- **Objetivo y resultado esperado:** el centro del ring muestre la nota musical durante la reproducción
  y el icono de la app emisora (~4 s) al llegar una notificación, con retorno al estado anterior.
- **Dependencias y precondiciones:** F1 completada y aceptada; permiso de acceso a notificaciones.
- **Archivos/módulos afectados:** servicio `NotificationListenerService`, detección de audio
  (MediaSessionManager/AudioPlaybackCallback), máquina de estados del slot central, ajustes de
  aplicaciones monitorizadas (si procede).
- **Cambios permitidos:** lógica de estado del centro, iconos propios de Wi‑Fi/red/nota/app,
  temporizador de 4 s, descarte de contenido de notificaciones (solo paquete/icono).
- **Cambios prohibidos:** leer, almacenar o registrar contenido de notificaciones; `INTERNET`; acciones
  sobre notificaciones (solo lectura de metadatos); cambios en el ring de F1 salvo ajustes de integración.
- **Riesgos:** duplicidad con notificaciones flotantes del sistema; apps que no expongan icono útil;
  consumo de batería.
- **Backup y restauración:** como F1, carpeta `F2_<fecha>` sin sobrescribir anteriores.
- **Pruebas:** Spotify sonando (nota visible); notificación de WhatsApp (icono 4 s y retorno);
  coincidencia música + notificación (prioridad); apps sin icono claro (fallback).
- **Evidencias:** capturas por caso, logs de eventos, hashes.
- **Criterios de aceptación:** los 4 comportamientos del REQ-002/003/004 verificados en ambos
  dispositivos; cero almacenamiento de contenido de notificaciones (verificable).
- **Condiciones de parada:** detección de audio o notificaciones inestable tras intentos documentados;
  cualquier propuesta de leer contenido de notificaciones (fuera de alcance).

## F3 — Robustez MIUI/HyperOS, pulido y cierre

- **Objetivo y resultado esperado:** supervivencia del servicio en segundo plano en el Xiaomi,
  ajustes de legibilidad (REQ-005), y paquete final open source con licencia.
- **Dependencias y precondiciones:** F2 completada y aceptada.
- **Archivos/módulos afectados:** servicio en primer plano, manejo de reinicio/boot, pantalla de
  ajustes de la app (exención de batería), `LICENSE`, `README.md`, tema visual si ya está decidido.
- **Cambios permitidos:** keep-alive, boot receiver, documentación, licencia, ajustes de estilo del ring.
- **Cambios prohibidos:** nuevas funciones no listadas; publicación en tiendas; cambios de alcance.
- **Riesgos:** MIUI ignore keep-alive; diferencias de comportamiento entre dispositivos.
- **Backup y restauración:** como fases anteriores.
- **Pruebas:** 30 min en segundo plano con pantalla apagada en el Xiaomi (y control en Pixel);
  reinicio del dispositivo; casos extremos de batería/señal; revisión de permisos del manifiesto.
- **Evidencias:** capturas, informe de supervivencia, `SHA256` del APK/AAB si se genera build.
- **Criterios de aceptación:** servicio vivo tras la prueba de 30 min y tras reinicio; legibilidad
  correcta en fallo; manifiesto sin permisos superfluos; licencia y README presentes.
- **Condiciones de parada:** MIUI elimina el servicio de forma incontrolable (reportar y proponer
  alternativas, no ampliar alcance); cualquier exposición de datos personales.

---

## Reglas transversales (todas las fases)
1. Cambiar únicamente lo autorizado en la fase; cambios pequeños y coherentes.
2. Backup externo verificado con SHA-256 antes de tocar archivos; nunca sobrescribir backups.
3. Ejecutar las pruebas indicadas con comandos exactos y cantidades; no informar solo "PASS".
4. Informe final por fase con la estructura de la guía (`Informe_AuroraNotification_F<n>_<AAAAMMDD>.md`).
5. No iniciar la fase siguiente sin autorización expresa.
6. Paradas obligatorias según la guía (alcance ambiguo, backup fallido, riesgo de datos, secretos, etc.).
