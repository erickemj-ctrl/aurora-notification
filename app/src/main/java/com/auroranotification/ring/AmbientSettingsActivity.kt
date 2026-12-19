package com.auroranotification.ring

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

/**
 * F79 — Menú de Aurora Ambient: el usuario elige qué usa y qué no.
 *
 * Cinco opciones con interruptor AuroraSwitch:
 *  - Activar Aurora Ambient (maestro)
 *  - Adaptar colores al fondo (algoritmo de contraste F78)
 *  - Encoger en horizontal (los puntos se recogen, F78)
 *  - Ocultar en horizontal (F23; movido aquí en F83 — similar al encogido)
 *  - Ocultado estricto de apps (las apps elegidas se ocultan siempre)
 *
 * Cada cambio dispara [RingEvents.onSettingsChanged] para que el servicio
 * re-aplique en vivo (color del anillo, encogido y ocultado).
 */
class AmbientSettingsActivity : Activity() {

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RingSettings.applyTheme(this)
        val accent = RingTheme.current.accent

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(RingTheme.SCREEN_BG)
            setPadding(dp(20), dp(28), dp(20), dp(16))
        }

        // Barra: volver + título
        root.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(this@AmbientSettingsActivity).apply {
                text = "‹"
                textSize = 26f
                setTextColor(accent)
                setPadding(0, 0, dp(14), 0)
                setOnClickListener { finish() }
            })
            addView(TextView(this@AmbientSettingsActivity).apply {
                text = getString(R.string.ambient_name)
                textSize = 20f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(accent)
            })
        })
        root.addView(TextView(this).apply {
            text = getString(R.string.ambient_desc)
            textSize = 12.5f
            setTextColor(RingTheme.TEXT_SECONDARY)
            setPadding(0, dp(6), 0, dp(14))
        })

        fun addOption(
            nameRes: Int,
            descRes: Int,
            get: () -> Boolean,
            set: (Boolean) -> Unit,
        ) {
            root.addView(
                optionCard(getString(nameRes), getString(descRes), get, set),
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
            )
        }

        // Maestro
        addOption(
            R.string.ambient_master_name, R.string.ambient_master_desc,
            { RingSettings.ambientEnabled(this) },
        ) { on ->
            RingSettings.setAmbientEnabled(this, on)
            RingEvents.onSettingsChanged?.invoke()
        }
        // Opciones (solo aplican con el maestro activo)
        addOption(
            R.string.ambient_color_name, R.string.ambient_color_desc,
            { RingSettings.ambientColor(this) },
        ) { on ->
            RingSettings.setAmbientColor(this, on)
            RingEvents.onSettingsChanged?.invoke()
        }
        addOption(
            R.string.ambient_shrink_name, R.string.ambient_shrink_desc,
            { RingSettings.ambientShrink(this) },
        ) { on ->
            RingSettings.setAmbientShrink(this, on)
            RingEvents.onSettingsChanged?.invoke()
        }
        // F83: movido desde Posición y control — aplica con el maestro (como
        // el encogido); se conserva como opción independiente
        addOption(
            R.string.hide_land_name, R.string.hide_land_desc,
            { RingSettings.hideInLandscape(this) },
        ) { on ->
            RingSettings.setHideInLandscape(this, on)
            RingEvents.onSettingsChanged?.invoke()
        }
        addOption(
            R.string.ambient_strict_name, R.string.ambient_strict_desc,
            { RingSettings.ambientStrict(this) },
        ) { on ->
            RingSettings.setAmbientStrict(this, on)
            RingEvents.onSettingsChanged?.invoke()
        }

        setContentView(root)
    }

    /** Fila de opción con nombre, descripción y switch Aurora. */
    private fun optionCard(
        name: String,
        desc: String,
        isOn: () -> Boolean,
        onChange: (Boolean) -> Unit,
    ): View {
        val accent = RingTheme.current.accent
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.rgb(21, 27, 37), Color.rgb(13, 17, 23))
            ).apply {
                cornerRadius = dp(16).toFloat()
                setStroke(
                    dp(1),
                    Color.argb(70, Color.red(accent), Color.green(accent), Color.blue(accent))
                )
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            )
        }
        texts.addView(TextView(this).apply {
            text = name
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(RingTheme.TEXT_PRIMARY)
        })
        texts.addView(TextView(this).apply {
            text = desc
            textSize = 11f
            setTextColor(RingTheme.TEXT_SECONDARY)
            setPadding(0, dp(2), 0, 0)
        })
        card.addView(texts)
        val sw = AuroraSwitch(this)
        sw.check(isOn())                       // antes de escuchar: sin rebote
        sw.onCheckedChange = { v -> onChange(v) }
        card.addView(sw, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(12) })
        return card
    }

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density + 0.5f).toInt()
}
