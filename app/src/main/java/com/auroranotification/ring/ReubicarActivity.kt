package com.auroranotification.ring

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import kotlin.math.hypot

/**
 * F5 — Reubicar el ring.
 *
 * Muestra el MOCKUP del dispositivo (marco SVG del modelo, con la pantalla
 * transparente), el nombre del móvil y un punto que representa el ring dentro
 * de la pantalla del mockup. El usuario arrastra el punto; mientras lo hace el
 * ring real desaparece, y al soltar el punto el ring reaparece en esa posición.
 */
class ReubicarActivity : Activity() {

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    private lateinit var mapView: ReubicarMapView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RingSettings.applyTheme(this)   // F7/F8: tema persistido

        // Durante la reubicación, el ring real se oculta (ver onResume).
        RingEvents.onRingVisibility?.invoke(false)

        val mockup = DeviceMockup.resolve(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(RingTheme.SCREEN_BG)   // F10: negro puro
            setPadding(dp(24), dp(32), dp(24), dp(32))
        }

        // F16: cabecera Aurora
        root.addView(ImageView(this).apply {
            setImageResource(R.drawable.banner_aurora)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(130)
            )
        })

        root.addView(TextView(this).apply {
            text = getString(R.string.reubicar_title)
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(UiAccent.get(this))   // F6/F7: acento del tema
        })
        root.addView(TextView(this).apply {
            text = if (mockup != null && !mockup.exact) {
                getString(
                    R.string.reubicar_device_generic,
                    "${Build.MANUFACTURER} ${Build.MODEL}"
                )
            } else {
                getString(R.string.reubicar_device, "${Build.MANUFACTURER} ${Build.MODEL}")
            }
            textSize = 15f
            alpha = 0.8f
            setPadding(0, dp(4), 0, dp(8))
        })
        root.addView(TextView(this).apply {
            text = getString(R.string.reubicar_hint)
            textSize = 13f
            alpha = 0.7f
            setPadding(0, dp(0), 0, dp(16))
        })

        mapView = ReubicarMapView(this, mockup) { x, y ->
            // Al soltar el punto: posición guardada + ring reaparece ahí.
            RingSettings.setPosition(this, x, y)
            RingEvents.onSettingsChanged?.invoke()
            RingEvents.onRingVisibility?.invoke(true)
            Toast.makeText(this, R.string.reubicar_done_toast, Toast.LENGTH_SHORT).show()
        }
        root.addView(mapView)

        // F86: sliders X/Y — mover el ring con precisión (en vivo: el ring
        // real sigue el slider mientras lo arrastras)
        fun tintAxis(sb: SeekBar) {
            sb.splitTrack = false
            runCatching {
                sb.progressDrawable = androidx.core.content.ContextCompat
                    .getDrawable(this, R.drawable.aurora_slider_track)
                sb.thumb = AuroraThumbDrawable(resources.displayMetrics.density)
            }
            runCatching { sb.setAuroraAccent(UiAccent.get(this), Color.rgb(124, 58, 237)) }
        }
        val seekX = SeekBar(this).apply { max = 100 }
        val seekY = SeekBar(this).apply { max = 100 }
        tintAxis(seekX)
        tintAxis(seekY)
        // estado inicial ANTES de escuchar (evita guardar/mostrar al abrir)
        seekX.progress = (mapView.currentX * 100).toInt()
        seekY.progress = (mapView.currentY * 100).toInt()

        var syncingSliders = false
        mapView.onPosChanged = { x, y ->
            syncingSliders = true
            val px = (x * 100).toInt()
            val py = (y * 100).toInt()
            if (seekX.progress != px) seekX.progress = px
            if (seekY.progress != py) seekY.progress = py
            syncingSliders = false
        }

        fun axisBlock(titleRes: Int, seek: SeekBar): LinearLayout =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                addView(TextView(this@ReubicarActivity).apply {
                    text = getString(titleRes)
                    textSize = 13f
                    setTextColor(RingTheme.TEXT_SECONDARY)
                })
                addView(seek, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(4) })
            }

        val axisListener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, v: Int, fromUser: Boolean) {
                if (syncingSliders) return
                mapView.setPos(seekX.progress / 100f, seekY.progress / 100f)
                RingSettings.setPosition(this@ReubicarActivity, mapView.currentX, mapView.currentY)
                RingEvents.onSettingsChanged?.invoke()
                RingEvents.onRingVisibility?.invoke(true)   // el ring sigue al slider
            }

            override fun onStartTrackingTouch(sb: SeekBar?) {}

            override fun onStopTrackingTouch(sb: SeekBar?) {
                Toast.makeText(this@ReubicarActivity, R.string.reubicar_done_toast, Toast.LENGTH_SHORT).show()
            }
        }
        seekX.setOnSeekBarChangeListener(axisListener)
        seekY.setOnSeekBarChangeListener(axisListener)

        root.addView(axisBlock(R.string.reubicar_axis_x, seekX), LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(14) })
        root.addView(axisBlock(R.string.reubicar_axis_y, seekY), LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(10) })

        root.addView(Button(this).apply {
            text = getString(R.string.btn_reset_position)
            setOnClickListener {
                RingSettings.resetPosition(this@ReubicarActivity)
                RingEvents.onSettingsChanged?.invoke()
                RingEvents.onRingVisibility?.invoke(true)
                mapView.reset()
                Toast.makeText(
                    this@ReubicarActivity,
                    R.string.reubicar_reset_toast, Toast.LENGTH_SHORT
                ).show()
            }
        })
        root.addView(Button(this).apply {
            text = getString(R.string.btn_done)
            setOnClickListener { finish() }
        })

        setContentView(ScrollView(this).apply {
            isFillViewport = true
            addView(root)
        })
    }

    override fun onResume() {
        super.onResume()
        // Durante la reubicación, el ring real se oculta.
        RingEvents.onRingVisibility?.invoke(false)
    }

    override fun onPause() {
        // Al salir de la pantalla (Listo, Atrás u HOME), el ring vuelve a verse.
        RingEvents.onRingVisibility?.invoke(true)
        super.onPause()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    /**
     * Mockup del dispositivo con el punto arrastrable sobre su pantalla.
     * [onReleased] recibe la posición del centro como fracción (0..1) de la
     * pantalla del mockup.
     */
    class ReubicarMapView(
        context: android.content.Context,
        private val mockup: DeviceMockup.Info?,
        private val onReleased: (Float, Float) -> Unit
    ) : View(context) {

        private val density = resources.displayMetrics.density
        private fun dp(v: Float): Float = v * density

        // Geometría del mockup (viewBox 1200x2400) — respaldo T2 si no hay mockup
        private val geo = mockup ?: DeviceMockup.Info(
            drawableName = "", screenX = 86f, screenY = 86f,
            screenW = 1028f, screenH = 2228f, screenR = 90f, exact = false
        )
        private val frameDrawable = if (geo.drawableName.isNotEmpty()) {
            val id = resources.getIdentifier(geo.drawableName, "drawable", context.packageName)
            if (id != 0) androidx.core.content.ContextCompat.getDrawable(context, id) else null
        } else null

        private val viewRatio = 1200f / 2400f

        private val screenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = RingTheme.MOCKUP_SCREEN
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            // el color se fija en cada dibujo desde el tema (F7)
        }
        private val dotBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(2f)
            color = Color.WHITE
        }
        // F86: etiqueta de coordenadas junto al punto
        private val coordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.LEFT
            typeface = Typeface.DEFAULT_BOLD
        }
        private val coordBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(180, 10, 14, 20)
        }

        // Posición del punto (fracción 0..1 dentro de la PANTALLA del mockup)
        private var posX = 0.93f
        private var posY = 0.05f
        private var dragging = false

        // F86: métricas reales de la pantalla + límites (mapeo por CENTRO,
        // los mismos que applyRingPosition → lo que ves es lo que hay)
        var onPosChanged: ((Float, Float) -> Unit)? = null
        val currentX: Float get() = posX
        val currentY: Float get() = posY
        private val realW = resources.displayMetrics.widthPixels.toFloat()
        private val realH = resources.displayMetrics.heightPixels.toFloat()
        private val ringPx = RingSettings.sizeDp(context) * resources.displayMetrics.density

        // F86: sin tope superior (como applyRingPosition) — el punto puede
        // llegar al borde superior de la pantalla
        private fun clampX(x: Float): Float =
            x.coerceIn((ringPx / 2f) / realW, 1f - (ringPx / 2f) / realW)

        private fun clampY(y: Float): Float =
            y.coerceIn((ringPx / 2f) / realH, 1f - (ringPx / 2f) / realH)

        /** F86: mueve el punto (sliders) con el mismo clamp que el arrastre. */
        fun setPos(x: Float, y: Float) {
            posX = clampX(x)
            posY = clampY(y)
            invalidate()
            onPosChanged?.invoke(posX, posY)
        }

        // Rect del mockup y de su pantalla, en píxeles de vista
        private var mockRect = RectF()
        private var screenRect = RectF()

        init {
            val sx = RingSettings.posX(context)
            val sy = RingSettings.posY(context)
            if (sx != RingSettings.DEFAULT_POS && sy != RingSettings.DEFAULT_POS) {
                posX = sx
                posY = sy
            }
        }

        fun reset() {
            posX = clampX(0.93f)
            posY = clampY(0.05f)
            invalidate()
            onPosChanged?.invoke(posX, posY)
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val wMax = MeasureSpec.getSize(widthMeasureSpec)
            val hCap = (resources.displayMetrics.heightPixels * 0.52f).toInt()
            var h = (wMax / viewRatio).toInt()
            if (h > hCap) h = hCap
            var w = (h * viewRatio).toInt()
            if (w > wMax) {
                w = wMax
                h = (w / viewRatio).toInt()
            }
            setMeasuredDimension(w, h)
        }

        override fun onDraw(canvas: Canvas) {
            // Escala del viewBox (1200x2400) al tamaño de la vista
            val scale = width / 1200f
            mockRect = RectF(0f, 0f, width.toFloat(), height.toFloat())
            // F86: re-clamp del punto (lo que ves en el mockup = donde queda
            // el ring real, mismos límites que applyRingPosition)
            val nx = clampX(posX)
            val ny = clampY(posY)
            if (nx != posX || ny != posY) {
                posX = nx
                posY = ny
                onPosChanged?.invoke(posX, posY)
            }

            // 1. Pantalla del mockup (región interactiva)
            screenRect = RectF(
                geo.screenX * scale, geo.screenY * scale,
                (geo.screenX + geo.screenW) * scale,
                (geo.screenY + geo.screenH) * scale
            )
            canvas.drawRoundRect(
                screenRect, geo.screenR * scale, geo.screenR * scale, screenPaint
            )

            // 2. Marco del modelo (con hueco de pantalla transparente)
            frameDrawable?.let {
                it.setBounds(
                    mockRect.left.toInt(), mockRect.top.toInt(),
                    mockRect.right.toInt(), mockRect.bottom.toInt()
                )
                it.draw(canvas)
            }

            // 3. Punto arrastrable dentro de la pantalla del mockup
            dotPaint.color = UiAccent.get(this)
            val cx = screenRect.left + posX * screenRect.width()
            val cy = screenRect.top + posY * screenRect.height()
            canvas.drawCircle(cx, cy, dp(13f), dotPaint)
            canvas.drawCircle(cx, cy, dp(13f), dotBorderPaint)

            // F86: coordenadas X/Y junto al punto (en vivo, también al arrastrar)
            val txt = context.getString(
                R.string.reubicar_coord,
                (posX * 100).toInt(), (posY * 100).toInt()
            )
            contentDescription = txt
            coordPaint.textSize = dp(11f)
            val tw = coordPaint.measureText(txt)
            val pad = dp(6f)
            var tx = (cx - tw / 2f).coerceIn(dp(4f), width - tw - pad * 2f - dp(4f))
            var ty = cy + dp(20f)
            if (ty + dp(16f) > height) ty = cy - dp(32f)   // sin espacio abajo → arriba
            canvas.drawRoundRect(
                RectF(tx - pad, ty - dp(3f), tx + tw + pad, ty + dp(13f)),
                dp(7f), dp(7f), coordBgPaint
            )
            canvas.drawText(txt, tx, ty + dp(9f), coordPaint)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val cx = screenRect.left + posX * screenRect.width()
            val cy = screenRect.top + posY * screenRect.height()
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (hypot(event.x - cx, event.y - cy) <= dp(48f)) {
                        dragging = true
                        parent?.requestDisallowInterceptTouchEvent(true)
                        return true
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (dragging) {
                        // F86: clamp con las métricas reales (igual que el ring)
                        posX = clampX((event.x - screenRect.left) / screenRect.width())
                        posY = clampY((event.y - screenRect.top) / screenRect.height())
                        invalidate()
                        onPosChanged?.invoke(posX, posY)
                        return true
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        dragging = false
                        onReleased(posX, posY)
                        return true
                    }
                }
            }
            return super.onTouchEvent(event)
        }
    }
}
