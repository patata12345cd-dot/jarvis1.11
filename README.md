# JARVIS ULTRA — Android + Gemini

This repository contains the Android app and a small Node.js backend. The backend keeps the Gemini API key off the Android device and out of GitHub.

## Android app

- Android application module: `app/`
- Namespace/application ID: `com.demi.jarvis`
- Minimum Android version: API 26
- Compile SDK: 34
- Java/Kotlin target: 17
- Existing voice, overlay, accessibility and command features are retained.
- General conversational questions are sent to the configured JARVIS Core backend; explicit web-search commands continue to use the existing search feature.
- Conversation history is stored in a private SQLite database on the device. Use **JARVIS CORE → Borrar memoria conversacional** to erase it.

## Deploy the Gemini backend

Requirements: Node.js 20+ and a Gemini API key from [Google AI Studio](https://aistudio.google.com/app/apikey).

1. Deploy the `server/` directory to a Node hosting provider (Render, Railway, Fly.io, or your own HTTPS server).
2. Set these environment variables in the hosting provider's secret/environment settings:
   - `GEMINI_API_KEY`: your real Gemini API key.
   - `JARVIS_ACCESS_TOKEN`: a long random secret (recommended).
   - `GEMINI_MODEL`: optional; defaults to `gemini-3.8-flash`.
3. Set the start command to `npm start` and the root directory to `server`.
4. Confirm `https://YOUR-HOST/health` returns `{"status":"ok","service":"jarvis-core"}`.
5. In the Android app, open **JARVIS CORE · Gemini**, enter the HTTPS backend URL and the same access token, then save.

Never put the Gemini key in `app/`, `BuildConfig`, `gradle.properties`, GitHub source files, or the APK. The app's optional bearer token is a basic access gate, not a substitute for stronger per-user authentication; use rate limits and monitor provider usage. The backend applies a basic per-IP rate limit.

## Build locally

Install JDK 17 and Gradle 8.7, then run:

```bash
gradle --no-daemon :app:assembleDebug
```

The resulting APK is `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions runs the same debug build on pushes and pull requests to `main` or `master`, and uploads the APK as a workflow artifact.

## Notes

- Android speech recognition availability and continuous listening behavior depend on the device's recognition service, OS version, microphone permission, and foreground-service rules.
- Gemini can now request phone actions through function calling (see 4.0 below); the app executes them locally and the server never touches the device.
- The conversation database is app-private local storage. The last 12 messages are sent to the configured backend as context for each request.

### Gemini API choice

This first release uses the supported `generateContent` REST endpoint with the stable `gemini-3.8-flash` model, while keeping conversation turns in the app's local SQLite database. Google's current documentation recommends the Interactions API for new agentic workflows; we will migrate the orchestration layer when we add tool/function calling so that Android actions can be requested and verified as structured tool calls. The `/chat` endpoint returns `{ reply, actions }`; the Android app is the only thing that executes actions.

## Versión 3.0: modos nuevos

Todos funcionan por voz y se pueden disparar también desde **Funciones disponibles** en la app.

- **Rutinas:** una orden ejecuta varios pasos (`abrir:youtube; linterna; volumen+; esperar:5`).
- **Modo conversación:** habla sin decir "Jarvis" (se apaga solo tras 90 s sin hablar). Con servidor Gemini configurado, conversa libremente; en este modo se ignoran frases de 1–2 palabras.
- **Modo conducción:** lee en voz alta los mensajes que llegan y permite responder por voz (requiere acceso a notificaciones).
- **Emergencia:** a los 10 s manda un SMS con la ubicación a los contactos guardados y abre el marcador; se cancela diciendo "cancela". No reemplaza el SOS del teléfono.
- Preguntas generales: si hay servidor Gemini configurado se usa JARVIS CORE; si no, se busca en Wikipedia como antes. En voz alta solo se lee lo esencial; el texto completo queda en pantalla.

## Versión 4.0: novedades

Todo funciona por voz (sin servidor, con las frases de abajo) y, si configuraste JARVIS CORE, también hablando libremente: Gemini decide qué herramientas usar.

- **Gemini con acciones (function calling):** "ponme una alarma a las 7 y abrí el mapa". El servidor devuelve `actions`; la app las ejecuta en el teléfono.
- **Llamadas y mensajes:** "llama a mamá", "mándale un SMS a Juan que llego tarde", "mándale un WhatsApp a Ana que ya salí". El SMS sale directo; el WhatsApp se abre con el mensaje y la app intenta tocar *Enviar* con el servicio de accesibilidad (si no puede, te avisa que toques enviar).
- **Recordatorios:** "recuérdame en 2 horas sacar la ropa", "recuérdame mañana a las 8 llamar al médico". Avisan con notificación y voz, y sobreviven a reiniciar el teléfono.
- **Notas:** "anota que compré leche", "lee mis notas", "borra mis notas" (también se ven en la app).
- **Clima, batería y espacio:** "¿va a llover?", "clima en Madrid", "¿cuánta batería me queda?", "¿cuánto espacio libre tengo?". El clima usa Open-Meteo (gratis, sin clave).
- **Música:** "pausa", "siguiente", "canción anterior", "¿qué suena?". La notificación de Jarvis suma botones de Pausa y Siguiente (útil porque con música sonando Jarvis no escucha).
- **Palabra de activación propia** (en la app, además de "Jarvis") y **voz natural** con Gemini TTS ("Jarvis, voz natural" / "voz del sistema"). Si el servidor falla, vuelve sola a la voz del sistema.
- **Cámara:** "¿qué es esto?" saca una foto con la cámara trasera y Gemini la describe. La foto se reduce a 1024 px, se envía a tu servidor y no se guarda en el historial (solo el texto).

### Permisos nuevos

Contactos, llamadas, cámara, SMS y ubicación se piden con el botón **5** de *Configuración inicial*. "¿Qué suena?" usa el acceso a notificaciones (botón **6**). La cámara por voz necesita también el permiso de "mostrar sobre otras apps".

### Servidor

`/chat` ahora acepta `now` y `image` y devuelve `actions`. Nuevo `POST /tts` (variables opcionales `GEMINI_TTS_MODEL` y `GEMINI_TTS_VOICE`). El límite pasó a 90 pedidos por minuto por IP porque cada frase con voz natural es un pedido.

### Notas de esta versión

- Las órdenes en modo manos libres con música sonando siguen requiriendo el botón "Hablar" de la notificación.
- Android no deja a una app encender o apagar Wi-Fi o Bluetooth por su cuenta; "abre wifi" abre los ajustes.
- Esta versión no fue compilada en el entorno donde se escribió: compilá con GitHub Actions o `gradle :app:assembleDebug` y revisá cualquier error.
