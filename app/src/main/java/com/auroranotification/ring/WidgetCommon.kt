package com.auroranotification.ring

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.BatteryManager
import kotlin.math.cos
import kotlin.math.sin

/**
 * F18 — Código común de los widgets del escritorio.
 *
 * `drawRing` pinta una miniatura FIEL del ring real: arco de batería con
 * color semántico, pista apagada, glifo Wi‑Fi central y los 4 puntos de
 * señal en el arco inferior interior (3 encendidos + 1 apagado, como el
 * ring en vivo).
 */
object WidgetCommon {

    /** Tema actual resuelto SIN mutar el global (evita recursión con applyTheme). */
    fun themeData(context: Context): RingThemeData {
        val id = RingSettings.themeId(context)
        return when (id) {
            "custom" -> RingSettings.loadCustomTheme(context) ?: RingTheme.AURORA
            // F50: Material You desde el wallpaper
            "material" -> RingTheme.materialTheme(context) ?: RingTheme.AURORA
            else -> RingTheme.ALL.firstOrNull { it.id == id } ?: RingTheme.AURORA
        }
    }

    /** Batería real del dispositivo (0–100). */
    fun batteryPct(context: Context): Int {
        val mgr = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val pct = mgr.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        if (pct in 1..100) return pct
        // F123: en MIUI getIntProperty devuelve 0 a veces → intent pegajoso
        // (mismo cálculo que el servicio del ring).
        val sticky = runCatching {
            context.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = sticky?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = sticky?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (level >= 0 && scale > 0) return (level * 100) / scale
        return pct.takeIf { it in 0..100 } ?: 100
    }

    /**
     * Miniatura del ring: pista + arco de batería (color semántico) + glifo
     * Wi‑Fi (dos arcos + punto, como el ring real) + 4 puntos de señal en el
     * arco inferior interior.
     *
     * F123 (B5): con `showPct` pinta también el porcentaje en texto dentro
     * del círculo (arriba, libre del glifo y de los puntos) — es la única
     * vía en el widget compacto de 1 fila: no cabe una línea de texto sin
     * pasar de la celda. El maestro lo lleva en la cabecera, no aquí.
     */
    fun drawRing(context: Context, showPct: Boolean = false): Bitmap {
        val size = 320
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val t = themeData(context)
        val pct = batteryPct(context)
        val cx = size / 2f
        val cy = size / 2f

        // Arco de batería + pista
        val stroke = 24f
        val pad = stroke / 2 + 12f
        val rect = RectF(pad, pad, size - pad, size - pad)
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            color = t.batteryTrack
        }
        val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            color = RingTheme.batteryColorFor(pct)
        }
        canvas.drawArc(rect, 0f, 360f, false, track)
        canvas.drawArc(rect, -90f, 360f * pct / 100f, false, arc)

        // Glifo Wi‑Fi central (2 arcos abiertos + punto), como el ring real.
        val gy = cy + 16f
        val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 17f
            color = t.glyph
        }
        canvas.drawArc(RectF(cx - 36f, gy - 36f, cx + 36f, gy + 36f), 205f, 130f, false, glyph)
        canvas.drawArc(RectF(cx - 66f, gy - 66f, cx + 66f, gy + 66f), 205f, 130f, false, glyph)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = t.glyph }
        canvas.drawCircle(cx, gy, 13f, dot)

        // 4 puntos de señal en el arco inferior interior (3 encendidos + 1 apagado).
        val innerR = (size / 2f - pad) * 0.70f
        val dots = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0..3) {
            val ang = Math.toRadians(52.0 + i * 25.3) // parte inferior del círculo
            val x = cx + innerR * cos(ang).toFloat()
            val y = cy + innerR * sin(ang).toFloat()
            dots.color = if (i < 3) t.dotOn else t.dotOff
            canvas.drawCircle(x, y, 12f, dots)
        }
        // F123 (B5): porcentaje en texto, arriba del todo dentro del círculo
        // (por encima del glifo Wi‑Fi, que termina en cy-50; el interior
        // llega a cy-124) y con el color semántico del arco.
        if (showPct) {
            val pctPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = RingTheme.batteryColorFor(pct)
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
                textSize = 46f
            }
            canvas.drawText("$pct%", cx, cy - 78f, pctPaint)
        }
        return bmp
    }

    /** Pendiente de broadcast para una acción de widget. */
    fun actionPending(
        context: Context, receiver: Class<*>, action: String, req: Int
    ): PendingIntent = PendingIntent.getBroadcast(
        context, req,
        Intent(context, receiver).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    // ---- F124: estado vivo que el servicio publica para los widgets ----
    /** true si hay media sonando (lo publica el servicio del ring). */
    @Volatile
    var mediaPlaying: Boolean = false

    /** true si la linterna está encendida (lo publica el servicio del ring). */
    @Volatile
    var torchOn: Boolean = false

    /**
     * F123 (B8): nombre localizado del color dominante de un tema, para el
     * aviso del «Tema aleatorio» — `RingThemeData.name` es siempre
     * «Personalizado», así que el toast no aportaba nada.
     */
    fun hueNameRes(color: Int): Int {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color, hsv)
        if (hsv[1] < 0.15f) return R.string.color_gray
        return when (hsv[0]) {
            in 0f..15f, in 345f..360f -> R.string.color_red
            in 15f..45f -> R.string.color_orange
            in 45f..70f -> R.string.color_amber
            in 70f..90f -> R.string.color_yellow
            in 90f..160f -> R.string.color_green
            in 160f..200f -> R.string.color_cyan
            in 200f..245f -> R.string.color_blue
            in 245f..275f -> R.string.color_indigo
            in 275f..310f -> R.string.color_violet
            else -> R.string.color_pink
        }
    }

    /** Aviso del tema aleatorio con el nombre de su color (F123/B8). */
    fun toastRandomTheme(context: Context, t: RingThemeData) {
        val name = context.getString(hueNameRes(t.accent))
        android.widget.Toast.makeText(
            context, context.getString(R.string.master_toast_theme, name),
            android.widget.Toast.LENGTH_SHORT
        ).show()
    }


    /** Redibuja todos los widgets colocados de los tres tipos. */
    fun updateAll(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        AuroraWidget.update(context, mgr)
        AuroraToggleWidget.update(context, mgr)
        AuroraActionsWidget.update(context, mgr)
    }

    fun ids(context: Context, cls: Class<*>): IntArray =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, cls))
}
