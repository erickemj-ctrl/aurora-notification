package com.auroranotification.ring

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.hypot

/**
 * F4 — Reubicar el ring.
 *
 * Muestra un cuadro con la proporción real de la pantalla del móvil, el nombre
 * del dispositivo y un punto que representa el ring. El usuario arrastra el
 * punto; mientras lo hace, el ring real desaparece, y al soltar el punto el
 * ring reaparece en esa posición.
 */
class ReubicarActivity : Activity() {

    private lateinit var mapView: ReubicarMapView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Durante la reubicación, el ring real se oculta.
        RingEvents.onRingVisibility?.invoke(false)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(32), dp(24), dp(24))
        }

        root.addView(TextView(this).apply {
            text = getString(R.string.reubicar_title)
            textSize = 20f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        root.addView(TextView(this).apply {
            text = getString(
                R.string.reubicar_device,
                "${Build.MANUFACTURER} ${Build.MODEL}"
            )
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

        mapView = ReubicarMapView(this) { x, y ->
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

    override fun onDestroy() {
        // Si se sale sin soltar el punto, el ring vuelve a mostrarse.
        RingEvents.onRingVisibility?.invoke(true)
        super.onDestroy()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    /**
     * Miniatura de la pantalla con el punto arrastrable.
     * [onReleased] recibe la posición del centro como fracción (0..1).
     */
    class ReubicarMapView(
        context: android.content.Context,
        private val onReleased: (Float, Float) -> Unit
    ) : View(context) {

        private val density = resources.displayMetrics.density
        private fun dp(v: Float): Float = v * density

        // Proporción real de la pantalla del dispositivo
        private val dm = resources.displayMetrics
        private val screenRatio = dm.heightPixels.toFloat() / dm.widthPixels.toFloat()

        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(2f)
            color = Color.rgb(90, 130, 160)
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.rgb(18, 26, 34)
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.rgb(87, 230, 166)   // verde Aurora
        }
        private val dotBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(2f)
            color = Color.WHITE
        }

        // Posición del punto (fracción 0..1 dentro del cuadro)
        private var posX = 0.93f
        private var posY = 0.05f
        private var dragging = false

        private var box = RectF()

        init {
            // Posición inicial según el ajuste actual (esquina por defecto).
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
            // Altura limitada al 58% de la pantalla para que quepan los botones.
            val hCap = (dm.heightPixels * 0.58f).toInt()
            var h = (wMax * screenRatio).toInt()
            if (h > hCap) h = hCap
            var w = (h / screenRatio).toInt()
            if (w > wMax) {
                w = wMax
                h = (w * screenRatio).toInt()
            }
            setMeasuredDimension(w, h)
        }

        override fun onDraw(canvas: Canvas) {
            val pad = dp(4f)
            box = RectF(pad, pad, width - pad, height - pad)
            canvas.drawRoundRect(box, dp(12f), dp(12f), fillPaint)
            canvas.drawRoundRect(box, dp(12f), dp(12f), borderPaint)

            val cx = box.left + posX * box.width()
            val cy = box.top + posY * box.height()
            canvas.drawCircle(cx, cy, dp(13f), dotPaint)
            canvas.drawCircle(cx, cy, dp(13f), dotBorderPaint)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val cx = box.left + posX * box.width()
            val cy = box.top + posY * box.height()
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    // Se toma el punto (radio generoso para arrastrar cómodo).
                    if (hypot(event.x - cx, event.y - cy) <= dp(48f)) {
                        dragging = true
                        // El gesto es de arrastre: no lo intercepte ningún padre.
                        parent?.requestDisallowInterceptTouchEvent(true)
                        return true
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (dragging) {
                        posX = ((event.x - box.left) / box.width()).coerceIn(0f, 1f)
                        posY = ((event.y - box.top) / box.height()).coerceIn(0f, 1f)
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
