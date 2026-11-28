# Aventyr Website

Standalone web presentation, interactive Berlin corridor simulation, and open-source incident feed for **Aventyr**.

- **Live deployment (Cloudflare Workers Static Assets):** https://aventyr.pacer-app.workers.dev
- **Machine-readable news feed for `route_verdict.py`:** https://aventyr-nav.pages.dev/feed/berlin-news.json

## Contents

- `src/` — Vite application source (`main.js`, `content.js`, `map.js`, `map-data.json`, `style.css`, `subtitles-uk.vtt`)
- `public/feed/berlin-news.json` — Simulated Berlin incident dispatches (`Breite Straße / DIHK` flooding and `Liebknechtbrücke` damage)
- `public/media/` — Original Aventyr wordmark, Berlin Package reference frames, Aventyr AIR frames, team portraits, and demo film
- `scripts/standalone.mjs` — Produces offline `dist/Aventyr.html` alongside standard Vite `dist/index.html`
- `scripts/prepare-berlin-map.py` — Regenerates `src/map-data.json` for Central Berlin
- `cloudflare.config.ts` — Cloudflare Workers Static Assets configuration (`aventyr`)

## Commands

From the repository root, run the replay with local Qwen weights and llama.cpp configured.

```bash
python route_verdict.py --berlin-news-demo --output verdict.json
```

For an offline replay, pass `website/public/feed/berlin-news.json` after `--berlin-news-demo`. The JSON report includes a `conclusion` for the app and an assessment for each route.

```bash
cd website
npm install
npm run dev      # local development server
npm run build    # builds dist/index.html and offline dist/Aventyr.html
npm run deploy   # builds and deploys ./dist via Cloudflare CLI (cf)
```
