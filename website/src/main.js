import '@fontsource-variable/ibm-plex-sans'
import './style.css'
import { berlinDispatches, berlinValidation, kotlinSnippet, links, maneuvers, messages, people, verdictCliSnippet } from './content.js'
import englishFilmSubtitles from './subtitles-film-en.vtt?raw'
import ukrainianFilmSubtitles from './subtitles-film-uk.vtt?raw'
import { createRouteMap } from './map.js'

const app = document.querySelector('#app')
let locale = new URL(location.href).searchParams.get('lang') === 'en' ? 'en' : 'uk'
let activeRoute = 0
let activeVerdictTab = 0
let activeRoadmapStage = 0
let activeFleetSize = 20
let activeDispatchFilter = 'all'
let activeAirFrame = 1 // Default to Frame 05 (emergency bridge blockage)
let lastProgress = 0.63
let mapController = null

const filmSubtitles = Object.fromEntries(
  Object.entries({ en: englishFilmSubtitles, uk: ukrainianFilmSubtitles })
    .map(([language, captions]) => [language, URL.createObjectURL(new Blob([captions], { type: 'text/vtt' }))]),
)
const media = (name) => import.meta.env.BASE_URL + 'media/' + name

function brandSvg() {
  return `<img class="brand-logo-word" src="${media('logo-wordmark.png')}" alt="Aventyr" width="257" height="80">`
}

function playIconSvg() {
  return `<svg class="ui-icon" viewBox="0 0 16 16" width="14" height="14" fill="currentColor" aria-hidden="true"><path d="M4 2.75 13 8l-9 5.25V2.75Z"/></svg>`
}

function checkIconSvg() {
  return `<svg class="check-icon" viewBox="0 0 16 16" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M3.2 8.4 6.5 11.7 12.8 4.8"/></svg>`
}

function formatUsd(n) {
  return '$' + String(n).replace(/\B(?=(\d{3})+(?!\d))/g, ' ')
}

function euSpaceIconSvg(id) {
  if (id === 'galileo') {
    return `<svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="2.75"/><circle cx="12" cy="12" r="8.5" stroke-dasharray="2.5 2.5"/><path d="M12 1.5v2.5M12 20v2.5M1.5 12H4M20 12h2.5"/><circle cx="18" cy="6" r="1.5" fill="currentColor"/></svg>`
  }
  if (id === 'sentinel') {
    return `<svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9.5" y="4.5" width="5" height="5"/><path d="M2.5 5.8h7M14.5 5.8h7M2.5 8.2h7M14.5 8.2h7"/><path d="M12 9.5v2.5M6.5 20.5 12 12l5.5 8.5"/><path d="M4.5 20.5h15"/></svg>`
  }
  if (id === 'egnos') {
    return `<svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4.2 9.2a11 11 0 0 1 15.6 0"/><path d="M7.4 12.4a6.5 6.5 0 0 1 9.2 0"/><circle cx="12" cy="16.2" r="1.8" fill="currentColor"/><path d="M12 18v3.5M8 21.5h8"/></svg>`
  }
  return `<svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="8.75"/><path d="M3.5 9.5h17M3.5 14.5h17M12 3.25c2.5 2.4 3.8 5.4 3.8 8.75s-1.3 6.35-3.8 8.75c-2.5-2.4-3.8-5.4-3.8-8.75s1.3-6.35 3.8-8.75Z"/></svg>`
}

function meshSchematicSvg(s) {
  return `
    <svg class="mesh-svg" viewBox="0 0 1096 312" role="img" aria-labelledby="mesh-svg-title">
      <title id="mesh-svg-title">${s.title}</title>
      <rect x="0" y="0" width="1096" height="312" fill="#ffffff"/>
      <rect x="0" y="0" width="1096" height="40" fill="#f2f4f3"/>
      <line x1="0" y1="40" x2="1096" y2="40" stroke="#d5ddd9" stroke-width="1"/>

      <circle cx="24" cy="20" r="4.5" fill="#b83227"/>
      <text x="36" y="24" font-size="11.5" font-weight="600" fill="#111614">${s.topOffline}</text>

      <circle cx="424" cy="20" r="4.5" fill="#a65e00"/>
      <text x="436" y="24" font-size="11.5" font-weight="600" fill="#111614">${s.topGnss}</text>

      <circle cx="754" cy="20" r="4.5" fill="#0d6e42"/>
      <text x="766" y="24" font-size="11.5" font-weight="600" fill="#0d6e42">${s.topMesh}</text>

      <!-- Node 01: Drone -->
      <rect x="20" y="66" width="232" height="148" fill="#ffffff" stroke="#b6c2bc" stroke-width="1"/>
      <rect x="20" y="66" width="232" height="3" fill="#111614"/>
      <text x="34" y="88" font-size="10.5" font-family="monospace" font-weight="700" fill="#4b5852">${s.n1Code}</text>
      <g stroke="#111614" stroke-width="1.6" fill="none" transform="translate(206, 76)">
        <line x1="4" y1="4" x2="22" y2="22"/><line x1="22" y1="4" x2="4" y2="22"/>
        <circle cx="4" cy="4" r="3.2"/><circle cx="22" cy="4" r="3.2"/>
        <circle cx="4" cy="22" r="3.2"/><circle cx="22" cy="22" r="3.2"/>
        <rect x="9.5" y="9.5" width="7" height="7" fill="#ffffff"/>
      </g>
      <text x="34" y="132" font-size="12.5" font-weight="700" fill="#111614">${s.n1Title}</text>
      <text x="34" y="153" font-size="11.2" fill="#4b5852">${s.n1Sub}</text>
      <rect x="34" y="172" width="204" height="26" fill="#f2f4f3" stroke="#d5ddd9"/>
      <text x="44" y="189" font-size="10.8" font-family="monospace" font-weight="600" fill="#0d6e42">${s.link1}</text>

      <!-- Scan cone to ground hazard -->
      <line x1="100" y1="214" x2="66" y2="248" stroke="#b83227" stroke-width="1.3" stroke-dasharray="4 3"/>
      <line x1="172" y1="214" x2="206" y2="248" stroke="#b83227" stroke-width="1.3" stroke-dasharray="4 3"/>
      <rect x="20" y="248" width="232" height="44" fill="#fcecea" stroke="#b83227" stroke-width="1"/>
      <text x="136" y="274" text-anchor="middle" font-size="11" font-family="monospace" font-weight="700" fill="#b83227">${s.hazardTag}</text>

      <!-- Link 1 -> 2 -->
      <line x1="252" y1="140" x2="284" y2="140" stroke="#0d6e42" stroke-width="2"/>
      <polygon points="288,140 280,135 280,145" fill="#0d6e42"/>
      <path d="M262 124 a10 10 0 0 1 14 0 M259 119 a15 15 0 0 1 20 0" fill="none" stroke="#0d6e42" stroke-width="1.4" stroke-linecap="round"/>

      <!-- Node 02: Lead Crew Vehicle -->
      <rect x="290" y="66" width="232" height="148" fill="#ffffff" stroke="#b6c2bc" stroke-width="1"/>
      <rect x="290" y="66" width="232" height="3" fill="#0d6e42"/>
      <text x="304" y="88" font-size="10.5" font-family="monospace" font-weight="700" fill="#0d6e42">${s.n2Code}</text>
      <g stroke="#111614" stroke-width="1.5" fill="none" transform="translate(476, 78)">
        <rect x="2" y="9" width="22" height="9"/><path d="M16 9l4-5h4v5"/>
        <circle cx="7" cy="20" r="2.5"/><circle cx="19" cy="20" r="2.5"/>
        <line x1="10" y1="9" x2="10" y2="2"/><circle cx="10" cy="2" r="1.5" fill="#0d6e42" stroke="none"/>
      </g>
      <text x="304" y="132" font-size="12.5" font-weight="700" fill="#111614">${s.n2Title}</text>
      <text x="304" y="153" font-size="11.2" fill="#4b5852">${s.n2Sub}</text>
      <rect x="304" y="172" width="204" height="26" fill="#e8f3ed" stroke="#b8d9c7"/>
      <text x="314" y="189" font-size="10.8" font-family="monospace" font-weight="600" fill="#0d6e42">P2P RX/TX · &lt; 1 s · 0 KB/s</text>

      <!-- Link 2 -> 3 -->
      <line x1="522" y1="140" x2="554" y2="140" stroke="#0d6e42" stroke-width="2" stroke-dasharray="5 3"/>
      <polygon points="558,140 550,135 550,145" fill="#0d6e42"/>
      <path d="M532 124 a10 10 0 0 1 14 0 M529 119 a15 15 0 0 1 20 0" fill="none" stroke="#0d6e42" stroke-width="1.4" stroke-linecap="round"/>

      <!-- Node 03: Relay Vehicle & Studio -->
      <rect x="560" y="66" width="232" height="148" fill="#ffffff" stroke="#b6c2bc" stroke-width="1"/>
      <rect x="560" y="66" width="232" height="3" fill="#0d6e42"/>
      <text x="574" y="88" font-size="10.5" font-family="monospace" font-weight="700" fill="#0d6e42">${s.n3Code}</text>
      <g stroke="#111614" stroke-width="1.5" fill="none" transform="translate(748, 78)">
        <path d="M5 20L12 5l7 15M7.5 15h9"/><circle cx="12" cy="4" r="2" fill="#0d6e42" stroke="none"/>
      </g>
      <text x="574" y="132" font-size="12.5" font-weight="700" fill="#111614">${s.n3Title}</text>
      <text x="574" y="153" font-size="11.2" fill="#4b5852">${s.n3Sub}</text>
      <rect x="574" y="172" width="204" height="26" fill="#f2f4f3" stroke="#d5ddd9"/>
      <text x="584" y="189" font-size="10.8" font-family="monospace" font-weight="600" fill="#111614">V2V MESH HOP · STUDIO SYNC</text>

      <!-- Link 3 -> 4 -->
      <line x1="792" y1="140" x2="824" y2="140" stroke="#111614" stroke-width="2"/>
      <polygon points="828,140 820,135 820,145" fill="#111614"/>

      <!-- Node 04: In-Cab Reroute -->
      <rect x="830" y="66" width="246" height="148" fill="#f2f4f3" stroke="#111614" stroke-width="1.4"/>
      <rect x="830" y="66" width="246" height="3" fill="#111614"/>
      <text x="844" y="88" font-size="10.5" font-family="monospace" font-weight="700" fill="#111614">${s.n4Code}</text>
      <text x="844" y="132" font-size="12.5" font-weight="700" fill="#111614">${s.n4Title}</text>
      <text x="844" y="153" font-size="11.2" fill="#4b5852">${s.n4Sub}</text>
      <rect x="844" y="172" width="218" height="26" fill="#ffffff" stroke="#0d6e42"/>
      <text x="854" y="189" font-size="10.8" font-family="monospace" font-weight="700" fill="#0d6e42">R2 AVOID → R1 CLEAR ✓</text>

      <!-- Bottom multi-hop relay strip -->
      <rect x="290" y="248" width="786" height="44" fill="#f2f4f3" stroke="#d5ddd9" stroke-width="1"/>
      <line x1="406" y1="214" x2="406" y2="248" stroke="#0d6e42" stroke-width="1.4"/>
      <line x1="676" y1="214" x2="676" y2="248" stroke="#0d6e42" stroke-width="1.4"/>
      <line x1="953" y1="214" x2="953" y2="248" stroke="#111614" stroke-width="1.4"/>
      <text x="683" y="274" text-anchor="middle" font-size="11.5" font-family="monospace" font-weight="600" fill="#111614">${s.link2}  ·  DINOv2 + Qwen3.5</text>
    </svg>
  `
}

