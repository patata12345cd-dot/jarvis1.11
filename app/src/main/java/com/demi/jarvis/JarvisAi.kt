package com.demi.jarvis

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Handler
import android.os.Looper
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

/** Talks only to the user's private backend. The Gemini API key is never shipped in this APK. */
object JarvisAiClient {
    private const val PREFS = "jarvis_ai"
    private const val URL_KEY = "backend_url"
    private const val TOKEN_KEY = "access_token"

    fun backendUrl(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(URL_KEY, "") ?: ""

    fun saveConfiguration(context: Context, baseUrl: String, accessToken: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(URL_KEY, baseUrl.trim().trimEnd('/'))
            .putString(TOKEN_KEY, accessToken.trim())
            .apply()
    }

    fun ask(context: Context, prompt: String, callback: (String?, String?) -> Unit) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val baseUrl = prefs.getString(URL_KEY, "")?.trim()?.trimEnd('/') ?: ""
        val token = prefs.getString(TOKEN_KEY, "") ?: ""
        if (baseUrl.isBlank() || !baseUrl.startsWith("https://")) {
            Handler(Looper.getMainLooper()).post {
                callback(null, "Primero configurá la URL HTTPS de tu servidor Gemini en Ajustes de IA.")
            }
            return
        }

        Thread {
            var answer: String? = null
            var error: String? = null
            try {
                val memory = JarvisMemoryDb(app)
                memory.add("user", prompt)
                val body = JSONObject().put("message", prompt).put("history", memory.recent(12))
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
                    if (answer == null) error = "Gemini devolvió una respuesta vacía."
                    else memory.add("model", answer!!)
                }
            } catch (e: Exception) {
                error = when (e) {
                    is java.net.SocketTimeoutException -> "Gemini tardó demasiado en responder."
                    else -> "No pude conectar con Jarvis Core: ${e.localizedMessage ?: "error de conexión"}"
                }
            }
            Handler(Looper.getMainLooper()).post { callback(answer, error) }
        }.start()
    }
}
