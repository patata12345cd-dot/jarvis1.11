package com.demi.jarvis

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

enum class Action { SCREENSHOT, OPEN_APP, HOME, BACK, VOICE_NOTE, OPEN_URL, SPEAK, PLAY_SONG }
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