function donutChartSvg(id, alt, centerTop, centerSub, slices) {
  const r = 64
  const c = 2 * Math.PI * r
  const gap = 2.2
  let offset = 0
  const arcs = slices.map((slice) => {
    const seg = Math.max(0, (slice.pct / 100) * c - gap)
    const dashArray = `${seg.toFixed(2)} ${(c - seg).toFixed(2)}`
    const dashOffset = (-offset).toFixed(2)
    offset += (slice.pct / 100) * c
    return `<circle cx="88" cy="88" r="${r}" fill="none" stroke="${slice.color}" stroke-width="20" stroke-dasharray="${dashArray}" stroke-dashoffset="${dashOffset}" transform="rotate(-90 88 88)"/>`
  }).join('')

  return `
    <svg class="donut-svg" viewBox="0 0 176 176" width="176" height="176" role="img" aria-labelledby="${id}">
      <title id="${id}">${alt}</title>
      <circle cx="88" cy="88" r="${r}" fill="none" stroke="#e7ece9" stroke-width="20"/>
      ${arcs}
      <text x="88" y="85" text-anchor="middle" font-family="monospace" font-size="16" font-weight="700" fill="#111614">${centerTop}</text>
      <text x="88" y="103" text-anchor="middle" font-size="10.5" fill="#4b5852">${centerSub}</text>
    </svg>
  `
}

function fleetChartSvg(fc, isEn) {
  const vehicles = [0, 0, 0, 0, 20, 30, 40, 55, 70, 90, 110, 135, 160]
  const maxVal = 180
  const x0 = 42
  const y0 = 176
  const plotH = 142
  const colW = 26
  const stepX = 38.5
  const yOf = (v) => +(y0 - (v / maxVal) * plotH).toFixed(1)
  const yBreak = yOf(47)
  const mPrefix = isEn ? 'M' : 'М'

  const gridLines = [0, 50, 100, 150].map((g) => {
    const yg = yOf(g)
    return `
      <line x1="${x0 - 4}" y1="${yg}" x2="546" y2="${yg}" stroke="#e4eae7" stroke-width="1"/>
      <text x="${x0 - 8}" y="${yg + 3.5}" text-anchor="end" font-family="monospace" font-size="10" fill="#4b5852">${g}</text>
    `
  }).join('')

  const bars = vehicles.map((v, i) => {
    const x = +(x0 + 8 + i * stepX).toFixed(1)
    const h = v === 0 ? 3 : Math.max(4, +((v / maxVal) * plotH).toFixed(1))
    const y = v === 0 ? y0 - 3 : +(y0 - h).toFixed(1)
    const fill = v === 0 ? '#d5ddd9' : v >= 47 ? '#0d6e42' : '#7a8a82'
    return `
      <rect x="${x}" y="${y}" width="${colW}" height="${h}" fill="${fill}"/>
      ${v > 0 ? `<rect x="${+(x + 3).toFixed(1)}" y="${+(y - 14).toFixed(1)}" width="${colW - 6}" height="11" fill="#ffffff"/><text x="${+(x + colW / 2).toFixed(1)}" y="${+(y - 5).toFixed(1)}" text-anchor="middle" font-family="monospace" font-size="10" font-weight="700" fill="${v >= 47 ? '#0d6e42' : '#4b5852'}">${v}</text>` : ''}
      <text x="${+(x + colW / 2).toFixed(1)}" y="${y0 + 16}" text-anchor="middle" font-family="monospace" font-size="10" fill="#4b5852">${mPrefix}${i}</text>
    `
  }).join('')

  return `
    <svg class="fleet-svg" viewBox="0 0 556 204" role="img" aria-labelledby="fleet-chart-title">
      <title id="fleet-chart-title">${fc.fleetAlt}</title>
      ${gridLines}
      <line x1="${x0 - 4}" y1="${yBreak}" x2="546" y2="${yBreak}" stroke="#a65e00" stroke-width="1.5" stroke-dasharray="5 4"/>
      <rect x="${x0 + 4}" y="${+(yBreak - 20).toFixed(1)}" width="248" height="16" fill="#ffffff"/>
      <text x="${x0 + 8}" y="${+(yBreak - 8).toFixed(1)}" font-family="monospace" font-size="10" font-weight="700" fill="#a65e00">${fc.breakevenLabel}</text>
      ${bars}
      <line x1="${x0 - 4}" y1="${y0}" x2="546" y2="${y0}" stroke="#111614" stroke-width="1"/>
    </svg>
  `
}

