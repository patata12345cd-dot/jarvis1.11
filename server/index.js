import crypto from 'node:crypto';
import express from 'express';
import helmet from 'helmet';
import rateLimit from 'express-rate-limit';

const app = express();
app.set('trust proxy', 1); // detrás de Render/Railway: el límite por IP usa la IP real del cliente
const port = Number(process.env.PORT || 8080);
const apiKey = process.env.GEMINI_API_KEY;
const accessToken = process.env.JARVIS_ACCESS_TOKEN || '';
const model = process.env.GEMINI_MODEL || 'gemini-3.8-flash';
const ttsModel = process.env.GEMINI_TTS_MODEL || 'gemini-2.5-flash-preview-tts';
const ttsVoice = process.env.GEMINI_TTS_VOICE || 'Charon';
const API = 'https://generativelanguage.googleapis.com/v1beta/models';

app.disable('x-powered-by');
app.use(helmet());
app.use(express.json({ limit: '6mb' })); // la foto de la cámara viaja en base64
app.use(rateLimit({ windowMs: 60_000, limit: 90, standardHeaders: 'draft-7', legacyHeaders: false }));

function authorized(req) {
  if (!accessToken) return true; // Set JARVIS_ACCESS_TOKEN in production to require an app token.
  const supplied = (req.get('authorization') || '').replace(/^Bearer\s+/i, '');
  const a = Buffer.from(supplied);
  const b = Buffer.from(accessToken);
  return a.length === b.length && crypto.timingSafeEqual(a, b);
}

// Herramientas que Gemini puede pedirle a la app (la app las ejecuta en el teléfono).
const S = (description) => ({ type: 'STRING', description });
const I = (description) => ({ type: 'INTEGER', description });
const tools = [{
  functionDeclarations: [
    { name: 'set_alarm', description: 'Pone una alarma del reloj a una hora del día (formato 24 h).',
      parameters: { type: 'OBJECT', properties: { hour: I('Hora 0-23'), minute: I('Minutos 0-59') }, required: ['hour'] } },
    { name: 'set_reminder', description: 'Crea un recordatorio que avisa con notificación y voz. Calculá los minutos desde la fecha y hora actual.',
      parameters: { type: 'OBJECT', properties: { text: S('Qué hay que recordar'), minutes_from_now: I('Minutos desde ahora hasta el aviso') }, required: ['text', 'minutes_from_now'] } },
    { name: 'open_app', description: 'Abre una aplicación instalada por su nombre.',
      parameters: { type: 'OBJECT', properties: { name: S('Nombre de la app, ej: WhatsApp') }, required: ['name'] } },
    { name: 'play_song', description: 'Reproduce una canción en YouTube Music.',
      parameters: { type: 'OBJECT', properties: { query: S('Canción y artista') }, required: ['query'] } },
    { name: 'call_contact', description: 'Llama por teléfono a un contacto o número.',
      parameters: { type: 'OBJECT', properties: { name: S('Nombre del contacto o número') }, required: ['name'] } },
    { name: 'send_message', description: 'Manda un mensaje de texto a un contacto por SMS o WhatsApp.',
      parameters: { type: 'OBJECT', properties: { contact: S('Nombre del contacto o número'), text: S('Texto del mensaje'), via: S('"sms" o "whatsapp"') }, required: ['contact', 'text'] } },
    { name: 'save_note', description: 'Guarda una nota de texto.',
      parameters: { type: 'OBJECT', properties: { text: S('Contenido de la nota') }, required: ['text'] } },
    { name: 'read_notes', description: 'Lee en voz alta las notas guardadas.', parameters: { type: 'OBJECT', properties: {} } },
    { name: 'get_weather', description: 'Dice el clima de hoy. Sin ciudad usa la ubicación del teléfono.',
      parameters: { type: 'OBJECT', properties: { city: S('Ciudad (opcional)') } } },
    { name: 'get_battery', description: 'Dice el nivel de batería del teléfono.', parameters: { type: 'OBJECT', properties: {} } },
    { name: 'get_storage', description: 'Dice el espacio libre del teléfono.', parameters: { type: 'OBJECT', properties: {} } },
    { name: 'media_control', description: 'Controla la música que está sonando.',
      parameters: { type: 'OBJECT', properties: { action: { type: 'STRING', enum: ['play_pause', 'next', 'previous', 'now_playing'] } }, required: ['action'] } },
    { name: 'flashlight', description: 'Enciende o apaga la linterna.',
      parameters: { type: 'OBJECT', properties: { on: { type: 'BOOLEAN', description: 'true enciende, false apaga' } }, required: ['on'] } },
    { name: 'set_volume', description: 'Sube, baja o silencia el volumen.',
      parameters: { type: 'OBJECT', properties: { direction: { type: 'STRING', enum: ['up', 'down', 'mute'] } }, required: ['direction'] } },
    { name: 'take_screenshot', description: 'Saca una captura de pantalla.', parameters: { type: 'OBJECT', properties: {} } },
    { name: 'look_with_camera', description: 'Saca una foto con la cámara trasera y responde sobre lo que se ve.',
      parameters: { type: 'OBJECT', properties: { question: S('Qué quiere saber el usuario sobre lo que ve') } } }
  ]
}];

function systemPrompt(now) {
  return 'Sos JARVIS, un asistente personal para Android. Respondé en el idioma del usuario, normalmente español rioplatense. ' +
    'Sé claro, útil y honesto. Tus respuestas se leen en voz alta: sé breve (1 a 3 oraciones) salvo que pidan detalle. ' +
    'Tenés herramientas para controlar el teléfono (alarmas, recordatorios, llamadas, mensajes, notas, clima, batería, música, apps, linterna, volumen, capturas y cámara). ' +
    'Cuando el usuario pida una de esas acciones, llamá a la herramienta correspondiente en lugar de decir que la hiciste; podés llamar varias en una misma respuesta. ' +
    'Después de usar herramientas respondé con una confirmación muy corta o con nada. ' +
    'Si piden una acción del teléfono que ninguna herramienta cubre, decí que todavía no podés hacerla. No inventes acceso a sensores, archivos ni aplicaciones.' +
    (now ? ` Fecha y hora actual del usuario: ${now}.` : '');
}

