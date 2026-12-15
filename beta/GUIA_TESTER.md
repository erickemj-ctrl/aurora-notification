# Guía del tester — Aurora Notification `0.2.0-beta`

## 1. Instala y da permisos
Al abrir la app verás la pantalla de permisos. Aurora necesita:
- **Dibujar sobre otras apps**: para mostrar el ring encima de todo.
- **Aurora — detección de apps** (accesibilidad): solo sirve para saber qué app
  está en primer plano y ocultar el ring en las que tú elijas (p. ej. tu banco).
  **No lee nada de tus pantallas ni notificaciones.**
- **Notificaciones del servicio**: aviso silencioso que mantiene el ring vivo.
- **Acceso a notificaciones (opcional)**: solo el ícono de la app que notifica.
- **Cámara (opcional)**: para la linterna del panel de acciones rápidas.

## 2. Lo básico en 2 minutos
- **Tocar el ring** → abre la configuración.
- **Mantener pulsado el ring** → acciones rápidas (▶/⏸ y linterna).
- En **Apariencia**: tamaño, icono, temas (¡prueba la combinación aleatoria 🎲!).
- En **Comportamiento**: apps donde se oculta, horario "No molestar", gestos
  on/off (decorativo), % de batería y háptica.
- En **Escenas**: guarda tu combinación favorita con un nombre y aplícala luego.
- **Ajustes rápidos**: añade el tile "Aurora Notification" — un toque muestra/oculta el ring.
- **Pantalla de inicio**: 3 widgets — ring en miniatura (🎲 tema / escenas),
  interruptor (mostrar/ocultar) y acciones (media/linterna).

## 3. Qué nos interesa que pruebes
1. ¿El ring se ve bien en **tu** pantalla (tamaño, colores, sin tapar nada)?
2. ¿Los gestos responden bien? ¿El modo decorativo deja pasar los toques?
3. ¿Se oculta donde debe (apps bancarias, cámara…) y vuelve al salir?
4. ¿El tile y los widgets funcionan en tu lanzador?
5. **Batería**: ¿cuánto consume al día en tu uso normal? (Ajustes → Batería)
6. En Xiaomi/MIUI: ¿sobrevive a reinicios y al "limpiador" de MIUI?

## 4. Cosas conocidas (no son bugs)
- En **MIUI**, los permisos de superposición se resetean al actualizar/reiniciar.
- El % de batería y el horario "No molestar" vienen **apagados** a propósito.
- La primera vez, el ring muestra el estado con animación de entrada.

## 5. Privacidad (de verdad)
- ❌ Sin permiso de Internet · ❌ sin analytics · ❌ sin cuentas
- ❌ No se leen los **contenidos** de las notificaciones (solo el nombre del paquete emisor)
- ✅ Todo se guarda **en tu teléfono** (preferencias locales)

## 6. ¿Dudas o reportes?
Grupo de testers en Telegram: **https://t.me/+aqNAxPRv4L0wZWIx**

¡Gracias por construir Aurora con nosotros! 🌠
