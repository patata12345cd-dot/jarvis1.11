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
        "help" to listOf("Puedo abrir apps, poner alarmas y recordatorios, llamar y mandar mensajes, anotar notas, decir el clima y la batería, controlar la música, sacar capturas, grabar y traducir la pantalla, mirar con la cámara, atender llamadas, usar la linterna, buscar en internet y conversar con JARVIS Core, %s.", "I can open apps, set alarms and reminders, make calls and send messages, take notes, tell the weather and battery, control music, take screenshots, record and translate the screen, look through the camera, answer calls, use the flashlight, search the web and chat with JARVIS Core, %s.", "Posso abrir apps, definir alarmes e lembretes, ligar e enviar mensagens, anotar, dizer o clima e a bateria, controlar a música, tirar capturas, gravar e traduzir a tela, olhar com a câmera, atender chamadas, usar a lanterna, pesquisar na internet e conversar com o JARVIS Core, %s.", "Je peux ouvrir des apps, régler alarmes et rappels, appeler et envoyer des messages, prendre des notes, donner la météo et la batterie, contrôler la musique, faire des captures, enregistrer et traduire l'écran, regarder avec la caméra, décrocher, utiliser la lampe torche, chercher sur internet et discuter avec JARVIS Core, %s.", "Posso aprire app, impostare sveglie e promemoria, chiamare e inviare messaggi, prendere appunti, dire meteo e batteria, controllare la musica, fare screenshot, registrare e tradurre lo schermo, guardare con la fotocamera, rispondere alle chiamate, usare la torcia, cercare su internet e chiacchierare con JARVIS Core, %s."),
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
        "callq" to listOf("¿A quién llamo, %s?", "Who should I call, %s?", "Para quem eu ligo, %s?", "Qui dois-je appeler, %s ?", "Chi chiamo, %s?"),
        "calling" to listOf("Llamando a %s, %s.", "Calling %s, %s.", "Ligando para %s, %s.", "J'appelle %s, %s.", "Chiamo %s, %s."),
        "nocontact" to listOf("No encontré a %s en tus contactos, %s.", "I couldn't find %s in your contacts, %s.", "Não encontrei %s nos seus contatos, %s.", "Je n'ai pas trouvé %s dans vos contacts, %s.", "Non ho trovato %s nei tuoi contatti, %s."),
        "nocontactperm" to listOf("Falta el permiso de contactos, %s. Activalo en la app.", "The contacts permission is missing, %s. Enable it in the app.", "Falta a permissão de contatos, %s. Ative no app.", "Permission des contacts manquante, %s. Activez-la dans l'app.", "Manca il permesso dei contatti, %s. Attivalo nell'app."),
        "smssent" to listOf("Mensaje enviado a %s, %s.", "Message sent to %s, %s.", "Mensagem enviada para %s, %s.", "Message envoyé à %s, %s.", "Messaggio inviato a %s, %s."),
        "wasent" to listOf("WhatsApp enviado a %s, %s.", "WhatsApp message sent to %s, %s.", "WhatsApp enviado para %s, %s.", "WhatsApp envoyé à %s, %s.", "WhatsApp inviato a %s, %s."),
        "waopen" to listOf("Dejé el mensaje listo en WhatsApp para %s, %s. Tocá enviar.", "The message is ready in WhatsApp for %s, %s. Tap send.", "Deixei a mensagem pronta no WhatsApp para %s, %s. Toque em enviar.", "Le message est prêt dans WhatsApp pour %s, %s. Appuyez sur envoyer.", "Il messaggio è pronto su WhatsApp per %s, %s. Tocca invia."),
        "remwhen" to listOf("¿Cuándo te lo recuerdo, %s?", "When should I remind you, %s?", "Quando devo lembrar você, %s?", "Quand dois-je vous le rappeler, %s ?", "Quando te lo ricordo, %s?"),
        "remset" to listOf("Listo, te lo recuerdo a las %s, %s.", "Done, I'll remind you at %s, %s.", "Pronto, lembro você às %s, %s.", "C'est noté, je vous le rappelle à %s, %s.", "Fatto, te lo ricordo alle %s, %s."),
        "remfire" to listOf("Recordatorio: %s, %s.", "Reminder: %s, %s.", "Lembrete: %s, %s.", "Rappel : %s, %s.", "Promemoria: %s, %s."),
        "remdef" to listOf("tu recordatorio", "your reminder", "seu lembrete", "votre rappel", "il tuo promemoria"),
        "noteq" to listOf("¿Qué querés que anote, %s?", "What should I write down, %s?", "O que devo anotar, %s?", "Que dois-je noter, %s ?", "Cosa devo annotare, %s?"),
        "noteadd" to listOf("Anotado, %s.", "Noted, %s.", "Anotado, %s.", "Noté, %s.", "Annotato, %s."),
        "noteread" to listOf("Tus notas: %s, %s.", "Your notes: %s, %s.", "Suas notas: %s, %s.", "Vos notes : %s, %s.", "Le tue note: %s, %s."),
        "nonotes" to listOf("No tenés notas, %s.", "You have no notes, %s.", "Você não tem notas, %s.", "Vous n'avez aucune note, %s.", "Non hai note, %s."),
        "notedel" to listOf("Notas borradas, %s.", "Notes deleted, %s.", "Notas apagadas, %s.", "Notes supprimées, %s.", "Note cancellate, %s."),
        "wxclear" to listOf("cielo despejado", "clear sky", "céu limpo", "ciel dégagé", "cielo sereno"),
        "wxcloud" to listOf("nubes", "clouds", "nuvens", "nuages", "nuvole"),
        "wxfog" to listOf("niebla", "fog", "neblina", "brouillard", "nebbia"),
        "wxdrizzle" to listOf("llovizna", "drizzle", "garoa", "bruine", "pioggerella"),
        "wxrain" to listOf("lluvia", "rain", "chuva", "pluie", "pioggia"),
        "wxsnow" to listOf("nieve", "snow", "neve", "neige", "neve"),
        "wxstorm" to listOf("tormenta", "thunderstorm", "tempestade", "orage", "temporale"),
        "wxhere" to listOf("aquí", "Here", "Aqui", "Ici", "Qui"),
        "wx" to listOf("%s: %s, %d grados. Máxima de %d, mínima de %d. Probabilidad de lluvia: %d por ciento, %s.", "%s: %s, %d degrees. High of %d, low of %d. Chance of rain: %d percent, %s.", "%s: %s, %d graus. Máxima de %d, mínima de %d. Chance de chuva: %d por cento, %s.", "%s : %s, %d degrés. Maximale de %d, minimale de %d. Risque de pluie : %d pour cent, %s.", "%s: %s, %d gradi. Massima di %d, minima di %d. Probabilità di pioggia: %d per cento, %s."),
        "wxfail" to listOf("No pude consultar el clima, %s. Revisá tu conexión.", "I couldn't get the weather, %s. Check your connection.", "Não consegui consultar o clima, %s. Verifique sua conexão.", "Je n'ai pas pu obtenir la météo, %s. Vérifiez votre connexion.", "Non sono riuscito a ottenere il meteo, %s. Controlla la connessione."),
        "wxnoloc" to listOf("No sé dónde estás, %s. Decime la ciudad o activá el permiso de ubicación.", "I don't know where you are, %s. Tell me the city or enable the location permission.", "Não sei onde você está, %s. Diga a cidade ou ative a permissão de localização.", "Je ne sais pas où vous êtes, %s. Dites-moi la ville ou activez la localisation.", "Non so dove sei, %s. Dimmi la città o attiva il permesso di posizione."),
        "bat" to listOf("Batería al %d por ciento, %s.", "Battery at %d percent, %s.", "Bateria em %d por cento, %s.", "Batterie à %d pour cent, %s.", "Batteria al %d per cento, %s."),
        "batchg" to listOf("Batería al %d por ciento y cargando, %s.", "Battery at %d percent and charging, %s.", "Bateria em %d por cento e carregando, %s.", "Batterie à %d pour cent et en charge, %s.", "Batteria al %d per cento e in carica, %s."),
        "sto" to listOf("Tenés %.1f gigas libres de %.1f, %s.", "You have %.1f gigabytes free out of %.1f, %s.", "Você tem %.1f gigas livres de %.1f, %s.", "Il reste %.1f gigas libres sur %.1f, %s.", "Hai %.1f giga liberi su %.1f, %s."),
        "nowplay" to listOf("Está sonando %s, %s.", "Now playing %s, %s.", "Está tocando %s, %s.", "Vous écoutez %s, %s.", "In riproduzione: %s, %s."),
        "nonowplay" to listOf("No detecto música sonando, %s. Para que lo sepa, dame acceso a las notificaciones.", "I don't detect any music playing, %s. To let me know, give me notification access.", "Não detecto música tocando, %s. Para eu saber, me dê acesso às notificações.", "Je ne détecte aucune musique, %s. Donnez-moi l'accès aux notifications.", "Non rilevo musica in riproduzione, %s. Dammi l'accesso alle notifiche."),
        "lookstart" to listOf("Mirando, %s.", "Looking, %s.", "Olhando, %s.", "Je regarde, %s.", "Guardo, %s."),
        "looknoperm" to listOf("Falta el permiso de la cámara, %s. Activalo en la app.", "The camera permission is missing, %s. Enable it in the app.", "Falta a permissão da câmera, %s. Ative no app.", "Permission de la caméra manquante, %s. Activez-la dans l'app.", "Manca il permesso della fotocamera, %s. Attivalo nell'app."),
        "looknocore" to listOf("Para mirar necesito el servidor de JARVIS Core configurado, %s.", "To look I need the JARVIS Core server configured, %s.", "Para olhar preciso do servidor JARVIS Core configurado, %s.", "Pour regarder j'ai besoin du serveur JARVIS Core configuré, %s.", "Per guardare mi serve il server JARVIS Core configurato, %s."),
        "lookfail" to listOf("No pude sacar la foto, %s.", "I couldn't take the photo, %s.", "Não consegui tirar a foto, %s.", "Je n'ai pas pu prendre la photo, %s.", "Non sono riuscito a scattare la foto, %s."),
        "lookprompt" to listOf("Mirá la foto y respondé en una o dos oraciones. Pedido del usuario: %s", "Look at the photo and answer in one or two sentences. User request: %s", "Olhe a foto e responda em uma ou duas frases. Pedido do usuário: %s", "Regarde la photo et réponds en une ou deux phrases. Demande de l'utilisateur : %s", "Guarda la foto e rispondi in una o due frasi. Richiesta dell'utente: %s"),
        "natyes" to listOf("Voz natural activada, %s.", "Natural voice on, %s.", "Voz natural ativada, %s.", "Voix naturelle activée, %s.", "Voce naturale attiva, %s."),
        "natoff" to listOf("Voz del sistema activada, %s.", "System voice on, %s.", "Voz do sistema ativada, %s.", "Voix du système activée, %s.", "Voce di sistema attiva, %s."),
        "natno" to listOf("Necesito el servidor de JARVIS Core para la voz natural, %s.", "I need the JARVIS Core server for the natural voice, %s.", "Preciso do servidor JARVIS Core para a voz natural, %s.", "J'ai besoin du serveur JARVIS Core pour la voix naturelle, %s.", "Mi serve il server JARVIS Core per la voce naturale, %s."),
    )

    fun t(l: Lang, key: String, vararg a: Any): String {
        val row = m[key] ?: return key
        val i = Langs.all.indexOf(l).coerceAtLeast(0)
        return String.format(Locale.US, row[i], *a)
    }
}
