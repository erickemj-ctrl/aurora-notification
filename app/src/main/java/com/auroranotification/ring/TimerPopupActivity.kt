package com.auroranotification.ring

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.os.Bundle

/**
 * F107f/F107g — Popup para elegir el tiempo del temporizador (pedido del
 * usuario: «cuando presione el de temporizador aparezca una popup para poner
 * el tiempo» y luego «cuando ya hay contador, que se pueda AÑADIR»).
 *
 * - **Sin cuenta atrás**: chips1/5/10/15 min (los mismos que Ajustes) +
 *   «Otro tiempo…» → [RingEvents.onStartCountdown] la arranca.
 * - **Con cuenta atrás** (F107g): el título muestra lo que queda
 *   («Temporizador ·4:32»), los chips dicen **«Añadir N min»** y suman vía
 *   [RingEvents.onAddCountdown] (no reinician), «Otro tiempo…» también suma
 *   y el último item **«Empezar de nuevo (N min)»** la reinicia con la
 *   duración de Ajustes ([RingEvents.onQuickCountdown]).
 *
 * Actividad transparente: el ring sigue visible detrás.
 */
class TimerPopupActivity : Activity() {

    private val quick = intArrayOf(1, 5, 10, 15)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val running = intent.getBooleanExtra(EXTRA_RUNNING, false)
        val remaining = intent.getLongExtra(EXTRA_REMAINING, 0L)
        val configured = RingSettings.countdownMinutes(this)

        val labels = if (running) {
            Array(quick.size + 2) { i ->
                when {
                    i < quick.size -> getString(R.string.timer_add_min_fmt, quick[i])
                    i == quick.size -> getString(R.string.timer_other_time)
                    else -> getString(R.string.timer_restart_fmt, configured)
                }
            }
        } else {
            Array(quick.size + 1) { i ->
                if (i < quick.size) getString(R.string.timer_min_fmt, quick[i])
                else getString(R.string.timer_other_time)
            }
        }

        val title = if (running) getString(R.string.timer_title_running, fmt(remaining))
        else getString(R.string.timer_label)

        AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(labels) { _, which ->
                when {
                    which < quick.size -> {
                        if (running) RingEvents.onAddCountdown?.invoke(quick[which])
                        else RingEvents.onStartCountdown?.invoke(quick[which])
                        finish()
                    }
                    which == quick.size -> {
                        // "Otro tiempo…" → selector; si hay cuenta atrás SUMA
                        val picker = TimePickerDialog(
                            this,
                            { _, h, m ->
                                val mins = h * 60 + m
                                if (mins > 0) {
                                    if (running) RingEvents.onAddCountdown?.invoke(mins)
                                    else RingEvents.onStartCountdown?.invoke(mins)
                                }
                                finish()
                            },
                            configured / 60, configured % 60, true
                        )
                        picker.setOnCancelListener { finish() }
                        picker.show()
                    }
                    else -> {
                        // "Empezar de nuevo": reinicia con la duración de Ajustes
                        RingEvents.onQuickCountdown?.invoke()
                        finish()
                    }
                }
            }
            .setOnCancelListener { finish() }
            .show()
    }

    /** m:ss igual que el contador del ring (formatCountdown). */
    private fun fmt(ms: Long): String {
        val total = ((ms + 999) / 1000).toInt()
        return "%d:%02d".format(total / 60, total % 60)
    }

    companion object {
        const val EXTRA_RUNNING = "running"
        const val EXTRA_REMAINING = "remaining"
    }
}