function layerIconSvg(kind) {
  if (kind === 'ai') {
    return `<svg class="layer-icon" viewBox="0 0 16 16" width="14" height="14" aria-hidden="true"><rect x="1" y="1" width="14" height="14" rx="4" fill="#0d6e42"/><path d="M3.5 6.2h9v1.1h-9zm1.2 1.5h1.1v3.8H4.7zm2.7 0h1.2v3.8H7.4zm2.8 0h1.1v3.8h-1.1zM3 11.4h10v1H3zM6.2 4.3h3.6v1.4H6.2z" fill="#ffffff"/></svg>`
  }
  if (kind === 'poi') {
    return `<svg class="layer-icon" viewBox="0 0 16 16" width="14" height="14" aria-hidden="true"><rect x="1.5" y="1.5" width="13" height="13" rx="3.5" fill="#ffffff" stroke="#4b5852" stroke-width="1.3"/><path d="M8 3.6v8.8M6.2 12.4 8 9.2l1.8 3.2" stroke="#1b2621" stroke-width="1.3" stroke-linecap="round"/><circle cx="8" cy="6.6" r="1.7" fill="#1b2621"/></svg>`
  }
  return `<svg class="layer-icon" viewBox="0 0 16 16" width="14" height="14" aria-hidden="true"><rect x="1.5" y="1.5" width="13" height="13" rx="3.5" fill="#ffffff" stroke="#b83227" stroke-width="1.3"/><path d="M4.6 10.6c1.5-2.6 5.3-2.6 6.8 0M4.5 6.5h7M5.4 4.5l5.2 7" stroke="#b83227" stroke-width="1.3" stroke-linecap="round" fill="none"/></svg>`
}

