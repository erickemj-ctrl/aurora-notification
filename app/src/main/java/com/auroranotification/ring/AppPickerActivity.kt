package com.auroranotification.ring

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

/**
 * F12 — Selector de apps donde se oculta el ring.
 *
 * Lee las apps instaladas (con icono de lanzador), muestra la lista y el
 * usuario elige en cuáles se oculta el ring con animación al abrirlas.
 * La selección se guarda al instante en [RingSettings.hiddenApps].
 */
class AppPickerActivity : Activity() {

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    private data class AppRow(
        val label: String,
        val pkg: String,
        val icon: Drawable?,
        val isSystem: Boolean,
    )

    private var all = listOf<AppRow>()
    private var filtered = listOf<AppRow>()
    private var filterText = ""
    private var showSystem = false
    private val selected = mutableSetOf<String>()
    private lateinit var countLabel: TextView
    private lateinit var adapter: AppAdapter
    /** F115: modo «app favorita» — un toque elige y cierra (single-select). */
    private var favoriteMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RingSettings.applyTheme(this)
        favoriteMode = intent?.getBooleanExtra("favorite", false) == true
        if (favoriteMode) {
            RingSettings.favApp(this).takeIf { it.isNotEmpty() }?.let { selected += it }
        } else {
            selected += RingSettings.hiddenApps(this)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(RingTheme.SCREEN_BG)
            setPadding(dp(20), dp(28), dp(20), dp(16))
        }

        root.addView(TextView(this).apply {
            text = getString(
                if (favoriteMode) R.string.picker_title_fav else R.string.picker_title
            )
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(UiAccent.get(this))
        })
        root.addView(TextView(this).apply {
            text = getString(
                if (favoriteMode) R.string.picker_hint_fav else R.string.picker_hint
            )
            textSize = 12f
            setTextColor(RingTheme.TEXT_SECONDARY)
            setPadding(0, dp(4), 0, dp(6))
        })

        // F12c: buscador
        root.addView(EditText(this).apply {
            hint = getString(R.string.search_hint)
            setTextColor(RingTheme.TEXT_PRIMARY)
            setHintTextColor(RingTheme.TEXT_SECONDARY)
            background = GradientDrawable().apply {
                setColor(Color.rgb(26, 32, 40))
                cornerRadius = dp(14).toFloat()
            }
            setPadding(dp(14), dp(10), dp(14), dp(10))
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                    filterText = s?.toString() ?: ""
                    applyFilter()
                }

                override fun afterTextChanged(s: android.text.Editable?) {}
            })
        })

        // F12c: ocultar/mostrar apps del sistema
        root.addView(CheckBox(this).apply {
            text = getString(R.string.show_system)
            setTextColor(RingTheme.TEXT_SECONDARY)
            isChecked = showSystem
            setOnCheckedChangeListener { _, checked ->
                showSystem = checked
                applyFilter()
            }
        })

        countLabel = TextView(this).apply {
            textSize = 12f
            setTextColor(RingTheme.TEXT_SECONDARY)
        }
        // F115: en modo favorito no hay contador (es single-select)
        if (favoriteMode) countLabel.visibility = View.GONE
        root.addView(countLabel)

        adapter = AppAdapter()
        root.addView(ListView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
            this.adapter = this@AppPickerActivity.adapter
        })

        root.addView(Button(this).apply {
            text = getString(R.string.btn_done)
            setOnClickListener { finish() }
        })

        setContentView(root)
        refreshCount()
        loadApps()
    }

    // ---------- Carga de apps instaladas (en hilo aparte) ----------

    private fun loadApps() {
        Thread {
            val pm = packageManager
            val rows = pm.getInstalledApplications(0)
                .mapNotNull { info ->
                    runCatching {
                        AppRow(
                            label = pm.getApplicationLabel(info).toString(),
                            pkg = info.packageName,
                            icon = pm.getApplicationIcon(info),
                            isSystem = (info.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0,
                        )
                    }.getOrNull()
                }
                .sortedBy { it.label.lowercase() }
            runOnUiThread {
                all = rows
                applyFilter()
            }
        }.start()
    }

    /** F12c: filtra por texto de búsqueda y por apps del sistema. */
    private fun applyFilter() {
        val q = filterText.trim()
        filtered = all.filter { row ->
            (showSystem || !row.isSystem) &&
                (q.isEmpty() ||
                    row.label.contains(q, ignoreCase = true) ||
                    row.pkg.contains(q, ignoreCase = true))
        }
        adapter.notifyDataSetChanged()
        refreshCount()
    }

    private fun refreshCount() {
        countLabel.text = getString(R.string.picker_count, selected.size)
    }

    // ---------- Lista ----------

    private inner class AppAdapter : BaseAdapter() {
        override fun getCount(): Int = filtered.size
        override fun getItem(position: Int): AppRow = filtered[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val row = filtered[position]
            val layout = LinearLayout(this@AppPickerActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), dp(10), dp(8), dp(10))
            }
            layout.addView(ImageView(this@AppPickerActivity).apply {
                setImageDrawable(row.icon)
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            })
            layout.addView(LinearLayout(this@AppPickerActivity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ).apply { marginStart = dp(12) }
                addView(TextView(this@AppPickerActivity).apply {
                    text = row.label
                    textSize = 14f
                    setTextColor(RingTheme.TEXT_PRIMARY)
                })
                addView(TextView(this@AppPickerActivity).apply {
                    text = row.pkg
                    textSize = 10f
                    setTextColor(RingTheme.TEXT_SECONDARY)
                })
            })
            layout.addView(CheckBox(this@AppPickerActivity).apply {
                // F115: en modo favorito la casilla no se usa (un toque en la
                // fila elige y cierra)
                visibility = if (favoriteMode) View.GONE else View.VISIBLE
                isChecked = selected.contains(row.pkg)
                setOnCheckedChangeListener { _, checked ->
                    if (checked) selected.add(row.pkg) else selected.remove(row.pkg)
                    RingSettings.setHiddenApps(this@AppPickerActivity, selected)
                    refreshCount()
                }
            })
            layout.setOnClickListener {
                if (favoriteMode) {
                    // F115: un toque = elegir la app favorita y volver
                    RingSettings.setFavApp(this@AppPickerActivity, row.pkg)
                    finish()
                    return@setOnClickListener
                }
                // Tocar la fila alterna la casilla
                if (selected.contains(row.pkg)) selected.remove(row.pkg) else selected.add(row.pkg)
                RingSettings.setHiddenApps(this@AppPickerActivity, selected)
                notifyDataSetChanged()
                refreshCount()
            }
            return layout
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
