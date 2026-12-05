# JARVIS Core backend

Node.js 20+ service that proxies chat requests to Gemini. Configure `GEMINI_API_KEY` and (recommended) `JARVIS_ACCESS_TOKEN` as host-side environment secrets. Do not commit `.env`.

Run locally:

```bash
npm install
cp .env.example .env
# Edit .env with your real secrets
npm start
```

Endpoints:
- `GET /health`
- `POST /chat` with `{ "message": "...", "history": [{"role":"user|model", "text":"..."}] }`