function render() {
  const m = messages[locale]
  document.documentElement.lang = locale
  document.title = m.title
  const desc = document.querySelector('meta[name="description"]')
  if (desc) desc.content = m.description

  mapController?.dispose()

  const airFrame = m.airFrames[activeAirFrame]

  app.innerHTML = `
    <a href="#main" class="skip-link">${m.skip}</a>

    <header class="site-header">
      <div class="container header-inner">
        <a class="brand" href="#home" aria-label="Aventyr">${brandSvg()}</a>
        <nav id="navigation" class="site-nav" aria-label="${m.navigation}">
          ${m.nav.map(([href, label]) => `<a href="${href}">${label}</a>`).join('')}
        </nav>
        <div class="header-actions">
          <div class="lang-switch" role="group" aria-label="${m.languages}">
            <button type="button" data-lang="uk" aria-pressed="${locale === 'uk'}">UA</button>
            <button type="button" data-lang="en" aria-pressed="${locale === 'en'}">EN</button>
          </div>
          <a class="header-github" href="${links.github}" target="_blank" rel="noopener" translate="no">GitHub</a>
          <button type="button" class="btn btn-ink header-cta" data-contact="0">${m.headerAction}</button>
          <button type="button" class="menu-toggle" aria-label="${m.menu}" aria-expanded="false" aria-controls="navigation">
            <span></span><span></span>
          </button>
        </div>
      </div>
    </header>

    <main id="main">
      <section class="hero" id="home">
        <div class="container">
          <div class="hero-copy">
            <h1>${m.heroTitle}</h1>
            <p class="hero-lead">${m.heroLead}</p>
            <div class="hero-actions">
              <a class="btn btn-signal" href="#scenario">${m.heroPrimaryCta}</a>
              <button type="button" class="btn btn-outline" data-film>${playIconSvg()} ${m.heroFilmCta}</button>
              <a class="text-link" href="${links.release}" target="_blank" rel="noopener">${m.heroReleaseLink}</a>
            </div>
          </div>

          <figure class="hero-plate">
            <img src="${media('air-05.jpg')}" alt="${m.heroCaption}" width="1439" height="810" fetchpriority="high">
            <figcaption>${m.heroCaption}</figcaption>
          </figure>

          <dl class="fact-strip">
            ${m.heroFacts.map(([dt, dd]) => `<div><dt>${dt}</dt><dd>${dd}</dd></div>`).join('')}
          </dl>
        </div>
      </section>

      <section class="section-band band-surface" id="scenario">
        <div class="container">
          <header class="section-head">
            <h2>${m.scenarioTitle}</h2>
            <p>${m.scenarioLead}</p>
          </header>

          <div class="map-instrument">
            <div class="instrument-bar">
              <div class="route-switch" role="group" aria-label="${m.routeGroupLabel}">
                ${m.routes.map((r, i) => `
                  <button type="button" data-route="${i}" data-tone="${r.tone}" aria-pressed="${activeRoute === i}">
                    <span class="swatch" aria-hidden="true"></span>${r.name}
                  </button>`).join('')}
              </div>
              <div class="playback-bar">
                <button type="button" class="btn btn-outline btn-compact" data-sim-toggle>${m.simPlay}</button>
                <label class="scrubber-label">
                  <span class="sr-only">${m.scrubLabel}</span>
                  <input type="range" min="0" max="100" value="${Math.round(lastProgress * 100)}" class="sim-scrubber" data-scrubber>
                </label>
              </div>
            </div>

            <div class="instrument-body">
              <div class="map-frame">
                <div class="map-canvas-wrap">
                  <canvas class="route-canvas" role="img" aria-label="${m.mapAlt}">${m.mapAlt}</canvas>
                  <span class="osm-credit">© <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">OpenStreetMap</a> · Esri</span>
                </div>
                <div class="map-legend" role="group" aria-label="${m.mapLegendLabel}">
                  <span class="legend-title">${m.mapLegendLabel}</span>
                  ${m.mapLegend.map(([kind, label]) => `
                    <button type="button" class="legend-toggle" data-layer="${kind}" aria-pressed="true">
                      ${layerIconSvg(kind)}<span>${label}</span>
                    </button>`).join('')}
                </div>
              </div>

              <aside class="telemetry-rail" aria-label="${m.hudTitle}">
                <h3>${m.hudTitle}</h3>
                <div class="route-status-banner" data-tone="${m.routes[activeRoute].tone}" aria-live="polite">
                  <strong data-route-status>${m.routes[activeRoute].status}</strong>
                  <p data-route-summary>${m.routes[activeRoute].summary}</p>
                </div>

                <dl class="telemetry-list">
                  <div>
                    <dt>${m.hudNetworkLabel}</dt>
                    <dd>${m.hudNetworkVal}</dd>
                  </div>
                  <div>
                    <dt>${m.hudManeuverLabel}</dt>
                    <dd>
                      <span class="code-inline" data-hud-seg translate="no">B03</span>
                      <span data-hud-turn>—</span>
                      <small data-hud-street>—</small>
                    </dd>
                  </div>
                  <div data-gnss-row>
                    <dt>${m.hudGnssLabel}</dt>
                    <dd>
                      <strong data-gnss-state>${m.hudGnssNormal}</strong>
                      <span class="mono-num" data-gnss-acc>±5 м</span>
                    </dd>
                  </div>
                  <div>
                    <dt>${m.hudCvLabel}</dt>
                    <dd>
                      <strong data-cv-name>BRANDENBURG_GATE</strong>
                      <span class="mono-num" data-cv-conf>0.748</span>
                    </dd>
                  </div>
                </dl>

                <p class="rail-hint">${m.hudHint}</p>
              </aside>
            </div>
          </div>
        </div>
      </section>

      <section class="section-band deferred-section" id="vision">
        <div class="container">
          <header class="section-head">
            <h2>${m.visionTitle}</h2>
            <p>${m.visionLead}</p>
          </header>

          <div class="vision-grid">
            <div class="vision-spec">
              <dl class="spec-list">
                ${m.visionHow.map(([dt, dd]) => `<div><dt>${dt}</dt><dd>${dd}</dd></div>`).join('')}
              </dl>

              <div class="code-block">
                <div class="code-head">${m.visionCodeHeading}</div>
                <pre translate="no"><code>${kotlinSnippet.replaceAll('<', '&lt;')}</code></pre>
              </div>

              <div class="vision-cta-wrap">
                <a class="btn btn-ink" href="${links.release}" target="_blank" rel="noopener">${m.visionGithubCta}</a>
              </div>
            </div>

            <div class="vision-evidence">
              <h3>${m.visionRefsHeading}</h3>
              <div class="ref-strip">
                ${m.visionRefs.map((ref) => `
                  <figure class="ref-item">
                    <img src="${media(ref.img)}" alt="${ref.label}" loading="lazy" width="691" height="320">
                    <figcaption><code translate="no">${ref.id}</code><span>${ref.label}</span></figcaption>
                  </figure>`).join('')}
              </div>

              <h3 class="table-heading">${m.visionTableHeading}</h3>
              <div class="table-scroll">
                <table class="data-table">
                  <thead>
                    <tr>${m.visionCols.map((c) => `<th scope="col">${c}</th>`).join('')}</tr>
                  </thead>
                  <tbody>
                    ${berlinValidation.map((row) => `
                      <tr data-status="${row.status}">
                        <td translate="no">${row.frame}</td>
                        <td translate="no">${row.expected === row.returned ? row.returned : `${row.expected} / ${row.returned}`}</td>
                        <td translate="no"><span class="status-tag">${row.status}</span></td>
                        <td class="num">${row.sim}</td>
                        <td class="num">${row.margin}</td>
                        <td class="num">${row.ms}</td>
                      </tr>`).join('')}
                  </tbody>
                </table>
              </div>
              <p class="table-note">${m.visionTableNote}</p>
            </div>
          </div>

          <div class="app-showcase" id="app-preview">
            <div class="app-showcase-head">
              <h3>${m.appDemoHeading}</h3>
              <p>${m.appDemoLead}</p>
            </div>
            <div class="phone-grid">
              ${m.appScreens.map((scr) => `
                <figure class="phone-card">
                  <div class="phone-bezel">
                    <img src="${media(scr.file)}" alt="${scr.title}" loading="lazy" width="540" height="1057">
                  </div>
                  <figcaption>
                    <strong>${scr.title}</strong>
                    <span>${scr.caption}</span>
                  </figcaption>
                </figure>`).join('')}
            </div>
          </div>
        </div>
      </section>

      <section class="section-band band-surface deferred-section" id="verdict">
        <div class="container">
          <header class="section-head">
            <h2>${m.verdictTitle}</h2>
            <p>${m.verdictLead}</p>
          </header>

          <div class="verdict-tabs-wrap">
            <div class="tablist" role="tablist" aria-label="${m.verdictTabsLabel}">
              ${m.verdictTabs.map((item, i) => `
                <button
                  type="button"
                  role="tab"
                  id="verdict-tab-${i}"
                  aria-selected="${activeVerdictTab === i}"
                  tabindex="${activeVerdictTab === i ? 0 : -1}"
                  data-verdict="${i}"
                >${item.tab}</button>`).join('')}
            </div>

            <div class="tabpanels">
              ${m.verdictTabs.map((item, i) => `
                <div
                  role="tabpanel"
                  id="verdict-panel-${i}"
                  aria-labelledby="verdict-tab-${i}"
                  ${activeVerdictTab === i ? 'tabindex="0"' : 'hidden="until-found"'}
                >
                  <div class="tabpanel-inner">
                    <div class="tabpanel-main">
                      <h3>${item.title}</h3>
                      <p>${item.body}</p>
                      ${item.code ? `<pre class="cli-pre" translate="no"><code>${verdictCliSnippet}</code></pre>` : ''}
                      ${item.linkKey ? `<p class="panel-link-row"><a class="text-link" href="${links[item.linkKey]}" target="_blank" rel="noopener">${m.verdictSourceLink}</a></p>` : ''}
                    </div>
                    <aside class="tabpanel-status">
                      <h4>${m.verdictStatusHeading}</h4>
                      <p>${item.status}</p>
                    </aside>
                  </div>
                </div>`).join('')}
            </div>
          </div>
        </div>
      </section>

      <section class="section-band deferred-section" id="eu-space">
        <div class="container">
          <header class="section-head">
            <h2>${m.euSpaceTitle}</h2>
            <p>${m.euSpaceLead}</p>
          </header>

          <div class="tech-stack-frame">
            <div class="tech-stack-bar">
              <span class="tech-stack-label">${m.euSpaceSpecLabel}</span>
              <div class="tech-stack-legend" aria-hidden="true">
                <span><i class="status-dot" data-tone="active"></i>${m.euSpaceLegendActive}</span>
                <span><i class="status-dot" data-tone="planned"></i>${m.euSpaceLegendPlanned}</span>
              </div>
            </div>

            <ul class="tech-stack-grid" role="list">
              ${m.euSpaceCards.map((item) => `
                <li class="eu-space-card">
                  <div class="tech-col-top">
                    <span class="tech-col-code" translate="no">${item.code}</span>
                    <span class="tech-col-icon">${euSpaceIconSvg(item.id)}</span>
                  </div>
                  <h3>${item.name}</h3>
                  <p class="tech-col-role">${item.role}</p>
                  <dl class="tech-col-specs">
                    <div>
                      <dt>${m.euSpaceColLayer}</dt>
                      <dd translate="no">${item.layer}</dd>
                    </div>
                    <div>
                      <dt>${m.euSpaceColStatus}</dt>
                      <dd class="tech-status-dd" data-tone="${item.tone}">
                        <i class="status-dot" data-tone="${item.tone}" aria-hidden="true"></i>
                        <span>${item.badge}</span>
                      </dd>
                    </div>
                  </dl>
                  <p class="tech-col-body">${item.body}</p>
                  <div class="eu-card-links">
                    <a class="text-link" href="${links.cassiniTools}" target="_blank" rel="noopener">${m.euSpaceCassiniLabel}</a>
                    <a class="text-link link-muted" href="${links[item.linkKey]}" target="_blank" rel="noopener">${m.euSpaceLinkLabel}</a>
                  </div>
                </li>`).join('')}
            </ul>
          </div>
        </div>
      </section>

      <section class="section-band band-surface deferred-section" id="dispatches">
        <div class="container">
          <header class="section-head">
            <h2>${m.dispatchesTitle}</h2>
            <p>${m.dispatchesLead}</p>
          </header>

          <div class="dispatch-toolbar">
            <div class="dispatch-filters" role="group" aria-label="${m.dispatchesFilterLabel}">
              ${m.dispatchesFilters.map(([key, label]) => `
                <button type="button" data-dispatch-filter="${key}" aria-pressed="${activeDispatchFilter === key}">${label}</button>`).join('')}
            </div>
            <a class="text-link" href="${import.meta.env.BASE_URL}feed/berlin-news.json" target="_blank" rel="noopener">${m.dispatchesJsonLink}</a>
          </div>

          <div class="dispatch-list" data-dispatch-list>
            ${berlinDispatches.map((item) => `
              <article
                class="dispatch-item"
                id="dispatch-${item.id}"
                data-evidence-id="${item.id}"
                data-kind="${item.kind}"
                data-verified="${item.verified}"
                data-route-ids="${item.routes.join(',')}"
                ${activeDispatchFilter !== 'all' && activeDispatchFilter !== item.kind ? 'hidden' : ''}
              >
                <div class="dispatch-meta">
                  <span class="dispatch-kind" data-kind="${item.kind}" translate="no">${item.kind === 'official' ? m.dispatchesKindOfficial : m.dispatchesKindNews}</span>
                  <span class="dispatch-id" translate="no">${item.id}</span>
                  <span class="dispatch-source">${item.source}</span>
                  <time datetime="${item.time.replace(' ', 'T').replace(' UTC', ':00Z')}">${item.time}</time>
                  <span class="dispatch-routes" translate="no">${item.routes.join(', ')} · ${item.hazard}</span>
                </div>
                <p class="dispatch-category">${locale === 'en' ? item.categoryEn : item.categoryUk} — <span translate="no">${item.location}</span></p>
                <h3 translate="no">${item.headline}</h3>
                <p class="dispatch-body" translate="no">${item.body}</p>
              </article>`).join('')}
          </div>
        </div>
      </section>

      <section class="section-band deferred-section" id="air">
        <div class="container">
          <header class="section-head">
            <h2>${m.airTitle}</h2>
            <p>${m.airLead}</p>
          </header>

          <div class="mesh-blueprint" id="mesh-demo">
            <div class="mesh-head">
              <h3>${m.meshHeading}</h3>
              <p>${m.meshLead}</p>
            </div>

            <figure class="mesh-figure">
              <div class="mesh-svg-wrap">
                ${meshSchematicSvg(m.meshSvg)}
              </div>
              <figcaption>${m.meshFigCaption}</figcaption>
            </figure>

            <ol class="mesh-steps" role="list">
              ${m.meshSteps.map(([title, desc]) => `
                <li class="mesh-step-item">
                  <strong>${title}</strong>
                  <p>${desc}</p>
                </li>`).join('')}
            </ol>

            <div class="mesh-why">
              <h4>${m.meshWhyHeading}</h4>
              <div class="mesh-benefits">
                ${m.meshBenefits.map(([title, desc]) => `
                  <div class="mesh-benefit">
                    <strong>${title}</strong>
                    <p>${desc}</p>
                  </div>`).join('')}
              </div>
            </div>
          </div>

          <div class="air-viewer">
            <h3 class="air-viewer-heading">${m.airViewerHeading}</h3>
            <div class="air-controls" role="group" aria-label="${m.airSelectLabel}">
              ${m.airFrames.map((f, i) => `
                <button type="button" data-air="${i}" aria-pressed="${activeAirFrame === i}">${f.label}</button>`).join('')}
            </div>
            <figure class="air-stage">
              <img data-air-img src="${media(airFrame.file)}" alt="${airFrame.caption}" width="1439" height="810">
              <figcaption data-air-caption>${airFrame.caption}</figcaption>
            </figure>
          </div>
        </div>
      </section>

      <section class="section-band band-surface deferred-section" id="qa">
        <div class="container">
          <header class="section-head">
            <h2>${m.qaTitle}</h2>
            <p>${m.qaLead}</p>
          </header>

          <dl class="qa-stats">
            ${m.qaStats.map(([val, label]) => `<div><dt>${val}</dt><dd>${label}</dd></div>`).join('')}
          </dl>

          <ul class="qa-grid" role="list">
            ${m.qaCards.map((card) => `
              <li class="qa-card">
                <div class="qa-card-head">
                  <h3>${card.title}</h3>
                  <span class="qa-badge"><i class="status-dot" data-tone="active" aria-hidden="true"></i>${card.status}</span>
                </div>
                <p>${card.body}</p>
                <p class="qa-note">${card.note}</p>
              </li>`).join('')}
          </ul>
        </div>
      </section>

      <section class="section-band deferred-section" id="film">
        <div class="container film-grid">
          <div class="film-copy">
            <h2>${m.filmTitle}</h2>
            <p>${m.filmLead}</p>
            <div class="film-actions">
              <button type="button" class="btn btn-ink" data-film>${playIconSvg()} ${m.filmWatchBtn}</button>
            </div>
            <div class="film-chapters" role="group" aria-label="${m.filmChaptersLabel}">
              <span class="film-chapters-label">${m.filmChaptersLabel}</span>
              <div class="film-chapter-list">
                ${m.filmChapters.map(([sec, ts, label]) => `
                  <button type="button" class="film-chapter-btn" data-film-time="${sec}">
                    <span class="mono-num" translate="no">${ts}</span>
                    <span>${label}</span>
                  </button>`).join('')}
              </div>
            </div>
            <p class="cassini-note">${m.cassiniText} <a class="text-link" href="${links.cassini}" target="_blank" rel="noopener">${m.cassiniLink}</a>.</p>
          </div>
          <button type="button" class="film-poster-btn" data-film aria-label="${m.filmWatchBtn}">
            <img src="${media('film.jpg')}" alt="" loading="lazy" width="1280" height="720">
            <span class="film-play-badge" aria-hidden="true">${playIconSvg()} 3:20 · 1080p</span>
          </button>
        </div>
      </section>

      <section class="section-band band-surface deferred-section" id="roadmap">
        <div class="container">
          <header class="section-head">
            <h2>${m.roadmapTitle}</h2>
            <p>${m.roadmapLead}</p>
          </header>

          <div class="roadmap-interactive">
            <div class="roadmap-tabs" role="tablist" aria-label="${m.roadmapTabsLabel}">
              ${m.roadmapStages.map((stage, i) => `
                <button
                  type="button"
                  role="tab"
                  id="roadmap-tab-${i}"
                  aria-selected="${activeRoadmapStage === i}"
                  tabindex="${activeRoadmapStage === i ? 0 : -1}"
                  data-roadmap-stage="${i}"
                  ${i === 0 ? 'data-current="true"' : ''}
                >
                  <span class="rm-step-num" translate="no">0${i + 1}</span>
                  <strong>${stage.period}</strong>
                  <span class="rm-step-short">${stage.short}</span>
                </button>`).join('')}
            </div>

            <div class="roadmap-panels">
              ${m.roadmapStages.map((stage, i) => `
                <div
                  role="tabpanel"
                  class="roadmap-stage-panel"
                  id="roadmap-panel-${i}"
                  aria-labelledby="roadmap-tab-${i}"
                  ${activeRoadmapStage === i ? 'tabindex="0"' : 'hidden="until-found"'}
                >
                  <div class="roadmap-panel-main">
                    <div class="roadmap-panel-meta">
                      <span class="roadmap-period-pill">${stage.period}</span>
                      <span class="roadmap-short-tag">${stage.short}</span>
                    </div>
                    <h3>${stage.title}</h3>
                    <p class="roadmap-panel-summary">${stage.summary}</p>
                    <h4>${m.roadmapDeliverablesHeading}</h4>
                    <ul class="roadmap-upgrades">
                      ${stage.upgrades.map((u) => `<li>${u}</li>`).join('')}
                    </ul>
                  </div>
                  <aside class="roadmap-panel-outcome">
                    <h4>${m.roadmapOutcomeHeading}</h4>
                    <p>${stage.outcome}</p>
                  </aside>
                </div>`).join('')}
            </div>
          </div>
        </div>
      </section>

      <section class="section-band deferred-section" id="pricing">
        <div class="container">
          <div class="pricing-header">
            <header class="section-head">
              <h2>${m.pricingTitle}</h2>
              <p>${m.pricingLead}</p>
            </header>
            <div class="fleet-switcher" role="group" aria-label="${m.pricingFleetLabel}">
              <span class="fleet-label">${m.pricingFleetLabel}</span>
              <div class="fleet-pills">
                ${m.pricingFleetOptions.map((n) => `
                  <button type="button" data-fleet="${n}" aria-pressed="${activeFleetSize === n}">${n} ${m.pricingFleetUnit}</button>`).join('')}
              </div>
            </div>
          </div>

          <div class="pricing-grid">
            ${m.pricingPlans.map((plan) => `
              <article class="pricing-card" ${plan.featured ? 'data-featured="true"' : ''}>
                <div class="pricing-card-top">
                  <div class="pricing-name-row">
                    <h3>${plan.name}</h3>
                    ${plan.featured ? `<span class="pricing-popular">${m.pricingPopularTag}</span>` : ''}
                  </div>
                  <p class="pricing-desc">${plan.desc}</p>
                  <div class="pricing-price-row">
                    <span class="pricing-amount" translate="no">$${plan.price}</span>
                    <span class="pricing-unit">${m.pricingPerUnit}</span>
                  </div>
                  <p class="pricing-fleet-total" data-plan-total="${plan.price}">
                    ${m.pricingTotalPrefix} ${activeFleetSize} ${m.pricingFleetUnit}: <strong>${formatUsd(plan.price * activeFleetSize)}</strong> ${m.pricingPerMonth}
                  </p>
                </div>

                <ul class="pricing-features" role="list">
                  ${plan.features.map((feat) => `<li>${checkIconSvg()}<span>${feat}</span></li>`).join('')}
                </ul>

                <button type="button" class="btn ${plan.featured ? 'btn-signal' : 'btn-outline'} full-width" data-contact="3">${plan.cta}</button>
              </article>`).join('')}
          </div>

          <div class="addons-block" id="addons">
            <div class="addons-head">
              <h3>${m.addonsHeading}</h3>
              <p>${m.addonsLead}</p>
            </div>
            <div class="addons-grid">
              ${m.addonPackages.map((pkg) => `
                <article class="addon-card">
                  <span class="addon-tag">${pkg.tag}</span>
                  <h4>${pkg.name}</h4>
                  <div class="addon-price-row">
                    <strong class="addon-price" translate="no">${pkg.price}</strong>
                    <span>${pkg.unit}</span>
                  </div>
                  <p>${pkg.desc}</p>
                  <button type="button" class="btn btn-outline btn-compact full-width" data-contact="0">${m.addonsCta}</button>
                </article>`).join('')}
            </div>

            <div class="hardware-strip">
              <h4>${m.hardwareHeading}</h4>
              <dl class="hardware-list">
                ${m.hardwareKits.map(([name, oneTime, yearly]) => `
                  <div>
                    <dt>${name}</dt>
                    <dd><strong translate="no">${oneTime}</strong> <span translate="no">${yearly}</span></dd>
                  </div>`).join('')}
              </dl>
            </div>
          </div>
        </div>
      </section>

      <section class="section-band band-surface deferred-section" id="investors">
        <div class="container">
          <header class="section-head">
            <h2>${m.investorsTitle}</h2>
            <p>${m.investorsLead}</p>
          </header>

          <dl class="budget-stats">
            ${m.budgetStats.map(([val, label]) => `<div><dt>${val}</dt><dd>${label}</dd></div>`).join('')}
          </dl>

          <div class="finance-charts-grid">
            <figure class="chart-panel">
              <figcaption class="chart-panel-head">${m.financeCharts.budgetTitle}</figcaption>
              <div class="donut-layout">
                ${donutChartSvg('budget-donut-title', m.financeCharts.budgetAlt, m.financeCharts.budgetCenterTop, m.financeCharts.budgetCenterSub, m.financeCharts.budgetSlices)}
                <ul class="chart-legend" role="list">
                  ${m.financeCharts.budgetSlices.map((s) => `
                    <li>
                      <span class="legend-swatch" style="background:${s.color}" aria-hidden="true"></span>
                      <span class="legend-name">${s.label}</span>
                      <strong class="mono-num" translate="no">${s.amount}</strong>
                      <span class="legend-pct mono-num" translate="no">${s.pct.toFixed(1)}%</span>
                    </li>`).join('')}
                </ul>
              </div>
            </figure>

            <figure class="chart-panel">
              <figcaption class="chart-panel-head">${m.financeCharts.unitTitle}</figcaption>
              <div class="donut-layout">
                ${donutChartSvg('unit-donut-title', m.financeCharts.unitAlt, m.financeCharts.unitCenterTop, m.financeCharts.unitCenterSub, m.financeCharts.unitSlices)}
                <ul class="chart-legend" role="list">
                  ${m.financeCharts.unitSlices.map((s) => `
                    <li>
                      <span class="legend-swatch" style="background:${s.color}" aria-hidden="true"></span>
                      <span class="legend-name">${s.label}</span>
                      <strong class="mono-num" translate="no">${s.amount}</strong>
                      <span class="legend-pct mono-num" translate="no">${s.pct.toFixed(1)}%</span>
                    </li>`).join('')}
                </ul>
              </div>
            </figure>

            <figure class="chart-panel chart-panel-wide">
              <div class="fleet-panel-head">
                <figcaption class="chart-panel-head">${m.financeCharts.fleetTitle}</figcaption>
                <p>${m.financeCharts.fleetSub}</p>
              </div>
              <div class="fleet-svg-wrap">
                ${fleetChartSvg(m.financeCharts, locale === 'en')}
              </div>
              <dl class="fleet-milestones">
                ${m.financeCharts.fleetMilestones.map(([k, v]) => `<div><dt translate="no">${k}</dt><dd>${v}</dd></div>`).join('')}
              </dl>
            </figure>
          </div>

          <div class="investors-grid">
            <div class="economics-col">
              <h3>${m.economicsHeading}</h3>
              <dl class="economics-list">
                ${m.economicsRows.map(([dt, dd]) => `<div><dt>${dt}</dt><dd>${dd}</dd></div>`).join('')}
              </dl>
              <div class="economics-actions">
                <button type="button" class="btn btn-signal" data-contact="1">${m.investorCta}</button>
                <button type="button" class="btn btn-outline" data-contact="0">${m.pilotCta}</button>
              </div>
            </div>

            <div class="tranches-col">
              <h3>${m.tranchesHeading}</h3>
              <ol class="tranche-list" role="list">
                ${m.tranches.map(([label, amount, desc]) => `
                  <li>
                    <div class="tranche-head"><strong>${label}</strong><span class="mono-num">${amount}</span></div>
                    <p>${desc}</p>
                  </li>`).join('')}
              </ol>
              <p class="budget-footnote">${m.budgetFootnote}</p>
            </div>
          </div>
        </div>
      </section>

      <section class="section-band deferred-section" id="partners">
        <div class="container">
          <div class="prospective-head">
            <header class="section-head">
              <h2>${m.prospectiveTitle}</h2>
              <p>${m.prospectiveLead}</p>
            </header>
            <p class="prospective-status">${m.prospectiveDisclaimer}</p>
          </div>

          <ul class="prospective-grid" role="list">
            ${m.prospectiveCompanies.map((comp, idx) => `
              <li class="prospective-card">
                <div class="prospective-card-top">
                  <span class="company-mark" translate="no">${comp.mark}</span>
                  <span class="prospective-index mono-num" translate="no">0${idx + 1}</span>
                </div>
                <div class="prospective-title-block">
                  <h3>${comp.name}</h3>
                  <p class="prospective-meta"><span>${comp.region}</span> · <span>${comp.sector}</span></p>
                </div>
                <p class="prospective-fit">${comp.fit}</p>
                <div class="prospective-foot">
                  <span class="prospective-module" translate="no">${comp.module}</span>
                </div>
              </li>`).join('')}
          </ul>

          <div class="partners-block">
            <div class="partners-head">
              <h3>${m.partnersHeading}</h3>
              <p>${m.partnersNote}</p>
            </div>
            <ul class="partners-grid" role="list">
              ${m.partners.map(([sector, org, fit]) => `
                <li class="partner-card">
                  <span class="partner-sector">${sector}</span>
                  <h4>${org}</h4>
                  <p>${fit}</p>
                </li>`).join('')}
            </ul>
          </div>
        </div>
      </section>

      <section class="section-band band-surface deferred-section" id="team">
        <div class="container">
          <header class="section-head">
            <h2>${m.teamTitle}</h2>
            <p>${m.teamLead}</p>
          </header>
          <div class="team-grid">
            ${people.map((p, i) => `
              <article class="team-member" data-person="${p.file}">
                <div class="portrait-box">
                  <img src="${media(p.file + '.jpg')}" alt="${locale === 'uk' ? p.uk : p.en}" loading="lazy" width="480" height="590">
                </div>
                <h3>${locale === 'uk' ? p.uk : p.en}</h3>
                <p class="team-role">${m.teamMembers[i].role}</p>
                <p class="team-bio">${m.teamMembers[i].bio}</p>
              </article>`).join('')}
          </div>
        </div>
      </section>

      <section class="section-band contact-band" id="contact">
        <div class="container contact-inner">
          <div>
            <h2>${m.contactTitle}</h2>
            <p>${m.contactBody}</p>
          </div>
          <div class="contact-cta-box">
            <button type="button" class="btn btn-ink" data-contact="0">${m.contactCta}</button>
            <span>${m.contactNote}</span>
          </div>
        </div>
      </section>
    </main>

    <footer class="site-footer">
      <div class="container footer-inner">
        <a class="brand" href="#home" aria-label="Aventyr">${brandSvg()}</a>
        <div class="footer-links">
          <span>${m.footerCopy}</span>
          <a href="${links.github}" target="_blank" rel="noopener">${m.footerGithub}</a>
          <a href="#home">${m.up}</a>
        </div>
      </div>
    </footer>

    <dialog class="modal-dialog video-dialog" id="video-dialog" closedby="any" aria-labelledby="video-dialog-title">
      <h1 id="video-dialog-title" class="sr-only">${m.videoDialogTitle}</h1>
      <button type="button" class="modal-close" aria-label="${m.close}" data-close>×</button>
      <video controls loading="lazy" playsinline preload="none" width="1920" height="1080" poster="${media('film.jpg')}">
        <source src="${media('aventyr.mp4')}" type="video/mp4">
        <track kind="captions" srclang="en" label="English" src="${filmSubtitles.en}" ${locale === 'en' ? 'default' : ''}>
        <track kind="subtitles" srclang="uk" label="Українська" src="${filmSubtitles.uk}" ${locale === 'uk' ? 'default' : ''}>
      </video>
    </dialog>

    <dialog class="modal-dialog contact-dialog" id="contact-dialog" closedby="any" aria-labelledby="contact-dialog-title">
      <div class="dialog-head">
        <h1 id="contact-dialog-title">${m.form.title}</h1>
        <button type="button" class="modal-close" aria-label="${m.close}" data-close>×</button>
      </div>
      <div data-contact-fields>
        <p class="dialog-intro">${m.form.intro}</p>
        <form id="contact-form" class="contact-form">
          <label>
            <span>${m.form.name}</span>
            <input name="name" autocomplete="name" placeholder="${m.form.namePlaceholder}" required maxlength="100">
          </label>
          <label>
            <span>${m.form.email}</span>
            <input type="email" name="email" autocomplete="email" spellcheck="false" placeholder="${m.form.emailPlaceholder}" required maxlength="150">
          </label>
          <label>
            <span>${m.form.org}</span>
            <input name="organisation" autocomplete="organization" placeholder="${m.form.orgPlaceholder}" required maxlength="150">
          </label>
          <label>
            <span>${m.form.subject}</span>
            <select name="subject">
              ${m.form.subjects.map((s, i) => `<option value="${i}">${s}</option>`).join('')}
            </select>
          </label>
          <button type="submit" class="btn btn-signal full-width">${m.form.submit}</button>
        </form>
      </div>
      <div data-contact-summary hidden class="contact-summary">
        <p class="summary-note">${m.form.success}</p>
        <dl class="summary-dl"></dl>
        <div class="summary-actions">
          <button type="button" class="btn btn-signal full-width" data-copy-inquiry>${m.form.copy}</button>
          <button type="button" class="btn btn-outline full-width" data-edit>${m.form.back}</button>
        </div>
      </div>
    </dialog>
  `

  const scrubber = app.querySelector('[data-scrubber]')
  const simBtn = app.querySelector('[data-sim-toggle]')

  mapController = createRouteMap(app.querySelector('.route-canvas'), {
    locale,
    mapImageUrl: media('berlin-map.jpg'),
    initialRoute: activeRoute,
    initialProgress: lastProgress,
    onTelemetry(state) {
      lastProgress = state.progress
      if (document.activeElement !== scrubber) {
        scrubber.value = String(Math.round(state.progress * 100))
      }
      simBtn.textContent = state.playing ? m.simPause : m.simPlay

      const loc = maneuvers[locale]
      let step
      if (state.selected === 0) {
        step = state.inEwZone
          ? loc.b03
          : loc.r1.find((s) => state.progress <= s.until) || loc.r1.at(-1)
      } else {
        step = loc.approach[state.selected]
      }

      app.querySelector('[data-hud-seg]').textContent = state.selected === 0 ? step.seg : m.routes[state.selected].code
      app.querySelector('[data-hud-turn]').textContent = state.blocked ? m.routes[state.selected].status : step.turn
      app.querySelector('[data-hud-street]').textContent = state.blocked
        ? m.routes[state.selected].name
        : `${step.street}, ${step.dist}`

      const gnssRow = app.querySelector('[data-gnss-row]')
      gnssRow.dataset.tone = state.inEwZone ? 'warn' : state.blocked ? 'danger' : 'ok'
      app.querySelector('[data-gnss-acc]').textContent = state.blocked
        ? '—'
        : `±${state.gnssAcc} ${locale === 'en' ? 'm' : 'м'}`
      app.querySelector('[data-gnss-state]').textContent = state.blocked
        ? m.hudGnssBlocked
        : state.inEwZone
        ? m.hudGnssDegraded
        : m.hudGnssNormal

      const lm = state.nearest
      app.querySelector('[data-cv-name]').textContent = `${lm.id}: ${locale === 'en' ? lm.en : lm.uk}`
      app.querySelector('[data-cv-conf]').textContent = `sim ${lm.conf.toFixed(3)}`
    },
  })

  scrubber.addEventListener('input', () => {
    mapController.setProgress(Number(scrubber.value) / 100)
  })

  bindDialogsAndTabs()
}