app.get('/health', (_req, res) => res.json({ status: 'ok', service: 'jarvis-core' }));

app.post('/chat', async (req, res) => {
  if (!authorized(req)) return res.status(401).json({ error: 'No autorizado.' });
  if (!apiKey) return res.status(503).json({ error: 'El servidor no tiene GEMINI_API_KEY configurada.' });

  const message = typeof req.body?.message === 'string' ? req.body.message.trim() : '';
  if (!message || message.length > 4000) {
    return res.status(400).json({ error: 'El mensaje es obligatorio y debe tener hasta 4000 caracteres.' });
  }

  const image = typeof req.body?.image === 'string' ? req.body.image : '';
  if (image && (image.length > 4_500_000 || !/^[A-Za-z0-9+/=]+$/.test(image))) {
    return res.status(400).json({ error: 'La imagen no es válida o es demasiado grande.' });
  }
  const now = typeof req.body?.now === 'string' && /^[0-9T:+\-Z.]{10,40}$/.test(req.body.now) ? req.body.now : '';

  const history = Array.isArray(req.body?.history) ? req.body.history.slice(-16) : [];
  const contents = history
    .filter(item => item && ['user', 'model'].includes(item.role) && typeof item.text === 'string')
    .map(item => ({ role: item.role, parts: [{ text: item.text.slice(0, 4000) }] }));

  // Ensure the current user message is present exactly once at the end.
  const last = contents.at(-1);
  if (!last || last.role !== 'user' || last.parts[0].text !== message) {
    contents.push({ role: 'user', parts: [{ text: message }] });
  }
  // Con foto: la imagen va primero y se responde solo con texto (sin herramientas).
  if (image) contents.at(-1).parts.unshift({ inlineData: { mimeType: 'image/jpeg', data: image } });

  try {
    const body = {
      systemInstruction: { parts: [{ text: systemPrompt(now) }] },
      contents,
      generationConfig: { temperature: 0.7, maxOutputTokens: 900 }
    };
    if (!image) {
      body.tools = tools;
      body.toolConfig = { functionCallingConfig: { mode: 'AUTO' } };
    }
    const response = await fetch(`${API}/${encodeURIComponent(model)}:generateContent`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'x-goog-api-key': apiKey },
      body: JSON.stringify(body),
      signal: AbortSignal.timeout(40_000)
    });

    const payload = await response.json().catch(() => ({}));
    if (!response.ok) {
      const detail = payload?.error?.message || `Gemini respondió HTTP ${response.status}`;
      console.error('Gemini API error:', response.status, detail);
      return res.status(502).json({ error: 'No se pudo completar la consulta a Gemini.' });
    }

    const parts = payload?.candidates?.[0]?.content?.parts || [];
    const reply = parts.map(part => part.text || '').join('').trim();
    const actions = parts
      .filter(part => part.functionCall?.name)
      .map(part => ({ name: String(part.functionCall.name), args: part.functionCall.args || {} }))
      .slice(0, 6);
    if (!reply && actions.length === 0) return res.status(502).json({ error: 'Gemini no devolvió texto.' });
    return res.json({ reply, actions });
  } catch (error) {
    console.error('Gemini request failed:', error?.message || error);
    return res.status(502).json({ error: 'Error de conexión con Gemini.' });
  }
});

// Voz natural: texto -> audio PCM 16 bits mono (Gemini TTS). La app lo reproduce directamente.
app.post('/tts', async (req, res) => {
  if (!authorized(req)) return res.status(401).json({ error: 'No autorizado.' });
  if (!apiKey) return res.status(503).json({ error: 'El servidor no tiene GEMINI_API_KEY configurada.' });

  const text = typeof req.body?.text === 'string' ? req.body.text.trim() : '';
  if (!text || text.length > 800) {
    return res.status(400).json({ error: 'El texto es obligatorio y debe tener hasta 800 caracteres.' });
  }

  try {
    const response = await fetch(`${API}/${encodeURIComponent(ttsModel)}:generateContent`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'x-goog-api-key': apiKey },
      body: JSON.stringify({
        contents: [{ parts: [{ text }] }],
        generationConfig: {
          responseModalities: ['AUDIO'],
          speechConfig: { voiceConfig: { prebuiltVoiceConfig: { voiceName: ttsVoice } } }
        }
      }),
      signal: AbortSignal.timeout(30_000)
    });
    const payload = await response.json().catch(() => ({}));
    if (!response.ok) {
      console.error('Gemini TTS error:', response.status, payload?.error?.message || '');
      return res.status(502).json({ error: 'No se pudo generar la voz.' });
    }
    const inline = (payload?.candidates?.[0]?.content?.parts || []).find(part => part.inlineData?.data)?.inlineData;
    if (!inline) return res.status(502).json({ error: 'Gemini no devolvió audio.' });
    const rate = Number(/rate=(\d+)/.exec(inline.mimeType || '')?.[1]) || 24000;
    return res.json({ audio: inline.data, sampleRate: rate });
  } catch (error) {
    console.error('Gemini TTS failed:', error?.message || error);
    return res.status(502).json({ error: 'Error de conexión con Gemini.' });
  }
});

app.listen(port, '0.0.0.0', () => console.log(`Jarvis Core listening on ${port}`));
