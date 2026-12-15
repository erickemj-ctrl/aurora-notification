# Informe F1B — Iconos y permisos

**Proyecto:** Aurora Notification
**Fase:** F1B — Iconos y permisos (mini-fase sobre F1)
**Fecha:** 2026-12-14
**Responsable de ejecución:** OpenCode (bajo autorización del usuario, 2026-12-14)
**Ruta del proyecto:** `C:\Users\erick\Desktop\Aurora Notificaciones`
**Entorno:** igual que F1 · **Dispositivo de validación:** Pixel 7 Pro (`cheetah`, Android 17, serial `29221FDH300G3F`)
**Estado inicial:** commit `a357ccd` de F1. **Estado final:** commit de esta fase.

---

## 1. Resumen ejecutivo
- **Objetivo:** (a) icono de app adaptive, (b) iconos del centro del ring refinados, (c) glifo de nota musical para F2, (d) onboarding de permisos, (e) solicitud de acceso a notificaciones (F2).
- **Resultado:** los 5 ítems implementados y verificados en el Pixel salvo el glifo de nota musical (diseñado, sin ejecutar: su uso real es F2).
- **Veredicto propuesto:** **COMPLETADA** (con la salvedad declarada de la nota musical y el defecto menor I-004).
- **¿Se modificó el proyecto?** Sí (autorizado).

## 2. Autorización y alcance
- **Autorización:** respuesta del usuario a la propuesta de trabajo: "Icono de app (launcher), Iconos del centro del ring, Icono de nota musical" + "Onboarding de permisos, Permiso de notificaciones". Xiaomi expresamente aplazado por el usuario.
- **Alcance:** los 5 ítems anteriores. **Exclusiones:** lógica de F2 (música/notificaciones en el ring), robustez MIUI (F3), tema visual definitivo (pendiente; el degradado del icono es provisional).