function selectVerdictTab(index, focusTab = false) {
  activeVerdictTab = index
  const tabs = [...app.querySelectorAll('[data-verdict]')]
  const panels = [...app.querySelectorAll('#verdict [role="tabpanel"]')]
  tabs.forEach((tab, i) => {
    const selected = i === index
    tab.setAttribute('aria-selected', String(selected))
    tab.tabIndex = selected ? 0 : -1
    if (selected) {
      try {
        tab.scrollIntoView({ block: 'nearest', inline: 'nearest', container: 'nearest' })
      } catch {
        tab.scrollIntoView({ block: 'nearest', inline: 'nearest' })
      }
      if (focusTab) tab.focus()
    }
  })
  panels.forEach((panel, i) => {
    if (i === index) {
      panel.removeAttribute('hidden')
      panel.tabIndex = 0
    } else {
      panel.setAttribute('hidden', 'until-found')
      panel.removeAttribute('tabindex')
    }
  })
}

function selectRoadmapStage(index, focusTab = false) {
  activeRoadmapStage = index
  const tabs = [...app.querySelectorAll('[data-roadmap-stage]')]
  const panels = [...app.querySelectorAll('#roadmap [role="tabpanel"]')]
  tabs.forEach((tab, i) => {
    const selected = i === index
    tab.setAttribute('aria-selected', String(selected))
    tab.tabIndex = selected ? 0 : -1
    if (selected) {
      try {
        tab.scrollIntoView({ block: 'nearest', inline: 'nearest', container: 'nearest' })
      } catch {
        tab.scrollIntoView({ block: 'nearest', inline: 'nearest' })
      }
      if (focusTab) tab.focus()
    }
  })
  panels.forEach((panel, i) => {
    if (i === index) {
      panel.removeAttribute('hidden')
      panel.tabIndex = 0
    } else {
      panel.setAttribute('hidden', 'until-found')
      panel.removeAttribute('tabindex')
    }
  })
}

