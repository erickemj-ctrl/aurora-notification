# Aurora Ring

> 🇬🇧 [English](README.md) | 🇪🇸 Español (esta versión)

**Inspired by iPhone · Designed for Android**

**Ring de estado para Android: batería, señal, música, notificaciones y
vistazos útiles, en un anillo.** Uso personal, código abierto (Apache-2.0).

El ring es un overlay permanente que se dibuja sobre las apps, en la esquina
superior derecha, con:

- **Arco de batería** (241,6°, como la referencia) con color semántico por nivel
  y **animación de carga** azul (pulso, segmento viajero y destello por vuelta).
- **4 puntos de señal móvil** en la abertura inferior (cuántos se encienden = intensidad).
- **Centro contextual** con animación de transformación (crossfade + escala):
  1. **Icono de la app** que notifica (~4 s), p. ej. WhatsApp.
  2. **Rayo** mientras carga.
  3. **Nota musical** mientras hay reproducción activa.
  4. **Wi‑Fi / 4G / 5G** según la conectividad (estado por defecto).
- **De un vistazo**: destellos de hora/alarma, clima (opcional), momentos
  especiales (cargador, 100%, batería baja) y temporizador en el centro.
- **8 animaciones** de entrada/salida y 4 velocidades (hasta súper lenta),
  10 temas + combinaciones aleatorias, Escenas con nombre, gestos opcionales,
  horario "No molestar", ocultado por apps, tile de Ajustes rápidos y 3 widgets.
- **Se adapta al fondo**: oscurece sus colores sobre apps claras.
- **Español e inglés** en toda la app (selector en Información).

🌐 **Web:** https://erickemj-ctrl.github.io/aurora-notification/

☕ **Apoya el proyecto:** https://ko-fi.com/emjapps/donate — Aurora Ring será
siempre gratis (sin funciones de pago ni suscripciones). Si te resulta útil,
puedes invitarme a un café **desde $1**; cualquier aporte cuenta.

## Requisitos

- Android 12 (API 31) o superior.
- Probado en: Pixel 7 Pro y Xiaomi Redmi Note 9 Pro (Android 12, MIUI 14).

## Permisos y por qué

| Permiso | Para qué |
|---|---|
| `SYSTEM_ALERT_WINDOW` | Dibujar el ring sobre otras apps |
| `FOREGROUND_SERVICE` + `SPECIAL_USE` | Mantener el ring vivo en segundo plano |
| `POST_NOTIFICATIONS` | Notificación silenciosa del servicio |
| `READ_PHONE_STATE` / `READ_BASIC_PHONE_STATE` | Intensidad de señal y tipo de red (4G/5G) |
| `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE` | Detectar Wi‑Fi vs datos móviles |
| Acceso a notificaciones | Detectar qué app notifica para mostrar **solo su icono** |
| Accesibilidad | Saber qué app está en primer plano (ocultado) y medir el brillo tras el ring (adaptación). No lee contenido (`canRetrieveWindowContent=false`) |
| `RECEIVE_BOOT_COMPLETED` | Reanudar el ring tras reiniciar el teléfono |
| `CAMERA` (opcional) | Linterna del panel de acciones rápidas |
| `INTERNET` + ubicación (opcional) | Solo si activas el clima (`De un vistazo`); el resto de la app funciona offline |

## Privacidad

- **Sin Internet por defecto**: la app funciona offline. Solo el clima opcional
  usa red (Open-Meteo, sin clave) y ubicación, únicamente si lo activas.
- El contenido de las notificaciones (título, cuerpo) **nunca se lee, no se guarda
  y no sale del proceso**: solo se usa el nombre de paquete para dibujar su icono.
- La captura para medir el brillo del fondo se procesa en memoria y se destruye
  al instante; no se guarda ni se envía.
- Los ajustes se guardan en SharedPreferences privadas de la app.
- Sin analítica, sin cuentas, sin rastreo.

## Notas para MIUI / Xiaomi

- Tras **instalar, actualizar o reiniciar** el teléfono, el permiso "Dibujar
  sobre otras apps" puede resetearse; vuelve a activarlo o el ring no aparecerá.
  La accesibilidad puede desvincularse tras actualizar: confírmala en
  Ajustes → Accesibilidad (la sección Permisos de la app te avisa).
- Si el acceso a notificaciones no surte efecto, cierra y vuelve a abrir la app.
- Conviene permitir el **autoarranque** de la app. Si MIUI bloquea el arranque
  automático tras reiniciar, basta con abrir la app y pulsar "Iniciar ring".

## Instalación

**Desde la release (recomendado para testers):** descarga el APK de la
[última release](https://github.com/erickemj-ctrl/aurora-notification/releases/latest),
permite instalar orígenes desconocidos en tu navegador/gestor, ábrelo y sigue
el asistente de permisos. Si vienes de la 0.2.0-beta, se actualiza conservando
tus ajustes.

**Desde el código:**

1. Compilar: `gradlew :app:assembleRelease` (JDK 21, Android SDK con plataforma 37).
   La firma usa `keystore/keystore.properties` (no versionado).
2. Instalar: `adb install -r app/build/outputs/apk/release/app-release.apk`.
3. Abrir **Aurora Ring**, conceder los permisos y pulsar **Iniciar ring**.

## Estructura del proyecto

```
app/src/main/java/com/auroranotification/ring/
├── MainActivity.kt             # Ajustes (buscador, vista previa, secciones)
├── RingOverlayService.kt       # Servicio en primer plano + fuentes de estado
├── RingView.kt                 # Dibujo del ring, glifos y animaciones
├── RingTheme.kt / RingSettings.kt / RingStatus.kt / RingEvents.kt
├── AuroraNotificationListener.kt  # Listener de notificaciones (solo paquete)
├── ForegroundAppService.kt     # Detección de app en primer plano (accesibilidad)
├── WeatherNow.kt               # Clima opcional (Open-Meteo)
└── BootReceiver.kt             # Reanuda el ring tras el arranque
docs/                           # Página web (GitHub Pages) e informes por fase
beta/                           # Guía del tester, changelog y notas de release
```

## Créditos

- Icono y banner: diseños del autor del proyecto.
- Referencia visual: indicador circular de estado presentado por Apple para el
  iPhone Duo (2026). Implementación y glifos son propios; no se usan assets de Apple.
  Aurora Ring no está afiliado a Apple.

## Licencia

Apache License 2.0 — ver `LICENSE`.
