package com.demi.jarvis

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*

class MainActivity : Activity() {
    private val BG = 0xFF050B18.toInt()
    private val CARD = 0xFF0C1A33.toInt()
    private val CYAN = 0xFF4FC3F7.toInt()
    private val MUTED = 0xFF8FA3BF.toInt()
    private val LINE = 0x3329B6F6
    private lateinit var list: LinearLayout
    private lateinit var status: TextView
    private lateinit var mainBtn: Button
    private lateinit var langSpin: Spinner
    private lateinit var scroll: ScrollView
    private lateinit var fnCard: LinearLayout
    private lateinit var addCard: LinearLayout
    private lateinit var trig: EditText
    private lateinit var spin: Spinner
    private lateinit var param: EditText
    private lateinit var notesView: TextView

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun shape(color: Int, radius: Int, stroke: Int = 0) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat(); if (stroke != 0) setStroke(dp(1), stroke)
    }
    private fun lp(top: Int = 0) = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(top) }

    private fun text(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    }

    private fun card(title: String, subtitle: String? = null): LinearLayout {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = shape(CARD, 20, LINE)
            setPadding(dp(18), dp(16), dp(18), dp(18)); layoutParams = lp(16)
        }
        c.addView(text(title, 17f, Color.WHITE, true))
        if (subtitle != null) c.addView(text(subtitle, 13f, MUTED).apply { setPadding(0, dp(2), 0, 0) })
        return c
    }

    private fun mainButton(): Button = Button(this).apply {
        isAllCaps = false; stateListAnimator = null; textSize = 16f; setTextColor(Color.WHITE)
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        setPadding(dp(16), dp(16), dp(16), dp(16)); layoutParams = lp(18)
    }

    private fun gradient(a: Int, b: Int) = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(a, b)).apply {
        cornerRadius = dp(28).toFloat()
    }

    private fun ghost(t: String, onClick: () -> Unit) = Button(this).apply {
        text = t; isAllCaps = false; stateListAnimator = null; textSize = 14f; setTextColor(CYAN)
        gravity = Gravity.CENTER_VERTICAL or Gravity.START
        background = shape(0x00000000, 14, 0x8829B6F6.toInt()); setPadding(dp(16), dp(12), dp(16), dp(12))
        layoutParams = lp(10); setOnClickListener { onClick() }
    }

    private fun field(h: String) = EditText(this).apply {
        hint = h; setHintTextColor(MUTED); setTextColor(Color.WHITE); textSize = 15f; setSingleLine()
        background = shape(0xFF091427.toInt(), 12, LINE); setPadding(dp(14), dp(12), dp(14), dp(12))
        layoutParams = lp(10)
    }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        window.statusBarColor = BG
        window.navigationBarColor = BG
        window.decorView.systemUiVisibility = 0

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(28), dp(20), dp(32))
        }

        // Cabecera
        root.addView(OrbView(this).apply { intensity = 0.6f; layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(210)) })
        root.addView(text("J A R V I S", 30f, CYAN, true).apply { gravity = Gravity.CENTER })
        root.addView(text("Tu asistente de voz", 14f, MUTED).apply { gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0) })
        status = text("", 13f, MUTED, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, 0) }
        root.addView(status)
        mainBtn = mainButton().apply {
            setOnClickListener {
                if (JarvisService.running) stopService(Intent(this@MainActivity, JarvisService::class.java))
                else startForegroundService(Intent(this@MainActivity, JarvisService::class.java))
                Handler(Looper.getMainLooper()).postDelayed({ updateStatus() }, 600)
                Handler(Looper.getMainLooper()).postDelayed({ updateStatus() }, 1800)
            }
        }
        root.addView(mainBtn)

        // Idioma
        val langCard = card("Idioma", "Jarvis escucha y habla en un idioma a la vez. También podés decir: \"Jarvis, speak English\".")
        langSpin = Spinner(this).apply {
            adapter = object : ArrayAdapter<String>(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, Langs.all.map { it.label }) {
                override fun getView(p: Int, v: View?, parent: ViewGroup): View =
                    (super.getView(p, v, parent) as TextView).apply { setTextColor(Color.WHITE) }
            }
            background = shape(0xFF091427.toInt(), 12, LINE); setPadding(dp(8), dp(6), dp(8), dp(6)); layoutParams = lp(10)
            setSelection(Langs.all.indexOfFirst { it.code == Langs.current(this@MainActivity).code })
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    Langs.save(this@MainActivity, Langs.all[pos].code)
                }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }
        langCard.addView(langSpin)
        root.addView(langCard)

        // Voz y palabra de activación
        val vPrefs = getSharedPreferences("jarvis", MODE_PRIVATE)
        val voiceCard = card("Voz y nombre", "La voz se genera con el motor TTS de Android. Elegí una voz instalada, perfil, tono y velocidad; no requiere conexión.")
        voiceCard.addView(Switch(this).apply {
            text = "Voz personalizada (Android)"; setTextColor(Color.WHITE); textSize = 14f
            isChecked = vPrefs.getBoolean("natural", false); layoutParams = lp(12)
            setOnCheckedChangeListener { _, on ->
                if (on && JarvisAiClient.backendUrl(this@MainActivity).isBlank()) {
                    isChecked = false
                    Toast.makeText(this@MainActivity, "Primero configurá el servidor en JARVIS CORE", Toast.LENGTH_LONG).show()
                } else vPrefs.edit().putBoolean("natural", on).apply()
            }
        })
        val voicePrefs = getSharedPreferences("jarvis_voice", MODE_PRIVATE)
        voiceCard.addView(text("Perfil de voz", 13f, MUTED).apply { setPadding(0, dp(12), 0, 0) })
        val profileKeys = listOf("natural", "male", "female", "robotic")
        val profileSpin = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Natural", "Masculina", "Femenina", "Robótica"))
            setSelection(profileKeys.indexOf(voicePrefs.getString("profile", "natural")).coerceAtLeast(0))
            layoutParams = lp(6)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    voicePrefs.edit().putString("profile", profileKeys[position]).putString("voice_name", "").apply()
                }
                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        }
        voiceCard.addView(profileSpin)
        voiceCard.addView(text("Voz instalada", 13f, MUTED).apply { setPadding(0, dp(10), 0, 0) })
        val voiceSpin = Spinner(this).apply { layoutParams = lp(6) }
        voiceCard.addView(voiceSpin)
        lateinit var voiceEngine: android.speech.tts.TextToSpeech
        voiceEngine = android.speech.tts.TextToSpeech(this) { result ->
            if (result == android.speech.tts.TextToSpeech.SUCCESS) {
                val installed = voiceEngine.voices?.sortedBy { it.name } ?: emptyList()
                val labels = listOf("Automática (perfil elegido)") + installed.map { "${it.name} · ${it.locale.displayName}" }
                runOnUiThread {
                    voiceSpin.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
                    val saved = voicePrefs.getString("voice_name", "").orEmpty()
                    voiceSpin.setSelection((installed.indexOfFirst { it.name == saved } + 1).coerceAtLeast(0))
                    voiceSpin.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                        override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                            voicePrefs.edit().putString("voice_name", if (position == 0) "" else installed.getOrNull(position - 1)?.name.orEmpty()).apply()
                        }
                        override fun onNothingSelected(parent: AdapterView<*>?) {}
                    }
                }
            }
        }
        voiceCard.addView(text("Tono", 13f, MUTED).apply { setPadding(0, dp(10), 0, 0) })
        val pitchSeek = SeekBar(this).apply {
            max = 100; progress = voicePrefs.getInt("pitch", 100) - 50; layoutParams = lp(2)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seek: SeekBar?, value: Int, user: Boolean) { if (user) voicePrefs.edit().putInt("pitch", value + 50).apply() }
                override fun onStartTrackingTouch(seek: SeekBar?) {}
                override fun onStopTrackingTouch(seek: SeekBar?) {}
            })
        }
        voiceCard.addView(pitchSeek)
        voiceCard.addView(text("Velocidad", 13f, MUTED).apply { setPadding(0, dp(8), 0, 0) })
        val speedSeek = SeekBar(this).apply {
            max = 100; progress = voicePrefs.getInt("speed", 100) - 50; layoutParams = lp(2)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seek: SeekBar?, value: Int, user: Boolean) { if (user) voicePrefs.edit().putInt("speed", value + 50).apply() }
                override fun onStartTrackingTouch(seek: SeekBar?) {}
                override fun onStopTrackingTouch(seek: SeekBar?) {}
            })
        }
        voiceCard.addView(speedSeek)
        voiceCard.addView(ghost("Probar voz") { 
            val sample = "Hola. Soy JARVIS, tu asistente personal."
            voiceEngine.setPitch((voicePrefs.getInt("pitch", 100) / 100f).coerceIn(0.5f, 1.5f))
            voiceEngine.setSpeechRate((voicePrefs.getInt("speed", 100) / 100f).coerceIn(0.5f, 1.5f))
            voiceEngine.voices?.firstOrNull { it.name == voicePrefs.getString("voice_name", "") }?.let { voiceEngine.voice = it }
            voiceEngine.speak(sample, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "voice_preview")
        })
        val wakeField = field("Otra palabra para llamarlo (ej: oye Jarvis, Viernes)").apply { setText(vPrefs.getString("wakeWord", "")) }
        voiceCard.addView(wakeField)
        voiceCard.addView(ghost("Guardar palabra de activación") {
            vPrefs.edit().putString("wakeWord", wakeField.text.toString().trim()).apply()
            Toast.makeText(this, "Guardado. \"Jarvis\" sigue funcionando.", Toast.LENGTH_SHORT).show()
        })
        root.addView(voiceCard)

        // Notas
        val notesCard = card("Notas", "Decí \"Jarvis, anota que...\", \"lee mis notas\" o \"borra mis notas\". Los recordatorios llegan como notificación.")
        notesView = text("", 13f, Color.WHITE).apply { setPadding(0, dp(10), 0, 0) }
        notesCard.addView(notesView)
        notesCard.addView(ghost("Borrar todas las notas") {
            NotesStore.clear(this); updateNotes()
        })
        root.addView(notesCard)

        // Música
        val musicCard = card("Música", "Evita que la música se corte. Con música sonando, Jarvis no escucha: para darle una orden tocá \"Hablar\" en la notificación.")
        val prefs = getSharedPreferences("jarvis", MODE_PRIVATE)
        musicCard.addView(Switch(this).apply {
            text = "Pausar la escucha mientras suena música"; setTextColor(Color.WHITE); textSize = 14f
            isChecked = prefs.getBoolean("musicMode", true); layoutParams = lp(12)
            setOnCheckedChangeListener { _, on -> prefs.edit().putBoolean("musicMode", on).apply() }
        })
        root.addView(musicCard)

        // Configuración inicial
        val setup = card("Configuración inicial", "Hacelo una sola vez, en orden")
        setup.addView(ghost("1   Micrófono, notificaciones y llamadas") {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS, Manifest.permission.ANSWER_PHONE_CALLS), 1)
        })
        setup.addView(ghost("2   Mostrar cuadros sobre otras apps") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        })
        setup.addView(ghost("3   Accesibilidad (capturas, inicio, atrás)") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        setup.addView(ghost("4   No molestar (silencia el pitido)") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        })
        setup.addView(ghost("5   Contactos, llamadas, SMS, cámara y ubicación") {
            requestPermissions(arrayOf(
                Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE, Manifest.permission.SEND_SMS,
                Manifest.permission.CAMERA, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION
            ), 3)
        })
        setup.addView(ghost("6   Acceso a notificaciones (qué suena y modo conducción)") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        })
        root.addView(setup)

        // JARVIS CORE: configuración del backend seguro de Gemini
        val aiCard = card("JARVIS CORE · Groq + SearXNG", "La clave de Gemini vive en tu servidor, nunca dentro del APK. Pegá la URL HTTPS de tu backend Groq + SearXNG.")
        val aiPrefs = getSharedPreferences("jarvis_ai", MODE_PRIVATE)
        val backendField = field("https://jarvis-ultra-core.onrender.com").apply {
            setText(aiPrefs.getString("backend_url", "") ?: "")
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
        }
        val tokenField = field("Token de acceso del servidor (opcional)").apply {
            setText(aiPrefs.getString("access_token", "") ?: "")
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        aiCard.addView(backendField)
        aiCard.addView(tokenField)
        aiCard.addView(Button(this).apply {
            text = "Guardar conexión JARVIS CORE"; isAllCaps = false; stateListAnimator = null
            setTextColor(Color.WHITE); background = gradient(0xFF29B6F6.toInt(), 0xFF1565C0.toInt()); layoutParams = lp(12)
            setOnClickListener {
                val url = backendField.text.toString().trim().trimEnd('/')
                if (!url.startsWith("https://")) {
                    Toast.makeText(this@MainActivity, "La URL debe comenzar con https://", Toast.LENGTH_LONG).show()
                } else {
                    JarvisAiClient.saveConfiguration(this@MainActivity, url, tokenField.text.toString())
                    Toast.makeText(this@MainActivity, "Conexión de JARVIS CORE guardada", Toast.LENGTH_SHORT).show()
                }
            }
        })
        aiCard.addView(ghost("Borrar memoria conversacional") {
            android.app.AlertDialog.Builder(this)
                .setTitle("Borrar memoria de Jarvis")
                .setMessage("Se eliminará el historial local de conversaciones. Esta acción no se puede deshacer.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Borrar") { _, _ ->
                    JarvisMemoryDb(this).clear()
                    Toast.makeText(this, "Memoria borrada", Toast.LENGTH_SHORT).show()
                }.show()
        })
        root.addView(aiCard)

        // Modo conducción
        val drive = card("Modo conducción", "Lee en voz alta los mensajes que te llegan y te deja responder por voz. También: \"Jarvis, modo conducción\".")
        drive.addView(Switch(this).apply {
            text = "Leer mensajes en voz alta"; setTextColor(Color.WHITE); textSize = 14f
            isChecked = prefs.getBoolean("driving", false); layoutParams = lp(12)
            setOnCheckedChangeListener { _, on -> prefs.edit().putBoolean("driving", on).apply() }
        })
        drive.addView(ghost("Dar acceso a las notificaciones") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        })
        root.addView(drive)

        // Emergencia
        val em = card("Emergencia", "Decí \"Jarvis, emergencia\": a los 10 segundos avisa por SMS con tu ubicación a estos contactos y abre el teléfono para llamar. Podés cancelar diciendo \"cancela\". No reemplaza el SOS de tu teléfono.")
        val emContacts = field("Contactos: números separados por coma").apply { setText(prefs.getString("emContacts", "")) }
        val emNumber = field("Número a marcar (ej: 911)").apply { setText(prefs.getString("emNumber", "911")) }
        em.addView(emContacts); em.addView(emNumber)
        em.addView(ghost("Guardar contactos") {
            prefs.edit().putString("emContacts", emContacts.text.toString().trim())
                .putString("emNumber", emNumber.text.toString().trim().ifEmpty { "911" }).apply()
            Toast.makeText(this, "Guardado", Toast.LENGTH_SHORT).show()
        })
        em.addView(ghost("Permisos: mensajes (SMS) y ubicación") {
            requestPermissions(arrayOf(Manifest.permission.SEND_SMS, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 2)
        })
        root.addView(em)

        // Funciones disponibles
        fnCard = card("Funciones disponibles", "Tocá una función para crearle tu propia frase. Decí \"Jarvis, quiero agregar funciones\" para volver acá.")
        root.addView(fnCard)

        // Comandos
        val cmds = card("Mis comandos", "Decí \"Jarvis\" y la frase")
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = lp(6) }
        cmds.addView(list)
        root.addView(cmds)

        // Agregar comando
        addCard = card("Agregar comando")
        trig = field("Frase (ej: clipea eso)")
        spin = Spinner(this).apply {
            adapter = object : ArrayAdapter<String>(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, Action.values().map { it.label }) {
                override fun getView(p: Int, v: View?, parent: ViewGroup): View =
                    (super.getView(p, v, parent) as TextView).apply { setTextColor(Color.WHITE) }
            }
            background = shape(0xFF091427.toInt(), 12, LINE); setPadding(dp(8), dp(6), dp(8), dp(6)); layoutParams = lp(10)
        }
        param = field("Parámetro (opcional)")
        val stepHelp = text("Pasos disponibles (separados por ;): abrir:app · captura · linterna o linterna:off · volumen+ · volumen- · silencio · hora · cancion:nombre · decir:texto · web:dirección · alarma:7:30 · inicio · atras · grabar · parar · traducir · idioma:en · buscar:tema · conduccion · llamar:mamá · mensaje:Juan|hola|whatsapp · recordar:30|sacar la ropa · nota:texto · clima:ciudad · bateria · pausa · siguiente · anterior · mirar · esperar:5", 12f, MUTED).apply {
            setPadding(0, dp(8), 0, 0); visibility = View.GONE
        }
        spin.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                val a = Action.values()[pos]
                param.hint = if (a.hint.isEmpty()) "Esta función no necesita parámetro" else a.hint
                stepHelp.visibility = if (a == Action.ROUTINE) View.VISIBLE else View.GONE
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        addCard.addView(trig); addCard.addView(spin); addCard.addView(param); addCard.addView(stepHelp)
        addCard.addView(Button(this).apply {
            text = "Agregar"; isAllCaps = false; stateListAnimator = null; setTextColor(Color.WHITE); textSize = 15f
            background = gradient(0xFF29B6F6.toInt(), 0xFF1565C0.toInt()); layoutParams = lp(14)
            setOnClickListener {
                val t = trig.text.toString().trim()
                if (t.isNotEmpty()) {
                    val l = CommandStore.all(this@MainActivity)
                    l.add(Cmd(t, Action.values()[spin.selectedItemPosition], param.text.toString().trim()))
                    CommandStore.save(this@MainActivity, l); trig.setText(""); param.setText(""); refresh()
                }
            }
        })
        root.addView(addCard)

        // Lista de todas las funciones (se arma al final porque usa el formulario de arriba)
        Action.values().forEachIndexed { i, a ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; background = shape(0xFF091427.toInt(), 12)
                setPadding(dp(14), dp(10), dp(14), dp(10)); layoutParams = lp(8)
            }
            row.addView(text(a.label, 15f, Color.WHITE, true))
            if (a.example.isNotEmpty()) row.addView(text("“" + a.example + "”", 12f, CYAN))
            row.setOnClickListener {
                spin.setSelection(i); trig.requestFocus()
                scroll.post { scroll.smoothScrollTo(0, addCard.top) }
            }
            fnCard.addView(row)
        }

        scroll = ScrollView(this).apply { setBackgroundColor(BG); addView(root) }
        setContentView(scroll)
        refresh()
        goToFunctions(intent)
    }

    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i)
        setIntent(i)
        goToFunctions(i)
    }

    private fun goToFunctions(i: Intent?) {
        if (i?.getStringExtra("goto") == "functions") scroll.post { scroll.smoothScrollTo(0, fnCard.top) }
    }

    override fun onResume() {
        super.onResume(); updateStatus(); updateNotes()
        langSpin.setSelection(Langs.all.indexOfFirst { it.code == Langs.current(this).code })
    }

    private fun updateNotes() {
        val n = NotesStore.all(this)
        notesView.text = if (n.isEmpty()) "Todavía no tenés notas." else n.takeLast(10).joinToString("\n") { "•  $it" }
    }

    private fun updateStatus() {
        val on = JarvisService.running
        status.text = if (on) "●  ACTIVO, ESCUCHANDO" else "○  DETENIDO"
        status.setTextColor(if (on) 0xFF66BB6A.toInt() else MUTED)
        mainBtn.text = if (on) "DETENER JARVIS" else "INICIAR JARVIS"
        mainBtn.background = if (on) gradient(0xFFEF5350.toInt(), 0xFFC62828.toInt())
        else gradient(0xFF29B6F6.toInt(), 0xFF1565C0.toInt())
    }

    private fun refresh() {
        list.removeAllViews()
        CommandStore.all(this).forEachIndexed { i, c ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = shape(0xFF091427.toInt(), 12); setPadding(dp(14), dp(10), dp(6), dp(10)); layoutParams = lp(8)
            }
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
            col.addView(text("“${c.trigger}”", 15f, Color.WHITE, true))
            col.addView(text("${c.action.label}${if (c.param.isNotEmpty()) "  ·  ${c.param}" else ""}", 12f, CYAN))
            row.addView(col)
            row.addView(text("✕", 18f, MUTED).apply {
                setPadding(dp(14), dp(8), dp(14), dp(8))
                setOnClickListener {
                    val l = CommandStore.all(this@MainActivity); l.removeAt(i)
                    CommandStore.save(this@MainActivity, l); refresh()
                }
            })
            list.addView(row)
        }
    }
}