## 3. Estado inicial
- Repositorio en `a357ccd` (F1 validada). Backup previo: `backups\F1B_20261214_2003\` (copia de `app\src` + `build.gradle.kts`, 7 archivos, manifest verificado). Hashes previos: `evidencias\F1_20261214\hashes_antes_F1B.txt`.

## 4. Cambios realizados

| Archivo/ruta | Estado | Tipo de cambio | Motivo |
|---|---|---|---|
| `app/src/main/res/drawable/ic_launcher_background.xml` | Nuevo | Degradado Aurora provisional | Icono de app |
| `app/src/main/res/drawable/ic_launcher_foreground.xml` | Nuevo | Ring vectorial (arco 241,6° + Wi-Fi + 4 puntos) | Icono de app |
| `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` | Nuevo | Adaptive icon | Icono de app |
| `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml` | Nuevo | Adaptive icon redondo | Icono de app |
| `app/.../AuroraNotificationListener.kt` | Nuevo | Esqueleto `NotificationListenerService` (sin lógica) | Permiso F2 |
| `app/.../RingView.kt` | Modificado | Wi-Fi refinado (arco 2,2 dp, radios 4,2/7,8/11,4), tipografía 4G/5G (condensed bold 14 dp), **glifo de nota musical** preparado | Iconos del ring |
| `app/.../MainActivity.kt` | Modificado | Onboarding de permisos (4 filas con estado + acción) y control del ring | Onboarding |
| `app/src/main/AndroidManifest.xml` | Modificado | Iconos adaptive + servicio listener declarado | Icono + F2 |
| `app/src/main/res/values/strings.xml` | Modificado | Textos del onboarding | Onboarding |

## 5. Detalle técnico
- **Adaptive icon:** dos capas (fondo con degradado lineal vía `aapt:attr`, primer plano con la geometría del ring documentada en el informe de investigación §3: arco 241,6°, Wi-Fi, 4 puntos con 2 encendidos). Tema de fondo **provisional** hasta decidir el tema visual (REQ-009).
- **Onboarding:** filas para overlay, POST_NOTIFICATIONS, READ_PHONE_STATE y acceso a notificaciones, cada una con estado en vivo ("Concedido"/"Pendiente") y acción (abrir ajustes o solicitar). Verificación del listener vía `enabled_notification_listeners`.
- **Privacidad:** el listener está vacío a propósito; la única intención de F1B es habilitar el permiso. Notificado en la UI: "Solo se lee el icono; el contenido se descarta".
- **Efectos secundarios:** ninguno sobre F1 (el ring sigue funcionando igual, con los iconos refinados).

## 6. Pruebas

| Prueba | Comando/procedimiento | Resultado | Evidencia |
|---|---|---|---|
| Build debug | `.\gradlew.bat :app:assembleDebug` | **PASS** (1 m 2 s) | Log de sesión |
| Instalación | `adb install -r` | **PASS** | Log de sesión |
| Habilitación del listener | `cmd notification allow_listener` + verificación | **PASS** — presente en `enabled_notification_listeners` | Log de sesión |
| Onboarding visible y correcto | screencap | **PASS** — 4 filas "Concedido", botones y control del ring | `capturas/08_onboarding_permisos.png` |
| Iconos del centro refinados (4G) | screencap con ring activo | **PASS** — tipografía nueva visible | `capturas/09_ring_iconos_refinados.png` |
| Adaptive icon | info de app del sistema | **PASS** — fondo Aurora + arco verde + Wi-Fi + puntos | `capturas/13_icono_app_info.png` |
| Confirma "No se usaron datos" (REQ-007) | info de app del sistema | **PASS** | `capturas/13_icono_app_info.png` |
| Glifo de nota musical | — | **NO EJECUTADA** — diseño presente, se ejercitará en F2 | — |

## 7. Build y artefactos

| Artefacto | Ruta absoluta | Tamaño (bytes) | SHA-256 | Firma |
|---|---|---:|---|---|
| app-debug.apk | `app\build\outputs\apk\debug\app-debug.apk` | 6.965.646 | `A1D43FAB92FC472CB81CE6F614008B6555AB71A17F7449068A27128573FA1A08` | Debug |

## 8. Incidencias y desviaciones
- **I-004** (baja, abierta): el texto "Ring: detenido" no se refresca inmediatamente tras pulsar "Iniciar ring" (timing: `isRunning` se fija en el `onCreate` del servicio, posterior al refresco de la UI). El ring sí se inicia correctamente. Acción recomendada: refresco diferido en F2.
- Sin desviaciones de alcance. El estado del dispositivo se dejó como estaba.

## 9. Estado final y cierre
- **Repositorio:** commits de F1 + este (F1B). Hashes: `evidencias\F1_20261214\hashes_antes_F1B.txt`, `hashes_despues_F1B.txt`, `hashes_apk_F1B.txt`.
- **No se inició otra fase.** Xiaomi sigue pendiente por decisión del usuario.
- **Veredicto propuesto: COMPLETADA.**
- **Próximo paso recomendado (sin ejecutar):** autorizar **F2** (nota musical con reproducción + icono de app ~4 s con el listener ya habilitado), o pulir el tema visual del icono (REQ-009) si prefieres definirlo antes.

## 10. Addendum F1B-2 — Integración del icono neón del usuario (2026-12-14 20:30)
- **Autorización:** "Sí, integrar mi icono" (el usuario aportó `Iconos\Ícono Aurora con anillo de actividad neón.png` + copias `.png`/`.ico`, originales intactos).
- **Cambios:**
  | Archivo | Estado | Detalle |
  |---|---|---|
  | `res/drawable-nodpi/ic_launcher_foreground_neon.png` | Nuevo | Derivado del PNG del usuario (1254×1254): recorte interior 87 px + reescalado al 68% sobre lienzo transparente para que el anillo quepa en la zona segura del mask |
  | `res/values/colors.xml` | Nuevo | `ic_launcher_background = #000000` (funde con el fondo del diseño) |
  | `res/mipmap-anydpi-v26/ic_launcher.xml`, `ic_launcher_round.xml` | Modificados | Adaptive icon → foreground neón + fondo negro |
  | `res/drawable/ic_launcher_background.xml`, `ic_launcher_foreground.xml` | Eliminados | Vectores provisionales sustituidos (obra propia de esta fase) |
- **Build:** BUILD SUCCESSFUL; verificado que el APK contiene el PNG (1.514.646 bytes) y los XML adaptive (2×448 bytes); APK 8.480.186 bytes.
- **Backup previo:** `backups\F1B2_20261214_2027\res\`.
- **Pruebas (actualizadas tras reconexión del Pixel, 10:42):** instalación **PASS** (`adb install -r`, Success); icono neón bajo el mask circular **PASS** — el anillo arcoíris y la "A" quedan perfectamente centrados y el marco cuadrado se recorta limpio (`capturas/15_icono_neon_app_info.png`); ring activo tras la reinstalación **PASS** (`capturas/16_ring_activo_tras_reinstalar.png`, Wi-Fi restaurado). Confirma de nuevo "No se usaron datos" (REQ-007).
- **Pendiente:** ninguno para este addendum.
