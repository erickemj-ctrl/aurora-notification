# Aurora Notification

**Status ring para Android inspirado en el indicador circular del iPhone Duo.**
Uso personal, código abierto (Apache-2.0).

El ring es un overlay permanente que se dibuja sobre las apps, en la esquina
superior derecha, con:

- **Arco de batería** (241,6°, como la referencia) con relleno proporcional; verde al cargar.
- **4 puntos de señal móvil** en la abertura inferior (cuántos se encienden = intensidad).
- **Centro contextual** con animación de transformación (crossfade + escala, 280 ms):
  1. **Icono de la app** que notifica (~4 s), p. ej. WhatsApp.
  2. **Nota musical** mientras hay reproducción activa.
  3. **Wi-Fi / 4G / 5G** según la conectividad (estado por defecto).

## Pantallas

- **Onboarding de permisos** con estado en vivo de cada permiso y avisos para MIUI/Xiaomi.
- **Tamaño del ring configurable** (36–80 dp, por defecto 54 dp), en vivo y persistente.

## Requisitos

- Android 12 (API 31) o superior.
- Probado en: Pixel 7 Pro (Android 17) y Xiaomi Redmi Note 9 Pro (Android 12, MIUI 14).

## Permisos y por qué

| Permiso | Para qué |
|---|---|
| `SYSTEM_ALERT_WINDOW` | Dibujar el ring sobre otras apps |
| `FOREGROUND_SERVICE` + `SPECIAL_USE` | Mantener el ring vivo en segundo plano |
| `POST_NOTIFICATIONS` | Notificación silenciosa del servicio |
| `READ_PHONE_STATE` / `READ_BASIC_PHONE_STATE` | Intensidad de señal y tipo de red (4G/5G) |
| `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE` | Detectar Wi-Fi vs datos móviles |
| Acceso a notificaciones | Detectar qué app notifica para mostrar **solo su icono** |
| `RECEIVE_BOOT_COMPLETED` | Reanudar el ring tras reiniciar el teléfono |

## Privacidad

- **Sin permiso `INTERNET`: la app no puede enviar ni recibir datos.**
- El contenido de las notificaciones (título, cuerpo) **nunca se lee, no se guarda
  y no sale del proceso**: solo se usa el nombre de paquete para dibujar su icono.
- Los ajustes se guardan en SharedPreferences privadas de la app.
- Verificado en dispositivo: "Uso de datos móviles: No se usaron datos".

## Notas para MIUI / Xiaomi

- Tras **instalar, actualizar o reiniciar** el teléfono, el permiso "Dibujar
  sobre otras apps" puede resetearse; vuelve a activarlo o el ring no aparecerá.
- Si el acceso a notificaciones no surte efecto, cierra y vuelve a abrir la app.
- Conviene permitir el **autoarranque** de la app. MIUI puede no entregar el
  arranque automático tras reiniciar si el autoarranque está bloqueado; en ese
  caso basta con abrir la app y pulsar "Iniciar ring".
- El **tile de acciones rápidas** abre la pantalla Reubicar, pero MIUI puede
  bloquear esa apertura si la app no tiene permiso "Mostrar ventanas emergentes
  en segundo plano" (Ajustes de MIUI → Aplicaciones → Aurora Notification →
  Otros permisos).

## Instalación

1. Compilar: `gradlew :app:assembleDebug` (JDK 21, Android SDK con plataforma 37).
2. Instalar: `adb install -r app/build/outputs/apk/debug/app-debug.apk`.
3. Abrir **Aurora Notification**, conceder los permisos y pulsar **Iniciar ring**.

## Estructura del proyecto

```
app/src/main/java/com/auroranotification/ring/
├── MainActivity.kt             # Onboarding de permisos + ajustes (tamaño)
├── RingOverlayService.kt       # Servicio en primer plano + fuentes de estado
├── RingView.kt                 # Dibujo del ring, glifos y animación
├── RingStatus.kt               # Modelo de estado
├── RingSettings.kt             # Ajustes persistentes
├── RingEvents.kt               # Puente de eventos entre componentes
├── AuroraNotificationListener.kt  # Listener de notificaciones (solo paquete)
└── BootReceiver.kt             # Reanuda el ring tras el arranque
```

`docs/informes/` contiene el registro completo de fases, validaciones y evidencias.

## Créditos

- Icono de la app: diseño del autor del proyecto ("Ícono Aurora con anillo de
  actividad neón"), integrado como adaptive icon.
- Referencia visual: indicador circular de estado presentado por Apple para el
  iPhone Duo (2026). Implementación y glifos son propios; no se usan assets de Apple.

## Licencia

Apache License 2.0 — ver `LICENSE`.
