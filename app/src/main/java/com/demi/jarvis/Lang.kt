package com.demi.jarvis

import android.content.Context
import java.util.Locale

/** Un idioma soportado: código, etiqueta de voz, nombre (para el menú), cómo se le llama al idioma al hablar, y cómo te trata. */
data class Lang(val code: String, val tag: String, val label: String, val nameRx: String, val titles: List<String>)

object Langs {
    val all = listOf(
        Lang("es", "es-AR", "Español", "espanol|spanish|castellano|espanhol|espagnol|spagnolo", listOf("Demi", "Dem", "Señora")),
        Lang("en", "en-US", "English", "ingles|english|anglais|inglese", listOf("Demi", "Dem", "Ma'am")),
        Lang("pt", "pt-BR", "Português", "portugues|portuguese|portugais|portoghese", listOf("Demi", "Dem", "Senhora")),
        Lang("fr", "fr-FR", "Français", "frances|french|francais|francese", listOf("Demi", "Dem", "Madame")),
        Lang("it", "it-IT", "Italiano", "italiano|italian|italien", listOf("Demi", "Dem", "Signora")),
    )

    private fun prefs(c: Context) = c.getSharedPreferences("jarvis", Context.MODE_PRIVATE)
    fun current(c: Context): Lang = prefs(c).getString("lang", "es").let { code -> all.firstOrNull { it.code == code } ?: all[0] }
    fun save(c: Context, code: String) { prefs(c).edit().putString("lang", code).apply() }
    fun locale(l: Lang): Locale = Locale.forLanguageTag(l.tag)
}

