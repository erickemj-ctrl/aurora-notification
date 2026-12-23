package com.auroranotification.ring

import android.Manifest
import android.animation.ValueAnimator
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * F10 — Experiencia Aurora en la configuración:
 * fondo negro puro, banner de aurora con "Aurora Ring" y la versión
 * con nombre poético ("Lights dancing in the sky"), y menú organizado en
 * tarjetas con la identidad Aurora.
 */
class MainActivity : Activity() {

    // F40: idioma elegido en la app (ES/EN), aplicado desde el arranque
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    private val stateProviders = mutableMapOf<TextView, () -> String>()

    // ---- F36: rediseño de ajustes (preview, switches, buscador, chips) ----
    private val switchProviders = mutableListOf<Pair<AuroraSwitch, () -> Boolean>>()
    private val chipProviders = mutableListOf<Pair<Button, () -> Boolean>>()
    // F37: píldoras de tema (contenedor, texto, tema del que muestra los colores)
    private val themeChipProviders = mutableListOf<Triple<LinearLayout, TextView, RingThemeData>>()
    private var syncingSwitches = false
    private var previewRing: RingView? = null
    private var previewLabel: TextView? = null
    private val previewSimButtons = mutableListOf<Button>()
    private var previewMode = 0 // 0 normal · 1 cargando · 2 batería baja
    private var headerVersionView: TextView? = null
    private var noResultsView: TextView? = null
    // F37: mini-barra y sliders siguen al tema en directo (como los chips)
    private var stickyBarView: TextView? = null
    private val seekBars = mutableListOf<SeekBar>()
    private val accentTextViews = mutableListOf<TextView>() // F37: títulos de sección/divisores
    // F72: iconos del menú que siguen el paquete elegido (cambio en vivo)
    private val menuIconViews = mutableListOf<Pair<ImageView, String>>()
    private val compoundIconButtons = mutableListOf<Pair<Button, String>>()

    // F62: menú por categorías → submenús + demo de la vista previa
    private var hubWrap: LinearLayout? = null
    private var backRow: LinearLayout? = null
    private var backTitle: TextView? = null
    private var previewWrap: LinearLayout? = null
    private var searchFieldView: EditText? = null
    private var scrollView: ScrollView? = null
    private var currentCat = -1                    // -1 = pantalla de categorías
    private var categorySections = listOf<List<Int>>()
    private val catTitleRes = listOf(
        R.string.cat_appearance, R.string.sec_animations, R.string.cat_messages,
        R.string.cat_glance, R.string.cat_ring, R.string.section_permissions,
        R.string.cat_statusbar, R.string.section_info   // R3: Información = última
    )
    // R3: refresco del estado de Shizuku cuando vuelve la activity (el
    // diálogo de autorización se cierra encima y hay que releer el estado)
    private var refreshShizukuUi: (() -> Unit)? = null
    private val previewChips = mutableListOf<Pair<Button, () -> Boolean>>()
    private val previewDemoRunnables = mutableListOf<Runnable>()
    // F62: los auto-cierres internos del RingView (brújula, cascada…) no avisan
    // a la UI — se sincronizan los chips cada segundo mientras la activity vive
    private val chipSyncTicker = object : Runnable {
        override fun run() {
            syncPreviewChips()
            window.decorView.postDelayed(this, 1000L)
        }
    }

    private data class SectionReg(val wrap: LinearLayout, val card: LinearLayout, val title: String)
    private val sectionRegs = mutableListOf<SectionReg>()
    private val searchUnits = mutableListOf<Triple<View, String, LinearLayout>>()

