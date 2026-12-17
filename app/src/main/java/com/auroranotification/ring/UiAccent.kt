package com.auroranotification.ring

import android.content.Context
import android.view.View

/**
 * F60 — Acento de la interfaz.
 *
 * Por defecto sigue al tema del ring (los chips de tema ya recolorean toda la
 * UI). Con el ajuste «Acento Material You» activo, la UI usa el color primario
 * del wallpaper (WallpaperColors) sin tocar el tema del ring: el anillo puede
 * ser Aurora mientras la app viste Material You.
 *
 * `get` acepta cualquier receptor para que sirva desde bloques `apply`:
 * un Context directo, una View (usa su contexto) u otro objeto (respaldo:
 * el acento del tema actual).
 */
object UiAccent {

    fun get(ref: Any): Int {
        val ctx: Context? = when (ref) {
            is Context -> ref
            is View -> ref.context
            else -> null
        }
        if (ctx != null && RingSettings.uiMaterialAccent(ctx)) {
            RingTheme.materialTheme(ctx)?.accent?.let { return it }
        }
        return RingTheme.current.accent
    }
}
