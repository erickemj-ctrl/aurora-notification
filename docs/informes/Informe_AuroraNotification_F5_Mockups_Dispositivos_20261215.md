# Informe F5 — Mockups de dispositivos en la pantalla Reubicar

**Proyecto:** Aurora Notification · **Fase:** F5 · **Fecha:** 2026-12-15
**Responsable de ejecución:** OpenCode (materiales aportados por el usuario en `Recursos\Modelos\`)
**Dispositivos:** Pixel 7 Pro (mockup exacto) y Xiaomi Redmi Note 9 Pro (mockup genérico por familia)

---

## 1. Resumen ejecutivo
- **Objetivo:** la pantalla Reubicar muestra el **mockup del modelo del dispositivo** (marco SVG con pantalla transparente) y el punto arrastrable dentro de su pantalla.
- **Resultado:** implementado y **verificado en ambos dispositivos**; incluye detección automática del modelo y respaldo genérico identificado como tal.
- **Veredicto propuesto:** **COMPLETADA.**

## 2. Materiales de entrada (aportados por el usuario)
- `Recursos\Modelos\`: 30 SVG (Samsung 10, Xiaomi 5, Redmi 3, POCO 2, Google Pixel 10), todos con viewBox `0 0 1200 2400`, pantalla transparente y cámara en el hueco.
- `screen_coordinates.json`: geometría exacta por modelo (pantalla x/y/ancho/alto/radio + cámara) y ruta del SVG.
- `LEEME.txt`: notas de construcción (tipologías T1–T5, correcciones de Samsung).
- Se conservan intactos en `Recursos\Modelos\` como fuente; se generan recursos derivados en `app\`.

## 3. Cambios realizados
| Archivo | Estado | Detalle |
|---|---|---|
| `app/src/main/res/drawable/mockup_*.xml` (30) | Nuevos | VectorDrawables generados desde los SVG (conversor propio: paths/rect/circles → pathData, evenOdd → fillType) |
| `app/src/main/assets/modelos/screen_coordinates.json` | Nuevo | Copia del JSON de geometría (se parsea con org.json, sin dependencias) |
| `app/.../DeviceMockup.kt` | Nuevo | Resolución del modelo: coincidencia exacta (`Build.MODEL`) → familia (Redmi/POCO/Xiaomi/Pixel/Galaxy/Fold/Flip) → respaldo neutro; expone `Info` con la geometría de pantalla |
| `app/.../ReubicarActivity.kt` | Modificado | `ReubicarMapView` dibuja pantalla + **marco del modelo** + punto; el arrastre se limita a la pantalla del mockup; etiqueta "(mockup genérico)" cuando no hay coincidencia exacta |
| `strings.xml` | Modificado | `reubicar_device_generic` |

## 4. Pruebas
| Prueba | Dispositivo | Resultado | Evidencia |
|---|---|---|---|
| Mockup exacto **Pixel 7 Pro** (marco, botones, cámara perforada) | Pixel | **PASS** | `F5_20261215/capturas/01_mockup_pixel_7_pro.png` |
| Punto arrastrable dentro de la pantalla del mockup | Pixel | **PASS** — guardado (0.496, 0.494) | prefs `run-as` |
| Ring reaparece donde se suelta el punto | Pixel | **PASS** — ring en el centro del launcher | `02_ring_reubicado_mockup.png` |
| Respaldo por familia + etiqueta "(mockup genérico)" | Xiaomi | **PASS** — Redmi Note 9 Pro → marco Redmi, etiquetado como genérico | `03_mockup_xiaomi_generico.png` |
| Persistencia y compatibilidad de posiciones guardadas | Ambos | **PASS** — las fracciones 0..1 son relativas a la pantalla del mockup, igual semántica que antes | pruebas F4 |

## 5. Notas técnicas
- La conversión SVG→VectorDrawable es automática y reproducible (script de conversión ejecutado una vez; los SVG originales siguen siendo la fuente de verdad en `Recursos\Modelos\`).
- El marco es un drawable con **hueco de pantalla transparente**: la pantalla interactiva se dibuja debajo y el punto encima, dentro del hueco (cámara y botones del mockup no interfieren en el arrastre).
- Modelos sin mockup propio (p. ej. el Redmi Note 9 Pro): se elige el marco de su familia y se avisa en pantalla; el comportamiento de reubicación es idéntico.

## 6. Estado final y cierre
- Commits de esta fase. Dispositivos restaurados.
- **Veredicto propuesto: COMPLETADA.**
- **Próximo paso recomendado (sin ejecutar):** si quieres un mockup exacto para el Redmi Note 9 Pro u otros modelos, basta con añadir su SVG a `Recursos\Modelos\` + entrada en el JSON (misma receta que el prompt de ChatGPT) y lo integro. También quedan abiertos: tema visual (REQ-009) y etiqueta `v0.1.0`.
