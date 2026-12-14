# Informe F1 — Esqueleto del proyecto y ring base

**Proyecto:** Aurora Notification
**Fase:** F1 (del plan `Plan_AuroraNotification_Fases_20261214.md`)
**Fecha:** 2026-12-14
**Responsable de ejecución:** OpenCode (bajo autorización del usuario, 2026-12-14)
**Ruta del proyecto:** `C:\Users\erick\Desktop\Aurora Notificaciones`
**Entorno:** Windows 11 x64 · JDK 21.0.13 (Temurin) · Gradle 9.6.0 (wrapper) · AGP 9.5.3 · Kotlin 2.4.21 · Android SDK `C:\Users\erick\AppData\Local\Android\Sdk` (compileSdk 37, build-tools 36.0.0) · Git 2.55.0
**Versión del estado inicial:** carpeta con 2 documentos de definición (hashes en §4)
**Estado final del repositorio:** Git inicializado, commit `01f5300` (21 archivos)

---

## 1. Resumen ejecutivo
- **Objetivo:** crear el proyecto Android y el ring overlay base (arco de batería + 4 puntos de señal + centro Wi-Fi/4G/5G).
- **Resultado:** proyecto compila y genera APK debug. Pruebas en dispositivo **no ejecutadas (dispositivos no conectados)**.
- **Veredicto propuesto:** **COMPLETADA CON RESERVAS** — la parte de build está verificada; la validación física (REQ-001/002, criterios de aceptación de F1) queda pendiente de conectar Pixel y Xiaomi.
- **Riesgos principales:** sin validación en dispositivo no se puede confirmar visibilidad del overlay ni comportamiento de señal/telefonía.
- **¿Se modificó el proyecto?** Sí (creación completa del árbol, con autorización).

## 2. Autorización y alcance
- **Autorización recibida:** "Aprobado" (2026-12-14) a la propuesta: fase F1 completa + confirmación de valores provisionales (arco+puntos permanentes, icono de notificación 4 s, Apache-2.0) + `git init` y commit inicial + PoC de overlay como primer paso de F1.
- **Alcance autorizado:** estructura del proyecto, código del overlay, lectura de batería/Wi-Fi/señal, configuración Gradle, build, pruebas en dispositivo, evidencias, Git.
- **Exclusiones:** Dynamic Island (descartada por el usuario), slot de música/notificaciones (F2), robustez MIUI (F3), publicación, tema visual (pendiente de decisión).
- **Desviaciones:** el manifiesto incluye `READ_PHONE_STATE` (necesario para señal y tipo de red 4G/5G); estaba implícito en F1 y es coherente con el alcance.

