# JARVIS ULTRA 4.1 — Android + Groq + SearXNG

JARVIS ULTRA conserva la aplicación Android, escucha continua, comandos locales, HUD, memoria SQLite y acciones del teléfono. La versión 4.1 sustituye Gemini por Groq y centraliza las búsquedas web en SearXNG.

## Arquitectura

- **Groq**: cerebro conversacional y selección de herramientas (tool calling).
- **SearXNG**: búsquedas web desde `POST /search` y como herramienta de Groq para consultas actuales.
- **Visión**: el modelo visual de Groq analiza la foto enviada desde la cámara. SearXNG no analiza imágenes.
- **Voz**: motor Text-to-Speech instalado en Android. Permite seleccionar una voz instalada, perfil masculino/femenino/robótico/natural, tono y velocidad. No depende de Groq ni necesita internet si la voz está descargada.
- **Memoria**: historial conversacional local en SQLite; se envían los últimos 12 mensajes al backend.
- **Seguridad**: las claves de Groq y la URL de SearXNG se guardan en variables de entorno del servidor, nunca en el APK.

## Desplegar JARVIS Core en Render

El servicio está configurado con `rootDir: server`.

Configurá estas variables en Render → tu servicio → Environment:

| Variable | Valor |
|---|---|
| `GROQ_API_KEY` | Tu clave privada de Groq |
| `JARVIS_ACCESS_TOKEN` | Un secreto largo y aleatorio, compartido con la app |
| `GROQ_MODEL` | `openai/gpt-oss-120b` |
| `GROQ_VISION_MODEL` | `qwen/qwen3.6-27b` |
| `SEARXNG_URL` | URL HTTPS de una instancia SearXNG accesible desde Render |

No agregues las claves al repositorio ni a la aplicación Android. La instancia SearXNG debe tener habilitada la salida JSON de su API (`format=json`). Si no configurás `SEARXNG_URL`, el chat y las acciones de Groq pueden funcionar, pero las búsquedas devolverán un aviso de configuración pendiente.

Después del deploy, comprobá:

- `https://TU-SERVICIO/health` → estado del backend, cerebro y buscador.
- En la app, abrí **JARVIS CORE · Groq + SearXNG**, pegá la URL HTTPS del servicio y el mismo `JARVIS_ACCESS_TOKEN`.

## Aplicación Android

- ID: `com.demi.jarvis`
- Min SDK: 26
- Compile SDK: 34
- Java/Kotlin: 17

La app conserva los comandos del teléfono y envía las consultas generales al backend. Las búsquedas explícitas se envían a SearXNG. La cámara se analiza mediante el modelo visual de Groq.

En **Voz y nombre** podés seleccionar una voz instalada, perfil, tono y velocidad, y escuchar una prueba. Las voces disponibles dependen de los motores TTS instalados en el dispositivo.

## Compilar

Con JDK 17 y Gradle instalado:

```bash
gradle --no-daemon :app:assembleDebug
```

El APK se genera en `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions también compila el proyecto y publica el APK como artifact.

## Seguridad y privacidad

- Nunca guardes `GROQ_API_KEY` en archivos Android, Gradle, GitHub ni dentro del APK.
- Usá un `JARVIS_ACCESS_TOKEN` largo y privado.
- La memoria SQLite está en el almacenamiento privado de la app y puede borrarse desde JARVIS CORE.
- La foto de cámara se transmite al backend para su análisis y no se incorpora como imagen a la memoria local.
- Las acciones de Android las ejecuta la propia app; el servidor solo devuelve instrucciones estructuradas.
- La disponibilidad de Groq, sus modelos y sus límites depende de tu cuenta y del modelo habilitado.

## Límites de voz

Groq es el cerebro y no ofrece por sí solo clonación de voz ni síntesis de audio. En esta versión se usa el TTS local de Android, con voces instaladas por el usuario. La clonación de voz queda desacoplada para integrar más adelante un proveedor específico o un motor local con consentimiento explícito.

## Importante: modelos de Groq y seguridad (4.1.1)

- Groq dio de baja `llama-3.3-70b-versatile` (16/08/2026) y `meta-llama/llama-4-scout-17b-16e-instruct` (17/07/2026). Los valores por defecto ahora son `openai/gpt-oss-120b` (texto y herramientas) y `qwen/qwen3.6-27b` (cámara). **Actualizá `GROQ_MODEL` y `GROQ_VISION_MODEL` en el panel de Render**: las variables que ya estén cargadas tienen prioridad sobre el código.
- `JARVIS_ACCESS_TOKEN` ahora es **obligatorio**: sin token el servidor responde 503 (solo `ALLOW_NO_TOKEN=true` lo deja abierto, para pruebas locales). La dirección del servidor está dentro del APK, así que no debe quedar abierto.
- Si una consulta usó búsqueda web, el servidor no devuelve llamadas, mensajes ni capturas: una página maliciosa podría intentar darle órdenes al modelo.
- Si Groq falla al armar una llamada a herramienta (HTTP 400), se reintenta sin herramientas.
- `/health` muestra el modelo y si el token está configurado.
