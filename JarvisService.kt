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

/** Palabras de cada comando en todos los idiomas (el texto llega en el idioma activo, pero se aceptan todas). */
private object Rx {
    const val OPEN = "abre|abrir|abri|abra|open|launch|ouvre|ouvrir|apri|aprire"
    const val PLAY = "pon|ponme|poneme|pone|reproduce|reproduci|toca|escuchar|play|toque|coloca|reproduz|joue|mets|metti|riproduci|suona"
    const val SEARCH = "busca|buscame|investiga|search|google|pesquisa|procura|cherche|recherche|cerca"

    val langVerb = Regex("^(habla|hablame|hablar|speak|talk|answer|respond|fala|fale|falar|parle|parler|parla|parlare|cambia|change|muda|mude|passe|passa|idioma|language|langue|lingua)\\b")
    val shutdown = Regex("\\b(apagate|apagarte|desactivate|descansa|goodbye|bye|chau|adios|tchau|adeus|shut down|shutdown|turn off|power off|desligate|eteins toi|eteins-toi|au revoir|spegniti|arrivederci|ciao)\\b")
    val answer = Regex("\\b(atende|atiende|atender|contesta|contestar|answer|pick up|atenda|reponds|repondre|decroche|rispondi|rispondere)\\b")
    val reject = Regex("\\b(rechaza|rechazar|colga|colgar|cuelga|decline|reject|hang up|hangup|recusa|recusar|rejette|raccroche|rifiuta|riaggancia)\\b")
    val open = Regex("^($OPEN)\\b")
    val openStrip = Regex("^($OPEN)\\s+(la |el |las |los |the |o |a |os |as |le |les |l'|il |lo |i )?(app |aplicacion |application |aplicativo |applicazione )?")
    val alarm = Regex("alarm|sveglia|reveil|despertador|wake me")
    val screenshot = Regex("captur|capture|cattura|screenshot|clipea|clip that|clip it")
    val voiceNote = Regex("nota de voz|voice note|voice memo|note vocale|memo vocal|nota vocale|graba|grava|enregistre|registra")
    val play = Regex("^($PLAY)\\b")
    val songStrip = Regex("^($PLAY)\\s+(la cancion |el tema |la musica de |musica de |the song |the track |song |a musica |a cancao |la chanson |la canzone )?")
    val songTail = Regex("\\s+(en|on|no|dans|sur|su)\\s+(you ?tube music|yt music|youtube|you tube)$")
    val search = Regex("^($SEARCH)\\b")
    val searchStrip = Regex("^($SEARCH)( en internet| on the web| online| na internet| sur internet| su internet)?( sobre| acerca de| about| for| sur| su)?\\s*")
    val question = Regex("^(que|quien|cual|cuales|cuando|donde|como|cuanto|cuantos|what|who|which|when|where|how|qual|quem|quando|onde|quanto|quel|quelle|qui|comment|combien|chi|quale|dove|come)\\s+(es|son|fue|era|mide|pesa|is|are|was|were|e|sao|foi|est|sont|et|sono)?\\s*(el|la|los|las|un|una|the|a|an|o|os|as|le|les|il|lo|i)?\\s*")
    val pm = Regex("\\b(tarde|noche|pm|p m|noite|soir|sera|evening|night|afternoon|pomeriggio)\\b")
    val time = Regex("(\\d{1,2})(?:[:.](\\d{2})|\\s+(?:y|e|et)\\s+(media|meia|demie|mezza|cuarto|quarto|quart)|\\s+(\\d{2}))?")
    val duration = Regex("(\\d+)\\s*(seg|sec|min)")
}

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
    private var shutdownAfter = false // se apaga cuando termine de despedirse
    private var forceListen = false   // escucha una sola orden aunque suene música (botón de la notificación)
    private var holdUntil = 0L        // no escuchar hasta esta hora (tras poner música)
    private var lastSpokeAt = 0L
    private fun musicMode() = getSharedPreferences("jarvis", MODE_PRIVATE).getBoolean("musicMode", true)
    private val wake = Regex("\\b(jarvis|yarvis|jarbis|garvis|harvis|jarves|yarvi)\\b")
    private lateinit var audio: AudioManager
    private val beepStreams = intArrayOf(AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_SYSTEM)
    private fun muteBeep(on: Boolean) {
        val d = if (on) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE
        beepStreams.forEach { runCatching { audio.adjustStreamVolume(it, d, 0) } }
    }

    // ---------- Idioma ----------
    private val lang: Lang get() = Langs.current(this)
    private fun n() = lang.titles.random()
    /** Frase traducida; el tratamiento (Demi, Dem, Señora...) se agrega al final. */
    private fun tr(key: String, vararg a: Any): String = S.t(lang, key, *a, n())

    companion object { @Volatile var running = false }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        if (i?.action == "LISTEN_NOW") listenNow()
        return super.onStartCommand(i, flags, startId)
    }

    override fun onCreate() {
        super.onCreate()
        running = true
        val ch = "jarvis"
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(ch, "Jarvis", NotificationManager.IMPORTANCE_LOW))
        val notif = Notification.Builder(this, ch).setContentTitle("Jarvis")
            .setContentText("Jarvis").setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_btn_speak_now), "Hablar",
                    PendingIntent.getService(this, 1, Intent(this, JarvisService::class.java).setAction("LISTEN_NOW"), PendingIntent.FLAG_IMMUTABLE)
                ).build()
            )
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
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { resume() }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { resume() }
            fun resume() {
                handler.post {
                    speaking = false
                    lastSpokeAt = System.currentTimeMillis()
                    if (shutdownAfter) stopSelf()
                    else { overlay.orb(if (awaiting) 1 else 0); startListening() }
                }
            }
        })
        say(tr("online"))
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
        // Con música sonando, escuchar la corta (el reconocedor roba el foco de audio): se pausa la escucha
        val now = System.currentTimeMillis()
        if (musicMode() && !forceListen && (now < holdUntil || (now - lastSpokeAt > 2500 && audio.isMusicActive))) {
            recognizer?.cancel()
            overlay.orb(0)
            handler.removeCallbacks(retry)
            handler.postDelayed(retry, 3000)
            return
        }
        muteBeep(true)
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).also { r ->
            r.setRecognitionListener(listener)
            r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.tag)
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
            if (forceListen) { forceListen = false; awaiting = false }
            restart(200)
        }
        override fun onError(e: Int) {
            if (forceListen) { forceListen = false; awaiting = false; overlay.orb(0) }
            restart(if (e == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1500 else 300)
        }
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
        if (cmd.isEmpty()) { awaiting = true; say(tr("listen")); return }
        run(cmd)
    }

    private fun run(cmd: String) {
        // 1) comandos personalizados (editables en la app)
        CommandStore.all(this).firstOrNull { cmd.contains(norm(it.trigger)) }?.let { exec(it, cmd); return }
        // 2) comandos básicos, en cualquier idioma
        val target = Langs.all.firstOrNull { Regex("\\b(${it.nameRx})\\b").containsMatchIn(cmd) }
        when {
            target != null && Rx.langVerb.containsMatchIn(cmd) -> setLanguage(target)
            Rx.shutdown.containsMatchIn(cmd) -> shutdown()
            Rx.answer.containsMatchIn(cmd) -> answerCall()
            Rx.reject.containsMatchIn(cmd) -> endCall()
            Rx.open.containsMatchIn(cmd) -> openApp(cmd.replace(Rx.openStrip, ""))
            Rx.alarm.containsMatchIn(cmd) -> setAlarm(cmd)
            Rx.screenshot.containsMatchIn(cmd) -> screenshot()
            Rx.voiceNote.containsMatchIn(cmd) -> voiceNote(cmd)
            Rx.play.containsMatchIn(cmd) -> {
                val song = cmd.replace(Rx.songStrip, "").replace(Rx.songTail, "").trim()
                if (song.isEmpty()) say(tr("songq")) else playSong(song)
            }
            Rx.search.containsMatchIn(cmd) -> search(cmd.replace(Rx.searchStrip, ""))
            else -> search(cmd) // cualquier pregunta -> internet
        }
    }

    private fun exec(c: Cmd, cmd: String) = when (c.action) {
        Action.SCREENSHOT -> screenshot()
        Action.OPEN_APP -> openApp(norm(c.param))
        Action.HOME -> global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
        Action.BACK -> global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
        Action.VOICE_NOTE -> voiceNote(cmd)
        Action.OPEN_URL -> { launch(Intent(Intent.ACTION_VIEW, Uri.parse(c.param))); say(tr("done")) }
        Action.SPEAK -> say(c.param)
        Action.PLAY_SONG -> playSong(c.param.ifEmpty { cmd })
    }

    // ---------- Acciones ----------
    private fun launch(i: Intent) = startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    /** Botón "Hablar" de la notificación: escucha una orden sin decir "Jarvis", aunque haya música. */
    private fun listenNow() {
        if (shutdownAfter) return
        forceListen = true
        awaiting = true
        handler.removeCallbacks(retry)
        overlay.orb(1)
        startListening()
    }

    private fun setLanguage(l: Lang) {
        Langs.save(this, l.code)
        say(tr("langset"))
    }

    /** Se despide y se apaga solo. Para volver a activarlo hay que abrir la app. */
    private fun shutdown() {
        shutdownAfter = true
        say(tr("bye"))
        handler.postDelayed({ stopSelf() }, if (ttsReady) 8000 else 300)
    }

    private fun global(a: Int) {
        val s = JarvisAccessibility.instance
        if (s == null) say(tr("acc")) else { s.performGlobalAction(a); say(tr("done")) }
    }

    private fun screenshot() {
        val s = JarvisAccessibility.instance ?: return say(tr("acc"))
        overlay.setInvisible(true)
        handler.postDelayed({
            s.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            handler.postDelayed({ overlay.setInvisible(false); say(tr("shot")) }, 1500)
        }, 400)
    }

    private fun openApp(name: String) {
        val pm = packageManager
        val q = name.trim()
        val app = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .firstOrNull { val l = norm(it.loadLabel(pm).toString()); l.length > 2 && (l.contains(q) || q.contains(l)) }
        val i = app?.let { pm.getLaunchIntentForPackage(it.activityInfo.packageName) }
        if (i != null) { launch(i); say(tr("opening", app.loadLabel(pm).toString())) }
        else say(tr("noapp", q))
    }

    private fun hasCallPermission() =
        checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED

    /** Atiende una llamada que está sonando. */
    private fun answerCall() {
        if (!hasCallPermission()) return say(tr("noperm"))
        say(tr("answering"))
        handler.postDelayed({ runCatching { getSystemService(TelecomManager::class.java).acceptRingingCall() } }, 1200)
    }

    /** Rechaza la llamada que suena. */
    private fun endCall() {
        if (!hasCallPermission()) return say(tr("noperm"))
        if (Build.VERSION.SDK_INT < 28) return say(tr("oldandroid"))
        val ok = runCatching { getSystemService(TelecomManager::class.java).endCall() }.getOrDefault(false)
        say(if (ok) tr("done") else tr("nocall"))
    }

    /** Reproduce una canción concreta en YouTube Music (o abre su búsqueda si la app no responde). */
    private fun playSong(q: String) {
        holdUntil = System.currentTimeMillis() + 12000 // da tiempo a que arranque la música
        val i = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
            .setPackage("com.google.android.apps.youtube.music")
            .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            .putExtra(SearchManager.QUERY, q)
        try {
            launch(i); say(tr("playing", q))
        } catch (e: Exception) {
            launch(Intent(Intent.ACTION_VIEW, Uri.parse("https://music.youtube.com/search?q=" + URLEncoder.encode(q, "UTF-8"))))
            say(tr("songsearch", q))
        }
    }

    private fun setAlarm(cmd: String) {
        val m = Rx.time.find(cmd) ?: return say(tr("whattime"))
        var h = m.groupValues[1].toInt()
        val min = when {
            m.groupValues[2].isNotEmpty() -> m.groupValues[2].toInt()
            m.groupValues[3] in listOf("media", "meia", "demie", "mezza") -> 30
            m.groupValues[3] in listOf("cuarto", "quarto", "quart") -> 15
            m.groupValues[4].isNotEmpty() -> m.groupValues[4].toInt()
            else -> 0
        }
        if (Rx.pm.containsMatchIn(cmd) && h < 12) h += 12
        launch(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, h)
            .putExtra(AlarmClock.EXTRA_MINUTES, min).putExtra(AlarmClock.EXTRA_SKIP_UI, true))
        say(tr("alarmset", h, min))
    }

    /** Graba N segundos (por defecto 30). Se pausa la escucha porque el micrófono es uno solo. */
    private fun voiceNote(cmd: String) {
        val m = Rx.duration.find(cmd)
        val secs = m?.let { it.groupValues[1].toInt() * if (it.groupValues[2] == "min") 60 else 1 } ?: 30
        val dir = getExternalFilesDir(Environment.DIRECTORY_MUSIC)
        val f = File(dir, "nota_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".m4a")
        say(tr("recording", secs))
        handler.postDelayed({
            recognizer?.cancel(); recording = true
            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setOutputFile(f.absolutePath); r.prepare(); r.start()
            handler.postDelayed({
                runCatching { r.stop() }; r.release(); recording = false
                say(tr("saved"))
            }, secs * 1000L)
        }, 2500)
    }

    /** Busca en Wikipedia en el idioma activo. Si no hay resultado, abre el navegador con la búsqueda. */
    private fun search(raw: String) {
        val code = lang.code
        val q = raw.replace(Rx.question, "").trim()
        say(tr("searching"))
        Thread {
            val answer = runCatching {
                val url = "https://$code.wikipedia.org/w/api.php?action=query&format=json&prop=extracts&exintro=1&explaintext=1" +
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
                    launch(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?hl=$code&q=" + URLEncoder.encode(raw, "UTF-8"))))
                    say(tr("nosearch"))
                }
            }
        }.start()
    }

    private fun say(t: String) {
        overlay.showJarvis(t)
        if (!ttsReady) return
        overlay.orb(2)
        speaking = true; recognizer?.cancel()
        tts?.language = Langs.locale(lang)
        tts?.speak(t, TextToSpeech.QUEUE_FLUSH, null, "u")
    }
}
