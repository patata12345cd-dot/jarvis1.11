package com.demi.jarvis

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

/** Busca contactos por nombre (necesita el permiso READ_CONTACTS). */
object Contacts {
    class Hit(val name: String, val number: String, val e164: String?)

    fun find(c: Context, query: String): Hit? {
        val q = norm(query)
        if (q.length < 2) return null
        val cols = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER,
        )
        val cur = runCatching {
            c.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, cols, null, null, null)
        }.getOrNull() ?: return null
        var best: Hit? = null
        var bestScore = 0
        cur.use {
            while (it.moveToNext()) {
                val name = it.getString(0) ?: continue
                val number = it.getString(1) ?: continue
                val ln = norm(name)
                val score = when {
                    ln == q -> 100
                    ln.startsWith(q) -> 80
                    ln.split(" ").any { w -> w == q } -> 75
                    ln.contains(q) -> 60
                    ln.length >= 3 && q.contains(ln) -> 50
                    else -> 0
                }
                if (score > bestScore) {
                    bestScore = score
                    best = Hit(name, number, it.getString(2))
                }
            }
        }
        return best
    }
}

/** Clima con Open-Meteo (gratis, sin clave). */
object Wx {
    class Result(val place: String, val code: Int, val temp: Int, val max: Int, val min: Int, val rain: Int)

    private fun get(url: String): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.setRequestProperty("User-Agent", "JarvisApp/4.0")
        c.connectTimeout = 8000
        c.readTimeout = 8000
        return try {
            JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally {
            c.disconnect()
        }
    }

    /** Si hay ciudad la busca; si no, usa las coordenadas (la ubicación del teléfono). */
    fun fetch(langCode: String, city: String, loc: Pair<Double, Double>?): Result? {
        val lat: Double
        val lon: Double
        val place: String
        if (city.isNotBlank()) {
            val g = get("https://geocoding-api.open-meteo.com/v1/search?name=" + URLEncoder.encode(city, "UTF-8") +
                "&count=1&format=json&language=" + langCode)
            val r = g.optJSONArray("results")?.optJSONObject(0) ?: return null
            lat = r.getDouble("latitude")
            lon = r.getDouble("longitude")
            place = r.optString("name", city)
        } else {
            if (loc == null) return null
            lat = loc.first
            lon = loc.second
            place = ""
        }
        val w = get("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&timezone=auto&forecast_days=1")
        val cur = w.getJSONObject("current")
        val d = w.getJSONObject("daily")
        return Result(
            place,
            cur.getInt("weather_code"),
            cur.getDouble("temperature_2m").roundToInt(),
            d.getJSONArray("temperature_2m_max").getDouble(0).roundToInt(),
            d.getJSONArray("temperature_2m_min").getDouble(0).roundToInt(),
            d.getJSONArray("precipitation_probability_max").optInt(0),
        )
    }

    /** Código WMO -> clave de texto traducible. */
    fun conditionKey(code: Int): String = when (code) {
        0 -> "wxclear"
        1, 2, 3 -> "wxcloud"
        45, 48 -> "wxfog"
        in 51..57 -> "wxdrizzle"
        in 61..67, in 80..82 -> "wxrain"
        in 71..77, 85, 86 -> "wxsnow"
        in 95..99 -> "wxstorm"
        else -> "wxcloud"
    }
}

/** Notas guardadas en el teléfono. */
object NotesStore {
    private fun prefs(c: Context) = c.getSharedPreferences("jarvis", Context.MODE_PRIVATE)

    fun all(c: Context): List<String> {
        val raw = prefs(c).getString("notes", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.getString(it) }
        }.getOrDefault(emptyList())
    }

    fun add(c: Context, text: String) {
        val arr = JSONArray()
        (all(c) + text.take(500)).takeLast(100).forEach { arr.put(it) }
        prefs(c).edit().putString("notes", arr.toString()).apply()
    }

    fun clear(c: Context) {
        prefs(c).edit().remove("notes").apply()
    }
}

/** Recordatorios: se guardan y se reprograman al reiniciar el teléfono. */
object Reminders {
    private fun prefs(c: Context) = c.getSharedPreferences("jarvis", Context.MODE_PRIVATE)

    private fun load(c: Context): MutableList<Pair<Long, String>> {
        val raw = prefs(c).getString("reminders", null) ?: return mutableListOf()
        return runCatching {
            val arr = JSONArray(raw)
            MutableList(arr.length()) {
                val o = arr.getJSONObject(it)
                o.getLong("at") to o.getString("text")
            }
        }.getOrDefault(mutableListOf<Pair<Long, String>>())
    }

    private fun save(c: Context, list: List<Pair<Long, String>>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("at", it.first).put("text", it.second)) }
        prefs(c).edit().putString("reminders", arr.toString()).apply()
    }

    fun schedule(c: Context, at: Long, text: String) {
        val l = load(c)
        l.add(at to text)
        save(c, l)
        arm(c, at, text)
    }

    fun fired(c: Context, at: Long, text: String) {
        val l = load(c)
        l.removeAll { it.first == at && it.second == text }
        save(c, l)
    }

    fun rescheduleAll(c: Context) {
        val now = System.currentTimeMillis()
        val l = load(c).filter { it.first > now }
        save(c, l)
        l.forEach { arm(c, it.first, it.second) }
    }

    private fun arm(c: Context, at: Long, text: String) {
        val am = c.getSystemService(AlarmManager::class.java)
        val i = Intent(c, ReminderReceiver::class.java).putExtra("text", text).putExtra("at", at)
        val code = ((at / 1000) xor text.hashCode().toLong()).toInt()
        val pi = PendingIntent.getBroadcast(c, code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val show = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        // setAlarmClock es exacto y no necesita el permiso de alarmas exactas
        am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val text = i.getStringExtra("text") ?: return
        val at = i.getLongExtra("at", 0L)
        Reminders.fired(c, at, text)
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("reminders", "Recordatorios", NotificationManager.IMPORTANCE_HIGH))
        val n = Notification.Builder(c, "reminders")
            .setContentTitle("Jarvis")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .build()
        nm.notify((at / 1000).toInt(), n)
        JarvisService.instance?.onReminder(text)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == Intent.ACTION_BOOT_COMPLETED) Reminders.rescheduleAll(c)
    }
}
