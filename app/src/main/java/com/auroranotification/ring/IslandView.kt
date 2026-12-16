package com.auroranotification.ring

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * F22 â€” Vista "Dynamic Island" (modo alternativo al ring, seleccionable).
 *
 * PÃ­ldora superior centrada que se comporta como la isla de Apple:
 *  - Compacta: arco de baterÃ­a a la izquierda, cÃ¡mara en el centro y
 *    mÃºsica/red a la derecha de la lente.
 *  - Minimal: si hay icono de notificaciÃ³n, aparece una burbuja separada.
 *  - Expandida (mantener pulsado): tarjeta con detalle + botones
 *    (reproducir/pausar y linterna).
 *  - Alerta transitoria: al conectar el cargador la pÃ­ldora se expande
 *    brevemente con el rayo y el porcentaje, y vuelve sola.
 * Las transiciones usan muelle (Overshoot) al expandir, como en iOS.
 */
class IslandView(context: Context) : View(context) {

    var status: RingStatus = RingStatus()
        private set

    var showBatteryPct: Boolean = false
        set(value) { field = value; invalidate() }

    var onTap: (() -> Unit)? = null
    var onLongPress: (() -> Unit)? = null
    var onMediaAction: (() -> Unit)? = null
    var onTorchAction: (() -> Unit)? = null

    private var expanded = false
    private var expandFrac = 0f

    /** F26: modo gota (cÃ¡maras laterales) y ancla local del recorte (px). */
    var dropletMode: Boolean = false
        set(value) { field = value; requestLayout(); invalidate() }
    var holeLocalX: Float = Float.NaN
    private var dropletFrac = 0f
    private var dropletExtended = false
    private var alertFrac = 0f
    private var alertHideRunnable: Runnable? = null
    private var prevCharging = false
    private var eqRunning = false

    private val handler = Handler(Looper.getMainLooper())
    private val eqRunnable = object : Runnable {
        override fun run() {
            // F25: el bucle corre con mÃºsica (ecualizador) o cargando (animaciÃ³n del mini-arco)
            if (status.musicPlaying || status.charging) {
                invalidate()
                handler.postDelayed(this, 80)
            } else {
                eqRunning = false
            }
        }
    }

    private val density = resources.displayMetrics.density

    /** F23: escala de tamaÃ±o (0,85 / 1,0 / 1,18) aplicada a toda la isla. */
    var scaleFactor: Float = 1f
        set(value) {
            field = value
            requestLayout()
            invalidate()
        }

    private fun dp(v: Float): Float = v * density * scaleFactor

