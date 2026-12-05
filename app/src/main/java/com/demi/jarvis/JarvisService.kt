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
import android.content.ComponentName
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.ExifInterface
import android.media.MediaMetadata
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.util.Base64
import android.view.KeyEvent
import org.json.JSONObject
import java.io.ByteArrayOutputStream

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


    // ---- Versión 4.0 ----
    private const val VERBS_CALL = "llama|llamar|llamame|llamale|llamalo|telefonea|call|phone|ring|ligue|ligar|liga|telefone|appelle|appeler|telephone|chiama|chiamare|telefona"
    val callVerb = Regex("^($VERBS_CALL)\\b")
    val nameStrip = Regex("^(a la |al |a |to |para |pour |per )?(mi |my |ma |mon |mia |mio |meu |minha )?")
    val sendVerb = Regex("^(manda|mandame|mandale|mandar|envia|enviame|enviale|enviar|escribe|escribele|escribir|send|text|message|whatsapp|wasap|envoie|envoyer|ecris|ecrire|invia|inviare|scrivi|scrivere|mande|envie|escreve|escreva)\\b")
    val sendSplit = Regex("(?:\\s(?:diciendo|dicendo|saying|that|dizendo|disant|que|di)\\s+|\\s*:\\s*)")
    val sendNameStrip = Regex("^(un |una |el |le |o |the |a |um |uma |une |il |lo )?(mensaje |mensagem |message |messaggio |sms |texto |text |whatsapp |wasap |wapp )?(de |por |via |on |par |su |sur )?(sms |whatsapp |wasap |texto )?(a |al |para |to |pour |a la |per )?(mi |my |ma |mon |mia |mio )?")
    val sendNameTail = Regex("\\s+(por|via|on|en|par|su) (sms|whatsapp|wasap|texto|text)$")
    val whatsappWord = Regex("whatsapp|wasap|wapp|guasap")

    val remindVerb = Regex("^(recuerdame|recordame|recuerda me|recordarme|avisame|remind me|reminder|rappelle moi|rappelle-moi|lembra me|lembra-me|lembre me|ricordami|ricorda mi)\\b")
    val halfHour = Regex("(media hora|half an hour|mezz ora|mezz'ora|meia hora|demi heure|une demi heure)")
    val relTime = Regex("(?:en|in|dentro de|dans|tra|fra|daqui a|em)\\s+(\\d+|un|una|uma|one|an?)\\s+(hora|horas|hour|hours|heure|heures|ora|ore|minuto|minutos|minute|minutes|min|mins|minuti|segundo|segundos|second|seconds|seg|secs|sec|seconde|secondes|secondi)\\b")
    val absTime = Regex("\\b(?:a las|a la|at|as|alle|a|ore|vers)\\s+(\\d{1,2})(?:[:.h](\\d{2}))?\\s*(am|pm|a m|p m|de la manana|de la tarde|de la noche|da manha|da tarde|da noite|du matin|de l apres midi|du soir|di mattina|del pomeriggio|di sera)?")
    val tomorrow = Regex("(?<!de la )\\b(manana|tomorrow|amanha|demain|domani)\\b")
    val remindLead = Regex("^(me |de |que |to |that |d |di |de que |of )+")

    val noteAdd = Regex("^(anota|anotame|anotar|apunta|apuntame|apuntar|toma nota|tome nota|guarda una nota|crea una nota|take a note|take note|note that|note down|write down|make a note|annota|annotami|prends note|note que|anote|nota que)\\b\\s*(que |de |that |:|di |disant |dizendo )?")
    val noteRead = Regex("\\b(lee|leeme|leer|dime|decime|read|show|lis|leggi|le)\\s+(todas )?(mis |my |les |le |i |as |tus )?(notas|notes|apuntes|anotacoes|note)\\b")
    val noteClear = Regex("\\b(borra|borrar|elimina|eliminar|delete|clear|erase|apaga|apague|supprime|cancella|limpia|vacia)\\s+(todas )?(mis |my |les |le |i |as |tus )?(notas|notes|apuntes|anotacoes|note)\\b")

    val weather = Regex("\\b(clima|tiempo|weather|meteo|previsao|temperatura|temperature|pronostico|forecast|previsions|previsioni|llover|lluvia|llueve|rain|raining|chuva|pleuvoir|pleut|pluie|pioggia|piovere|piove|paraguas|umbrella|parapluie|ombrello)\\b")
    val weatherCity = Regex("\\b(?:en|in|em|au|di|nel|sur|de|for|para)\\s+(?!hoy\\b|today\\b|manana\\b|tomorrow\\b|ahora\\b|now\\b)(.+)$")
    val timeWords = Regex("(\\s+(hoy|today|manana|tomorrow|ahora|now|hoje|oggi|domani|amanha|demain|aujourd hui|esta noche|tonight))+$")
    val battery = Regex("\\b(bateria|battery|batterie|batteria)\\b")
    val storage = Regex("\\b(almacenamiento|espacio libre|espacio disponible|storage|espaco livre|espace libre|stockage|spazio libero|memoria libre)\\b")

    val mediaPause = Regex("^(pausa|pausar|pause|reanuda|reanudar|resume|continua|continuar|continue|segue|reprends|riprendi)\\b|\\b(para|deten|detene|stop|ferma|arrete|pare|silencia|pausa|pause)\\s+(la |el |the |a |o |le )?(musica|music|cancion|song|musique|canzone)\\b")
    val mediaNext = Regex("\\b(siguiente|proxima|proximo|next|skip|salta|saltar|suivante|prochaine|prossima|seguinte)\\b")
    val mediaPrev = Regex("\\b(anterior|previous|precedente|precedent|prev)\\b")
    val nowPlaying = Regex("(que suena|que esta sonando|que cancion es|que cancion suena|que musica es|que tema es|what.?s playing|what is playing|what song|qual musica|que musica esta|quelle chanson|quelle musique|che canzone|cosa suona|che musica)")
    val look = Regex("(que es esto|que es eso|que es lo que veo|que ves|que estas viendo|mira esto|mira eso|what.?s (this|that)|what is (this|that)|what do you see|what am i looking at|look at this|describe esto|describe lo que ves|que e isso|que e isto|o que voce ve|qu est ce que c est|qu est ce que tu vois|che cos e questo|che cosa vedi|cosa vedi)")
    val natOn = Regex("\\b(voz|voice|voix|voce)\\s+(natural|gemini|realista|real|humana|naturale|naturelle)\\b|\\b(natural|naturale|naturelle)\\s+(voice|voz|voix|voce)\\b")
    val natOff = Regex("\\b(voz|voice|voix|voce)\\s+(del sistema|de sistema|system|clasica|classic|normal|robot|robotica|classique|di sistema)\\b|\\b(system|classic|normal)\\s+voice\\b")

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
    private var infoSpoken = false    // una acción de Groq ya dijo su resultado en voz alta
    private var pendingLook = ""      // pregunta que acompaña a la foto de la cámara
    @Volatile private var naturalActive = false
    @Volatile private var speakToken = 0
    @Volatile private var currentTrack: AudioTrack? = null
    private fun naturalVoice() = getSharedPreferences("jarvis", MODE_PRIVATE).getBoolean("natural", false)
    private fun musicMode() = getSharedPreferences("jarvis", MODE_PRIVATE).getBoolean("musicMode", true)
    private var wakeCache: Regex? = null
    private var wakeKey = ""
    /** Palabra de activación: "Jarvis" y sus variantes, más las que pongas en la app. */
    private val wake: Regex get() {
        val extra = getSharedPreferences("jarvis", MODE_PRIVATE).getString("wakeWord", "").orEmpty()
        val cached = wakeCache
        if (cached != null && extra == wakeKey) return cached
        wakeKey = extra
        val words = extra.split(",", ";").map { norm(it) }.filter { it.length >= 3 }.map { Regex.escape(it) }
        val alt = (listOf("jarvis|yarvis|jarbis|garvis|harvis|jarves|yarvi") + words).joinToString("|")
        return Regex("\\b($alt)\\b").also { wakeCache = it }
    }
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
        when (i?.action) {
            "LISTEN_NOW" -> listenNow()
            "MEDIA_PLAY_PAUSE" -> mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, false)
            "MEDIA_NEXT" -> mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT, false)
        }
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
            .addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_media_pause), "Pausa",
                    PendingIntent.getService(this, 2, Intent(this, JarvisService::class.java).setAction("MEDIA_PLAY_PAUSE"), PendingIntent.FLAG_IMMUTABLE)
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_media_next), "Siguiente",
                    PendingIntent.getService(this, 3, Intent(this, JarvisService::class.java).setAction("MEDIA_NEXT"), PendingIntent.FLAG_IMMUTABLE)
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
                handler.post { if (!naturalActive) finishSpeaking() }
            }
        })
        say(tr("online"))
    }

    override fun onDestroy() {
        alive = false
        running = false
        instance = null
        muteBeep(false)
        stopNatural()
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
        val msgReq = parseMessage(cmd, rawCmd)
        val noteMatch = Rx.noteAdd.find(cmd)
        when {
            emergencyPending && Rx.cancel.containsMatchIn(cmd) -> cancelEmergency()
            replyAction != null && Rx.reply.containsMatchIn(cmd) -> sendReply(rawCmd.substringAfter(" ", ""))
            replyAction != null && Rx.ignore.containsMatchIn(cmd) -> { replyAction = null; say(tr("done")) }
            Rx.callVerb.containsMatchIn(cmd) -> callContact(cmd.replace(Rx.callVerb, "").trim())
            msgReq != null -> sendMessageTo(msgReq.name, msgReq.body, msgReq.whatsapp, rawCmd)
            Rx.remindVerb.containsMatchIn(cmd) -> reminderFromSpeech(cmd)
            noteMatch != null -> {
                val body = rawAfter(cmd, rawCmd, noteMatch.range.last + 1)
                if (body.isBlank()) say(tr("noteq")) else addNote(body)
            }
            Rx.noteClear.containsMatchIn(cmd) -> clearNotes()
            Rx.noteRead.containsMatchIn(cmd) -> readNotes()
            Rx.look.containsMatchIn(cmd) -> lookWithCamera(rawCmd)
            Rx.nowPlaying.containsMatchIn(cmd) -> nowPlaying()
            Rx.natOn.containsMatchIn(cmd) -> setNatural(true)
            Rx.natOff.containsMatchIn(cmd) -> setNatural(false)
            Rx.convOff.containsMatchIn(cmd) -> { convUntil = 0L; say(tr("convoff")) }
            Rx.conv.containsMatchIn(cmd) -> startConversation()
            Rx.drivingWord.containsMatchIn(cmd) && Rx.modeWord.containsMatchIn(cmd) -> setDriving(!Rx.offWord.containsMatchIn(cmd))
            Rx.emergency.containsMatchIn(cmd) && cmd.split(" ").size <= 4 -> emergency()
            target != null && Rx.langVerb.containsMatchIn(cmd) -> setLanguage(target)
            Rx.recStop.containsMatchIn(cmd) -> stopScreenRecord()
            Rx.screenWord.containsMatchIn(cmd) && Rx.recVerb.containsMatchIn(cmd) -> startScreenRecord()
            Rx.translate.containsMatchIn(cmd) -> translateScreen(cmd)
            Rx.flash.containsMatchIn(cmd) -> flashlight(cmd)
            Rx.weather.containsMatchIn(cmd) && cmd.split(" ").size <= 9 -> weather(weatherCity(cmd))
            Rx.battery.containsMatchIn(cmd) && cmd.split(" ").size <= 8 -> batteryInfo()
            Rx.storage.containsMatchIn(cmd) && cmd.split(" ").size <= 8 -> storageInfo()
            Rx.mediaPause.containsMatchIn(cmd) && cmd.split(" ").size <= 6 -> mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            Rx.mediaNext.containsMatchIn(cmd) && cmd.split(" ").size <= 4 -> mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            Rx.mediaPrev.containsMatchIn(cmd) && cmd.split(" ").size <= 4 -> mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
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

    /** Envía la consulta al cerebro Gemini: puede responder con texto y/o pedir acciones del teléfono. */
    private fun askGemini(prompt: String, image: String? = null) {
        overlay.showJarvis("Consultando JARVIS CORE…", 30000L)
        JarvisAiClient.ask(this, prompt, image) { r ->
            if (!alive) return@ask
            when {
                r.actions.isNotEmpty() -> runAiActions(r.actions, r.reply)
                !r.reply.isNullOrBlank() -> speakAnswer(r.reply)
                else -> say(r.error ?: "No pude obtener una respuesta de Gemini.")
            }
        }
    }

    /** En voz alta, solo lo esencial (corta en una oración completa); el texto entero queda en pantalla. */
    private fun speakAnswer(answer: String) {
        val head = answer.take(380)
        val cut = head.lastIndexOfAny(charArrayOf('.', '!', '?'))
        val spoken = if (answer.length > 380 && cut > 80) head.substring(0, cut + 1) else head
        say(spoken, answer.take(700))
    }

    // ---------- Acciones que pide Gemini (function calling) ----------
    private fun runAiActions(actions: List<AiAction>, reply: String?) {
        quiet = true
        infoSpoken = false
        var t = 0L
        for (a in actions.take(6)) {
            handler.postDelayed({ execAi(a) }, t)
            t += 1500L
        }
        handler.postDelayed({
            quiet = false
            if (!infoSpoken) {
                if (!reply.isNullOrBlank()) speakAnswer(reply) else say(tr("done"))
            }
        }, t + 300L)
    }

    private fun execAi(a: AiAction) {
        val g = a.args
        when (a.name) {
            "set_alarm" -> setAlarmAt(g.optInt("hour"), g.optInt("minute"))
            "set_reminder" -> scheduleReminder(
                System.currentTimeMillis() + maxOf(1L, g.optLong("minutes_from_now", 1L)) * 60_000L,
                g.optString("text").ifBlank { S.t(lang, "remdef") }
            )
            "open_app" -> openApp(norm(g.optString("name")))
            "play_song" -> playSong(g.optString("query"))
            "call_contact" -> callContact(norm(g.optString("name")))
            "send_message" -> sendMessageTo(norm(g.optString("contact")), g.optString("text"), g.optString("via").lowercase().contains("whats"))
            "save_note" -> addNote(g.optString("text"))
            "read_notes" -> readNotes()
            "get_weather" -> weather(norm(g.optString("city")))
            "get_battery" -> batteryInfo()
            "get_storage" -> storageInfo()
            "media_control" -> when (g.optString("action")) {
                "next" -> mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
                "previous" -> mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                "now_playing" -> nowPlaying()
                else -> mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            }
            "flashlight" -> flashlight(if (g.optBoolean("on", true)) "on" else "off")
            "set_volume" -> volume(g.optString("direction"))
            "take_screenshot" -> screenshot()
            "look_with_camera" -> lookWithCamera(g.optString("question"))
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
            Action.CALL_CONTACT -> callContact(c.param.ifEmpty { cmd.replace(Rx.callVerb, "").trim() })
            Action.SEND_MESSAGE -> {
                val p = c.param.split("|").map { it.trim() }
                if (p.size < 2 || p[0].isEmpty() || p[1].isEmpty()) say(tr("noteq"))
                else sendMessageTo(norm(p[0]), p[1], p.getOrElse(2) { "" }.lowercase().contains("whats"))
            }
            Action.REMINDER -> {
                val p = c.param.split("|", limit = 2)
                val min = p[0].trim().toLongOrNull()
                if (min == null) say(tr("remwhen"))
                else scheduleReminder(System.currentTimeMillis() + min * 60_000L, p.getOrElse(1) { "" }.trim().ifEmpty { S.t(lang, "remdef") })
            }
            Action.NOTE_ADD -> if (c.param.isBlank()) say(tr("noteq")) else addNote(c.param)
            Action.NOTE_READ -> readNotes()
            Action.NOTE_CLEAR -> clearNotes()
            Action.WEATHER -> weather(norm(c.param))
            Action.BATTERY -> batteryInfo()
            Action.STORAGE -> storageInfo()
            Action.MUSIC_PAUSE -> mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            Action.MUSIC_NEXT -> mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            Action.MUSIC_PREV -> mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            Action.NOW_PLAYING -> nowPlaying()
            Action.LOOK -> lookWithCamera(c.param.ifEmpty { cmd })
            Action.NATURAL_ON -> setNatural(true)
            Action.NATURAL_OFF -> setNatural(false)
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
            "llamar" -> Cmd("", Action.CALL_CONTACT, arg)
            "mensaje" -> Cmd("", Action.SEND_MESSAGE, arg)
            "recordar" -> Cmd("", Action.REMINDER, arg)
            "nota" -> Cmd("", Action.NOTE_ADD, arg)
            "clima" -> Cmd("", Action.WEATHER, arg)
            "bateria" -> Cmd("", Action.BATTERY)
            "pausa" -> Cmd("", Action.MUSIC_PAUSE)
            "siguiente" -> Cmd("", Action.MUSIC_NEXT)
            "anterior" -> Cmd("", Action.MUSIC_PREV)
            "mirar" -> Cmd("", Action.LOOK, arg)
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
        val hasLoc = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasLoc) return null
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

    // ---------- Versión 4.0: llamadas, mensajes, notas, recordatorios, clima, música, cámara ----------
    private class MsgReq(val name: String, val body: String, val whatsapp: Boolean)

    /** Texto original (con mayúsculas y acentos) a partir de una posición del texto normalizado. */
    private fun rawAfter(cmd: String, rawCmd: String, idx: Int): String {
        val src = if (norm(rawCmd).length == cmd.length) rawCmd else cmd
        return src.substring(minOf(idx, src.length)).trim(' ', ',', '.', ':')
    }

    /** "mándale un WhatsApp a Juan que llego tarde" -> contacto, texto y canal. */
    private fun parseMessage(cmd: String, rawCmd: String): MsgReq? {
        if (!Rx.sendVerb.containsMatchIn(cmd)) return null
        val sp = Rx.sendSplit.find(cmd) ?: return null
        val head = cmd.substring(0, sp.range.first)
        val body = rawAfter(cmd, rawCmd, sp.range.last + 1)
        var name = head.replace(Rx.sendVerb, "").trim().replace(Rx.sendNameStrip, "").trim().replace(Rx.sendNameTail, "").trim()
        if (name.isBlank() || body.isBlank() || name.split(" ").size > 3) return null
        return MsgReq(name, body, Rx.whatsappWord.containsMatchIn(head))
    }

    private fun isNumber(s: String) = s.any { it.isDigit() } && s.all { it.isDigit() || it in "+ -" }

    private fun hasPerm(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    // ---------- Llamar ----------
    private fun callContact(rawName: String) {
        val name = rawName.replace(Rx.nameStrip, "").trim()
        if (name.length < 2) return say(tr("callq"))
        val number: String
        val shown: String
        if (isNumber(name)) {
            number = name.replace(" ", "").replace("-", "")
            shown = name
        } else {
            if (!hasPerm(Manifest.permission.READ_CONTACTS)) return say(tr("nocontactperm"))
            val hit = Contacts.find(this, name) ?: return say(tr("nocontact", name))
            number = hit.number
            shown = hit.name
        }
        say(tr("calling", shown))
        val uri = Uri.parse("tel:" + Uri.encode(number))
        handler.postDelayed({
            val action = if (hasPerm(Manifest.permission.CALL_PHONE)) Intent.ACTION_CALL else Intent.ACTION_DIAL
            runCatching { launch(Intent(action, uri)) }
        }, 1500)
    }

    // ---------- Mensajes (SMS directo o WhatsApp) ----------
    private fun sendMessageTo(rawName: String, body: String, whatsapp: Boolean, original: String = "") {
        val name = rawName.replace(Rx.nameStrip, "").trim()
        val hit: Contacts.Hit? = if (isNumber(name)) {
            Contacts.Hit(name, name.replace(" ", "").replace("-", ""), null)
        } else {
            if (!hasPerm(Manifest.permission.READ_CONTACTS)) return say(tr("nocontactperm"))
            Contacts.find(this, name)
        }
        if (hit == null) {
            // Puede ser una orden general ("escribe un poema que rime"): se la pasamos a Gemini
            if (original.isNotBlank() && JarvisAiClient.backendUrl(this).isNotBlank()) return askGemini(original)
            return say(tr("nocontact", name))
        }
        if (whatsapp) sendWhatsApp(hit, body) else sendSms(hit, body)
    }

    private fun sendSms(hit: Contacts.Hit, body: String) {
        if (!hasPerm(Manifest.permission.SEND_SMS)) return say(tr("emnoperm"))
        val sms = smsManager()
        val ok = runCatching { sms.sendMultipartTextMessage(hit.number, null, sms.divideMessage(body), null, null) }.isSuccess
        say(if (ok) tr("smssent", hit.name) else tr("emnoperm"))
    }

    private fun sendWhatsApp(hit: Contacts.Hit, body: String) {
        val num = (hit.e164 ?: hit.number).filter { it.isDigit() }
        val uri = Uri.parse("https://wa.me/$num?text=" + Uri.encode(body))
        val ok = runCatching { launch(Intent(Intent.ACTION_VIEW, uri).setPackage("com.whatsapp")) }.isSuccess
        if (!ok && runCatching { launch(Intent(Intent.ACTION_VIEW, uri)) }.isFailure) return say(tr("noapp", "WhatsApp"))
        tryAutoSend(hit.name, 0)
    }

    /** Intenta tocar el botón "Enviar" de WhatsApp con el servicio de accesibilidad. */
    private fun tryAutoSend(name: String, attempt: Int) {
        handler.postDelayed({
            val clicked = JarvisAccessibility.instance?.clickByDesc("enviar", "send", "envoyer", "invia") == true
            when {
                clicked -> say(tr("wasent", name))
                attempt < 2 -> tryAutoSend(name, attempt + 1)
                else -> say(tr("waopen", name))
            }
        }, if (attempt == 0) 3500L else 1500L)
    }

    // ---------- Recordatorios ----------
    private fun reminderFromSpeech(cmd: String) {
        var text = cmd.replace(Rx.remindVerb, "").trim()
        val now = System.currentTimeMillis()
        var at: Long? = null
        val half = Rx.halfHour.find(text)
        val rel = Rx.relTime.find(text)
        if (half != null) {
            at = now + 30 * 60_000L
            text = text.removeRange(half.range)
        } else if (rel != null) {
            val n = rel.groupValues[1].toLongOrNull() ?: 1L
            val u = rel.groupValues[2]
            val ms = when {
                u.startsWith("seg") || u.startsWith("sec") -> n * 1000L
                u.startsWith("min") -> n * 60_000L
                else -> n * 3_600_000L
            }
            at = now + ms
            text = text.removeRange(rel.range)
        } else {
            val a = Rx.absTime.find(text)
            if (a != null) {
                var h = a.groupValues[1].toInt()
                val min = a.groupValues[2].toIntOrNull() ?: 0
                if (h > 23 || min > 59) return say(tr("remwhen"))
                if (Rx.pm.containsMatchIn(a.groupValues[3]) && h < 12) h += 12
                val tomorrow = Rx.tomorrow.find(text)
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, min); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                if (tomorrow != null || cal.timeInMillis <= now) cal.add(Calendar.DAY_OF_YEAR, 1)
                at = cal.timeInMillis
                text = text.removeRange(a.range)
                if (tomorrow != null) text = text.replace(Rx.tomorrow, " ")
            }
        }
        val when0 = at ?: return say(tr("remwhen"))
        text = text.replace(Regex("\\s+"), " ").trim().replace(Rx.remindLead, "").trim()
        scheduleReminder(when0, text.ifBlank { S.t(lang, "remdef") })
    }

    private fun scheduleReminder(at: Long, text: String) {
        Reminders.schedule(this, at, text)
        say(tr("remset", SimpleDateFormat("HH:mm", Locale.US).format(Date(at))))
    }

    /** Lo llama ReminderReceiver cuando llega la hora. */
    fun onReminder(text: String) {
        handler.post { say(tr("remfire", text), text, force = true) }
    }

    // ---------- Notas ----------
    private fun addNote(text: String) {
        NotesStore.add(this, text.trim())
        say(tr("noteadd"))
    }

    private fun readNotes() {
        val notes = NotesStore.all(this)
        if (notes.isEmpty()) return sayInfo(tr("nonotes"))
        val shown = notes.takeLast(10).mapIndexed { i, n -> "${i + 1}. $n" }.joinToString("\n")
        sayInfo(tr("noteread", notes.takeLast(5).joinToString(". ")), shown.take(700))
    }

    private fun clearNotes() {
        NotesStore.clear(this)
        say(tr("notedel"))
    }

    // ---------- Clima ----------
    private fun weatherCity(cmd: String): String {
        val w = Rx.weather.find(cmd) ?: return ""
        val after = cmd.substring(w.range.last + 1)
        val m = Rx.weatherCity.find(after) ?: return ""
        return m.groupValues[1].replace(Rx.timeWords, "")
            .replace(Regex("^(la ciudad de |the city of |la ville de |la citta di |a cidade de )"), "").trim()
    }

    private fun weather(city: String) {
        infoSpoken = true
        val loc = if (city.isBlank()) lastLocation()?.let { it.latitude to it.longitude } else null
        if (city.isBlank() && loc == null) return sayInfo(tr("wxnoloc"))
        val code = lang.code
        Thread {
            val r = runCatching { Wx.fetch(code, city, loc) }.getOrNull()
            handler.post {
                if (!alive) return@post
                if (r == null) sayInfo(tr("wxfail")) else {
                    val place = r.place.ifBlank { S.t(lang, "wxhere") }
                    sayInfo(tr("wx", place, S.t(lang, Wx.conditionKey(r.code)), r.temp, r.max, r.min, r.rain))
                }
            }
        }.start()
    }

    // ---------- Batería y espacio ----------
    private fun batteryInfo() {
        val i = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return sayInfo(tr("wxfail"))
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = if (level < 0) 0 else level * 100 / scale
        val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
        sayInfo(tr(if (charging) "batchg" else "bat", pct))
    }

    private fun storageInfo() {
        val st = StatFs(Environment.getDataDirectory().path)
        sayInfo(tr("sto", st.availableBytes / 1e9, st.totalBytes / 1e9))
    }

    // ---------- Música ----------
    private fun mediaKey(code: Int, speak: Boolean = true) {
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        if (speak) say(tr("done"))
    }

    /** Qué suena ahora (necesita el acceso a notificaciones que ya usa el modo conducción). */
    private fun nowPlaying() {
        val md = runCatching {
            val msm = getSystemService(MediaSessionManager::class.java)
            val sessions = msm.getActiveSessions(ComponentName(this, NotifService::class.java))
            (sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: sessions.firstOrNull())?.metadata
        }.getOrNull()
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
        if (title.isNullOrBlank()) return sayInfo(tr("nonowplay"))
        val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
        sayInfo(tr("nowplay", if (artist.isNullOrBlank()) title else "$title, $artist"))
    }

    // ---------- Cámara: "¿qué es esto?" ----------
    private fun lookWithCamera(question: String) {
        if (JarvisAiClient.backendUrl(this).isBlank()) return say(tr("looknocore"))
        if (!hasPerm(Manifest.permission.CAMERA)) return say(tr("looknoperm"))
        if (!Settings.canDrawOverlays(this)) return say(tr("recoverlay"))
        pendingLook = S.t(lang, "lookprompt", question.ifBlank { "describe lo que ves" })
        say(tr("lookstart"))
        handler.postDelayed({ runCatching { launch(Intent(this, CameraCaptureActivity::class.java)) } }, 1200)
    }

    /** Lo llama CameraCaptureActivity con la ruta de la foto (o null si falló). */
    fun onPhotoTaken(path: String?) {
        handler.post {
            if (!alive) return@post
            if (path == null) return@post say(tr("lookfail"))
            Thread {
                val b64 = encodeImage(path)
                handler.post {
                    if (!alive) return@post
                    if (b64 == null) say(tr("lookfail")) else askGemini(pendingLook, b64)
                }
            }.start()
        }
    }

    /** Reduce la foto a 1024 px, la endereza según EXIF y la pasa a base64. */
    private fun encodeImage(path: String): String? = runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        var sample = 1
        while (maxOf(opts.outWidth, opts.outHeight) / sample > 2048) sample *= 2
        val decoded = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return@runCatching null
        val rot = when (ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        val scale = 1024f / maxOf(decoded.width, decoded.height)
        val m = Matrix().apply {
            if (rot != 0f) postRotate(rot)
            if (scale < 1f) postScale(scale, scale)
        }
        val bmp = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 80, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }.getOrNull()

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
        setAlarmAt(h, min)
    }

    private fun setAlarmAt(h: Int, min: Int) {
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
        val q = raw.replace(Rx.question, "").trim().ifBlank { raw }
        say(tr("searching"))
        JarvisAiClient.search(this, q) { answer, error ->
            if (!alive) return@search
            if (!answer.isNullOrBlank()) say(answer.take(900))
            else {
                say(error ?: "No pude obtener resultados de SearXNG.")
            }
        }
        /* Búsqueda web centralizada en JARVIS Core + SearXNG. */
        return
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
        stopNatural()
        if (naturalVoice() && speakIn.code == lang.code && JarvisAiClient.naturalAvailable(this)) speakNatural(t, speakIn)
        else speakSystem(t, speakIn)
    }

    /** Dice un resultado (clima, batería, notas...) aunque haya una rutina o acciones de Gemini en curso. */
    private fun sayInfo(t: String, shown: String = t) {
        infoSpoken = true
        say(t, shown, force = true)
    }

    private fun speakSystem(t: String, speakIn: Lang) {
        val prefs = getSharedPreferences("jarvis_voice", MODE_PRIVATE)
        val pitch = prefs.getInt("pitch", 100).coerceIn(50, 150) / 100f
        val speed = prefs.getInt("speed", 100).coerceIn(50, 150) / 100f
        tts?.language = Langs.locale(speakIn)
        tts?.setPitch(pitch)
        tts?.setSpeechRate(speed)
        val voiceName = prefs.getString("voice_name", "").orEmpty()
        if (voiceName.isNotBlank()) {
            tts?.voices?.firstOrNull { it.name == voiceName }?.let { runCatching { tts?.voice = it } }
        } else {
            when (prefs.getString("profile", "natural")) {
                "robotic" -> tts?.setPitch(0.78f)
                "male" -> tts?.setPitch(0.88f)
                "female" -> tts?.setPitch(1.18f)
            }
        }
        tts?.speak(t, TextToSpeech.QUEUE_FLUSH, null, "u")
    }

    private fun finishSpeaking() {
        speaking = false
        lastSpokeAt = System.currentTimeMillis()
        if (shutdownAfter) stopSelf()
        else { overlay.orb(if (awaiting) 1 else 0); startListening() }
    }

    // ---------- Voz natural (Gemini TTS a través de tu servidor) ----------
    private fun stopNatural() {
        speakToken++
        naturalActive = false
        currentTrack?.let { runCatching { it.pause(); it.flush() } }
    }

    private fun speakNatural(t: String, speakIn: Lang) {
        val my = speakToken
        naturalActive = true
        tts?.stop()
        Thread {
            val audioData = JarvisAiClient.tts(this, t)
            if (audioData == null) {
                handler.post { if (my == speakToken && alive) { naturalActive = false; speakSystem(t, speakIn) } }
                return@Thread
            }
            playPcm(audioData.first, audioData.second, my)
            handler.post { if (my == speakToken && alive) { naturalActive = false; finishSpeaking() } }
        }.start()
    }

    /** Reproduce audio PCM 16 bits mono. Bloquea hasta terminar o hasta que otra frase lo interrumpa. */
    private fun playPcm(pcm: ByteArray, rate: Int, token: Int) {
        val track = runCatching {
            val minBuf = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(AudioFormat.Builder()
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                .setBufferSizeInBytes(maxOf(minBuf, 8192))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return
        currentTrack = track
        try {
            track.play()
            var off = 0
            while (off < pcm.size && token == speakToken) {
                val n = track.write(pcm, off, minOf(4096, pcm.size - off))
                if (n <= 0) break
                off += n
            }
            val totalFrames = pcm.size / 2
            val deadline = System.currentTimeMillis() + totalFrames * 1000L / rate + 1500L
            while (token == speakToken && track.playbackHeadPosition < totalFrames && System.currentTimeMillis() < deadline) {
                Thread.sleep(40)
            }
        } catch (e: Exception) {
            // si el audio falla, simplemente se corta
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
            if (currentTrack === track) currentTrack = null
        }
    }

    private fun setNatural(on: Boolean) {
        if (on && JarvisAiClient.backendUrl(this).isBlank()) return say(tr("natno"))
        getSharedPreferences("jarvis", MODE_PRIVATE).edit().putBoolean("natural", on).apply()
        say(tr(if (on) "natyes" else "natoff"))
    }
}
