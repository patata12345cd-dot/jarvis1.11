package com.demi.jarvis

import android.Manifest
import android.app.*
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.camera2.CameraCharacteristics
import android.location.Location
import android.location.LocationManager
import android.telephony.SmsManager
import android.hardware.camera2.CameraManager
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
    const val OPEN = "abre|abrir|abri|abrime|abra|lanza|ejecuta|inicia|open|launch|ouvre|ouvrir|apri|aprire"
    const val PLAY = "pon|ponme|poneme|pone|reproduce|reproduci|toca|escuchar|play|toque|coloca|reproduz|joue|mets|metti|riproduci|suona"
    const val SEARCH = "busca|buscame|investiga|search|google|pesquisa|procura|cherche|recherche|cerca"

    val langVerb = Regex("^(habla|hablame|hablar|speak|talk|answer|respond|fala|fale|falar|parle|parler|parla|parlare|cambia|change|muda|mude|passe|passa|idioma|language|langue|lingua)\\b")
    val shutdown = Regex("\\b(apagate|apagarte|desactivate|descansa|goodbye|bye|chau|adios|tchau|adeus|desligate|eteins toi|eteins-toi|au revoir|spegniti|arrivederci|ciao)\\b")
    val shutdownStrict = Regex("^(shut down|shutdown|turn off|power off)( please)?$")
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

    val recStop = Regex("^(para|parar|deja de|dejar de|deten|detener|termina|terminar|finaliza|finalizar|stop|end|ferma|fermare|arrete|arreter|pare|encerra|encerrar)\\b.*(grab|record|gravac|gravar|enregistr|registr)")
    val recVerb = Regex("\\b(graba|grabar|grabame|grabacion|record|recording|gravar|grava|gravacao|enregistre|enregistrer|registra|registrare|registrazione)\\b")
    val screenWord = Regex("\\b(pantalla|screen|tela|ecran|schermo)\\b")
    val translate = Regex("^(traduce|traducir|traduci|traducime|translate|traduz|traduza|traduzir|traduis|traduire|tradurre)\\b")
    val flash = Regex("\\b(linterna|flashlight|torch|lanterna|lampe torche|lanterne|flash)\\b")
    val flashOn = Regex("\\b(enciende|encender|enciendela|prende|prender|prendela|activa|ativa|ativar|liga|ligar|allume|allumer|accendi|accendere|turn on|switch on|on)\\b")
    val flashOff = Regex("\\b(apaga|apagar|apagala|desliga|desligar|eteins|eteindre|spegni|spegnere|turn off|switch off|off)\\b")
    val volume = Regex("\\b(volumen|volume)\\b")
    val volUp = Regex("\\b(sube|subi|subir|aumenta|aumentar|up|raise|increase|alza|alzar|augmente|augmenter|alta|mas|more|louder)\\b")
    val volDown = Regex("\\b(baja|bajar|reduce|reducir|down|lower|decrease|diminui|diminuir|abaixa|abaixar|baisse|baisser|abbassa|abbassare|menos|less|quieter)\\b")
    val mute = Regex("\\b(silencio|silencia|silenciar|mute|muet|muta|mudo)\\b")
    val clock = Regex("(que hora es|what time is it|what is the time|que horas sao|qual e a hora|quelle heure est|che ora e|che ore sono)")
    val help = Regex("(que puedes hacer|que podes hacer|que sabes hacer|what can you do|what do you do|que peux tu faire|que sais tu faire|cosa sai fare|cosa puoi fare|o que voce faz|o que voce pode fazer|\\bayuda\\b|\\bhelp\\b|\\bajuda\\b|\\baide\\b|\\baiuto\\b)")
    val manageVerb = Regex("\\b(agregar|agrega|agregame|anadir|anade|crear|crea|nueva|nuevo|modificar|modifica|editar|edita|cambiar|personalizar|personaliza|configurar|mejorar|mejora|ver|mostrar|muestra|muestrame|lista|listar|add|create|new|edit|customize|configure|improve|show|list|see|adicionar|criar|melhorar|ajouter|creer|modifier|personnaliser|ameliorer|montrer|afficher|aggiungere|creare|modificare|personalizzare|migliorare|mostra)\\b")
    val manageNoun = Regex("\\b(funcion|funciones|comando|comandos|function|functions|command|commands|funcao|funcoes|fonction|fonctions|funzione|funzioni|app|aplicacion|application|aplicativo|applicazione)\\b")

    val cancel = Regex("\\b(cancela|cancelar|cancele|cancel|annule|annuler|annulla|detente|alto)\\b")
    val reply = Regex("^(respondele|responder|responde|reply|responda|reponds|repondre|rispondi|rispondere)\\b")
    val ignore = Regex("^(ignora|ignorar|ignore|ignorer|dismiss)\\b")
    val conv = Regex("(modo|mode|modalita)\\s+(de\\s+)?(conversacion|conversation|conversa|conversazione)|hablemos|conversemos|let s talk")
    val convOff = Regex("(termina|terminar|salir|sal|desactiva|desactivar|apaga|fin|stop|end|encerrar|terminer|fine|quit|exit).*(conversa|conversation|conversazione)|(conversa|conversation|conversazione).*\\boff\\b")
    val drivingWord = Regex("\\b(conduccion|conducir|manejo|manejando|driving|drive|conducao|conduite|guida)\\b")
    val modeWord = Regex("\\b(modo|mode|modalita)\\b")
    val offWord = Regex("\\b(sal|salir|desactiva|desactivar|apaga|apagar|termina|terminar|fin|off|stop|quita|exit|desliga|desligar|desactive|quitte|disattiva|esci)\\b")
    val emergency = Regex("\\b(emergencia|emergency|urgencia|urgence|emergenza|socorro|auxilio)\\b")

    private fun cat(c: String) = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, c)
    /** Apps "de sistema" que se piden por categoría o ajuste, sin importar la marca del teléfono. */
    val aliases: List<Pair<Regex, () -> Intent>> = listOf(
        Regex("\\b(ajustes|configuracion|configuraciones|settings|configuracoes|parametres|impostazioni)\\b") to { Intent(Settings.ACTION_SETTINGS) },
        Regex("\\b(wifi|wi fi|wi-fi)\\b") to { Intent(Settings.ACTION_WIFI_SETTINGS) },
        Regex("\\bbluetooth\\b") to { Intent(Settings.ACTION_BLUETOOTH_SETTINGS) },
        Regex("\\b(camara|camera|fotocamera|appareil photo)\\b") to { Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA) },
        Regex("\\b(galeria|gallery|galerie|galleria|fotos|photos|fotografias)\\b") to { cat(Intent.CATEGORY_APP_GALLERY) },
        Regex("\\b(calculadora|calculator|calculatrice|calcolatrice)\\b") to { cat(Intent.CATEGORY_APP_CALCULATOR) },
        Regex("\\b(calendario|calendar|agenda|calendrier)\\b") to { cat(Intent.CATEGORY_APP_CALENDAR) },
        Regex("\\b(mapas|mapa|maps|carte|mappe)\\b") to { cat(Intent.CATEGORY_APP_MAPS) },
        Regex("\\b(musica|music|musique)\\b") to { cat(Intent.CATEGORY_APP_MUSIC) },
        Regex("\\b(mensajes|messages|sms|mensagens|messaggi)\\b") to { cat(Intent.CATEGORY_APP_MESSAGING) },
        Regex("\\b(correo|email|e mail|mail|courriel)\\b") to { cat(Intent.CATEGORY_APP_EMAIL) },
        Regex("\\b(navegador|browser|internet|navigateur|navigatore)\\b") to { cat(Intent.CATEGORY_APP_BROWSER) },
        Regex("\\b(contactos|contacts|contatos|contatti)\\b") to { cat(Intent.CATEGORY_APP_CONTACTS) },
        Regex("\\b(telefono|phone|telefone|dialer)\\b") to { Intent(Intent.ACTION_DIAL) },
        Regex("\\b(reloj|clock|relogio|horloge|orologio)\\b") to { Intent(AlarmClock.ACTION_SHOW_ALARMS) },
    )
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
    private var convUntil = 0L        // modo conversación activo hasta esta hora
    private var emergencyPending = false
    private var quiet = false         // durante una rutina no se habla cada paso
    private var replyAction: Notification.Action? = null
    private var replyFrom = ""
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

    companion object {
        @Volatile var running = false
        @Volatile var instance: JarvisService? = null
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        if (i?.action == "LISTEN_NOW") listenNow()
        return super.onStartCommand(i, flags, startId)
    }

    override fun onCreate() {
        super.onCreate()
        running = true
        instance = this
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
        instance = null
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
            if (awaiting || emergencyPending || inConversation() || wake.containsMatchIn(norm(t))) { overlay.showUser(t); overlay.orb(1) }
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
        val viaConv = m == null && !awaiting && !emergencyPending && inConversation()
        val cmd = when {
            m != null -> text.substring(m.range.last + 1).trim(' ', ',', '.')
            awaiting || emergencyPending || inConversation() -> text
            else -> return
        }
        val rawCmd = if (m != null) raw.substring(minOf(m.range.last + 1, raw.length)).trim(' ', ',', '.') else raw.trim()
        awaiting = false
        overlay.showUser(raw)
        if (cmd.isEmpty()) { awaiting = true; say(tr("listen")); return }
        if (inConversation()) convUntil = System.currentTimeMillis() + 90_000
        run(cmd, viaConv, rawCmd)
    }

    private fun inConversation() = System.currentTimeMillis() < convUntil

    private fun run(cmd: String, viaConv: Boolean = false, rawCmd: String = cmd) {
        // 1) comandos personalizados (editables en la app)
        CommandStore.all(this).firstOrNull { cmd.contains(norm(it.trigger)) }?.let { exec(it, cmd); return }
        // 2) comandos básicos, en cualquier idioma
        val target = Langs.all.firstOrNull { Regex("\\b(${it.nameRx})\\b").containsMatchIn(cmd) }
        when {
            emergencyPending && Rx.cancel.containsMatchIn(cmd) -> cancelEmergency()
            replyAction != null && Rx.reply.containsMatchIn(cmd) -> sendReply(rawCmd.substringAfter(" ", ""))
            replyAction != null && Rx.ignore.containsMatchIn(cmd) -> { replyAction = null; say(tr("done")) }
            Rx.convOff.containsMatchIn(cmd) -> { convUntil = 0L; say(tr("convoff")) }
            Rx.conv.containsMatchIn(cmd) -> startConversation()
            Rx.drivingWord.containsMatchIn(cmd) && Rx.modeWord.containsMatchIn(cmd) -> setDriving(!Rx.offWord.containsMatchIn(cmd))
            Rx.emergency.containsMatchIn(cmd) && cmd.split(" ").size <= 4 -> emergency()
            target != null && Rx.langVerb.containsMatchIn(cmd) -> setLanguage(target)
            Rx.recStop.containsMatchIn(cmd) -> stopScreenRecord()
            Rx.screenWord.containsMatchIn(cmd) && Rx.recVerb.containsMatchIn(cmd) -> startScreenRecord()
            Rx.translate.containsMatchIn(cmd) -> translateScreen(cmd)
            Rx.flash.containsMatchIn(cmd) -> flashlight(cmd)
            Rx.shutdown.containsMatchIn(cmd) || Rx.shutdownStrict.containsMatchIn(cmd) -> shutdown()
            Rx.answer.containsMatchIn(cmd) -> answerCall()
            Rx.reject.containsMatchIn(cmd) -> endCall()
            (Rx.volume.containsMatchIn(cmd) && (Rx.volUp.containsMatchIn(cmd) || Rx.volDown.containsMatchIn(cmd))) || Rx.mute.containsMatchIn(cmd) -> volume(cmd)
            Rx.clock.containsMatchIn(cmd) -> tellTime()
            Rx.help.containsMatchIn(cmd) && cmd.split(" ").size <= 6 -> helpList()
            Rx.open.containsMatchIn(cmd) -> openApp(cmd.replace(Rx.openStrip, ""))
            Rx.manageVerb.containsMatchIn(cmd) && Rx.manageNoun.containsMatchIn(cmd) && cmd.split(" ").size <= 8 -> showFunctions()
            Rx.alarm.containsMatchIn(cmd) -> setAlarm(cmd)
            Rx.screenshot.containsMatchIn(cmd) -> screenshot()
            Rx.voiceNote.containsMatchIn(cmd) -> voiceNote(cmd)
            Rx.play.containsMatchIn(cmd) -> {
                val song = cmd.replace(Rx.songStrip, "").replace(Rx.songTail, "").trim()
                if (song.isEmpty()) say(tr("songq")) else playSong(song)
            }
            Rx.search.containsMatchIn(cmd) -> search(cmd.replace(Rx.searchStrip, ""))
            else -> if (!viaConv || cmd.split(" ").size >= 3) { // en modo conversación se ignoran ruidos de 1-2 palabras
                if (JarvisAiClient.backendUrl(this).isBlank()) search(cmd) else askGemini(cmd) // sin servidor Gemini: Wikipedia
            }
        }
    }

    /** Envía las preguntas generales al cerebro Gemini y conserva el contexto local. */
    private fun askGemini(prompt: String) {
        overlay.showJarvis("Consultando JARVIS CORE…", 30000L)
        JarvisAiClient.ask(this, prompt) { answer, error ->
            if (alive) {
                if (!answer.isNullOrBlank()) {
                    // En voz alta, solo lo esencial (corta en una oración completa); el texto entero queda en pantalla
                    val head = answer.take(380)
                    val cut = head.lastIndexOfAny(charArrayOf('.', '!', '?'))
                    val spoken = if (answer.length > 380 && cut > 80) head.substring(0, cut + 1) else head
                    say(spoken, answer.take(700))
                } else say(error ?: "No pude obtener una respuesta de Gemini.")
            }
        }
    }

    private fun exec(c: Cmd, cmd: String) {
        when (c.action) {
            Action.SCREENSHOT -> screenshot()
            Action.OPEN_APP -> openApp(norm(c.param))
            Action.HOME -> global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
            Action.BACK -> global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
            Action.VOICE_NOTE -> voiceNote(if (c.param.isNotEmpty() && c.param.all { it.isDigit() }) "${c.param} segundos" else cmd)
            Action.OPEN_URL -> { launch(Intent(Intent.ACTION_VIEW, Uri.parse(c.param))); say(tr("done")) }
            Action.SPEAK -> say(c.param, force = true)
            Action.PLAY_SONG -> playSong(c.param.ifEmpty { cmd })
            Action.RECORD_SCREEN -> startScreenRecord()
            Action.STOP_RECORD -> stopScreenRecord()
            Action.TRANSLATE_SCREEN -> translateScreen(norm(c.param.ifEmpty { cmd }))
            Action.FLASH_ON -> flashlight("on")
            Action.FLASH_OFF -> flashlight("off")
            Action.VOLUME_UP -> volume("up")
            Action.VOLUME_DOWN -> volume("down")
            Action.MUTE -> volume("mute")
            Action.TELL_TIME -> tellTime()
            Action.SET_ALARM -> setAlarm(c.param.ifEmpty { cmd })
            Action.SEARCH -> search(c.param.ifEmpty { cmd })
            Action.ANSWER_CALL -> answerCall()
            Action.REJECT_CALL -> endCall()
            Action.SET_LANGUAGE -> Langs.all.firstOrNull { it.code == c.param.trim().lowercase() }?.let { setLanguage(it) }
            Action.SHUTDOWN -> shutdown()
            Action.SHOW_FUNCTIONS -> showFunctions()
            Action.ROUTINE -> runRoutine(c.param)
            Action.CONVERSATION_ON -> startConversation()
            Action.CONVERSATION_OFF -> { convUntil = 0L; say(tr("convoff")) }
            Action.DRIVING_ON -> setDriving(true)
            Action.DRIVING_OFF -> setDriving(false)
            Action.EMERGENCY -> emergency()
        }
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

    // ---------- Grabar pantalla ----------
    private fun startScreenRecord() {
        if (RecorderService.recording) return say(tr("recbusy"))
        if (!Settings.canDrawOverlays(this)) return say(tr("recoverlay"))
        say(tr("recstart"))
        handler.postDelayed({ launch(Intent(this, ScreenRecordActivity::class.java)) }, 1800)
    }

    private fun stopScreenRecord() {
        if (!RecorderService.recording) return say(tr("recnone"))
        say(tr("recstop"))
        startService(Intent(this, RecorderService::class.java).setAction(RecorderService.STOP))
    }

    // ---------- Traducir lo que hay en pantalla ----------
    private fun translateScreen(cmd: String) {
        val acc = JarvisAccessibility.instance ?: return say(tr("acc"))
        val target = Langs.all.firstOrNull { Regex("\\b(${it.nameRx})\\b").containsMatchIn(cmd) } ?: lang
        val text = acc.screenText().take(1200)
        if (text.isBlank()) return say(tr("noscreentext"))
        say(tr("translating"))
        Thread {
            val result = runCatching { Translator.translate(text, target.code) }.getOrDefault("")
            handler.post {
                if (result.isBlank()) say(tr("transfail"))
                else say(result.take(300), result.take(500), target)
            }
        }.start()
    }

    // ---------- Linterna, volumen y hora ----------
    private var torchOn = false

    private fun flashlight(cmd: String) {
        val cm = getSystemService(CameraManager::class.java)
        val id = runCatching {
            cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        }.getOrNull() ?: return say(tr("noflash"))
        torchOn = when {
            Rx.flashOff.containsMatchIn(cmd) -> false
            Rx.flashOn.containsMatchIn(cmd) -> true
            else -> !torchOn
        }
        runCatching { cm.setTorchMode(id, torchOn) }
        say(tr("done"))
    }

    private fun volume(cmd: String) {
        val s = AudioManager.STREAM_MUSIC
        when {
            Rx.mute.containsMatchIn(cmd) -> audio.adjustStreamVolume(s, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
            Rx.volDown.containsMatchIn(cmd) -> repeat(3) { audio.adjustStreamVolume(s, AudioManager.ADJUST_LOWER, if (it == 2) AudioManager.FLAG_SHOW_UI else 0) }
            else -> repeat(3) { audio.adjustStreamVolume(s, AudioManager.ADJUST_RAISE, if (it == 2) AudioManager.FLAG_SHOW_UI else 0) }
        }
        say(tr("done"))
    }

    private fun tellTime() {
        say(tr("time", SimpleDateFormat("HH:mm", Locale.US).format(Date())))
    }

    /** "¿Qué podés hacer?": lo dice y lo muestra en el cuadro azul. */
    private fun helpList() {
        val t = tr("help")
        say(t, t)
    }

    /** "Quiero agregar funciones": abre la app en la lista de funciones. */
    private fun showFunctions() {
        say(tr("showfn"))
        launch(Intent(this, MainActivity::class.java).putExtra("goto", "functions"))
    }

    // ---------- Rutinas: varias acciones con una orden ----------
    private fun parseStep(step: String): Cmd? {
        val name = norm(step.substringBefore(":"))
        val arg = if (step.contains(":")) step.substringAfter(":").trim() else ""
        return when (name) {
            "abrir", "app" -> Cmd("", Action.OPEN_APP, arg)
            "captura" -> Cmd("", Action.SCREENSHOT)
            "linterna" -> Cmd("", if (norm(arg) in listOf("off", "apagar", "apagada")) Action.FLASH_OFF else Action.FLASH_ON)
            "volumen+" -> Cmd("", Action.VOLUME_UP)
            "volumen-" -> Cmd("", Action.VOLUME_DOWN)
            "silencio" -> Cmd("", Action.MUTE)
            "hora" -> Cmd("", Action.TELL_TIME)
            "cancion" -> Cmd("", Action.PLAY_SONG, arg)
            "decir" -> Cmd("", Action.SPEAK, arg)
            "web" -> Cmd("", Action.OPEN_URL, arg)
            "alarma" -> Cmd("", Action.SET_ALARM, arg)
            "inicio" -> Cmd("", Action.HOME)
            "atras" -> Cmd("", Action.BACK)
            "grabar" -> Cmd("", Action.RECORD_SCREEN)
            "parar" -> Cmd("", Action.STOP_RECORD)
            "traducir" -> Cmd("", Action.TRANSLATE_SCREEN, arg)
            "idioma" -> Cmd("", Action.SET_LANGUAGE, arg)
            "buscar" -> Cmd("", Action.SEARCH, arg)
            "conduccion" -> Cmd("", if (norm(arg) == "off") Action.DRIVING_OFF else Action.DRIVING_ON)
            else -> null
        }
    }

    private fun runRoutine(param: String) {
        val steps = param.split(";").map { it.trim() }.filter { it.isNotEmpty() }
        if (steps.isEmpty()) return say(tr("routineempty"))
        quiet = true
        var t = 0L
        for (st in steps) {
            if (norm(st.substringBefore(":")) == "esperar") {
                t += (st.substringAfter(":", "3").trim().toLongOrNull() ?: 3L) * 1000L
                continue
            }
            val c = parseStep(st) ?: continue
            handler.postDelayed({ exec(c, "") }, t)
            t += 2500L
        }
        handler.postDelayed({ quiet = false; say(tr("done")) }, t + 500L)
    }

    // ---------- Modo conversación ----------
    private fun startConversation() {
        convUntil = System.currentTimeMillis() + 90_000
        say(tr("convon"))
    }

    // ---------- Modo conducción ----------
    fun drivingMode() = getSharedPreferences("jarvis", MODE_PRIVATE).getBoolean("driving", false)

    private fun setDriving(on: Boolean) {
        getSharedPreferences("jarvis", MODE_PRIVATE).edit().putBoolean("driving", on).apply()
        if (!on) return say(tr("drvoff"))
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: ""
        if (!enabled.contains(packageName)) {
            say(tr("drvnoaccess"))
            handler.postDelayed({ launch(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }, 2500)
        } else say(tr("drvon"))
    }

    /** Lo llama NotifService cuando llega un mensaje y el modo conducción está activo. */
    fun onIncomingMessage(from: String, text: String, action: Notification.Action?) {
        handler.post {
            val mode = audio.mode
            if (mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION) return@post
            replyAction = action
            replyFrom = from
            val spoken = tr("msgfrom", from, text.take(200)) + if (action != null) " " + tr("msgreply") else ""
            say(spoken, "$from: ${text.take(200)}")
        }
    }

    private fun sendReply(msg: String) {
        val a = replyAction
        val ris = a?.remoteInputs
        if (a == null || ris.isNullOrEmpty() || msg.isBlank()) return say(tr("noreply"))
        val i = Intent()
        val b = Bundle().apply { putCharSequence(ris[0].resultKey, msg) }
        RemoteInput.addResultsToIntent(ris, i, b)
        val ok = runCatching { a.actionIntent.send(this, 0, i) }.isSuccess
        if (ok) { replyAction = null; say(tr("replysent", replyFrom)) } else say(tr("noreply"))
    }

    // ---------- Modo emergencia ----------
    private fun emContacts() = (getSharedPreferences("jarvis", MODE_PRIVATE).getString("emContacts", "") ?: "")
        .split(",", ";").map { it.replace(" ", "").trim() }.filter { it.isNotEmpty() }

    private fun emergency() {
        if (emContacts().isEmpty()) return say(tr("emnocontacts"))
        if (checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) return say(tr("emnoperm"))
        emergencyPending = true
        say(tr("emstart"))
        handler.postDelayed({ if (emergencyPending) sendEmergency() }, 11000)
    }

    private fun cancelEmergency() {
        emergencyPending = false
        say(tr("emcancel"))
    }

    private fun lastLocation(): Location? {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return null
        val lm = getSystemService(LocationManager::class.java)
        return runCatching {
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.time }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun smsManager(): SmsManager =
        if (Build.VERSION.SDK_INT >= 31) getSystemService(SmsManager::class.java) else SmsManager.getDefault()

    private fun sendEmergency() {
        emergencyPending = false
        val loc = lastLocation()
        val link = if (loc != null) "https://maps.google.com/?q=${loc.latitude},${loc.longitude}" else ""
        val text = S.t(lang, "emsms", link).trim()
        val sms = smsManager()
        emContacts().forEach { n -> runCatching { sms.sendMultipartTextMessage(n, null, sms.divideMessage(text), null, null) } }
        say(tr("emsent"))
        val num = getSharedPreferences("jarvis", MODE_PRIVATE).getString("emNumber", "911").orEmpty().ifBlank { "911" }
        launch(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$num")))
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
        val q = name.replace(Regex("\\s+(por favor|please|pf)$"), "").trim()
        val qq = q.replace(" ", "")
        if (qq.length < 2) return say(tr("noapp", q))
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        fun score(label: String): Int {
            val l = norm(label).replace(" ", "")
            return when {
                l == qq -> 100
                l.startsWith(qq) -> 80
                l.length > 2 && qq.startsWith(l) -> 70
                l.contains(qq) -> 60
                l.length > 3 && qq.contains(l) -> 50
                else -> 0
            }
        }
        val best = apps.maxByOrNull { score(it.loadLabel(pm).toString()) }
        val bestScore = if (best == null) 0 else score(best.loadLabel(pm).toString())
        fun launchBest(): Boolean {
            val b = best ?: return false
            val i = pm.getLaunchIntentForPackage(b.activityInfo.packageName) ?: return false
            launch(i); say(tr("opening", b.loadLabel(pm).toString())); return true
        }
        if (bestScore >= 80 && launchBest()) return
        val alias = Rx.aliases.firstOrNull { it.first.containsMatchIn(q) }?.second
        if (alias != null && runCatching { launch(alias()) }.isSuccess) { say(tr("opening", q)); return }
        if (bestScore > 0 && launchBest()) return
        say(tr("noapp", q))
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

    /** t = lo que dice en voz alta; shown = lo que muestra en el cuadro; speakIn = idioma de la voz. */
    private fun say(t: String, shown: String = t, speakIn: Lang = lang, force: Boolean = false) {
        overlay.showJarvis(shown, if (shown.length > 120) 25000L else 10000L)
        if (!ttsReady || (quiet && !force)) return
        overlay.orb(2)
        speaking = true; recognizer?.cancel()
        tts?.language = Langs.locale(speakIn)
        tts?.speak(t, TextToSpeech.QUEUE_FLUSH, null, "u")
    }
}
