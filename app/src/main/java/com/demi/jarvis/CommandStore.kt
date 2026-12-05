package com.demi.jarvis

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

/** Cada función de Jarvis: nombre para mostrar, qué parámetro acepta y una frase de ejemplo. */
enum class Action(val label: String, val hint: String, val example: String) {
    SCREENSHOT("Sacar una captura de pantalla", "", "Jarvis, saca una captura"),
    OPEN_APP("Abrir una app", "Nombre de la app, ej: WhatsApp", "Jarvis, abre WhatsApp"),
    HOME("Ir a la pantalla de inicio", "", ""),
    BACK("Volver atrás", "", ""),
    VOICE_NOTE("Grabar una nota de voz", "Segundos, ej: 20 (opcional)", "Jarvis, nota de voz"),
    OPEN_URL("Abrir una página web", "Dirección, ej: https://youtube.com", ""),
    SPEAK("Decir un texto", "Lo que debe decir", ""),
    PLAY_SONG("Poner una canción en YouTube Music", "Canción y artista (opcional)", "Jarvis, pon Despacito"),
    RECORD_SCREEN("Grabar la pantalla", "", "Jarvis, graba la pantalla"),
    STOP_RECORD("Detener la grabación de pantalla", "", "Jarvis, para la grabación"),
    TRANSLATE_SCREEN("Traducir lo que hay en pantalla", "Idioma, ej: english (opcional)", "Jarvis, traduce la pantalla"),
    FLASH_ON("Encender la linterna", "", "Jarvis, enciende la linterna"),
    FLASH_OFF("Apagar la linterna", "", "Jarvis, apaga la linterna"),
    VOLUME_UP("Subir el volumen", "", "Jarvis, sube el volumen"),
    VOLUME_DOWN("Bajar el volumen", "", "Jarvis, baja el volumen"),
    MUTE("Silenciar", "", "Jarvis, silencio"),
    TELL_TIME("Decir la hora", "", "Jarvis, qué hora es"),
    SET_ALARM("Poner una alarma", "Hora, ej: 7:30", "Jarvis, alarma a las 7"),
    SEARCH("Buscar en internet", "Qué buscar (opcional)", "Jarvis, quién fue Messi"),
    ANSWER_CALL("Atender la llamada que suena", "", "Jarvis, atendé"),
    REJECT_CALL("Rechazar la llamada que suena", "", "Jarvis, rechazá"),
    SET_LANGUAGE("Cambiar el idioma de Jarvis", "es, en, pt, fr o it", "Jarvis, speak English"),
    SHUTDOWN("Apagar a Jarvis", "", "Jarvis, apágate"),
    SHOW_FUNCTIONS("Mostrar esta lista de funciones", "", "Jarvis, quiero agregar funciones"),
    ROUTINE("Rutina: varias acciones con una sola orden", "Pasos separados por ; ej: abrir:youtube; linterna; volumen+", "Jarvis, buenos días"),
    CONVERSATION_ON("Modo conversación: hablar sin decir Jarvis", "", "Jarvis, modo conversación"),
    CONVERSATION_OFF("Terminar el modo conversación", "", "Jarvis, terminar conversación"),
    DRIVING_ON("Modo conducción: leer mensajes y responder por voz", "", "Jarvis, modo conducción"),
    DRIVING_OFF("Desactivar el modo conducción", "", "Jarvis, salir del modo conducción"),
    EMERGENCY("Emergencia: avisar a tus contactos", "", "Jarvis, emergencia"),
    CALL_CONTACT("Llamar a un contacto", "Nombre o número, ej: mamá", "Jarvis, llama a mamá"),
    SEND_MESSAGE("Mandar un mensaje (SMS o WhatsApp)", "Contacto|mensaje|whatsapp (o sms). Ej: Juan|llego tarde|whatsapp", "Jarvis, mándale un WhatsApp a Juan que llego tarde"),
    REMINDER("Crear un recordatorio", "Minutos|texto. Ej: 30|sacar la ropa", "Jarvis, recuérdame en 2 horas sacar la ropa"),
    NOTE_ADD("Anotar una nota", "Texto de la nota", "Jarvis, anota que compré leche"),
    NOTE_READ("Leer mis notas", "", "Jarvis, lee mis notas"),
    NOTE_CLEAR("Borrar todas mis notas", "", "Jarvis, borra mis notas"),
    WEATHER("Decir el clima", "Ciudad (opcional, si no usa tu ubicación)", "Jarvis, ¿va a llover?"),
    BATTERY("Decir cuánta batería queda", "", "Jarvis, ¿cuánta batería me queda?"),
    STORAGE("Decir cuánto espacio libre hay", "", "Jarvis, ¿cuánto espacio libre tengo?"),
    MUSIC_PAUSE("Pausar o reanudar la música", "", "Jarvis, pausa la música"),
    MUSIC_NEXT("Siguiente canción", "", "Jarvis, siguiente"),
    MUSIC_PREV("Canción anterior", "", "Jarvis, canción anterior"),
    NOW_PLAYING("Decir qué canción suena", "", "Jarvis, ¿qué suena?"),
    LOOK("Mirar con la cámara y responder", "Pregunta (opcional)", "Jarvis, ¿qué es esto?"),
    NATURAL_ON("Activar la voz natural (Gemini)", "", "Jarvis, voz natural"),
    NATURAL_OFF("Volver a la voz del sistema", "", "Jarvis, voz del sistema"),
}
data class Cmd(val trigger: String, val action: Action, val param: String = "")

fun norm(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase().trim()

/** Comandos editables: frase que dices -> acción. Se guardan en el teléfono. */
object CommandStore {
    private fun prefs(c: Context) = c.getSharedPreferences("jarvis", Context.MODE_PRIVATE)

    private val defaults = listOf(
        Cmd("clipea eso", Action.SCREENSHOT),
        Cmd("saca una captura", Action.SCREENSHOT),
        Cmd("pantalla principal", Action.HOME),
        Cmd("vuelve atras", Action.BACK),
        Cmd("nota de voz", Action.VOICE_NOTE),
    )

    fun all(c: Context): MutableList<Cmd> {
        val raw = prefs(c).getString("cmds", null) ?: return defaults.toMutableList().also { save(c, it) }
        val arr = JSONArray(raw)
        return MutableList(arr.length()) {
            val o = arr.getJSONObject(it)
            Cmd(o.getString("t"), Action.valueOf(o.getString("a")), o.optString("p"))
        }
    }

    fun save(c: Context, list: List<Cmd>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("t", it.trigger).put("a", it.action.name).put("p", it.param)) }
        prefs(c).edit().putString("cmds", arr.toString()).apply()
    }
}
