import crypto from 'node:crypto';
import express from 'express';
import helmet from 'helmet';
import rateLimit from 'express-rate-limit';

const app = express();
app.set('trust proxy', 1);
const port = Number(process.env.PORT || 8080);
const groqKey = process.env.GROQ_API_KEY || '';
const accessToken = process.env.JARVIS_ACCESS_TOKEN || '';
const groqModel = process.env.GROQ_MODEL || 'llama-3.3-70b-versatile';
const visionModel = process.env.GROQ_VISION_MODEL || 'meta-llama/llama-4-scout-17b-16e-instruct';
const searxngUrl = (process.env.SEARXNG_URL || '').trim().replace(/\/$/, '');
const GROQ_API = 'https://api.groq.com/openai/v1/chat/completions';

app.disable('x-powered-by');
app.use(helmet());
app.use(express.json({ limit: '6mb' }));
app.use(rateLimit({ windowMs: 60_000, limit: 60, standardHeaders: 'draft-7', legacyHeaders: false }));

function authorized(req) {
  if (!accessToken) return true;
  const supplied = (req.get('authorization') || '').replace(/^Bearer\s+/i, '');
  const a = Buffer.from(supplied), b = Buffer.from(accessToken);
  return a.length === b.length && crypto.timingSafeEqual(a, b);
}
function requireAuth(req, res) {
  if (!authorized(req)) { res.status(401).json({ error: 'No autorizado.' }); return false; }
  return true;
}
const S = (description) => ({ type: 'string', description });
const I = (description) => ({ type: 'integer', description });
const B = (description) => ({ type: 'boolean', description });
const declarations = [
  ['set_alarm','Pone una alarma del reloj a una hora del día.',{hour:I('Hora 0-23'),minute:I('Minutos 0-59')},['hour']],
  ['set_reminder','Crea un recordatorio.',{text:S('Qué recordar'),minutes_from_now:I('Minutos desde ahora')},['text','minutes_from_now']],
  ['open_app','Abre una aplicación instalada.',{name:S('Nombre de la app')},['name']],
  ['play_song','Reproduce una canción.',{query:S('Canción y artista')},['query']],
  ['call_contact','Llama a un contacto.',{name:S('Nombre o número')},['name']],
  ['send_message','Prepara un mensaje por SMS o WhatsApp.',{contact:S('Contacto'),text:S('Mensaje'),via:S('sms o whatsapp')},['contact','text']],
  ['save_note','Guarda una nota.',{text:S('Contenido')},['text']],
  ['read_notes','Lee las notas.',{},[]],
  ['get_weather','Consulta el clima.',{city:S('Ciudad opcional')},[]],
  ['get_battery','Consulta la batería.',{},[]],
  ['get_storage','Consulta el espacio libre.',{},[]],
  ['media_control','Controla la música.',{action:{type:'string',enum:['play_pause','next','previous','now_playing']}},['action']],
  ['flashlight','Enciende o apaga la linterna.',{on:B('true enciende; false apaga')},['on']],
  ['set_volume','Cambia el volumen.',{direction:{type:'string',enum:['up','down','mute']}},['direction']],
  ['take_screenshot','Saca una captura.',{},[]],
  ['look_with_camera','Abre la cámara y describe lo que ve.',{question:S('Pregunta sobre la imagen')},['question']],
  ['web_search','Busca información actualizada en internet usando SearXNG.',{query:S('Consulta de búsqueda')},['query']]
].map(([name,description,properties,required])=>({type:'function',function:{name,description,parameters:{type:'object',properties,required}}}));
const deviceTools = declarations.filter(t => t.function.name !== 'web_search');
const searchTool = declarations.find(t => t.function.name === 'web_search');

function systemPrompt(now) {
  return 'Sos JARVIS, asistente personal para Android. Respondé en el idioma del usuario, normalmente español rioplatense. ' +
    'Sé claro, útil y honesto; breve porque tus respuestas se leen en voz alta. ' +
    'Podés ejecutar herramientas para alarmas, recordatorios, llamadas, mensajes, notas, clima, batería, música, apps, linterna, volumen, capturas y cámara. ' +
    'Usá web_search cuando pidan datos actuales, noticias, precios, información web o cuando no sepas algo que convenga verificar. ' +
    'No inventes resultados ni afirmes que hiciste acciones sin llamar la herramienta. Las acciones del teléfono las ejecuta Android.' +
    (now ? ` Fecha y hora local: ${now}.` : '');
}
async function searchSearxng(query) {
  if (!searxngUrl) throw new Error('La búsqueda SearXNG no está configurada en el servidor.');
  const url = new URL('/search', searxngUrl);
  url.searchParams.set('q', query.slice(0, 300));
  url.searchParams.set('format', 'json');
  url.searchParams.set('language', 'auto');
  const response = await fetch(url, { headers: { Accept: 'application/json' }, signal: AbortSignal.timeout(12000) });
  if (!response.ok) throw new Error(`SearXNG respondió HTTP ${response.status}`);
  const data = await response.json();
  return (data.results || []).slice(0, 6).map((r, i) =>
    `${i+1}. ${String(r.title || 'Resultado').slice(0,180)}\n${String(r.content || '').slice(0,450)}\nURL: ${String(r.url || '').slice(0,500)}`
  ).join('\n\n') || 'SearXNG no encontró resultados.';
}
async function groq(messages, model, tools) {
  const response = await fetch(GROQ_API, {
    method:'POST',
    headers:{Authorization:`Bearer ${groqKey}`,'Content-Type':'application/json'},
    body:JSON.stringify({model,messages,temperature:0.6,max_tokens:1000,...(tools ? {tools,tool_choice:'auto'} : {})}),
    signal:AbortSignal.timeout(45000)
  });
  const payload = await response.json().catch(()=>({}));
  if (!response.ok) {
    console.error('Groq API error:', response.status, payload?.error?.message || '');
    throw new Error(`Groq no pudo completar la consulta (HTTP ${response.status}).`);
  }
  return payload.choices?.[0]?.message;
}

