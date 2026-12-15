# Informe — Validación F1+F2 en Xiaomi Redmi Note 9 Pro

**Proyecto:** Aurora Notification
**Fase:** Validación física en segundo dispositivo (pendiente aplazada de F1; cubre F1+F2)
**Fecha:** 2026-12-14
**Responsable de ejecución:** OpenCode (bajo autorización del usuario; "listo xiaomi conectado")
**Dispositivo:** Xiaomi Redmi Note 9 Pro (`joyeuse`), **Android 12**, MIUI V140, serial `bab28ac9` (verificado y autorizado)
**Entorno:** igual que fases anteriores · **Dispositivo también conectado:** Pixel 7 Pro (sin tocar)

---

## 1. Resumen ejecutivo
- **Objetivo:** validar en el Xiaomi el ring (F1), los iconos/permisos (F1B) y el slot contextual (F2), incluida la compatibilidad con Android 12/MIUI.
- **Resultado:** **todo validado salvo la nota musical** (el dispositivo no tiene ninguna app con sesión multimedia). Detectada y **corregida** la incidencia I-006 (batería por defecto tras reinicio) y documentados 3 comportamientos propios de MIUI.
- **Veredicto propuesto:** **COMPLETADA CON RESERVAS** (reserva: prueba de música pendiente de que suene audio en el dispositivo).
- **¿Se modificó el proyecto?** Sí (corrección de I-006, autorizada como arreglo de defecto; sin alcance nuevo).

## 2. Pruebas ejecutadas (Xiaomi)

| Prueba | Resultado | Evidencia |
|---|---|---|
| Instalación (minSdk 31 / Android 12) | **PASS** | Log de sesión |
| Onboarding de permisos | **PASS** — filas con estados correctos | `capturas/01_onboarding_y_ring.png` |
| Ring sobre launcher/cajón de apps | **PASS** — arco + Wi-Fi + puntos | `capturas/02_ring_en_launcher.png`, `02_ring_zoom.png` |
| Arco de batería (37%, carga) | **PASS** — arco verde al ~37% | `capturas/02_ring_zoom.png`, `07_bateria_corregida_zoom.png` |
| Puntos de señal (3 de 4) | **PASS** | `capturas/02_ring_zoom.png` |
| Cambio Wi-Fi → 4G | **PASS** — centro "4G" | `capturas/03_ring_datos_moviles.png`, `03_ring_zoom.png` |
| Icono de app al notificar (~4 s) | **PASS** (tras enlazar el listener; ver §3) | `capturas/05_icono_notificacion_ok.png`, `_zoom` |
| Batería correcta desde el arranque (I-006) | **PASS** tras corrección | `capturas/07_bateria_corregida_zoom.png` |
| Nota musical con reproducción | **NO EJECUTADA** — sin apps con sesión multimedia en el dispositivo | — |
| Icono de app (neón) en MIUI | **PASS** | `capturas/02_ring_en_launcher.png` |

## 3. Comportamientos propios de MIUI documentados
- **MIUI-1:** `cmd notification allow_listener` permite el listener pero **MIUI no lo enlaza hasta que la app se reinicia** (force-stop + arranque). Solución aplicada: `appops set ... 10008 allow` (autostart) + reinicio de la app. Verificado: `ServiceRecord` de `AuroraNotificationListener` presente.
- **MIUI-2:** **reinstalar el APK resetea `SYSTEM_ALERT_WINDOW` a `ignore`** — el ring no arranca hasta restablecer el permiso (o reactivarlo en ajustes). Impacto alto para la usabilidad diaria si la app se actualiza.
- **MIUI-3:** la excepción `theme_config` de `uiautomator dump` es benigna (ya conocida en Aurora Music).
- **I-006 (corregida):** tras reiniciar el servicio, el estado de batería se quedaba en los valores por defecto (100%, sin carga) porque el intent pegajoso no se entrega al registrar el receiver en MIUI. **Corrección:** lectura explícita del pegajoso en `registerSources` (`handleBatteryIntent`). Verificada en el Xiaomi; el Pixel no mostraba el problema pero queda cubierto.

## 4. Cambios realizados

| Archivo/ruta | Estado | Tipo de cambio | Motivo |
|---|---|---|---|
| `app/.../RingOverlayService.kt` | Modificado | `handleBatteryIntent` + lectura explícita del intent pegajoso de batería | Corrección I-006 |

## 5. Build y artefactos

| Artefacto | Ruta absoluta | Tamaño (bytes) | SHA-256 | Firma |
|---|---|---:|---|---|
| app-debug.apk | `app\build\outputs\apk\debug\app-debug.apk` | 8.480.186 | `4FD9402B8492A6241AB63EB5B6C99E3A9E44682AB586F162DD212714C0893338` | Debug |

Hashes de fuentes y APK: `evidencias\MI_20261214\`. Capturas: `evidencias\MI_20261214\capturas\` (07 ficheros + zooms).

## 6. Riesgos y pendientes
- **MIUI-2** (medio-alto): cada actualización de la app deja el ring inactivo hasta reactivar el permiso. *Acción recomendada:* detectar `canDrawOverlays == false` al arrancar y guiar al usuario desde el onboarding (ya muestra el estado; quizá aviso más explícito). Posible mejora de F3.
- **Música en Xiaomi:** pendiente de un caso real (basta con reproducir algo en el dispositivo).
- **Estado del dispositivo:** Wi-Fi restaurado; música sin tocar; ring dejado en funcionamiento. Nada borrado.

## 7. Estado final y cierre
- **Repositorio:** commit de esta validación + corrección I-006.
- **F1 + F1B + F2 quedan validadas en ambos dispositivos** (con la reserva de música en el Xiaomi).
- **No se inició otra fase** (F3 —robustez MIUI 30 min, licencia, README— sigue sin autorizar).
- **Veredicto propuesto: COMPLETADA CON RESERVAS.**
- **Próximo paso recomendado (sin ejecutar):** reproducir música en el Xiaomi para cerrar la reserva (avísame con algo sonando), y/o autorizar **F3**, donde naturalmente entran MIUI-1/MIUI-2 y la licencia Apache-2.0 + README.