function selectRoute(index) {
  activeRoute = index
  const routeMeta = messages[locale].routes[index]
  app.querySelectorAll('[data-route]').forEach((btn, i) => {
    btn.setAttribute('aria-pressed', String(i === index))
  })
  const banner = app.querySelector('.route-status-banner')
  banner.dataset.tone = routeMeta.tone
  app.querySelector('[data-route-status]').textContent = routeMeta.status
  app.querySelector('[data-route-summary]').textContent = routeMeta.summary
  mapController?.selectRoute(index)
}

function selectFleetSize(count) {
  activeFleetSize = count
  const m = messages[locale]
  app.querySelectorAll('[data-fleet]').forEach((btn) => {
    btn.setAttribute('aria-pressed', String(Number(btn.dataset.fleet) === count))
  })
  app.querySelectorAll('[data-plan-total]').forEach((el) => {
    const unitPrice = Number(el.dataset.planTotal)
    el.innerHTML = `${m.pricingTotalPrefix} ${count} ${m.pricingFleetUnit}: <strong>${formatUsd(unitPrice * count)}</strong> ${m.pricingPerMonth}`
  })
}

function selectDispatchFilter(filter) {
  activeDispatchFilter = filter
  app.querySelectorAll('[data-dispatch-filter]').forEach((btn) => {
    btn.setAttribute('aria-pressed', String(btn.dataset.dispatchFilter === filter))
  })
  app.querySelectorAll('.dispatch-item').forEach((item) => {
    item.hidden = filter !== 'all' && item.dataset.kind !== filter
  })
}

