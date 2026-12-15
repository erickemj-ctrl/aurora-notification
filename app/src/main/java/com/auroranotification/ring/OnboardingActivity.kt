package com.auroranotification.ring

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * F20 — Guía de inicio (onboarding, solo la primera vez).
 *
 * 3 pantallas: qué es Aurora → permisos uno a uno (con acceso real a cada
 * ajuste) → el ring está listo. Se puede saltar en cualquier momento y se
 * relanza desde Información → "Ver guía inicial".
 */
class OnboardingActivity : Activity() {

    private val stateProviders = mutableMapOf<TextView, () -> String>()
    private var pages = listOf<View>()
    private var dots = listOf<TextView>()
    private var btnBack: Button? = null
    private var btnNext: Button? = null
    private var btnSkip: Button? = null
    private var page = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RingSettings.applyTheme(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(dp(24), dp(28), dp(24), dp(20))
        }

        val container = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(container, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        pages = listOf(
            buildWelcomePage(),
            buildPermissionsPage(),
            buildReadyPage()
        )
        pages.forEachIndexed { i, v ->
            container.addView(v, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            ))
            v.visibility = if (i == 0) View.VISIBLE else View.GONE
        }

        // Indicador de progreso
        val dotsRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(4))
        }
        dots = (0..2).map {
            TextView(this).apply {
                text = "●"
                textSize = 13f
                setPadding(dp(4), 0, dp(4), 0)
            }
        }
        dots.forEach { dotsRow.addView(it) }
        root.addView(dotsRow)

        // Botones de navegación
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        btnSkip = Button(this).apply {
            text = "Saltar"
            setOnClickListener { finishOnboarding() }
        }
        btnBack = Button(this).apply {
            text = "Atrás"
            setOnClickListener { showPage(page - 1) }
        }
        btnNext = Button(this).apply {
            setOnClickListener {
                if (page < pages.lastIndex) showPage(page + 1) else finishOnboarding()
            }
        }
        nav.addView(btnSkip)
        nav.addView(btnBack, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(12) })
        nav.addView(btnNext, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(12) })
        root.addView(nav)

        showPage(0)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        refreshStates()
    }

    private fun showPage(i: Int) {
        page = i.coerceIn(0, pages.lastIndex)
        pages.forEachIndexed { j, v -> v.visibility = if (j == page) View.VISIBLE else View.GONE }
        dots.forEachIndexed { j, d ->
            d.setTextColor(if (j == page) Color.WHITE else Color.rgb(90, 100, 115))
        }
        btnBack?.visibility = if (page > 0) View.VISIBLE else View.GONE
        btnSkip?.visibility = if (page < pages.lastIndex) View.VISIBLE else View.GONE
        btnNext?.text = if (page < pages.lastIndex) "Siguiente" else "¡Empezar!"
    }

    private fun finishOnboarding() {
        RingSettings.setOnboardingDone(this, true)
        if (Settings.canDrawOverlays(this) && RingSettings.autoStartEnabled(this)) {
            runCatching { RingOverlayService.start(this) }
        }
        startActivity(Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        })
        finish()
    }

    // ---------- Página 1: qué es ----------

    private fun buildWelcomePage(): View {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(ImageView(this).apply {
            setImageResource(R.drawable.banner_aurora)
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(150)
            )
        })
        col.addView(titleText(getString(R.string.app_name)))
        col.addView(bodyText(
            "Un anillo en la esquina de tu pantalla que muestra tu estado de un vistazo: " +
                "batería, señal, red (Wi‑Fi / 4G / 5G), música sonando y el ícono de la app que notifica."
        ))
        col.addView(headingText("Privacidad de verdad"))
        col.addView(bodyText(
            "Aurora no tiene permiso de Internet, no recoge datos y no lee el contenido " +
                "de tus notificaciones — solo el nombre de la app que notifica para mostrar su ícono. " +
                "Tus ajustes se quedan en tu teléfono."
        ))
        col.addView(headingText("A tu medida"))
        col.addView(bodyText(
            "10 temas, tamaños, animaciones, gestos opcionales, horario «No molestar» y escenas con nombre. " +
                "Todo se cambia desde la configuración cuando quieras."
        ))
        return scrollOf(col)
    }

    // ---------- Página 2: permisos uno a uno ----------

    private fun buildPermissionsPage(): View {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(titleText("Permisos, uno a uno"))
        col.addView(bodyText(
            "Aurora los necesita para funcionar. Cada uno se explica abajo; " +
                "los marcados como opcionales puedes activarlos cuando quieras desde la configuración."
        ))
        col.addView(permRow(
            getString(R.string.perm_overlay),
            getString(R.string.perm_overlay_desc),
            { Settings.canDrawOverlays(this) },
            {
                startActivity(Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                ))
            },
            actionLabel = getString(R.string.btn_open_settings)
        ))
        col.addView(permRow(
            getString(R.string.accessibility_label),
            getString(R.string.accessibility_desc),
            { accessibilityEnabled() },
            { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
            actionLabel = getString(R.string.btn_open_settings),
            grantedText = "Activado",
            missingText = "⚠ Desactivado — el ocultado automático NO funcionará"
        ))
        col.addView(permRow(
            getString(R.string.perm_listener) + " (opcional)",
            getString(R.string.perm_listener_desc),
            { listenerEnabled() },
            { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
            actionLabel = getString(R.string.btn_open_settings)
        ))
        col.addView(permRow(
            "Cámara (opcional)",
            "Solo para la linterna del panel de acciones rápidas del ring. " +
                "Sin este permiso, esa acción no estará disponible.",
            {
                ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
            },
            { ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 7) },
            actionLabel = getString(R.string.btn_grant)
        ))
        col.addView(bodyText(
            "Nota MIUI/Xiaomi: tras instalar o reiniciar, el permiso «Dibujar sobre otras apps» " +
                "puede desactivarse solo. Si el ring no aparece, vuelve a activarlo aquí o en Ajustes."
        ))
        return scrollOf(col)
    }

    // ---------- Página 3: listo ----------

    private fun buildReadyPage(): View {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(titleText("¡Tu ring está listo! 🌌"))
        col.addView(bodyText(
            "Aparecerá en la esquina superior derecha de tu pantalla. " +
                "Si no lo ves, revisa el permiso de superposición de la pantalla anterior."
        ))
        col.addView(headingText("Para empezar"))
        col.addView(bullet("Toca el ring → abre la configuración."))
        col.addView(bullet("Mantén pulsado el ring → acciones rápidas (▶/⏸ y linterna)."))
        col.addView(bullet("En Apariencia prueba los temas y la combinación aleatoria 🎲."))
        col.addView(bullet("Añade el tile «Aurora Notification» en Ajustes rápidos para mostrar/ocultar el ring de un toque."))
        col.addView(bullet("En tu pantalla de inicio tienes 3 widgets: ring, interruptor y acciones."))
        col.addView(bodyText(
            "Estás en la beta v0.2.0 — «Lights dancing in the sky». " +
                "Cuéntanos cómo se ve en tu móvil en el grupo de Telegram. ¡Gracias por probar!"
        ))
        return scrollOf(col)
    }

    // ---------- Piezas de UI ----------

    private fun scrollOf(col: LinearLayout): View =
        ScrollView(this).apply {
            addView(col)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

    private fun titleText(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 24f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(Color.WHITE)
        setPadding(0, dp(16), 0, dp(8))
    }

    private fun headingText(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 15f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(RingTheme.current.accent)
        setPadding(0, dp(14), 0, dp(4))
    }

    private fun bodyText(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 14f
        setTextColor(Color.rgb(205, 214, 226))
        setPadding(0, dp(4), 0, dp(4))
    }

    private fun bullet(text: String): TextView = bodyText("•  $text").apply {
        setPadding(dp(6), dp(3), 0, dp(3))
    }

    private fun permRow(
        name: String,
        desc: String,
        isGranted: () -> Boolean,
        onAction: () -> Unit,
        actionLabel: String,
        grantedText: String? = null,
        missingText: String? = null
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.rgb(18, 24, 32))
                cornerRadius = dp(14).toFloat()
            }
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(10) }
        row.layoutParams = lp

        row.addView(TextView(this).apply {
            this.text = name
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
        })
        row.addView(TextView(this).apply {
            this.text = desc
            textSize = 11f
            setTextColor(Color.rgb(159, 176, 196))
        })
        val state = TextView(this).apply {
            textSize = 12f
            maxLines = 2
        }
        stateProviders[state] = {
            if (isGranted()) grantedText ?: getString(R.string.state_granted)
            else missingText ?: getString(R.string.state_missing)
        }
        val action = Button(this).apply {
            text = actionLabel
            setOnClickListener { onAction() }
        }
        row.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, 0)
            addView(state, LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ))
            addView(action, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(16) })
        })
        return row
    }

    private fun refreshStates() {
        for ((view, provider) in stateProviders) view.text = provider()
    }

    // ---------- Permisos (mismo criterio que MainActivity) ----------

    private fun listenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?: return false
        val component = ComponentName(this, AuroraNotificationListener::class.java).flattenToString()
        return flat.contains(component)
    }

    private fun accessibilityEnabled(): Boolean {
        val flat = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val component = ComponentName(this, ForegroundAppService::class.java).flattenToString()
        return flat.contains(component)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