## 3. Estado inicial
- Carpeta con solo `docs\informes\` (informe de definición + plan). Sin Git. Sin código.
- Hashes iniciales (SHA-256):
  - `Informe_AuroraNotification_Investigacion_y_Definicion_20261214.md`: `CF1368AE…E8B2EE1`
  - `Plan_AuroraNotification_Fases_20261214.md`: `E212F5BF…A575FB6C`
- Herramientas y versiones: ver cabecera. Espacio libre en C:: ~27,8 GiB.
- Sin pruebas de referencia (proyecto nuevo). Sin problemas preexistentes.

## 4. Backup y recuperación
- **Ruta:** `C:\Users\erick\Desktop\Aurora Notificaciones\backups\F1_20261214_1939\`
- **Fecha/hora:** 2026-12-14 19:39 · **Contenido:** copia de `docs\` completo (2 informes).
- **Verificación:** SHA-256 de los archivos copiados **idénticos** a los originales (comparación directa en la ejecución).
- **Restauración:** copiar `docs\` de vuelta al proyecto. **Limitación:** el backup solo cubre los documentos previos; el código de F1 es nuevo y queda reproducido en Git (commit `01f5300`).

## 5. Cambios realizados

| Archivo/ruta | Estado | Tipo de cambio | Motivo |
|---|---|---|---|
| `settings.gradle.kts` | Nuevo | Configuración Gradle multi-módulo | F1 esqueleto |
| `build.gradle.kts` | Nuevo | Raíz de plugins (AGP/Kotlin) | F1 esqueleto |
| `gradle.properties` | Nuevo | Flags del proyecto (opt-outs AGP 9) | F1 esqueleto |
| `gradle/libs.versions.toml` | Nuevo | Catálogo de versiones (AGP 9.5.3, Kotlin 2.4.21) | F1 esqueleto |
| `gradlew`, `gradlew.bat`, `gradle/wrapper/*` | Nuevos | Wrapper Gradle 9.6.0 (copiado de Aurora Music, origen sin modificar) | F1 esqueleto |
| `local.properties` | Nuevo | Ruta local del SDK (no se comparte) | Build |
| `.gitignore` | Nuevo | Exclusiones (build, local, backups) | Trazabilidad |
| `app/build.gradle.kts` | Nuevo | Módulo app (minSdk 31, target/compileSdk 36/37) | F1 |
| `app/proguard-rules.pro` | Nuevo | Sin reglas adicionales | F1 |
| `app/src/main/AndroidManifest.xml` | Nuevo | Permisos + servicio overlay + actividad | F1 |
| `app/.../RingStatus.kt` | Nuevo | Modelo de estado del ring | F1 |
| `app/.../RingView.kt` | Nuevo | Dibujo del ring (arco 241,6°, 4 puntos, Wi-Fi/4G/5G) | REQ-001/002 |
| `app/.../RingOverlayService.kt` | Nuevo | Servicio en primer plano + overlay + fuentes de estado | REQ-001/002 |
| `app/.../MainActivity.kt` | Nuevo | Pantalla de control y permisos | F1 |
| `app/src/main/res/values/strings.xml` | Nuevo | Textos | F1 |
| `app/src/main/res/drawable/ic_stat_ring.xml` | Nuevo | Icono vectorial propio (sin assets externos) | F1 |
| `evidencias/F1_20261214/hashes_despues.txt` | Nuevo | Evidencia de hashes | Trazabilidad |
| `docs/informes/Informe_..._20261214.md` | Nuevo | Informe de investigación (previo, autorizado) | Etapa 2 |
| `docs/informes/Plan_..._20261214.md` | Nuevo | Plan por fases (previo, autorizado) | Etapa 2 |
| `backups/F1_20261214_1939/` | Nuevo | Backup de docs (fuera del repo por .gitignore) | §4 |

Cambios indirectos: `build/`, `.gradle/` (generados por Gradle, excluidos del repo). No se tocaron archivos de Aurora Music.

## 6. Detalle técnico
- **Ring:** `RingView` dibuja con Canvas: pista de batería (arco de 241,6° centrado arriba, trazo 4,3 dp, redondeado), relleno proporcional al porcentaje (verde si carga), 4 puntos de señal (radio 2,8 dp) en la abertura inferior (60°/80°/100°/120°, como la referencia) y centro contextual: abanico Wi-Fi dibujado a mano o etiqueta 4G/5G.
- **Overlay:** `TYPE_APPLICATION_OVERLAY` con flags `NOT_FOCUSABLE | NOT_TOUCHABLE` (F1 es informativo, no intercepta toques), esquina superior derecha. Servicio en primer plano `specialUse` con notificación silenciosa IMPORTANCE_MIN.
- **Fuentes:** broadcast pegajoso de batería; `ConnectivityManager.registerDefaultNetworkCallback` para Wi-Fi/móvil; `TelephonyCallback` (SignalStrengths + DataConnectionState) para puntos de señal y etiqueta 4G/5G, con degradación elegante si falta `READ_PHONE_STATE`.
- **Decisiones:** sin Compose ni DI (F1 no lo necesita); mismas versiones que Aurora Music por verificación local; sin permiso `INTERNET` (REQ-007).
- **Compatibilidad:** minSdk 31 cubre el Xiaomi (Android 12) y el Pixel. Sin migraciones.
- **Efectos secundarios potenciales:** el servicio consume batería en segundo plano (medido en F3); `READ_PHONE_STATE` es un permiso sensible visible al usuario.

## 7. Pruebas

| Prueba | Comando/procedimiento | Resultado | Evidencia |
|---|---|---|---|
| Build debug | `.\gradlew.bat :app:assembleDebug --no-daemon` (raíz del proyecto) | **PASS** — BUILD SUCCESSFUL, 34 tareas, 49 s; 3 avisos (constantes EVDO deprecadas) | Salida de consola de esta sesión |
| Compilación Kotlin | incluida en el build (34 tareas; 0 errores tras correcciones) | **PASS** | Ídem |
| Generación de APK | `app\build\outputs\apk\debug\app-debug.apk` (6.903.790 bytes) | **PASS** | §8 |
| Verificación de manifiesto (sin INTERNET) | Revisión del `AndroidManifest.xml` | **PASS** — sin `android.permission.INTERNET` | `hashes_despues.txt` |
| Instalación en Pixel | `adb install` | **NO EJECUTADA — BLOCKED**: dispositivo no conectado (`adb devices` vacío) | — |
| Instalación en Xiaomi | `adb install` | **NO EJECUTADA — BLOCKED**: dispositivo no conectado | — |
| Ring visible sobre launcher/apps | Manual, ambos dispositivos | **NO EJECUTADA** (depende de instalación) | — |
| Cambio de icono Wi-Fi → 4G/5G | Manual (cambiar conectividad) | **NO EJECUTADA** | — |
| Arco de batería en carga/descarga | Manual | **NO EJECUTADA** | — |

**Incidencia I-001 (severidad media, estado: abierta):** los primeros intentos de build fallaron (SDK no declarado → `local.properties`; 2 errores de tipos en `dp()` y la constante no pública `NETWORK_TYPE_LTE_CA`). Corregidos sin salir del alcance. Cero pruebas flaky.

## 8. Build y artefactos

| Artefacto | Ruta absoluta | Tamaño (bytes) | SHA-256 | Firma |
|---|---|---:|---|---|
| app-debug.apk | `C:\Users\erick\Desktop\Aurora Notificaciones\app\build\outputs\apk\debug\app-debug.apk` | 6.903.790 | `A562DFECECDC2409B367D6253DCF107BADDEC4DF972C8FB2A2E730BA0CC2E575` | Debug (no es release) |

Compilado únicamente, **no instalado ni probado en dispositivo**.

## 9. Validación física o externa
**No ejecutada.** No había dispositivos conectados en el momento de la ejecución (`adb devices` sin entradas). Pendiente de sesión con Pixel (`29221FDH300G3F`) y Xiaomi Redmi Note 9 Pro (`bab28ac9`) con depuración USB.

## 10. Incidencias y desviaciones
- **I-001** (media): fallos iniciales de build resueltos (SDK, tipos, constante). Evidencia: registros de la sesión. Impacto: nulo tras corrección.
- **D-001** (desviación de procedimiento, sin fallo): la "PoC de overlay" no se ejecutó como hito separado; quedó absorbida por F1 y su prueba de instalación, que a su vez está bloqueada. Sin impacto sobre el código.

## 11. Riesgos y pendientes
- **Bloqueantes:** ninguno para el código; la aceptación de F1 exige las pruebas en dispositivo.
- **Reservas no bloqueantes:** consumo de batería sin medir (F3); comportamiento de `READ_PHONE_STATE` en MIUI sin verificar.
- **Pruebas pendientes:** todas las de dispositivo (§7).
- **Decisiones del usuario:** tema visual (diferido); confirmación formal de los valores provisionales.
- **Fuera de alcance:** F2 (música/notificaciones), F3 (MIUI, licencia, README).

## 12. Estado final y cierre
- **Repositorio:** Git `main`, commit `01f5300` ("F1: esqueleto del proyecto y ring base…"), 21 archivos.
- **Hashes relevantes:** APK y fuentes en `evidencias\F1_20261214\hashes_despues.txt` (y §8 para el APK).
- **Archivos fuera de alcance:** Aurora Music y el resto de carpetas del escritorio **no se tocaron** (wrapper copiado desde Aurora Music en modo lectura).
- **No se inició otra fase.**
- **Veredicto propuesto: COMPLETADA CON RESERVAS** — build verificado; validación física pendiente.
- **Próximo paso recomendado (sin ejecutar):** conectar Pixel y/o Xiaomi con depuración USB para completar instalación, pruebas y capturas de F1; o autorizar F2 en paralelo si se acepta la reserva.
