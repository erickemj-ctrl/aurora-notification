# Informe de investigación y definición técnica — Aurora Notification

**Proyecto:** Aurora Notification
**Fase:** Etapa 2 — Investigación y definición técnica
**Fecha:** 2026-12-14
**Responsable de ejecución:** OpenCode (bajo autorización del usuario)
**Ruta del proyecto:** `C:\Users\erick\Desktop\Aurora Notificaciones`
**Entorno:** Windows 11 x64 · Temurin JDK 21.0.13 · Android SDK en `C:\Users\erick\AppData\Local\Android\Sdk` (plataformas android-36 y android-37.0, build-tools 36.0.0)
**Estado inicial del proyecto:** carpeta existente y vacía. Sin Git, sin código, sin configuración.
**Se modificó el proyecto en esta fase:** Sí (solo este documento y el plan de fases, con autorización explícita del 2026-12-14). Sin código.

---

## 1. Resumen del proyecto entendido

Aurora Notification es un proyecto **independiente de Aurora Music**. Consiste en una app Android de
**uso personal y código abierto** que replica el **status ring** del iPhone Duo (el indicador circular
de estado presentado por Apple el 2026-09-09) como **overlay permanente sobre las apps** del sistema.

Alcance confirmado por el usuario (2026-12-14):

1. **Solo el ring. Sin Dynamic Island** (la investigación sobre la isla queda archivada como referencia).
2. El ring se muestra **sobre las apps** (overlay del sistema), no como widget ni confinado a la app.
3. **Centro contextual del ring:**
   - Icono de **Wi‑Fi** cuando hay conexión Wi‑Fi.
   - Icono de **red móvil 4G/5G** cuando cambia la conectividad.
   - **Nota musical** mientras suena música.
   - **Icono de la app emisora (p. ej. WhatsApp) unos segundos** al llegar una notificación.
4. Min SDK a criterio de OpenCode → **minSdk 31 (Android 12)** para cubrir el Xiaomi Redmi Note 9 Pro;
   compileSdk/targetSdk 36.
5. **Uso personal, open source** (licencia provisional propuesta: Apache-2.0, pendiente de confirmación).
6. **Tema visual: pendiente** (se definirá en fase posterior).

## 2. Entorno encontrado

| Ítem | Valor |
|---|---|
| Carpeta del proyecto | Existe, vacía en el momento de la auditoría |
| Repositorio Git | No existe (no se inicializó; requiere autorización aparte) |
| Java | OpenJDK 21.0.13 (Temurin) |
| Android SDK | plataformas `android-36`, `android-37.0`; build-tools `36.0.0`; cmdline-tools no detectados |
| Gradle | Vía wrapper `gradlew` (patrón ya usado en Aurora Music) |
| Dispositivos de validación | **Pixel** (serial `29221FDH300G3F`) y **Xiaomi Redmi Note 9 Pro** (`joyeuse`, Android 12/API 31, serial `bab28ac9`) — mismos que Aurora Music |
| Restricción clave | El Xiaomi está en Android 12: sin API de Live Updates (no necesarias para el alcance actual) |

## 3. Referencia de diseño investigada: el status ring del iPhone Duo

Fuente primaria: Apple Newsroom, "Apple unveils iPhone Duo", 2026-09-09. Fuentes secundarias: MacRumors,
9to5Mac, The Verge, AppleMagazine, Interface Lineage, DEV Community, y réplicas open-source
(renocrypt/ios27-duo-kit) que midieron los vectores del kit oficial.

- Apple describe la barra de estado del Duo como *"un sistema circular flexible que se acurruca en la
  esquina de la pantalla"*, que fusiona Wi‑Fi, señal móvil y batería.
- **Anatomía medida** (kit de diseño de Apple, vía réplica de terceros; precisión ~2 pt):
  - **Batería**: arco exterior que envuelve el conjunto, radio exterior 20,5 pt, grosor 3,1 pt,
    extremos redondeados, abarca **241,6°** por la parte superior con una abertura inferior.
  - **Wi‑Fi**: símbolo de abanico centrado dentro del arco (18 × 13,3 pt).
  - **Señal móvil**: **4 puntos** (no barras) en la abertura inferior, radio 2 pt, a 60°, 80°, 100° y 120°;
    el número de puntos encendidos indica intensidad.
  - Anillo completo 46 × 46 pt; hora junto al anillo en SF Pro Rounded Bold 16.
- **Por qué funciona perceptivamente:** los tres datos usan canales visuales no interferentes
  (arco continuo / símbolo / puntos). La animación de despliegue del Centro de Control separa las piezas
  a sus formas clásicas.
- **Crítica conocida (asumida como requisito REQ-005):** en estados de fallo simultáneo (batería baja,
  señal baja) los tres canales degradan igual y se vuelven ambiguos; el arco es una galga que requiere
  aprendizaje frente a una batería con relleno.
- **Restricción de propiedad:** los assets de Apple (SF Symbols, kits, bezels) no pueden usarse en iconos,
  logos ni distribuciones. La réplica debe dibujarse con vectores propios.

## 4. Requisitos (matriz definitiva de la etapa)