    private fun normalize(s: String): String = s.lowercase()
        .replace('á', 'a').replace('é', 'e').replace('í', 'i')
        .replace('ó', 'o').replace('ú', 'u').replace('ñ', 'n').replace('ü', 'u')

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RingSettings.applyTheme(this)   // F7/F8: tema persistido
        // F20: guía de inicio la primera vez (se relanza desde Información)
        if (!RingSettings.onboardingDone(this)) {
            startActivity(Intent(this, OnboardingActivity::class.java))
        }
        // R2 (Lote B): permiso pedido AL ACTIVAR — la linterna del ring pide
        // la cámara en el momento en que se usa por primera vez (sin ella el
        // servicio muestra un toast y lanza esta pantalla con el pedido).
        if (intent?.getStringExtra("ask") == "camera" &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this, arrayOf(android.Manifest.permission.CAMERA), 2
            )
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)   // F10: negro puro
        }

        // ---------- Cabecera Aurora ----------
        // F33/F34: banner sin recorte sobre negro, más pegado al título
        root.addView(ImageView(this).apply {
            setImageResource(R.drawable.banner_aurora)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(132)
            )
        })
        root.addView(TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 26f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, dp(2))
        })
        root.addView(TextView(this).apply {
            headerVersionView = this
            text = "v" + versionName() + " · " + getString(R.string.version_codename)
            textSize = 12f
            setTextColor(UiAccent.get(this))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(2))
        })
        // F38: frase de identidad bajo la versión
        root.addView(TextView(this).apply {
            text = getString(R.string.app_tagline)
            textSize = 11f
            setTextColor(RingTheme.TEXT_SECONDARY)
            alpha = 0.75f
            letterSpacing = 0.04f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(10))
        })
        // F34: línea degradada animada (muta de color muy despacio)
        root.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            addView(GradientLineView(this@MainActivity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(200), dp(3))
            })
        })

        // F62: barra «‹ Ajustes» — visible solo en los submenús de categoría
        backRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(8), dp(16), dp(4))
            visibility = View.GONE
            setOnClickListener { showHub() }
            addView(TextView(this@MainActivity).apply {
                text = "‹"
                textSize = 28f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(UiAccent.get(this@MainActivity))
                setPadding(dp(6), 0, dp(14), 0)
            })
            addView(TextView(this@MainActivity).apply {
                backTitle = this
                textSize = 17f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.WHITE)
                letterSpacing = 0.03f
            })
        }
        root.addView(backRow)

        // ---------- Contenido ----------
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(4), dp(16), dp(48))
        }

        // ---------- F36: buscador de ajustes ----------
        val searchField = EditText(this).apply {
            searchFieldView = this
            hint = getString(R.string.search_settings_hint)
            textSize = 14f
            setTextColor(RingTheme.TEXT_PRIMARY)
            setHintTextColor(RingTheme.TEXT_SECONDARY)
            background = GradientDrawable().apply {
                setColor(Color.rgb(18, 24, 32))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.argb(70, Color.red(UiAccent.get(this@MainActivity)), Color.green(UiAccent.get(this@MainActivity)), Color.blue(UiAccent.get(this@MainActivity))))
            }
            setPadding(dp(16), dp(10), dp(16), dp(10))
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                    applySearch(s?.toString().orEmpty())
                }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
        }
        (content as LinearLayout).addView(searchField, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(10) })
        noResultsView = TextView(this).apply {
            text = getString(R.string.search_no_results)
            textSize = 13f
            setTextColor(RingTheme.TEXT_SECONDARY)
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(24), dp(16), dp(24))
            visibility = View.GONE
        }
        content.addView(noResultsView)

        // ---------- F36: vista previa en vivo ----------
        run {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.rgb(22, 30, 42), Color.rgb(12, 16, 22))
                ).apply {
                    cornerRadius = dp(20).toFloat()
                    setStroke(dp(1), Color.argb(90, Color.red(UiAccent.get(this)), Color.green(UiAccent.get(this)), Color.blue(UiAccent.get(this))))
                }
                setPadding(dp(18), dp(18), dp(18), dp(16))   // F84: más aire
            }
            card.addView(TextView(this).apply {
                text = getString(R.string.preview_title)
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(UiAccent.get(this))
                letterSpacing = 0.06f
            })
            previewRing = RingView(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            card.addView(previewRing)
            previewLabel = TextView(this).apply {
                textSize = 12f
                setTextColor(RingTheme.TEXT_SECONDARY)
                gravity = Gravity.CENTER
            }
            card.addView(previewLabel)
            val simRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            val simNames = listOf(getString(R.string.sim_normal), getString(R.string.sim_charging), getString(R.string.sim_low))
            val simButtons = mutableListOf<Button>()
            simNames.forEachIndexed { idx, nm ->
                val btn = Button(this@MainActivity).apply {
                    text = nm
                    textSize = 11f
                    minHeight = 0
                    minimumHeight = 0
                }
                btn.setOnClickListener {
                    previewMode = idx
                    simButtons.forEachIndexed { i, b -> styleChip(b, i == idx) }
                    refreshPreview(replay = true)
                    hapticIfEnabled()
                }
                simButtons.add(btn)
                previewSimButtons.add(btn)
                // F83: celdas iguales (weight=1) — en pantallas estrechas o
                // con fuente grande las filas WRAP_CONTENT se desbordaban
                simRow.addView(btn, LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ).apply { if (idx > 0) marginStart = dp(8) })
            }
            simButtons.forEachIndexed { i, b -> styleChip(b, i == 0) }
            // F62: chips de los estados nuevos (música, saltos, brújula, acciones)
            // + botón de demo completa que secuencia todas las animaciones.
            // F72: cada chip lleva el icono del paquete elegido (antes emoji).
            val chipDefs = listOf(
                ChipDef("media", getString(R.string.chip_media),
                    { previewRing?.mediaActive == true }, { togglePreviewMedia() }),
                ChipDef("skip", getString(R.string.chip_skip),
                    { previewRing?.previewSkipRevealed() == true }, { togglePreviewSkip() }),
                ChipDef("compass", getString(R.string.chip_compass),
                    { previewRing?.previewCompassActive() == true }, { togglePreviewCompass() }),
                ChipDef("timer", getString(R.string.chip_quick),
                    { previewRing?.previewQuickActive() == true }, { togglePreviewQuick() }),
            )
            val chipRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            chipDefs.forEachIndexed { i, def ->
                val b = Button(this@MainActivity).apply {
                    text = def.text
                    textSize = 9.5f
                    isSingleLine = true
                    ellipsize = android.text.TextUtils.TruncateAt.END   // F83
                    minWidth = 0
                    minHeight = 0
                    minimumHeight = 0
                    setPadding(dp(5), dp(6), dp(5), dp(6))
                }
                b.setOnClickListener { def.action() }
                previewChips.add(b to def.selected)
                setCompoundIcon(b, def.icon)
                styleChip(b, def.selected())
                chipRow.addView(b, LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ).apply { if (i > 0) marginStart = dp(6) })
            }
            // F84: se añade TODO al final, en el orden visual deseado —
            // primero los SELECTORES (estado + extras) agrupados, después
            // las ACCIONES de animación, con ritmo vertical consistente
            // (16/12/16/10/12 dp) para que no quede todo apretado
            card.addView(simRow, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16) })
            card.addView(chipRow, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) })
            card.addView(Button(this).apply {
                text = getString(R.string.preview_replay_anim)
                textSize = 12f
                styleKitButton(this, "secondary")   // F80
                setCompoundIcon(this, "play")   // F72
                setOnClickListener { refreshPreview(replay = true) }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(16) }
            })
            card.addView(Button(this).apply {
                text = getString(R.string.preview_demo)
                textSize = 12f
                styleKitButton(this, "secondary")   // F80
                setCompoundIcon(this, "demo")   // F72
                setOnClickListener { runPreviewDemo() }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
            })
            card.addView(TextView(this).apply {
                text = getString(R.string.preview_note)
                textSize = 10f
                alpha = 0.7f
                setTextColor(RingTheme.TEXT_SECONDARY)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(12) }
            })
            previewWrap = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(14), 0, 0)
                addView(card)
            }
            content.addView(previewWrap)
        }

        // ---------- F62: pantalla de categorías (hub) ----------
        // F72: claves de icono del paquete elegido (antes emojis fijos)
        val hubIcons = listOf(
            "appearance", "animations", "bell", "glance", "position", "privacy", "charging", "info"
        )
        val hubSubs = listOf(
            getString(R.string.cat_appearance_sub), getString(R.string.cat_animations_sub),
            getString(R.string.cat_messages_sub), getString(R.string.cat_glance_sub),
            getString(R.string.cat_ring_sub), getString(R.string.cat_permissions_sub),
            getString(R.string.cat_statusbar_sub), getString(R.string.cat_info_sub),
        )
        hubWrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, 0)
        }
        for (i in hubIcons.indices) {
            hubWrap!!.addView(
                hubCard(hubIcons[i], getString(catTitleRes[i]), hubSubs[i]) { showCategory(i) },
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
            )
        }
        // F114: logo de EMJ Apps (pequeño) en la página de inicio del menú,
        // justo sobre el crédito — solo en el hub, no en los submenús.
        hubWrap!!.addView(ImageView(this).apply {
            // F114b: logo EMJ con eslogan (concepto de transparencia —
            // letras blancas + eslogan blanco, fondo transparente: se ve
            // perfecto sobre el oscuro del menú y sin caja negra).
            setImageResource(R.drawable.emj_apps_footer)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(150), dp(100)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(16)
                bottomMargin = dp(18)   // aire al final de la portada
            }
        })
        // F114/F115: el crédito «Designed by EMJ Apps» se quitó — ahora lo
        // dice el LOGO (emj_apps_footer) justo encima (evita redundancia).
        content.addView(hubWrap)

        // SECCIÓN: Personalizar (F36: Apariencia + Animación + Escenas en una tarjeta)
        content.addView(section(getString(R.string.section_personalize), "appearance") { card ->
            // F72: paquete de iconos del menú — elegible en cualquier momento
            card.addView(label(getString(R.string.icon_pack_label)))
            card.addView(body(getString(R.string.icon_pack_desc)))
            val packButtons = mutableListOf<Button>()
            fun refreshPack() {
                val sel = RingSettings.iconPack(this@MainActivity)
                packButtons.forEachIndexed { idx, btn ->
                    val on = MenuIcons.ORDER.getOrElse(idx) { "aurora" } == sel
                    btn.background = roundedBg(
                        if (on) UiAccent.get(this@MainActivity) else Color.rgb(45, 55, 70)
                    )
                    btn.setTextColor(if (on) Color.BLACK else Color.WHITE)
                }
            }
            // F80:6 paquetes en2 filas de3 (Eclipse · Aurora · Set3 / Set4 · Set5 · Set6)
            val packLabels = listOf(
                getString(R.string.icon_pack_eclipse) to "eclipse",
                getString(R.string.icon_pack_aurora) to "aurora",
                getString(R.string.icon_pack_set3) to "set3",
                getString(R.string.icon_pack_set4) to "set4",
                getString(R.string.icon_pack_set6) to "set6",
            )
            packLabels.chunked(3).forEachIndexed { rowIdx, rowPacks ->
                card.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    if (rowIdx > 0) {
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { topMargin = dp(8) }
                    }
                    rowPacks.forEachIndexed { i, (txt, key) ->
                        val btn = Button(this@MainActivity).apply {
                            text = txt
                            textSize = 11f
                            minHeight = 0
                            minimumHeight = 0
                        }
                        btn.setOnClickListener {
                            RingSettings.setIconPack(this@MainActivity, key)
                            refreshPack()
                            refreshMenuIcons()   // todo el menú cambia al instante
                            hapticIfEnabled()
                        }
                        packButtons.add(btn)
                        addView(btn, LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                        ).apply { if (i > 0) marginStart = dp(8) })
                    }
                })
            }
            // Muestra en vivo de5 iconos del set activo
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, dp(4))
                listOf("appearance", "compass", "charging", "message", "timer")
                    .forEachIndexed { i, n ->
                        addView(menuIcon(n, 22), LinearLayout.LayoutParams(dp(30), dp(30)).apply {
                            if (i > 0) marginStart = dp(6)
                        })
                    }
            })
            refreshPack()

            // Tamaño del ring
            val sizeLabel = TextView(this).apply { textSize = 13f }
            fun refreshSizeLabel(v: Float) {
                sizeLabel.text = getString(R.string.size_value, v)
            }
            refreshSizeLabel(RingSettings.sizeDp(this))
            sizeLabel.setTextColor(RingTheme.TEXT_SECONDARY)
            card.addView(label(getString(R.string.size_title)))
            card.addView(sizeLabel)
            card.addView(SeekBar(this).apply {
                tintSeekBar(this)
                max = ((RingSettings.MAX_SIZE_DP - RingSettings.MIN_SIZE_DP) * 2).toInt()
                progress =
                    ((RingSettings.sizeDp(this@MainActivity) - RingSettings.MIN_SIZE_DP) * 2).toInt()
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                        val v = RingSettings.MIN_SIZE_DP + p / 2f
                        refreshSizeLabel(v)
                        if (fromUser) {
                            RingSettings.setSizeDp(this@MainActivity, v)
                            RingEvents.onSettingsChanged?.invoke()
                            refreshPreview()
                        }
                    }

                    override fun onStartTrackingTouch(sb: SeekBar?) { seekTouch(sb, true) }
                    override fun onStopTrackingTouch(sb: SeekBar?) { seekTouch(sb, false) }
                })
            })

            // Tamaño del icono
            val iconLabel = TextView(this).apply {
                textSize = 13f
                setTextColor(RingTheme.TEXT_SECONDARY)
            }
            fun refreshIconLabel(v: Float) {
                iconLabel.text = getString(R.string.icon_size_value, (v * 100).toInt())
            }
            refreshIconLabel(RingSettings.glyphScale(this))
            card.addView(label(getString(R.string.icon_size_title)).apply { setPadding(0, dp(14), 0, 0) })
            card.addView(iconLabel)
            card.addView(SeekBar(this).apply {
                tintSeekBar(this)
                max = ((RingSettings.MAX_GLYPH_SCALE - RingSettings.MIN_GLYPH_SCALE) / 0.05f).toInt()
                progress =
                    ((RingSettings.glyphScale(this@MainActivity) - RingSettings.MIN_GLYPH_SCALE) / 0.05f).toInt()
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                        val v = RingSettings.MIN_GLYPH_SCALE + p * 0.05f
                        refreshIconLabel(v)
                        if (fromUser) {
                            RingSettings.setGlyphScale(this@MainActivity, v)
                            RingEvents.onSettingsChanged?.invoke()
                            refreshPreview()
                        }
                    }

                    override fun onStartTrackingTouch(sb: SeekBar?) { seekTouch(sb, true) }
                    override fun onStopTrackingTouch(sb: SeekBar?) { seekTouch(sb, false) }
                })
            })

            // Temas
            val themeLabel = TextView(this).apply {
                textSize = 13f
                setTextColor(RingTheme.TEXT_SECONDARY)
            }
            stateProviders[themeLabel] = { getString(R.string.theme_current, RingTheme.current.name) }
            card.addView(label(getString(R.string.theme_title)).apply { setPadding(0, dp(14), 0, 0) })
            card.addView(themeLabel)
            // F50: el chip Material (WallpaperColors) solo aparece si hay fondo
            val materialTheme = RingTheme.materialTheme(this)
            val themeList = RingTheme.ALL + listOfNotNull(materialTheme)
            for (row in themeList.chunked(4)) {
                card.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    for ((idx, th) in row.withIndex()) {
                        addView(themeChip(th), LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                        ).apply {
                            if (idx > 0) marginStart = dp(6)
                            bottomMargin = dp(6)
                        })
                    }
                })
            }
            card.addView(Button(this).apply {
                text = getString(R.string.btn_random_theme)
                setOnClickListener {
                    val t = RingTheme.randomCustom()
                    RingTheme.setCustom(t)
                    RingSettings.saveCustomTheme(this@MainActivity, t)
                    RingSettings.setThemeId(this@MainActivity, "custom")
                    RingEvents.onSettingsChanged?.invoke()
                    refreshStates()
                    refreshPreview()
                }
            })
            // F50: creador de temas (acentos elegidos por el usuario)
            card.addView(Button(this).apply {
                text = getString(R.string.btn_create_theme)
                styleKitButton(this, "primary")   // F80
                setCompoundIcon(this, "theme")   // F72
                setOnClickListener { showThemeCreator() }
            })

            // F16: porcentaje de batería y háptica · F36: switches modernos
            card.addView(toggleRow(
                getString(R.string.pct_name),
                getString(R.string.pct_desc),
                { RingSettings.showBatteryPct(this) }
            ) { on ->
                RingSettings.setShowBatteryPct(this, on)
                RingEvents.onSettingsChanged?.invoke()
                refreshPreview()
            })
            // F99: arco de batería con degradado (mismo tono, más luz al final)
            card.addView(toggleRow(
                getString(R.string.arc_grad_name),
                getString(R.string.arc_grad_desc),
                { RingSettings.arcGradientEnabled(this) }
            ) { on ->
                RingSettings.setArcGradientEnabled(this, on)
                RingEvents.onSettingsChanged?.invoke()
                refreshPreview()
            })
            // F64/F65: qué muestran los puntos mientras carga (3 opciones)
            card.addView(label(getString(R.string.dots_mode_label)))
            card.addView(body(getString(R.string.dots_mode_desc)))
            // F67: controles del % (solo visibles en modo Porcentaje)
            val pctControls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            fun syncPctControls() {
                pctControls.visibility =
                    if (RingSettings.dotsMode(this@MainActivity) == 2) View.VISIBLE else View.GONE
            }
            fun pctSlider(
                title: String,
                fmt: (Float) -> String,
                range: ClosedFloatingPointRange<Float>,
                get: () -> Float,
                set: (Float) -> Unit,
            ): LinearLayout {
                val valueLabel = TextView(this@MainActivity).apply {
                    textSize = 13f
                    setTextColor(RingTheme.TEXT_SECONDARY)
                }
                fun refresh() { valueLabel.text = fmt(get()) }
                refresh()
                return LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(label(title))
                    addView(valueLabel)
                    addView(SeekBar(this@MainActivity).apply {
                        tintSeekBar(this)
                        max = 100
                        progress = (((get() - range.start) / (range.endInclusive - range.start)) * 100).toInt()
                        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                            override fun onProgressChanged(sb: SeekBar?, v: Int, u: Boolean) {
                                set(range.start + (range.endInclusive - range.start) * v / 100f)
                                refresh()
                                RingEvents.onSettingsChanged?.invoke()
                                refreshPreview()
                            }
                            override fun onStartTrackingTouch(sb: SeekBar?) { seekTouch(sb, true) }
                            override fun onStopTrackingTouch(sb: SeekBar?) { seekTouch(sb, false); hapticIfEnabled() }
                        })
                    })
                }
            }
            pctControls.addView(pctSlider(
                getString(R.string.pct_size_title),
                { getString(R.string.pct_size_value, it * 100f) },
                0.15f..0.40f,
                { RingSettings.pctTextSize(this) },
                { RingSettings.setPctTextSize(this, it) },
            ))
            pctControls.addView(pctSlider(
                getString(R.string.pct_pos_title),
                { getString(R.string.pct_pos_value, it * 100f) },
                0.55f..1.00f,
                { RingSettings.pctTextPos(this) },
                { RingSettings.setPctTextPos(this, it) },
            ))
            // F85: desplazamiento horizontal del %
            pctControls.addView(pctSlider(
                getString(R.string.pct_x_title),
                { getString(R.string.pct_x_value, it * 100f) },
                -0.30f..0.30f,
                { RingSettings.pctTextX(this) },
                { RingSettings.setPctTextX(this, it) },
            ))
            card.addView(pctControls)
            val dotsButtons = mutableListOf<Button>()
            fun refreshDotsMode() {
                val sel = RingSettings.dotsMode(this@MainActivity)
                dotsButtons.forEachIndexed { idx, btn ->
                    val on = sel == idx
                    btn.background = roundedBg(if (on) UiAccent.get(this) else Color.rgb(45, 55, 70))
                    btn.setTextColor(if (on) Color.BLACK else Color.WHITE)
                }
                syncPctControls()
            }
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                val labels = listOf(
                    getString(R.string.dots_mode_classic),
                    getString(R.string.dots_mode_level),
                    getString(R.string.dots_mode_pct),
                )
                labels.forEachIndexed { idx, txt ->
                    val btn = Button(this@MainActivity).apply {
                        text = txt
                        textSize = 11.5f
                        minHeight = 0
                        minimumHeight = 0
                    }
                    btn.setOnClickListener {
                        RingSettings.setDotsMode(this@MainActivity, idx)
                        refreshDotsMode()
                        RingEvents.onSettingsChanged?.invoke()
                        refreshPreview()
                        hapticIfEnabled()
                    }
                    dotsButtons.add(btn)
                    addView(btn, LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                    ).apply { if (idx > 0) marginStart = dp(8) })
                }
            })
            refreshDotsMode()
            // F81: porcentaje arriba con anillo partido (opción elegible)
            card.addView(toggleRow(
                getString(R.string.pct_top_name),
                getString(R.string.pct_top_desc),
                { RingSettings.pctTop(this) }
            ) { on ->
                RingSettings.setPctTop(this, on)
                RingEvents.onSettingsChanged?.invoke()   // aplica al instante
                refreshPreview()
                hapticIfEnabled()
            })
            // F83: «Adaptar al fondo» (F31) eliminado — Aurora Ambient es el
            // único sistema de adaptación (choquaban entre sí)
            // F79: menú de Aurora Ambient — el usuario elige qué usar
            card.addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(10), 0, dp(10))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    hapticIfEnabled()
                    startActivity(Intent(this@MainActivity, AmbientSettingsActivity::class.java))
                }
                val navTexts = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                    )
                }
                navTexts.addView(TextView(this@MainActivity).apply {
                    text = getString(R.string.ambient_name)
                    textSize = 14f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(RingTheme.TEXT_PRIMARY)
                })
                navTexts.addView(TextView(this@MainActivity).apply {
                    text = getString(R.string.ambient_menu_hint)
                    textSize = 11f
                    setTextColor(RingTheme.TEXT_SECONDARY)
                })
                addView(navTexts)
                addView(TextView(this@MainActivity).apply {
                    text = "›"
                    textSize = 20f
                    setTextColor(RingTheme.TEXT_SECONDARY)
                })
            })
            card.addView(toggleRow(
                getString(R.string.haptics_name),
                getString(R.string.haptics_desc),
                { RingSettings.hapticsEnabled(this) }
            ) { on ->
                RingSettings.setHapticsEnabled(this, on)
            })
            // F60: acento Material You para toda la UI (recreate repinta los colores)
            card.addView(toggleRow(
                getString(R.string.ui_material_name),
                getString(R.string.ui_material_desc),
                { RingSettings.uiMaterialAccent(this) }
            ) { on ->
                RingSettings.setUiMaterialAccent(this, on)
                recreate()
            })

            // F97: tema automático por tramo de hora (Golden hour)
            val autoRows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val tramoLabels = arrayOf(
                getString(R.string.auto_t0), getString(R.string.auto_t1),
                getString(R.string.auto_t2), getString(R.string.auto_t3)
            )
            val tramoThemeViews = mutableListOf<TextView>()
            tramoLabels.forEachIndexed { i, labelTxt ->
                val themeView = TextView(this).apply {
                    textSize = 13f
                    gravity = Gravity.END
                }
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(6), 0, dp(6))
                    isClickable = true
                    isFocusable = true
                    addView(TextView(this@MainActivity).apply {
                        text = labelTxt
                        textSize = 13f
                        setTextColor(RingTheme.TEXT_PRIMARY)
                        layoutParams = LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                        )
                    })
                    addView(themeView)
                    setOnClickListener { pickAutoThemeTramo(i, labelTxt, themeView) }
                }
                tramoThemeViews.add(themeView)
                autoRows.addView(row)
            }
            fun syncAutoRows() {
                val tramos = RingSettings.autoThemeTramos(this@MainActivity)
                tramoThemeViews.forEachIndexed { i, v ->
                    val th = RingTheme.ALL.firstOrNull { it.id == tramos[i] }
                        ?: RingTheme.ALL[i]
                    v.text = th.name
                    v.setTextColor(th.accent)
                }
            }
            card.addView(toggleRow(
                getString(R.string.auto_theme_name),
                getString(R.string.auto_theme_desc),
                { RingSettings.autoThemeEnabled(this) }
            ) { on ->
                RingSettings.setAutoThemeEnabled(this, on)
                autoRows.visibility = if (on) View.VISIBLE else View.GONE
                if (on) syncAutoRows()
                RingEvents.onSettingsChanged?.invoke()   // F97: aplica el tramo ya
                refreshPreview()
            })
            card.addView(autoRows)
            autoRows.visibility =
                if (RingSettings.autoThemeEnabled(this)) View.VISIBLE else View.GONE
            syncAutoRows()

            // F103: anillos de ocasión (fechas elegidas con su color propio)
            val occRows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            fun syncOccRows() {
                occRows.removeAllViews()
                val occs = RingSettings.occasions(this@MainActivity)
                occs.forEachIndexed { i, occ ->
                    val th = RingTheme.ALL.firstOrNull { it.id == occ.themeId }
                        ?: RingTheme.AURORA
                    val themeView = TextView(this@MainActivity).apply {
                        textSize = 13f
                        gravity = Gravity.END
                        text = th.name
                        setTextColor(th.accent)
                    }
                    val row = LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, dp(6), 0, dp(6))
                        isClickable = true
                        isFocusable = true
                        addView(TextView(this@MainActivity).apply {
                            text = "${occ.dateMd} · ${occ.name}"
                            textSize = 13f
                            setTextColor(RingTheme.TEXT_PRIMARY)
                            layoutParams = LinearLayout.LayoutParams(
                                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                            )
                        })
                        addView(themeView)
                        setOnClickListener { pickOccasionTheme(i, occ.name, themeView) }
                        setOnLongClickListener {
                            val list = RingSettings.occasions(this@MainActivity).toMutableList()
                            if (i in list.indices) {
                                list.removeAt(i)
                                RingSettings.saveOccasions(this@MainActivity, list)
                                syncOccRows()
                                RingEvents.onSettingsChanged?.invoke()
                                Toast.makeText(
                                    this@MainActivity,
                                    getString(R.string.occasion_removed, occ.name),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            true
                        }
                    }
                    occRows.addView(row)
                }
                // Añadir fecha (dd-MM + nombre)
                occRows.addView(TextView(this).apply {
                    text = getString(R.string.occasion_add)
                    textSize = 13f
                    setTextColor(UiAccent.get(this))
                    setPadding(0, dp(10), 0, dp(4))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { addOccasionDialog { syncOccRows() } }
                })
            }
            card.addView(toggleRow(
                getString(R.string.occasion_name),
                getString(R.string.occasion_desc),
                { RingSettings.occasionsEnabled(this) }
            ) { on ->
                RingSettings.setOccasionsEnabled(this, on)
                occRows.visibility = if (on) View.VISIBLE else View.GONE
                RingEvents.onSettingsChanged?.invoke()
                refreshPreview()
            })
            card.addView(occRows)
            occRows.visibility =
                if (RingSettings.occasionsEnabled(this)) View.VISIBLE else View.GONE
            syncOccRows()

        })

        // F62: subpantalla «Animaciones» (antes divisor dentro de Personalizar)
        content.addView(section(getString(R.string.sec_animations), "animations", showTitle = false) { card ->
            // F40: interruptores de animación (maestro + carga)
            card.addView(toggleRow(
                getString(R.string.anim_enabled_name),
                getString(R.string.anim_enabled_desc),
                { RingSettings.animEnabled(this) }
            ) { on ->
                RingSettings.setAnimEnabled(this, on)
                RingEvents.onSettingsChanged?.invoke()
                refreshPreview(replay = true)
            })
            card.addView(toggleRow(
                getString(R.string.charge_anim_name),
                getString(R.string.charge_anim_desc),
                { RingSettings.chargingAnimEnabled(this) }
            ) { on ->
                RingSettings.setChargingAnimEnabled(this, on)
                RingEvents.onSettingsChanged?.invoke()
                refreshPreview()
            })
            val animLabel = TextView(this).apply {
                textSize = 13f
                setTextColor(RingTheme.TEXT_SECONDARY)
            }
            val animNames = mapOf(
                RingSettings.ANIM_UNFOLD to "Folding",
                RingSettings.ANIM_SOFT to getString(R.string.anim_name_soft),
                RingSettings.ANIM_CIRCLE to getString(R.string.anim_name_circle),
                RingSettings.ANIM_SPRING to getString(R.string.anim_name_spring),
                RingSettings.ANIM_SPIN to getString(R.string.anim_name_spin),
                RingSettings.ANIM_SLIDE to getString(R.string.anim_name_slide),
                RingSettings.ANIM_WAVE to getString(R.string.anim_name_wave),
                RingSettings.ANIM_POP to getString(R.string.anim_name_pop),
                RingSettings.ANIM_ECLIPSE to getString(R.string.anim_name_eclipse),
                RingSettings.ANIM_FLOW to getString(R.string.anim_name_flow),
                RingSettings.ANIM_DROPS to getString(R.string.anim_name_drops),
            )
            stateProviders[animLabel] = {
                getString(
                    R.string.anim_label_format,
                    animNames[RingSettings.animStyle(this)] ?: "Folding",
                    when (RingSettings.animSpeed(this)) {
                        RingSettings.SPEED_FAST -> getString(R.string.speed_fast)
                        RingSettings.SPEED_SLOW -> getString(R.string.speed_slow)
                        RingSettings.SPEED_SUPER_SLOW -> getString(R.string.speed_super_slow)
                        else -> getString(R.string.speed_normal)
                    }
                )
            }
            card.addView(label(getString(R.string.anim_style_label)))
            card.addView(animLabel)
            for (row in animNames.entries.chunked(4)) {
                card.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    for ((id, name) in row) {
                        addView(chipButton(name, { RingSettings.animStyle(this@MainActivity) == id }) {
                                RingSettings.setAnimStyle(this@MainActivity, id)
                                RingEvents.onSettingsChanged?.invoke()
                                refreshStates()
                                refreshPreview(replay = true)
                            }, LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                        ))
                    }
                })
            }
            // F113: animación al OCULTAR el ring — «Folding» (por defecto),
            // «Folding 2» (plegado mejorado: cierra con giro y se aplasta
            // como papel) o «Fundido». Es un ajuste aparte: no cambia el
            // estilo de entrada ni los despliegues folding existentes.
            card.addView(label(getString(R.string.hide_anim_label)).apply {
                setPadding(0, dp(14), 0, 0)
            })
            val hideOptions = listOf(
                RingSettings.HIDE_FOLDING to "Folding",
                RingSettings.HIDE_FOLDING2 to "Folding 2",
                RingSettings.HIDE_FADE to getString(R.string.hide_anim_fade),
            )
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                for ((id, name) in hideOptions) {
                    addView(chipButton(name, { RingSettings.hideAnimStyle(this@MainActivity) == id }) {
                        RingSettings.setHideAnimStyle(this@MainActivity, id)
                        refreshStates()
                    }, LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                    ))
                }
            })
            card.addView(label(getString(R.string.speed_label)).apply { setPadding(0, dp(14), 0, 0) })
            // F40: 4 velocidades (con la súper lenta) en rejilla de 2
            for (row in listOf(
                RingSettings.SPEED_FAST to getString(R.string.speed_fast),
                RingSettings.SPEED_NORMAL to getString(R.string.speed_normal),
                RingSettings.SPEED_SLOW to getString(R.string.speed_slow),
                RingSettings.SPEED_SUPER_SLOW to getString(R.string.speed_super_slow),
            ).chunked(2)) {
                card.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    for ((idx, pair) in row.withIndex()) {
                        val (id, name) = pair
                        addView(chipButton(name, { RingSettings.animSpeed(this@MainActivity) == id }) {
                                RingSettings.setAnimSpeed(this@MainActivity, id)
                                RingEvents.onSettingsChanged?.invoke()
                                refreshStates()
                                refreshPreview(replay = true)
                            }, LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                        ).apply { if (idx > 0) marginStart = dp(8); bottomMargin = dp(6) })
                    }
                })
            }
            card.addView(Button(this).apply {
                text = getString(R.string.btn_preview_anim)
                setOnClickListener {
                    RingEvents.onPreviewAnimation?.invoke()
                    refreshPreview(replay = true)
                }
            })

        })

        // F62: subpantalla «Acciones» (antes divisor dentro de Personalizar)
        // F114: la sección «Acciones» se parte en DOS: Escenas (se queda en
        // Apariencia) y Mensajes (categoría nueva) — sin mover código, solo
        // se cierra el lambda de una y se abre el de la otra.
        content.addView(section(getString(R.string.sec_scenes), "appearance") { card ->
            card.addView(body(getString(R.string.scenes_desc)))
            val nameField = EditText(this).apply {
                hint = getString(R.string.scene_name_hint)
                setTextColor(RingTheme.TEXT_PRIMARY)
                setHintTextColor(RingTheme.TEXT_SECONDARY)
                background = GradientDrawable().apply {
                    setColor(Color.rgb(26, 32, 40))
                    cornerRadius = dp(14).toFloat()
                }
                setPadding(dp(14), dp(10), dp(14), dp(10))
            }
            card.addView(nameField)
            card.addView(Button(this).apply {
                text = getString(R.string.scene_save)
                setOnClickListener {
                    val name = nameField.text.toString().trim()
                    if (name.isEmpty()) {
                        Toast.makeText(
                            this@MainActivity, getString(R.string.scene_name_empty_toast),
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }
                    RingSettings.savePreset(
                        this@MainActivity, name,
                        RingSettings.currentAsPreset(this@MainActivity)
                    )
                    hapticIfEnabled()
                    recreate()
                }
            })
            val names = RingSettings.presetNames(this)
            if (names.isEmpty()) {
                card.addView(body(getString(R.string.scene_none)))
            } else {
                for (n in names) {
                    val sched = RingSettings.sceneSchedule(this, n)
                    card.addView(LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        addView(TextView(this@MainActivity).apply {
                            text = n
                            textSize = 14f
                            setTextColor(RingTheme.TEXT_PRIMARY)
                            maxLines = 1
                            ellipsize = android.text.TextUtils.TruncateAt.END
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        })
                        // F60: horario diario de la escena (⏰)
                        val schedLabel = TextView(this@MainActivity).apply {
                            textSize = 11f
                            setTextColor(UiAccent.get(this@MainActivity))
                            visibility = if (sched != null) View.VISIBLE else View.GONE
                            text = "⏰ $sched"
                            layoutParams = LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply { marginEnd = dp(6) }
                        }
                        addView(schedLabel)
                        addView(Button(this@MainActivity).apply {
                            text = "⏰"
                            textSize = 12f
                            minHeight = 0
                            minimumHeight = 0
                            setOnClickListener {
                                val parts = (sched ?: "20:00").split(":")
                                val ph = parts.getOrNull(0)?.toIntOrNull() ?: 20
                                val pm = parts.getOrNull(1)?.toIntOrNull() ?: 0
                                val dlg = android.app.TimePickerDialog(
                                    this@MainActivity,
                                    { _, h, m ->
                                        val hhmm = "%02d:%02d".format(h, m)
                                        RingSettings.setSceneSchedule(this@MainActivity, n, hhmm)
                                        hapticIfEnabled()
                                        Toast.makeText(
                                            this@MainActivity,
                                            getString(R.string.scene_scheduled_toast, n, hhmm),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        recreate()
                                    },
                                    ph, pm, true
                                )
                                dlg.setButton(
                                    android.app.Dialog.BUTTON_NEUTRAL,
                                    getString(R.string.scene_schedule_clear)
                                ) { _, _ ->
                                    RingSettings.setSceneSchedule(this@MainActivity, n, null)
                                    recreate()
                                }
                                dlg.show()
                            }
                        })
                        addView(Button(this@MainActivity).apply {
                            text = getString(R.string.scene_apply)
                            textSize = 11f
                            setOnClickListener {
                                RingSettings.getPreset(this@MainActivity, n)?.let {
                                    RingSettings.applyPreset(this@MainActivity, it)
                                    // F123 (B9): los widgets muestran la escena activa.
                                    RingSettings.setActiveScene(this@MainActivity, n)
                                }
                                RingEvents.onSettingsChanged?.invoke()
                                hapticIfEnabled()
                                recreate()
                            }
                        })
                        addView(Button(this@MainActivity).apply {
                            text = "✕"
                            setOnClickListener {
                                RingSettings.deletePreset(this@MainActivity, n)
                                recreate()
                            }
                        })
                    })
                }
            }

        })

        // F114: sección «Mensajes» (índice3) — categoría nueva: todo lo de
        // mensajes junto (vista previa, cierre automático, badge).
        content.addView(section(getString(R.string.cat_messages), "bell", showTitle = false) { card ->
            // F63: vista previa de mensajes (opcional, APAGADA por defecto)
            card.addView(toggleRow(
                getString(R.string.msg_preview_name),
                getString(R.string.msg_preview_desc),
                { RingSettings.msgPreviewEnabled(this) }
            ) { on ->
                RingSettings.setMsgPreviewEnabled(this, on)
                RingEvents.onSettingsChanged?.invoke()
            })

            // F74: cierre automático de la burbuja (10/30/60 s o nunca)
            card.addView(label(getString(R.string.msg_autoclose_label)))
            card.addView(body(getString(R.string.msg_autoclose_desc)))
            val acButtons = mutableListOf<Button>()
            val acOptions = intArrayOf(10, 30, 60, -1)
            fun refreshAc() {
                val sel = RingSettings.msgAutoCloseS(this@MainActivity)
                acButtons.forEachIndexed { i, btn ->
                    val on = acOptions[i] == sel
                    btn.background = roundedBg(
                        if (on) UiAccent.get(this@MainActivity) else Color.rgb(45, 55, 70)
                    )
                    btn.setTextColor(if (on) Color.BLACK else Color.WHITE)
                }
            }
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                val labels = listOf(
                    "10 s", "30 s", "60 s", getString(R.string.msg_autoclose_never)
                )
                labels.forEachIndexed { i, txt ->
                    val btn = Button(this@MainActivity).apply {
                        text = txt
                        textSize = 11.5f
                        minHeight = 0
                        minimumHeight = 0
                    }
                    btn.setOnClickListener {
                        RingSettings.setMsgAutoCloseS(this@MainActivity, acOptions[i])
                        refreshAc()
                        RingEvents.onSettingsChanged?.invoke()
                        hapticIfEnabled()
                    }
                    acButtons.add(btn)
                    addView(btn, LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                    ).apply { if (i > 0) marginStart = dp(8) })
                }
            })
            refreshAc()

            // F74: badge de no leídos persistente en el punto del ring
            card.addView(toggleRow(
                getString(R.string.msg_badge_name),
                getString(R.string.msg_badge_desc),
                { RingSettings.msgBadgePersistent(this) }
            ) { on ->
                RingSettings.setMsgBadgePersistent(this, on)
                RingEvents.onSettingsChanged?.invoke()
            })
        })

        // SECCIÓN: Comportamiento (F11/F12) — F36: switches
        content.addView(section(getString(R.string.section_behavior), "behavior") { card ->
            card.addView(body(getString(R.string.auto_hide_desc)))
            // F17: visibilidad manual del ring (también desde el tile de ajustes rápidos)
            card.addView(toggleRow(
                getString(R.string.show_ring_name),
                getString(R.string.show_ring_desc),
                { !RingSettings.userHidden(this) }
            ) { on ->
                RingSettings.setUserHidden(this, !on)
                RingEvents.onSettingsChanged?.invoke()
            })
            // F23/F83: «Ocultar en horizontal» se movió al menú de Aurora
            // Ambient (es similar a «Encoger en horizontal»)
            card.addView(toggleRow(
                getString(R.string.gestures_name),
                getString(R.string.gestures_desc),
                { RingSettings.touchEnabled(this) }
            ) { on ->
                RingSettings.setTouchEnabled(this, on)
                RingEvents.onSettingsChanged?.invoke()
            })
            // F118: gestos avanzados — doble toque = linterna; deslizar = volumen/pista
            card.addView(toggleRow(
                getString(R.string.gest2_name),
                getString(R.string.gest2_desc),
                { RingSettings.gestures2Enabled(this) }
            ) { on ->
                RingSettings.setGestures2Enabled(this, on)
                RingEvents.onSettingsChanged?.invoke()
            })
            // F121: aviso cuando otra app usa cámara/micrófono/ubicación
            card.addView(toggleRow(
                getString(R.string.privacy_name),
                getString(R.string.privacy_desc),
                { RingSettings.privacyAlertEnabled(this) }
            ) { on ->
                RingSettings.setPrivacyAlertEnabled(this, on)
                RingEvents.onSettingsChanged?.invoke()   // F121: re-registra ya
            })
            // ---------- F115: acciones rápidas del ring (intercambiables) ----------
            card.addView(label(getString(R.string.qa_section)).apply {
                setPadding(0, dp(14), 0, 0)
            })
            card.addView(body(getString(R.string.qa_section_desc)))
            val qaLabels = mapOf(
                "timer" to getString(R.string.qa_timer),
                "compass" to getString(R.string.qa_compass),
                "torch" to getString(R.string.qa_torch),
                "weather" to getString(R.string.qa_weather),
                "app" to getString(R.string.qa_app),
                "dnd" to getString(R.string.qa_dnd),
                "camera" to getString(R.string.qa_camera),
            )
            val qaSel = RingSettings.quickActions(this).toMutableList()
            for (rowIds in RingSettings.QA_IDS.chunked(4)) {
                card.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    rowIds.forEachIndexed { idx, id ->
                        addView(chipButton(qaLabels[id] ?: id, { id in qaSel }) {
                            if (id in qaSel) {
                                qaSel.remove(id)
                            } else if (qaSel.size >= 4) {
                                Toast.makeText(
                                    this@MainActivity, R.string.qa_max4, Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                qaSel.add(id)
                            }
                            RingSettings.setQuickActions(this@MainActivity, qaSel)
                            refreshStates()
                        }, LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                        ).apply { if (idx > 0) marginStart = dp(6) })
                    }
                })
            }
            // F115: app favorita (burbuja 📱 de la cascada)
            val favLabel = TextView(this).apply {
                textSize = 13f
                setTextColor(UiAccent.get(this@MainActivity))
                gravity = Gravity.END
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            stateProviders[favLabel] = {
                val pkg = RingSettings.favApp(this@MainActivity)
                if (pkg.isEmpty()) getString(R.string.qa_app_none)
                else runCatching {
                    packageManager.getApplicationLabel(
                        packageManager.getApplicationInfo(pkg, 0)
                    )
                }.getOrDefault(pkg).toString()
            }
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(12), 0, 0)
                addView(TextView(this@MainActivity).apply {
                    text = getString(R.string.qa_app)
                    textSize = 14f
                    setTextColor(RingTheme.TEXT_PRIMARY)
                    layoutParams = LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                    )
                })
                addView(favLabel, LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ))
                addView(Button(this@MainActivity).apply {
                    text = getString(R.string.qa_app_choose)
                    textSize = 12f
                    minHeight = 0
                    minimumHeight = 0
                    setOnClickListener {
                        startActivity(
                            Intent(this@MainActivity, AppPickerActivity::class.java)
                                .putExtra("favorite", true)
                        )
                    }
                }, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(8) })
            })
            // ---------- F120: brillo de la linterna (Android 13+ si el HW lo soporta) ----------
            val torchMax = runCatching {
                if (android.os.Build.VERSION.SDK_INT < 33) return@runCatching 1
                val cmT = getSystemService(android.hardware.camera2.CameraManager::class.java)
                val idT = cmT.cameraIdList.firstOrNull() ?: return@runCatching 1
                cmT.getCameraCharacteristics(idT).get(
                    android.hardware.camera2.CameraCharacteristics
                        .FLASH_INFO_STRENGTH_MAXIMUM_LEVEL
                ) ?: 1
            }.getOrDefault(1)
            val torchLabel = TextView(this).apply {
                textSize = 12f
                setTextColor(RingTheme.TEXT_SECONDARY)
            }
            stateProviders[torchLabel] = {
                when {
                    torchMax <= 1 -> getString(R.string.torch_level_unsupported)
                    RingSettings.torchLevel(this@MainActivity) <= 0 ->
                        getString(R.string.torch_level_auto)
                    else -> getString(
                        R.string.torch_level_value,
                        RingSettings.torchLevel(this@MainActivity), torchMax
                    )
                }
            }
            val torchSeek = android.widget.SeekBar(this).apply {
                max = torchMax
                progress = RingSettings.torchLevel(this@MainActivity).coerceIn(0, torchMax)
                isEnabled = torchMax > 1
                setOnSeekBarChangeListener(object :
                    android.widget.SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(
                        sb: android.widget.SeekBar?, p: Int, fromUser: Boolean
                    ) {
                        if (!fromUser) return
                        RingSettings.setTorchLevel(this@MainActivity, p)
                        refreshStates()
                    }

                    override fun onStartTrackingTouch(sb: android.widget.SeekBar?) {}
                    override fun onStopTrackingTouch(sb: android.widget.SeekBar?) {}
                })
            }
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(12), 0, 0)
                addView(TextView(this@MainActivity).apply {
                    text = getString(R.string.torch_level_name)
                    textSize = 14f
                    setTextColor(RingTheme.TEXT_PRIMARY)
                })
                addView(torchLabel)
                addView(torchSeek, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(6) })
            })
            card.addView(toggleRow(
                getString(R.string.auto_hide),
                getString(R.string.picker_hint),
                { RingSettings.autoHideEnabled(this) }
            ) { on ->
                RingSettings.setAutoHideEnabled(this, on)
                RingEvents.onSettingsChanged?.invoke()   // F78: re-evalúa el ocultado ya
            })
            // F100: modo Ultra ahorro (≤20 % y sin cargar)
            card.addView(toggleRow(
                getString(R.string.ultra_saver_name),
                getString(R.string.ultra_saver_desc),
                { RingSettings.ultraSaverEnabled(this) }
            ) { on ->
                RingSettings.setUltraSaverEnabled(this, on)
                RingEvents.onSettingsChanged?.invoke()
                refreshStates()
            })
            val countView = TextView(this).apply {
                textSize = 12f
                setTextColor(RingTheme.TEXT_SECONDARY)
            }
            stateProviders[countView] = {
                getString(R.string.picker_count, RingSettings.hiddenApps(this).size)
            }
            card.addView(countView)
            card.addView(Button(this).apply {
                text = getString(R.string.btn_pick_apps)
                setOnClickListener {
                    startActivity(Intent(this@MainActivity, AppPickerActivity::class.java))
                }
            })
            // F36: la detección de apps (accesibilidad) y la cámara viven ahora en Permisos
            // F13: arranque automático configurable
            card.addView(toggleRow(
                getString(R.string.auto_start),
                getString(R.string.auto_start_desc),
                { RingSettings.autoStartEnabled(this) }
            ) { on ->
                RingSettings.setAutoStartEnabled(this, on)
            })

            // F16: modo "No molestar" por horario
            card.addView(toggleRow(
                getString(R.string.dnd_name),
                getString(R.string.dnd_desc),
                { RingSettings.dndEnabled(this) }
            ) { on ->
                RingSettings.setDndEnabled(this, on)
                RingEvents.onSettingsChanged?.invoke()
            })
            val dndLabel = TextView(this).apply {
                textSize = 13f
                setTextColor(RingTheme.TEXT_SECONDARY)
            }
            fun refreshDnd() {
                dndLabel.text = getString(
                    R.string.dnd_range,
                    fmtMin(RingSettings.dndStartMin(this)),
                    fmtMin(RingSettings.dndEndMin(this))
                )
            }
            refreshDnd()
            card.addView(dndLabel)
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(Button(this@MainActivity).apply {
                    text = getString(R.string.dnd_start_btn)
                    textSize = 11f
                    setOnClickListener {
                        val s = RingSettings.dndStartMin(this@MainActivity)
                        android.app.TimePickerDialog(
                            this@MainActivity,
                            { _, h, m -> RingSettings.setDndRange(this@MainActivity, h * 60 + m, RingSettings.dndEndMin(this@MainActivity)); refreshDnd(); RingEvents.onSettingsChanged?.invoke() },
                            s / 60, s % 60, true
                        ).show()
                    }
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                addView(Button(this@MainActivity).apply {
                    text = getString(R.string.dnd_end_btn)
                    textSize = 11f
                    setOnClickListener {
                        val e = RingSettings.dndEndMin(this@MainActivity)
                        android.app.TimePickerDialog(
                            this@MainActivity,
                            { _, h, m -> RingSettings.setDndRange(this@MainActivity, RingSettings.dndStartMin(this@MainActivity), h * 60 + m); refreshDnd(); RingEvents.onSettingsChanged?.invoke() },
                            e / 60, e % 60, true
                        ).show()
                    }
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            })

            // F36: la cámara vive ahora en Permisos
        })

        // SECCIÓN: Posición
        // SECCIÓN: De un vistazo (F30) — destellos breves en el centro del ring
        content.addView(section(getString(R.string.section_glance), "glance", showTitle = false) { card ->
            card.addView(body(getString(R.string.glance_intro)))
            card.addView(toggleRow(
                getString(R.string.glance_clock_name),
                getString(R.string.glance_clock_desc),
                { RingSettings.glanceClock(this) }
            ) { on ->
                RingSettings.setGlanceClock(this, on)
            })
            card.addView(label(getString(R.string.glance_every_label)))
            val intervalOptions = listOf(15 to "15 min", 30 to "30 min", 60 to getString(R.string.interval_1h), 120 to getString(R.string.interval_2h))
            val intervalButtons = mutableListOf<Button>()
            fun refreshIntervalButtons() {
                val sel = RingSettings.glanceIntervalMin(this@MainActivity)
                intervalButtons.forEachIndexed { idx, btn ->
                    val on = sel == intervalOptions[idx].first
                    btn.background = roundedBg(if (on) UiAccent.get(this) else Color.rgb(45, 55, 70))
                    btn.setTextColor(if (on) Color.BLACK else Color.WHITE)
                }
            }
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                intervalOptions.forEachIndexed { idx, opt ->
                    val btn = Button(this@MainActivity).apply { text = opt.second }
                    btn.setOnClickListener {
                        RingSettings.setGlanceIntervalMin(this@MainActivity, opt.first)
                        refreshIntervalButtons()
                    }
                    intervalButtons.add(btn)
                    addView(btn, LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                    ).apply { if (idx > 0) marginStart = dp(8) })
                }
            })
            refreshIntervalButtons()

            card.addView(toggleRow(
                getString(R.string.weather_name),
                getString(R.string.weather_desc),
                { RingSettings.glanceWeather(this) }
            ) { on ->
                RingSettings.setGlanceWeather(this, on)
                if (on && !WeatherNow.hasLocationPermission(this)) {
                    ActivityCompat.requestPermissions(
                        this,
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        ),
                        9
                    )
                }
                RingEvents.onSettingsChanged?.invoke()
            })

            // F102: batería de accesorios Bluetooth (destello al cambiar de nivel)
            card.addView(toggleRow(
                getString(R.string.glance_bt_name),
                getString(R.string.glance_bt_desc),
                { RingSettings.glanceBt(this) }
            ) { on ->
                RingSettings.setGlanceBt(this, on)
                if (on && Build.VERSION.SDK_INT >= 31 &&
                    ContextCompat.checkSelfPermission(
                        this, Manifest.permission.BLUETOOTH_CONNECT
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    ActivityCompat.requestPermissions(
                        this, arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 8
                    )
                }
                RingEvents.onSettingsChanged?.invoke()
            })

            // F109: pasos del día (sensor de pasos)
            card.addView(toggleRow(
                getString(R.string.glance_steps_name),
                getString(R.string.glance_steps_desc),
                { RingSettings.glanceSteps(this) }
            ) { on ->
                RingSettings.setGlanceSteps(this, on)
                // El sensor de pasos exige ACTIVITY_RECOGNITION (Android 10+)
                if (on &&
                    ContextCompat.checkSelfPermission(
                        this, Manifest.permission.ACTIVITY_RECOGNITION
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    ActivityCompat.requestPermissions(
                        this, arrayOf(Manifest.permission.ACTIVITY_RECOGNITION), 10
                    )
                }
                RingEvents.onSettingsChanged?.invoke()
            })

            // F112: meta diaria de pasos (alcanza el arco de progreso del vistazo)
            card.addView(label(getString(R.string.steps_goal_label)))
            val goalOptions = listOf(6_000, 8_000, 10_000, 15_000, 20_000)
            val goalButtons = mutableListOf<Button>()
            fun refreshGoalButtons() {
                val sel = RingSettings.stepsGoal(this@MainActivity)
                goalButtons.forEachIndexed { idx, btn ->
                    val on = sel == goalOptions[idx]
                    btn.background = roundedBg(
                        if (on) UiAccent.get(this) else Color.rgb(45, 55, 70)
                    )
                    btn.setTextColor(if (on) Color.BLACK else Color.WHITE)
                }
            }
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                goalOptions.forEachIndexed { idx, g ->
                    val btn = Button(this@MainActivity).apply {
                        text = String.format(java.util.Locale.getDefault(), "%,d", g)
                        textSize = 12f
                    }
                    btn.setOnClickListener {
                        RingSettings.setStepsGoal(this@MainActivity, g)
                        refreshGoalButtons()
                        RingEvents.onSettingsChanged?.invoke()
                    }
                    goalButtons.add(btn)
                    addView(btn, LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                    ).apply { if (idx > 0) marginStart = dp(6) })
                }
            })
            refreshGoalButtons()

            // F110: almacenamiento libre + RAM
            card.addView(toggleRow(
                getString(R.string.glance_storage_name),
                getString(R.string.glance_storage_desc),
                { RingSettings.glanceStorage(this) }
            ) { on ->
                RingSettings.setGlanceStorage(this, on)
                RingEvents.onSettingsChanged?.invoke()
            })

        })

        // SECCIÓN: Permisos (F36: incluye detección de apps y cámara, antes en Comportamiento)
        content.addView(section(getString(R.string.section_permissions), "privacy", showTitle = false) { card ->
            card.addView(body(getString(R.string.onboarding_hint)))
            card.addView(permRow(
                getString(R.string.perm_overlay),
                getString(R.string.perm_overlay_desc),
                { Settings.canDrawOverlays(this) },
                {
                    startActivity(Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    ))
                }
            ))
            card.addView(permRow(
                getString(R.string.perm_notif),
                getString(R.string.perm_notif_desc),
                { notificationPermissionGranted() },
                { requestRuntimePermissions() }
            ))
            card.addView(permRow(
                getString(R.string.perm_phone),
                getString(R.string.perm_phone_desc),
                { phonePermissionGranted() },
                { requestRuntimePermissions() }
            ))
            card.addView(permRow(
                getString(R.string.perm_listener),
                getString(R.string.perm_listener_desc),
                { listenerEnabled() },
                { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            ))
            card.addView(permRow(
                getString(R.string.accessibility_label),
                getString(R.string.accessibility_desc),
                { accessibilityEnabled() },
                { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                actionLabel = getString(R.string.btn_open_settings),
                grantedText = getString(R.string.state_enabled),
                missingText = getString(R.string.access_disabled_text)
            ))
            card.addView(permRow(
                getString(R.string.camera_name),
                getString(R.string.camera_desc),
                { ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED },
                {
                    ActivityCompat.requestPermissions(
                        this, arrayOf(android.Manifest.permission.CAMERA), 2
                    )
                }
            ))
            card.addView(body(getString(R.string.miui_hint)).apply {
                textSize = 11f
                alpha = 0.55f
                setPadding(0, dp(10), 0, 0)
            })
            // R2 (Lote A): guía anti-kill — que el fabricante no mate el ring
            card.addView(Button(this).apply {
                text = getString(R.string.kill_name)
                setOnClickListener {
                    startActivity(Intent(this@MainActivity, AntiKillActivity::class.java))
                }
            })
            card.addView(body(getString(R.string.kill_desc)).apply {
                textSize = 11f
                alpha = 0.6f
                setPadding(0, dp(4), 0, 0)
            })
        })

        // SECCIÓN: Posición y control (F36: posición + control en una tarjeta)
        content.addView(section(getString(R.string.section_position_control), "position") { card ->
            card.addView(Button(this).apply {
                text = getString(R.string.btn_reubicar)
                setOnClickListener {
                    startActivity(Intent(this@MainActivity, ReubicarActivity::class.java))
                }
            })
            card.addView(dividerLabel(getString(R.string.section_ring)))
            card.addView(Button(this).apply {
                text = getString(R.string.btn_start_ring)
                setOnClickListener {
                    if (!Settings.canDrawOverlays(this@MainActivity)) {
                        Toast.makeText(
                            this@MainActivity,
                            R.string.perm_overlay_desc, Toast.LENGTH_LONG
                        ).show()
                        return@setOnClickListener
                    }
                    RingOverlayService.start(this@MainActivity)
                    refreshStates()
                    it.postDelayed({ refreshStates() }, 600)
                }
            })
            card.addView(Button(this).apply {
                text = getString(R.string.btn_stop_ring)
                setOnClickListener {
                    RingOverlayService.stop(this@MainActivity)
                    refreshStates()
                }
            })
            card.addView(TextView(this).apply {
                textSize = 13f
                setTextColor(RingTheme.TEXT_SECONDARY)
                setPadding(0, dp(8), 0, 0)
                stateProviders[this] = {
                    if (RingOverlayService.isRunning) getString(R.string.ring_state_active)
                    else getString(R.string.ring_state_stopped)
                }
            })
        })

        // SECCIÓN: Información (F16)
        content.addView(section(getString(R.string.section_info), "info", showTitle = false) { card ->
            card.addView(body(
                getString(R.string.app_name) + " · v" + versionName() + " · " +
                    getString(R.string.version_codename)
            ))
            // F40: selector de idioma (Sistema/Español/English) — aplica al instante
            card.addView(label(getString(R.string.lang_label)).apply { setPadding(0, dp(14), 0, dp(2)) })
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                val langOptions = listOf(
                    RingSettings.LANG_SYSTEM to getString(R.string.lang_system),
                    RingSettings.LANG_ES to getString(R.string.lang_spanish),
                    RingSettings.LANG_EN to getString(R.string.lang_english),
                )
                for ((idx, pair) in langOptions.withIndex()) {
                    val (value, name) = pair
                    addView(chipButton(name, { RingSettings.appLang(this@MainActivity) == value }) {
                            RingSettings.setAppLang(this@MainActivity, value)
                            AppLocale.refresh(this@MainActivity)
                            hapticIfEnabled()
                            recreate()
                        }, LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                    ).apply { if (idx > 0) marginStart = dp(8) })
                }
            })
            card.addView(body(getString(R.string.lang_hint)).apply {
                textSize = 11f
                alpha = 0.8f
                setPadding(0, dp(6), 0, 0)
            })
            card.addView(Button(this).apply {
                text = getString(R.string.about_title)
                setOnClickListener {
                    startActivity(Intent(this@MainActivity, AboutActivity::class.java))
                }
            })
            // F106: What's new — disponible siempre desde Información
            card.addView(Button(this).apply {
                text = getString(R.string.whats_new_btn)
                setOnClickListener { showWhatsNew() }
            })
            // F20: ayuda y reporte de problemas (sin telemetría: solo portapapeles)
            card.addView(Button(this).apply {
                text = getString(R.string.info_report_btn)
                setOnClickListener { ReportInfo.copyToClipboard(this@MainActivity) }
            })
            card.addView(Button(this).apply {
                text = getString(R.string.info_guide_btn)
                setOnClickListener {
                    startActivity(Intent(this@MainActivity, OnboardingActivity::class.java))
                }
            })
        })

        // F127: apoyo del proyecto (Ko-fi) — sección propia en Información,
        // además de la tarjeta de «Acerca de». Es un enlace normal al
        // navegador externo: la app NO necesita el permiso INTERNET (REQ-007).
        content.addView(section(getString(R.string.about_support_title), "bolt_center") { card ->
            card.addView(body(getString(R.string.about_support_body)))
            card.addView(label(getString(R.string.about_support_amounts)).apply {
                setPadding(0, dp(10), 0, dp(2))
            })
            card.addView(Button(this).apply {
                text = getString(R.string.about_support_btn)
                setOnClickListener {
                    val ok = runCatching {
                        startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                android.net.Uri.parse(AboutActivity.KOFI_URL)
                            )
                        )
                    }.isSuccess
                    android.util.Log.d("AuroraDbg", "F127 ko-fi desde Información open=$ok")
                    if (!ok) {
                        Toast.makeText(
                            this@MainActivity,
                            getString(R.string.about_support_err),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            })
            // F128: logo EMJ Apps + agradecimiento (el de «Acerca de» ya lo
            // tiene arriba en «Creado por EMJ Apps»; aquí es la sección propia)
            card.addView(body(getString(R.string.about_support_thanks)).apply {
                setPadding(0, dp(14), 0, dp(6))
            })
            card.addView(ImageView(this).apply {
                setImageResource(R.drawable.emj_apps_footer)
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = getString(R.string.about_logo_desc)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(110)
                ).apply { gravity = Gravity.CENTER_HORIZONTAL }
            })
        })


        // SECCIÓN: Temporizador y brújula (F107) — antes el temporizador
        // estaba escondido en «De un vistazo» y la duración de la brújula en
        // «Comportamiento»; ahora están juntos a2 clics (Acciones → aquí).
        content.addView(section(getString(R.string.sec_timer_compass), "timer") { card ->
            card.addView(body(getString(R.string.timer_add_hint)))
            card.addView(label(getString(R.string.timer_label)))
            card.addView(body(getString(R.string.timer_desc)))
            val durButtons = mutableListOf<Button>()
            fun refreshDurButtons() {
                val sel = RingSettings.countdownMinutes(this@MainActivity)
                durButtons.forEachIndexed { idx, btn ->
                    val mins = listOf(1, 5, 10, 15)[idx]
                    val on = sel == mins
                    btn.background = roundedBg(if (on) UiAccent.get(this) else Color.rgb(45, 55, 70))
                    btn.setTextColor(if (on) Color.BLACK else Color.WHITE)
                }
            }
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                listOf(1, 5, 10, 15).forEachIndexed { idx, mins ->
                    val btn = Button(this@MainActivity).apply { text = "${mins} min" }
                    btn.setOnClickListener {
                        RingSettings.setCountdownMinutes(this@MainActivity, mins)
                        refreshDurButtons()
                    }
                    durButtons.add(btn)
                    addView(btn, LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                    ).apply { if (idx > 0) marginStart = dp(8) })
                }
            })
            refreshDurButtons()
            card.addView(Button(this).apply {
                text = getString(R.string.countdown_start_btn)
                setOnClickListener {
                    RingEvents.onQuickCountdown?.invoke()
                    Toast.makeText(this@MainActivity, getString(R.string.countdown_started_toast), Toast.LENGTH_SHORT).show()
                }
            })

            // F61b: duración de la brújula en pantalla (antes fija en 6 s)
            card.addView(label(getString(R.string.compass_duration_label)))
            card.addView(body(getString(R.string.compass_duration_desc)))
            val compassDurButtons = mutableListOf<Button>()
            fun refreshCompassDur() {
                val sel = RingSettings.compassDurationMs(this@MainActivity) / 1000L
                compassDurButtons.forEachIndexed { idx, btn ->
                    val secs = listOf(6, 8, 10, 15)[idx]
                    val on = sel == secs.toLong()
                    btn.background = roundedBg(if (on) UiAccent.get(this) else Color.rgb(45, 55, 70))
                    btn.setTextColor(if (on) Color.BLACK else Color.WHITE)
                }
            }
            card.addView(LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                listOf(6, 8, 10, 15).forEachIndexed { idx, secs ->
                    val btn = Button(this@MainActivity).apply { text = "${secs} s" }
                    btn.setOnClickListener {
                        RingSettings.setCompassDurationS(this@MainActivity, secs)
                        refreshCompassDur()
                    }
                    compassDurButtons.add(btn)
                    addView(btn, LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                    ).apply { if (idx > 0) marginStart = dp(8) })
                }
            })
            refreshCompassDur()
        })

        // ---------- R3: Barra de estado (Shizuku) — categoría nueva del hub ----------
        content.addView(section(getString(R.string.cat_statusbar), "charging", showTitle = false) { card ->
            // Aviso legal — Shizuku es una app de terceros, opcional y sin
            // permisos nuevos para Aurora (texto en ES/EN en strings).
            card.addView(body(getString(R.string.sb_disclaimer)).apply {
                textSize = 11.5f
                alpha = 0.85f
            })

            // Estado de Shizuku + su botón (instalar / autorizar / comprobar)
            val estadoTxt = TextView(this).apply {
                textSize = 13.5f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(RingTheme.TEXT_PRIMARY)
                setPadding(0, dp(12), 0, dp(2))
            }
            val btnShizuku = Button(this)
            fun refreshShizuku() {
                when (StatusBarHide.estado(this@MainActivity)) {
                    StatusBarHide.Estado.NO_INSTALADO -> {
                        estadoTxt.text = getString(R.string.sb_state_not_installed)
                        estadoTxt.setTextColor(RingTheme.TEXT_SECONDARY)
                        btnShizuku.text = getString(R.string.sb_install_btn)
                        btnShizuku.setOnClickListener { StatusBarHide.abrirTienda(this@MainActivity) }
                    }
                    StatusBarHide.Estado.SIN_AUTORIZAR -> {
                        estadoTxt.text = getString(R.string.sb_state_unauthorized)
                        estadoTxt.setTextColor(Color.rgb(245, 158, 11))
                        btnShizuku.text = getString(R.string.sb_authorize_btn)
                        btnShizuku.setOnClickListener { StatusBarHide.pedirPermiso() }
                    }
                    StatusBarHide.Estado.LISTO -> {
                        estadoTxt.text = getString(R.string.sb_state_ready)
                        estadoTxt.setTextColor(Color.rgb(74, 222, 128))
                        btnShizuku.text = getString(R.string.sb_recheck_btn)
                        btnShizuku.setOnClickListener { refreshShizuku() }
                    }
                }
            }
            refreshShizuku()
            refreshShizukuUi = { refreshShizuku() }
            StatusBarHide.diagnosticar(this@MainActivity)   // R3: log de estado
            card.addView(estadoTxt)
            card.addView(btnShizuku)

            // Switches — aplican al instante (o avisan si Shizuku no está listo)
            card.addView(toggleRow(
                getString(R.string.sb_hide_icons),
                getString(R.string.sb_hide_icons_desc),
                { RingSettings.sbHideIcons(this) }
            ) { on ->
                RingSettings.setSbHideIcons(this, on)
                aplicarSb()
            })
            card.addView(toggleRow(
                getString(R.string.sb_hide_clock),
                getString(R.string.sb_hide_clock_desc),
                { RingSettings.sbHideClock(this) }
            ) { on ->
                RingSettings.setSbHideClock(this, on)
                aplicarSb()
            })

            // Acciones manuales
            card.addView(Button(this).apply {
                text = getString(R.string.sb_apply_btn)
                setOnClickListener {
                    StatusBarHide.aplicarAsync(
                        RingSettings.sbHideClock(this@MainActivity),
                        RingSettings.sbHideIcons(this@MainActivity)
                    ) { ok ->
                        Toast.makeText(
                            this@MainActivity,
                            if (ok) R.string.sb_applied else R.string.sb_failed,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            })
            card.addView(Button(this).apply {
                text = getString(R.string.sb_restore_btn)
                setOnClickListener {
                    RingSettings.setSbHideClock(this@MainActivity, false)
                    RingSettings.setSbHideIcons(this@MainActivity, false)
                    refreshStates()
                    StatusBarHide.restaurarAsync { ok ->
                        Toast.makeText(
                            this@MainActivity,
                            if (ok) R.string.sb_restored else R.string.sb_failed,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            })

            // Guía paso a paso + qué pasa al reiniciar
            card.addView(label(getString(R.string.sb_guide_title)).apply {
                setPadding(0, dp(14), 0, 0)
            })
            card.addView(body(getString(R.string.sb_guide)))
            card.addView(body(getString(R.string.sb_reboot)).apply {
                alpha = 0.9f
                setPadding(0, dp(8), 0, 0)
            })
        })

        // F36: índice del buscador + preview inicial
        buildSearchIndex()

        // F62/F107: navegación por categorías → submenús (índices de sectionRegs:
        // 0 Apariencia · 1 Animaciones · 2 Escenas · 3 Comportamiento ·
        // 4 De un vistazo · 5 Permisos · 6 Posición y control · 7 Información ·
        // 8 Temporizador y brújula (nueva, dentro de Acciones))
        // F114:7 categorías (reorganización) — los índices son el ORDEN de
        // registro de las secciones (sectionRegs):
        //   0 Personalizar ·1 Animaciones ·2 Escenas ·3 Mensajes ·
        //   4 Comportamiento ·5 De un vistazo ·6 Permisos ·7 Posición y
        //   control ·8 Información ·9 Temporizador y brújula
        // R3: 10 Barra de estado (nueva categoría del hub, Shizuku)
        categorySections = listOf(
            listOf(0, 2),      // Apariencia: Personalizar + Escenas
            listOf(1),         // Animaciones
            listOf(3),         // Mensajes
            listOf(5, 10),     // Vistazo: vistazo + temporizador/brújula
            listOf(4, 7),      // Ring: mostrar/ocultar + posición/gestos
            listOf(6),         // Permisos
            listOf(11),        // R3: Barra de estado (Shizuku)
            listOf(8, 9)       // Información: info + apoyo (Ko-fi) - SIEMPRE la última
        )
        showHub()
        refreshPreview()

        // F36: cabecera pegajosa mini — la cabecera grande va DENTRO del scroll
        // (se va al bajar) y la mini-barra aparece arriba solo tras bajar.
        val stickyBar = TextView(this).apply {
            stickyBarView = this
            text = "✦ " + getString(R.string.app_name) + "  ·  v" + versionName()
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(UiAccent.get(this))
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(10, 14, 20))
            // Aire bajo la barra de estado (la app dibuja a pantalla completa)
            setPadding(dp(12), dp(34), dp(12), dp(10))
            visibility = View.GONE
        }
        root.addView(content)
        var stickyShown = false
        val scroll = ScrollView(this).apply {
            scrollView = this
            setBackgroundColor(Color.BLACK)
            addView(root)
            setOnScrollChangeListener { _, _, scrollY, _, _ ->
                // F37 (fix scroll): la mini-barra es OVERLAY sobre el scroll
                // (FrameLayout), nunca cambia el tamaño del ScrollView — con
                // el LinearLayout anterior, al aparecer la barra el viewport
                // cambiaba de altura y el scroll saltaba al principio.
                val show = scrollY > dp(320)
                if (show != stickyShown) {
                    stickyShown = show
                    if (show) {
                        stickyBar.visibility = View.VISIBLE
                        stickyBar.alpha = 0f
                        stickyBar.animate().alpha(1f).setDuration(160).start()
                    } else {
                        stickyBar.animate().alpha(0f).setDuration(120)
                            .withEndAction { stickyBar.visibility = View.GONE }
                            .start()
                    }
                }
            }
        }
        val outer = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(scroll, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            ))
            addView(stickyBar, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            ))
        }
        setContentView(outer)
        registerBackCallback()   // F62: back predictivo → volver al hub

        // F106/R2: What's new — aviso único la primera vez que se abre una
        // versión nueva. En instalación limpia NO se marca aquí: se muestra
        // DESPUÉS del vídeo de bienvenida (al terminar el onboarding, en
        // onResume) — así «lo nuevo» sale tras el vídeo, no antes.
        val ver = versionName()
        if (RingSettings.onboardingDone(this) && RingSettings.lastSeenVersion(this) != ver) {
            RingSettings.setLastSeenVersion(this, ver)
            root.post { showWhatsNew() }
        }
    }

    /** R3: aplica los flags de la barra de estado según los switches. */
    private fun aplicarSb() {
        StatusBarHide.aplicarAsync(
            RingSettings.sbHideClock(this), RingSettings.sbHideIcons(this)
        ) { ok ->
            if (!ok) Toast.makeText(this, R.string.sb_failed, Toast.LENGTH_SHORT).show()
        }
    }

    /** F106: diálogo «Novedades» — el mismo desde el aviso automático y desde Información. */
    private fun showWhatsNew() {
        if (isFinishing || isDestroyed) return
        runCatching {
            android.app.AlertDialog.Builder(this)
                .setTitle(getString(R.string.whats_new_title, versionName()))
                .setMessage(getString(R.string.whats_new_body))
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }

    override fun onPause() {
        super.onPause()
        // F62: al salir (o abrir otro activity) la demo se cancela y los
        // extras de la vista previa se plegan al instante
        cancelPreviewDemo()
        window.decorView.removeCallbacks(chipSyncTicker)
        previewRing?.previewResetExtras()
        syncPreviewChips()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (currentCat != -1) {
            showHub()   // F62: «Atrás» en un submenú vuelve a las categorías
            return
        }
        @Suppress("DEPRECATION")
        super.onBackPressed()
    }

    /** F62: con targetSdk 35+ el back es «predictivo» y ya no pasa por
     *  onBackPressed — se registra el callback para navegar al hub. */
    private fun registerBackCallback() {
        if (Build.VERSION.SDK_INT < 33) return
        // prioridad 0 = PRIORITY_DEFAULT (por delante de la navegación del sistema)
        onBackInvokedDispatcher.registerOnBackInvokedCallback(0) {
            if (currentCat != -1) showHub() else finish()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStates()
        refreshShizukuUi?.invoke()   // R3: relee el estado de Shizuku (volvió del diálogo)
        refreshPreview()   // F36: la vista previa sigue al estado actual
        syncPreviewChips() // F62
        window.decorView.removeCallbacks(chipSyncTicker)
        window.decorView.postDelayed(chipSyncTicker, 1000L)
        // F50: si Material You está activo, re-resolver por si cambió el wallpaper
        if (RingSettings.themeId(this) == "material") {
            RingTheme.materialTheme(this)?.let {
                RingTheme.useTheme(it)
                refreshPreview()
            }
        }
        // F123 (A4): los widgets se refrescan SIEMPRE al abrir la app (barato:
        // solo redibuja los colocados), no solo con el tema Material.
        runCatching { WidgetCommon.updateAll(this) }
        // F13: arranque automático si el ring no está activo
        if (RingSettings.autoStartEnabled(this) &&
            !RingOverlayService.isRunning &&
            Settings.canDrawOverlays(this)
        ) {
            RingOverlayService.start(this)
            refreshStates()
        }
        // F42 (QA Xiaomi): el servicio arranca en un turno posterior del hilo
        // principal; sin este refresco, «Ring: detenido» quedaba pegado aunque
        // el ring estuviera visible. Se repite el refresco a los 700 ms.
        window.decorView.postDelayed({ refreshStates() }, 700)
        // F15: asegurar que el ring esté visible al abrir la app
        RingEvents.onEnsureVisible?.invoke()
        // R2: «Novedades» DESPUÉS del vídeo de bienvenida — al volver del
        // onboarding (vídeo + tour) queda pendiente la versión nueva y aquí
        // se muestra; si ya se vio, lastSeenVersion coincide y no se repite.
        val vAhora = versionName()
        if (RingSettings.onboardingDone(this) && RingSettings.lastSeenVersion(this) != vAhora) {
            RingSettings.setLastSeenVersion(this, vAhora)
            window.decorView.postDelayed({ showWhatsNew() }, 400)
        }
    }

    // ---------- UI Aurora ----------

    /**
     * F36: sección con icono, título de acento y tarjeta con degradado
     * vertical sutil + borde del color del tema (alfa bajo). Se registra
     * para el buscador de ajustes.
     */
    private fun section(
        title: String,
        icon: String,
        showTitle: Boolean = true,   // F114: false cuando repite la categoría
        build: (LinearLayout) -> Unit
    ): LinearLayout {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(18), 0, 0)
        }
        // F72: icono vectorial del paquete + título (antes emoji en el texto)
        if (showTitle) {
            val titleRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(4), 0, 0, dp(8))
            }
            titleRow.addView(menuIcon(icon, 18).apply {
                layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(8) }
            })
            val titleView = TextView(this).apply {
                text = title
                textSize = 15f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(UiAccent.get(this@MainActivity))
                letterSpacing = 0.05f
            }
            accentTextViews.add(titleView)
            titleRow.addView(titleView)
            wrap.addView(titleRow)
        }
        val accent = UiAccent.get(this)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.rgb(21, 27, 37), Color.rgb(13, 17, 23))
            ).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(
                    dp(1),
                    Color.argb(70, Color.red(accent), Color.green(accent), Color.blue(accent))
                )
            }
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }
        build(card)
        wrap.addView(card)
        sectionRegs.add(SectionReg(wrap, card, title))
        return wrap
    }

    // ---------- F62: navegación categorías → submenús ----------

    /** Tarjeta de categoría del hub: icono en pastilla de acento + título + chevron. */
    private fun hubCard(icon: String, title: String, sub: String, onClick: () -> Unit): View {
        val accent = UiAccent.get(this)
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.rgb(21, 27, 37), Color.rgb(13, 17, 23))
            ).apply {
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.argb(70, Color.red(accent), Color.green(accent), Color.blue(accent)))
            }
            setPadding(dp(14), dp(13), dp(16), dp(13))
            setOnClickListener { hapticIfEnabled(); onClick() }
            // F72: icono vectorial del paquete elegido (antes emoji) en disco
            addView(menuIcon(icon, 24).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(48, Color.red(accent), Color.green(accent), Color.blue(accent)))
                }
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
            })
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ).apply { marginStart = dp(14); marginEnd = dp(10) }
                addView(TextView(this@MainActivity).apply {
                    text = title
                    textSize = 15f
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(RingTheme.TEXT_PRIMARY)
                })
                addView(TextView(this@MainActivity).apply {
                    text = sub
                    textSize = 11.5f
                    setTextColor(RingTheme.TEXT_SECONDARY)
                    setPadding(0, dp(2), 0, 0)
                })
            })
            addView(TextView(this@MainActivity).apply {
                text = "›"
                textSize = 26f
                setTextColor(RingTheme.TEXT_SECONDARY)
            })
        }
    }

    /** Abre el submenú de una categoría (índice en catTitleRes/categorySections). */
    private fun showCategory(index: Int) {
        if (index !in categorySections.indices) return
        currentCat = index
        backTitle?.text = getString(catTitleRes[index])
        backRow?.visibility = View.VISIBLE
        hubWrap?.visibility = View.GONE
        searchFieldView?.text?.clear()
        searchFieldView?.visibility = View.GONE
        noResultsView?.visibility = View.GONE
        for ((view, _, _) in searchUnits) view.visibility = View.VISIBLE
        val show = categorySections[index].toSet()
        sectionRegs.forEachIndexed { i, sec ->
            sec.wrap.visibility = if (i in show) View.VISIBLE else View.GONE
        }
        // La vista previa solo donde aporta (Apariencia, Animaciones y —F107—
        // Acciones, para ver los chips de tiempo y la brújula en vivo)
        previewWrap?.visibility =
            if (index == 0 || index == 1) View.VISIBLE else View.GONE
        scrollView?.scrollTo(0, 0)
    }

    /** Vuelve a la pantalla de categorías. */
    private fun showHub() {
        currentCat = -1
        backRow?.visibility = View.GONE
        hubWrap?.visibility = View.VISIBLE
        previewWrap?.visibility = View.VISIBLE
        searchFieldView?.visibility = View.VISIBLE
        val q = searchFieldView?.text?.toString().orEmpty()
        if (q.isBlank()) {
            for ((view, _, _) in searchUnits) view.visibility = View.VISIBLE
            for (sec in sectionRegs) sec.wrap.visibility = View.GONE
            noResultsView?.visibility = View.GONE
        } else {
            applySearch(q)
        }
        scrollView?.scrollTo(0, 0)
    }

    // ---------- F62: chips y demo de la vista previa ----------

    private fun syncPreviewChips() {
        // F62: solo se repinta el chip si su estado CAMBIÓ — re-estilar cada
        // segundo dejaba la UI en invalidación continua (uiautomator: «could
        // not get idle state») sin ninguna razón.
        previewChips.forEach { (btn, sel) ->
            val s = sel()
            if (btn.tag != s) {
                btn.tag = s
                styleChip(btn, s)
            }
        }
    }

    private fun togglePreviewMedia() {
        val rv = previewRing ?: return
        if (rv.mediaActive) rv.hideMediaRing() else rv.showMediaRing()
        syncPreviewChips()
        hapticIfEnabled()
    }

    private fun togglePreviewSkip() {
        val rv = previewRing ?: return
        if (rv.previewSkipRevealed()) {
            rv.previewHideSkip()
        } else {
            if (!rv.mediaActive) rv.showMediaRing(animated = false)
            rv.previewShowSkip()
        }
        syncPreviewChips()
        hapticIfEnabled()
    }

    private fun togglePreviewCompass() {
        val rv = previewRing ?: return
        if (rv.previewCompassActive()) rv.hideCompass()
        else rv.showCompass(RingSettings.compassDurationMs(this))
        syncPreviewChips()
        hapticIfEnabled()
    }

    private fun togglePreviewQuick() {
        val rv = previewRing ?: return
        if (rv.previewQuickActive()) rv.hideQuickActionsDots()
        else rv.showQuickActionsDots()
        syncPreviewChips()
        hapticIfEnabled()
    }

    /** F62: demo completa — ring → música → saltos → brújula → acciones → cascada → reset. */
    /**
     * F62/F116 — Demo completo POR FASES: cada fase muestra UNA sola cosa
     * y se retira antes de la siguiente (antes salía todo apilado — música +
     * brújula + acciones a la vez — y quedaba recargado). Secuencia:
     * música → brújula → acciones rápidas (N burbujas + emojis) →
     * vistazo de PASOS → vistazo de ALMACENAMIENTO → pliegue (F113).
     */
    private fun runPreviewDemo() {
        val rv = previewRing ?: return
        cancelPreviewDemo()
        rv.previewResetExtras()
        syncPreviewChips()
        hapticIfEnabled()
        fun at(delayMs: Long, block: () -> Unit) {
            val r = Runnable { block() }
            previewDemoRunnables.add(r)
            window.decorView.postDelayed(r, delayMs)
        }

        // Fase1: música (anillo de media + puntos de salto) → se retira
        at(200) { rv.showMediaRing(); syncPreviewChips() }
        at(1400) { rv.previewShowSkip(); syncPreviewChips() }
        at(2800) { rv.hideMediaRing(animated = true); syncPreviewChips() }

        // Fase2: brújula (sola) → se retira
        at(3300) { rv.showCompass(RingSettings.compassDurationMs(this)); syncPreviewChips() }
        at(5600) { rv.hideCompass(animated = true); syncPreviewChips() }

        // Fase3: acciones rápidas (N burbujas + emojis) → pliegue de una
        at(6100) { rv.showQuickActionsDots(); syncPreviewChips() }
        at(8000) { rv.previewCascade(1); syncPreviewChips() }
        at(9200) { rv.hideQuickActionsDots(animated = true); syncPreviewChips() }

        // Fase4: vistazo de PASOS (F109)
        at(9700) {
            rv.showGlance("steps", "7.432/10.000", 2400L, 0.743f)
            syncPreviewChips()
        }

        // Fase5: vistazo de ALMACENAMIENTO + RAM (F110) — encadena sin
        // parpadeo (showGlance cancela el revert del anterior)
        at(12000) {
            rv.showGlance("storage", "62% · RAM 48%", 2400L)
            syncPreviewChips()
        }

        // Fase6: finale — pliegue de salida (F113) y regreso
        at(14600) {
            rv.setRingVisible(false, animated = true) {
                rv.setRingVisible(true, animated = true)
                syncPreviewChips()
            }
            syncPreviewChips()
        }
        at(16800) { syncPreviewChips() }
    }

    private fun cancelPreviewDemo() {
        previewDemoRunnables.forEach { window.decorView.removeCallbacks(it) }
        previewDemoRunnables.clear()
    }

    /** F36: subtítulo divisor dentro de una tarjeta fusionada (Personalizar, Posición y control). */
    private fun dividerLabel(text: String) = TextView(this).apply {
        this.text = text.uppercase()
        textSize = 11f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(UiAccent.get(this))
        letterSpacing = 0.12f
        setPadding(0, dp(18), 0, dp(6))
    }.also { accentTextViews.add(it) }

    private fun roundedBg(color: Int, radiusDp: Int = 12): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
        }

    /** F36: tiñe un chip/botón según esté seleccionado (acento) o no (oscuro). */
    private fun styleChip(btn: Button, selected: Boolean) {
        val accent = UiAccent.get(this)
        btn.background = roundedBg(if (selected) accent else Color.rgb(38, 48, 62))
        btn.setTextColor(if (selected) Color.BLACK else Color.WHITE)
        btn.setPadding(dp(8), dp(4), dp(8), dp(4))
        // F72: el icono del chip sigue el color del texto
        btn.compoundDrawableTintList = ColorStateList.valueOf(btn.currentTextColor)
    }

    // ---------- F72: paquete de iconos del menú ----------

    /** Icono vectorial del menú (se registra para cambiar de paquete en vivo). */
    private fun menuIcon(name: String, sizeDp: Int = 24): ImageView {
        val v = ImageView(this)
        v.setImageResource(MenuIcons.res(this, name))
        v.scaleType = ImageView.ScaleType.CENTER
        v.layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        v.imageTintList = ColorStateList.valueOf(UiAccent.get(this))
        menuIconViews.add(v to name)
        return v
    }

    /** Icono a la izquierda del texto de un botón (chips, replay, demo…). */
    private fun setCompoundIcon(btn: Button, name: String) {
        btn.setCompoundDrawablesRelativeWithIntrinsicBounds(
            MenuIcons.res(this, name), 0, 0, 0
        )
        btn.compoundDrawableTintList = ColorStateList.valueOf(btn.currentTextColor)
        if (!compoundIconButtons.any { it.first === btn }) compoundIconButtons.add(btn to name)
    }

    /** F72: re-aplica el paquete activo y el tinte a todos los iconos del menú. */
    private fun refreshMenuIcons() {
        val accent = ColorStateList.valueOf(UiAccent.get(this))
        for ((v, name) in menuIconViews) {
            v.setImageResource(MenuIcons.res(this, name))
            v.imageTintList = accent
        }
        for ((b, name) in compoundIconButtons) setCompoundIcon(b, name)
    }

    /**
     * F80: botón con el estilo del kit Aurora (Sets4-6): primary (degradado
     * cian, texto negro), secondary (navy + borde cian) o ghost (casi negro).
     * Los selectores del kit ya traen estados pressed/disabled.
     */
    private fun styleKitButton(btn: Button, kind: String) {
        btn.setBackgroundResource(
            when (kind) {
                "primary" -> R.drawable.aurora_button_primary
                "ghost" -> R.drawable.aurora_button_ghost
                else -> R.drawable.aurora_button_secondary
            }
        )
        btn.setTextColor(if (kind == "primary") Color.BLACK else Color.WHITE)
        btn.setPadding(dp(14), dp(10), dp(14), dp(10))
    }

    /** F72: definición de un chip de la vista previa (icono + texto + estado). */
    private class ChipDef(
        val icon: String,
        val text: String,
        val selected: () -> Boolean,
        val action: () -> Unit,
    )

    /** F36: botón-chip con estado seleccionado que se refresca en [refreshStates]. */
    private fun chipButton(text: String, selected: () -> Boolean, onClick: () -> Unit): Button {
        val btn = Button(this).apply {
            this.text = text
            textSize = 12f
            minHeight = 0
            minimumHeight = 0
            setOnClickListener { onClick() }
        }
        styleChip(btn, selected())
        chipProviders.add(btn to selected)
        return btn
    }

    /** F37: bolita ovalada de muestra de color para las píldoras de tema. */
    private fun colorDot(color: Int, sizeDp: Int = 11): View = View(this).apply {
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
            setSize(dp(sizeDp), dp(sizeDp))
        }
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
    }

    /** F37: pinta una píldora de tema según esté seleccionada o no. */
    private fun styleThemeChip(pill: LinearLayout, nameView: TextView, th: RingThemeData, selected: Boolean) {
        val accent = th.accent
        pill.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(20).toFloat()
            if (selected) {
                setColor(Color.argb(52, Color.red(accent), Color.green(accent), Color.blue(accent)))
                setStroke(dp(2), accent)
            } else {
                setColor(Color.rgb(29, 39, 53))
                setStroke(dp(1), Color.argb(46, 255, 255, 255))
            }
        }
        nameView.setTextColor(if (selected) Color.WHITE else Color.rgb(203, 213, 225))
        nameView.setTypeface(
            nameView.typeface,
            if (selected) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL
        )
    }

    /**
     * F37: píldora de tema — dos bolitas con los colores propios del tema
     * (acento + puntos) y su nombre. La seleccionada lleva borde grueso de
     * su color y fondo teñido; el resto, tarjeta oscura con borde fino.
     * Tocar aplica al instante y actualiza la vista previa.
     */
    /** F97: selector de tema para un tramo de hora (lista simple de los10 fijos). */
    private fun pickAutoThemeTramo(index: Int, tramoName: String, label: TextView) {
        val names = RingTheme.ALL.map { it.name }.toTypedArray()
        val current = RingSettings.autoThemeTramos(this)[index]
        val checked = RingTheme.ALL.indexOfFirst { it.id == current }
            .let { if (it < 0) 0 else it }
        android.app.AlertDialog.Builder(this)
            .setTitle(tramoName)
            .setSingleChoiceItems(names, checked) { dialog, which ->
                val th = RingTheme.ALL[which]
                RingSettings.setAutoThemeTramo(this, index, th.id)
                label.text = th.name
                label.setTextColor(th.accent)
                hapticIfEnabled()
                RingEvents.onSettingsChanged?.invoke()   // aplica ya si es el tramo activo
                dialog.dismiss()
            }
            .show()
    }

    /** F103: selector de tema para una ocasión (mismo patrón que F97). */
    private fun pickOccasionTheme(index: Int, occName: String, label: TextView) {
        val names = RingTheme.ALL.map { it.name }.toTypedArray()
        val current = RingSettings.occasions(this).getOrNull(index)?.themeId
            ?: RingTheme.AURORA.id
        val checked = RingTheme.ALL.indexOfFirst { it.id == current }
            .let { if (it < 0) 0 else it }
        android.app.AlertDialog.Builder(this)
            .setTitle(occName)
            .setSingleChoiceItems(names, checked) { dialog, which ->
                val th = RingTheme.ALL[which]
                val list = RingSettings.occasions(this).toMutableList()
                if (index in list.indices) {
                    list[index] = list[index].copy(themeId = th.id)
                    RingSettings.saveOccasions(this, list)
                }
                label.text = th.name
                label.setTextColor(th.accent)
                hapticIfEnabled()
                RingEvents.onSettingsChanged?.invoke()   // aplica ya si es hoy
                dialog.dismiss()
            }
            .show()
    }

    /** F103: añadir una ocasión — dos campos (fecha dd-MM y nombre). */
    private fun addOccasionDialog(onAdded: () -> Unit) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), 0)
        }
        val dateEdit = EditText(this).apply {
            hint = getString(R.string.occasion_date_hint)
            inputType = android.text.InputType.TYPE_CLASS_TEXT
            maxLines = 1
        }
        val nameEdit = EditText(this).apply {
            hint = getString(R.string.occasion_name_hint)
            inputType = android.text.InputType.TYPE_CLASS_TEXT
            maxLines = 1
        }
        box.addView(dateEdit)
        box.addView(nameEdit)
        android.app.AlertDialog.Builder(this)
            .setTitle(R.string.occasion_add)
            .setView(box)
            .setPositiveButton(android.R.string.ok) { dialog, _ ->
                val date = dateEdit.text.toString().trim().replace('.', '-')
                val name = nameEdit.text.toString().trim()
                if (!Regex("""\d{1,2}-\d{1,2}""").matches(date)) {
                    Toast.makeText(this, R.string.occasion_bad_date, Toast.LENGTH_SHORT).show()
                } else {
                    val parts = date.split("-")
                    val dd = parts[0].toIntOrNull() ?: 0
                    val mm = parts[1].toIntOrNull() ?: 0
                    if (dd !in 1..31 || mm !in 1..12) {
                        Toast.makeText(this, R.string.occasion_bad_date, Toast.LENGTH_SHORT).show()
                    } else {
                        val norm = "%02d-%02d".format(dd, mm)
                        val list = RingSettings.occasions(this).toMutableList()
                        if (list.any { it.dateMd == norm }) {
                            Toast.makeText(this, R.string.occasion_dup, Toast.LENGTH_SHORT).show()
                        } else {
                            list.add(
                                RingSettings.Occasion(
                                    norm, RingTheme.AURORA.id,
                                    name.ifEmpty { norm }
                                )
                            )
                            RingSettings.saveOccasions(this, list)
                            RingEvents.onSettingsChanged?.invoke()
                            onAdded()
                        }
                    }
                }
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel) { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun themeChip(th: RingThemeData): LinearLayout {
        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL or Gravity.CENTER_HORIZONTAL
            setPadding(dp(7), dp(8), dp(7), dp(8))
            isClickable = true
            isFocusable = true
        }
        pill.addView(colorDot(th.accent))
        pill.addView(colorDot(th.dotOn).apply {
            layoutParams = (layoutParams as LinearLayout.LayoutParams).apply { marginStart = -dp(4) }
        })
        val nameView = TextView(this).apply {
            text = th.name
            textSize = 10.5f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(5) }
        }
        pill.addView(nameView)
        styleThemeChip(pill, nameView, th, RingTheme.current.id == th.id)
        themeChipProviders.add(Triple(pill, nameView, th))
        pill.setOnClickListener {
            // F50: useTheme en vez de select: "material" no está en ALL y se
            // resuelve fuera (WallpaperColors); select() caería a Aurora.
            RingTheme.useTheme(th)
            RingSettings.setThemeId(this, th.id)
            RingEvents.onSettingsChanged?.invoke()
            hapticIfEnabled()
            refreshStates()
            refreshPreview()
        }
        return pill
    }

    /** F36: slider teñido con el acento del tema (antes salía rosa por defecto). */
    /**
     * F73: estilo Aurora del slider — track con gradiente cian→violeta del
     * set y thumb animado (disco con halo,18→22 dp al arrastrar). El
     * gradiente se re-tinta con el acento del tema en cada refresco.
     */
    private fun tintSeekBar(sb: SeekBar) {
        if (!seekBars.contains(sb)) {
            sb.splitTrack = false
            runCatching {
                sb.progressDrawable = ContextCompat.getDrawable(this, R.drawable.aurora_slider_track)
                sb.thumb = AuroraThumbDrawable(resources.displayMetrics.density)
            }
            seekBars.add(sb)
        }
        runCatching { sb.setAuroraAccent(UiAccent.get(this), Color.rgb(124, 58, 237)) }
    }

    /** F73: hace crecer el thumb del slider (18→22 dp,150 ms) mientras se arrastra. */
    private fun seekTouch(sb: SeekBar?, down: Boolean) {
        val d = sb?.thumb as? AuroraThumbDrawable ?: return
        ValueAnimator.ofFloat(d.t, if (down) 1f else 0f).apply {
            duration = 150
            interpolator = PathInterpolator(0.4f, 0f, 0.2f, 1f)
            addUpdateListener { d.t = it.animatedValue as Float }
        }.start()
    }

    /**
     * F36: fila con switch moderno (toda la fila es tocable). Sustituye a los
     * botones «Activar/Desactivar» en ajustes booleanos de la propia app.
     * Los permisos del sistema conservan [permRow] con su botón.
     */
    private fun toggleRow(
        name: String,
        desc: String,
        isOn: () -> Boolean,
        onToggle: (Boolean) -> Unit
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(10))
        }
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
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
        })
        row.addView(texts)
        // F73: switch Aurora del set (glow + animación200 ms, auto-dibujado)
        val sw = AuroraSwitch(this).apply {
            check(isOn(), animate = false)
            onCheckedChange = { checked ->
                if (!syncingSwitches) {
                    onToggle(checked)
                    refreshStates()
                }
            }
        }
        row.addView(sw, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(12) })
        row.setOnClickListener { sw.check(!sw.checked) }
        switchProviders.add(sw to isOn)
        return row
    }

    /** F36: aplica tema/tamaño/%/animación actuales a la vista previa y la deja visible. */
    private fun refreshPreview(replay: Boolean = false) {
        val ring = previewRing ?: return
        val density = resources.displayMetrics.density
        // Ampliada ×1.9 para que se aprecie el cambio de tamaño elegido.
        ring.ringSizePx = RingSettings.sizeDp(this) * 1.9f * density
        ring.glyphScaleFactor = RingSettings.glyphScale(this)
        ring.showBatteryPct = RingSettings.showBatteryPct(this)
        ring.dotsMode = RingSettings.dotsMode(this)   // F64/F65
        ring.pctTextSize = RingSettings.pctTextSize(this)   // F67
        ring.pctTextX = RingSettings.pctTextX(this)         // F85
        ring.pctTop = RingSettings.pctTop(this)   // F81
        ring.pctTextPos = RingSettings.pctTextPos(this)     // F67
        ring.animStyleId = RingSettings.animStyle(this)
        ring.animDurationMs = RingSettings.animDurationMs(this)
        val pct = when (previewMode) {
            1 -> 68
            2 -> 18
            else -> 68
        }
        val status = RingStatus(
            batteryPct = pct,
            charging = previewMode == 1,
            onWifi = previewMode != 2,
            networkLabel = if (previewMode == 2) "4G" else "•",
            signalLevel = if (previewMode == 2) 2 else 3,
        )
        previewSimButtons.forEachIndexed { i, b -> styleChip(b, i == previewMode) }
        previewLabel?.text = when (previewMode) {
            1 -> getString(R.string.preview_status_charging, RingTheme.current.name)
            2 -> getString(R.string.preview_status_low, RingTheme.current.name)
            else -> getString(R.string.preview_status_normal, RingTheme.current.name, pct)
        }
        if (replay) {
            ring.setRingVisible(false, true) { ring.setRingVisible(true, true) }
            ring.update(status)
        } else {
            ring.setRingVisible(true, false)
            ring.update(status)
        }
        syncPreviewChips()   // F62: los estados nuevos reflejan el estado real
    }

    /** F36: recoge los textos de una vista (visitando el árbol) para indexar el buscador. */
    private fun collectTexts(v: View, sb: StringBuilder) {
        when (v) {
            is TextView -> sb.append(v.text).append(' ')
            is EditText -> sb.append(v.hint).append(' ')
        }
        if (v is ViewGroup) for (i in 0 until v.childCount) collectTexts(v.getChildAt(i), sb)
    }

    /**
     * F36: indexa cada hijo directo de cada tarjeta con los textos visibles en
     * él (y el título de su sección). Los controles sin texto (sliders)
     * heredan las palabras del hermano anterior (su etiqueta).
     */
    private fun buildSearchIndex() {
        searchUnits.clear()
        for (sec in sectionRegs) {
            var lastWords = ""
            for (i in 0 until sec.card.childCount) {
                val child = sec.card.getChildAt(i)
                val sb = StringBuilder()
                collectTexts(child, sb)
                var words = sb.toString().trim()
                if (words.isEmpty()) words = lastWords else lastWords = words
                val keywords = normalize(sec.title + " " + words)
                searchUnits.add(Triple(child, keywords, sec.wrap))
            }
        }
    }

    /** F36: filtra secciones/filas por texto (sin acentos ni mayúsculas). */
    private fun applySearch(raw: String) {
        val q = normalize(raw.trim())
        if (q.isEmpty()) {
            for ((view, _, _) in searchUnits) view.visibility = View.VISIBLE
            if (currentCat == -1) {
                // F62: en el hub, sin búsqueda las secciones quedan ocultas
                hubWrap?.visibility = View.VISIBLE
                for (sec in sectionRegs) sec.wrap.visibility = View.GONE
            } else {
                // F62: al volver del submenú se re-aplica solo su categoría
                hubWrap?.visibility = View.GONE
                val show = categorySections.getOrNull(currentCat).orEmpty().toSet()
                sectionRegs.forEachIndexed { i, sec ->
                    sec.wrap.visibility = if (i in show) View.VISIBLE else View.GONE
                }
            }
            noResultsView?.visibility = View.GONE
            return
        }
        // F62: la búsqueda vive en el hub (oculta las tarjetas de categoría)
        hubWrap?.visibility = View.GONE
        val visibleSections = mutableSetOf<LinearLayout>()
        for ((view, keywords, wrap) in searchUnits) {
            val show = q.split(Regex("\\s+")).all { keywords.contains(it) }
            view.visibility = if (show) View.VISIBLE else View.GONE
            if (show) visibleSections.add(wrap)
        }
        for (sec in sectionRegs) {
            sec.wrap.visibility =
                if (visibleSections.contains(sec.wrap)) View.VISIBLE else View.GONE
        }
        noResultsView?.visibility =
            if (visibleSections.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun label(text: String) = TextView(this).apply {
        this.text = text
        textSize = 13f
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(RingTheme.TEXT_PRIMARY)
    }

    private fun body(text: String) = TextView(this).apply {
        this.text = text
        textSize = 12f
        setTextColor(RingTheme.TEXT_SECONDARY)
    }

    private fun versionName(): String = runCatching {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "0.1.0"
    }.getOrDefault("0.1.0")

    private fun fmtMin(min: Int): String = "%02d:%02d".format(min / 60, min % 60)

    private fun hapticIfEnabled() {
        if (!RingSettings.hapticsEnabled(this)) return
        runCatching {
            if (Build.VERSION.SDK_INT >= 31) {
                val vm = getSystemService(android.os.VibratorManager::class.java)
                vm.defaultVibrator.vibrate(
                    android.os.VibrationEffect.createOneShot(18, 90)
                )
            }
        }
    }

    private fun permRow(
        name: String,
        desc: String,
        isGranted: () -> Boolean,
        onAction: () -> Unit,
        actionLabel: String? = null,
        grantedText: String? = null,
        missingText: String? = null
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10), 0, dp(4))
        }
        row.addView(TextView(this).apply {
            text = name
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(RingTheme.TEXT_PRIMARY)
        })
        row.addView(TextView(this).apply {
            text = desc
            textSize = 11f
            setTextColor(RingTheme.TEXT_SECONDARY)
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
            text = actionLabel ?: when (name) {
                getString(R.string.perm_overlay),
                getString(R.string.perm_listener) -> getString(R.string.btn_open_settings)
                else -> getString(R.string.btn_grant)
            }
            setOnClickListener {
                onAction()
                refreshStates()
            }
        }
        row.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            // F16c: el estado ocupa el ancho restante (peso 1) para que el
            // botón mantenga su tamaño natural y nunca se aplaste en vertical.
            addView(state, LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ))
            addView(action, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(16) })
        })
        return row
    }

    private fun refreshStates() {
        for ((view, provider) in stateProviders) {
            view.text = provider()
        }
        // F36/F73: switches siguen a la fuente de verdad (RingSettings)
        syncingSwitches = true
        for ((sw, provider) in switchProviders) {
            val on = provider()
            if (sw.checked != on) sw.check(on, animate = false)
        }
        syncingSwitches = false
        for ((btn, provider) in chipProviders) styleChip(btn, provider())
        for ((pill, nameView, th) in themeChipProviders) {
            styleThemeChip(pill, nameView, th, RingTheme.current.id == th.id)
        }
        headerVersionView?.setTextColor(UiAccent.get(this))
        stickyBarView?.setTextColor(UiAccent.get(this))
        for (v in accentTextViews) v.setTextColor(UiAccent.get(this))
        // F72: los iconos del menú siguen el acento del tema
        val accTint = ColorStateList.valueOf(UiAccent.get(this))
        for ((v, _) in menuIconViews) v.imageTintList = accTint
        for (sb in seekBars) tintSeekBar(sb)
    }

    // ---------- Permisos ----------

    private fun notificationPermissionGranted(): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun phonePermissionGranted(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED

    private fun listenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(
            contentResolver, "enabled_notification_listeners"
        ) ?: return false
        val component = ComponentName(this, AuroraNotificationListener::class.java).flattenToString()
        return flat.contains(component)
    }

    /** F11: el servicio de detección de apps está habilitado. */
    private fun accessibilityEnabled(): Boolean {
        val flat = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val component = ComponentName(this, ForegroundAppService::class.java).flattenToString()
        return flat.contains(component)
    }

    private fun requestRuntimePermissions() {
        val needed = mutableListOf<String>()
        if (!notificationPermissionGranted()) needed.add(Manifest.permission.POST_NOTIFICATIONS)
        if (!phonePermissionGranted()) needed.add(Manifest.permission.READ_PHONE_STATE)
        if (needed.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, needed.toTypedArray(), 1)
        }
    }

    /** F50: creador de temas — dos tonos (acento y luz) + saturación, con vista previa. */
    private fun showThemeCreator() {        var hueA = 160f
        var hueG = 260f
        var sat = 72f

        val dotA = View(this)
        val dotG = View(this)
        fun dot(color: Int) = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
            setSize(dp(26), dp(26))
        }
        fun refreshDots() {
            val t = RingTheme.customFromHues(hueA, hueG, sat / 100f)
            dotA.background = dot(t.accent)
            dotG.background = dot(
                Color.rgb(Color.red(t.glow), Color.green(t.glow), Color.blue(t.glow))
            )
        }

        fun slider(label: String, max: Int, value: Int, onChange: (Int) -> Unit): LinearLayout =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(8), 0, 0)
                addView(TextView(this@MainActivity).apply {
                    text = label
                    textSize = 12f
                    setTextColor(RingTheme.TEXT_SECONDARY)
                })
                addView(SeekBar(this@MainActivity).apply {
                    tintSeekBar(this)
                    this.max = max
                    progress = value
                    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                            if (!fromUser) return
                            onChange(p)
                            refreshDots()
                        }
                        override fun onStartTrackingTouch(sb: SeekBar?) { seekTouch(sb, true) }
                        override fun onStopTrackingTouch(sb: SeekBar?) { seekTouch(sb, false) }
                    })
                })
            }

        refreshDots()
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), 0)
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                // F50: tamaño fijo explícito (sin él, la View crece sin control)
                addView(dotA, LinearLayout.LayoutParams(dp(30), dp(30)))
                addView(dotG, LinearLayout.LayoutParams(dp(30), dp(30)).apply {
                    marginStart = dp(8)
                })
                addView(TextView(this@MainActivity).apply {
                    text = getString(R.string.creator_preview)
                    textSize = 12f
                    setTextColor(RingTheme.TEXT_SECONDARY)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginStart = dp(12) }
                })
            })
            addView(slider(getString(R.string.creator_accent), 359, hueA.toInt()) { hueA = it.toFloat() })
            addView(slider(getString(R.string.creator_glow), 359, hueG.toInt()) { hueG = it.toFloat() })
            addView(slider(getString(R.string.creator_sat), 100, sat.toInt()) { sat = it.toFloat() })
        }

        android.app.AlertDialog.Builder(this)
            .setTitle(getString(R.string.creator_title))
            .setView(content)
            .setPositiveButton(android.R.string.ok) {
                _, _ ->
                val t = RingTheme.customFromHues(hueA, hueG, sat / 100f)
                RingTheme.setCustom(t)
                RingSettings.saveCustomTheme(this, t)
                RingSettings.setThemeId(this, "custom")
                RingEvents.onSettingsChanged?.invoke()
                hapticIfEnabled()
                refreshStates()
                refreshPreview()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}

