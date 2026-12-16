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
            setTextColor(RingTheme.current.accent)   // F6/F7: acento del tema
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

        setContentView(root)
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

        // Posición del punto (fracción 0..1 dentro de la PANTALLA del mockup)
        private var posX = 0.93f
        private var posY = 0.05f
        private var dragging = false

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
            posX = 0.93f
            posY = 0.05f
            invalidate()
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
            dotPaint.color = RingTheme.current.accent
            val cx = screenRect.left + posX * screenRect.width()
            val cy = screenRect.top + posY * screenRect.height()
            canvas.drawCircle(cx, cy, dp(13f), dotPaint)
            canvas.drawCircle(cx, cy, dp(13f), dotBorderPaint)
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
                        posX = ((event.x - screenRect.left) / screenRect.width()).coerceIn(0f, 1f)
                        posY = ((event.y - screenRect.top) / screenRect.height()).coerceIn(0f, 1f)
                        invalidate()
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