    // Pinceles reutilizables
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create("sans-serif-medium", Typeface.BOLD) }
    private val textPaintNormal = Paint(Paint.ANTI_ALIAS_FLAG)
    private val mediaRect = RectF()
    private val torchRect = RectF()
    // F22: zonas tocables reales (pÃ­ldora y burbuja) para dejar pasar el
    // resto de toques a la app de debajo (la ventana es mucho mayor que la pÃ­ldora)
    private val pillRect = RectF()
    private val bubbleRect = RectF()

    init {
        // La pÃ­ldora (negro) proyecta una sombra suave sobre lo que haya debajo.
        fillPaint.setShadowLayer(dp(10f), 0f, dp(4f), Color.argb(110, 0, 0, 0))
    }

    fun update(s: RingStatus) {
        val wasCharging = prevCharging
        status = s
        prevCharging = s.charging
        if (s.charging && !wasCharging) triggerChargingAlert()
        // F26: la gota se extiende solo al cargar o sonar mÃºsica
        val wantExt = s.charging || s.musicPlaying
        if (wantExt != dropletExtended) {
            dropletExtended = wantExt
            requestLayout()
            animateFrac(dropletFrac, if (wantExt) 1f else 0f, 450) { dropletFrac = it }
        }
        if ((s.musicPlaying || s.charging) && !eqRunning) {
            eqRunning = true
            handler.post(eqRunnable)
        }
        invalidate()
    }

    fun toggleExpanded() {
        expanded = !expanded
        requestLayout() // la ventana crece/encoge con el estado (ver onMeasure)
        animateFrac(expandFrac, if (expanded) 1f else 0f, 560) { expandFrac = it }
    }

    private fun triggerChargingAlert() {
        if (expanded) return
        alertHideRunnable?.let { handler.removeCallbacks(it) }
        animateFrac(alertFrac, 1f, 380) { alertFrac = it }
        val hide = Runnable { animateFrac(alertFrac, 0f, 380) { alertFrac = it } }
        alertHideRunnable = hide
        handler.postDelayed(hide, 2300)
    }

    private fun animateFrac(from: Float, to: Float, durationMs: Long, apply: (Float) -> Unit) {
        val animator = ValueAnimator.ofFloat(from, to).apply {
            duration = durationMs
            interpolator = OvershootInterpolator(0.9f)
            addUpdateListener {
                apply(it.animatedValue as Float)
                invalidate()
            }
        }
        animator.start()
    }

    /** Misma firma que RingView para reutilizar la lÃ³gica del servicio. */
    fun setRingVisible(show: Boolean, animated: Boolean, onEnd: (() -> Unit)? = null) {
        if (!animated) {
            alpha = if (show) 1f else 0f
            scaleX = 1f; scaleY = 1f
            visibility = if (show) View.VISIBLE else View.INVISIBLE
            onEnd?.invoke()
            return
        }
        val from = alpha
        val to = if (show) 1f else 0f
        visibility = View.VISIBLE
        ValueAnimator.ofFloat(from, to).apply {
            duration = 300
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                val v = it.animatedValue as Float
                alpha = v
                val s = 0.9f + 0.1f * v
                scaleX = s; scaleY = s
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    if (!show) visibility = View.INVISIBLE
                    onEnd?.invoke()
                }
            })
            start()
        }
    }

    // ---------- Medida: ventana de trabajo (la pÃ­ldora se dibuja dentro) ----------

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val desiredW = minOf(dp(400f), resources.displayMetrics.widthPixels - dp(16f)).toInt()
        // F23 fix: la ventana solo mide alto de trabajo expandida; en compacta
        // es fina (64 dp) para no bloquear toques/scroll de la app de debajo
        // en la zona transparente alrededor de la pÃ­ldora.
        val desiredH = when {
            expanded -> dp(196f).toInt()
            dropletMode && dropletFrac > 0.05f -> dp(124f).toInt()
            else -> dp(64f).toInt()
        }
        setMeasuredDimension(
            resolveSize(desiredW, widthSpec),
            resolveSize(desiredH, heightSpec)
        )
    }

    // ---------- Dibujo ----------

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val t = RingTheme.current
        val w = measuredWidth.toFloat()
        val e = expandFrac.coerceIn(0f, 1.15f)
        val a = alertFrac.coerceIn(0f, 1f)

        val compactW = dp(172f) + if (showBatteryPct) dp(36f) else 0f
        val compactH = dp(38f)
        val expandedW = w * 0.94f
        val expandedH = dp(132f)
        val alertW = dp(236f)

        var pw = compactW + (expandedW - compactW) * e
        var ph = compactH + (expandedH - compactH) * e
        if (a > 0f && e < 0.05f) {
            pw += (alertW - pw) * a
            ph += (dp(40f) - ph) * a
        }
        // F26: la pÃ­ldora/tarjeta se centra en el ancla de la cÃ¡mara
        // (holeLocalX lo fija el servicio; NaN = centro de la ventana)
        val centerX = if (holeLocalX.isNaN()) w / 2f else holeLocalX
        val left = (centerX - pw / 2f).coerceIn(0f, (w - pw).coerceAtLeast(0f))
        val top = dp(6f)
        val rect = RectF(left, top, left + pw, top + ph)
        pillRect.set(rect)
        bubbleRect.setEmpty()
        val radius = minOf(ph / 2f, dp(19f) + (dp(34f) - dp(19f)) * e)

        // PÃ­ldora negra con keyline del acento
        // En modo gota no se dibuja la píldora horizontal (la silueta es la gota)
        if (!(dropletMode && e < 0.6f)) {
            fillPaint.color = Color.BLACK
            fillPaint.alpha = 255
            canvas.drawRoundRect(rect, radius, radius, fillPaint)
            strokePaint.color = t.accent
            strokePaint.alpha = (0.35f * 255).toInt()
            strokePaint.strokeWidth = dp(1f)
            canvas.drawRoundRect(rect, radius, radius, strokePaint)
        }

        val cy = rect.centerY()
        if (e < 0.6f) {
            if (dropletMode) {
                drawDroplet(canvas, (1f - e).coerceIn(0f, 1f))
            } else {
                drawCamera(canvas, rect.centerX(), cy, (1f - e).coerceIn(0f, 1f))
                drawCompact(canvas, rect, (1f - e).coerceIn(0f, 1f))
            }
        }
        if (a > 0.02f && e < 0.05f) drawAlert(canvas, rect, a)
        if (e > 0.02f) drawExpanded(canvas, rect, e.coerceIn(0f, 1f), t)

        // Minimal: burbuja separada con el icono de la app que notificÃ³
        val icon = status.notificationIcon
        if (icon != null && e < 0.5f) {
            val br = dp(19f)
            val bcx = rect.right + br + dp(8f)
            if (bcx + br <= w) {
                val brect = RectF(bcx - br, cy - br, bcx + br, cy + br)
            bubbleRect.set(brect)
                fillPaint.color = Color.BLACK
                fillPaint.alpha = ((1f - e) * 255).toInt()
                canvas.drawOval(brect, fillPaint)
                strokePaint.alpha = (0.35f * (1f - e) * 255).toInt()
                canvas.drawOval(brect, strokePaint)
                canvas.save()
                val clip = android.graphics.Path().apply { addCircle(bcx, cy, br - dp(2f), Path.Direction.CW) }
                canvas.clipPath(clip)
                val src = android.graphics.Rect(0, 0, icon.width, icon.height)
                canvas.drawBitmap(icon, src, RectF(bcx - br, cy - br, bcx + br, cy + br), fillPaint.apply { alpha = ((1f - e) * 255).toInt() })
                canvas.restore()
            }
        }
    }

    private fun withAlpha(color: Int, frac: Float): Int =
        Color.argb((Color.alpha(color) * frac).toInt(), Color.red(color), Color.green(color), Color.blue(color))

    private val chargeBlue = Color.rgb(56, 189, 248)
    private val chargeDotColors = intArrayOf(
        Color.rgb(56, 189, 248), Color.rgb(45, 212, 191),
        Color.rgb(74, 222, 128), Color.rgb(250, 204, 21)
    )

    /**
     * F26: modo gota para cÃ¡maras laterales â€” una lÃ¡grima vertical que cuelga
     * del mÃ³dulo de cÃ¡mara. En reposo es solo el anillo alrededor de la lente;
     * al cargar o sonar mÃºsica se extiende lo justo para mostrar la animaciÃ³n:
     * mini-arco con rayo dentro del cÃ­rculo superior y puntos/nota debajo.
     */
    private fun drawDroplet(canvas: Canvas, alphaF: Float) {
        val t = RingTheme.current
        val cx = if (holeLocalX.isNaN()) measuredWidth / 2f else holeLocalX
        val cyC = dp(25f)
        val r = dp(21f)
        val ext = dp(20f) + (dp(72f) - dp(20f)) * dropletFrac
        val bottom = cyC + ext
        pillRect.set(cx - r, cyC - r, cx + r, bottom)

        val drop = Path().apply {
            moveTo(cx - r, cyC)
            arcTo(RectF(cx - r, cyC - r, cx + r, cyC + r), 180f, 180f, false)
            lineTo(cx + r, bottom - dp(17f))
            quadTo(cx + r, bottom, cx + r - dp(17f), bottom)
            lineTo(cx - r + dp(17f), bottom)
            quadTo(cx - r, bottom, cx - r, bottom - dp(17f))
            lineTo(cx - r, cyC)
            close()
        }
        fillPaint.color = withAlpha(Color.BLACK, alphaF)
        canvas.drawPath(drop, fillPaint)
        strokePaint.color = withAlpha(t.accent, 0.35f * alphaF)
        strokePaint.strokeWidth = dp(1f)
        canvas.drawPath(drop, strokePaint)

        // Mini-arco alrededor de la lente (con rayo dentro si carga)
        val arcR = dp(15f)
        val arcRectD = RectF(cx - arcR, cyC - arcR, cx + arcR, cyC + arcR)
        strokePaint.color = withAlpha(t.batteryTrack, alphaF)
        strokePaint.strokeWidth = dp(3.4f)
        strokePaint.strokeCap = Paint.Cap.ROUND
        canvas.drawArc(arcRectD, -90f, 360f, false, strokePaint)
        val arcCol = if (status.charging) chargeBlue else RingTheme.batteryColorFor(status.batteryPct)
        if (status.charging) {
            val now = SystemClock.uptimeMillis()
            val pulse = 0.45f + 0.4f * sin(now / 420.0).toFloat()
            strokePaint.color = withAlpha(arcCol, pulse * alphaF)
            strokePaint.strokeWidth = dp(5.2f)
            canvas.drawArc(arcRectD, -90f, 360f * status.batteryPct / 100f, false, strokePaint)
            strokePaint.strokeWidth = dp(1.8f)
            strokePaint.color = withAlpha(Color.WHITE, 0.9f * alphaF)
            canvas.drawArc(arcRectD, -90f + (now / 9f) % 360f, 50f, false, strokePaint)
            strokePaint.strokeWidth = dp(3.4f)
        }
        if (status.batteryPct > 0) {
            strokePaint.color = withAlpha(arcCol, alphaF)
            strokePaint.strokeWidth = dp(3.4f)
            canvas.drawArc(arcRectD, -90f, 360f * status.batteryPct / 100f, false, strokePaint)
        }
        if (status.charging) {
            drawBoltPath(canvas, cx, cyC, arcR * 0.62f, withAlpha(arcCol, alphaF))
        } else {
            drawCamera(canvas, cx, cyC, alphaF)
        }

        // Cuerpo: puntos de colores (cargando) o nota (mÃºsica)
        if (dropletFrac > 0.05f) {
            if (status.musicPlaying) {
                drawNoteGlyph(canvas, cx, cyC + dp(38f), dp(0.95f), withAlpha(Color.WHITE, alphaF))
            } else if (status.charging) {
                val now = SystemClock.uptimeMillis()
                val active = ((now / 450) % 4).toInt()
                val dy = cyC + dp(34f)
                for (i in 0..3) {
                    val dotCx = cx + (i - 1.5f) * dp(11f)
                    val on = i == active
                    fillPaint.color = if (on) withAlpha(chargeDotColors[i], alphaF)
                        else withAlpha(Color.WHITE, 0.25f * alphaF)
                    val rr = dp(3.2f) * if (on) 1.3f else 1f
                    canvas.drawCircle(dotCx, dy, rr, fillPaint)
                }
                if (showBatteryPct) {
                    textPaint.textSize = dp(11f)
                    textPaint.color = withAlpha(Color.WHITE, alphaF)
                    textPaint.textAlign = Paint.Align.CENTER
                    canvas.drawText("${status.batteryPct}%", cx, cyC + dp(52f), textPaint)
                    textPaint.textAlign = Paint.Align.LEFT
                }
            }
        }
    }

    /** Lente de cÃ¡mara central (el hardware que la isla abraza). */
    private fun drawCamera(canvas: Canvas, cx: Float, cy: Float, alphaF: Float) {
        fillPaint.color = withAlpha(Color.rgb(13, 18, 24), alphaF)
        canvas.drawCircle(cx, cy, dp(6f), fillPaint)
        strokePaint.color = withAlpha(Color.rgb(38, 49, 61), alphaF)
        strokePaint.strokeWidth = dp(1f)
        strokePaint.alpha = (255 * alphaF).toInt()
        canvas.drawCircle(cx, cy, dp(6f), strokePaint)
        fillPaint.color = withAlpha(Color.WHITE, 0.55f * alphaF)
        canvas.drawCircle(cx - dp(1.8f), cy - dp(1.8f), dp(1.4f), fillPaint)
    }

    /** Leading: mini arco de baterÃ­a (Â± %); Trailing: mÃºsica / Wiâ€‘Fi / red. */
    private fun drawCompact(canvas: Canvas, rect: RectF, alphaF: Float) {
        val t = RingTheme.current
        val cy = rect.centerY()
        val centerX = rect.centerX()

        // Leading: mini arco de baterÃ­a (+ glow/segmento viajero/rayo mientras carga)
        val arcCx = rect.left + dp(21f)
        val arcR = dp(9.5f)
        val arcRectL = RectF(arcCx - arcR, cy - arcR, arcCx + arcR, cy + arcR)
        val arcCol = if (status.charging) Color.rgb(56, 189, 248)
            else RingTheme.batteryColorFor(status.batteryPct)
        strokePaint.color = withAlpha(t.batteryTrack, alphaF)
        strokePaint.strokeWidth = dp(3.2f)
        strokePaint.strokeCap = Paint.Cap.ROUND
        canvas.drawArc(arcRectL, -90f, 360f, false, strokePaint)
        if (status.charging) {
            // Glow azul pulsante bajo el arco (como en el ring)
            val now = SystemClock.uptimeMillis()
            val pulse = 0.45f + 0.4f * sin(now / 420.0).toFloat()
            strokePaint.color = withAlpha(arcCol, pulse * alphaF)
            strokePaint.strokeWidth = dp(5.4f)
            canvas.drawArc(arcRectL, -90f, 360f * status.batteryPct / 100f, false, strokePaint)
            strokePaint.strokeWidth = dp(3.2f)
        }
        if (status.batteryPct > 0) {
            strokePaint.color = withAlpha(arcCol, alphaF)
            strokePaint.strokeWidth = dp(3.2f)
            canvas.drawArc(arcRectL, -90f, 360f * status.batteryPct / 100f, false, strokePaint)
        }
        if (status.charging) {
            // Segmento viajero sobre el mini arco + rayo dentro del cÃ­rculo
            val now = SystemClock.uptimeMillis()
            val travel = (now / 9f) % 360f
            strokePaint.color = withAlpha(Color.WHITE, 0.9f * alphaF)
            strokePaint.strokeWidth = dp(1.8f)
            canvas.drawArc(arcRectL, -90f + travel, 50f, false, strokePaint)
            strokePaint.strokeWidth = dp(3.2f)
            drawBoltPath(canvas, arcCx, cy, arcR * 0.62f, withAlpha(arcCol, alphaF))
        }
        var leadEnd = arcCx + arcR
        if (showBatteryPct) {
            textPaint.textSize = dp(11f)
            textPaint.color = withAlpha(Color.WHITE, alphaF)
            val label = "${status.batteryPct}%"
            canvas.drawText(label, arcCx + arcR + dp(5f), cy - (textPaint.fontMetrics.ascent + textPaint.fontMetrics.descent) / 2, textPaint)
            leadEnd += dp(34f)
        }
        // (leadEnd solo informativo; el trailing se ancla a la derecha)

        // Trailing: mÃºsica (nota) o Wiâ€‘Fi o etiqueta de red
        val trailCx = (centerX + dp(16f) + rect.right - dp(14f)) / 2f
        // F25: sin icono Wi-Fi (la barra del sistema ya lo muestra)
        if (status.musicPlaying) {
            drawNoteGlyph(canvas, trailCx, cy, dp(0.95f), withAlpha(Color.WHITE, alphaF))
        } else if (!status.onWifi) {
            textPaint.textSize = dp(12f)
            textPaint.color = withAlpha(Color.WHITE, alphaF)
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(status.networkLabel, trailCx, cy - (textPaint.fontMetrics.ascent + textPaint.fontMetrics.descent) / 2, textPaint)
            textPaint.textAlign = Paint.Align.LEFT
        }
    }

    private fun drawAlert(canvas: Canvas, rect: RectF, a: Float) {
        val cy = rect.centerY()
        // Rayo de carga
        val bolt = Path().apply {
            moveTo(rect.left + dp(20f), cy - dp(10f))
            lineTo(rect.left + dp(11f), cy + dp(1f))
            lineTo(rect.left + dp(16.5f), cy + dp(1f))
            lineTo(rect.left + dp(13f), cy + dp(11f))
            lineTo(rect.left + dp(23f), cy - dp(2f))
            lineTo(rect.left + dp(17.5f), cy - dp(2f))
            close()
        }
        fillPaint.color = withAlpha(Color.rgb(56, 189, 248), a)
        canvas.drawPath(bolt, fillPaint)
        textPaint.textSize = dp(13f)
        textPaint.color = withAlpha(Color.WHITE, a)
        val txt = "Cargando Â· ${status.batteryPct}%"
        canvas.drawText(txt, rect.left + dp(34f), cy - (textPaint.fontMetrics.ascent + textPaint.fontMetrics.descent) / 2, textPaint)
    }

    private fun drawExpanded(canvas: Canvas, rect: RectF, e: Float, theme: RingThemeData) {
        val t = theme
        val cy = rect.top + dp(46f)

        // Mini aro grande a la izquierda
        val ringCx = rect.left + dp(48f)
        val ringR = dp(25f)
        strokePaint.color = withAlpha(t.batteryTrack, e)
        strokePaint.strokeWidth = dp(6.5f)
        strokePaint.strokeCap = Paint.Cap.ROUND
        canvas.drawArc(RectF(ringCx - ringR, cy - ringR, ringCx + ringR, cy + ringR), -90f, 360f, false, strokePaint)
        val expCol = if (status.charging) Color.rgb(56, 189, 248)
            else RingTheme.batteryColorFor(status.batteryPct)
        strokePaint.color = withAlpha(expCol, e)
        canvas.drawArc(RectF(ringCx - ringR, cy - ringR, ringCx + ringR, cy + ringR), -90f, 360f * status.batteryPct / 100f, false, strokePaint)
        // F25: rayo dentro del cÃ­rculo grande mientras carga
        if (status.charging) {
            drawBoltPath(canvas, ringCx, cy, ringR * 0.55f, withAlpha(expCol, e))
        }

        // Textos centrales
        val tx = ringCx + ringR + dp(16f)
        textPaint.textSize = dp(15f)
        textPaint.color = withAlpha(Color.WHITE, e)
        canvas.drawText("BaterÃ­a Â· ${status.batteryPct}%", tx, cy - dp(4f), textPaint)
        textPaintNormal.textSize = dp(12f)
        textPaintNormal.color = withAlpha(Color.rgb(159, 176, 196), e)
        val net = if (status.onWifi) "Conectado" else "Red ${status.networkLabel}"
        canvas.drawText(net, tx, cy + dp(16f), textPaintNormal)

        // MÃºsica arriba a la derecha
        if (status.musicPlaying) {
            drawNoteGlyph(canvas, rect.right - dp(34f), cy - dp(6f), dp(1.15f), withAlpha(Color.WHITE, e))
        }

        // Botones inferiores
        val btnTop = rect.bottom - dp(44f)
        val btnBottom = rect.bottom - dp(10f)
        mediaRect.set(rect.left + dp(16f), btnTop, rect.centerX() - dp(6f), btnBottom)
        torchRect.set(rect.centerX() + dp(6f), btnTop, rect.right - dp(16f), btnBottom)
        drawButton(canvas, mediaRect, if (status.musicPlaying) "â¸ Pausar" else "â–¶ Reproducir", e, t)
        drawButton(canvas, torchRect, "Linterna", e, t)
    }

    private fun drawButton(canvas: Canvas, r: RectF, label: String, alphaF: Float, theme: RingThemeData) {
        val radius = (r.height() / 2f)
        fillPaint.color = withAlpha(theme.accent, 0.18f * alphaF)
        canvas.drawRoundRect(r, radius, radius, fillPaint)
        strokePaint.color = withAlpha(theme.accent, 0.85f * alphaF)
        strokePaint.strokeWidth = dp(1f)
        canvas.drawRoundRect(r, radius, radius, strokePaint)
        textPaint.textSize = dp(13f)
        textPaint.color = withAlpha(Color.WHITE, alphaF)
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(label, r.centerX(), r.centerY() - (textPaint.fontMetrics.ascent + textPaint.fontMetrics.descent) / 2, textPaint)
        textPaint.textAlign = Paint.Align.LEFT
    }

    /** F25: rayo de carga centrado en (cx,cy) con semialtura halfH. */
    private fun drawBoltPath(canvas: Canvas, cx: Float, cy: Float, halfH: Float, color: Int) {
        val u = halfH / 11f
        val path = Path().apply {
            moveTo(cx + 2.2f * u, cy - 11f * u)
            lineTo(cx - 4.2f * u, cy + 1.5f * u)
            lineTo(cx - 0.6f * u, cy + 1.5f * u)
            lineTo(cx - 2.2f * u, cy + 11f * u)
            lineTo(cx + 5.2f * u, cy - 2f * u)
            lineTo(cx + 1.4f * u, cy - 2f * u)
            close()
        }
        fillPaint.color = color
        canvas.drawPath(path, fillPaint)
    }

    private fun drawWifiGlyph(canvas: Canvas, cx: Float, cy: Float, u: Float, color: Int) {
        val baseY = cy + 5f * u
        strokePaint.color = color
        strokePaint.strokeWidth = 2.2f * u
        strokePaint.strokeCap = Paint.Cap.ROUND
        for (r in floatArrayOf(4.2f, 7.8f, 11.4f)) {
            val rr = r * u
            canvas.drawArc(RectF(cx - rr, baseY - rr, cx + rr, baseY + rr), -135f, 90f, false, strokePaint)
        }
        fillPaint.color = color
        canvas.drawCircle(cx, baseY, 1.7f * u, fillPaint)
    }

    private fun drawNoteGlyph(canvas: Canvas, cx: Float, cy: Float, u: Float, color: Int) {
        val headR = 3.6f * u
        val headCx = cx - 3.2f * u
        val headCy = cy + 6f * u
        canvas.save()
        canvas.translate(headCx, headCy)
        canvas.rotate(-20f)
        canvas.scale(1f, 0.72f)
        fillPaint.color = color
        canvas.drawCircle(0f, 0f, headR, fillPaint)
        canvas.restore()
        val stemX = headCx + headR * 0.92f
        strokePaint.color = color
        strokePaint.strokeWidth = 2f * u
        strokePaint.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(stemX, headCy - 1f * u, stemX, cy - 9f * u, strokePaint)
        val flag = Path().apply {
            moveTo(stemX, cy - 9f * u)
            cubicTo(stemX + 5.5f * u, cy - 7f * u, stemX + 5.5f * u, cy - 3.5f * u, stemX + 2f * u, cy - 1.5f * u)
        }
        canvas.drawPath(flag, strokePaint)
    }

    // ---------- Toque (misma pauta que RingView) ----------

    private var longPressFired = false
    private val longPressRunnable = Runnable {
        longPressFired = true
        performHaptic()
        // La isla se expande/colapsa a sÃ­ misma (el callback queda para usos futuros)
        toggleExpanded()
        onLongPress?.invoke()
    }

    private fun performHaptic() {
        if (!RingSettings.hapticsEnabled(context)) return
        runCatching {
            val vm = context.getSystemService(android.os.VibratorManager::class.java)
            vm.defaultVibrator.vibrate(android.os.VibrationEffect.createOneShot(18, 90))
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // Fuera de la pÃ­ldora/burbuja: no consumir (pasa a la app de debajo)
                if (!pillRect.contains(event.x, event.y) && !bubbleRect.contains(event.x, event.y)) {
                    return false
                }
                longPressFired = false
                postDelayed(longPressRunnable, 480)
                return true
            }
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longPressRunnable)
                val x = event.x; val y = event.y
                if (expanded && expandFrac > 0.6f && (mediaRect.contains(x, y) || torchRect.contains(x, y))) {
                    performHaptic()
                    if (mediaRect.contains(x, y)) onMediaAction?.invoke() else onTorchAction?.invoke()
                    return true
                }
                if (!longPressFired) onTap?.invoke()
                return true
            }
            MotionEvent.ACTION_CANCEL -> removeCallbacks(longPressRunnable)
        }
        return super.onTouchEvent(event)
    }
}

