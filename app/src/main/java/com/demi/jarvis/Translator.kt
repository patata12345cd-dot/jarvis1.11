package com.demi.jarvis

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Traduce texto con servicios gratuitos de internet (hay que estar conectado). */
object Translator {
    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.setRequestProperty("User-Agent", "JarvisApp/1.0")
        c.connectTimeout = 8000; c.readTimeout = 10000
        return c.inputStream.bufferedReader().readText()
    }

    private fun myMemory(q: String, to: String): String? = runCatching {
        val r = JSONObject(get("https://api.mymemory.translated.net/get?q=" + URLEncoder.encode(q, "UTF-8") + "&langpair=Autodetect%7C" + to))
        if (r.optString("responseStatus") != "200") return@runCatching null
        val t = r.getJSONObject("responseData").getString("translatedText")
        if (t.isBlank() || t.contains("PLEASE SELECT") || t.contains("MYMEMORY") || t.contains("INVALID")) null else t
    }.getOrNull()

    private fun fallback(q: String, to: String): String? = runCatching {
        val root = JSONArray(get("https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$to&dt=t&q=" + URLEncoder.encode(q, "UTF-8")))
        val parts = root.getJSONArray(0)
        val sb = StringBuilder()
        for (i in 0 until parts.length()) sb.append(parts.getJSONArray(i).getString(0))
        sb.toString().ifBlank { null }
    }.getOrNull()

    private fun chunks(text: String, max: Int): List<String> {
        val out = ArrayList<String>()
        var cur = StringBuilder()
        for (line in text.split("\n")) {
            var l = line
            while (l.length > max) { out.add(l.take(max)); l = l.drop(max) }
            if (cur.length + l.length + 1 > max) { if (cur.isNotEmpty()) out.add(cur.toString()); cur = StringBuilder() }
            if (cur.isNotEmpty()) cur.append("\n")
            cur.append(l)
        }
        if (cur.isNotEmpty()) out.add(cur.toString())
        return out
    }

    /** Devuelve el texto traducido, o vacío si no se pudo traducir nada. */
    fun translate(text: String, to: String): String {
        val results = chunks(text, 450).mapNotNull { myMemory(it, to) ?: fallback(it, to) }
        return results.joinToString("\n")
    }
}
