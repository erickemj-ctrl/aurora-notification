package com.auroranotification.ring

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.content.res.Configuration
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Status ring (referencia visual: indicador circular del iPhone Duo).
 *
 * F15 — Animaciones elegibles:
 * - "unfold": nace de un punto y se desdobla como un círculo; sale el icono.
 * - "soft":   fundido con escala suave.
 * - "circle": el icono se desvanece y el hueco se cierra como un círculo.
 * - "spring": entrada con rebote elástico.
 * Velocidad configurable (rápida/normal/lenta). La salida es la inversa.
 */
class RingView(context: Context) : View(context) {

    private val density = resources.displayMetrics.density
    private fun dp(v: Float): Float = v * density

    /** Caja de diseño de los glifos; la escala real = ringSizePx / baseBoxPx. */
    private val baseBoxPx = dp(64f)

    // Geometría del anillo (proporciones de la referencia)
    private val strokeRatio = 0.067f
    // F81: geometría del número arriba (fracción de ringSizePx / de arcR)
    private val pctTopSize = 0.22f
    private val pctTopRadius = 0.86f

    /** F22b/F24: azul eléctrico de carga para el arco y el rayo central. */
    private val chargeColor = Color.rgb(56, 189, 248)

    /** F31: (eliminado en F83 — Aurora Ambient es el único sistema). */

    // ---------- F78: Aurora Ambient ----------
    /**
     * Aurora Ambient: el ring decide su color según el fondo real (≥3:1 de
     * contraste, matiz del usuario intacto — ver [AuroraAmbient]). La
     * semilla inicial es el modo oscuro del sistema hasta la primera muestra.
     */
    var ambientEnabled: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            if (value) {
                val night = (resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                ambientStab.seed(if (night) 0.1f else 0.9f, night, SystemClock.uptimeMillis())
                ambientY = ambientStab.smoothed
                ambientDark = ambientStab.isDark
                ambientReady = true
                ambientCache.clear()
            } else {
                ambientReady = false
                ambientCache.clear()
            }
            invalidate()
        }

    private val ambientStab = AuroraAmbient.LuminanceStabilizer()
    private var ambientY = 0.9f
    private var ambientDark = true
    private var ambientReady = false
    private var ambientKey = ""
    private val ambientCache = HashMap<Int, Int>()

    // F78: encogido en horizontal (0 = normal,1 = recogido)
    private var ambientShrink = 0f
    private var shrinkAnim: ValueAnimator? = null
    /** true mientras el ring está encogido (horizontal con Ambient). */
    var isAmbientShrunk = false
        private set

    fun setLightBackground(luminance: Float) {
        // F83: solo alimenta Aurora Ambient (el legacy F31 se eliminó)
        if (!ambientEnabled) return
        ambientStab.onSample(luminance, SystemClock.uptimeMillis())
        ambientY = ambientStab.smoothed
        ambientDark = ambientStab.isDark
        ambientReady = true
        invalidate()
    }

    /**
     * F78: color adaptado — con Ambient mantiene el MATIZ y ajusta la
     * luminancia hasta ≥3:1 contra el fondo medido (caché por color; la
     * clave incluye el tema para vaciarse al cambiar de tema).
     * F83: sin Ambient NO hay adaptación (el legacy F31 se eliminó — con
     * los dos sistemas a la vez los colores chocaban).
     */
    private fun adaptColor(c: Int): Int {
        if (ambientEnabled && ambientReady) {
            val key = "${ambientDark}:${(ambientY * 20).toInt()}:${RingTheme.current.hashCode()}"
            if (key != ambientKey) {
                ambientKey = key
                ambientCache.clear()
            }
            ambientCache[c]?.let { return it }
            val out = if (ambientDark) {
                // Fondo oscuro: aclara hasta ≥3:1 solo lo que no cumpla; los
                // colores translúcidos son tenues por diseño → intactos
                if (Color.alpha(c) < 200) c
                else AuroraAmbient.adaptColor(
                    c, AuroraAmbient.grayFromY(ambientY),
                    AuroraAmbient.MIN_RING_RATIO, lighten = true, chromaBoost = 0.92f
                )
            } else {
                // Fondo claro: oscurece manteniendo el matiz hasta ≥3:1
                AuroraAmbient.adaptColor(
                    c, AuroraAmbient.grayFromY(ambientY),
                    AuroraAmbient.MIN_RING_RATIO, lighten = false, chromaBoost = 1.25f
                )
            }
            ambientCache[c] = out
            return out
        }
        return c
    }