function selectAirFrame(index) {
  activeAirFrame = index
  const frame = messages[locale].airFrames[index]
  app.querySelectorAll('[data-air]').forEach((btn, i) => {
    btn.setAttribute('aria-pressed', String(i === index))
  })
  const img = app.querySelector('[data-air-img]')
  img.src = media(frame.file)
  img.alt = frame.caption
  app.querySelector('[data-air-caption]').textContent = frame.caption
}

function setMobileMenu(open) {
  const btn = app.querySelector('.menu-toggle')
  const header = app.querySelector('.site-header')
  if (!btn || !header) return
  btn.setAttribute('aria-expanded', String(open))
  header.classList.toggle('menu-open', open)
}

function showContactSummary(show, moveFocus = true) {
  const f = messages[locale].form
  app.querySelector('[data-contact-fields]').hidden = show
  app.querySelector('[data-contact-summary]').hidden = !show
  app.querySelector('#contact-dialog-title').textContent = show ? f.done : f.title
  if (moveFocus) {
    app.querySelector(show ? '[data-edit]' : '#contact-form input')?.focus()
  }
}

function bindDialogsAndTabs() {
  const videoDialog = app.querySelector('#video-dialog')
  const contactDialog = app.querySelector('#contact-dialog')
  const video = videoDialog.querySelector('video')

  videoDialog.addEventListener('close', () => {
    video.pause()
    videoDialog.returnValue = ''
  })
  contactDialog.addEventListener('close', () => {
    contactDialog.returnValue = ''
  })

  if (!('closedBy' in HTMLDialogElement.prototype)) {
    const isOutside = (e, dlg) => {
      const r = dlg.getBoundingClientRect()
      return e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom
    }
    for (const dlg of [videoDialog, contactDialog]) {
      let downOutside = false
      dlg.addEventListener('pointerdown', (e) => {
        downOutside = e.target === dlg && isOutside(e, dlg)
      })
      dlg.addEventListener('pointerup', (e) => {
        if (downOutside && e.target === dlg && isOutside(e, dlg)) dlg.close()
        downOutside = false
      })
    }
  }

  app.querySelectorAll('#verdict [role="tabpanel"]').forEach((panel, i) => {
    panel.addEventListener('beforematch', () => selectVerdictTab(i, false))
  })
  app.querySelectorAll('#roadmap [role="tabpanel"]').forEach((panel, i) => {
    panel.addEventListener('beforematch', () => selectRoadmapStage(i, false))
  })

  const form = app.querySelector('#contact-form')
  form.addEventListener('submit', (event) => {
    event.preventDefault()
    const f = messages[locale].form
    const values = new FormData(form)
    const list = app.querySelector('.summary-dl')
    const rows = [
      [f.name, values.get('name')],
      [f.email, values.get('email')],
      [f.org, values.get('organisation')],
      [f.subject, f.subjects[Number(values.get('subject'))]],
    ]
    list.replaceChildren(
      ...rows.flatMap(([label, val]) => {
        const dt = document.createElement('dt')
        const dd = document.createElement('dd')
        dt.textContent = label
        dd.textContent = String(val || '')
        return [dt, dd]
      }),
    )
    showContactSummary(true)
  })
}

