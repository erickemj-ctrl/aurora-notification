# Guía del tester — Aurora Ring `0.3.0-beta · First light over the horizon`

## 0. Si vienes de la 0.2.0
Instala el APK nuevo sobre el anterior (misma firma beta): **conserva todos tus
ajustes**. La app se llama ahora **Aurora Ring**, pero es la misma app.

## 1. Instala y da permisos
Al abrir la app verás la pantalla de permisos. Aurora necesita:
- **Dibujar sobre otras apps**: para mostrar el ring encima de todo.
- **Aurora — detección de apps** (accesibilidad): solo sirve para saber qué app
  está en primer plano, ocultar el ring en las que tú elijas (p. ej. tu banco)
  y adaptar sus colores al fondo. **No lee nada de tus pantallas ni notificaciones.**
- **Notificaciones del servicio**: aviso silencioso que mantiene el ring vivo.
- **Acceso a notificaciones (opcional)**: solo el ícono de la app que notifica.
- **Estado de teléfono**: intensidad de señal y tipo de red (4G/5G).
- **Cámara (opcional)**: para la linterna del panel de acciones rápidas.
- **Ubicación + Internet (solo si activas el clima)**: únicamente para pedir el
  tiempo a Open-Meteo. El resto de la app es 100% offline.

## 2. Lo básico en 2 minutos
- **Toca el ring** → abre la configuración · **Mantén pulsado** → acciones rápidas
  (▶/⏸, linterna y temporizador ⏱).
- En **Personalizar** verás la **vista previa en vivo**: cambia tema, tamaño,
  animación y míralo al momento. Prueba la combinación aleatoria 🎲 y guarda
  tu favorita como **Escena**.
- En **De un vistazo**: hora/alarma cada cierto tiempo, clima (opcional),
  momentos especiales (cargador, 100%, batería baja) y temporizador.
- En **Comportamiento**: apps donde se oculta, horario "No molestar", ocultar en
  horizontal, gestos on/off (decorativo) y arranque automático.
- **Ajustes rápidos**: añade el tile **"Aurora Ring"** — un toque muestra/oculta el ring.
- **Pantalla de inicio**: 3 widgets — ring en miniatura (🎲 tema / escenas),
  interruptor (mostrar/ocultar) y acciones (media/linterna).
- **Idioma**: en **Información** puedes elegir Sistema / Español / English
  (se aplica al instante).

## 3. Qué nos interesa que pruebes
1. ¿El ring se ve bien en **tu** pantalla (tamaño, colores, sin tapar nada)?
   ¿Y sobre **apps blancas** (se oscurece para leerse bien)?
2. ¿Los gestos responden bien? ¿El modo decorativo deja pasar los toques?
3. ¿Se oculta donde debe (apps bancarias, cámara…) y vuelve al salir?
4. **De un vistazo**: ¿llegan los destellos de hora/clima? ¿El temporizador canta «¡Listo!»?
5. Animaciones: ¿te gustan los estilos nuevos (Giro, Desliza, Onda, Pop)? ¿La **súper lenta** se siente bien o demasiado?
6. ¿El tile y los widgets funcionan en tu lanzador?
7. **Batería**: ¿cuánto consume al día en tu uso normal? (Ajustes → Batería)
8. En Xiaomi/MIUI: ¿sobrevive a reinicios y al "limpiador" de MIUI?
   ¿Hay que reactivar permisos tras actualizar?

## 4. Cosas conocidas (no son bugs)
- En **MIUI**, el permiso de superposición y la accesibilidad pueden resetearse
  tras instalar/actualizar/reiniciar. La sección **Permisos** te avisa y te lleva al ajuste.
- El % de batería, el horario "No molestar" y el clima vienen **apagados** a propósito.
- Los nombres de los temas (Neón, Violeta, Sol…) son nombres propios y se quedan igual en inglés.
- La primera vez, el ring muestra el estado con animación de entrada.

## 5. Privacidad (de verdad)
- ❌ Sin Internet por defecto · ❌ sin analytics · ❌ sin cuentas
- ❌ No se leen los **contenidos** de las notificaciones (solo el nombre del paquete emisor)
- ✅ El clima (opcional) usa Open-Meteo sin clave; la ubicación solo se pide si lo activas
- ✅ Todo se guarda **en tu teléfono** (preferencias locales)

## 6. ¿Dudas o reportes?
Grupo de testers en Telegram: **https://t.me/+aqNAxPRv4L0wZWIx**

En la app: **Información → Reportar un problema** copia un diagnóstico mínimo
(versión, Android y modelo) listo para pegar en el grupo. Sin telemetría: el
reporte lo envías tú a mano.

¡Gracias por construir Aurora con nosotros! 🌠
