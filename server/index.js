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

app.disable('x-powered-by');
app.use(helmet());
app.use(express.json({ limit: '32kb' }));
app.use(rateLimit({ windowMs: 60_000, limit: 20, standardHeaders: 'draft-7', legacyHeaders: false }));

function authorized(req) {
  if (!accessToken) return true; // Set JARVIS_ACCESS_TOKEN in production to require an app token.
  const supplied = (req.get('authorization') || '').replace(/^Bearer\s+/i, '');
  const a = Buffer.from(supplied);
  const b = Buffer.from(accessToken);
  return a.length === b.length && crypto.timingSafeEqual(a, b);
}

app.get('/health', (_req, res) => res.json({ status: 'ok', service: 'jarvis-core' }));

app.post('/chat', async (req, res) => {
  if (!authorized(req)) return res.status(401).json({ error: 'No autorizado.' });
  if (!apiKey) return res.status(503).json({ error: 'El servidor no tiene GEMINI_API_KEY configurada.' });

  const message = typeof req.body?.message === 'string' ? req.body.message.trim() : '';
  if (!message || message.length > 4000) {
    return res.status(400).json({ error: 'El mensaje es obligatorio y debe tener hasta 4000 caracteres.' });
  }

  const history = Array.isArray(req.body?.history) ? req.body.history.slice(-16) : [];
  const contents = history
    .filter(item => item && ['user', 'model'].includes(item.role) && typeof item.text === 'string')
    .map(item => ({ role: item.role, parts: [{ text: item.text.slice(0, 4000) }] }));

  // Ensure the current user message is present exactly once at the end.
  const last = contents.at(-1);
  if (!last || last.role !== 'user' || last.parts[0].text !== message) {
    contents.push({ role: 'user', parts: [{ text: message }] });
  }

  try {
    const response = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent`,
      {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'x-goog-api-key': apiKey },
        body: JSON.stringify({
          systemInstruction: {
            parts: [{ text: 'Sos JARVIS, un asistente personal para Android. Respondé en el idioma del usuario, normalmente español rioplatense. Sé claro, útil y honesto. No afirmes haber ejecutado acciones del teléfono: la app debe ejecutarlas mediante herramientas locales y confirmar el resultado. No inventes acceso a sensores, archivos ni aplicaciones. Tus respuestas se leen en voz alta: sé breve (1 a 3 oraciones) salvo que pidan detalle.' }]
          },
          contents,
          generationConfig: { temperature: 0.7, maxOutputTokens: 900 }
        }),
        signal: AbortSignal.timeout(40_000)
      }
    );

    const payload = await response.json().catch(() => ({}));
    if (!response.ok) {
      const detail = payload?.error?.message || `Gemini respondió HTTP ${response.status}`;
      console.error('Gemini API error:', response.status, detail);
      return res.status(502).json({ error: 'No se pudo completar la consulta a Gemini.' });
    }

    const reply = payload?.candidates?.[0]?.content?.parts
      ?.map(part => part.text || '')
      .join('')
      .trim();
    if (!reply) return res.status(502).json({ error: 'Gemini no devolvió texto.' });
    return res.json({ reply });
  } catch (error) {
    console.error('Gemini request failed:', error?.message || error);
    return res.status(502).json({ error: 'Error de conexión con Gemini.' });
  }
});

app.listen(port, '0.0.0.0', () => console.log(`Jarvis Core listening on ${port}`));
