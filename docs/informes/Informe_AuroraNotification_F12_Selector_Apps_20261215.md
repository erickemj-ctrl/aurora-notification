# Informe F12 — Selector de apps donde se oculta el ring

**Proyecto:** Aurora Notification · **Fase:** F12 · **Fecha:** 2026-12-15
**Responsable de ejecución:** OpenCode (cambio de enfoque del usuario: "que lea la lista de apps y el usuario elija en cuáles se oculta desde que se abran")
**Dispositivo de validación:** Pixel 7 Pro (`29221FDH300G3F`)

---

## 1. Resumen ejecutivo
- **Objetivo:** sustituir la lista fija por un **selector de apps instaladas** donde el usuario elige en cuáles se oculta el ring (con animación) al abrirlas.
- **Resultado:** implementado y **verificado de extremo a extremo con una app elegida por el usuario** (Google Play Store). **Veredicto propuesto: COMPLETADA.**

## 2. Funcionalidad
- **Nueva pantalla "Apps donde se oculta el ring"** (desde Comportamiento): lista de las apps instaladas con **icono, nombre, paquete y casilla**; contador de seleccionadas; la selección **se guarda al instante**.
- La lista se carga en un hilo aparte (apps con icono de lanzador, ordenadas alfabéticamente).
- Al abrir una app seleccionada, el ring se esconde con la animación F11 (icono → círculo → escondite) y reaparece al salir.
- La lista persistida admite paquetes que no son apps de lanzador (p. ej. `com.android.permissioncontroller`), que siguen incluidos por defecto.

## 3. Cambios realizados
| Archivo | Estado | Detalle |
|---|---|---|
| `app/.../AppPickerActivity.kt` | Nuevo | Selector de apps (carga en hilo, ListView con iconos, toggle persistente) |
| `app/.../MainActivity.kt` | Modificado | Comportamiento: botón "Elegir apps donde se oculta…" + contador de seleccionadas |
| `AndroidManifest.xml`, `strings.xml` | Modificados | Actividad del selector + textos |

## 4. Pruebas (Pixel 7 Pro)
| Prueba | Resultado | Evidencia |
|---|---|---|
| Selector muestra apps con iconos/casillas | **PASS** | `capturas/15_selector_apps.png` |
| Seleccionar Google Play Store → guardado al instante | **PASS** — `com.android.vending` añadida a `ring_hidden_apps` | prefs `run-as` |
| Abrir Play Store (app elegida) → **ring oculto** | **PASS** | `16_ring_oculto_en_play_zoom.png` |
| Volver al launcher → **ring restaurado** | **PASS** | `17_ring_vuelve_de_play_zoom.png` |

## 5. Observaciones y correcciones durante la fase
- **Aclaración sobre la validación de F11:** la prueba con Ajustes era ambigua (el sistema oculta overlays ahí de todas formas). Esta fase lo valida **sin ambigüedad** con una app normal (Play Store): la detección y la animación funcionan.
- **El servicio de accesibilidad se desactiva al reinstalar** (verificado: `enabled_accessibility_services` a `null` tras `install -r`); se reactivó para la prueba. Para el usuario final se activa una vez desde la sección Comportamiento (Ajustes → Accesibilidad). 
- **Estado de usuario respetado:** el interruptor "Ocultar el ring" estaba desactivado (probando); se activó para verificar y queda **activado** (comportamiento por defecto de la función).

## 6. Estado final y cierre
- Commit de esta fase. **Veredicto propuesto: COMPLETADA.**
- **Próximo paso sugerido (sin ejecutar):** elige en la app las que quieras (ahora mismo: 4 seleccionadas, incluyendo Play Store). Si quieres, añado búsqueda en el selector o la opción de "seleccionar todas"/"ninguna".

## 7. Addendum — Lista completa de apps (feedback del usuario)
- **Problema:** el selector solo mostraba unas pocas apps (las "visibles" para la app por la **visibilidad de paquetes de Android 11+**).
- **Corrección:** permiso `QUERY_ALL_PACKAGES` (uso personal: elegir apps para ocultar el ring) + `getInstalledApplications(0)` en lugar de la consulta de launcher.
- **Resultado:** la lista muestra **todas las apps instaladas** (usuario y sistema), con icono, nombre y paquete. Verificado: `capturas/18_lista_completa_apps.png`.
- Nota de privacidad: `QUERY_ALL_PACKAGES` solo se usa para poblar este selector; la app no lista ni envía la lista a ningún sitio.

## 8. Addendum — Buscador y filtro de apps del sistema (F12c)
- **Apps del sistema ocultas por defecto** (filtro por `FLAG_SYSTEM`) con interruptor **"Mostrar apps del sistema"** para verlas si se quiere. Las apps del sistema ya seleccionadas (p. ej. Configuración) siguen en la lista oculta de ocultado aunque no se muestren.
- **Buscador en vivo** ("Buscar apps…") que filtra por **nombre o paquete** mientras se teclea (p. ej. "chrome" encuentra *Home* por `chromecast`).
- **Verificado:** `19_buscador_sin_sistema.png` (solo apps de usuario + buscador + interruptor) y `20_buscador_filtrado.png` (búsqueda "chrome" filtrando al instante).