/**
 * F34 — Línea degradada animada bajo el subtítulo de la cabecera.
 * Sus tonos mutan muy despacio (violeta→azul, cian→turquesa, verde→menta).
 * Coste mínimo: solo se repinta esta vista (200×3 dp) y el animador vive
 * únicamente mientras la vista está adjunta a la ventana.
 */
private class GradientLineView(context: android.content.Context) : View(context) {

    private var phase = 0f
    private var animator: ValueAnimator? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1800 // F35: un poco más rápido que en F34
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = LinearInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        // F35: paleta del banner (magenta → violeta/azul → cian → verde)
        // con desplazamiento lento de los tonos a lo largo de la línea.
        fun hsv(h: Float) = Color.HSVToColor(floatArrayOf(h, 0.82f, 0.96f))
        val c1 = hsv(303f + phase * 22f)
        val c2 = hsv(208f - phase * 20f)
        val c3 = hsv(155f + phase * 14f)
        val shader = LinearGradient(
            0f, 0f, width.toFloat(), 0f,
            intArrayOf(c1, c2, c3), null, Shader.TileMode.CLAMP
        )
        val matrix = android.graphics.Matrix()
        matrix.setTranslate(-phase * width * 0.35f, 0f)
        shader.setLocalMatrix(matrix)
        paint.shader = shader
        val r = height / 2f
        canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), r, r, paint)
    }
}
