# Aurora Notification — Beta `v0.2.0-beta · Lights dancing in the sky`

¡Gracias por ser de los primeros en probar Aurora! 🌌 Esta carpeta contiene todo
lo necesario para la beta.

## Contenido
| Archivo | Qué es |
|---|---|
| `aurora-notification-0.2.0-beta.apk` | La app (instálala en tu teléfono) |
| `GUIA_TESTER.md` | Cómo instalarla, permisos y qué probar |
| `CHANGELOG.md` | Qué incluye esta beta |

## Instalación rápida
1. Copia el `.apk` a tu teléfono (o descárgalo desde el enlace de la beta).
2. Ábrelo y permite **"Instalar apps desconocidas"** para tu navegador/gestor de archivos.
3. Al abrir la app, sigue el asistente de permisos (superposición + accesibilidad + notificaciones).
4. ¡Listo! El ring aparece en la esquina superior derecha.

> **Xiaomi/MIUI:** tras instalar o reiniciar, ve a Ajustes → Apps → Aurora Notification →
> "Dibujar sobre otras apps" y actívalo de nuevo si el ring no aparece. Conviene
> permitir el **autoarranque**.

## Cómo construir el APK (para el desarrollador)
```bash
./gradlew :app:assembleRelease
# APK en app/build/outputs/apk/release/app-release.apk
```
La firma usa `keystore/keystore.properties` (no versionado). **⚠ La clave
`keystore/aurora-beta.jks` es irrecuperable si se pierde** (respaldo en
`backups/keystore_respaldo/`): guárdala en un lugar seguro — sin ella no se
pueden publicar actualizaciones de esta beta.

## Reportar problemas
Escríbelos en el **grupo de Telegram de la beta**: https://t.me/+aqNAxPRv4L0wZWIx
- Tu modelo de teléfono y versión de Android
- Qué pasaba y qué esperabas
- Una captura de pantalla si puedes

Aurora **no recoge datos** ni tiene conexión a Internet: los reportes son lo
único que nos ayuda a mejorar. 🙏
