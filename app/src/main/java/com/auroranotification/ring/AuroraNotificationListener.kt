package com.auroranotification.ring

import android.app.Notification
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.graphics.drawable.toBitmap

/**
 * Listener de notificaciones.
 *
 * PRIVACIDAD (REQ-007, enmendado en F63):
 * - Por defecto se transmite SOLO el nombre de paquete (para el icono ~4 s).
 * - F63 añade la «Vista previa de mensajes»: una preferencia APAGADA por
 *   defecto. Solo si el usuario la activa se lee título/cuerpo de las apps
 *   permitidas, y el texto vive únicamente en [MessageStore] (memoria del
 *   proceso: sin disco, sin red — la app sigue sin permiso INTERNET).
 * - Si la preferencia está apagada, el comportamiento es idéntico al de F2.
 */
class AuroraNotificationListener : NotificationListenerService() {

    private var debugPushReceiver: android.content.BroadcastReceiver? = null

    override fun onCreate() {
        super.onCreate()
        // F74: cancelar notificación desde la tarjeta (Marcar leído / Silenciar)
        RingEvents.onCancelNotification = { key ->
            runCatching { cancelNotification(key) }
        }
        // F74 (SOLO DEPURACIÓN): inyectar mensajes de prueba por broadcast
        // para verificar la cola de remitentes sin mensajes reales. Vive en
        // memoria igual que el resto (sin disco ni red) y solo existe en
        // builds depurables.
        if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            debugPushReceiver = object : android.content.BroadcastReceiver() {
                override fun onReceive(ctx: Context, intent: Intent) {
                    // F75: reubicar el ring desde depuración (pruebas)
                    val px = intent.getStringExtra("posx")
                    val py = intent.getStringExtra("posy")
                    if (px != null && py != null) {
                        RingSettings.setPosition(ctx, px.toFloat(), py.toFloat())
                        RingEvents.onSettingsChanged?.invoke()
                        return
                    }
                    // F101b (SOLO depuración): forzar el ETA bajo el ring
                    // para probar la animación (`--es eta "≈9 min"`).
                    if (intent.hasExtra("eta")) {
                        android.util.Log.d(
                            "AuroraDbg",
                            "F101b recv eta=${intent.getStringExtra("eta")}"
                        )
                        intent.getStringExtra("eta")?.let {
                            RingEvents.onDebugEta?.invoke(it)
                            return
                        }
                    }
                    // F105 (SOLO depuración): encolar una descarga real de
                    // prueba vía DownloadManager (`--es dl <url>`).
                    intent.getStringExtra("dl")?.let { url ->
                        val dm = ctx.getSystemService(
                            android.content.Context.DOWNLOAD_SERVICE
                        ) as android.app.DownloadManager
                        val id = dm.enqueue(
                            android.app.DownloadManager.Request(android.net.Uri.parse(url))
                                .setTitle("aurora-test")
                                .setNotificationVisibility(
                                    android.app.DownloadManager.Request.VISIBILITY_VISIBLE
                                )
                        )
                        android.util.Log.d("AuroraDbg", "F105 debug enqueue id=$id url=$url")
                        return
                    }
                    // F108c (SOLO depuración): abrir la tarjeta directamente
                    // (`--es opencard 1`) para probar sus botones sin gesto.
                    if (intent.hasExtra("opencard")) {
                        RingEvents.onDebugOpenCard?.invoke()
                        android.util.Log.d("AuroraDbg", "F108 opencard solicitado")
                        return
                    }
                    // F108c (SOLO depuración): inspeccionar las notificaciones
                    // activas (acciones y RemoteInput) — `--es dumpnotif`.
                    if (intent.hasExtra("dumpnotif")) {
                        val activas = getActiveNotifications()
                        for (sbn in activas) {
                            val n = sbn.notification ?: continue
                            val acts = n.actions?.joinToString(" | ") { a ->
                                "${a.title} ri=${a.remoteInputs?.size ?: 0}"
                            } ?: "SIN ACCIONES"
                            android.util.Log.d(
                                "AuroraDbg",
                                "F108 dump ${sbn.packageName} tag=${sbn.tag} " +
                                    "content=${n.contentIntent != null} actions: $acts"
                            )
                        }
                        android.util.Log.d("AuroraDbg", "F108 dump total=${activas.size}")
                        return
                    }
                    // F108c (SOLO depuración): enviar respuesta directa al
                    // hilo más reciente (`--es replymsg "hola"`).
                    intent.getStringExtra("replymsg")?.let { txt ->
                        RingEvents.onDebugReply?.invoke(txt)
                        return
                    }
                    // F102 (SOLO depuración): simular la conexión de un
                    // accesorio — `--es btconnect "Aurufonos:80"`.
                    intent.getStringExtra("btconnect")?.let { raw ->
                        val i = raw.lastIndexOf(':')
                        val nm = if (i > 0) raw.substring(0, i) else raw
                        val lv = if (i > 0) runCatching {
                            raw.substring(i + 1).trim().toInt()
                        }.getOrDefault(-1) else -1
                        RingEvents.onDebugBt?.invoke(nm, lv)
                        return
                    }
                    // F109/F110 (SOLO depuración): forzar un vistazo —
                    // `--es glancepreview steps|storage`.
                    intent.getStringExtra("glancepreview")?.let { kind ->
                        RingEvents.onDebugGlance?.invoke(kind)
                        return
                    }
                    // F113 (SOLO depuración): ocultar/mostrar el ring —
                    // `--es hide1 true` / `--es hide1 false`.
                    intent.getStringExtra("hide1")?.let { v ->
                        RingEvents.onDebugHide?.invoke(v != "false")
                        return
                    }
                    // F117 (SOLO depuración): un paso del anti burn-in —
                    // `--es burn1`.
                    if (intent.hasExtra("burn1")) {
                        RingEvents.onDebugBurn?.invoke()
                        return
                    }
                    // F119 (SOLO depuración): simular una llamada —
                    // `--es call1 incoming|active|idle [--es name "Ana"]`.
                    intent.getStringExtra("call1")?.let { st ->
                        val nm = intent.getStringExtra("name")
                        RingEvents.onDebugCall?.invoke(
                            when (st) {
                                "incoming" ->
                                    android.telephony.TelephonyManager.CALL_STATE_RINGING
                                "active" ->
                                    android.telephony.TelephonyManager.CALL_STATE_OFFHOOK
                                else ->
                                    android.telephony.TelephonyManager.CALL_STATE_IDLE
                            },
                            nm
                        )
                        // F133 (SOLO depuración): inyectar acciones de prueba
                        // para ver los botones Contestar/Rechazar y comprobar
                        // que se envían, sin necesidad de una llamada real.
                        if (st == "incoming") {
                            val act = android.app.PendingIntent.getActivity(
                                applicationContext, 7331,
                                android.content.Intent(android.content.Intent.ACTION_DIAL)
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                android.app.PendingIntent.FLAG_IMMUTABLE
                            )
                            RingEvents.onCallActions?.invoke(act, act)
                        }
                        return
                    }
                    // F121 (SOLO depuración): sondeo isOpActive — `--es opcheck1`
                    if (intent.hasExtra("opcheck1")) {
                        RingEvents.onDebugOpCheck?.invoke()
                        return
                    }
                    // F122 (SOLO depuración): forzar temperatura — `--es temp1 45`
                    intent.getStringExtra("temp1")?.let { v ->
                        v.toFloatOrNull()?.let { t -> RingEvents.onDebugTemp?.invoke(t) }
                        return
                    }
                    // F134 (SOLO depuración): forzar el aviso de accesos —
                    // `--es privacy1 mic|cam` (y `privacy1 off` para quitarlo).
                    intent.getStringExtra("privacy1")?.let { kind ->
                        RingEvents.onDebugPrivacy?.invoke(
                            when (kind) {
                                "cam" -> "📷"
                                "off" -> null
                                else -> "🎤"
                            }
                        )
                        return
                    }
                    // F108c (SOLO depuración): volcar los hilos encolados
                    // (`--es dumpthreads`) — comprueba si el hilo conserva la
                    // acción de respuesta tras llegar un resumen.
                    if (intent.hasExtra("dumpthreads")) {
                        val ts = MessageStore.threads
                        android.util.Log.d(
                            "AuroraDbg",
                            "F108 threads n=${ts.size} count=${MessageStore.count} " +
                                ts.joinToString(" || ") {
                                    "${it.pkg}/${it.title} reply=${MessageStore.hasReply(it)}"
                                }
                        )
                        return
                    }
                    // F108c (SOLO depuración): notificación de prueba REAL con
                    // «Abrir» (contentIntent) y «Responder» (RemoteInput hacia
                    // este mismo receptor) para verificar ambos flujos de la
                    // tarjeta sin esperar mensajes reales:
                    //   `--es testnotif "https://example.com"`
                    intent.getStringExtra("testnotif")?.let { destino ->
                        val nm = ctx.getSystemService(
                            android.app.NotificationManager::class.java
                        )
                        nm.createNotificationChannel(
                            android.app.NotificationChannel(
                                "aurora_debug", "Aurora depuración",
                                android.app.NotificationManager.IMPORTANCE_DEFAULT
                            )
                        )
                        // Creador del contentIntent: Android 15+ exige que el
                        // creador otorgue también sus privilegios (debug).
                        val abrir = android.app.PendingIntent.getActivity(
                            ctx, 9101,
                            Intent(Intent.ACTION_VIEW, android.net.Uri.parse(destino))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                                android.app.PendingIntent.FLAG_IMMUTABLE,
                            android.app.ActivityOptions.makeBasic().apply {
                                setPendingIntentCreatorBackgroundActivityStartMode(
                                    android.app.ActivityOptions
                                        .MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                                )
                            }.toBundle()
                        )
                        val replyPi = android.app.PendingIntent.getBroadcast(
                            ctx, 9102,
                            Intent("com.auroranotification.ring.DEBUG_PUSH")
                                .setPackage(ctx.packageName)
                                .putExtra("replydebug", true),
                            // FLAG_MUTABLE: con IMMUTABLE el sistema ignora el
                            // relleno del RemoteInput y no llegaría el texto.
                            android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                                android.app.PendingIntent.FLAG_MUTABLE
                        )
                        val ri = android.app.RemoteInput.Builder("aurora_reply")
                            .setLabel("Respuesta de prueba").build()
                        val n = android.app.Notification.Builder(ctx, "aurora_debug")
                            .setSmallIcon(android.R.drawable.ic_dialog_info)
                            .setContentTitle("Prueba Aurora")
                            .setContentText("Mensaje de prueba con Abrir y Responder")
                            .setContentIntent(abrir)
                            .addAction(
                                android.app.Notification.Action.Builder(
                                    null, "Responder", replyPi
                                ).addRemoteInput(ri).build()
                            )
                            .build()
                        runCatching { nm.notify(9100, n) }
                        MessageStore.push(
                            "com.whatsapp.w4b", "WhatsApp Business",
                            "Prueba Aurora", "Mensaje de prueba con Abrir y Responder",
                            n, null, "debug:testnotif:9100",
                        )
                        RingEvents.onMessagePosted?.invoke("com.whatsapp.w4b")
                        android.util.Log.d("AuroraDbg", "F108 testnotif publicada")
                        return
                    }
                    // F108c: respuesta de prueba recibida (RemoteInput).
                    android.app.RemoteInput.getResultsFromIntent(intent)?.let { res ->
                        android.util.Log.d(
                            "AuroraDbg",
                            "F108 REPLY recibido: '${res.getCharSequence("aurora_reply")}'"
                        )
                        return
                    }
                    val pkg = intent.getStringExtra("pkg") ?: return
                    val title = intent.getStringExtra("title") ?: return
                    val text = intent.getStringExtra("text") ?: return
                    val label = intent.getStringExtra("label") ?: pkg
                    val icon = runCatching {
                        packageManager.getApplicationIcon(pkg).toBitmap(96, 96)
                    }.getOrNull()
                    MessageStore.push(
                        pkg, label, title, text, Notification(), icon,
                        "debug:$pkg:${System.currentTimeMillis()}",
                    )
                    RingEvents.onMessagePosted?.invoke(pkg)
                }
            }
            val filter = IntentFilter("com.auroranotification.ring.DEBUG_PUSH")
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(debugPushReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                registerReceiver(debugPushReceiver, filter)
            }
            android.util.Log.d("AuroraDbg", "F105 debug receiver registered")
        }
    }

    override fun onDestroy() {
        debugPushReceiver?.let { runCatching { unregisterReceiver(it) } }
        debugPushReceiver = null
        RingEvents.onCancelNotification = null
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        // F2: se transmite SOLO el nombre de paquete (para mostrar su icono ~4 s).
        RingEvents.onAppNotification?.invoke(pkg)

        // F105: notificación con barra de progreso (descargas) → avisa al
        // servicio para mostrar icono pulsante + lo que falta. Solo paquete y
        // % (REQ-007: ni título ni contenido salen de aquí).
        val n0 = sbn.notification
        val ex0 = n0?.extras
        if (ex0 != null) {
            val total = ex0.getInt(android.app.Notification.EXTRA_PROGRESS_MAX, 0)
            val cur = ex0.getInt(android.app.Notification.EXTRA_PROGRESS, -1)
            val indeterminate = ex0.getBoolean(
                android.app.Notification.EXTRA_PROGRESS_INDETERMINATE, false
            )
            if (total > 0 && cur in 0..total && !indeterminate) {
                RingEvents.onDownloadProgress?.invoke(pkg, (cur * 100) / total)
            }
        }

        // F119: notificación de llamada del marcador → nombre del llamador.
        // El marcador publica el nombre en EXTRA_TITLE (CallStyle); solo se
        // pasa por memoria (REQ-007) y NO depende de la vista previa de
        // mensajes (que puede estar apagada).
        if (n0?.category == android.app.Notification.CATEGORY_CALL) {
            val nm = ex0?.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString()
            RingEvents.onCallName?.invoke(nm)
            // F133 (diagnóstico): qué trae realmente la notificación
            android.util.Log.d(
                "AuroraDbg", "F133 notif CALL pkg=$pkg title=$nm extraText=" +
                    (ex0?.getCharSequence(android.app.Notification.EXTRA_TEXT) ?: "-") +
                    " actions=[" + (n0.actions?.joinToString(" | ") {
                        (it.title?.toString() ?: "?") + "->" + (it.actionIntent != null)
                    } ?: "ninguna") + "]"
            )
            // F133: acciones de la notificación (Contestar / Rechazar). El
            // PendingIntent lo crea el marcador; se guarda SOLO en memoria
            // (REQ-007) y se envía desde la píldora del ring.
            var ans: android.app.PendingIntent? = null
            var dec: android.app.PendingIntent? = null
            n0.actions?.forEach { a ->
                val t = a.title?.toString()?.lowercase() ?: return@forEach
                when {
                    t.contains("contest") || t.contains("accept") || t.contains("answer") ||
                        t.contains("responder") || t.contains("aceptar") ->
                        if (ans == null) ans = a.actionIntent
                    t.contains("rechaz") || t.contains("declin") || t.contains("reject") ||
                        t.contains("dismiss") ->
                        if (dec == null) dec = a.actionIntent
                }
            }
            RingEvents.onCallActions?.invoke(ans, dec)
        }

        // F63: vista previa de mensajes — apagada por defecto.
        if (!RingSettings.msgPreviewEnabled(this)) return
        if (pkg == packageName) return   // nunca nuestras propias notificaciones

        // En builds de depuración se permite el paquete de shell para poder
        // probar la función con `cmd notification post` (no existe en release).
        val debugShell = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0 &&
            pkg == "com.android.shell"
        if (!debugShell && pkg !in RingSettings.MSG_PREVIEW_APPS) return

        val n = sbn.notification ?: return
        val extras = n.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
        val body = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString() ?: return
        val label = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault(pkg)
        // F63b: icono de la app para la burbuja 💬 y la tarjeta (solo memoria)
        val icon = runCatching {
            packageManager.getApplicationIcon(pkg).toBitmap(96, 96)
        }.getOrNull()

        MessageStore.push(pkg, label, title, body, n, icon, sbn.key)
        RingEvents.onMessagePosted?.invoke(pkg)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        // F63: el recuento no se decrementa; se limpia al abrir la tarjeta.
    }
}
