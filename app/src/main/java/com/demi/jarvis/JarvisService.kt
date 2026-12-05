package com.demi.jarvis

import android.Manifest
import android.app.*
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.*
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.speech.*
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.telecom.TelecomManager
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.*

class JarvisService : Service(), TextToSpeech.OnInitListener {
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private lateinit var overlay: Overlay
    private var speaking = false
    private var recording = false
    private var awaiting = false      // dijo "Jarvis" solo, espera la orden
    private var alive = true
    private val wake = Regex("\\b(jarvis|yarvis|jarbis|garvis|harvis|jarves|yarvi)\\b")
    private lateinit var audio: AudioManager
    private val beepStreams = intArrayOf(AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_SYSTEM)
    private fun muteBeep(on: Boolean) {
        val d = if (on) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE
        beepStreams.forEach { runCatching { audio.adjustStreamVolume(it, d, 0) } }
    }
    private val names = listOf("Demi", "Dem", "Señora")
    private fun n() = names.random()

    companion object { @Volatile var running = false }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = true
        val ch = "jarvis"
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(ch, "Jarvis", NotificationManager.IMPORTANCE_LOW))
        val notif = Notification.Builder(this, ch).setContentTitle("Jarvis escuchando")
            .setContentText("Di \"Jarvis\" y tu orden").setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        else startForeground(1, notif)

        audio = getSystemService(AudioManager::class.java)
        overlay = Overlay(this)
        if (Settings.canDrawOverlays(this)) overlay.attach()
        tts = TextToSpeech(this, this)
        startListening()
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        tts?.language = Locale("es", "AR")
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { resume() }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { resume() }
            fun resume() { handler.post { speaking = false; overlay.orb(if (awaiting) 1 else 0); startListening() } }
        })
        say("Jarvis en línea, ${n()}.")
    }

    override fun onDestroy() {
        alive = false
        running = false
        muteBeep(false)
        handler.removeCallbacksAndMessages(null)
        recognizer?.destroy(); tts?.shutdown(); overlay.detach()
        super.onDestroy()
    }

    // ---------- Escucha continua ----------
    private fun startListening() {
        if (!alive || speaking || recording) return
        val mode = audio.mode
        if (mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION) {
            // En llamada el micrófono es de la llamada: pausamos y revisamos cada 2,5 s
            recognizer?.cancel()
            overlay.orb(0)
            handler.removeCallbacks(retry)
            handler.postDelayed(retry, 2500)
            return
        }
        muteBeep(true)
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).also { r ->
            r.setRecognitionListener(listener)
            r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-AR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            })
        }
    }
    private val retry = Runnable { startListening() }
    private fun restart(ms: Long = 300) = handler.postDelayed({ startListening() }, ms)

    private val listener = object : RecognitionListener {
        override fun onPartialResults(b: Bundle?) {
            val t = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
            if (awaiting || wake.containsMatchIn(norm(t))) { overlay.showUser(t); overlay.orb(1) }
        }
        override fun onResults(b: Bundle?) {
            b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { handle(it) }
            restart(200)
        }
        override fun onError(e: Int) { restart(if (e == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1500 else 300) }
        override fun onReadyForSpeech(p: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(v: Float) {}
        override fun onBufferReceived(b: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(t: Int, p: Bundle?) {}
    }

    // ---------- Interpretar lo dicho ----------
    private fun handle(raw: String) {
        val text = norm(raw)
        val m = wake.find(text)
        val cmd = when {
            m != null -> text.substring(m.range.last + 1).trim(' ', ',', '.')
            awaiting -> text
            else -> return
        }
        awaiting = false
        overlay.showUser(raw)
        if (cmd.isEmpty()) { awaiting = true; say("Dime, ${n()}."); return }
        run(cmd)
    }

    private fun run(cmd: String) {
        // 1) comandos personalizados (editables en la app)
        CommandStore.all(this).firstOrNull { cmd.contains(norm(it.trigger)) }?.let { exec(it, cmd); return }
        // 2) comandos básicos
        when {
            Regex("\\b(atende|atiende|atender|contesta|contestar)\\b").containsMatchIn(cmd) -> answerCall()
            Regex("\\b(rechaza|rechazar|colga|colgar|cuelga)\\b").containsMatchIn(cmd) -> endCall()
            Regex("^(abre|abrir|abri)\\b").containsMatchIn(cmd) -> openApp(cmd.replace(Regex("^(abre|abrir|abri)\\s+(la |el |las |los )?(app |aplicacion )?"), ""))
            "alarma" in cmd -> setAlarm(cmd)
            Regex("^(pon|ponme|poneme|pone|reproduce|reproduci|toca|escuchar)\\b").containsMatchIn(cmd) -> {
                val song = cmd.replace(Regex("^(pon|ponme|poneme|pone|reproduce|reproduci|toca|escuchar)\\s+(la cancion |el tema |la musica de |musica de )?"), "")
                    .replace(Regex("\\s+en\\s+(you ?tube music|yt music|youtube|you tube)$"), "").trim()
                if (song.isEmpty()) say("¿Qué canción quieres, ${n()}?") else playSong(song)
            }
            Regex("captura|screenshot|clipea").containsMatchIn(cmd) -> screenshot()
            Regex("nota de voz|graba").containsMatchIn(cmd) -> voiceNote(cmd)
            Regex("^(busca|buscame|investiga)\\b").containsMatchIn(cmd) -> search(cmd.replace(Regex("^(busca|buscame|investiga)( en internet)?( sobre| acerca de)?\\s*"), ""))
            else -> search(cmd) // cualquier pregunta -> internet
        }
    }

    private fun exec(c: Cmd, cmd: String) = when (c.action) {
        Action.SCREENSHOT -> screenshot()
        Action.OPEN_APP -> openApp(norm(c.param))
        Action.HOME -> global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME, "Listo, ${n()}.")
        Action.BACK -> global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK, "Listo, ${n()}.")
        Action.VOICE_NOTE -> voiceNote(cmd)
        Action.OPEN_URL -> { launch(Intent(Intent.ACTION_VIEW, Uri.parse(c.param))); say("Abriendo, ${n()}.") }
        Action.SPEAK -> say(c.param)
        Action.PLAY_SONG -> playSong(c.param.ifEmpty { cmd })
    }

    // ---------- Acciones ----------
    private fun launch(i: Intent) = startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    private fun global(a: Int, ok: String) {
        val s = JarvisAccessibility.instance
        if (s == null) say("Activa el servicio de accesibilidad de Jarvis, ${n()}.") else { s.performGlobalAction(a); say(ok) }
    }

    private fun screenshot() {
        val s = JarvisAccessibility.instance ?: return say("Activa el servicio de accesibilidad de Jarvis, ${n()}.")
        overlay.setInvisible(true)
        handler.postDelayed({
            s.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            handler.postDelayed({ overlay.setInvisible(false); say("Captura lista, ${n()}.") }, 1500)
        }, 400)
    }

    private fun openApp(name: String) {
        val pm = packageManager
        val q = name.trim()
        val app = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .firstOrNull { val l = norm(it.loadLabel(pm).toString()); l.length > 2 && (l.contains(q) || q.contains(l)) }
        val i = app?.let { pm.getLaunchIntentForPackage(it.activityInfo.packageName) }
        if (i != null) { launch(i); say("Abriendo ${app.loadLabel(pm)}, ${n()}.") }
        else say("No encontré la aplicación $q, ${n()}.")
    }

    private fun hasCallPermission() =
        checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED

    /** Atiende una llamada que está sonando. */
    private fun answerCall() {
        if (!hasCallPermission()) return say("Falta el permiso de llamadas, ${n()}. Activalo desde la app.")
        say("Atendiendo, ${n()}.")
        handler.postDelayed({ runCatching { getSystemService(TelecomManager::class.java).acceptRingingCall() } }, 1200)
    }

    /** Rechaza la llamada que suena (o corta la actual, si el micrófono llegara a escuchar). */
    private fun endCall() {
        if (!hasCallPermission()) return say("Falta el permiso de llamadas, ${n()}. Activalo desde la app.")
        if (Build.VERSION.SDK_INT < 28) return say("Tu Android no permite cortar llamadas por voz, ${n()}.")
        val ok = runCatching { getSystemService(TelecomManager::class.java).endCall() }.getOrDefault(false)
        say(if (ok) "Listo, ${n()}." else "No hay ninguna llamada para cortar, ${n()}.")
    }

    /** Reproduce una canción concreta en YouTube Music (o abre su búsqueda si la app no responde). */
    private fun playSong(q: String) {
        val i = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
            .setPackage("com.google.android.apps.youtube.music")
            .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            .putExtra(SearchManager.QUERY, q)
        try {
            launch(i); say("Reproduciendo $q en YouTube Music, ${n()}.")
        } catch (e: Exception) {
            launch(Intent(Intent.ACTION_VIEW, Uri.parse("https://music.youtube.com/search?q=" + URLEncoder.encode(q, "UTF-8"))))
            say("Te abro la búsqueda de $q en YouTube Music, ${n()}.")
        }
    }

    private fun setAlarm(cmd: String) {
        val m = Regex("(\\d{1,2})(?:[:.](\\d{2})|\\s+y\\s+(media|cuarto)|\\s+(\\d{2}))?").find(cmd)
            ?: return say("¿A qué hora la pongo, ${n()}?")
        var h = m.groupValues[1].toInt()
        val min = when {
            m.groupValues[2].isNotEmpty() -> m.groupValues[2].toInt()
            m.groupValues[3] == "media" -> 30
            m.groupValues[3] == "cuarto" -> 15
            m.groupValues[4].isNotEmpty() -> m.groupValues[4].toInt()
            else -> 0
        }
        if ((("tarde" in cmd) || ("noche" in cmd)) && h < 12) h += 12
        launch(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, h)
            .putExtra(AlarmClock.EXTRA_MINUTES, min).putExtra(AlarmClock.EXTRA_SKIP_UI, true))
        say("Alarma puesta a las %02d:%02d, ${n()}.".format(h, min))
    }

    /** Graba N segundos (por defecto 30). Se pausa la escucha porque el micrófono es uno solo. */
    private fun voiceNote(cmd: String) {
        val m = Regex("(\\d+)\\s*(segundo|minuto)").find(cmd)
        val secs = m?.let { it.groupValues[1].toInt() * if (it.groupValues[2] == "minuto") 60 else 1 } ?: 30
        val dir = getExternalFilesDir(Environment.DIRECTORY_MUSIC)
        val f = File(dir, "nota_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".m4a")
        say("Grabando $secs segundos, ${n()}.")
        handler.postDelayed({
            recognizer?.cancel(); recording = true
            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setOutputFile(f.absolutePath); r.prepare(); r.start()
            handler.postDelayed({
                runCatching { r.stop() }; r.release(); recording = false
                say("Nota guardada, ${n()}.")
            }, secs * 1000L)
        }, 2500)
    }

    /** Busca en Wikipedia (es). Si no hay resultado, abre el navegador con la búsqueda. */
    private fun search(raw: String) {
        val q = raw.replace(Regex("^(que|quien|cual|cuales|cuando|donde|como|cuanto|cuantos)( es| son| fue| era| mide| pesa)?( el| la| los| las| un| una)?\\s*"), "").trim()
        say("Buscando, ${n()}.")
        Thread {
            val answer = runCatching {
                val url = "https://es.wikipedia.org/w/api.php?action=query&format=json&prop=extracts&exintro=1&explaintext=1" +
                    "&generator=search&gsrlimit=1&gsrsearch=" + URLEncoder.encode(q.ifEmpty { raw }, "UTF-8")
                val c = URL(url).openConnection() as HttpURLConnection
                c.setRequestProperty("User-Agent", "JarvisApp/1.0"); c.connectTimeout = 8000; c.readTimeout = 8000
                val pages = org.json.JSONObject(c.inputStream.bufferedReader().readText())
                    .getJSONObject("query").getJSONObject("pages")
                val ex = pages.getJSONObject(pages.keys().next()).getString("extract")
                ex.split(Regex("(?<=[.!?])\\s+")).take(2).joinToString(" ").take(350)
            }.getOrNull()
            handler.post {
                if (!answer.isNullOrBlank()) say("$answer ${n()}.")
                else {
                    launch(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + URLEncoder.encode(raw, "UTF-8"))))
                    say("No encontré una respuesta directa, te abro el buscador, ${n()}.")
                }
            }
        }.start()
    }

    private fun say(t: String) {
        overlay.showJarvis(t)
        if (!ttsReady) return
        overlay.orb(2)
        speaking = true; recognizer?.cancel()
        tts?.speak(t, TextToSpeech.QUEUE_FLUSH, null, "u")
    }
}
