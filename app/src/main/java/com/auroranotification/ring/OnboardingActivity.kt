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
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.VideoView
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

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    private val stateProviders = mutableMapOf<TextView, () -> String>()
    private var pages = listOf<View>()
    private var dots = listOf<TextView>()
    private var btnBack: Button? = null
    private var btnNext: Button? = null
    private var btnSkip: Button? = null
    private var page = 0

    // F90: video de bienvenida a pantalla completa (solo en la primera
    // instalación — el gate lo pone RingSettings.onboardingDone).
    private var welcomeVideo: VideoView? = null
    private var welcomeFallback: ImageView? = null
    private var videoReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RingSettings.applyTheme(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // F90: sin fondo opaco — el wrapper (video + scrim) queda detrás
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
            text = getString(R.string.ob_skip)
            setOnClickListener { finishOnboarding() }
        }
        btnBack = Button(this).apply {
            text = getString(R.string.ob_back)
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

    /**
     * F90: el video de bienvenida solo vive en la página0 (fade de entrada
     * cuando está listo; en las páginas de permisos se pausa para no
     * decodificar sin necesidad — y se reanuda al volver).
     */
    private fun updateWelcomeVideo(show: Boolean) {
        val v = welcomeVideo ?: return
        if (show) {
            welcomeFallback?.visibility = View.VISIBLE
            v.visibility = View.VISIBLE
            if (videoReady) {
                v.start()
                if (v.alpha < 0.99f) v.animate().alpha(1f).setDuration(350).start()
            }
            // sin preparar aún: el banner respalda y onPrepared hará el fade
        } else {
            v.pause()
            v.animate().alpha(0f).setDuration(250).start()
            welcomeFallback?.visibility = View.GONE
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStates()
        if (page == 0) updateWelcomeVideo(true)   // F90
    }

    override fun onPause() {
        super.onPause()
        welcomeVideo?.pause()                     // F90: sin decode en segundo plano
    }

    private fun showPage(i: Int) {
        page = i.coerceIn(0, pages.lastIndex)
        pages.forEachIndexed { j, v -> v.visibility = if (j == page) View.VISIBLE else View.GONE }
        dots.forEachIndexed { j, d ->
            d.setTextColor(if (j == page) Color.WHITE else Color.rgb(90, 100, 115))
        }
        btnBack?.visibility = if (page > 0) View.VISIBLE else View.GONE
        btnSkip?.visibility = if (page < pages.lastIndex) View.VISIBLE else View.GONE
        btnNext?.text = if (page < pages.lastIndex) getString(R.string.ob_next) else getString(R.string.ob_start)
        // F92: en la página0 el CTA «Iniciar visita guiada» del contenido manda
        btnNext?.visibility = if (page == 0) View.GONE else View.VISIBLE
        updateWelcomeVideo(page == 0)             // F90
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

        // F92: kicker + título sobre el cuadro
        col.addView(TextView(this).apply {
            text = getString(R.string.ob_welcome_hi)
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            letterSpacing = 0.08f
            setTextColor(UiAccent.get(this@OnboardingActivity))
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(4))
        })
        col.addView(titleText(getString(R.string.app_name)))

        // F92: CUADRO centrado con el video de bienvenida (antes a pantalla
        // completa): marco blanco redondeado + video9:16 sin deformar, con el
        // banner como respaldo mientras carga o si el video falla.
        val videoW = dp(240)
        val videoH = (videoW * 16f / 9f).toInt()
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(Color.BLACK)
                setStroke(dp(2), Color.WHITE)
            }
            setPadding(dp(8), dp(8), dp(8), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(10)
                bottomMargin = dp(14)
            }
        }
        val videoArea = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            layoutParams = LinearLayout.LayoutParams(videoW, videoH)
        }
        welcomeFallback = ImageView(this).apply {
            setImageResource(R.drawable.banner_aurora)
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        welcomeVideo = VideoView(this).apply {
            alpha = 0f
            setOnPreparedListener { mp ->
                mp.isLooping = true
                mp.setVolume(0f, 0f)   // F90: sin audio (el de Gemini llegará con música)
                videoReady = true
                updateWelcomeVideo(page == 0)
            }
            setOnErrorListener { _, _, _ ->
                videoReady = false
                visibility = View.GONE
                true
            }
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        welcomeVideo?.setVideoURI(
            Uri.parse("android.resource://$packageName/raw/aurora_welcome")
        )
        videoArea.addView(welcomeFallback)
        videoArea.addView(welcomeVideo)
        card.addView(videoArea)
        col.addView(card)

        // F92: CTA principal — inicia la visita guiada (página de permisos)
        col.addView(Button(this).apply {
            text = getString(R.string.ob_start_tour)
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.BLACK)
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(UiAccent.get(this@OnboardingActivity))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(18) }
            setOnClickListener { showPage(1) }
        })

        col.addView(bodyText(getString(R.string.ob_welcome_body)))
        col.addView(headingText(getString(R.string.ob_privacy_title)))
        col.addView(bodyText(getString(R.string.ob_privacy_body)))
        col.addView(headingText(getString(R.string.ob_custom_title)))
        col.addView(bodyText(getString(R.string.ob_custom_body)))
        return scrollOf(col)
    }

    // ---------- Página 2: permisos uno a uno ----------

    private fun buildPermissionsPage(): View {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(titleText(getString(R.string.ob_perms_title)))
        col.addView(bodyText(getString(R.string.ob_perms_body)))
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
            grantedText = getString(R.string.state_enabled),
            missingText = getString(R.string.access_disabled_text)
        ))
        col.addView(permRow(
            getString(R.string.perm_listener) + getString(R.string.ob_optional_suffix),
            getString(R.string.perm_listener_desc),
            { listenerEnabled() },
            { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
            actionLabel = getString(R.string.btn_open_settings)
        ))
        col.addView(permRow(
            getString(R.string.ob_camera_name),
            getString(R.string.ob_camera_desc),
            {
                ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
            },
            { ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 7) },
            actionLabel = getString(R.string.btn_grant)
        ))
        col.addView(bodyText(getString(R.string.ob_miui_body)))
        return scrollOf(col)
    }

    // ---------- Página 3: listo ----------

    private fun buildReadyPage(): View {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(titleText(getString(R.string.ob_ready_title)))
        col.addView(bodyText(getString(R.string.ob_ready_body)))
        col.addView(headingText(getString(R.string.ob_heading_start)))
        col.addView(bullet(getString(R.string.ob_bullet_tap)))
        col.addView(bullet(getString(R.string.ob_bullet_long)))
        col.addView(bullet(getString(R.string.ob_bullet_theme)))
        col.addView(bullet(getString(R.string.ob_bullet_tile, getString(R.string.tile_label))))
        col.addView(bullet(getString(R.string.ob_bullet_widgets)))
        col.addView(bodyText(getString(R.string.ob_ready_beta, getString(R.string.version_codename))))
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
        setTextColor(UiAccent.get(this))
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
