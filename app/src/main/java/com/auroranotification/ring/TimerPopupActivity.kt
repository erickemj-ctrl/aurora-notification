package com.auroranotification.ring

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.os.Bundle

/**
 * F107f — Popup para elegir el tiempo del temporizador (pedido del usuario:
 * «cuando presione el de temporizador aparezca una popup para poner el
 * tiempo»).
 *
 * Se abre al tocar la burbuja ⏱ de las acciones rápidas (antes arrancaba
 * directo con la duración de Ajustes): lista con los mismos chips rápidos del
 * menú (1/5/10/15 min) + «Otro tiempo…» con selector de horas/minutos.
 * Al elegir, [RingEvents.onStartCountdown] arranca la cuenta atrás en el
 * servicio. Actividad transparente: el ring sigue visible detrás.
 */
class TimerPopupActivity : Activity() {

    private val quick = intArrayOf(1, 5, 10, 15)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val labels = Array(quick.size + 1) { i ->
            if (i < quick.size) getString(R.string.timer_min_fmt, quick[i])
            else getString(R.string.timer_other_time)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.timer_label)
            .setItems(labels) { _, which ->
                if (which < quick.size) {
                    RingEvents.onStartCountdown?.invoke(quick[which])
                    finish()
                } else {
                    val def = RingSettings.countdownMinutes(this)
                    val picker = TimePickerDialog(
                        this,
                        { _, h, m ->
                            val mins = h * 60 + m
                            if (mins > 0) RingEvents.onStartCountdown?.invoke(mins)
                            finish()
                        },
                        def / 60, def % 60, true
                    )
                    picker.setOnCancelListener { finish() }
                    picker.show()
                }
            }
            .setOnCancelListener { finish() }
            .show()
    }
}