    /** F78: anima el encogido/desencogido en horizontal (los puntos se recogen). */
    fun setAmbientShrink(show: Boolean, animated: Boolean = true) {
        if (isAmbientShrunk == show) return
        android.util.Log.d("AuroraDbg", "ambientShrink -> $show (animated=$animated)")
        isAmbientShrunk = show
        shrinkAnim?.cancel()
        val target = if (show) 1f else 0f
        if (!animated) {
            ambientShrink = target
            invalidate()
            return
        }
        shrinkAnim = ValueAnimator.ofFloat(ambientShrink, target).apply {
            duration = 700
            interpolator = PathInterpolator(0.4f, 0f, 0.2f, 1f)
            addUpdateListener {
                ambientShrink = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    /** F24: colores con los que se iluminan los puntos al pasar el segmento viajero. */
    private val chargeDotColors = intArrayOf(
        Color.rgb(56, 189, 248),   // azul
        Color.rgb(45, 212, 191),   // turquesa
        Color.rgb(74, 222, 128),   // verde
        Color.rgb(250, 204, 21)    // amarillo
    )
    private val arcStart = -210.8f
    private val arcSweep = 241.6f

    // ---------- Contenido del centro (slot contextual) ----------
    sealed class CenterContent {
        object Wifi : CenterContent()
        data class Label(val text: String) : CenterContent()
        object Note : CenterContent()
        /** F22b: rayo de carga (mientras el cargador está conectado). */
        object Bolt : CenterContent()

        /** F30: destello temporal del modo vistazo (hora, clima, momentos…).
         *  F109: `progress` (0..1) dibuja un arco de progreso (pasos). */
        data class Glance(
            val kind: String,
            val text: String,
            val progress: Float = -1f,
        ) : CenterContent()
        data class AppIcon(val bmp: Bitmap) : CenterContent()

        /** F105: descarga en curso — icono de la app pulsante + lo que falta. */
        data class Download(val icon: Bitmap?, val text: String) : CenterContent()
    }

    // ---------- Tamaño y escala del icono ----------
    var ringSizePx: Float = dp(RingSettings.DEFAULT_SIZE_DP)
        set(value) {
            field = value
            requestLayout()
            invalidate()
        }

    var glyphScaleFactor: Float = 1f
        set(value) {
            field = value
            invalidate()
        }

    /** F16: mostrar el porcentaje de batería dentro del ring. */
    var showBatteryPct: Boolean = false
    /**
     * F64/F65: qué muestra la fila de puntos mientras carga:
     * 0 = clásico (estela) ·1 = nivel (1 punto por 25 %) ·2 = porcentaje + glow.
     */
    var dotsMode: Int = 0
        set(value) {
            field = value
            requestLayout()   // F70: el hueco del % aparece/desaparece
            invalidate()
        }
    /** F67: ajuste fino del % (solo modo Porcentaje): tamaño y altura. */
    var pctTextSize: Float = 0.281f
    var pctTextPos: Float = 0.86f
        set(value) {
            field = value
            invalidate()
        }
    /** F85: desplazamiento horizontal del % (-0,30..0,30 de arcR;0 = centrado). */
    var pctTextX: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    // ---------- F81: porcentaje ARRIBA con anillo partido ----------
    /**
     * Opt-in (default OFF — si el usuario no lo elige, todo sigue igual):
     * el número de batería (solo dígitos) se ve ARRIBA en un hueco que parte
     * el anillo en dos. Al conectar el cargador el número RUEDA por el arco
     * hasta su sitio de abajo y el anillo se vuelve a unir detrás; al
     * desconectar, la animación inversa.
     */
    var pctTop: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            requestLayout()   // F81: el hueco del % de abajo aparece/desaparece
            syncPctTop(rollAnimate = false)
        }
    private var pctGap = 0f        // 0..1 apertura del hueco superior
    private var pctRoll = 0f       // 0 = número arriba · 1 = abajo (rodando)
    private var pctNumAlpha = 0f   // 0..1 visibilidad del número
    private var pctGapAnim: ValueAnimator? = null
    private var pctRollAnim: ValueAnimator? = null
    private var pctAlphaAnim: ValueAnimator? = null
    private var lastPctTopLog = 0L

    /**
     * F81: mueve hueco/rodada/alpha hacia su objetivo con animación suave
     * (PathInterpolator0,4/0/0,2/1 igual que Ambient y el badge).
     * [rollAnimate]=true rueda el número (conectar/desconectar cargador);
     * al activarlo desde el menú el número aparece ya en su sitio.
     */
    private fun syncPctTop(rollAnimate: Boolean) {
        val gapT = if (pctTop && !status.charging) 1f else 0f
        val alphaT = if (pctTop) 1f else 0f
        val rollT = if (pctTop && status.charging) 1f else 0f
        android.util.Log.d(
            "AuroraDbg",
            "F81 sync top=$pctTop chg=${status.charging} anim=$rollAnimate -> gap=$gapT alpha=$alphaT roll=$rollT"
        )
        val ease = PathInterpolator(0.4f, 0f, 0.2f, 1f)
        // F40: con las animaciones del ring desactivadas, cambio instantáneo
        if (!RingSettings.animEnabled(context)) {
            pctGapAnim?.cancel(); pctRollAnim?.cancel(); pctAlphaAnim?.cancel()
            pctGap = gapT; pctNumAlpha = alphaT
            if (pctTop) pctRoll = rollT
            invalidate()
            return
        }
        pctAlphaAnim?.cancel()
        pctAlphaAnim = ValueAnimator.ofFloat(pctNumAlpha, alphaT).apply {
            duration = 450; interpolator = ease
            addUpdateListener { pctNumAlpha = it.animatedValue as Float; invalidate() }
            start()
        }
        pctGapAnim?.cancel()
        pctGapAnim = ValueAnimator.ofFloat(pctGap, gapT).apply {
            // abrir = suave y pausado (como Ambient); cerrar = más rápido,
            // se "come" el número mientras el aro se une
            duration = if (gapT > pctGap) 700 else 550
            interpolator = ease
            addUpdateListener { pctGap = it.animatedValue as Float; invalidate() }
            start()
        }
        if (rollAnimate) {
            pctRollAnim?.cancel()
            pctRollAnim = ValueAnimator.ofFloat(pctRoll, rollT).apply {
                duration = 900; interpolator = ease
                addUpdateListener { pctRoll = it.animatedValue as Float; invalidate() }
                start()
            }
        } else {
            // al activar desde el menú: coloca el número ya en su sitio
            // (arriba, o abajo si está cargando); al desactivar se queda
            // donde esté — se dibuja con alpha0 en nada
            pctRollAnim?.cancel()
            if (pctTop) pctRoll = rollT
        }
    }

    /** F16: gestos — tocar abre la configuración; mantener = acciones rápidas. */
    var onTap: (() -> Unit)? = null
    var onLongPress: (() -> Unit)? = null

    // ---------- F51: segundo ring de multimedia debajo del principal ----------
    /** La ventana mide alto extra (gap + ring de media) mientras esté activo. */
    var mediaActive = false
        private set
    private var mediaAppear = 0f        // 0..1 despliegue del ring de media
    private var dotDrop = 0f            // 0..1 recorrido del punto (1 = ya en el ring de media)
    private var dotTraveling = false    // el punto fuente (índice 2) está ausente del ring principal
    private var mediaIconIsPlay = false // F52: ▶ = PAUSADO (toca para reproducir) · ⏸ = SONANDO
    private var mediaIconPrev: Boolean? = null
    private var mediaIconTransition = 1f
    private var mediaAnimator: ValueAnimator? = null
    var onMediaTap: (() -> Unit)? = null

    private val mediaIconAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 280
        interpolator = DecelerateInterpolator()
        addUpdateListener {
            mediaIconTransition = it.animatedValue as Float
            invalidate()
        }
    }

    /** Altura extra bajo el ring principal (música, pila y brújula) — clamp y medida. */
    fun mediaExtraPx(): Float {
        var extra = 0f
        if (mediaActive) {
            extra += dp(10f) + mediaBubbleSize()
            // F54: la pila de controles (2 círculos del tamaño del de reproducción)
            // con margen para el borde — mientras sea visible
            if (skipRevealed || skipDrop > 0f) {
                extra += dp(18f) + 4f * skipCtrlRadius()
            }
        }
        // F58: burbuja de brújula del tamaño del ring principal
        if (compassBubble) extra += dp(10f) + ringSizePx
        // F61/F115/F116b: burbujas de acciones rápidas apiladas (N, con aire:
        //22 dp al ring +14 dp entre burbujas — debe cuadrar con qaTargets)
        if (qaActive && qaCount > 0) {
            extra += dp(22f) + qaCount * ringSizePx + (qaCount - 1) * dp(14f)
        }
        // F63: burbuja de mensaje 💬 (la última de la pila) — F77: solo el
        // disco (sin panel de texto), el contenido se ve al tocar
        if (msgActive) extra += dp(10f) + ringSizePx
        // F121: burbuja de aviso de accesos (cámara/micro/ubicación)
        if (privacyEmoji != null) extra += privacyExtraPx()
        // F119: píldora de llamada (último slot de la pila)
        if (callActive) extra += callExtraPx()
        // F107: pila de chips de suma de tiempo (+1/+5/+10 min)
        if (addTimeVisible) extra += dp(8f) + 3f * dp(34f) + 2f * dp(5f)
        return extra
    }

    /**
     * F70 — Hueco bajo el ring para que el porcentaje (solo modo Porcentaje)
     * no se corte a la máxima altura: se reserva el peor caso (altura1,0 y
     * tamaño0,40) más el bloom del glow y margen. La ventana crece hacia
     * abajo (anclada arriba) y el hueco es transparente.
     */
    fun pctExtraPx(): Float {
        if (!status.charging && !msgPersist) return 0f   // F70/F75/F76
        var extra = 0f
        // F81: con el % arriba el número también ocupa el sitio de abajo
        // mientras carga — la ventana debe reservar su hueco igual
        if ((dotsMode == 2 || pctTop) && status.charging) {
            val saved = textPaint.textSize
            textPaint.textSize = ringSizePx * 0.40f            // peor caso del slider
            val off = -(textPaint.descent() + textPaint.ascent()) / 2f
            textPaint.textSize = saved
            val stroke = ringSizePx * strokeRatio
            // base máxima = c + arcR + off; la ventana mide2c → off - stroke/2
            extra = max(0f, off - stroke / 2f + ringSizePx * 0.085f) + dp(4f)
        }
        if (msgPersist) {
            // F75: hueco para el badge debajo del % (peor caso: pos1,0 y size0,40)
            // — solo mientras carga (F76: si no, se queda en su slot)
            val c2 = ringSizePx / 2f
            val arcR2 = c2 - ringSizePx * strokeRatio / 2f
            val br = ringSizePx * 0.055f
            if (status.charging) {
                val pctPy = c2 + arcR2                        // % en la altura máxima
                val glyphHalf = ringSizePx * 0.40f * 0.36f
                val belowBottom = pctPy + glyphHalf + br * 2f + dp(4f)
                extra = max(extra, belowBottom - ringSizePx + dp(3f))
            }
            // F76: también en su SLOT aunque no cargue — en el punto de100°
            // el badge bajaba1,3 px por debajo del borde y se cortaba
            val slotBottom = c2 + arcR2 * 0.985f + br      // sin(80°)=0.985
            extra = max(extra, slotBottom - ringSizePx + dp(3f))
        }
        // F76: durante la animación de vuelta al slot sigue haciendo falta
        // el hueco "debajo del %" (la ventana no debe encoger a mitad de vuelo)
        if (msgPersist && msgBadgeAnim?.isRunning == true) {
            val c2 = ringSizePx / 2f
            val arcR2 = c2 - ringSizePx * strokeRatio / 2f
            val pctPy = c2 + arcR2
            val glyphHalf = ringSizePx * 0.40f * 0.36f
            val br = ringSizePx * 0.055f
            val belowBottom = pctPy + glyphHalf + br * 2f + dp(4f)
            extra = max(extra, belowBottom - ringSizePx + dp(3f))
        }
        return extra
    }

    /**
     * F51 — Aparece el ring de multimedia: UNO de los puntos del ring principal
     * (índice 2, el de 100°) baja hasta la posición del ring de media y ahí
     * se desdobla con la animación "folding" (840 ms en total).
     */
    fun showMediaRing(animated: Boolean = true) {
        if (mediaActive && mediaAppear >= 1f) return
        mediaActive = true
        requestLayout()   // la ventana crece hacia abajo (anclada arriba)
        mediaAnimator?.cancel()
        if (!animated) {
            dotDrop = 1f
            mediaAppear = 1f
            dotTraveling = true
            invalidate()
            return
        }
        mediaAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 840
            interpolator = LinearInterpolator()
            addUpdateListener {
                val t = it.animatedValue as Float
                if (t < 0.45f) {
                    // caída con aceleración (gravedad)
                    val u = t / 0.45f
                    dotDrop = u * u
                    mediaAppear = 0f
                } else {
                    // despliegue "folding" del ring de media
                    dotDrop = 1f
                    val u = (t - 0.45f) / 0.55f
                    mediaAppear = 1f - (1f - u) * (1f - u)
                }
                dotTraveling = true
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    dotDrop = 1f
                    mediaAppear = 1f
                    invalidate()
                }
            })
            start()
        }
    }

    /** F51 — El ring de media se pliega, el punto vuelve a su sitio y la ventana colapsa. */
    fun hideMediaRing(animated: Boolean = true) {
        if (!mediaActive) return
        // F53: los controles de skip se pliegan junto al ring (pausa +1 min, etc.)
        if (animated) {
            hideSkipDots()
        } else {
            skipAnimator?.cancel()
            skipDrop = 0f
            skipRevealed = false
        }
        mediaAnimator?.cancel()
        if (!animated) {
            mediaActive = false
            mediaAppear = 0f
            dotDrop = 0f
            dotTraveling = false
            requestLayout()
            invalidate()
            return
        }
        mediaAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 640
            interpolator = LinearInterpolator()
            addUpdateListener {
                val t = it.animatedValue as Float
                if (t < 0.55f) {
                    val u = t / 0.55f
                    mediaAppear = 1f - u * u
                } else {
                    mediaAppear = 0f
                    val u = (t - 0.55f) / 0.45f
                    val s = u * u * (3f - 2f * u)   // smoothstep
                    dotDrop = 1f - s
                }
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    mediaActive = false
                    mediaAppear = 0f
                    dotDrop = 0f
                    dotTraveling = false
                    requestLayout()
                    invalidate()
                }
            })
            start()
        }
    }

    /** F56: progreso de la canción (0..1) — el arco del ring de media se "consume". */
    private var mediaProgress = -1f

    /** F60: portada del álbum mostrada dentro de la burbuja de música. */
    private var albumArt: Bitmap? = null

    fun setAlbumArt(bmp: Bitmap?) {
        if (bmp === albumArt) return
        albumArt = bmp
        if (mediaActive) invalidate()
    }

    fun setMediaProgress(p: Float) {
        if (p == mediaProgress) return
        mediaProgress = p
        if (mediaActive) invalidate()
    }

    /** Icono del ring de media (morph 280 ms). */
    private fun setMediaPlayingIcon(playing: Boolean) {
        // F52: icono convencional — ⏸ mientras suena, ▶ cuando está parado
        val showsPlay = !playing
        if (showsPlay == mediaIconIsPlay) return
        mediaIconPrev = mediaIconIsPlay
        mediaIconIsPlay = showsPlay
        mediaIconTransition = 0f
        mediaIconAnimator.cancel()
        mediaIconAnimator.start()
    }

    // ---------- F52: puntos de skip (⏮/⏭) que bajan al mantener pulsado ----------
    private var skipDrop = 0f            // 0..1 recorrido de los dos puntos de skip
    private var skipRevealed = false     // true mientras los puntos están bajos/animándose
    private var skipAnimator: ValueAnimator? = null
    private var mediaLongPressFired = false
    private var pendingSkipControl = 0   // F53: control bajo el dedo en DOWN (+1/-1)
    var onSkip: ((next: Boolean) -> Unit)? = null   // true = siguiente · false = anterior

    private val mediaLongPressRunnable = Runnable {
        mediaLongPressFired = true
        performHaptic()
        // F53: pulsación larga = alternar la pila de controles de skip
        if (skipRevealed) hideSkipDots() else showSkipDots()
    }

    /** Bajan los dos puntos restantes (índices 1 y 3) hasta debajo del ring de media.
     *  F53: se quedan ahí (persistentes) hasta otra pulsación larga o al plegarse el ring. */
    private fun showSkipDots() {
        if (skipRevealed) return
        skipRevealed = true
        requestLayout()   // F52: la ventana crece con la fila de skip (no recortar)
        skipAnimator?.cancel()
        skipAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 300
            interpolator = LinearInterpolator()
            addUpdateListener {
                val t = it.animatedValue as Float
                skipDrop = t * t   // caída con gravedad
                invalidate()
            }
            start()
        }
    }

    /** Al soltar: los puntos vuelven volando a sus huecos del ring principal. */
    private fun hideSkipDots() {
        if (!skipRevealed) return
        skipAnimator?.cancel()
        skipAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 300
            interpolator = LinearInterpolator()
            addUpdateListener {
                val t = it.animatedValue as Float
                val s = t * t * (3f - 2f * t)   // smoothstep de vuelta
                skipDrop = 1f - s
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    skipDrop = 0f
                    skipRevealed = false
                    requestLayout()   // F52: la ventana colapsa sin la fila de skip
                    invalidate()
                }
            })
            start()
        }
    }

    /** F59: Ø de la burbuja de música — el original ×1,25 (0,56 → 0,70 del ring). */
    private fun mediaBubbleSize(): Float = ringSizePx * 0.70f

    /** F54/F59: radio del control de skip — MISMO diámetro exterior que el ring de
     *  reproducción (descontando la mitad del borde). */
    private fun skipCtrlRadius(): Float {
        val msz = mediaBubbleSize()
        return msz * 0.5f - msz * 0.07f / 2f
    }

    /** F53: pila vertical de controles — (adelantar, atrasar) bajo el ring de media. */
    private fun skipTargets(): Pair<Pair<Float, Float>, Pair<Float, Float>> {
        val msz = mediaBubbleSize()
        val mcx = ringSizePx / 2f
        val mcy = ringSizePx + dp(10f) + msz / 2f
        val ctrlR = skipCtrlRadius()
        val yFwd = mcy + msz / 2f + dp(8f) + ctrlR
        val yBack = yFwd + 2f * ctrlR + dp(8f)
        return Pair(Pair(mcx, yFwd), Pair(mcx, yBack))
    }

    /** Devuelve +1 (adelantar), -1 (atrasar) si (x,y) está sobre un control de skip. */
    private fun skipHitTest(x: Float, y: Float): Int {
        val (f, b) = skipTargets()
        val hit = skipCtrlRadius() * 1.3f
        val df = (x - f.first).let { it * it } + (y - f.second).let { it * it }
        if (df <= hit * hit) return 1
        val db = (x - b.first).let { it * it } + (y - b.second).let { it * it }
        if (db <= hit * hit) return -1
        return 0
    }

    // ---------- F58: brújula en su propia burbuja (tamaño del ring principal) ----------
    private var compassUntil = 0L
    private var compassHeading = 0f   // grados 0..360 (norte magnético)
    private var compassBubble = false // el slot de brújula existe (la ventana crece)
    private var compassAppear = 0f    // 0..1 despliegue de la burbuja
    private var compassDrop = 0f      // 0..1 caída del punto (índice 0)
    private var compassPointOut = false
    private var compassAnimator: ValueAnimator? = null
    private val compassTicker = object : Runnable {
        override fun run() {
            if (SystemClock.uptimeMillis() < compassUntil) {
                invalidate()
                postDelayed(this, 50)
            } else if (compassBubble) {
                hideCompass(animated = true)   // se pliega a los 6 s
            }
        }
    }

    /** F58: la brújula baja desde el punto 0 del ring y se despliega en su
     *  burbuja (Ø del ring principal). Si ya está visible, solo extiende el tiempo. */
    fun showCompass(durationMs: Long = 6000L) {
        compassUntil = SystemClock.uptimeMillis() + durationMs
        removeCallbacks(compassTicker)
        post(compassTicker)
        if (compassBubble) {
            invalidate()
            return
        }
        compassBubble = true
        requestLayout()
        compassAnimator?.cancel()
        compassAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 840
            interpolator = LinearInterpolator()
            addUpdateListener {
                val t = it.animatedValue as Float
                if (t < 0.45f) {
                    val u = t / 0.45f
                    compassDrop = u * u
                    compassAppear = 0f
                } else {
                    compassDrop = 1f
                    val u = (t - 0.45f) / 0.55f
                    compassAppear = 1f - (1f - u) * (1f - u)
                }
                compassPointOut = true
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    compassDrop = 1f
                    compassAppear = 1f
                    invalidate()
                }
            })
            start()
        }
    }

    /** F58: la burbuja se pliega y el punto vuelve a su hueco (o reset instantáneo). */
    fun hideCompass(animated: Boolean = true) {
        if (!compassBubble) return
        removeCallbacks(compassTicker)
        compassAnimator?.cancel()
        if (!animated) {
            compassBubble = false
            compassAppear = 0f
            compassDrop = 0f
            compassPointOut = false
            requestLayout()
            invalidate()
            return
        }
        compassAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 640
            interpolator = LinearInterpolator()
            addUpdateListener {
                val t = it.animatedValue as Float
                if (t < 0.55f) {
                    val u = t / 0.55f
                    compassAppear = 1f - u * u
                } else {
                    compassAppear = 0f
                    val u = (t - 0.55f) / 0.45f
                    val s = u * u * (3f - 2f * u)
                    compassDrop = 1f - s
                }
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    compassBubble = false
                    compassAppear = 0f
                    compassDrop = 0f
                    compassPointOut = false
                    requestLayout()
                    invalidate()
                }
            })
            start()
        }
    }

    fun compassShowing(): Boolean = compassBubble

    // ---------- F61: acciones rápidas — DOS puntos se separan del ring ----------
    // Al mantener pulsado el ring principal, los puntos índices 1 y 3 (80° y 120°)
    // bajan con gravedad y se desdoblan en dos burbujas (Ø del ring) con los
    // glifos ⏱ (temporizador) y 🧭 (brújula) — mismo despliegue "folding" que
    // la música (F51) y la brújula (F58). Se pliegan a los 6 s.
    private var qaActive = false
    private val qaDrop = FloatArray(7)   // 0..1 recorrido del punto (F61b; F115: hasta7)
    private val qaAppear = FloatArray(7) // 0..1 despliegue de cada burbuja
    /** F115: acciones seleccionadas para el ring (máx.4, intercambiables). */
    var qaActions: List<String> = listOf("timer", "compass")
    /** F115: icono de la app favorita (burbuja 📱) — lo carga el servicio. */
    var qaAppIcon: android.graphics.Bitmap? = null
    val qaCount: Int get() = qaActions.size
    private var qaPointOut = false // los puntos 1 y 3 están fuera del ring
    private var qaAnimator: ValueAnimator? = null
    private var qaUntil = 0L
    private var pendingQa = 0      // burbuja bajo el dedo (1=⏱, 2=🧭)
    private var qaCascade = false  // F61b: cascada de elección en curso
    private var qaPendingCompass = false // F61b: abrir la brújula al terminar la cascada
    var onQuickCountdown: (() -> Unit)? = null
    var onQuickCompass: (() -> Unit)? = null
    // F115: nuevas acciones rápidas (intercambiables)
    var onQuickTorch: (() -> Unit)? = null
    var onQuickWeather: (() -> Unit)? = null
    var onQuickApp: (() -> Unit)? = null
    var onQuickDnd: (() -> Unit)? = null
    var onQuickCamera: (() -> Unit)? = null

    // ---------- F107: chips de SUMA de tiempo sobre la cuenta atrás ----------
    // Tocar el contador en marcha (centro del ring) abre tres chips debajo del
    // ring: +1 · +5 · +10 min. SUMAN a lo que queda (no reinician el contador)
    // y se cierran solos a los6 s o al tocar fuera. La ventana crece mientras
    // están visibles (mismo criterio que las burbujas F61).
    var addTimeVisible = false
        private set
    var onAddTime: ((Int) -> Unit)? = null
    private var pendingAddChip = 0
    private val addTimeChips = intArrayOf(1, 5, 10)
    private val addTimeHide = Runnable { setAddTimeVisible(false) }

    fun setAddTimeVisible(v: Boolean) {
        if (addTimeVisible == v) return
        addTimeVisible = v
        if (!v) {
            removeCallbacks(addTimeHide)
            pendingAddChip = 0
        }
        requestLayout()   // la ventana crece/encoge con los chips
        invalidate()
    }

    /** F107: abre los chips (solo con cuenta atrás en marcha) y se cierra a los6 s. */
    fun showAddTime() {
        if (status.countdownRemainingMs <= 0) return
        setAddTimeVisible(true)
        removeCallbacks(addTimeHide)
        postDelayed(addTimeHide, 6000L)
    }

    /** F107: los3 chips en pila vertical bajo el ring — el ancho de la ventana
     *  es ringSizePx, así que no caben en fila. */
    private fun addTimeRects(): List<RectF> {
        val w = ringSizePx
        val h = dp(34f)
        val gap = dp(5f)
        val top = ringSizePx + dp(8f)
        return addTimeChips.indices.map { i ->
            val y = top + i * (h + gap)
            RectF(0f, y, w, y + h)
        }
    }

    private fun addTimeHitTest(x: Float, y: Float): Int {
        val rs = addTimeRects()
        for (i in rs.indices) if (rs[i].contains(x, y)) return i + 1
        return 0
    }

    /** F107: ¿el toque cae en el centro del ring (donde está el contador)? */
    private fun inCenterArea(x: Float, y: Float): Boolean {
        val c = ringSizePx / 2f
        val dx = x - c
        val dy = y - c
        val rad = ringSizePx * 0.42f
        return dx * dx + dy * dy <= rad * rad
    }

    private val qaTicker = object : Runnable {
        override fun run() {
            if (SystemClock.uptimeMillis() < qaUntil) {
                postDelayed(this, 250)
            } else if (qaActive && !qaCascade) {
                hideQuickActionsDots(animated = true)   // auto-cierre a los 6 s
            }
        }
    }

    fun quickActionsShowing(): Boolean = qaActive

    private fun qaReset() {
        qaActive = false
        for (i in qaAppear.indices) {
            qaAppear[i] = 0f
            qaDrop[i] = 0f
        }
        qaPointOut = false
        qaCascade = false
        qaPendingCompass = false
    }

    /** F61b: estado de pliegue de UNA burbuja (misma curva del pliegue original):
     *  u 0..1 → (aparece, caída). Fase 1 (0-55%) se enrolla; fase 2 el punto vuela. */
    private fun qaFoldState(u: Float): Pair<Float, Float> =
        if (u < 0.55f) {
            val p = u / 0.55f
            Pair(1f - p * p, 1f)
        } else {
            val p = (u - 0.55f) / 0.45f
            val s = p * p * (3f - 2f * p)   // smoothstep de vuelta
            Pair(0f, 1f - s)
        }

    /** F61: bajan los dos puntos y ahí se despliegan las burbujas (840 ms). */
    fun showQuickActionsDots(animated: Boolean = true) {
        qaUntil = SystemClock.uptimeMillis() + 6000L
        removeCallbacks(qaTicker)
        post(qaTicker)
        val n = qaCount
        if (qaActive && (0 until n).all { qaAppear[it] >= 1f }) {
            invalidate()
            return
        }
        qaActive = true
        qaCascade = false
        qaPendingCompass = false
        requestLayout()   // la ventana crece hacia abajo
        qaAnimator?.cancel()
        if (!animated) {
            for (i in 0 until n) {
                qaDrop[i] = 1f
                qaAppear[i] = 1f
            }
            qaPointOut = true
            invalidate()
            return
        }
        // F115: con más burbujas la animación se alarga (90 ms por burbuja)
        val totalMs = 840f + (n - 2).coerceAtLeast(0) * 90f
        qaAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = totalMs.toLong()
            interpolator = LinearInterpolator()
            addUpdateListener {
                val t = it.animatedValue as Float
                if (t < 0.45f) {
                    // caída con aceleración (gravedad) de los DOS puntos
                    val u = t / 0.45f
                    val d = u * u
                    qaDrop[0] = d
                    if (n > 1) qaDrop[1] = d
                    for (i in 0 until n) qaAppear[i] = 0f
                } else {
                    for (i in 0 until n) qaDrop[i] = 1f
                    // despliegue "folding" ESCALONADO: cada burbuja90 ms
                    // después que la anterior (F115)
                    val ms = t * totalMs
                    for (i in 0 until n) {
                        val ui = ((ms - 450f - i * 90f) / 550f).coerceIn(0f, 1f)
                        qaAppear[i] = 1f - (1f - ui) * (1f - ui)
                    }
                }
                qaPointOut = true
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    for (i in 0 until n) {
                        qaDrop[i] = 1f
                        qaAppear[i] = 1f
                    }
                    invalidate()
                }
            })
            start()
        }
    }

    /** F61: las burbujas se pliegan a la vez (auto-cierre, toggle, ocultar el ring). */
    fun hideQuickActionsDots(animated: Boolean = true) {
        if (!qaActive) return
        removeCallbacks(qaTicker)
        qaAnimator?.cancel()
        if (!animated) {
            qaReset()
            requestLayout()
            invalidate()
            return
        }
        qaAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 640
            interpolator = LinearInterpolator()
            addUpdateListener {
                val t = it.animatedValue as Float
                val n = qaCount
                if (t < 0.55f) {
                    val u = t / 0.55f
                    val a = 1f - u * u
                    for (i in 0 until n) qaAppear[i] = a
                } else {
                    for (i in 0 until n) qaAppear[i] = 0f
                    val u = (t - 0.55f) / 0.45f
                    val s = u * u * (3f - 2f * u)   // smoothstep de vuelta
                    val d = 1f - s
                    for (i in 0 until n) qaDrop[i] = d
                }
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    qaReset()
                    requestLayout()
                    invalidate()
                }
            })
            start()
        }
    }

    /** F61b — Al elegir una burbuja: las demas se enrollan primero (900 ms) y
     *  la elegida la sigue300 ms después. Si la elegida es 🧭, la brújula
     *  viva (F58) se abre al terminar la cascada. F115: vale para N burbujas. */
    private fun cascadeHide(chosen: Int) {   // chosen = índice en qaActions
        if (!qaActive || qaCascade) return
        qaCascade = true
        removeCallbacks(qaTicker)
        qaAnimator?.cancel()
        val n = qaCount
        if (qaActions.getOrNull(chosen) == "compass") qaPendingCompass = true
        qaAnimator = ValueAnimator.ofFloat(0f, 1200f).apply {
            duration = 1200
            interpolator = LinearInterpolator()
            addUpdateListener {
                val t = it.animatedValue as Float
                for (i in 0 until n) {
                    val delay = if (i == chosen) 300f else 0f
                    val (a, d) = qaFoldState(((t - delay) / 900f).coerceIn(0f, 1f))
                    qaAppear[i] = a
                    qaDrop[i] = d
                }
                qaPointOut = true
                invalidate()
            }
            var canceled = false
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationCancel(animation: android.animation.Animator) {
                    canceled = true
                }
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (canceled) return
                    val openCompass = qaPendingCompass
                    qaReset()
                    requestLayout()
                    invalidate()
                    if (openCompass) onQuickCompass?.invoke()
                }
            })
            start()
        }
    }

    /** F61/F115: posiciones de las burbujas — apiladas bajo todo lo demás. */
    private fun qaTargets(): List<Pair<Float, Float>> {
        var baseY = ringSizePx
        if (mediaActive) {
            baseY += dp(10f) + mediaBubbleSize()
            if (skipRevealed || skipDrop > 0f) baseY += dp(18f) + 4f * skipCtrlRadius()
        }
        if (compassBubble) baseY += dp(10f) + ringSizePx
        val cx = ringSizePx / 2f
        // F116b: más aire —22 dp del ring a la primera burbuja y14 dp
        // entre burbujas (antes10/8 y se veían superpuestas).
        val step = ringSizePx + dp(14f)
        return (0 until qaCount).map { k ->
            Pair(cx, baseY + dp(22f) + ringSizePx / 2f + k * step)
        }
    }

    /** F61: n+1 = sobre la burbuja n (1-based) · 0 = en otro sitio. */
    private fun qaHitTest(x: Float, y: Float): Int {
        val targets = qaTargets()
        val hit = ringSizePx / 2f
        for (i in targets.indices) {
            val dx = x - targets[i].first
            val dy = y - targets[i].second
            if (dx * dx + dy * dy <= hit * hit) return i + 1
        }
        return 0
    }

    /** F115: ejecuta la acción de la burbuja i POR ID (no por posición). */
    private fun dispatchQuickAction(i: Int) {
        when (qaActions.getOrNull(i)) {
            "timer" -> onQuickCountdown?.invoke()
            // 🧭 NO se dispara aquí: se abre al terminar de enrollarse la
            // cascada (qaPendingCompass), igual que siempre.
            "torch" -> onQuickTorch?.invoke()
            "weather" -> onQuickWeather?.invoke()
            "app" -> onQuickApp?.invoke()
            "dnd" -> onQuickDnd?.invoke()
            "camera" -> onQuickCamera?.invoke()
        }
    }

    // ---------- F63: punto de mensaje (vista previa opcional, toggle OFF) ----------
    private var msgActive = false
    private var msgDrop = 0f        // 0..1 recorrido del punto que baja
    private var msgAppear = 0f      // 0..1 despliegue de la burbuja 💬
    private var msgPointOut = false // el punto está fuera del ring
    private var msgSource = 2       // índice del punto (ángulo60 + i*20)
    private var msgCount = 0        // no leídos (badge)
    private var msgUntil = 0L
    private var pendingMsg = false  // dedo sobre la burbuja en DOWN
    private var msgIcon: Bitmap? = null // F63b: icono de la app emisora
    // F74/F75/F76: badge mientras carga y su animación
    var msgAutoCloseS: Int = 30          // -1 = no cerrar sola
    var msgBadgePersistent: Boolean = true
    private var msgAppColor: Int? = null // color de marca (null = acento tema)
    private var msgPulseAt = 0L          // destello al terminar de desplegarse
    private var msgPersist = false       // badge en el punto tras cerrar
    private var msgPersistCount = 0
    private var msgDownY = 0f            // gesto: arrastre sobre la burbuja
    private var msgBadgeT = 1f
    private var msgBadgeAnim: ValueAnimator? = null
    private var msgAnimator: ValueAnimator? = null
    var onMessageTap: (() -> Unit)? = null

    private val msgTicker = object : Runnable {
        override fun run() {
            if (SystemClock.uptimeMillis() < msgUntil) {
                postDelayed(this, 250)
            } else if (msgActive) {
                hideMessageDot(animated = true)   // auto-cierre a los30 s
            }
        }
    }

    fun messageShowing(): Boolean = msgActive

    // ---------- F89: burbuja clickeable aunque el ring esté decorativo ----------
    /** Centro de la burbuja 💬 en coordenadas de la vista (slot final). */
    fun messageSlotCenter(): FloatArray = floatArrayOf(ringSizePx / 2f, msgTargetY())

    /** Radio del área de toque de la burbuja (el mismo círculo que msgHitTest). */
    fun messageHitRadius(): Float = ringSizePx / 2f

    /** ¿Hay burbuja dibujándose ahora? (en horizontal encogido no se dibuja). */
    fun messageTouchable(): Boolean = msgActive && ambientShrink <= 0.01f

    /** F89: la ventana cambió de tamaño (la pila crece/encoge) → avisar al servicio. */
    var onBoundsChanged: (() -> Unit)? = null

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        onBoundsChanged?.invoke()
    }

    /** F63: baja un punto LIBRE a la burbuja 💬. false = no hay hueco. */
    fun showMessageDot(count: Int): Boolean {
        msgCount = count
        msgPersist = false          // F74: la burbuja sustituye al badge
        msgPersistCount = 0
        if (msgActive) {
            msgUntil = msgTouchUntil()
            removeCallbacks(msgTicker)
            post(msgTicker)
            invalidate()
            return true
        }
        val slotBusy = booleanArrayOf(
            compassPointOut,                                    // i0 (60°) — brújula
            skipRevealed || skipDrop > 0f || qaActive || qaPointOut, // i1 (80°) — skip/qa
            mediaActive || dotTraveling,                         // i2 (100°) — música
            skipRevealed || skipDrop > 0f || qaActive || qaPointOut, // i3 (120°) — skip/qa
        )
        val src = listOf(2, 1, 3, 0).firstOrNull { !slotBusy[it] } ?: return false
        msgSource = src
        msgActive = true
        msgPointOut = true
        msgUntil = msgTouchUntil()
        removeCallbacks(msgTicker)
        post(msgTicker)
        requestLayout()   // la ventana crece con el slot del mensaje
        msgAnimator?.cancel()
        msgAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 840
            interpolator = LinearInterpolator()
            addUpdateListener {
                val t = it.animatedValue as Float
                if (t < 0.45f) {
                    val u = t / 0.45f
                    msgDrop = u * u            // caída con gravedad
                    msgAppear = 0f
                } else {
                    msgDrop = 1f
                    val u = (t - 0.45f) / 0.55f
                    msgAppear = 1f - (1f - u) * (1f - u)   // despliegue "folding"
                }
                msgPointOut = true
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    msgDrop = 1f
                    msgAppear = 1f
                    msgPulseAt = SystemClock.uptimeMillis()   // F74: destello
                    invalidate()
                }
            })
            start()
        }
        return true
    }

    /** F63: actualiza el contador del badge (0 = sin badge). */
    fun setMessageCount(count: Int) {
        val hadPersist = msgPersist
        msgCount = count
        if (count == 0) {            // F74: visto → se apaga también el badge
            msgPersist = false
            msgPersistCount = 0
            msgBadgeAnim?.cancel()
        }
        if (msgActive || msgPersist || hadPersist) invalidate()
        if (hadPersist && !msgPersist) requestLayout()   // F75: la ventana encoge
    }

    /** F63b: icono de la app emisora que se muestra en la burbuja 💬. */
    fun setMessageIcon(icon: Bitmap?) {
        msgIcon = icon
        if (msgActive) invalidate()
    }

    /** F74: color de marca de la app emisora (null = acento del tema). */
    fun setMessageAppColor(color: Int?) {
        msgAppColor = color
        if (msgActive || msgPersist) invalidate()
    }

    /** F63: la burbuja 💬 se pliega y el punto vuelve a su hueco. */
    fun hideMessageDot(animated: Boolean = true) {
        if (!msgActive) return
        removeCallbacks(msgTicker)
        msgAnimator?.cancel()
        if (!animated) {
            msgReset()
            requestLayout()
            invalidate()
            return
        }
        msgAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 640
            interpolator = LinearInterpolator()
            addUpdateListener {
                val t = it.animatedValue as Float
                if (t < 0.55f) {
                    val u = t / 0.55f
                    msgAppear = 1f - u * u
                } else {
                    msgAppear = 0f
                    val u = (t - 0.55f) / 0.45f
                    val s = u * u * (3f - 2f * u)
                    msgDrop = 1f - s
                }
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    msgReset()
                    requestLayout()
                    invalidate()
                }
            })
            start()
        }
    }

    private fun msgReset() {
        msgActive = false
        msgAppear = 0f
        msgDrop = 0f
        msgPointOut = false
        // F74: si queda algún no leído (y la vista previa sigue activa), el
        // punto del ring conserva el contador como badge persistente.
        if (msgBadgePersistent && msgCount > 0 && RingSettings.msgPreviewEnabled(context)) {
            msgPersist = true
            msgPersistCount = msgCount
            // F75: nace en su posición según el estado de carga actual
            msgBadgeAnim?.cancel()
            msgBadgeT = if (status.charging) 0f else 1f
        } else {
            msgPersist = false
            msgPersistCount = 0
            msgBadgeAnim?.cancel()
        }
        msgCount = 0
        msgIcon = null
    }

    /** F74: instante en el que la burbuja se cierra sola (o nunca). */
    private fun msgTouchUntil(): Long {
        val base = SystemClock.uptimeMillis()
        return if (msgAutoCloseS > 0) base + msgAutoCloseS * 1000L
        else base + 365L * 24 * 3600 * 1000   // hasta que el usuario actúe
    }

    /** F63: centro del slot del mensaje (debajo de todo lo demás). */
    private fun msgTargetY(): Float {
        var baseY = ringSizePx
        if (mediaActive) {
            baseY += dp(10f) + mediaBubbleSize()
            if (skipRevealed || skipDrop > 0f) baseY += dp(18f) + 4f * skipCtrlRadius()
        }
        if (compassBubble) baseY += dp(10f) + ringSizePx
        if (qaActive) baseY += dp(10f) + 2f * ringSizePx + dp(8f)
        return baseY + dp(10f) + ringSizePx / 2f
    }

    private fun msgHitTest(x: Float, y: Float): Boolean {
        val cx = ringSizePx / 2f
        val cy = msgTargetY()
        val dx = x - cx
        val dy = y - cy
        val hit = ringSizePx / 2f
        return dx * dx + dy * dy <= hit * hit
    }

    /** F63: capa de la burbuja 💬 con badge de no leídos. */
    private fun drawMsgLayer(canvas: Canvas) {
        if (ambientShrink > 0.01f) return   // F78: encogido en horizontal → nada debajo
        if (!msgActive) {
            // F74: badge persistente en el punto del ring tras cerrar la burbuja
            if (msgPersist && msgPersistCount > 0) drawPersistBadge(canvas)
            return
        }
        val t = RingTheme.current
        val cx = ringSizePx / 2f
        val cy = msgTargetY()
        val stroke = ringSizePx * strokeRatio
        val arcR = ringSizePx / 2f - stroke / 2f

        // Gota en tránsito desde el punto del ring (60° + i*20°)
        if (msgPointOut && msgDrop < 1f && msgAppear <= 0.01f) {
            val rad = Math.toRadians((60f + msgSource * 20f).toDouble())
            val sx = ringSizePx / 2f + (arcR * cos(rad)).toFloat()
            val sy = ringSizePx / 2f + (arcR * sin(rad)).toFloat()
            val x = sx + (cx - sx) * msgDrop
            val y = sy + (cy - sy) * msgDrop
            dotPaint.color = adaptColor(t.dotOn)
            canvas.drawCircle(x, y, ringSizePx * 0.04375f, dotPaint)
        }

        if (msgAppear > 0.01f) {
            val ma = msgAppear
            val sweepIn = min(1f, ma / 0.75f)
            val scale = 0.85f + 0.15f * sweepIn
            val ringAlpha = min(1f, ma * 1.5f)
            val glyphAlpha = ((ma - 0.55f) / 0.45f).coerceIn(0f, 1f)
            val r = ringSizePx / 2f - stroke / 2f
            val rect = RectF(cx - r, cy - r, cx + r, cy + r)
            canvas.save()
            canvas.translate(cx, cy)
            canvas.scale(scale, scale)
            canvas.translate(-cx, -cy)
            // F74: acento = color de marca de la app si lo conocemos
            val accent = msgAppColor ?: adaptColor(t.dotOn)
            // F74: cola hacia el ring — la burbuja "sale" del anillo
            fillPaint.color = withAlpha(accent, ringAlpha)
            val msgTail = Path().apply {
                moveTo(cx - r * 0.24f, cy - r * 0.70f)
                lineTo(cx, cy - r - dp(12f))
                lineTo(cx + r * 0.24f, cy - r * 0.70f)
                close()
            }
            canvas.drawPath(msgTail, fillPaint)
            // Misma identidad que el resto de burbujas: pista + acento
            trackPaint.strokeWidth = stroke
            trackPaint.color = withAlpha(adaptColor(t.batteryTrack), ringAlpha)
            canvas.drawArc(rect, -90f, 360f * sweepIn, false, trackPaint)
            batteryPaint.strokeWidth = stroke
            batteryPaint.color = withAlpha(accent, ringAlpha)
            canvas.drawArc(rect, -90f, 360f * sweepIn, false, batteryPaint)
            // F74: destello suave al terminar de desplegarse (900 ms)
            val pulseT = (SystemClock.uptimeMillis() - msgPulseAt) / 900f
            if (msgPulseAt > 0 && pulseT in 0f..1f) {
                glowPaint.strokeCap = Paint.Cap.ROUND
                glowPaint.color = withAlpha(accent, (1f - pulseT) * 0.5f * ringAlpha)
                glowPaint.strokeWidth = stroke * (1f + pulseT * 1.8f)
                canvas.drawArc(rect, -90f, 360f * sweepIn, false, glowPaint)
                postInvalidateDelayed(32)   // se repinta solo mientras hay pulso
            }
            if (glyphAlpha > 0.01f) {
                val icon = msgIcon
                if (icon != null) {
                    // F63b: icono real de la app en disco circular (patrón portada)
                    canvas.save()
                    val inset = stroke / 2f
                    val inner = RectF(cx - r + inset, cy - r + inset, cx + r - inset, cy + r - inset)
                    val oval = Path()
                    oval.addOval(inner, Path.Direction.CW)
                    canvas.clipPath(oval)
                    val ic = Paint(Paint.FILTER_BITMAP_FLAG)
                    ic.alpha = (glyphAlpha * 255).toInt()
                    canvas.drawBitmap(icon, null, inner, ic)
                    canvas.restore()
                } else {
                    drawMsgGlyph(canvas, cx, cy, r, glyphAlpha)
                }
                // Badge de no leídos (esquina superior derecha)
                if (msgCount > 0) {
                    val br = r * 0.34f
                    val bx = cx + r * 0.72f
                    val by = cy - r * 0.72f
                    fillPaint.color = withAlpha(accent, ringAlpha)
                    canvas.drawCircle(bx, by, br, fillPaint)
                    textPaint.textAlign = Paint.Align.CENTER
                    textPaint.textSize = br * 1.1f
                    textPaint.color = withAlpha(Color.BLACK, ringAlpha)
                    val txt = if (msgCount > 9) "9+" else msgCount.toString()
                    val baseline = by - (textPaint.descent() + textPaint.ascent()) / 2f
                    canvas.drawText(txt, bx, baseline, textPaint)
                }
            }
            canvas.restore()
        }
    }

    /** F74: badge persistente — contador en el punto del slot del mensaje. */
    private fun drawPersistBadge(canvas: Canvas) {
        val t = RingTheme.current
        val stroke = ringSizePx * strokeRatio
        val arcR = ringSizePx / 2f - stroke / 2f
        val cx = ringSizePx / 2f
        val slotAngle = 60.0 + msgSource * 20
        val br = ringSizePx * 0.055f
        // F75: posición "debajo del %" (respeta los sliders F67) — mientras
        // carga el badge no se superpone al %; al desconectar vuelve al slot
        val pctPy = ringSizePx / 2f + arcR * pctTextPos
        val glyphHalf = ringSizePx * pctTextSize * 0.36f
        val belowY = pctPy + glyphHalf + br + dp(4f)
        // F76: recorrido CURVO — el badge se desliza por el arco del ring
        // (radio y ángulo interpolados) en vez de cruzar en línea recta
        val k = msgBadgeT
        val belowR = belowY - ringSizePx / 2f
        val rr = belowR + (arcR - belowR) * k
        val ang = Math.toRadians(90.0 + (slotAngle - 90.0) * k)
        val x = cx + (rr * cos(ang)).toFloat()
        val y = ringSizePx / 2f + (rr * sin(ang)).toFloat()
        fillPaint.color = withAlpha(msgAppColor ?: adaptColor(t.dotOn), 0.95f)
        canvas.drawCircle(x, y, br, fillPaint)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = br * 1.05f
        textPaint.color = withAlpha(Color.BLACK, 1f)
        val txt = if (msgPersistCount > 9) "9+" else msgPersistCount.toString()
        val baseline = y - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(txt, x, baseline, textPaint)
    }

    /** F75/F76: anima el badge entre el % (0) y su punto del ring (1). */
    private fun moveBadgeTo(target: Float) {
        if (msgBadgeT == target) return
        msgBadgeAnim?.cancel()
        msgBadgeAnim = ValueAnimator.ofFloat(msgBadgeT, target).apply {
            duration = 1000   // F76: más lenta y sosegada
            // F76: el mismo easing orgánico que el switch Aurora (fast-out-slow-in)
            interpolator = PathInterpolator(0.4f, 0f, 0.2f, 1f)
            addUpdateListener {
                msgBadgeT = it.animatedValue as Float
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    requestLayout()   // F76: la ventana se ajusta al terminar
                }
            })
            start()
        }
    }

    /** F63: glifo de burbuja de chat — rect redondeado + cola + tres puntos. */
    private fun drawMsgGlyph(canvas: Canvas, cx: Float, cy: Float, r: Float, alpha: Float) {
        val glyph = adaptColor(RingTheme.current.glyph)
        val w = r * 1.1f
        val h = r * 0.74f
        val rad = r * 0.26f
        val left = cx - w / 2f
        val top = cy - h / 2f - r * 0.08f
        fillPaint.color = withAlpha(glyph, alpha)
        // Cola de la burbuja (abajo-izquierda)
        val tail = Path().apply {
            moveTo(cx - w * 0.16f, top + h - rad * 0.3f)
            lineTo(cx - w * 0.30f, top + h + r * 0.36f)
            lineTo(cx + w * 0.04f, top + h - rad * 0.3f)
            close()
        }
        canvas.drawPath(tail, fillPaint)
        canvas.drawRoundRect(RectF(left, top, left + w, top + h), rad, rad, fillPaint)
        // Tres puntos en el interior (color de fondo de la app)
        fillPaint.color = withAlpha(Color.rgb(10, 14, 20), alpha)
        val dr = r * 0.085f
        for (k in -1..1) {
            canvas.drawCircle(cx + k * r * 0.26f, cy - r * 0.06f, dr, fillPaint)
        }
    }

    // ---------- F119: llamadas en el ring (píldora bajo el ring) ----------
    // Muestra quién llama (entrante) o que la llamada está en curso; el toque
    // abre la app de teléfono. El nombre viene de la notificación del marcador
    // (EXTRA_NAME) y el estado de TelephonyCallback (READ_PHONE_STATE, ya
    // concedido) — sin pedir ningún permiso nuevo.
    private var callActive = false
    private var callRinging = false
    private var callName: String? = null
    private var pendingCallTap = false
    private var pendingCallBtn = 0      // F133:0 nada ·1 píldora ·2 rechazar ·3 contestar
    // F133: botones Contestar / Rechazar (solo cuando la llamada suena)
    private var callHasAnswer = false
    private var callHasDecline = false

    /** Toque en la píldora → abrir la app de teléfono (el servicio la resuelve). */
    var onCallTap: (() -> Unit)? = null

    /** F133: pulsar «Contestar» / «Rechazar» en la píldora. */
    var onCallAnswer: (() -> Unit)? = null
    var onCallDecline: (() -> Unit)? = null

    /** Altura extra que ocupa la píldora en la ventana. */
    private fun callExtraPx(): Float = if (callActive) dp(10f) + dp(38f) else 0f

    /** F119/F129: texto de la píldora — el nombre del llamador o el estado. */
    private fun callRawText(): String =
        "📞 " + (callName ?: context.getString(
            if (callRinging) R.string.call_incoming else R.string.call_active
        ))

    /** F129: ancho de la ventana con la píldora de llamada — «📞 nombre/estado»
     *  necesita hueco; con el ancho del ring el hueco del texto quedaba en 0
     *  (`rect.width() −34dp` ≈ 0 con el ring de40dp) y solo se veía el punto.
     *  Se mide el texto y se pide el ancho justo (con suelo y techo). El ring
     *  se ancla al borde derecho (Gravity.END), así que la ventana crece hacia
     *  la IZQUIERDA y el ring no se mueve de su sitio. */
    private fun callPillWidthPx(): Float {
        if (!callActive) return ringSizePx
        callTextPaint.textSize = dp(9.5f)
        // F133: hueco solo para el botón ✕ Rechazar (6 de margen +28 =34dp)
        val btns = if (callRinging && callHasDecline) dp(34f) else 0f
        val needed = callTextPaint.measureText(callRawText()) + dp(30f) + btns
        // Techo generoso para que el NOMBRE de quien llama no se recorte
        return minOf(maxOf(ringSizePx, needed, dp(84f)), dp(300f))
    }

    /** F119: muestra la píldora (ringing = entrante, si no = en curso).
     *  F133: con hasAnswer/hasDecline dibuja los botones de contestar/rechazar. */
    fun showCall(
        ringing: Boolean,
        name: String?,
        hasAnswer: Boolean = false,
        hasDecline: Boolean = false
    ) {
        callActive = true
        callRinging = ringing
        callName = name
        callHasAnswer = hasAnswer
        callHasDecline = hasDecline
        requestLayout()   // la ventana crece hacia abajo (como la brújula)
        invalidate()
    }

    /** F119: oculta la píldora (llamada terminada o cancelada). */
    fun hideCall() {
        if (!callActive) return
        callActive = false
        callName = null
        callHasAnswer = false
        callHasDecline = false
        requestLayout()
        invalidate()
    }

    fun callShowing(): Boolean = callActive
    fun callIsRinging(): Boolean = callActive && callRinging

    // ---------- F121: aviso de accesos (cámara/micro/ubicación) ----------
    // Burbuja apilada BAJO el ring (como 💬 y 🧭), nunca sobre el anillo.
    private var privacyEmoji: String? = null
    // F134: uno de los puntos del ring se desprende, baja y se transforma en
    // la burbuja — mismo mecanismo que la brújula (F58), los mensajes (F63)
    // y las acciones rápidas (F61).
    private var privacyDrop = 0f        // 0..1 recorrido del punto
    private var privacyAppear = 0f      // 0..1 despliegue de la burbuja
    private var privacyPointOut = false // el punto está fuera del ring
    private var privacySource = 0       // índice del punto que se desprende
    private var privacyAnimator: android.animation.ValueAnimator? = null

    /** F121/F134: actualiza la burbuja de aviso (null = sin aviso). */
    fun setPrivacyBadge(emoji: String?) {
        if (privacyEmoji == emoji) return
        privacyAnimator?.cancel()
        if (emoji == null) {
            // ---- ocultar: la burbuja se pliega y el punto vuelve al ring ----
            privacyAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 640
                addUpdateListener {
                    val t = it.animatedValue as Float
                    if (t < 0.55f) {
                        val u = t / 0.55f
                        privacyAppear = 1f - u * u
                    } else {
                        privacyAppear = 0f
                        val u = (t - 0.55f) / 0.45f
                        val s = u * u * (3f - 2f * u)
                        privacyDrop = 1f - s
                    }
                    invalidate()
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        privacyEmoji = null
                        privacyDrop = 0f
                        privacyAppear = 0f
                        privacyPointOut = false
                        requestLayout()
                        invalidate()
                    }
                })
                start()
            }
            return
        }
        // ---- aparecer: elegir un punto libre y soltarlo hacia abajo ----
        val slotBusy = booleanArrayOf(
            compassPointOut,                                          // i0 (60°)
            skipRevealed || skipDrop > 0f || qaActive || qaPointOut,   // i1 (80°)
            mediaActive || dotTraveling,                               // i2 (100°)
            msgPointOut || msgActive,                                  // i3 (120°)
        )
        privacySource = listOf(2, 1, 3, 0).firstOrNull { !slotBusy[it] } ?: 0
        privacyEmoji = emoji
        privacyPointOut = true
        privacyDrop = 0f
        privacyAppear = 0f
        requestLayout()   // la ventana crece hacia abajo (como la brújula)
        privacyAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 840
            addUpdateListener {
                val t = it.animatedValue as Float
                if (t < 0.45f) {
                    val u = t / 0.45f
                    privacyDrop = u * u            // caída con gravedad
                    privacyAppear = 0f
                } else {
                    privacyDrop = 1f
                    val u = (t - 0.45f) / 0.55f
                    privacyAppear = 1f - (1f - u) * (1f - u)   // despliegue
                }
                privacyPointOut = true
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    privacyDrop = 1f
                    privacyAppear = 1f
                    invalidate()
                }
            })
            start()
        }
    }

    fun privacyShowing(): Boolean = privacyEmoji != null

    /** Altura extra que ocupa la burbuja de aviso en la ventana. */
    private fun privacyExtraPx(): Float =
        if (privacyEmoji != null) dp(10f) + ringSizePx else 0f

    /** F121: burbuja de aviso — se apila al final de la pila (con la píldora
     *  de llamada debajo, si hay llamada). */
    private fun drawPrivacyLayer(canvas: Canvas) {
        if (ambientShrink > 0.01f) return   // F78: encogido en horizontal → nada
        val e = privacyEmoji ?: return
        val cx = ringSizePx / 2f
        val baseY = ringSizePx + (mediaExtraPx() - callExtraPx() - privacyExtraPx())
        val cy = baseY + dp(10f) + ringSizePx / 2f
        val r = ringSizePx / 2f
        val stroke = ringSizePx * strokeRatio
        val arcR = ringSizePx / 2f - stroke / 2f

        // F134: gota en tránsito desde el punto del ring (60° + i*20°)
        if (privacyPointOut && privacyDrop < 1f && privacyAppear <= 0.01f) {
            val rad = Math.toRadians((60f + privacySource * 20f).toDouble())
            val sx = ringSizePx / 2f + (arcR * cos(rad)).toFloat()
            val sy = ringSizePx / 2f + (arcR * sin(rad)).toFloat()
            val x = sx + (cx - sx) * privacyDrop
            val y = sy + (cy - sy) * privacyDrop
            dotPaint.color = adaptColor(RingTheme.current.dotOn)
            canvas.drawCircle(x, y, ringSizePx * 0.04375f, dotPaint)
            return
        }
        if (privacyAppear <= 0.01f) return

        // F134: despliegue de la burbuja (mismo lenguaje que los mensajes)
        val pa = privacyAppear
        val sweepIn = min(1f, pa / 0.75f)
        val scale = 0.85f + 0.15f * sweepIn
        val ringAlpha = min(1f, pa * 1.5f)
        val glyphAlpha = ((pa - 0.55f) / 0.45f).coerceIn(0f, 1f)
        val dot = when (e) {
            "📷" -> Color.rgb(52, 211, 153)
            "🎤" -> Color.rgb(52, 211, 153)
            else -> Color.rgb(96, 165, 250)
        }

        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(scale, scale)
        canvas.translate(-cx, -cy)

        fillPaint.color = withAlpha(Color.rgb(26, 32, 44), 0.94f * ringAlpha)
        canvas.drawCircle(cx, cy, r, fillPaint)

        // F134: dots en cascada — el sensor «sigue trabajando» a la vista
        val now = android.os.SystemClock.uptimeMillis()
        val head = (now % 900f) / 900f
        val dx = cx + r * 0.62f
        val dy = cy - r * 0.62f
        for (k in 0 until 3) {
            var local = head - k * 0.22f
            if (local < 0f) local += 1f
            val a = if (local < 0.3f) local / 0.3f
            else (1f - (local - 0.3f) / 0.7f).coerceIn(0f, 1f)
            fillPaint.color = withAlpha(dot, (0.18f + 0.82f * a) * ringAlpha)
            canvas.drawCircle(dx + (k - 1) * dp(7f), dy, dp(2.6f), fillPaint)
        }

        fillPaint.color = withAlpha(Color.rgb(26, 32, 44), 0.94f * ringAlpha)
        drawEmoji(canvas, e, cx, cy, r * 0.46f, glyphAlpha)
        canvas.restore()

        postInvalidateDelayed(70)   // F134: los dots corren mientras esté activo
    }

    /** F133/F119: qué hay bajo el toque — 0 nada · 1 píldora (marcador) ·
     *  2 rechazar · 3 contestar. */
    private fun callHitTest(x: Float, y: Float): Int {
        if (!callActive) return 0
        val top = ringSizePx + (mediaExtraPx() - callExtraPx()) + dp(10f)
        // F129: todo el ancho de la píldora (antes solo el ancho del ring)
        if (x < dp(3f) || x > width - dp(3f) || y < top || y > top + dp(38f)) return 0
        if (callRinging && callHasDecline) {
            // F133: solo queda el botón ✕ Rechazar/Colgar
            val bh = dp(38f) - dp(8f)
            val by = top + dp(4f)
            val bx = width - dp(3f) - dp(6f) - dp(28f)
            if (y >= by && y <= by + bh && x >= bx && x <= bx + dp(28f)) return 2
        }
        return 1
    }

    /** F119: píldora de llamada — redondeada, con 📞 y el nombre (o el estado). */
    private fun drawCallLayer(canvas: Canvas) {
        if (ambientShrink > 0.01f) return   // F78: encogido en horizontal → nada
        if (!callActive) return
        // F129: la píldora vive en coordenadas REALES (ocupa todo el ancho de
        // la ventana), así que anulamos el desplazamiento del translate de onDraw.
        val fShift = (width - ringSizePx).toFloat()
        canvas.save()
        if (fShift != 0f) canvas.translate(-fShift, 0f)
        val top = ringSizePx + (mediaExtraPx() - callExtraPx()) + dp(10f)
        val rect = RectF(dp(3f), top, width - dp(3f), top + dp(38f))
        fillPaint.color = withAlpha(Color.rgb(26, 32, 44), 0.94f)
        canvas.drawRoundRect(rect, dp(12f), dp(12f), fillPaint)
        // Acento: rojo mientras suena, ámbar en curso (identidad del sistema)
        val accent = if (callRinging) Color.rgb(239, 68, 68) else Color.rgb(245, 158, 11)
        fillPaint.color = withAlpha(accent, 0.95f)
        canvas.drawCircle(rect.left + dp(13f), rect.centerY(), dp(5f), fillPaint)
        val raw = callRawText()   // F129: mismo texto que define el ancho
        callTextPaint.textSize = dp(9.5f)
        callTextPaint.color = Color.WHITE
        // F133: hueco solo para el botón ✕ Rechazar (6+28 =34dp)
        val btns = callRinging && callHasDecline
        val btnW = if (btns) dp(34f) else 0f
        // F129: hueco real (el punto llega a18dp y el texto empieza en22dp)
        val maxW = rect.width() - dp(22f) - btnW
        val txt = android.text.TextUtils.ellipsize(
            raw, callTextPaint, maxW, android.text.TextUtils.TruncateAt.END
        ).toString()
        val baseline = rect.centerY() - (callTextPaint.descent() + callTextPaint.ascent()) / 2f
        canvas.drawText(txt, rect.left + dp(22f), baseline, callTextPaint)

        if (btns) {
            // F133: SOLO ✕ Rechazar/Colgar (rojo) — el usuario confirmó que
            // este funciona para colgar; el ✓ Contestar se retira.
            val bh = rect.height() - dp(8f)
            val by = rect.top + dp(4f)
            val bx = rect.right - dp(6f) - dp(28f)
            val cyTxt = by + bh / 2f - (callTextPaint.descent() + callTextPaint.ascent()) / 2f
            fillPaint.color = withAlpha(Color.rgb(239, 68, 68), 0.95f)
            canvas.drawRoundRect(RectF(bx, by, bx + dp(28f), by + bh), dp(8f), dp(8f), fillPaint)
            callTextPaint.textSize = dp(12f)
            callTextPaint.textAlign = Paint.Align.CENTER
            callTextPaint.color = Color.WHITE
            canvas.drawText("✕", bx + dp(14f), cyTxt, callTextPaint)
            callTextPaint.textAlign = Paint.Align.LEFT  // restaurar
            callTextPaint.textSize = dp(9.5f)
        }

        canvas.restore()   // F129: cierra el save del desplazamiento
    }

    // ---------- F62: accesos para la vista previa en vivo de Ajustes ----------
    fun previewShowSkip() = showSkipDots()
    fun previewHideSkip() = hideSkipDots()
    fun previewCascade(chosen: Int) = cascadeHide(chosen)
    fun previewSkipRevealed() = skipRevealed
    fun previewCompassActive() = compassBubble
    fun previewQuickActive() = qaActive
    fun previewExtrasActive(): Boolean =
        mediaActive || compassBubble || qaActive || skipRevealed || callActive ||
            privacyEmoji != null

    /** Restablece al instante todos los extras (salir de Ajustes, pausa, demo). */
    fun previewResetExtras() {
        hideMediaRing(animated = false)
        hideCompass(animated = false)
        hideQuickActionsDots(animated = false)
        hideMessageDot(animated = false)   // F63
        hideCall()                          // F119
        // F134: reset instantáneo (setPrivacyBadge(null) es asíncrono)
        privacyAnimator?.cancel()
        privacyEmoji = null
        privacyDrop = 0f
        privacyAppear = 0f
        privacyPointOut = false
        setPrivacyBadge(null)               // F121
    }

    /** Rumbo del sensor (0 = norte magnético). Solo repinta si la burbuja está visible. */
    fun setCompassHeading(deg: Float) {
        compassHeading = deg
        if (compassBubble || qaActive) invalidate()   // F107: también la 🧭 de las burbujas
    }

    /** F58: burbuja de brújula — el punto 0 baja y se despliega en un círculo
     *  del tamaño del ring principal, apilado debajo de música y skip si existen. */
    private fun drawCompassLayer(canvas: Canvas) {
        if (!compassBubble) return
        val t = RingTheme.current
        val msz = mediaBubbleSize()   // F59: slot de música (×1,25)
        val cx = ringSizePx / 2f
        var baseY = ringSizePx
        if (mediaActive) {
            baseY += dp(10f) + msz
            if (skipRevealed || skipDrop > 0f) baseY += dp(18f) + 4f * skipCtrlRadius()
        }
        val cy = baseY + dp(10f) + ringSizePx / 2f

        // Gota desde el punto índice 0 (60°) — solo durante la caída
        if (compassPointOut && compassDrop < 1f && compassAppear <= 0.01f) {
            val stroke = ringSizePx * strokeRatio
            val arcR = ringSizePx / 2f - stroke / 2f
            val rad = Math.toRadians(60.0)
            val sx = ringSizePx / 2f + (arcR * cos(rad)).toFloat()
            val sy = ringSizePx / 2f + (arcR * sin(rad)).toFloat()
            val x = sx + (cx - sx) * compassDrop
            val y = sy + (cy - sy) * compassDrop
            dotPaint.color = adaptColor(t.dotOn)
            canvas.drawCircle(x, y, ringSizePx * 0.04375f, dotPaint)
        }

        if (compassAppear > 0.01f) {
            val ma = compassAppear
            val sweepIn = min(1f, ma / 0.75f)
            val scale = 0.85f + 0.15f * sweepIn
            val ringAlpha = min(1f, ma * 1.5f)
            val faceA = ((ma - 0.5f) / 0.5f).coerceIn(0f, 1f)
            val leftMs = compassUntil - SystemClock.uptimeMillis()
            val fade = (leftMs / 500f).coerceIn(0f, 1f)
            val alphaAll = ringAlpha * fade
            val stroke = ringSizePx * strokeRatio
            val r = ringSizePx / 2f - stroke / 2f
            val rect = RectF(cx - r, cy - r, cx + r, cy + r)
            canvas.save()
            canvas.translate(cx, cy)
            canvas.scale(scale, scale)
            canvas.translate(-cx, -cy)
            // Pista + arco de acento (misma identidad que la burbuja de música)
            trackPaint.strokeWidth = stroke
            trackPaint.color = withAlpha(adaptColor(t.batteryTrack), alphaAll)
            canvas.drawArc(rect, -90f, 360f * sweepIn, false, trackPaint)
            batteryPaint.strokeWidth = stroke
            batteryPaint.color = withAlpha(adaptColor(t.dotOn), alphaAll)
            canvas.drawArc(rect, -90f, 360f * sweepIn, false, batteryPaint)
            // Cara de brújula grande y legible
            if (faceA > 0.01f) drawCompassFace(canvas, cx, cy, r, faceA * fade)
            canvas.restore()
        }
    }

    /** F61: capa de acciones rápidas — los dos puntos bajan (80° y 120°) desde
     *  el ring y se desdoblan en burbujas apiladas. F115: N burbujas según la
     *  selección del usuario (máx.4), con icono propio por acción. */
    private fun drawQuickActionsLayer(canvas: Canvas) {
        if (!qaActive) return
        val t = RingTheme.current
        val targets = qaTargets()
        val sources = doubleArrayOf(80.0, 120.0)
        val rsz = ringSizePx
        val stroke = rsz * strokeRatio
        val arcR = rsz / 2f - stroke / 2f

        for (k in 0 until qaCount) {
            val appear = qaAppear[k]
            val drop = qaDrop[k]
            // Gota en tránsito (solo las dos primeras tienen punto de origen)
            if (k < 2 && qaPointOut && drop < 1f && appear <= 0.01f) {
                val rad = Math.toRadians(sources[k])
                val sx = rsz / 2f + (arcR * cos(rad)).toFloat()
                val sy = rsz / 2f + (arcR * sin(rad)).toFloat()
                val x = sx + (targets[k].first - sx) * drop
                val y = sy + (targets[k].second - sy) * drop
                dotPaint.color = adaptColor(t.dotOn)
                canvas.drawCircle(x, y, rsz * 0.04375f, dotPaint)
            }

            if (appear > 0.01f) {
                val sweepIn = min(1f, appear / 0.75f)
                val scale = 0.85f + 0.15f * sweepIn
                val ringAlpha = min(1f, appear * 1.5f)
                val glyphAlpha = ((appear - 0.55f) / 0.45f).coerceIn(0f, 1f)
                val r = rsz / 2f - stroke / 2f
                val cx = targets[k].first
                val cy = targets[k].second
                val rect = RectF(cx - r, cy - r, cx + r, cy + r)
                canvas.save()
                canvas.translate(cx, cy)
                canvas.scale(scale, scale)
                canvas.translate(-cx, -cy)
                // Misma identidad que la burbuja de música/brújula: pista + acento
                trackPaint.strokeWidth = stroke
                trackPaint.color = withAlpha(adaptColor(t.batteryTrack), ringAlpha)
                canvas.drawArc(rect, -90f, 360f * sweepIn, false, trackPaint)
                batteryPaint.strokeWidth = stroke
                batteryPaint.color = withAlpha(adaptColor(t.dotOn), ringAlpha)
                canvas.drawArc(rect, -90f, 360f * sweepIn, false, batteryPaint)
                if (glyphAlpha > 0.01f) {
                    // F115b: emojis en todas las burbujas (la 🧭 se queda
                    // dibujada con su aguja viva — decisión del usuario)
                    when (qaActions.getOrNull(k)) {
                        "timer" -> drawEmoji(canvas, "⏱️", cx, cy, r, glyphAlpha)
                        "compass" -> drawCompassFace(canvas, cx, cy, r, glyphAlpha)
                        "torch" -> drawEmoji(canvas, "💡", cx, cy, r, glyphAlpha)
                        "weather" -> drawEmoji(canvas, "☀️", cx, cy, r, glyphAlpha)
                        "app" -> qaAppIcon?.let {
                            drawAppIcon(canvas, cx, cy, it, (glyphAlpha * 255f).toInt())
                        } ?: drawEmoji(canvas, "📱", cx, cy, r, glyphAlpha)
                        "dnd" -> drawEmoji(canvas, "🔕", cx, cy, r, glyphAlpha)
                        "camera" -> drawEmoji(canvas, "📷", cx, cy, r, glyphAlpha)
                    }
                }
                canvas.restore()
            }
        }
    }

    /** F115b: emoji centrado en la burbuja (el color lo pone la fuente). */
    private fun drawEmoji(
        canvas: Canvas, emoji: String, cx: Float, cy: Float, r: Float, alpha: Float
    ) {
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = r * 1.15f
        textPaint.color = withAlpha(Color.WHITE, alpha)   // las emojis ignoran el tinte
        val y = cy - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(emoji, cx, y, textPaint)
    }

    /** F115b: los glifos dibujados (linterna/sol/luna/cámara) se sustituyeron
     *  por emojis — ver drawEmoji(). La brújula sigue dibujada (drawCompassFace). */

    /** F107: pila de chips +1/+5/+10 min bajo el ring — suman tiempo a la
     *  cuenta atrás en marcha (no la reinician). */
    private fun drawAddTimeLayer(canvas: Canvas) {
        if (!addTimeVisible) return
        val t = RingTheme.current
        val rs = addTimeRects()
        val accent = adaptColor(t.dotOn)
        for (i in rs.indices) {
            val rect = rs[i]
            val on = pendingAddChip == i + 1
            chipPaint.color = withAlpha(accent, if (on) 1f else 0.92f)
            canvas.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, chipPaint)
            chipTextPaint.textSize = rect.height() * 0.44f
            chipTextPaint.color = withAlpha(Color.rgb(11, 16, 32), 1f)
            val label = "+" + addTimeChips[i]
            val baseline =
                rect.centerY() - (chipTextPaint.descent() + chipTextPaint.ascent()) / 2f
            canvas.drawText(label, rect.centerX(), baseline, chipTextPaint)
        }
    }

    // ---------- F107: iconos REALES de los sets (MenuIcons) en las burbujas ----
    private val setIconCache = HashMap<Int, android.graphics.drawable.Drawable?>()

    /** Drawable del pack de iconos activo, ya "mutado" para poder tintarlo. */
    private fun setIcon(name: String): android.graphics.drawable.Drawable? {
        val id = MenuIcons.res(context, name)
        return setIconCache.getOrPut(id) {
            androidx.core.content.ContextCompat.getDrawable(context, id)?.mutate()
        }
    }

    /**
     * F107 - Dibuja un icono REAL (vector24dp del set que tenga el usuario)
     * centrado en (cx,cy) con caja [size] px, tintado al glifo del tema y con
     * opacidad [alpha]. [rotDeg] rota el icono alrededor de su centro (la
     * brujula lo gira con el rumbo; el norte del icono esta a las12).
     */
    private fun drawSetIcon(
        canvas: Canvas, name: String, cx: Float, cy: Float, size: Float,
        alpha: Float, rotDeg: Float = 0f
    ) {
        val d = setIcon(name) ?: return
        val half = size / 2f
        canvas.save()
        canvas.translate(cx, cy)
        if (rotDeg != 0f) canvas.rotate(rotDeg)
        d.setBounds((-half).toInt(), (-half).toInt(), half.toInt(), half.toInt())
        d.setTint(adaptColor(RingTheme.current.glyph))
        d.alpha = (alpha.coerceIn(0f, 1f) * 255).toInt()
        d.draw(canvas)
        canvas.restore()
    }

    /**
     * F107b - Cara de brujula DIBUJADA (como antes): aguja norte ROJA /
     * sur gris + pivote, y la letra "N" DENTRO del frame rotado por el rumbo
     * (F107b: antes se dibujaba fuera de la rotacion - la aguja giraba con el
     * sensor y la N se quedaba arriba, parecian desalineados). [heading] va en
     * vivo del sensor: la burbuja de acciones rapidas ya no usa0f fijo.
     */
    private fun drawCompassFace(
        canvas: Canvas, cx: Float, cy: Float, r: Float, alpha: Float,
        heading: Float = compassHeading
    ) {
        val glyph = adaptColor(RingTheme.current.glyph)
        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(-heading)
        // Letra N junto al extremo norte (gira con la aguja)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = r * 0.30f
        textPaint.color = withAlpha(glyph, alpha)
        canvas.drawText("N", 0f, -r * 0.58f, textPaint)
        // Aguja: punta norte roja / cola sur gris
        val nh = r * 0.46f
        val nw = r * 0.16f
        val south = Path().apply {
            moveTo(0f, nh)
            lineTo(nw, -nh * 0.26f)
            lineTo(-nw, -nh * 0.26f)
            close()
        }
        fillPaint.color = withAlpha(Color.rgb(150, 160, 175), alpha)
        canvas.drawPath(south, fillPaint)
        val north = Path().apply {
            moveTo(0f, -nh)
            lineTo(nw, nh * 0.26f)
            lineTo(-nw, nh * 0.26f)
            close()
        }
        fillPaint.color = withAlpha(Color.rgb(239, 68, 68), alpha)
        canvas.drawPath(north, fillPaint)
        fillPaint.color = withAlpha(glyph, alpha)
        canvas.drawCircle(0f, 0f, r * 0.07f, fillPaint)
        canvas.restore()
    }

    private var longPressFired = false
    private val longPressRunnable = Runnable {
        longPressFired = true
        performHaptic()
        onLongPress?.invoke()
    }

    // ---------- F118: gestos avanzados — doble toque y deslizar ----------
    /** Doble toque sobre el cuerpo del ring (el servicio lo usa para la linterna). */
    var onDoubleTap: (() -> Unit)? = null
    /** Deslizar en el cuerpo del ring: "up" | "down" | "left" | "right". */
    var onSwipe: ((String) -> Unit)? = null

    private var gDownX = 0f
    private var gDownY = 0f
    private var gMoved = false            // ya cruzó el umbral de deslizamiento
    private var gPendingTap = false       // toque simple en espera de un 2º toque

    /** F118: el toque simple se resuelve solo si no llega un segundo toque. */
    private val doubleTapRunnable = Runnable {
        gPendingTap = false
        onTap?.invoke()
    }

    /** F118: gestos activos (switch en Ajustes → Ring → Comportamiento). */
    private fun gestures2(): Boolean = RingSettings.gestures2Enabled(context)

    /** F118: umbral de deslizamiento (el ring mide ~54 dp de radio visual). */
    private fun swipeThreshold(): Float = max(dp(18f), ringSizePx * 0.28f)

    private fun performHaptic() {
        if (!RingSettings.hapticsEnabled(context)) return
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                val vm = context.getSystemService(android.os.VibratorManager::class.java)
                vm.defaultVibrator.vibrate(
                    android.os.VibrationEffect.createOneShot(18, 90)
                )
            }
        }
    }

    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        // F37: sin callbacks (p. ej. la vista previa en Ajustes) no se consumen
        // los toques — así el scroll de la pantalla nunca se queda agarrotado
        // al empezarlo sobre el ring de preview.
        if (onTap == null && onLongPress == null && onMediaTap == null && onSkip == null &&
            onMessageTap == null
        ) return super.onTouchEvent(event)
        // F129: el dibujo del ring va desplazado (translate en onDraw) cuando la
        // ventana es más ancha que el ring; todos sus toques se leen en esa misma
        // coordenada local. La píldora de llamada vive en coordenadas REALES.
        val evx = event.x - (width - ringSizePx)
        // F51/F52/F53: la zona inferior de la ventana pertenece al ring de
        // multimedia y su pila de controles (F58: o a la burbuja de brújula,
        // que se consume sin acciones si no hay ring de media; F63: o a la
        // burbuja de mensaje 💬):
        if (event.y >= ringSizePx - dp(6f) &&
            (mediaActive || compassBubble || qaActive || msgActive || callActive ||
                privacyEmoji != null)
        ) {
            // F61: las burbujas de acciones rápidas tienen prioridad de toque
            if (qaActive) {
                when (event.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        if (qaCascade) return true   // F61b: toques ignorados en la cascada
                        val q = qaHitTest(evx, event.y)
                        if (q != 0) {
                            pendingQa = q
                            return true
                        }
                    }
                    android.view.MotionEvent.ACTION_UP -> {
                        if (pendingQa != 0) {
                            val q = pendingQa
                            pendingQa = 0
                            if (qaHitTest(evx, event.y) == q) {
                                performHaptic()
                                // F61b/F115: ⏱ y las nuevas actúan al instante;
                                // 🧭 abre la brújula al terminar la cascada
                                dispatchQuickAction(q - 1)
                                cascadeHide(q - 1)
                            }
                            return true
                        }
                    }
                    android.view.MotionEvent.ACTION_CANCEL -> {
                        pendingQa = 0
                        return true
                    }
                }
            }
            // F63: burbuja de mensaje 💬 (debajo de las acciones rápidas)
            if (msgActive) {
                when (event.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        if (qaCascade) return true
                        val mh = msgHitTest(evx, event.y)
                        if (mh) {
                            pendingMsg = true
                            msgDownY = event.y   // F74: gesto de deslizar
                            return true
                        }
                    }
                    android.view.MotionEvent.ACTION_MOVE -> {
                        // F74: el arrastre se resuelve en UP (umbral ±22 dp)
                        if (pendingMsg) return true
                    }
                    android.view.MotionEvent.ACTION_UP -> {
                        if (pendingMsg) {
                            pendingMsg = false
                            val dy = event.y - msgDownY
                            when {
                                // F74: deslizar hacia ARRIBA → abrir la tarjeta
                                dy < -dp(22f) -> {
                                    performHaptic()
                                    onMessageTap?.invoke()
                                }
                                // F74: deslizar hacia ABAJO → descartar la burbuja
                                dy > dp(22f) -> {
                                    performHaptic()
                                    hideMessageDot(animated = true)
                                }
                                msgHitTest(evx, event.y) -> {
                                    performHaptic()
                                    onMessageTap?.invoke()
                                }
                            }
                            return true
                        }
                    }
                    android.view.MotionEvent.ACTION_CANCEL -> {
                        pendingMsg = false
                        return true
                    }
                }
            }
            // F119/F133: píldora de llamada — toque → marcador · ✓ contestar · ✕ rechazar
            if (callActive) {
                when (event.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        val c = callHitTest(event.x, event.y)
                        android.util.Log.d(
                            "AuroraDbg", "F133 pill tap hit=$c ringing=$callRinging " +
                                "ans=$callHasAnswer dec=$callHasDecline " +
                                "x=${event.x} y=${event.y} w=$width"
                        )
                        if (c != 0) {
                            pendingCallTap = true
                            pendingCallBtn = c
                            return true
                        }
                    }
                    android.view.MotionEvent.ACTION_UP -> {
                        if (pendingCallTap) {
                            val was = pendingCallBtn
                            pendingCallTap = false
                            pendingCallBtn = 0
                            val now = callHitTest(event.x, event.y)
                            if (now != 0 && now == was) {
                                performHaptic()
                                when (was) {
                                    3 -> onCallAnswer?.invoke()
                                    2 -> onCallDecline?.invoke()
                                    else -> onCallTap?.invoke()
                                }
                            }
                            return true
                        }
                    }
                    android.view.MotionEvent.ACTION_CANCEL -> {
                        if (pendingCallTap) {
                            pendingCallTap = false
                            pendingCallBtn = 0
                            return true
                        }
                    }
                }
            }
            if (!mediaActive) return true   // F58: solo brújula abajo → no tocar
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                        val ctrl = skipHitTest(evx, event.y)
                    pendingSkipControl = ctrl
                    mediaLongPressFired = false
                    if (ctrl == 0) postDelayed(mediaLongPressRunnable, 480)
                    else removeCallbacks(mediaLongPressRunnable)
                    return true
                }
                android.view.MotionEvent.ACTION_MOVE -> return true
                android.view.MotionEvent.ACTION_UP -> {
                    removeCallbacks(mediaLongPressRunnable)
                    val pending = pendingSkipControl
                    pendingSkipControl = 0
                    when {
                        pending != 0 ->
                            // tap sobre un control → saltar pista
                            if (skipHitTest(evx, event.y) == pending)
                                onSkip?.invoke(pending > 0)
                        mediaLongPressFired -> { /* la pulsación larga ya actuó */ }
                        else -> onMediaTap?.invoke()
                    }
                    return true
                }
                android.view.MotionEvent.ACTION_CANCEL -> {
                    removeCallbacks(mediaLongPressRunnable)
                    pendingSkipControl = 0
                    return true
                }
            }
            return true
        }
        // F107: chips de suma de tiempo — mientras estén visibles mandan ellos
        // (chip = sumar · toque fuera = cerrar, sin abrir Ajustes)
        if (addTimeVisible) {
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    val c = addTimeHitTest(evx, event.y)
                    if (c == 0) {
                        setAddTimeVisible(false)   // toque fuera → se cierra
                        return true
                    }
                    pendingAddChip = c
                    invalidate()
                    return true
                }
                android.view.MotionEvent.ACTION_UP -> {
                    val c = pendingAddChip
                    pendingAddChip = 0
                    if (c != 0 && addTimeHitTest(evx, event.y) == c) {
                        performHaptic()
                        onAddTime?.invoke(addTimeChips[c - 1])
                    }
                    setAddTimeVisible(false)
                    return true
                }
                android.view.MotionEvent.ACTION_CANCEL -> {
                    pendingAddChip = 0
                    invalidate()
                    return true
                }
            }
        }
        when (event.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                longPressFired = false
                gDownX = event.x
                gDownY = event.y
                gMoved = false
                postDelayed(longPressRunnable, 480)
                return true
            }
            android.view.MotionEvent.ACTION_MOVE -> {
                // F118: al cruzar el umbral ya NO es un toque — se cancelan la
                // pulsación larga y el toque simple que estaba en espera
                if (!gMoved && gestures2() &&
                    kotlin.math.hypot(event.x - gDownX, event.y - gDownY) > swipeThreshold()
                ) {
                    gMoved = true
                    removeCallbacks(longPressRunnable)
                    if (gPendingTap) {
                        removeCallbacks(doubleTapRunnable)
                        gPendingTap = false
                    }
                }
                return true
            }
            android.view.MotionEvent.ACTION_UP -> {
                removeCallbacks(longPressRunnable)
                if (!longPressFired) {
                    val dx = event.x - gDownX
                    val dy = event.y - gDownY
                    // F118: deslizar → volumen (↑↓) o pista (←→)
                    if (gMoved && gestures2()) {
                        val dir = if (kotlin.math.abs(dx) > kotlin.math.abs(dy)) {
                            if (dx > 0) "right" else "left"
                        } else {
                            if (dy > 0) "down" else "up"
                        }
                        performHaptic()
                        onSwipe?.invoke(dir)
                        return true
                    }
                    // F107: toque en el centro con cuenta atrás → chips +1/+5/+10
                    if (status.countdownRemainingMs > 0 && inCenterArea(event.x, event.y)) {
                        performHaptic()
                        showAddTime()
                        return true
                    }
                    // F118: doble toque — el primer toque queda en espera320 ms
                    // (si llega el segundo, se ejecuta la acción del doble toque)
                    if (gestures2() && onDoubleTap != null) {
                        if (gPendingTap) {
                            removeCallbacks(doubleTapRunnable)
                            gPendingTap = false
                            performHaptic()
                            onDoubleTap?.invoke()
                        } else {
                            gPendingTap = true
                            postDelayed(doubleTapRunnable, 320)
                        }
                        return true
                    }
                    onTap?.invoke()
                }
                return true
            }
            android.view.MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(longPressRunnable)
                if (gPendingTap) {   // F118: nada de toques fantasma al cancelar
                    removeCallbacks(doubleTapRunnable)
                    gPendingTap = false
                }
            }
        }
        return super.onTouchEvent(event)
    }

    // ---------- F15: estilo y velocidad de animación ----------
    var animStyleId: String = RingSettings.ANIM_UNFOLD
        set(value) {
            field = value
            invalidate()
        }

    var animDurationMs: Int = 750

    // ---------- Animación de aparición ----------
    // 1 = ring completo · 0 = oculto
    private var appear = 1f

    private val appearAnimator = ValueAnimator.ofFloat(1f, 1f).apply {
        interpolator = DecelerateInterpolator()
        addUpdateListener {
            appear = it.animatedValue as Float
            invalidate()
        }
    }

    // ---------- F113: salida PLEGADA (folding / folding2) ----------
    // Mecanismo propio de apagado — NO toca los despliegues «folding» que
    // ya existen (ring de media F51, acciones rápidas F61, burbuja F63).
    //   foldOut: 0 = ring completo · 1 = plegado del todo
    //   foldKind: 0 = «folding» (el anillo se cierra como un abanico y el
    //                   contenido se pliega primero) ·
    //             1 = «folding2» (mejorado: cierra con giro y se aplasta
    //                   como papel — escala Y — más rápido al final)
    private var foldOut = 0f
    private var foldKind = 0
    private var foldAnimator: ValueAnimator? = null

    /** Anima el plegado de salida (0 →1) y al terminar deja appear=0. */
    private fun startFoldHide(onEnd: (() -> Unit)?) {
        android.util.Log.d(
            "AuroraDbg", "F113 fold hide START kind=$foldKind dur=${animDurationMs}ms"
        )
        appearAnimator.cancel()
        foldAnimator?.cancel()
        foldAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = animDurationMs.toLong()
            interpolator = LinearInterpolator()
            addUpdateListener {
                foldOut = it.animatedValue as Float
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    foldOut = 0f
                    appear = 0f
                    invalidate()
                    android.util.Log.d("AuroraDbg", "F113 fold hide END")
                    onEnd?.invoke()
                }
            })
            start()
        }
    }

    fun setRingVisible(show: Boolean, animated: Boolean, onEnd: (() -> Unit)? = null) {
        val target = if (show) 1f else 0f
        // F40: interruptor maestro de animaciones (Ajustes) — desactivado = instantáneo
        val useAnimated = animated && RingSettings.animEnabled(context)
        if (!useAnimated) {
            appearAnimator.cancel()
            foldAnimator?.cancel()
            foldOut = 0f
            appear = target
            invalidate()
            onEnd?.invoke()
            return
        }
        if (show) {
            // Entrada: estilo elegido (F40…) sin cambios; se limpia un
            // plegado anterior por si acaso.
            foldAnimator?.cancel()
            foldOut = 0f
            if (appear == target) {
                onEnd?.invoke()
                return
            }
            appearAnimator.cancel()
            appearAnimator.duration = animDurationMs.toLong()
            appearAnimator.removeAllListeners()
            appearAnimator.setFloatValues(appear, target)
            appearAnimator.start()
            return
        }
        // ---------- SALIDA (F113): plegado o fundido según el ajuste ----------
        val estilo = RingSettings.hideAnimStyle(context)
        if (estilo == RingSettings.HIDE_FADE || appear <= 0.01f) {
            if (appear == target) {
                onEnd?.invoke()
                return
            }
            appearAnimator.cancel()
            appearAnimator.duration = animDurationMs.toLong()
            appearAnimator.removeAllListeners()
            appearAnimator.addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (!show && appear <= 0.01f) onEnd?.invoke()
                }
            })
            appearAnimator.setFloatValues(appear, target)
            appearAnimator.start()
            return
        }
        foldKind = if (estilo == RingSettings.HIDE_FOLDING2) 1 else 0
        startFoldHide(onEnd)
    }

    // ---------- Estado ----------
    private var status = RingStatus()

    // F22b: bucle de animación solo mientras carga (pulso + segmento viajero)
    private var chargingAnimRunning = false

    // F29: control del destello suave al completar cada vuelta
    private var lastChargeLap = -1
    private var lapFlashStart = 0L
    // F40: interruptor de animación de carga (cacheado; se refresca en update())
    private var chargeAnimOn = true

    private val chargingAnimRunnable = object : Runnable {
        override fun run() {
            if (status.charging && chargeAnimOn) {
                invalidate()
                postDelayed(this, 50)
            } else {
                chargingAnimRunning = false
            }
        }
    }

    // F99: arco de batería con degradado (misma tonalidad, más luz al final)
    var arcGradient: Boolean = true
        set(value) { if (field != value) { field = value; invalidate() } }

    /** F99: versión más luminosa del color (mismo tono) para el degradado. */
    private fun lighterColor(color: Int): Int {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color, hsv)
        hsv[2] = (hsv[2] * 1.35f).coerceAtMost(1f)
        hsv[1] = hsv[1] * 0.92f
        return android.graphics.Color.HSVToColor(hsv)
    }

    // F99: caché del shader (se reconstruye solo si cambia color/alfa/centro)
    private var gradKey: String? = null
    private var gradShader: android.graphics.Shader? = null

    private fun arcGradientShader(base: Int, alpha: Float, c: Float): android.graphics.Shader {
        val key = "$base|${(alpha * 100).toInt()}|$c"
        if (key == gradKey && gradShader != null) return gradShader!!
        val sg = android.graphics.SweepGradient(
            c, c,
            intArrayOf(withAlpha(base, alpha), withAlpha(lighterColor(base), alpha)),
            null
        )
        val m = android.graphics.Matrix()
        m.postRotate(arcStart, c, c)   // el degradado arranca donde empieza el arco
        sg.setLocalMatrix(m)
        gradKey = key
        gradShader = sg
        return sg
    }

    /** F22b/F24: color del arco — azul mientras carga; semántico por nivel si no. */
    private fun batteryColor(): Int =
        if (status.charging) chargeColor else RingTheme.batteryColorFor(status.batteryPct)

    // F30: estado del destello en curso y su reversión al contenido normal
    private var glanceUntil = 0L
    /** F110: instante en que empezó el vistazo (para animar la salida). */
    private var glanceStartAt = 0L
    private val glanceRevertRunnable = Runnable { setCenterContent(contentFor(status)) }

    // F50: destello sutil en el arco al recibir una notificación (700 ms)
    private var notifPulseUntil = 0L
    /** F117: color de la app que notifica (null = acento del tema). */
    private var notifPulseColor: Int? = null
    private val notifPulseRunnable = object : Runnable {
        override fun run() {
            if (SystemClock.uptimeMillis() < notifPulseUntil) {
                invalidate()
                postDelayed(this, 50)
            }
        }
    }

    /** Llamado por el servicio cuando llega una notificación nueva.
     *  F117: [color] = color dominante del icono de esa app. */
    fun pulseNotification(durationMs: Long = 700, color: Int? = null) {
        if (RingSettings.ultraSaverActive(context)) return   // F100: sin destello
        notifPulseColor = color
        notifPulseUntil = SystemClock.uptimeMillis() + durationMs
        removeCallbacks(notifPulseRunnable)
        post(notifPulseRunnable)
    }

    fun isGlanceActive(): Boolean = SystemClock.uptimeMillis() < glanceUntil

    // F101b: ETA bajo el % — baja desde el %, se queda y vuelve (cada15 min)
    private var chargeEtaText: String? = null
    private var chargeEtaStartAt = 0L
    private var chargeEtaEndAt = 0L

    /**
     * F101b — muestra el ETA de carga BAJO el % durante [durationMs]:
     * el texto baja desde el % hasta su sitio, se queda y vuelve al %
     * (rampa lineal, el mismo espíritu de fundido de los dots).
     */
    fun showChargeEta(text: String, durationMs: Long = 10_000L) {
        if (RingSettings.ultraSaverActive(context)) return   // F100: sin animaciones
        android.util.Log.d("AuroraDbg", "F101b showChargeEta: '$text' ${durationMs}ms")
        chargeEtaText = text
        chargeEtaStartAt = SystemClock.uptimeMillis()
        chargeEtaEndAt = chargeEtaStartAt + durationMs
        postInvalidate()
    }

    /** Muestra un destello del modo vistazo durante [durationMs] y vuelve. */
    fun showGlance(
        kind: String,
        text: String,
        durationMs: Long = 2600,
        progress: Float = -1f,
    ) {
        glanceUntil = SystemClock.uptimeMillis() + durationMs
        glanceStartAt = SystemClock.uptimeMillis()
        setCenterContent(CenterContent.Glance(kind, text, progress))
        removeCallbacks(glanceRevertRunnable)
        postDelayed(glanceRevertRunnable, durationMs)
    }

    private fun contentFor(s: RingStatus): CenterContent = when {
        // F105: la descarga manda mientras dure (icono pulsante + lo que falta)
        s.downloadText != null -> CenterContent.Download(s.downloadIcon, s.downloadText)
        s.notificationIcon != null -> CenterContent.AppIcon(s.notificationIcon)
        s.countdownRemainingMs > 0 -> CenterContent.Glance("countdown", formatCountdown(s.countdownRemainingMs))
        // F22b: el rayo de carga manda sobre música/red (la notificación sigue primera)
        // F101b: el ETA ya NO va en el centro — se dibuja bajo el % (showChargeEta)
        s.charging -> CenterContent.Bolt
        s.musicPlaying -> CenterContent.Note
        s.onWifi -> CenterContent.Wifi
        else -> CenterContent.Label(s.networkLabel)
    }

    private fun formatCountdown(ms: Long): String {
        val totalSec = ((ms + 999) / 1000).toInt()
        val m = totalSec / 60
        val sec = (totalSec % 60).toString().padStart(2, '0')
        return "$m:$sec"
    }

    fun update(newStatus: RingStatus) {
        val wasCharging = status.charging
        // F70: al empezar/parar de cargar (modo Porcentaje) la ventana cambia
        // de alto para que el % no se corte
        if (wasCharging != newStatus.charging) requestLayout()
        status = newStatus
        // F107: si la cuenta atrás termina, se cierran los chips de suma
        if (addTimeVisible && newStatus.countdownRemainingMs <= 0) setAddTimeVisible(false)
        // F75: el badge se desplaza entre el % y su punto al conectar/desconectar
        if (msgPersist && wasCharging != newStatus.charging) {
            moveBadgeTo(if (newStatus.charging) 0f else 1f)
        }
        // F81: al conectar/desconectar el cargador el número RUEDA por el
        // arco hasta su sitio y el hueco superior se cierra/abre detrás
        if (pctTop && wasCharging != newStatus.charging) syncPctTop(rollAnimate = true)
        chargeAnimOn = RingSettings.chargingAnimEnabled(context)   // F40
        // F51: el icono del ring de media sigue el estado de reproducción
        if (mediaActive) setMediaPlayingIcon(newStatus.musicPlaying)
        // F30: durante un destello no se pisa el centro (la reversión lo recoloca)
        if (!isGlanceActive()) setCenterContent(contentFor(newStatus))
        if (!newStatus.charging) lastChargeLap = -1
        if (newStatus.charging && chargeAnimOn && !chargingAnimRunning) {
            chargingAnimRunning = true
            post(chargingAnimRunnable)
        }
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // F51: con el ring de media activo la ventana crece hacia abajo
        // F70: y con el modo Porcentaje, para que el % no se corte
        // F129: y con la píldora de llamada, para que el texto del llamador quepa
        val h = (ringSizePx + mediaExtraPx() + pctExtraPx()).toInt()
        setMeasuredDimension(callPillWidthPx().toInt(), h)
    }

    // ---------- Pinturas ----------
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val batteryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    // F107: chips de suma de tiempo (+1/+5/+10 min)
    private val chipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val chipTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    // F119: texto de la píldora de llamada (TextPaint para poder recortar
    // el nombre con ellipsize sin tocar la pintura de los chips)
    private val callTextPaint = android.text.TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.LEFT
        typeface = Typeface.DEFAULT_BOLD
    }
    // F74: el panel de mensajes mide sus líneas con este Paint (measureText)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
        letterSpacing = 0.02f
    }

    // ---------- Dibujo ----------
    override fun onDraw(canvas: Canvas) {
        if (appear <= 0.01f) return

        // F129: con la píldora de llamada la ventana es más ancha que el ring
        // y todo el dibujo va desplazado hacia la derecha (Gravity.END mantiene
        // el borde derecho, así que el ring no se mueve). Sin llamada el
        // desplazamiento es0 y no cambia nada: los puntos que dibujan con
        // cx = ringSizePx/2 siguen exactamente igual que antes.
        val fShift = (width - ringSizePx).toFloat()
        if (fShift != 0f) canvas.translate(fShift, 0f)

        val t = RingTheme.current
        val c = ringSizePx / 2f                     // centro local del ring
        val stroke = ringSizePx * strokeRatio
        val arcR = ringSizePx / 2f - stroke / 2f    // F129: del TAMAÑO del ring (no de c)
        val rect = RectF(c - arcR, c - arcR, c + arcR, c + arcR)

        // Parámetros según el estilo elegido
        var sweepIn = 1f          // despliegue del arco (0 = punto, 1 = completo)
        var ringAlpha = 1f
        var dotsAlpha = 1f
        var iconAlpha = 1f
        var scale = 1f
        var gapClose = 0f         // cierre del hueco (estilo "circle")
        var seedPoint = false     // "nace de un punto"
        var rotation = 0f         // F40: estilo "spin"
        var transY = 0f           // F40: estilo "slide"
        var foldSquash = 1f       // F113: aplastado vertical (folding2)
        var foldRot = 0f          // F113: giro del plegado (folding2)

        when (animStyleId) {
            RingSettings.ANIM_SOFT -> {
                scale = 0.8f + 0.2f * appear
                ringAlpha = appear
                dotsAlpha = appear
                iconAlpha = ((appear - 0.4f) / 0.6f).coerceIn(0f, 1f)
            }
            RingSettings.ANIM_CIRCLE -> {
                scale = 0.55f + 0.45f * min(1f, appear / 0.3f)
                ringAlpha = min(1f, appear / 0.3f)
                dotsAlpha = ((appear - 0.45f) / 0.35f).coerceIn(0f, 1f)
                iconAlpha = ((appear - 0.55f) / 0.45f).coerceIn(0f, 1f)
                gapClose = ((0.6f - appear) / 0.6f).coerceIn(0f, 1f)
            }
            RingSettings.ANIM_SPRING -> {
                val bounce = sin(appear * PI).toFloat()
                scale = 0.6f + 0.4f * appear + bounce * 0.12f
                ringAlpha = min(1f, appear * 1.6f)
                dotsAlpha = appear
                iconAlpha = ((appear - 0.5f) / 0.5f).coerceIn(0f, 1f)
            }
            // F40: estilos nuevos
            RingSettings.ANIM_SPIN -> {   // el ring gira hasta encajar
                rotation = (1f - appear) * -150f
                sweepIn = (appear / 0.75f).coerceIn(0f, 1f)
                scale = 0.85f + 0.15f * sweepIn
                ringAlpha = min(1f, appear * 1.5f)
                dotsAlpha = ((sweepIn - 0.5f) / 0.5f).coerceIn(0f, 1f)
                iconAlpha = ((appear - 0.55f) / 0.45f).coerceIn(0f, 1f)
            }
            RingSettings.ANIM_SLIDE -> {   // se desliza desde arriba
                transY = -(1f - appear) * dp(54f)
                ringAlpha = min(1f, appear * 1.5f)
                dotsAlpha = ((appear - 0.35f) / 0.5f).coerceIn(0f, 1f)
                iconAlpha = ((appear - 0.45f) / 0.55f).coerceIn(0f, 1f)
            }
            RingSettings.ANIM_WAVE -> {   // onda suave + puntos en cascada (abajo)
                scale = 1f + sin(appear * PI * 2).toFloat() * (1f - appear) * 0.06f
                ringAlpha = min(1f, appear * 2f)
                iconAlpha = ((appear - 0.3f) / 0.7f).coerceIn(0f, 1f)
            }
            RingSettings.ANIM_POP -> {   // aparece de golpe con overshoot
                val bounce = sin(appear * PI).toFloat()
                scale = 0.55f + 0.45f * appear + bounce * 0.16f
                sweepIn = (appear / 0.35f).coerceIn(0f, 1f)
                ringAlpha = min(1f, appear * 2.5f)
                dotsAlpha = ((appear - 0.2f) / 0.5f).coerceIn(0f, 1f)
                iconAlpha = ((appear - 0.25f) / 0.4f).coerceIn(0f, 1f)
            }
            // F98: estilos nuevos (Eclipse, Flujo, Gotas)
            RingSettings.ANIM_ECLIPSE -> {   // el anillo late como una corona eclipse
                rotation = (1f - appear) * -60f
                sweepIn = (appear / 0.6f).coerceIn(0f, 1f)
                scale = 0.92f + 0.08f * sin(appear * PI).toFloat()
                ringAlpha = min(1f, appear * 1.4f)
                dotsAlpha = ((appear - 0.5f) / 0.5f).coerceIn(0f, 1f)
                iconAlpha = ((appear - 0.6f) / 0.4f).coerceIn(0f, 1f)
            }
            RingSettings.ANIM_FLOW -> {   // F98: arco completo respirando como la aurora
                sweepIn = 1f
                scale = 1f + sin(appear * PI * 2).toFloat() * (1f - appear) * 0.05f
                ringAlpha = min(1f, appear * 1.3f)
                dotsAlpha = ((appear - 0.35f) / 0.45f).coerceIn(0f, 1f)
                iconAlpha = ((appear - 0.25f) / 0.75f).coerceIn(0f, 1f)
            }
            RingSettings.ANIM_DROPS -> {   // F98: sube suave y los puntos caen gota a gota
                transY = -(1f - appear) * dp(16f)
                ringAlpha = min(1f, appear * 1.5f)
                dotsAlpha = appear
                iconAlpha = ((appear - 0.6f) / 0.4f).coerceIn(0f, 1f)
            }
            else -> {   // ANIM_UNFOLD
                sweepIn = (appear / 0.7f).coerceIn(0f, 1f)
                scale = 0.85f + 0.15f * sweepIn
                iconAlpha = ((appear - 0.68f) / 0.32f).coerceIn(0f, 1f)
                dotsAlpha = ((sweepIn - 0.5f) / 0.5f).coerceIn(0f, 1f)   // base; escalonado por punto
                seedPoint = sweepIn <= 0.02f
            }
        }

        // ---------- F113: la salida PLEGADA manda sobre el estilo de entrada ----------
        // Solo cuando hay un plegado en marcha (foldOut > 0). Mecanismo
        // propio: no cambia los despliegues folding existentes.
        if (foldOut > 0f) {
            val f = foldOut
            gapClose = 0f
            seedPoint = false
            transY = 0f
            if (foldKind == 0) {
                // «folding»: el contenido se pliega primero y el anillo se
                // cierra como un abanico (el barrido va a0) encogiéndose.
                sweepIn = (1f - f).coerceIn(0f, 1f)
                scale = 1f - 0.22f * f
                ringAlpha = (1f - 0.7f * f).coerceIn(0f, 1f)
                dotsAlpha = (1f - 1.5f * f).coerceIn(0f, 1f)
                iconAlpha = (1f - 1.5f * f).coerceIn(0f, 1f)
            } else {
                // «folding2» (mejorado, misma temática): el anillo cierra
                // acelerado (f²) mientras gira y se aplasta como papel
                // (escala Y); el contenido se pliega antes que el anillo.
                sweepIn = (1f - f * f).coerceIn(0f, 1f)
                scale = 1f - 0.10f * f
                foldSquash = (1f - 0.85f * f * f).coerceAtLeast(0.05f)
                foldRot = f * 26f
                ringAlpha = (1f - 0.55f * f).coerceIn(0f, 1f)
                dotsAlpha = (1f - 2f * f).coerceIn(0f, 1f)
                iconAlpha = (1f - 2f * f).coerceIn(0f, 1f)
            }
        }

        canvas.save()
        canvas.translate(c, c)
        // F78: con Aurora Ambient en horizontal el ring se encoge (55 %)
        val shrinkK = 1f - 0.45f * ambientShrink
        // F113: foldSquash aplasta el eje Y y foldRot gira (solo folding2)
        canvas.scale(scale * shrinkK, scale * shrinkK * foldSquash)
        if (rotation != 0f || foldRot != 0f) canvas.rotate(rotation + foldRot)
        if (transY != 0f) canvas.translate(0f, transY)       // F40 slide
        canvas.translate(-c, -c)

        // Semilla del punto de partida (estilo "unfold")
        if (seedPoint) {
            val rad = Math.toRadians(arcStart.toDouble())
            val px = c + arcR * cos(rad).toFloat()
            val py = c + arcR * sin(rad).toFloat()
            dotPaint.color = adaptColor(t.dotOn)
            canvas.drawCircle(px, py, stroke * 0.6f, dotPaint)
            canvas.restore()
            return
        }

        // F81: hueco superior — parte el anillo en dos mientras el número
        // está arriba. Cabe el texto con margen (medido en vivo) y se abre
        // con el appear (sweepIn) para que entre en la animación normal.
        var gapHalf = 0f
        if (pctGap > 0.001f) {
            val savedSize = textPaint.textSize
            val savedBold = textPaint.isFakeBoldText
            textPaint.textSize = ringSizePx * pctTopSize
            textPaint.isFakeBoldText = true
            val numW = textPaint.measureText("${status.batteryPct}")
            textPaint.textSize = savedSize
            textPaint.isFakeBoldText = savedBold
            val rTop = arcR * pctTopRadius
            // margen: que el hueco respire alrededor de los dígitos (F81)
            val want = Math.toDegrees(
                atan2((numW / 2f + stroke + ringSizePx * 0.03f).toDouble(), rTop.toDouble())
            ).toFloat()
            gapHalf = max(18f, want) * pctGap * sweepIn
        }
        // F81: dibuja un arco respetando el hueco superior (si no, igual que
        // siempre — con la opción apagada gapHalf=0 y nada cambia)
        fun arcGap(start: Float, sweepArc: Float, paint: Paint) {
            if (sweepArc <= 0f) return
            if (gapHalf < 0.5f) {
                canvas.drawArc(rect, start, sweepArc, false, paint)
                return
            }
            // F81: trasladar el hueco al MARCO del arco (arcStart=-210,8 es
            // negativo;270° es -90° en ese marco — sin esta corrección el
            // corte nunca alcanzaba al arco y no se partía)
            var g0 = 270f - gapHalf
            while (g0 < start) g0 += 360f
            while (g0 >= start + 360f) g0 -= 360f
            val g1 = g0 + 2f * gapHalf
            val end = start + sweepArc
            if (start < g0) canvas.drawArc(rect, start, min(sweepArc, g0 - start), false, paint)
            if (end > g1) {
                val st = max(start, g1)
                canvas.drawArc(rect, st, end - st, false, paint)
            }
        }

        // 1. Pista de batería (F66: se revierte el círculo completo — el ring
        // vuelve a tener su hueco original, igual que siempre)
        trackPaint.strokeWidth = stroke
        trackPaint.color = withAlpha(adaptColor(t.batteryTrack), ringAlpha)
        arcGap(arcStart, arcSweep * sweepIn, trackPaint)

        // 2. Batería (color semántico por nivel; glow al cargar)
        val pct = status.batteryPct.coerceIn(0, 100)
        val batteryFull = arcSweep * pct / 100f
        val sweep = min(batteryFull, arcSweep * sweepIn)
        batteryPaint.strokeWidth = stroke
        // F22b: mientras carga el arco cambia a ámbar (si no, color semántico)
        // F99: con degradado, el color aclara a lo largo del arco (mismo tono)
        val arcBase = adaptColor(batteryColor())
        batteryPaint.color = withAlpha(arcBase, ringAlpha)
        batteryPaint.shader = if (arcGradient) arcGradientShader(arcBase, ringAlpha, c) else null
        if (status.charging && chargeAnimOn) {   // F40: interruptor de animación de carga
            // F29: glow sutil (antes exagerado) + destello suave al completar la vuelta
            val now = SystemClock.uptimeMillis()
            val pulse = 0.16f + 0.10f * sin(now / 620.0).toFloat()
            glowPaint.strokeCap = Paint.Cap.ROUND
            glowPaint.color = withAlpha(adaptColor(chargeColor), pulse * ringAlpha)
            glowPaint.strokeWidth = stroke + dp(2f)
            arcGap(arcStart, sweep, glowPaint)
            // Destello breve al completar cada vuelta del segmento (3,24 s)
            val lap = (now / 3240).toInt()
            if (lap != lastChargeLap) {
                lastChargeLap = lap
                lapFlashStart = now
            }
            val sinceFlash = now - lapFlashStart
            if (sinceFlash in 0..450) {
                val fa = 0.20f * (1f - sinceFlash / 450f)
                glowPaint.color = withAlpha(Color.WHITE, fa * ringAlpha)
                glowPaint.strokeWidth = stroke * 0.35f
                arcGap(arcStart, sweep, glowPaint)
            }
            // F68: el segmento viajero se dibuja AL FINAL (tras puntos y
            // números) para que atraviese el porcentaje y complete el circuito.
        }
        arcGap(arcStart, sweep, batteryPaint)

        // F50: destello de notificación — halo con el COLOR DE LA APP que
        // notifica (F117; si no hay, el acento del tema, como siempre)
        val pulseLeft = notifPulseUntil - SystemClock.uptimeMillis()
        if (pulseLeft > 0) {
            val pf = (pulseLeft / 700f).coerceIn(0f, 1f)
            glowPaint.strokeCap = Paint.Cap.ROUND
            glowPaint.color = withAlpha(
                adaptColor(notifPulseColor ?: t.dotOn), 0.55f * pf * pf * ringAlpha
            )
            glowPaint.strokeWidth = stroke + dp(3f)
            arcGap(arcStart, arcSweep * sweepIn, glowPaint)
        }

        // 3. Puntos de señal — en "Folding" aparecen uno a uno
        val dotR = ringSizePx * 0.04375f
        // F64 (opción): mientras carga, la fila de puntos se sustituye por el
        // PORCENTAJE de carga, justo donde estaban los puntos. El rayo central,
        // el porcentaje del centro y la animación de carga no cambian.
        val chargeMode = if (status.charging) dotsMode else 0
        val dotsAsPct = chargeMode == 2
        // F81: con el % arriba activo, el número F81 es el dueño del sitio
        // de abajo mientras carga: los puntos se ocultan, el rayo se come la
        // ventana y el % clásico (modo Porcentaje) no se dibuja (mismo
        // sitio, mismo texto — se evita el duplicado).
        val pctTopBottom = pctTop && status.charging
        val drawClassicBottom = dotsAsPct && !pctTop
        val bottomPctActive = drawClassicBottom || pctTopBottom
        val hideDots = dotsAsPct || pctTopBottom
        // F69: ventana angular que ocupa el % sobre la pista — el rayo se la
        // "come" en lugar de cruzar por detrás de los números.
        var pctWinStart = 50f
        var pctWinEnd = 130f
        if (bottomPctActive) {
            val pctAlpha = (appear / 0.4f).coerceIn(0f, 1f)
            val now = SystemClock.uptimeMillis()
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = ringSizePx * pctTextSize        // F67: ajustable (base0,281)
            val pyRaw = c + arcR * pctTextPos                    // F67: ajustable (base0,86)
            val baseOff = (textPaint.descent() + textPaint.ascent()) / 2f
            // F70: los dígitos y el % no tienen descendente — la tinta acaba
            // en la línea base. A la máxima altura la línea base se salía de
            // la vista y el canvas cortaba el número por la mitad: se limita
            // la línea base al borde inferior (sin agrandar la ventana del
            // overlay, que además es touchable).
            val pctBaseline = min(pyRaw - baseOff, height.toFloat())
            val py = pctBaseline + baseOff
            val pctText = "${status.batteryPct}%"
            // F69: ángulos de los extremos del texto vistos desde el centro
            // (se recalculan solos si cambian el tamaño o la posición)
            val tw2 = textPaint.measureText(pctText) / 2f
            val dY = py - c
            val endAng = Math.toDegrees(atan2(dY.toDouble(), tw2.toDouble())).toFloat()
            pctWinStart = min(endAng - 3f, 85f)
            pctWinEnd = max(180f - endAng + 3f, 95f)
            if (drawClassicBottom) {
                // F69: glow por fases — sube DESPACIO mientras el % se come el
                // rayo, se mantiene mientras lo traga y baja al salir por el
                // otro lado (smoothstep en ambos bordes).
                val h = ((arcStart + (now / 9f)) % 360f + 360f) % 360f
                val rise0 = pctWinStart - 20f
                val hold0 = (pctWinStart + pctWinEnd) / 2f - 10f
                val fall0 = pctWinEnd - 20f
                val rayGlow = if (status.charging && chargeAnimOn) when {
                    h < rise0 -> 0f
                    h < hold0 -> { val u = (h - rise0) / (hold0 - rise0); u * u * (3f - 2f * u) }
                    h < fall0 -> 1f
                    h < fall0 + 40f -> { val u = (h - fall0) / 40f; 1f - u * u * (3f - 2f * u) }
                    else -> 0f
                } else 0f
                // Base: color semántico de batería (los colores NO cambian)
                // F85: desplazamiento horizontal (slider;0 = centrado)
                val pctCx = c + arcR * pctTextX
                textPaint.clearShadowLayer()
                textPaint.color = withAlpha(adaptColor(batteryColor()), pctAlpha)
                canvas.drawText(pctText, pctCx, pctBaseline, textPaint)
                // F66/F69: glow BLANCO encima (sin alterar el color base)
                if (rayGlow > 0.01f) {
                    textPaint.setShadowLayer(ringSizePx * 0.085f, 0f, 0f, Color.WHITE)
                    textPaint.color = withAlpha(Color.WHITE, rayGlow * 0.8f * pctAlpha)
                    canvas.drawText(pctText, pctCx, pctBaseline, textPaint)
                    textPaint.clearShadowLayer()
                }
            }
        }
        // F81: el número (SOLO dígitos) — arriba en el hueco mientras no
        // carga; al conectar el cargador RUEDA por el arco hasta abajo a su
        // sitio de carga, donde muestra también el "%". Color semántico de
        // batería y negrita, como en la imagen del usuario.
        if (pctNumAlpha > 0.01f || pctGap > 0.01f) {
            val tlog = SystemClock.uptimeMillis()
            if (tlog - lastPctTopLog > 1200) {
                lastPctTopLog = tlog
                android.util.Log.d(
                    "AuroraDbg",
                    "F81 draw a=$pctNumAlpha g=$pctGap gh=$gapHalf sw=$sweepIn roll=$pctRoll top=$pctTop ring=$ringSizePx c=$c"
                )
            }
        }
        if (pctNumAlpha > 0.01f) {
            val numAlpha = (appear / 0.4f).coerceIn(0f, 1f) * pctNumAlpha
            val ang = 270f + 180f * pctRoll          //270°=arriba ·450°=abajo
            val rTop = arcR * pctTopRadius
            val rBot = arcR * pctTextPos             // F67: sitio de carga (ajustable)
            val r = rTop + (rBot - rTop) * pctRoll
            val rad = Math.toRadians(ang.toDouble())
            // F85: el desplazamiento horizontal aplica al asentarse abajo
            // (roll=1); arriba el número sigue centrado en su hueco
            val nx = c + (r * cos(rad)).toFloat() + arcR * pctTextX * pctRoll
            val ny = c + (r * sin(rad)).toFloat()
            // tamaño: morfa del arriba (0,22) al ajustable F67 al llegar abajo
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = ringSizePx * (pctTopSize + (pctTextSize - pctTopSize) * pctRoll)
            textPaint.isFakeBoldText = true
            val digits = "${status.batteryPct}"
            val baseOff = (textPaint.descent() + textPaint.ascent()) / 2f
            // F70: misma guarda que el % clásico — nunca bajo el borde
            val baseline = min(ny - baseOff, height.toFloat())
            val dw = textPaint.measureText(digits)
            textPaint.clearShadowLayer()
            textPaint.color = withAlpha(adaptColor(batteryColor()), numAlpha)
            canvas.drawText(digits, nx, baseline, textPaint)
            // el "%" aparece al llegar abajo (roll>0,75) sin mover los dígitos
            if (pctRoll > 0.75f) {
                val pa = ((pctRoll - 0.75f) / 0.25f) * numAlpha
                val pw = textPaint.measureText("%")
                textPaint.color = withAlpha(adaptColor(batteryColor()), pa)
                canvas.drawText("%", nx + dw / 2f + pw / 2f, baseline, textPaint)
            }
            // F66/F69: glow blanco del rayo al pasar (mismo envolvente que el
            // % clásico) cuando el número está asentado abajo
            if (status.charging && chargeAnimOn && pctRoll > 0.5f) {
                val now = SystemClock.uptimeMillis()
                val h = ((arcStart + (now / 9f)) % 360f + 360f) % 360f
                val rise0 = pctWinStart - 20f
                val hold0 = (pctWinStart + pctWinEnd) / 2f - 10f
                val fall0 = pctWinEnd - 20f
                val rayGlow = when {
                    h < rise0 -> 0f
                    h < hold0 -> { val u = (h - rise0) / (hold0 - rise0); u * u * (3f - 2f * u) }
                    h < fall0 -> 1f
                    h < fall0 + 40f -> { val u = (h - fall0) / 40f; 1f - u * u * (3f - 2f * u) }
                    else -> 0f
                }
                if (rayGlow > 0.01f) {
                    textPaint.setShadowLayer(ringSizePx * 0.085f, 0f, 0f, Color.WHITE)
                    textPaint.color = withAlpha(Color.WHITE, rayGlow * 0.8f * numAlpha)
                    canvas.drawText(digits, nx, baseline, textPaint)
                    textPaint.clearShadowLayer()
                }
            }
            textPaint.isFakeBoldText = false
        }

        // F101b: ETA de carga BAJO el % — baja desde el % hasta su sitio,
        // se queda (10 s) y vuelve al % con rampa lineal (mismo espíritu de
        // fundido que los dots). Se repite cada15 min desde el servicio.
        val etaNow = SystemClock.uptimeMillis()
        if (chargeEtaText != null && etaNow < chargeEtaEndAt) {
            val ramp = 450f
            val p = when {
                etaNow < chargeEtaStartAt + ramp -> (etaNow - chargeEtaStartAt) / ramp
                etaNow > chargeEtaEndAt - ramp -> (chargeEtaEndAt - etaNow) / ramp
                else -> 1f
            }.coerceIn(0f, 1f)
            // ancla = sitio del % (F81 arriba→rueda abajo; si no, el clásico)
            val anchorY = if (pctNumAlpha > 0.01f) {
                val angEta = 270f + 180f * pctRoll
                val rTop2 = arcR * pctTopRadius
                val rBot2 = arcR * pctTextPos
                val r2 = rTop2 + (rBot2 - rTop2) * pctRoll
                c + (r2 * sin(Math.toRadians(angEta.toDouble()))).toFloat()
            } else c + arcR * pctTextPos
            val etaCx = c + arcR * pctTextX       // F85: mismo centro que el %
            textPaint.isFakeBoldText = false
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = ringSizePx * 0.14f   // F111: antes0,105 — se veía pequeño
            val etaOff = (textPaint.descent() + textPaint.ascent()) / 2f
            // "baja" desde el %: delta = ahora0,21 (antes0,145) — con la
            // letra más grande hacía falta bajar más para no pisar el % (F111)
            val etaY = anchorY + ringSizePx * 0.21f * p
            val etaBaseline = min(etaY - etaOff, height.toFloat())
            textPaint.color = withAlpha(adaptColor(batteryColor()), p * appear)
            canvas.drawText(chargeEtaText!!, etaCx, etaBaseline, textPaint)
            postInvalidateDelayed(50)   // anima mientras esté activo
        }

        if (!hideDots) for (i in 0 until 4) {
            // F51: el punto 2 es el que "baja" a formar el ring de multimedia;
            // F52: al mantener pulsado, los puntos 1 y 3 también bajan (skip);
            // F58: el punto 0 baja para formar la burbuja de la brújula
            if (dotTraveling && i == 2) continue
            if (skipRevealed && (i == 1 || i == 3)) continue
            if (compassPointOut && i == 0) continue
            if ((qaActive || qaPointOut) && (i == 1 || i == 3)) continue   // F61
            if (msgPointOut && i == msgSource) continue                    // F63
            if (privacyPointOut && i == privacySource) continue            // F134
            val angleDeg = 60f + i * 20f
            val rad = Math.toRadians(angleDeg.toDouble())
            val x = c + (arcR * cos(rad)).toFloat()
            val y = c + (arcR * sin(rad)).toFloat()
            val base = if (i < status.signalLevel) t.dotOn else t.dotOff
            val dotAlpha = if (animStyleId == RingSettings.ANIM_UNFOLD) {
                // F15b: uno a uno (y al salir, al revés)
                ((sweepIn - (0.5f + i * 0.12f)) / 0.12f).coerceIn(0f, 1f)
            } else if (animStyleId == RingSettings.ANIM_WAVE) {
                // F40: cascada de onda (al salir, al revés)
                ((appear - (0.25f + i * 0.11f)) / 0.14f).coerceIn(0f, 1f)
            } else if (animStyleId == RingSettings.ANIM_DROPS) {
                // F98: gota a gota (al salir, al revés)
                ((appear - (0.55f + i * 0.13f)) / 0.14f).coerceIn(0f, 1f)
            } else {
                dotsAlpha
            }
            // F24: mientras carga, el segmento viajero enciende cada punto
            // de su color al pasar (estela ancha de 85° con curva fuerte).
            var dotAlphaFinal = dotAlpha
            val dotColor = when {
                // F64: modo "nivel" — un punto por cada 25 % de carga
                chargeMode == 1 -> {
                    val lit = ((status.batteryPct + 24) / 25).coerceIn(0, 4)   // techo(pct/25)
                    if (i < lit) batteryColor() else t.dotOff
                }
                status.charging && chargeAnimOn -> {   // F40: estela clásica
                    val nowC = SystemClock.uptimeMillis()
                    val head = ((arcStart + (nowC / 9f) % 360f) % 360f + 360f) % 360f
                    val behind = ((head - angleDeg) % 360f + 360f) % 360f
                    val inten = if (behind < 85f) Math.pow((1f - behind / 85f).toDouble(), 0.7).toFloat() else 0f
                    if (inten > 0f) {
                        dotAlphaFinal = maxOf(dotAlpha, inten)
                        blendColor(base, chargeDotColors[i], inten)
                    } else base
                }
                else -> base
            }
            // F78: con Aurora Ambient en horizontal los puntos se recogen
            // hacia el centro y se desvanecen (el anillo se lleva lo suyo)
            var dx = x
            var dy = y
            var dAlpha = dotAlphaFinal
            if (ambientShrink > 0f) {
                val rk = 1f - ambientShrink
                dx = c + (x - c) * rk
                dy = c + (y - c) * rk
                dAlpha = dAlpha * rk
            }
            dotPaint.color = withAlpha(adaptColor(dotColor), dAlpha)
            canvas.drawCircle(dx, dy, dotR, dotPaint)
        }

        // F68/F69: el rayo VUELVE a recorrer el ring — se dibuja el ÚLTIMO
        // de la pista, sobre los puntos. F69 (solo modo Porcentaje): el % se
        // lo "come" — el rayo se encoge al entrar por un lado, desaparece
        // mientras el % lo traga (glow al máximo) y vuelve a salir por el
        // otro sin cruzar nunca por detrás de los números.
        if (status.charging && chargeAnimOn) {
            val travelRay = (SystemClock.uptimeMillis() / 9f) % 360f
            val hRay = ((arcStart + travelRay) % 360f + 360f) % 360f
            glowPaint.strokeCap = Paint.Cap.ROUND
            glowPaint.color = withAlpha(Color.WHITE, 0.55f * ringAlpha)
            glowPaint.strokeWidth = stroke * 0.45f
            val overlapsWindow = bottomPctActive &&
                hRay < pctWinEnd && hRay + 20f > pctWinStart
            if (overlapsWindow) {
                // Parte del segmento ANTES de la ventana (se va comiendo)
                if (hRay < pctWinStart) {
                    canvas.drawArc(rect, hRay, pctWinStart - hRay, false, glowPaint)
                }
                // Parte que sobresale por el OTRO lado (reaparece al salir)
                if (hRay + 20f > pctWinEnd) {
                    val s = max(hRay, pctWinEnd)
                    canvas.drawArc(rect, s, hRay + 20f - s, false, glowPaint)
                }
            } else {
                canvas.drawArc(rect, hRay, 20f, false, glowPaint)
            }
        }

        // 3b. Estilo "circle": el hueco se cierra con el acento del tema
        if (gapClose > 0f) {
            glowPaint.color = withAlpha(adaptColor(t.dotOn), 0.35f * gapClose * ringAlpha)
            glowPaint.strokeWidth = stroke * 0.9f
            canvas.drawArc(rect, arcStart + arcSweep, 360f - arcSweep, false, glowPaint)
        }

        // 3c. F16: porcentaje de batería dentro del ring (color semántico)
        if (showBatteryPct) {
            val pctAlpha = (appear / 0.4f).coerceIn(0f, 1f)
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.color = withAlpha(adaptColor(batteryColor()), pctAlpha)
            textPaint.textSize = ringSizePx * 0.135f
            val py = c + arcR * 0.52f
            val baseline = py - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText("$pct", c, baseline, textPaint)
        }

        // 4. Centro con animación de transformación
        drawCenter(canvas, c, c, iconAlpha)

        canvas.restore()

        // F51/F58: gota que baja desde el punto + ring de multimedia
        drawMediaLayer(canvas)
        // F58: burbuja de brújula (tamaño del ring principal, debajo de todo)
        drawCompassLayer(canvas)
        // F61: burbujas de acciones rápidas ⏱ y 🧭 (los dos puntos que bajan)
        drawQuickActionsLayer(canvas)
        // F63: burbuja de mensaje 💬 con badge de no leídos
        drawMsgLayer(canvas)
        // F121: burbuja de aviso de accesos (cámara/micro/ubicación)
        drawPrivacyLayer(canvas)
        // F119: píldora de llamada (la última de la pila)
        drawCallLayer(canvas)
        // F107: chips de suma de tiempo (+1/+5/+10 min)
        drawAddTimeLayer(canvas)

        if (fShift != 0f) canvas.translate(-fShift, 0f)   // F129: deshacer
    }

    /**
     * F51 — Capa de multimedia: la gota que cae desde el punto (índice 2) del
     * ring principal hasta el centro del ring de media, y el propio ring de
     * media (pista + arco de acento completo + icono ▶/⏸ con morph).
     * Se dibuja FUERA de las transformaciones del ring principal.
     */
    private fun drawMediaLayer(canvas: Canvas) {
        if (!dotTraveling && mediaAppear <= 0.01f) return
        val t = RingTheme.current
        val msz = mediaBubbleSize()   // F59: ×1,25
        val mcx = ringSizePx / 2f
        val mcy = ringSizePx + dp(10f) + msz / 2f

        // Gota en tránsito (solo durante la caída; luego "se convierte" en el ring)
        if (dotTraveling && dotDrop < 1f && mediaAppear <= 0.01f) {
            val stroke = ringSizePx * strokeRatio
            val arcR = ringSizePx / 2f - stroke / 2f
            val rad = Math.toRadians(100.0)
            val sx = ringSizePx / 2f + (arcR * cos(rad)).toFloat()
            val sy = ringSizePx / 2f + (arcR * sin(rad)).toFloat()
            val x = sx + (mcx - sx) * dotDrop
            val y = sy + (mcy - sy) * dotDrop
            dotPaint.color = adaptColor(t.dotOn)
            canvas.drawCircle(x, y, ringSizePx * 0.04375f, dotPaint)
        }

        if (mediaAppear > 0.01f) {
            val ma = mediaAppear
            val sweepIn = min(1f, ma / 0.75f)
            val scale = 0.85f + 0.15f * sweepIn
            val ringAlpha = min(1f, ma * 1.5f)
            val iconAlpha = ((ma - 0.55f) / 0.45f).coerceIn(0f, 1f)
            val stroke = msz * strokeRatio
            val mr = msz / 2f - stroke / 2f
            val rect = RectF(mcx - mr, mcy - mr, mcx + mr, mcy + mr)
            canvas.save()
            canvas.translate(mcx, mcy)
            canvas.scale(scale, scale)
            canvas.translate(-mcx, -mcy)
            // Pista o portada del álbum (F60): el disco llena el interior
            val art = albumArt
            if (art != null) {
                canvas.save()
                val oval = Path()
                oval.addOval(
                    RectF(mcx - mr, mcy - mr, mcx + mr, mcy + mr),
                    Path.Direction.CW
                )
                canvas.clipPath(oval)
                val artPaint = Paint(Paint.FILTER_BITMAP_FLAG)
                canvas.drawBitmap(art, null, RectF(mcx - mr, mcy - mr, mcx + mr, mcy + mr), artPaint)
                // Velo sutil para que el icono se lea sobre cualquier carátula
                fillPaint.color = Color.argb(105, 0, 0, 0)
                canvas.drawCircle(mcx, mcy, mr, fillPaint)
                canvas.restore()
            } else {
                trackPaint.strokeWidth = stroke
                trackPaint.color = withAlpha(adaptColor(t.batteryTrack), ringAlpha)
                canvas.drawArc(rect, -90f, 360f * sweepIn, false, trackPaint)
            }
            // Arco de acento completo — F56: se va consumiendo con la canción
            batteryPaint.strokeWidth = stroke
            batteryPaint.color = withAlpha(adaptColor(t.dotOn), ringAlpha)
            val drainSweep = if (mediaProgress in 0f..1f) {
                360f * (1f - mediaProgress)
            } else 360f
            canvas.drawArc(rect, -90f, drainSweep * sweepIn, false, batteryPaint)
            // Icono ▶/⏸ con morph de280 ms
            if (iconAlpha > 0.01f) drawMediaIcon(canvas, mcx, mcy, msz, iconAlpha)
            canvas.restore()
        }

        // F53: pila vertical de controles de skip (adelantar arriba, atrasar abajo)
        // — persistentes: solo salen con otra pulsación larga o con el ring de media.
        if (skipRevealed || skipDrop > 0f) {
            val dotR = ringSizePx * 0.04375f
            val stroke0 = ringSizePx * strokeRatio
            val arcR = ringSizePx / 2f - stroke0 / 2f
            val ctrlR = skipCtrlRadius()   // F54: igual que el de reproducción
            val (tf, tb) = skipTargets()
            val sources = doubleArrayOf(80.0, 120.0)
            val targets = arrayOf(tf, tb)
            for (k in 0..1) {
                val rad = Math.toRadians(sources[k])
                val sx = ringSizePx / 2f + (arcR * cos(rad)).toFloat()
                val sy = ringSizePx / 2f + (arcR * sin(rad)).toFloat()
                val x = sx + (targets[k].first - sx) * skipDrop
                val y = sy + (targets[k].second - sy) * skipDrop
                val r = dotR + (ctrlR - dotR) * skipDrop
                // Círculo (borde) que nace del punto
                val circA = (skipDrop * 1.4f).coerceIn(0f, 1f)
                iconPaint.strokeWidth = msz * 0.07f * skipDrop.coerceAtLeast(0.2f)
                iconPaint.color = withAlpha(adaptColor(t.dotOn), circA)
                canvas.drawCircle(x, y, r, iconPaint)
                // Icono doble (▶▶ adelantar / ◀◀ atrasar) al acabar la caída
                val iconA = ((skipDrop - 0.55f) / 0.45f).coerceIn(0f, 1f)
                if (iconA > 0.01f) drawSkipGlyph(canvas, x, y, r, k == 0, iconA)
            }
        }
    }

    /** F59: icono doble de salto de pista (adelantar = triángulos a la derecha),
     *  proporción original sobre el círculo ya agrandado. */
    private fun drawSkipGlyph(
        canvas: Canvas, cx: Float, cy: Float, r: Float, forward: Boolean, alpha: Float
    ) {
        val s = r * 0.40f
        val w = 1.2f * s
        val gap = 0.08f * r
        val x0 = -(w * 2f + gap) / 2f
        fillPaint.color = withAlpha(adaptColor(RingTheme.current.glyph), alpha)
        for (i in 0..1) {
            val bx = x0 + i * (w + gap)
            val path = Path()
            if (forward) {
                path.moveTo(bx, -s)
                path.lineTo(bx + w, 0f)
                path.lineTo(bx, s)
            } else {
                path.moveTo(bx + w, -s)
                path.lineTo(bx, 0f)
                path.lineTo(bx + w, s)
            }
            path.close()
            canvas.save()
            canvas.translate(cx, cy)
            canvas.drawPath(path, fillPaint)
            canvas.restore()
        }
    }

    /** F51: icono play/pause con crossfade+escala (mismo morph que el centro). */
    private fun drawMediaIcon(canvas: Canvas, cx: Float, cy: Float, msz: Float, alpha: Float) {
        val glyph = adaptColor(RingTheme.current.glyph)
        val tp = mediaIconTransition
        fun shape(isPlay: Boolean) {
            if (isPlay) {
                // F59: proporción original (el 25 % era para el círculo, no el glifo)
                val path = Path()
                path.moveTo(-0.15f * msz, -0.23f * msz)
                path.lineTo(0.24f * msz, 0f)
                path.lineTo(-0.15f * msz, 0.23f * msz)
                path.close()
                canvas.drawPath(path, fillPaint)
            } else {
                val w = 0.115f * msz
                val h = 0.46f * msz
                canvas.drawRoundRect(
                    RectF(-0.21f * msz, -h / 2, -0.21f * msz + w, h / 2),
                    w / 2, w / 2, fillPaint
                )
                canvas.drawRoundRect(
                    RectF(0.095f * msz, -h / 2, 0.095f * msz + w, h / 2),
                    w / 2, w / 2, fillPaint
                )
            }
        }
        val prev = mediaIconPrev
        if (prev != null && tp < 1f) {
            canvas.save()
            canvas.translate(cx, cy)
            val s = 1f - 0.25f * tp
            canvas.scale(s, s)
            fillPaint.color = withAlpha(glyph, (1f - tp) * alpha)
            shape(prev)
            canvas.restore()
        }
        canvas.save()
        canvas.translate(cx, cy)
        val s = 0.75f + 0.25f * tp
        canvas.scale(s, s)
        fillPaint.color = withAlpha(glyph, tp * alpha)
        shape(mediaIconIsPlay)
        canvas.restore()
        if (tp >= 1f) mediaIconPrev = null
    }

    /** F24: mezcla lineal entre dos colores (para iluminar los puntos). */
    private fun blendColor(a: Int, b: Int, f: Float): Int {
        fun lerp(x: Int, y: Int) = (x + (y - x) * f).toInt()
        return Color.rgb(
            lerp(Color.red(a), Color.red(b)),
            lerp(Color.green(a), Color.green(b)),
            lerp(Color.blue(a), Color.blue(b))
        )
    }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val a = (alpha * ((color ushr 24) and 0xFF)).toInt().coerceIn(0, 255)
        return (a shl 24) or (color and 0x00FFFFFF)
    }

    // ---------- Transformación del centro ----------
    private var currentContent: CenterContent = CenterContent.Wifi
    private var previousContent: CenterContent? = null
    private var transition = 1f

    private val morphAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 280
        interpolator = DecelerateInterpolator()
        addUpdateListener {
            transition = it.animatedValue as Float
            invalidate()
        }
    }

    private fun setCenterContent(content: CenterContent) {
        if (content == currentContent) return
        // F105: la descarga solo actualiza el texto cada2s — sin morph (evita
        // que el icono parpadee entre transiciones; el pulso lo da su dibujo)
        if (content is CenterContent.Download && currentContent is CenterContent.Download &&
            content.icon == (currentContent as CenterContent.Download).icon
        ) {
            currentContent = content
            return
        }
        previousContent = currentContent
        currentContent = content
        transition = 0f
        morphAnimator.cancel()
        morphAnimator.start()
    }

    private fun drawCenter(canvas: Canvas, cx: Float, cy: Float, iconAlpha: Float) {
        if (iconAlpha <= 0.01f) return
        val k = ringSizePx / baseBoxPx * glyphScaleFactor * (0.85f + 0.15f * iconAlpha)
        previousContent?.let { prev ->
            val alpha = (1f - transition) * iconAlpha
            if (alpha > 0.01f) {
                drawGlyph(canvas, cx, cy, k * (1f - 0.25f * transition), alpha, prev)
            }
        }
        drawGlyph(canvas, cx, cy, k * (0.75f + 0.25f * transition), transition * iconAlpha, currentContent)
        if (transition >= 1f) previousContent = null
    }

    private fun drawGlyph(
        canvas: Canvas, cx: Float, cy: Float,
        scale: Float, alpha: Float, content: CenterContent
    ) {
        val ai = (alpha * 255).toInt().coerceIn(0, 255)
        val glyph = adaptColor(RingTheme.current.glyph)
        iconPaint.color = glyph
        fillPaint.color = glyph
        textPaint.color = glyph
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(scale, scale)
        canvas.translate(-cx, -cy)
        when (content) {
            CenterContent.Wifi -> drawWifi(canvas, cx, cy, ai)
            is CenterContent.Label -> drawLabel(canvas, cx, cy, content.text, ai)
            CenterContent.Note -> drawNote(canvas, cx, cy, ai)
            CenterContent.Bolt -> drawBolt(canvas, cx, cy, ai)
            is CenterContent.Glance ->
                drawGlance(canvas, cx, cy, ai, content.kind, content.text, content.progress)
            is CenterContent.AppIcon -> drawAppIcon(canvas, cx, cy, content.bmp, ai)
            is CenterContent.Download -> drawDownload(canvas, cx, cy, ai, content)
        }
        canvas.restore()
    }

    // ---------- Glifos (caja base de 64 dp) ----------

    private fun drawWifi(canvas: Canvas, cx: Float, cy: Float, alpha: Int) {
        val baseY = cy + dp(5f)
        iconPaint.alpha = alpha
        iconPaint.strokeWidth = dp(2.2f)
        for (r in floatArrayOf(dp(4.2f), dp(7.8f), dp(11.4f))) {
            val rect = RectF(cx - r, baseY - r, cx + r, baseY + r)
            canvas.drawArc(rect, -135f, 90f, false, iconPaint)
        }
        fillPaint.alpha = alpha
        canvas.drawCircle(cx, baseY, dp(1.7f), fillPaint)
    }

    private fun drawLabel(canvas: Canvas, cx: Float, cy: Float, text: String, alpha: Int) {
        textPaint.textAlign = Paint.Align.CENTER // F31: centrado siempre (los vistazos lo tocaban)
        textPaint.alpha = alpha
        textPaint.textSize = dp(14f)
        val baseline = cy - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(text, cx, baseline, textPaint)
    }

    private fun drawNote(canvas: Canvas, cx: Float, cy: Float, alpha: Int) {
        fillPaint.alpha = alpha
        iconPaint.alpha = alpha
        val headR = dp(3.6f)
        val headCx = cx - dp(3.2f)
        val headCy = cy + dp(6f)
        canvas.save()
        canvas.rotate(-20f, headCx, headCy)
        canvas.drawOval(
            headCx - headR, headCy - headR * 0.72f,
            headCx + headR, headCy + headR * 0.72f, fillPaint
        )
        canvas.restore()
        iconPaint.strokeWidth = dp(2f)
        val stemX = headCx + headR * 0.92f
        canvas.drawLine(stemX, headCy - dp(1f), stemX, cy - dp(9f), iconPaint)
        val flag = Path().apply {
            moveTo(stemX, cy - dp(9f))
            cubicTo(
                stemX + dp(5.5f), cy - dp(7f),
                stemX + dp(5.5f), cy - dp(3.5f),
                stemX + dp(2f), cy - dp(1.5f)
            )
        }
        canvas.drawPath(flag, iconPaint)
    }

    /** F22b: rayo de carga con pulso suave (caja de diseño 64 dp). */
    private fun drawBolt(canvas: Canvas, cx: Float, cy: Float, alpha: Int, color: Int = chargeColor) {
        val u = dp(1f)
        val pulse = 0.92f + 0.08f * sin(SystemClock.uptimeMillis() / 380.0).toFloat()
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(pulse, pulse)
        canvas.translate(-cx, -cy)
        val path = Path().apply {
            moveTo(cx + 2.2f * u, cy - 11f * u)
            lineTo(cx - 4.2f * u, cy + 1.5f * u)
            lineTo(cx - 0.6f * u, cy + 1.5f * u)
            lineTo(cx - 2.2f * u, cy + 11f * u)
            lineTo(cx + 5.2f * u, cy - 2f * u)
            lineTo(cx + 1.4f * u, cy - 2f * u)
            close()
        }
        fillPaint.color = withAlpha(adaptColor(color), alpha / 255f)
        canvas.drawPath(path, fillPaint)
        canvas.restore()
    }

    /** F30: dibuja un destello del modo vistazo en el centro del ring. */
    private fun drawGlance(
        canvas: Canvas, cx: Float, cy: Float, alpha: Int,
        kind: String, text: String, progress: Float = -1f,
    ) {
        val a = alpha / 255f
        fun centeredText(body: String, yOff: Float, sp: Float, color: Int) {
            textPaint.textSize = dp(sp)
            textPaint.color = withAlpha(adaptColor(color), a)
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(body, cx, cy + yOff - (textPaint.fontMetrics.ascent + textPaint.fontMetrics.descent) / 2, textPaint)
            textPaint.textAlign = Paint.Align.CENTER
        }
        when (kind) {
            "clock" -> drawLabel(canvas, cx, cy, text, alpha)
            "alarm" -> {
                // Mini despertador (círculo + manecillas + campanas) sobre la hora
                val r = dp(5.5f)
                val iy = cy - dp(6f)
                iconPaint.color = withAlpha(Color.WHITE, a)
                iconPaint.strokeWidth = dp(1.6f)
                canvas.drawCircle(cx, iy, r, iconPaint)
                canvas.drawLine(cx, iy, cx, iy - r * 0.65f, iconPaint)
                canvas.drawLine(cx, iy, cx + r * 0.55f, iy + r * 0.2f, iconPaint)
                canvas.drawLine(cx - r * 0.8f, iy - r * 0.9f, cx - r * 0.45f, iy - r * 0.45f, iconPaint)
                canvas.drawLine(cx + r * 0.8f, iy - r * 0.9f, cx + r * 0.45f, iy - r * 0.45f, iconPaint)
                centeredText(text, dp(9f), 12f, Color.WHITE)
            }
            "countdown" -> {
                textPaint.textSize = dp(16f)
                textPaint.color = withAlpha(Color.WHITE, a)
                textPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(text, cx, cy - (textPaint.fontMetrics.ascent + textPaint.fontMetrics.descent) / 2, textPaint)
                textPaint.textAlign = Paint.Align.CENTER
            }
            "full" -> {
                drawBolt(canvas, cx, cy - dp(4f), alpha)
                centeredText(text, dp(10f), 11f, Color.WHITE)
            }
            "low" -> {
                drawBolt(canvas, cx, cy - dp(4f), alpha, Color.rgb(255, 107, 107))
                centeredText(text, dp(10f), 11f, Color.rgb(255, 107, 107))
            }
            "done" -> {
                val check = Path().apply {
                    moveTo(cx - dp(6f), cy - dp(5f))
                    lineTo(cx - dp(2f), cy - dp(1f))
                    lineTo(cx + dp(7f), cy - dp(8f))
                }
                iconPaint.color = withAlpha(Color.rgb(74, 222, 128), a)
                iconPaint.strokeWidth = dp(2.4f)
                iconPaint.strokeCap = Paint.Cap.ROUND
                iconPaint.strokeJoin = Paint.Join.ROUND
                canvas.drawPath(check, iconPaint)
                centeredText(text, dp(9f), 11f, Color.WHITE)
            }
            "temp" -> {
                // F122: termómetro dibujado (bulbo + columna) + temperatura
                val col = Color.rgb(255, 107, 107)
                iconPaint.color = withAlpha(col, a)
                iconPaint.strokeWidth = dp(2.2f)
                iconPaint.strokeCap = Paint.Cap.ROUND
                val ty = cy - dp(5f)
                canvas.drawLine(cx, ty - dp(6f), cx, ty + dp(3f), iconPaint)
                canvas.drawCircle(cx, ty + dp(5f), dp(3.2f), iconPaint)
                centeredText(text, dp(11f), 11f, col)
            }
            "bt" -> {
                // F102: auricular (arco + dos almohadillas) sobre «Nombre · 80%»
                val u = dp(1f)
                val r = 8f * u
                val iy = cy - dp(6f)
                iconPaint.color = withAlpha(Color.WHITE, a)
                iconPaint.strokeWidth = 2f * u
                canvas.drawArc(
                    RectF(cx - r, iy - r, cx + r, iy + r),
                    200f, 140f, false, iconPaint
                )
                fillPaint.color = withAlpha(Color.WHITE, a)
                canvas.drawRoundRect(
                    RectF(cx - r - 1.5f * u, iy + 1f * u, cx - r + 3.5f * u, iy + 7f * u),
                    1.5f * u, 1.5f * u, fillPaint
                )
                canvas.drawRoundRect(
                    RectF(cx + r - 3.5f * u, iy + 1f * u, cx + r + 1.5f * u, iy + 7f * u),
                    1.5f * u, 1.5f * u, fillPaint
                )
                // F112c: el nombre del accesorio es variable (puede ser largo)
                // → se baja el tamaño hasta que el texto quepa DENTRO del ring
                // (antes «Aurufonos · 80%» se recortaba en los bordes).
                textPaint.textAlign = Paint.Align.CENTER
                var spBt = 11f
                textPaint.textSize = dp(spBt)
                val maxWBt = ringSizePx * 0.92f
                while (textPaint.measureText(text) > maxWBt && spBt > 5.5f) {
                    spBt -= 0.5f
                    textPaint.textSize = dp(spBt)
                }
                textPaint.color = withAlpha(Color.WHITE, a)
                val yBt = cy + dp(9f) -
                    (textPaint.fontMetrics.ascent + textPaint.fontMetrics.descent) / 2f
                canvas.drawText(text, cx, yBt, textPaint)
            }
            "steps" -> {
                // F109: huella dentro de un arco de progreso sobre «7.432/10.000»
                val u = dp(1f)
                val icy = cy - dp(7f)
                val rr = 9.5f * u
                iconPaint.strokeWidth = 2f * u
                iconPaint.color = withAlpha(Color.rgb(56, 66, 80), a)
                canvas.drawArc(
                    RectF(cx - rr, icy - rr, cx + rr, icy + rr), -90f, 360f, false, iconPaint
                )
                if (progress >= 0f) {
                    iconPaint.color = withAlpha(Color.rgb(74, 222, 128), a)
                    canvas.drawArc(
                        RectF(cx - rr, icy - rr, cx + rr, icy + rr),
                        -90f, 360f * progress.coerceIn(0f, 1f), false, iconPaint
                    )
                }
                // huella: suela + dos dedos
                fillPaint.color = withAlpha(Color.WHITE, a)
                canvas.drawOval(
                    RectF(cx - 2.6f * u, icy - 3.2f * u, cx + 1.4f * u, icy + 4.4f * u),
                    fillPaint
                )
                canvas.drawCircle(cx - 1.4f * u, icy - 5.4f * u, 1.5f * u, fillPaint)
                canvas.drawCircle(cx + 1.8f * u, icy - 5.0f * u, 1.2f * u, fillPaint)
                iconPaint.color = withAlpha(Color.WHITE, a)
                centeredText(text, dp(11f), 10.5f, Color.WHITE)
            }
            "storage" -> {
                // F110: disco (plato + eje) en el centro…
                val u = dp(1f)
                val icy = cy - dp(6f)
                val rr = 7f * u
                iconPaint.strokeWidth = 1.7f * u
                iconPaint.color = withAlpha(Color.WHITE, a)
                canvas.drawCircle(cx, icy, rr, iconPaint)
                fillPaint.color = withAlpha(Color.WHITE, a)
                canvas.drawCircle(cx, icy, 1.7f * u, fillPaint)
                iconPaint.color = withAlpha(Color.WHITE, a)
                // …y los datos DEBAJO de la fila del % y los dots. F111:
                // los datos SALEN de esa fila (donde estén: los dots si los
                // hay, o el % mientras carga) y bajan a su sitio con rampa —
                // igual que el ETA (F101b) — así no se desbordan del ring.
                val arcRSt = ringSizePx / 2f
                val anchorSt = cy + arcRSt * 0.86f              // fila dots / %
                val finalSt = anchorSt + ringSizePx * 0.21f     // sitio final (F111: limpia el %)
                val pSt = ((SystemClock.uptimeMillis() - glanceStartAt) / 500f)
                    .coerceIn(0f, 1f)
                val txtStY = anchorSt + (finalSt - anchorSt) * pSt
                textPaint.textSize = ringSizePx * 0.105f
                textPaint.textAlign = Paint.Align.CENTER
                val offSt = (textPaint.descent() + textPaint.ascent()) / 2f
                val baseSt = min(txtStY - offSt, height.toFloat() - dp(2f))
                textPaint.color = withAlpha(Color.WHITE, a)
                canvas.drawText(text, cx, baseSt, textPaint)
                if (pSt < 1f) postInvalidateDelayed(33)   // anima la salida
            }
            "occasion" -> {
                // F103: cajita de regalo (cuerpo + cinta) sobre el nombre
                val u = dp(1f)
                val r = RectF(cx - 8f * u, cy - 9f * u, cx + 8f * u, cy - 1f * u)
                fillPaint.color = withAlpha(Color.WHITE, a)
                canvas.drawRoundRect(r, 1.5f * u, 1.5f * u, fillPaint)
                iconPaint.color = withAlpha(Color.rgb(255, 92, 122), a)
                iconPaint.strokeWidth = 1.6f * u
                canvas.drawLine(cx, cy - 9f * u, cx, cy - 1f * u, iconPaint)
                canvas.drawLine(cx - 8f * u, cy - 6f * u, cx + 8f * u, cy - 6f * u, iconPaint)
                // moño
                canvas.drawCircle(cx - 3f * u, cy - 11f * u, 2.4f * u, iconPaint)
                canvas.drawCircle(cx + 3f * u, cy - 11f * u, 2.4f * u, iconPaint)
                centeredText(text, dp(10f), 11f, Color.WHITE)
            }
            "song" -> {
                // F60: «título · artista» en dos líneas, truncado al ancho del ring
                val pieces = text.split(" · ", limit = 2)
                fun line(s: String, sp: Float, color: Int, yOff: Float) {
                    textPaint.textSize = dp(sp)
                    textPaint.textAlign = Paint.Align.CENTER
                    textPaint.color = withAlpha(color, a)
                    var t = s
                    val maxW = ringSizePx * 0.84f
                    while (t.length > 3 && textPaint.measureText("$t…") > maxW) t = t.dropLast(1)
                    if (t != s) t += "…"
                    val fm = textPaint.fontMetrics
                    canvas.drawText(t, cx, cy + yOff - (fm.ascent + fm.descent) / 2f, textPaint)
                }
                if (pieces.size == 2) {
                    line(pieces[0], 10f, Color.WHITE, -dp(5f))
                    line(pieces[1], 8f, Color.rgb(185, 195, 210), dp(7f))
                } else {
                    line(text, 10f, Color.WHITE, 0f)
                }
            }
            else -> {
                // Clima: nube (sol tras ella si despejado) + precipitación + temperatura
                val uy = dp(1f)
                val cloudY = cy - dp(5f)
                if (kind == "w_clear" || kind == "w_partly") {
                    fillPaint.color = withAlpha(Color.rgb(255, 213, 74), a)
                    canvas.drawCircle(cx + 7f * uy, cloudY - 6f * uy, 4.2f * uy, fillPaint)
                }
                fillPaint.color = withAlpha(Color.WHITE, a)
                canvas.drawCircle(cx, cloudY, 5.5f * uy, fillPaint)
                canvas.drawCircle(cx - 5.5f * uy, cloudY + 1.8f * uy, 3.8f * uy, fillPaint)
                canvas.drawCircle(cx + 5.5f * uy, cloudY + 1.8f * uy, 4.4f * uy, fillPaint)
                canvas.drawRoundRect(
                    RectF(cx - 8f * uy, cloudY, cx + 8f * uy, cloudY + 3.6f * uy),
                    2f * uy, 2f * uy, fillPaint
                )
                iconPaint.color = withAlpha(Color.WHITE, 0.8f * a)
                iconPaint.strokeWidth = dp(1.6f)
                iconPaint.strokeCap = Paint.Cap.ROUND
                when (kind) {
                    "w_rain" -> for (dx in floatArrayOf(-5f, 0f, 5f)) {
                        canvas.drawLine(cx + dx * uy, cloudY + 6f * uy, cx + (dx - 1.5f) * uy, cloudY + 10f * uy, iconPaint)
                    }
                    "w_snow" -> for (dx in floatArrayOf(-5f, 0f, 5f)) {
                        fillPaint.color = withAlpha(Color.WHITE, 0.85f * a)
                        canvas.drawCircle(cx + dx * uy, cloudY + 8f * uy, 1.3f * uy, fillPaint)
                    }
                    "w_thunder" -> drawBolt(canvas, cx, cloudY + 8f * uy, alpha)
                    "w_fog" -> {
                        canvas.drawLine(cx - 6f * uy, cloudY + 6.5f * uy, cx + 6f * uy, cloudY + 6.5f * uy, iconPaint)
                        canvas.drawLine(cx - 4f * uy, cloudY + 9.5f * uy, cx + 4f * uy, cloudY + 9.5f * uy, iconPaint)
                    }
                }
                centeredText(text, dp(13f), 12f, Color.WHITE)
            }
        }
    }


    private fun drawAppIcon(canvas: Canvas, cx: Float, cy: Float, icon: Bitmap, alpha: Int) {
        val r = dp(11.5f)
        val path = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
        fillPaint.alpha = alpha
        canvas.save()
        canvas.clipPath(path)
        canvas.drawBitmap(icon, null, RectF(cx - r, cy - r, cx + r, cy + r), fillPaint)
        canvas.restore()
    }

    /**
     * F105 — Descarga en curso: el icono de la app PULSA (escala suave
     * continua) y debajo se ve lo que falta ("Faltan 45,3 MB · ~4 min").
     * Si no hay icono (app desconocida), dibuja una flecha de descarga.
     */
    private fun drawDownload(
        canvas: Canvas, cx: Float, cy: Float, alpha: Int, content: CenterContent.Download
    ) {
        val a = alpha / 255f
        val pulse = 0.9f + 0.1f * sin(SystemClock.uptimeMillis() / 380.0).toFloat()
        val iconY = cy - dp(5f)
        val icon = content.icon
        if (icon != null) {
            canvas.save()
            canvas.translate(cx, iconY)
            canvas.scale(pulse, pulse)
            canvas.translate(-cx, -iconY)
            drawAppIcon(canvas, cx, iconY, icon, alpha)
            canvas.restore()
        } else {
            // flecha de descarga genérica (línea + punta + bandeja)
            iconPaint.color = withAlpha(Color.WHITE, a)
            iconPaint.strokeWidth = dp(2.2f) * pulse
            canvas.drawLine(cx, iconY - dp(8f), cx, iconY + dp(1f), iconPaint)
            canvas.drawLine(cx - dp(5f), iconY - dp(3f), cx, iconY + dp(2f), iconPaint)
            canvas.drawLine(cx + dp(5f), iconY - dp(3f), cx, iconY + dp(2f), iconPaint)
            canvas.drawLine(cx - dp(7f), iconY + dp(7f), cx + dp(7f), iconY + dp(7f), iconPaint)
        }
        // lo que falta, debajo (se trunca al ancho del ring)
        textPaint.textSize = dp(9.5f)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.color = withAlpha(Color.WHITE, a)
        var t = content.text
        val maxW = ringSizePx * 0.86f
        while (t.length > 6 && textPaint.measureText("$t…") > maxW) t = t.dropLast(1)
        if (t != content.text) t += "…"
        val fm = textPaint.fontMetrics
        canvas.drawText(t, cx, cy + dp(9f) - (fm.ascent + fm.descent) / 2f, textPaint)
        // mantiene el pulso mientras la descarga siga activa
        postInvalidateDelayed(50)
    }
}
