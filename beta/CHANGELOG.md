# Changelog

## v0.3.0-beta · *First light over the horizon* — 2026-12-16
El segundo verso de la serie. 🌅 Ahora Aurora Ring.

### Novedades principales
- **Nueva identidad**: la app se llama **Aurora Ring** (banner panorámico del
  amanecer sin recorte sobre negro, icono nuevo y frase «Inspired by iPhone ·
  Designed for Android»). El `applicationId` no cambia: actualiza sin perder
  tus ajustes.
- **Configuración rediseñada**: buscador de ajustes, **vista previa en vivo**
  del ring (con simulación de carga y batería baja), interruptores modernos,
  secciones reordenadas (Personalizar, Comportamiento, De un vistazo, Permisos,
  Posición y control, Información) y tarjetas con el color de tu tema.
- **De un vistazo** (nuevo): destellos breves en el centro del ring — hora y
  alarma cada 15 min–2 h, **clima** con Open-Meteo (solo si lo activas: pide
  Internet y ubicación solo para eso), momentos especiales (cargador, 100%,
  batería ≤20%) y **temporizador** visible (1/5/10/15 min).
- **Animaciones**: 8 estilos (Folding, Suave, Círculo, Rebote, **Giro,
  Desliza, Onda, Pop**), 4 velocidades (Rápida, Normal, Lenta y **Súper
  lenta**) e interruptores maestro y de animación de carga.
- **Adaptación al fondo**: el ring oscurece sus colores sobre apps claras
  (solo mide el brillo tras el ring, sin guardar capturas).
- **Carga más sutil**: glow azul suave y destello al completar la vuelta.
- **Inglés completo en la app**: selector **Sistema / Español / English** en
  Información, aplicado al instante (la web ya lo era).
- **Widgets renovados** (fondo degradado, halo y píldoras nuevas).
- **QA en Pixel y Xiaomi (MIUI 14)** con arreglos: salto de scroll en los
  ajustes, estado «Ring: activo», muestreo adaptativo reforzado y un crash en
  bucle de la detección de apps (heredado) corregido.

### Privacidad
Sin Internet por defecto, sin analítica, sin cuentas. El clima es la única
función con red y es **opcional** (Open-Meteo, sin clave; ubicación solo si
lo activas). No se leen contenidos de notificaciones: solo el paquete emisor
(para su ícono). Todo local.

### Conocido en esta beta
- MIUI puede resetear "Dibujar sobre otras apps" y desvincular la accesibilidad
  tras instalar/actualizar: si el ring no aparece o no se adapta al fondo,
  reactívalo en Ajustes → Accesibilidad (la app lo avisa en Permisos).
- El % de batería, el horario "No molestar" y el clima vienen **apagados** a propósito.
- Requiere Android 12+ (API 31).

## v0.2.0-beta · *Lights dancing in the sky* — 2026-12-15
Primera beta pública. 🌅

### Novedades principales
- **Ring de estado** en la esquina de la pantalla: batería (arco con color por
  nivel), señal, red (Wi‑Fi/4G/5G), música sonando e ícono de la app que notifica.
- **10 temas + combinaciones aleatorias** 🎲 y **Escenas** guardadas con nombre.
- **Gestos opcionales en el ring**: tocar = configuración · mantener = acciones
  rápidas (▶/⏸ y linterna). Modo "decorativo" si no quieres gestos.
- **% de batería** opcional dentro del ring.
- **Horario "No molestar"** para ocultar el ring automáticamente.
- **Ocultado por apps** (p. ej. bancos) con animación y sin dejar rastro de ventana.
- **Animación de entrada** configurable (4 estilos × 3 velocidades).
- **Tile de Ajustes rápidos**: un toque muestra/oculta el ring.
- **3 widgets** para el escritorio: ring en miniatura (tema/escenas), interruptor
  y acciones rápidas (media/linterna).
- **Zona segura**: el ring nunca tapa la barra de estado ni el hueco de cámara.
- **Feedback háptico** configurable.
- Pantalla **"Acerca de"** con la serie poética de versiones.

### Privacidad
Sin permiso de Internet, sin analítica, sin cuentas. No se leen contenidos de
notificaciones: solo el paquete emisor (para su ícono). Todo local.

### Conocido en esta beta
- MIUI puede resetear "Dibujar sobre otras apps" al reiniciar/actualizar.
- Requiere Android 12+ (API 31).

## v0.1.0 · *Lights dancing in the sky*
Primera versión interna (ring base, temas, apps ocultas, animaciones).