/** Frases de Jarvis. Orden de cada fila: es, en, pt, fr, it. El último %s siempre es cómo te trata. */
object S {
    private val m: Map<String, List<String>> = mapOf(
        "online" to listOf("Jarvis en línea, %s.", "Jarvis online, %s.", "Jarvis online, %s.", "Jarvis en ligne, %s.", "Jarvis online, %s."),
        "listen" to listOf("Dime, %s.", "Yes, %s?", "Pois não, %s.", "Je vous écoute, %s.", "Dimmi, %s."),
        "done" to listOf("Listo, %s.", "Done, %s.", "Pronto, %s.", "C'est fait, %s.", "Fatto, %s."),
        "acc" to listOf("Activa el servicio de accesibilidad de Jarvis, %s.", "Please enable the Jarvis accessibility service, %s.", "Ative o serviço de acessibilidade do Jarvis, %s.", "Activez le service d'accessibilité de Jarvis, %s.", "Attiva il servizio di accessibilità di Jarvis, %s."),
        "shot" to listOf("Captura lista, %s.", "Screenshot taken, %s.", "Captura feita, %s.", "Capture prête, %s.", "Screenshot fatto, %s."),
        "opening" to listOf("Abriendo %s, %s.", "Opening %s, %s.", "Abrindo %s, %s.", "J'ouvre %s, %s.", "Apro %s, %s."),
        "noapp" to listOf("No encontré la aplicación %s, %s.", "I couldn't find the app %s, %s.", "Não encontrei o aplicativo %s, %s.", "Je n'ai pas trouvé l'application %s, %s.", "Non ho trovato l'app %s, %s."),
        "whattime" to listOf("¿A qué hora la pongo, %s?", "What time should I set it, %s?", "Para que horas, %s?", "À quelle heure, %s ?", "A che ora, %s?"),
        "alarmset" to listOf("Alarma puesta a las %02d:%02d, %s.", "Alarm set for %02d:%02d, %s.", "Alarme definido para %02d:%02d, %s.", "Alarme réglée à %02d:%02d, %s.", "Sveglia impostata alle %02d:%02d, %s."),
        "recording" to listOf("Grabando %d segundos, %s.", "Recording %d seconds, %s.", "Gravando %d segundos, %s.", "J'enregistre %d secondes, %s.", "Registro %d secondi, %s."),
        "saved" to listOf("Nota guardada, %s.", "Voice note saved, %s.", "Nota salva, %s.", "Note enregistrée, %s.", "Nota salvata, %s."),
        "searching" to listOf("Buscando, %s.", "Searching, %s.", "Pesquisando, %s.", "Je cherche, %s.", "Cerco, %s."),
        "nosearch" to listOf("No encontré una respuesta directa, te abro el buscador, %s.", "No direct answer, opening the browser, %s.", "Sem resposta direta, abrindo o navegador, %s.", "Pas de réponse directe, j'ouvre le navigateur, %s.", "Nessuna risposta diretta, apro il browser, %s."),
        "songq" to listOf("¿Qué canción quieres, %s?", "Which song, %s?", "Qual música, %s?", "Quelle chanson, %s ?", "Quale canzone, %s?"),
        "playing" to listOf("Reproduciendo %s en YouTube Music, %s.", "Playing %s on YouTube Music, %s.", "Tocando %s no YouTube Music, %s.", "Je lance %s sur YouTube Music, %s.", "Riproduco %s su YouTube Music, %s."),
        "songsearch" to listOf("Te abro la búsqueda de %s en YouTube Music, %s.", "Opening the search for %s on YouTube Music, %s.", "Abrindo a busca de %s no YouTube Music, %s.", "J'ouvre la recherche de %s sur YouTube Music, %s.", "Apro la ricerca di %s su YouTube Music, %s."),
        "noperm" to listOf("Falta el permiso de llamadas, %s. Activalo desde la app.", "The phone permission is missing, %s. Enable it in the app.", "Falta a permissão de chamadas, %s. Ative no app.", "Permission d'appel manquante, %s. Activez-la dans l'app.", "Manca il permesso chiamate, %s. Attivalo nell'app."),
        "answering" to listOf("Atendiendo, %s.", "Answering, %s.", "Atendendo, %s.", "Je décroche, %s.", "Rispondo, %s."),
        "nocall" to listOf("No hay ninguna llamada para cortar, %s.", "There is no call to end, %s.", "Não há chamada para encerrar, %s.", "Aucun appel à terminer, %s.", "Nessuna chiamata da terminare, %s."),
        "oldandroid" to listOf("Tu Android no permite cortar llamadas por voz, %s.", "Your Android doesn't allow ending calls by voice, %s.", "Seu Android não permite encerrar chamadas por voz, %s.", "Votre Android ne permet pas de raccrocher à la voix, %s.", "Il tuo Android non permette di chiudere le chiamate a voce, %s."),
        "bye" to listOf("Hasta luego, %s. Para despertarme, abrí la app.", "Goodbye, %s. Open the app to wake me up.", "Até logo, %s. Abra o app para me acordar.", "Au revoir, %s. Ouvrez l'app pour me réveiller.", "A presto, %s. Apri l'app per svegliarmi."),
        "langset" to listOf("Ahora hablo español, %s.", "Now speaking English, %s.", "Agora falo português, %s.", "Je parle français maintenant, %s.", "Ora parlo italiano, %s."),
        "translating" to listOf("Traduciendo la pantalla, %s.", "Translating the screen, %s.", "Traduzindo a tela, %s.", "Je traduis l'écran, %s.", "Traduco lo schermo, %s."),
        "noscreentext" to listOf("No encuentro texto en la pantalla, %s.", "I can't find any text on the screen, %s.", "Não encontro texto na tela, %s.", "Je ne trouve pas de texte à l'écran, %s.", "Non trovo testo sullo schermo, %s."),
        "transfail" to listOf("No pude traducir, %s. Revisá tu conexión.", "I couldn't translate, %s. Check your connection.", "Não consegui traduzir, %s. Verifique sua conexão.", "Je n'ai pas pu traduire, %s. Vérifiez votre connexion.", "Non sono riuscito a tradurre, %s. Controlla la connessione."),
        "recstart" to listOf("Aceptá el aviso de Android para empezar a grabar, %s.", "Accept the Android prompt to start recording, %s.", "Aceite o aviso do Android para começar a gravar, %s.", "Acceptez l'invite d'Android pour commencer l'enregistrement, %s.", "Accetta l'avviso di Android per iniziare a registrare, %s."),
        "recstop" to listOf("Deteniendo la grabación, %s.", "Stopping the recording, %s.", "Parando a gravação, %s.", "J'arrête l'enregistrement, %s.", "Fermo la registrazione, %s."),
        "recnone" to listOf("No hay ninguna grabación en curso, %s.", "There is no recording in progress, %s.", "Não há gravação em andamento, %s.", "Aucun enregistrement en cours, %s.", "Nessuna registrazione in corso, %s."),
        "recbusy" to listOf("Ya estoy grabando, %s.", "I'm already recording, %s.", "Já estou gravando, %s.", "J'enregistre déjà, %s.", "Sto già registrando, %s."),
        "recoverlay" to listOf("Necesito el permiso para mostrar sobre otras apps, %s.", "I need the permission to display over other apps, %s.", "Preciso da permissão de sobreposição, %s.", "J'ai besoin de l'autorisation d'affichage sur les autres apps, %s.", "Mi serve il permesso di sovrapposizione, %s."),
        "noflash" to listOf("Este teléfono no tiene linterna, %s.", "This phone has no flashlight, %s.", "Este telefone não tem lanterna, %s.", "Ce téléphone n'a pas de lampe torche, %s.", "Questo telefono non ha la torcia, %s."),
        "time" to listOf("Son las %s, %s.", "It's %s, %s.", "São %s, %s.", "Il est %s, %s.", "Sono le %s, %s."),
        "help" to listOf("Puedo abrir apps, poner alarmas, sacar capturas, grabar y traducir la pantalla, poner música, atender llamadas, usar la linterna, subir el volumen, decir la hora y buscar en internet, %s.", "I can open apps, set alarms, take screenshots, record and translate the screen, play music, answer calls, use the flashlight, change the volume, tell the time and search the web, %s.", "Posso abrir apps, definir alarmes, tirar capturas, gravar e traduzir a tela, tocar música, atender chamadas, usar a lanterna, mudar o volume, dizer a hora e pesquisar na internet, %s.", "Je peux ouvrir des apps, régler des alarmes, faire des captures, enregistrer et traduire l'écran, lancer de la musique, décrocher, utiliser la lampe torche, régler le volume, donner l'heure et chercher sur internet, %s.", "Posso aprire app, impostare sveglie, fare screenshot, registrare e tradurre lo schermo, riprodurre musica, rispondere alle chiamate, usare la torcia, regolare il volume, dire l'ora e cercare su internet, %s."),
        "showfn" to listOf("Te abro la pantalla de funciones, %s.", "Opening the functions screen, %s.", "Abrindo a tela de funções, %s.", "J'ouvre l'écran des fonctions, %s.", "Apro la schermata delle funzioni, %s."),
        "routineempty" to listOf("Esa rutina no tiene pasos válidos, %s.", "That routine has no valid steps, %s.", "Essa rotina não tem passos válidos, %s.", "Cette routine n'a aucune étape valide, %s.", "Questa routine non ha passaggi validi, %s."),
        "convon" to listOf("Modo conversación activado. Hablame sin decir Jarvis, %s.", "Conversation mode on. Talk to me without saying Jarvis, %s.", "Modo conversa ativado. Fale sem dizer Jarvis, %s.", "Mode conversation activé. Parlez-moi sans dire Jarvis, %s.", "Modalità conversazione attiva. Parlami senza dire Jarvis, %s."),
        "convoff" to listOf("Modo conversación terminado, %s.", "Conversation mode off, %s.", "Modo conversa encerrado, %s.", "Mode conversation terminé, %s.", "Modalità conversazione terminata, %s."),
        "emstart" to listOf("Emergencia en 10 segundos, %s. Decí cancela para detenerla.", "Emergency in 10 seconds, %s. Say cancel to stop it.", "Emergência em 10 segundos, %s. Diga cancela para parar.", "Urgence dans 10 secondes, %s. Dites annule pour l'arrêter.", "Emergenza tra 10 secondi, %s. Di' annulla per fermarla."),
        "emcancel" to listOf("Emergencia cancelada, %s.", "Emergency canceled, %s.", "Emergência cancelada, %s.", "Urgence annulée, %s.", "Emergenza annullata, %s."),
        "emsent" to listOf("Avisé a tus contactos y abrí el teléfono para llamar, %s.", "I alerted your contacts and opened the dialer, %s.", "Avisei seus contatos e abri o discador, %s.", "J'ai prévenu vos contacts et ouvert le clavier, %s.", "Ho avvisato i tuoi contatti e aperto il tastierino, %s."),
        "emnocontacts" to listOf("No hay contactos de emergencia cargados en la app, %s.", "There are no emergency contacts saved in the app, %s.", "Não há contatos de emergência salvos no app, %s.", "Aucun contact d'urgence enregistré dans l'app, %s.", "Non ci sono contatti di emergenza salvati nell'app, %s."),
        "emnoperm" to listOf("Falta el permiso para enviar mensajes, %s. Activalo en la app.", "The permission to send messages is missing, %s. Enable it in the app.", "Falta a permissão para enviar mensagens, %s. Ative no app.", "Permission d'envoi de SMS manquante, %s. Activez-la dans l'app.", "Manca il permesso per inviare SMS, %s. Attivalo nell'app."),
        "emsms" to listOf("EMERGENCIA: necesito ayuda urgente. %s", "EMERGENCY: I need urgent help. %s", "EMERGÊNCIA: preciso de ajuda urgente. %s", "URGENCE : j'ai besoin d'aide. %s", "EMERGENZA: ho bisogno di aiuto urgente. %s"),
        "drvon" to listOf("Modo conducción activado. Te leo los mensajes, %s.", "Driving mode on. I'll read your messages, %s.", "Modo condução ativado. Vou ler suas mensagens, %s.", "Mode conduite activé. Je vous lis les messages, %s.", "Modalità guida attiva. Ti leggo i messaggi, %s."),
        "drvoff" to listOf("Modo conducción desactivado, %s.", "Driving mode off, %s.", "Modo condução desativado, %s.", "Mode conduite désactivé, %s.", "Modalità guida disattivata, %s."),
        "drvnoaccess" to listOf("Necesito acceso a las notificaciones, %s. Te abro los ajustes.", "I need notification access, %s. Opening settings.", "Preciso de acesso às notificações, %s. Abrindo os ajustes.", "J'ai besoin d'accéder aux notifications, %s. J'ouvre les réglages.", "Mi serve l'accesso alle notifiche, %s. Apro le impostazioni."),
        "msgfrom" to listOf("Mensaje de %s: %s, %s.", "Message from %s: %s, %s.", "Mensagem de %s: %s, %s.", "Message de %s : %s, %s.", "Messaggio da %s: %s, %s."),
        "msgreply" to listOf("Decí responder y tu mensaje, o ignorar, %s.", "Say reply and your message, or ignore, %s.", "Diga responder e sua mensagem, ou ignorar, %s.", "Dites répondre puis votre message, ou ignorer, %s.", "Di' rispondi e il messaggio, oppure ignora, %s."),
        "replysent" to listOf("Respuesta enviada a %s, %s.", "Reply sent to %s, %s.", "Resposta enviada para %s, %s.", "Réponse envoyée à %s, %s.", "Risposta inviata a %s, %s."),
        "noreply" to listOf("No hay ningún mensaje para responder, %s.", "There is no message to reply to, %s.", "Não há mensagem para responder, %s.", "Aucun message à répondre, %s.", "Nessun messaggio a cui rispondere, %s."),
    )

    fun t(l: Lang, key: String, vararg a: Any): String {
        val row = m[key] ?: return key
        val i = Langs.all.indexOf(l).coerceAtLeast(0)
        return String.format(Locale.US, row[i], *a)
    }
}
