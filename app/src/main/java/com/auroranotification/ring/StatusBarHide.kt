package com.auroranotification.ring

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import java.util.concurrent.Executors
import rikka.shizuku.Shizuku

/**
 * R3 — Ocultar los iconos nativos de la barra de estado (reloj, wifi, señal,
 * batería) ejecutando `cmd statusbar send-disable-flag` con identidad de
 * shell (uid 2000) a través de **Shizuku**.
 *
 * Verificado en el Xiaomi Redmi Note 9 Pro (MIUI V140 / Android 12):
 *   - `send-disable-flag clock system-icons` → desaparecen reloj + wifi +
 *     señal + batería (capturas antes/después en el informe
 *     `Shizuku_Iconos_20261222.md`); `send-disable-flag none` lo restaura.
 *   - `settings … icon_blacklist` NO funciona en MIUI (lo ignora).
 *
 * Cómo se ejecuta el comando: `Shizuku.newProcess` es **privada** en la API
 * actual (13.1.x), así que se usa el método del propio SERVICIO de Shizuku
 * por AIDL — `moe.shizuku.server.IShizukuService.newProcess(...)` — que es
 * público y estable. (Alternativa futura: UserService/binder.)
 *
 * Shizuku es **opcional**: sin él (o sin autorizar) esta función no está
 * disponible y el resto de la app funciona igual. No se pide ningún permiso
 * nuevo en el manifiesto (solo el provider oficial de Shizuku).
 *
 * Los flags son **transitorios**: se pierden al reiniciar el dispositivo o
 * al reiniciar SystemUI → hay que volver a aplicarlos. Lo hacen el servicio
 * (al arrancar y cada 10 min) y este objeto desde Ajustes.
 *
 * Todo lo que toca un proceso shell se ejecuta en un hilo propio (nunca en
 * el principal) y el resultado se entrega en el hilo principal.
 */
object StatusBarHide {

    /** Paquete de la app Shizuku (Play Store / GitHub). */
    const val SHIZUKU_PKG = "moe.shizuku.privileged.api"

    /** Código de la petición de permiso de Shizuku. */
    const val REQ_PERMISO = 7301

    enum class Estado { NO_INSTALADO, SIN_AUTORIZAR, LISTO }

    private const val TAG = "AuroraDbg"
    private val exec = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    /** ¿Está instalada la app Shizuku? */
    fun shizukuInstalled(ctx: Context): Boolean = try {
        ctx.packageManager.getPackageInfo(SHIZUKU_PKG, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** Estado para la UI. Nunca lanza: el binder puede no estar aún. */
    fun estado(ctx: Context): Estado = try {
        when {
            !shizukuInstalled(ctx) -> Estado.NO_INSTALADO
            binderListo() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED ->
                Estado.LISTO
            else -> Estado.SIN_AUTORIZAR
        }
    } catch (_: Throwable) {
        Estado.SIN_AUTORIZAR
    }

    private fun binderListo(): Boolean = try {
        Shizuku.pingBinder()
    } catch (_: Throwable) {
        false
    }

    /** Abre la ficha de Shizuku en la tienda (con respaldo al navegador). */
    fun abrirTienda(ctx: Context) {
        val uris = listOf(
            "market://details?id=$SHIZUKU_PKG",
            "https://play.google.com/store/apps/details?id=$SHIZUKU_PKG",
        )
        for (u in uris) {
            val ok = runCatching {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }.isSuccess
            if (ok) return
        }
    }

    /** Abre el diálogo de Shizuku para que el usuario autorice a Aurora. */
    fun pedirPermiso() {
        try {
            android.util.Log.d(
                TAG,
                "Shizuku pedirPermiso: ping=${binderListo()} " +
                    "perm=${Shizuku.checkSelfPermission()} (0=otorgado) " +
                    "ver=${runCatching { Shizuku.getVersion() }.getOrDefault(-1)}"
            )
            Shizuku.requestPermission(REQ_PERMISO)
            android.util.Log.d(TAG, "Shizuku.requestPermission() devolvió sin excepción")
        } catch (t: Throwable) {
            android.util.Log.d(
                TAG, "Shizuku.requestPermission FALLA: ${t.javaClass.simpleName}: ${t.message}"
            )
        }
    }

    /** Diagnóstico para el log al abrir la sección (una vez por apertura). */
    fun diagnosticar(ctx: Context) {
        android.util.Log.d(
            TAG,
            "Shizuku estado=${estado(ctx)} instalado=${shizukuInstalled(ctx)} " +
                "ping=${binderListo()} perm=${runCatching { Shizuku.checkSelfPermission() }.getOrDefault(-2)}"
        )
    }

    // ---------- API pública (asíncrona, resultado en el hilo principal) ----------

    /** Aplica los flags pedidos (o restaura si no hay ninguno). */
    fun aplicarAsync(hideClock: Boolean, hideIcons: Boolean, onDone: ((Boolean) -> Unit)? = null) {
        exec.execute {
            val ok = aplicarSync(hideClock, hideIcons)
            if (onDone != null) main.post { onDone(ok) }
        }
    }

    /** Devuelve la barra a su estado original. */
    fun restaurarAsync(onDone: ((Boolean) -> Unit)? = null) {
        aplicarAsync(false, false, onDone)
    }

    /**
     * Re-aplica lo que el usuario dejó activo (los flags se pierden al
     * reiniciar). Si no hay nada activo no gasta ni un proceso.
     */
    fun reaplicarAsync(ctx: Context) {
        val clock = RingSettings.sbHideClock(ctx)
        val icons = RingSettings.sbHideIcons(ctx)
        if (!clock && !icons) return
        exec.execute { aplicarSync(clock, icons) }
    }

    // ---------- Interno (hilo propio) ----------

    private fun aplicarSync(hideClock: Boolean, hideIcons: Boolean): Boolean {
        val flags = buildList {
            if (hideClock) add("clock")
            if (hideIcons) add("system-icons")
        }
        return if (flags.isEmpty()) ejecutarSync("cmd", "statusbar", "send-disable-flag", "none")
        else ejecutarSync("cmd", "statusbar", "send-disable-flag", *flags.toTypedArray())
    }

    /**
     * Ejecuta un comando como shell vía el servicio de Shizuku y devuelve
     * true si salió con0.
     */
    private fun ejecutarSync(vararg cmd: String): Boolean {
        if (!binderListo() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            android.util.Log.d(TAG, "Shizuku no autorizado; no se ejecuta: ${cmd.joinToString(" ")}")
            return false
        }
        return try {
            val binder = Shizuku.getBinder() ?: return false
            val svc = moe.shizuku.server.IShizukuService.Stub.asInterface(binder)
            val proc = svc.newProcess(arrayOf(*cmd), null, null)
            val out = ParcelFileDescriptor.AutoCloseInputStream(proc.inputStream)
                .bufferedReader().readText()
            val err = ParcelFileDescriptor.AutoCloseInputStream(proc.errorStream)
                .bufferedReader().readText()
            val code = proc.waitFor()
            proc.destroy()
            android.util.Log.d(
                TAG,
                "Shizuku exit=$code · ${cmd.joinToString(" ")}" +
                    (if (out.isBlank()) "" else " · out=$out") +
                    (if (err.isBlank()) "" else " · err=$err")
            )
            code == 0
        } catch (t: Throwable) {
            android.util.Log.d(
                TAG, "Shizuku cmd FALLA: ${cmd.joinToString(" ")} → ${t.javaClass.simpleName}"
            )
            false
        }
    }
}
