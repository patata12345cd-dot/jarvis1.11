package com.demi.jarvis

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Handler
import android.os.Looper
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Local, private conversation history. Data stays in the app's internal database. */
class JarvisMemoryDb(context: Context) : SQLiteOpenHelper(context, "jarvis_memory.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE messages (id INTEGER PRIMARY KEY AUTOINCREMENT, role TEXT NOT NULL, content TEXT NOT NULL, created_at INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX idx_messages_created ON messages(id DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Keep user memory when schema changes; add explicit migrations here.
    }

    fun add(role: String, content: String) {
        writableDatabase.execSQL(
            "INSERT INTO messages(role, content, created_at) VALUES(?, ?, ?)",
            arrayOf(role, content.take(12000), System.currentTimeMillis())
        )
    }

    fun recent(limit: Int = 12): JSONArray {
        val result = JSONArray()
        val rows = readableDatabase.rawQuery(
            "SELECT role, content FROM messages ORDER BY id DESC LIMIT ?", arrayOf(limit.toString())
        )
        val items = ArrayList<JSONObject>()
        rows.use {
            while (it.moveToNext()) {
                items.add(JSONObject().put("role", it.getString(0)).put("text", it.getString(1)))
            }
        }
        items.asReversed().forEach { result.put(it) }
        return result
    }

    fun clear() { writableDatabase.delete("messages", null, null) }
}

/** Una acción del teléfono que Gemini pidió ejecutar (function calling). */
class AiAction(val name: String, val args: JSONObject)

/** Respuesta del cerebro: texto, acciones a ejecutar y/o un error. */
class AiResult(val reply: String?, val actions: List<AiAction>, val error: String?)

/** Talks only to the user's private backend. The Gemini API key is never shipped in this APK. */
object JarvisAiClient {
    private const val PREFS = "jarvis_ai"
    private const val URL_KEY = "backend_url"
    private const val TOKEN_KEY = "access_token"

    @Volatile private var ttsOffUntil = 0L // si la voz natural falla, se reintenta recién tras 60 s

    fun backendUrl(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(URL_KEY, "") ?: ""

    fun saveConfiguration(context: Context, baseUrl: String, accessToken: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(URL_KEY, baseUrl.trim().trimEnd('/'))
            .putString(TOKEN_KEY, accessToken.trim())
            .apply()
    }

    /** True si hay servidor configurado y la voz natural no falló hace poco. */
    fun naturalAvailable(context: Context): Boolean =
        backendUrl(context).startsWith("https://") && System.currentTimeMillis() > ttsOffUntil

    private fun nowIso(): String =
        java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", java.util.Locale.US).format(java.util.Date())

    /** image: foto JPEG en base64 (opcional). Con foto no se usan herramientas del teléfono. */
    fun ask(context: Context, prompt: String, image: String? = null, callback: (AiResult) -> Unit) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val baseUrl = prefs.getString(URL_KEY, "")?.trim()?.trimEnd('/') ?: ""
        val token = prefs.getString(TOKEN_KEY, "") ?: ""
        if (baseUrl.isBlank() || !baseUrl.startsWith("https://")) {
            Handler(Looper.getMainLooper()).post {
                callback(AiResult(null, emptyList(), "Primero configurá la URL HTTPS de tu servidor Gemini en Ajustes de IA."))
            }
            return
        }

        Thread {
            var answer: String? = null
            var error: String? = null
            val actions = ArrayList<AiAction>()
            try {
                val memory = JarvisMemoryDb(app)
                memory.add("user", if (image != null) "[foto] $prompt" else prompt)
                val body = JSONObject().put("message", prompt).put("history", memory.recent(12)).put("now", nowIso())
                if (image != null) body.put("image", image)
                val connection = (URL("$baseUrl/chat").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 45000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    if (token.isNotBlank()) setRequestProperty("Authorization", "Bearer $token")
                }
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val responseText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                connection.disconnect()
                val json = JSONObject(responseText.ifBlank { "{}" })
                if (status !in 200..299) {
                    error = json.optString("error", "El servidor respondió HTTP $status")
                } else {
                    answer = json.optString("reply").takeIf { it.isNotBlank() }
                    val arr = json.optJSONArray("actions")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            val name = o.optString("name")
                            if (name.isNotBlank()) actions.add(AiAction(name, o.optJSONObject("args") ?: JSONObject()))
                        }
                    }
                    if (answer == null && actions.isEmpty()) error = "Gemini devolvió una respuesta vacía."
                    else memory.add("model", answer ?: "[acciones: " + actions.joinToString { it.name } + "]")
                }
            } catch (e: Exception) {
                error = when (e) {
                    is java.net.SocketTimeoutException -> "Gemini tardó demasiado en responder."
                    else -> "No pude conectar con Jarvis Core: ${e.localizedMessage ?: "error de conexión"}"
                }
            }
            val result = AiResult(answer, actions, error)
            Handler(Looper.getMainLooper()).post { callback(result) }
        }.start()
    }

    /** Voz natural: pide el audio (PCM 16 bits mono) al servidor. Bloquea: llamar desde un hilo. */
    fun tts(context: Context, text: String): Pair<ByteArray, Int>? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val baseUrl = prefs.getString(URL_KEY, "")?.trim()?.trimEnd('/') ?: ""
        val token = prefs.getString(TOKEN_KEY, "") ?: ""
        if (!baseUrl.startsWith("https://")) return null
        return try {
            val body = JSONObject().put("text", text.take(600))
            val c = (URL("$baseUrl/tts").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8000
                readTimeout = 25000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                if (token.isNotBlank()) setRequestProperty("Authorization", "Bearer $token")
            }
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            if (c.responseCode !in 200..299) {
                c.disconnect()
                ttsOffUntil = System.currentTimeMillis() + 60_000
                return null
            }
            val json = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            c.disconnect()
            val audio = json.optString("audio")
            if (audio.isBlank()) {
                ttsOffUntil = System.currentTimeMillis() + 60_000
                null
            } else Pair(Base64.decode(audio, Base64.DEFAULT), json.optInt("sampleRate", 24000))
        } catch (e: Exception) {
            ttsOffUntil = System.currentTimeMillis() + 60_000
            null
        }
    }
}