| ID | Requisito | Tipo | Prioridad | Estado | Método de validación |
|---|---|---|---|---|---|
| REQ-001 | Ring overlay permanente: arco de batería + 4 puntos de señal | Funcional | Obligatorio | Confirmado | Captura sobre launcher y apps |
| REQ-002 | Centro contextual: Wi‑Fi / 4G-5G según conectividad | Funcional | Obligatorio | Confirmado | Cambio de red real |
| REQ-003 | Nota musical mientras hay reproducción activa | Funcional | Obligatorio | Confirmado | Spotify sonando |
| REQ-004 | Icono de la app emisora ~4 s al llegar notificación (WhatsApp) | Funcional | Obligatorio | Confirmado (4 s provisional) | Notificación real |
| REQ-005 | Legibilidad en estados de fallo (batería/señal bajas) | No funcional | Obligatorio | Confirmado | Casos extremos simulados |
| REQ-006 | Supervivencia en segundo plano en MIUI/HyperOS | No funcional | Obligatorio | Confirmado | 30 min en 2.º plano, pantalla apagada |
| REQ-007 | Sin telemetría; sin permiso `INTERNET`; contenido de notificaciones descartado | No funcional | Obligatorio | Confirmado | Auditoría de permisos y tráfico |
| REQ-008 | Uso personal, código abierto | No funcional | Obligatorio | Confirmado | Licencia + repositorio |
| REQ-009 | Tema visual | Funcional | Deseable | **Pendiente** | Decisión posterior del usuario |

Valores provisionales aceptados con la autorización general (pendientes de confirmación expresa):
arco + puntos siempre visibles; duración del icono de notificación **4 s**; licencia **Apache-2.0**.

## 5. Alternativas técnicas evaluadas

| Mecanismo | Uso | Viabilidad | Evidencia |
|---|---|---|---|
| `TYPE_APPLICATION_OVERLAY` (dibujar sobre otras apps) | Ring flotante sobre apps | **Viabilidad documentada** | dynamicSpot (10M+ descargas), proyectos open-source |
| `NotificationListenerService` | Detectar notificación y leer **solo paquete/icono** | **Viabilidad documentada** (API 18+) | dynamicSpot, Vitreo |
| `MediaSessionManager` / `AudioPlaybackCallback` | Detectar reproducción musical | **Viabilidad documentada** | API oficial; Aurora Music ya usa MediaSession como emisor |
| `BatteryManager`, `WifiManager`, `TelephonyCallback` | Datos del ring (batería, Wi‑Fi, 4G/5G) | **Viabilidad documentada**; señal móvil requiere `READ_BASIC_PHONE_STATE` (API 33+) o `READ_PHONE_STATE` | API oficial Android |
| Sustituir la barra de estado del sistema | Réplica 1:1 en la barra real | **No viable** sin root o launcher propio | Limitación de plataforma |
| Live Updates / `ProgressStyle` (API 36+) | — | **Fuera de alcance** (no se usa isla) | — |

**Conclusión:** el alcance es viable en ambos dispositivos con permisos de overlay + acceso a
notificaciones + estado de teléfono. No depende de API superiores a 31.

## 6. Riesgos, restricciones y costes

- **MIUI/HyperOS mata procesos en segundo plano** (alto, REQ-006). Mitigación: servicio en primer plano
  con notificación persistente + exención de optimización de batería. Solo verificable en dispositivo.
- **Permisos sensibles** (medio): overlay y acceso a notificaciones. El diseño minimiza privacidad leyendo
  únicamente el paquete/icono de la notificación y descartando título/cuerpo.
- **Batería** (medio): overlay permanente. Mitigación: renderizado a demanda (solo redibujar ante cambios).
- **Marca/copytrade** (bajo para uso personal; medio si se publicara): replicar la UI de Apple puede tener
  límites de *trade dress*. Prohibido usar assets de Apple.
- **Legibilidad del ring en fallo** (medio): tratado por REQ-005.

## 7. Comportamiento propuesto del ring (versión de trabajo)

- **Siempre visibles:** arco de batería + 4 puntos de señal.
- **Centro (slot contextual), prioridad:**
  1. **Icono de app** al llegar notificación (WhatsApp, etc.): visible ~4 s.
  2. **Nota musical** mientras haya reproducción activa.
  3. **Conectividad:** Wi‑Fi si está conectado; en caso contrario 4G/5G.
- El estado anterior queda "en pausa" y reaparece al expirar el de mayor prioridad
  (p. ej. tras el icono de WhatsApp vuelve la nota si la música sigue sonando).

## 8. Preguntas abiertas
1. Confirmar/ajustar los valores provisionales (arco+puntos permanentes, 4 s, Apache-2.0).
2. Tema visual (diferido a decisión posterior del usuario).

## 9. Pruebas de viabilidad recomendadas (NO ejecutadas; requieren autorización)
1. PoC de overlay mínimo sobre launcher en Pixel y Xiaomi.
2. Captura de notificación (solo icono/paquete) en ambos dispositivos.
3. Lecturas de batería/Wi‑Fi/señal en Android 12 y Android 16+.
4. Supervivencia MIUI: 30 min en segundo plano con pantalla apagada.

## 10. Acciones que no se han ejecutado
- Ningún código creado. Ningún repositorio Git inicializado.
- Ninguna PoC ejecutada. Ningún dispositivo conectado. Ninguna herramienta instalada.
- No se creó la carpeta del proyecto (ya existía); solo `docs\informes\` para este documento y el plan.
- No se inició ninguna fase de implementación.

## 11. Conclusión
La definición del proyecto está cerrada salvo los puntos del §8. El alcance es técnicamente viable en los
dos dispositivos objetivo con los mecanismos documentados en §5. **Próximo paso sugerido (no ejecutado):**
autorizar la fase F1 del plan de fases asociado (`Plan_AuroraNotification_Fases_20261214.md`).