app.addEventListener('click', (event) => {
  const target = event.target.closest('button, a')
  if (!target) return
  const { lang, route, verdict, roadmapStage, fleet, air, contact, dispatchFilter, layer } = target.dataset

  if (fleet !== undefined) {
    selectFleetSize(Number(fleet))
    return
  }

  if (roadmapStage !== undefined) {
    selectRoadmapStage(Number(roadmapStage), false)
    return
  }

  if (layer !== undefined) {
    const visible = mapController?.toggleLayer(layer)
    if (visible !== undefined) target.setAttribute('aria-pressed', String(visible))
    return
  }

  if (target.hasAttribute('data-copy-inquiry')) {
    const dl = app.querySelector('.summary-dl')
    const lines = []
    const items = dl ? [...dl.children] : []
    for (let i = 0; i < items.length; i += 2) {
      lines.push(`${items[i].textContent}: ${items[i + 1]?.textContent || ''}`)
    }
    const text = `Aventyr — Inquiry\n${lines.join('\n')}`
    navigator.clipboard?.writeText(text).catch(() => {})
    target.textContent = messages[locale].form.copied
    return
  }

  if (dispatchFilter !== undefined) {
    selectDispatchFilter(dispatchFilter)
    return
  }

  if (lang && lang !== locale) {
    const scrollY = window.scrollY
    locale = lang
    if (location.protocol !== 'file:') {
      const nextUrl = new URL(location.href)
      if (locale === 'uk') nextUrl.searchParams.delete('lang')
      else nextUrl.searchParams.set('lang', locale)
      history.replaceState(null, '', nextUrl)
    }
    render()
    window.scrollTo({ top: scrollY, behavior: 'instant' })
    app.querySelector(`[data-lang="${lang}"]`)?.focus({ preventScroll: true })
    return
  }

  if (route !== undefined) {
    selectRoute(Number(route))
    return
  }

  if (target.hasAttribute('data-sim-toggle')) {
    const playing = mapController?.togglePlay()
    target.textContent = playing ? messages[locale].simPause : messages[locale].simPlay
    return
  }

  if (verdict !== undefined) {
    selectVerdictTab(Number(verdict), false)
    return
  }

  if (air !== undefined) {
    selectAirFrame(Number(air))
    return
  }

  if (target.hasAttribute('data-film') || target.dataset.filmTime !== undefined) {
    const dlg = app.querySelector('#video-dialog')
    const video = dlg.querySelector('video')
    const startSec = target.dataset.filmTime !== undefined ? Number(target.dataset.filmTime) : null
    dlg.showModal()
    if (video) {
      for (const track of video.textTracks) {
        track.mode = track.language === locale ? 'showing' : 'disabled'
      }
      const seekAndPlay = () => {
        if (startSec !== null) video.currentTime = startSec
        video.play().catch(() => {})
      }
      if (video.readyState === 0) {
        video.load()
        if (startSec !== null) video.addEventListener('loadedmetadata', seekAndPlay, { once: true })
        else video.play().catch(() => {})
      } else {
        seekAndPlay()
      }
    }
    return
  }

  if (contact !== undefined) {
    const dlg = app.querySelector('#contact-dialog')
    const form = dlg.querySelector('form')
    form.reset()
    form.elements.subject.value = contact
    showContactSummary(false, false)
    const copyBtn = dlg.querySelector('[data-copy-inquiry]')
    if (copyBtn) copyBtn.textContent = messages[locale].form.copy
    dlg.showModal()
    return
  }

  if (target.hasAttribute('data-edit')) {
    showContactSummary(false)
    return
  }

  if (target.hasAttribute('data-close')) {
    const dlg = target.closest('dialog')
    dlg?.querySelector('video')?.pause()
    dlg?.close()
    return
  }

  if (target.classList.contains('menu-toggle')) {
    setMobileMenu(target.getAttribute('aria-expanded') !== 'true')
    return
  }

  if (target.closest('#navigation')) {
    setMobileMenu(false)
  }
})

app.addEventListener('keydown', (event) => {
  const menuBtn = app.querySelector('.menu-toggle')
  if (event.key === 'Escape' && menuBtn?.getAttribute('aria-expanded') === 'true') {
    setMobileMenu(false)
    menuBtn.focus()
    return
  }

  const tab = event.target.closest('[role="tab"]')
  if (!tab) return
  const tabs = [...tab.closest('[role="tablist"]').querySelectorAll('[role="tab"]')]
  const current = tabs.indexOf(tab)
  const keys = {
    ArrowRight: current + 1,
    ArrowDown: current + 1,
    ArrowLeft: current - 1,
    ArrowUp: current - 1,
    Home: 0,
    End: tabs.length - 1,
  }
  if (!(event.key in keys)) return
  event.preventDefault()
  const nextIndex = (keys[event.key] + tabs.length) % tabs.length
  if (tab.dataset.roadmapStage !== undefined) selectRoadmapStage(nextIndex, true)
  else selectVerdictTab(nextIndex, true)
})

render()

window.addEventListener('pagehide', ({ persisted }) => {
  if (persisted) return
  mapController?.dispose()
  Object.values(filmSubtitles).forEach((url) => URL.revokeObjectURL(url))
})
