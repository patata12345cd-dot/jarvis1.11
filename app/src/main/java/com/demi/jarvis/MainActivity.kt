package com.demi.jarvis

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.*

class MainActivity : Activity() {
    private lateinit var list: LinearLayout
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun btn(t: String, f: () -> Unit) = Button(this).apply { text = t; setOnClickListener { f() } }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(32), dp(20), dp(20)) }
        root.addView(TextView(this).apply { text = "JARVIS"; textSize = 30f; setTextColor(0xFF1976D2.toInt()) })
        root.addView(TextView(this).apply { text = "Di \"Jarvis\" + tu orden. Sigue activo en segundo plano." })

        root.addView(btn("1. Permiso de micrófono y notificaciones") {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS), 1)
        })
        root.addView(btn("2. Permiso para mostrar cuadros sobre otras apps") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })
        root.addView(btn("3. Activar accesibilidad (capturas, inicio, atrás)") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(btn("4. Permiso No molestar (silencia el pitido)") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        })
        root.addView(btn("▶ Iniciar Jarvis") { startForegroundService(Intent(this, JarvisService::class.java)) })
        root.addView(btn("■ Detener Jarvis") { stopService(Intent(this, JarvisService::class.java)) })

        root.addView(TextView(this).apply { text = "\nMis comandos (toca uno para borrarlo)"; textSize = 18f })
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list)

        // Agregar comando nuevo
        val trig = EditText(this).apply { hint = "Frase (ej: clipea eso)" }
        val spin = Spinner(this).apply { adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, Action.values().map { it.name }) }
        val param = EditText(this).apply { hint = "Parámetro (app, URL o texto a decir; opcional)" }
        root.addView(TextView(this).apply { text = "\nAgregar comando"; textSize = 18f })
        root.addView(trig); root.addView(spin); root.addView(param)
        root.addView(btn("Agregar") {
            val t = trig.text.toString().trim()
            if (t.isNotEmpty()) {
                val l = CommandStore.all(this); l.add(Cmd(t, Action.valueOf(spin.selectedItem as String), param.text.toString().trim()))
                CommandStore.save(this, l); trig.setText(""); param.setText(""); refresh()
            }
        })
        setContentView(ScrollView(this).apply { addView(root) })
        refresh()
    }

    private fun refresh() {
        list.removeAllViews()
        CommandStore.all(this).forEachIndexed { i, c ->
            list.addView(TextView(this).apply {
                text = "“${c.trigger}” → ${c.action}${if (c.param.isNotEmpty()) " (${c.param})" else ""}"
                setPadding(0, dp(10), 0, dp(10)); setTextColor(Color.DKGRAY)
                setOnClickListener {
                    val l = CommandStore.all(this@MainActivity); l.removeAt(i)
                    CommandStore.save(this@MainActivity, l); refresh()
                }
            })
        }
    }
}