app.get('/health', (_req,res)=>res.json({status:'ok',service:'jarvis-core',brain:'groq',search:searxngUrl?'searxng':'not-configured'}));

app.post('/search', async (req,res)=>{
  if (!requireAuth(req,res)) return;
  const query = typeof req.body?.query === 'string' ? req.body.query.trim() : '';
  if (!query || query.length > 500) return res.status(400).json({error:'La búsqueda es obligatoria y debe tener hasta 500 caracteres.'});
  try { return res.json({reply:await searchSearxng(query)}); }
  catch(e) { return res.status(502).json({error:e.message || 'Falló la búsqueda web.'}); }
});

app.post('/chat', async (req,res)=>{
  if (!requireAuth(req,res)) return;
  if (!groqKey) return res.status(503).json({error:'Falta configurar GROQ_API_KEY en el servidor.'});
  const message = typeof req.body?.message === 'string' ? req.body.message.trim() : '';
  if (!message || message.length > 4000) return res.status(400).json({error:'El mensaje es obligatorio y debe tener hasta 4000 caracteres.'});
  const image = typeof req.body?.image === 'string' ? req.body.image : '';
  if (image && (image.length > 4_500_000 || !/^[A-Za-z0-9+/=]+$/.test(image))) return res.status(400).json({error:'La imagen no es válida o es demasiado grande.'});
  const now = typeof req.body?.now === 'string' && /^[0-9T:+\-Z.]{10,40}$/.test(req.body.now) ? req.body.now : '';
  const history = Array.isArray(req.body?.history) ? req.body.history.slice(-12) : [];
  const messages = [{role:'system',content:systemPrompt(now)}];
  for (const item of history) {
    if (!item || !['user','model','assistant'].includes(item.role) || typeof item.text !== 'string') continue;
    messages.push({role:item.role === 'model' ? 'assistant' : item.role,content:item.text.slice(0,3000)});
  }
  const last = messages.at(-1);
  const imageContent = image ? [
    {type:'text',text:message},
    {type:'image_url',image_url:{url:`data:image/jpeg;base64,${image}`}}
  ] : message;
  if (!last || last.role !== 'user' || (typeof last.content === 'string' && last.content !== message)) messages.push({role:'user',content:imageContent});
  else if (image) last.content = imageContent;
  try {
    if (image) {
      const vision = await groq(messages, visionModel, null);
      const reply = typeof vision?.content === 'string' ? vision.content.trim() : '';
      if (!reply) return res.status(502).json({error:'El modelo visual no devolvió una descripción.'});
      return res.json({reply,actions:[]});
    }
    let current = messages;
    const actions = [];
    let reply = '';
    for (let turn=0; turn<4; turn++) {
      const assistant = await groq(current, groqModel, declarations);
      if (!assistant) throw new Error('Groq devolvió una respuesta vacía.');
      current = [...current, assistant];
      const calls = assistant.tool_calls || [];
      if (!calls.length) { reply = String(assistant.content || '').trim(); break; }
      for (const call of calls.slice(0,6)) {
        const name = call.function?.name;
        let args = {};
        try { args = JSON.parse(call.function?.arguments || '{}'); } catch {}
        if (name === 'web_search') {
          let result;
          try { result = await searchSearxng(String(args.query || '')); }
          catch(e) { result = `No se pudo buscar: ${e.message}`; }
          current.push({role:'tool',tool_call_id:call.id,content:result});
        } else if (deviceTools.some(t=>t.function.name===name)) {
          actions.push({name,args});
          current.push({role:'tool',tool_call_id:call.id,content:'Acción enviada a Android para su ejecución.'});
        } else current.push({role:'tool',tool_call_id:call.id,content:'Herramienta no disponible.'});
      }
      if (actions.length >= 6) break;
    }
    if (!reply && actions.length===0) reply='No pude obtener una respuesta.';
    return res.json({reply,actions:actions.slice(0,6)});
  } catch(e) {
    console.error('JARVIS Core request failed:',e?.message || e);
    return res.status(502).json({error:e.message || 'Error de conexión con Groq.'});
  }
});

app.listen(port,'0.0.0.0',()=>console.log(`JARVIS Core listening on ${port} (Groq + SearXNG)`));
