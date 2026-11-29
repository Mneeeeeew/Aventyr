import data from './map-data.json'

const { width, height, start, finish, routes, gnssProgress = 0.63, hazards, landmarks, pois = [] } = data
const startPt = start || routes[0][0]
const endPt = finish || routes[0].at(-1)
const EW_RADIUS = hazards.gnssRadius || 36

const palette = {
  bg: '#eef2f0',
  ok: '#0d6e42',
  warn: '#a65e00',
  danger: '#b83227',
  dangerCut: 'rgba(184, 50, 39, 0.44)',
  warnCut: 'rgba(166, 94, 0, 0.44)',
  flood: '#1463a0',
  floodFill: 'rgba(20, 99, 160, 0.16)',
  floodHatch: 'rgba(20, 99, 160, 0.36)',
  ewFill: 'rgba(166, 94, 0, 0.11)',
  ewStroke: 'rgba(166, 94, 0, 0.72)',
  inactive: 'rgba(75, 88, 82, 0.56)',
  poiStroke: '#4b5852',
  poiInk: '#1b2621',
  ink: '#111614',
  white: '#ffffff',
  tagBorder: '#b7c4bd',
}

function buildPath(lines) {
  const p = new Path2D()
  for (const line of lines) {
    if (!line.length) continue
    p.moveTo(line[0][0], line[0][1])
    for (let i = 1; i < line.length; i++) p.lineTo(line[i][0], line[i][1])
  }
  return p
}

function measurePolyline(pts) {
  const cum = [0]
  let total = 0
  for (let i = 1; i < pts.length; i++) {
    total += Math.hypot(pts[i][0] - pts[i - 1][0], pts[i][1] - pts[i - 1][1])
    cum.push(total)
  }
  return { pts, cum, total }
}

function samplePolyline({ pts, cum, total }, t) {
  const target = Math.max(0, Math.min(1, t)) * total
  let idx = 1
  while (idx < cum.length - 1 && cum[idx] < target) idx++
  const prev = cum[idx - 1]
  const segLen = Math.max(0.0001, cum[idx] - prev)
  const f = (target - prev) / segLen
  const [x0, y0] = pts[idx - 1]
  const [x1, y1] = pts[idx]
  return {
    x: x0 + (x1 - x0) * f,
    y: y0 + (y1 - y0) * f,
    angle: Math.atan2(y1 - y0, x1 - x0),
  }
}

function buildSubPath(metric, tStart, tEnd) {
  const { pts, cum, total } = metric
  const dStart = Math.max(0, Math.min(1, tStart)) * total
  const dEnd = Math.max(dStart, Math.min(1, tEnd)) * total
  const p = new Path2D()
  const s = samplePolyline(metric, dStart / total)
  p.moveTo(s.x, s.y)
  for (let i = 1; i < pts.length; i++) {
    if (cum[i] > dStart && cum[i] < dEnd) p.lineTo(pts[i][0], pts[i][1])
  }
  const e = samplePolyline(metric, dEnd / total)
  p.lineTo(e.x, e.y)
  return p
}

function closestProgressOnPolyline({ pts, cum, total }, px, py) {
  let bestDist = Infinity
  let bestAlong = 0
  for (let i = 1; i < pts.length; i++) {
    const [x0, y0] = pts[i - 1]
    const [x1, y1] = pts[i]
    const dx = x1 - x0
    const dy = y1 - y0
    const lenSq = dx * dx + dy * dy || 1
    const u = Math.max(0, Math.min(1, ((px - x0) * dx + (py - y0) * dy) / lenSq))
    const d = Math.hypot(px - (x0 + u * dx), py - (y0 + u * dy))
    if (d < bestDist) {
      bestDist = d
      bestAlong = cum[i - 1] + u * Math.sqrt(lenSq)
    }
  }
  return bestAlong / total
}

const routePaths = routes.map((r) => buildPath([r]))
const routeMetrics = routes.map(measurePolyline)

const routeHazardT = [
  1,
  closestProgressOnPolyline(routeMetrics[1], hazards.bridge[0], hazards.bridge[1]),
  closestProgressOnPolyline(routeMetrics[2], hazards.flood[0], hazards.flood[1]),
]

const routeStopCap = [
  1,
  Math.max(0.04, routeHazardT[1] - 18 / routeMetrics[1].total),
  Math.max(0.06, routeHazardT[2] - 24 / routeMetrics[2].total),
]

const blockedSplitPaths = [
  null,
  {
    approach: buildSubPath(routeMetrics[1], 0, routeHazardT[1]),
    cut: buildSubPath(routeMetrics[1], routeHazardT[1], 1),
  },
  {
    approach: buildSubPath(routeMetrics[2], 0, routeHazardT[2]),
    cut: buildSubPath(routeMetrics[2], routeHazardT[2], 1),
  },
]

const [fx, fy] = hazards.flood
const floodPoly = new Path2D()
floodPoly.moveTo(fx - 26, fy - 18)
floodPoly.bezierCurveTo(fx - 10, fy - 26, fx + 12, fy - 20, fx + 24, fy - 8)
floodPoly.bezierCurveTo(fx + 32, fy + 4, fx + 24, fy + 18, fx + 8, fy + 22)
floodPoly.bezierCurveTo(fx - 10, fy + 24, fx - 28, fy + 12, fx - 30, fy - 4)
floodPoly.closePath()

const floodHatch = new Path2D()
for (let i = -64; i <= 42; i += 6.5) {
  floodHatch.moveTo(fx + i, fy - 34)
  floodHatch.lineTo(fx + i + 52, fy + 34)
}

function drawGlyph(ctx, icon, s, color) {
  ctx.fillStyle = color
  ctx.strokeStyle = color
  ctx.lineWidth = Math.max(1.2, s * 0.16)
  ctx.lineCap = 'round'
  ctx.lineJoin = 'round'

  if (icon === 'gate') {
    // Brandenburg Gate: attic + quadriga crest + 4 columns + plinth
    ctx.fillRect(-s * 0.78, -s * 0.42, s * 1.56, s * 0.24)
    ctx.fillRect(-s * 0.32, -s * 0.72, s * 0.64, s * 0.26)
    ctx.beginPath()
    ctx.arc(0, -s * 0.78, s * 0.12, 0, Math.PI * 2)
    ctx.fill()
    for (const cx of [-0.6, -0.2, 0.2, 0.6]) {
      ctx.fillRect(s * (cx - 0.09), -s * 0.14, s * 0.18, s * 0.76)
    }
    ctx.fillRect(-s * 0.84, s * 0.62, s * 1.68, s * 0.16)
  } else if (icon === 'church') {
    // St. Mary's Church: slender spire + cross + gable nave
    ctx.beginPath()
    ctx.moveTo(0, -s * 0.85)
    ctx.lineTo(0, -s * 0.45)
    ctx.moveTo(-s * 0.18, -s * 0.7)
    ctx.lineTo(s * 0.18, -s * 0.7)
    ctx.stroke()
    ctx.beginPath()
    ctx.moveTo(0, -s * 0.48)
    ctx.lineTo(s * 0.22, -s * 0.04)
    ctx.lineTo(-s * 0.22, -s * 0.04)
    ctx.closePath()
    ctx.fill()
    ctx.fillRect(-s * 0.56, s * 0.12, s * 1.12, s * 0.6)
    ctx.beginPath()
    ctx.moveTo(-s * 0.64, s * 0.14)
    ctx.lineTo(0, -s * 0.16)
    ctx.lineTo(s * 0.64, s * 0.14)
    ctx.closePath()
    ctx.fill()
  } else if (icon === 'column') {
    // Victory Column: stepped plinth + fluted column + winged statue crest
    ctx.beginPath()
    ctx.moveTo(-s * 0.34, -s * 0.58)
    ctx.lineTo(0, -s * 0.82)
    ctx.lineTo(s * 0.34, -s * 0.58)
    ctx.lineTo(0, -s * 0.46)
    ctx.closePath()
    ctx.fill()
    ctx.fillRect(-s * 0.14, -s * 0.48, s * 0.28, s * 0.84)
    ctx.fillRect(-s * 0.44, s * 0.36, s * 0.88, s * 0.18)
    ctx.fillRect(-s * 0.66, s * 0.54, s * 1.32, s * 0.22)
  } else if (icon === 'tower') {
    // Berlin TV Tower (Fernsehturm): needle + signature sphere + shaft
    ctx.beginPath()
    ctx.moveTo(0, -s * 0.88)
    ctx.lineTo(0, s * 0.74)
    ctx.stroke()
    ctx.beginPath()
    ctx.arc(0, -s * 0.28, s * 0.3, 0, Math.PI * 2)
    ctx.fill()
    ctx.beginPath()
    ctx.moveTo(-s * 0.34, s * 0.74)
    ctx.lineTo(0, s * 0.3)
    ctx.lineTo(s * 0.34, s * 0.74)
    ctx.stroke()
  } else if (icon === 'dome') {
    // Neue Synagoge: central ribbed dome + twin flanking turrets
    ctx.beginPath()
    ctx.arc(0, -s * 0.08, s * 0.42, Math.PI, 0)
    ctx.fill()
    ctx.fillRect(-s * 0.68, -s * 0.12, s * 0.2, s * 0.82)
    ctx.fillRect(s * 0.48, -s * 0.12, s * 0.2, s * 0.82)
    ctx.fillRect(-s * 0.72, s * 0.18, s * 1.44, s * 0.52)
    ctx.beginPath()
    ctx.arc(0, -s * 0.56, s * 0.09, 0, Math.PI * 2)
    ctx.fill()
  } else if (icon === 'parliament') {
    // Reichstag: wide classical facade + signature glass cupola
    ctx.beginPath()
    ctx.arc(0, -s * 0.12, s * 0.38, Math.PI, 0)
    ctx.stroke()
    ctx.beginPath()
    ctx.moveTo(0, -s * 0.5)
    ctx.lineTo(0, -s * 0.12)
    ctx.stroke()
    ctx.fillRect(-s * 0.76, -s * 0.12, s * 1.52, s * 0.18)
    for (const cx of [-0.6, -0.2, 0.2, 0.6]) {
      ctx.fillRect(s * (cx - 0.08), s * 0.08, s * 0.16, s * 0.52)
    }
    ctx.fillRect(-s * 0.82, s * 0.58, s * 1.64, s * 0.16)
  } else if (icon === 'cathedral') {
    // Berliner Dom: central dome + cross + flanking cupolas
    ctx.beginPath()
    ctx.moveTo(0, -s * 0.82)
    ctx.lineTo(0, -s * 0.52)
    ctx.moveTo(-s * 0.15, -s * 0.7)
    ctx.lineTo(s * 0.15, -s * 0.7)
    ctx.stroke()
    ctx.beginPath()
    ctx.arc(0, -s * 0.1, s * 0.42, Math.PI, 0)
    ctx.fill()
    ctx.beginPath()
    ctx.arc(-s * 0.54, s * 0.08, s * 0.18, Math.PI, 0)
    ctx.arc(s * 0.54, s * 0.08, s * 0.18, Math.PI, 0)
    ctx.fill()
    ctx.fillRect(-s * 0.74, s * 0.08, s * 1.48, s * 0.62)
  } else if (icon === 'towers') {
    // Potsdamer Platz: high-rise landmark trio
    ctx.fillRect(-s * 0.68, -s * 0.12, s * 0.36, s * 0.84)
    ctx.fillRect(-s * 0.2, -s * 0.64, s * 0.42, s * 1.36)
    ctx.fillRect(s * 0.32, -s * 0.32, s * 0.36, s * 1.04)
  } else if (icon === 'bridge-blocked') {
    // Blocked bridge arch with warning bar
    ctx.beginPath()
    ctx.moveTo(-s * 0.72, -s * 0.22)
    ctx.lineTo(s * 0.72, -s * 0.22)
    ctx.moveTo(-s * 0.62, s * 0.45)
    ctx.quadraticCurveTo(0, -s * 0.28, s * 0.62, s * 0.45)
    ctx.stroke()
    ctx.beginPath()
    ctx.moveTo(-s * 0.52, -s * 0.62)
    ctx.lineTo(s * 0.52, s * 0.58)
    ctx.lineWidth = Math.max(1.8, s * 0.22)
    ctx.stroke()
  } else if (icon === 'flood-waves') {
    // Two clean water wave lines
    ctx.lineWidth = Math.max(1.5, s * 0.2)
    for (const wy of [-s * 0.2, s * 0.26]) {
      ctx.beginPath()
      ctx.moveTo(-s * 0.68, wy)
      ctx.quadraticCurveTo(-s * 0.34, wy - s * 0.28, 0, wy)
      ctx.quadraticCurveTo(s * 0.34, wy + s * 0.28, s * 0.68, wy)
      ctx.stroke()
    }
  }
}

function drawIconBadge(ctx, x, y, r, icon, { fill, fg, border, locked = false, lockColor = palette.ok }) {
  ctx.save()
  ctx.translate(x, y)

  // Camera viewfinder lock brackets for active Berlin Package AI landmark
  if (locked) {
    const b = r + 5.5
    const arm = 5.5
    ctx.strokeStyle = lockColor
    ctx.lineWidth = 2
    ctx.lineCap = 'round'
    for (const [sx, sy] of [[-1, -1], [1, -1], [-1, 1], [1, 1]]) {
      ctx.beginPath()
      ctx.moveTo(sx * b, sy * (b - arm))
      ctx.lineTo(sx * b, sy * b)
      ctx.lineTo(sx * (b - arm), sy * b)
      ctx.stroke()
    }
  }

  // Crisp white halo so every icon separates cleanly from street lines
  ctx.beginPath()
  ctx.arc(0, 0, r + 1.8, 0, Math.PI * 2)
  ctx.fillStyle = palette.white
  ctx.fill()

  ctx.beginPath()
  ctx.arc(0, 0, r, 0, Math.PI * 2)
  ctx.fillStyle = fill
  ctx.fill()
  if (border) {
    ctx.strokeStyle = border
    ctx.lineWidth = 1.7
    ctx.stroke()
  }

  drawGlyph(ctx, icon, r * 0.64, fg)
  ctx.restore()
}

function drawPoiCaption(ctx, x, y, text, scale, dx = 0, dy = 17) {
  ctx.save()
  ctx.font = `600 ${Math.round(10.5 * scale)}px "IBM Plex Sans Variable", "Segoe UI", sans-serif`
  ctx.textAlign = 'center'
  ctx.textBaseline = 'middle'
  const tx = Math.max(46, Math.min(width - 46, x + dx))
  const ty = Math.max(12, Math.min(height - 12, y + dy * scale))
  ctx.lineWidth = 3.2
  ctx.strokeStyle = 'rgba(255, 255, 255, 0.94)'
  ctx.lineJoin = 'round'
  ctx.strokeText(text, tx, ty)
  ctx.fillStyle = palette.poiInk
  ctx.fillText(text, tx, ty)
  ctx.restore()
}

function drawTag(ctx, [x, y], text, dotColor, scale, alignRight = false, yOffset = -20) {
  ctx.font = `500 ${Math.round(12 * scale)}px "IBM Plex Sans Variable", "Segoe UI", sans-serif`
  ctx.textBaseline = 'middle'
  const padX = 8 * scale
  const h = 22 * scale
  const dotR = 3 * scale
  const textW = ctx.measureText(text).width
  const boxW = padX * 2 + dotR * 2 + 6 * scale + textW
  const rawX = alignRight ? x + 10 * scale : x - boxW - 10 * scale
  const bx = Math.max(8, Math.min(width - boxW - 8, rawX))
  const by = Math.max(8, Math.min(height - h - 8, y + yOffset * scale - h / 2))

  ctx.beginPath()
  ctx.roundRect(bx, by, boxW, h, 4)
  ctx.fillStyle = palette.white
  ctx.fill()
  ctx.strokeStyle = palette.tagBorder
  ctx.lineWidth = 1
  ctx.stroke()

  ctx.beginPath()
  ctx.arc(bx + padX + dotR, by + h / 2, dotR, 0, Math.PI * 2)
  ctx.fillStyle = dotColor
  ctx.fill()

  ctx.fillStyle = palette.ink
  ctx.fillText(text, bx + padX + dotR * 2 + 6 * scale, by + h / 2 + 0.5 * scale)
}

export function createRouteMap(
  canvas,
  { locale, mapImageUrl, initialRoute = 0, initialProgress = gnssProgress, onTelemetry },
) {
  const ctx = canvas.getContext('2d')
  const backdrop = document.createElement('canvas')
  const baseCtx = backdrop.getContext('2d')
  const reduceMotion = matchMedia('(prefers-reduced-motion: reduce)')

  let selected = initialRoute
  let progress = initialProgress
  let playing = false
  let inViewport = true
  let rafId = 0
  let lastTick = 0
  let disposed = false
  const layers = { ai: true, poi: true, hazard: true }

  let pixelW = 0
  let pixelH = 0
  let scale = 1
  let offsetX = 0
  let offsetY = 0
  let uiScale = 1

  const backdropImg = new Image()
  let backdropReady = false

  function paintBackdrop() {
    if (!pixelW || !pixelH) return
    baseCtx.setTransform(1, 0, 0, 1, 0, 0)
    baseCtx.fillStyle = palette.bg
    baseCtx.fillRect(0, 0, pixelW, pixelH)
    if (backdropReady) {
      baseCtx.imageSmoothingEnabled = true
      baseCtx.imageSmoothingQuality = 'high'
      baseCtx.drawImage(backdropImg, offsetX, offsetY, width * scale, height * scale)
    }
  }

  backdropImg.onload = () => {
    backdropReady = true
    if (!disposed && pixelW) {
      paintBackdrop()
      renderFrame()
    }
  }
  if (mapImageUrl) backdropImg.src = mapImageUrl

  function computeTelemetry() {
    const cap = routeStopCap[selected]
    const clamped = Math.min(progress, cap)
    const pos = samplePolyline(routeMetrics[selected], clamped)

    let nearest = landmarks[0]
    let minD = Infinity
    for (const lm of landmarks) {
      const d = Math.hypot(lm.p[0] - pos.x, lm.p[1] - pos.y)
      if (d < minD) {
        minD = d
        nearest = lm
      }
    }

    const [gx, gy] = hazards.gnss
    const distToEw = Math.hypot(pos.x - gx, pos.y - gy)
    const inEwZone = selected === 0 && distToEw < EW_RADIUS
    const gnssAcc = inEwZone ? Math.min(70, Math.round(22 + 70 * Math.max(0, 1 - distToEw / EW_RADIUS))) : 5
    const blocked = selected !== 0 && clamped >= cap - 0.004

    return {
      selected,
      progress: clamped,
      playing,
      pos,
      nearest,
      landmarkLocked: minD < 130,
      inEwZone,
      gnssAcc,
      blocked,
    }
  }

  function emitTelemetry() {
    if (onTelemetry) onTelemetry(computeTelemetry())
  }

  function schedule() {
    if (!rafId && inViewport && playing) {
      lastTick = performance.now()
      rafId = requestAnimationFrame(loop)
    }
  }

  function renderFrame() {
    if (!pixelW || !pixelH) return
    ctx.setTransform(1, 0, 0, 1, 0, 0)
    ctx.drawImage(backdrop, 0, 0)
    ctx.setTransform(scale, 0, 0, scale, offsetX, offsetY)
    ctx.lineCap = 'round'
    ctx.lineJoin = 'round'

    const state = computeTelemetry()

    // 1. Segment B03 GNSS degradation zone around Brandenburg Gate
    const [gx, gy] = hazards.gnss
    ctx.beginPath()
    ctx.arc(gx, gy, EW_RADIUS, 0, Math.PI * 2)
    ctx.fillStyle = palette.ewFill
    ctx.fill()
    ctx.setLineDash([4, 4])
    ctx.strokeStyle = palette.ewStroke
    ctx.lineWidth = state.inEwZone ? 1.8 : 1.15
    ctx.stroke()
    ctx.setLineDash([])

    // 2. Flood polygon on R3 (Breite Strasse / DIHK HAZ002)
    if (layers.hazard) {
      ctx.fillStyle = palette.floodFill
      ctx.fill(floodPoly)
      ctx.save()
      ctx.clip(floodPoly)
      ctx.strokeStyle = palette.floodHatch
      ctx.lineWidth = 1
      ctx.stroke(floodHatch)
      ctx.restore()
      ctx.strokeStyle = palette.flood
      ctx.lineWidth = selected === 2 ? 1.8 : 1.15
      ctx.stroke(floodPoly)
    }

    // 3. Inactive corridors (dashed reference traces)
    for (let i = 0; i < routes.length; i++) {
      if (i === selected) continue
      ctx.setLineDash([5, 6])
      ctx.strokeStyle = palette.inactive
      ctx.lineWidth = 2.1
      ctx.stroke(routePaths[i])
      ctx.setLineDash([])
    }

    // 4. Active corridor (solid full route for R1; split at hazard for R2/R3)
    if (selected === 0) {
      ctx.strokeStyle = palette.white
      ctx.lineWidth = 7.4
      ctx.stroke(routePaths[0])
      ctx.strokeStyle = palette.ok
      ctx.lineWidth = 4.2
      ctx.stroke(routePaths[0])
    } else {
      const split = blockedSplitPaths[selected]
      const activeCol = selected === 1 ? palette.danger : palette.warn
      const cutCol = selected === 1 ? palette.dangerCut : palette.warnCut

      ctx.strokeStyle = 'rgba(255, 255, 255, 0.72)'
      ctx.lineWidth = 5.4
      ctx.setLineDash([6, 6])
      ctx.stroke(split.cut)
      ctx.strokeStyle = cutCol
      ctx.lineWidth = 3.2
      ctx.stroke(split.cut)
      ctx.setLineDash([])

      ctx.strokeStyle = palette.white
      ctx.lineWidth = 7.4
      ctx.stroke(split.approach)
      ctx.strokeStyle = activeCol
      ctx.lineWidth = 4.4
      ctx.stroke(split.approach)
    }

    // 5. Auxiliary Berlin visual orientation objects (skyline & corridor buildings)
    const poiOffsets = {
      FERNSEHTURM: [10, 18],
      NEUE_SYNAGOGE: [0, -17],
      REICHSTAG: [0, -17],
      BERLINER_DOM: [-8, -17],
      POTSDAMER_PLATZ: [0, 17],
    }
    if (layers.poi) {
      for (const poi of pois) {
        drawIconBadge(ctx, poi.p[0], poi.p[1], 10, poi.icon, {
          fill: palette.white,
          fg: palette.poiInk,
          border: palette.poiStroke,
        })
        const [dx, dy] = poiOffsets[poi.id] || [0, 17]
        drawPoiCaption(ctx, poi.p[0], poi.p[1], locale === 'en' ? poi.en : poi.uk, uiScale, dx, dy)
      }
    }

    // 6. Hazard icon markers (Blocked Liebknechtbruecke HAZ001 & Flooded Breite Strasse HAZ002)
    const [bx, by] = hazards.bridge
    if (layers.hazard) {
      drawIconBadge(ctx, bx, by, 10.5, 'bridge-blocked', {
        fill: palette.white,
        fg: palette.danger,
        border: palette.danger,
      })
      drawIconBadge(ctx, fx, fy, 10.5, 'flood-waves', {
        fill: palette.white,
        fg: palette.flood,
        border: palette.flood,
      })
    }

    // 7. Start (A) & Finish (B) markers from Untitled.geojson
    for (const [pt, col] of [[startPt, palette.ink], [endPt, palette.ok]]) {
      ctx.beginPath()
      ctx.arc(pt[0], pt[1], 6, 0, Math.PI * 2)
      ctx.fillStyle = palette.white
      ctx.fill()
      ctx.strokeStyle = col
      ctx.lineWidth = 2.6
      ctx.stroke()
    }

    // 8. Validated Berlin Package AI Landmarks (architectural icon badges + camera lock sightline)
    if (layers.ai) {
      for (const lm of landmarks) {
        const isTarget = selected === 0 && state.landmarkLocked && lm.id === state.nearest.id
        const badgeColor = lm.degraded && isTarget ? palette.warn : palette.ok
        if (isTarget) {
          ctx.save()
          ctx.setLineDash([3, 3])
          ctx.strokeStyle = state.inEwZone ? palette.warn : palette.ok
          ctx.lineWidth = 1.8
          ctx.beginPath()
          ctx.moveTo(state.pos.x, state.pos.y)
          ctx.lineTo(lm.p[0], lm.p[1])
          ctx.stroke()
          ctx.restore()
        }
        drawIconBadge(ctx, lm.p[0], lm.p[1], 12.5, lm.icon || 'gate', {
          fill: badgeColor,
          fg: palette.white,
          locked: isTarget,
          lockColor: state.inEwZone ? palette.warn : palette.ok,
        })
      }
    }

    // 9. Crew vehicle indicator
    const { x: vx, y: vy, angle } = state.pos
    if (state.inEwZone) {
      ctx.beginPath()
      ctx.arc(vx, vy, 20, 0, Math.PI * 2)
      ctx.fillStyle = 'rgba(166, 94, 0, 0.16)'
      ctx.fill()
      ctx.strokeStyle = palette.warn
      ctx.lineWidth = 1.2
      ctx.stroke()
    }
    ctx.save()
    ctx.translate(vx, vy)
    ctx.rotate(angle)
    ctx.beginPath()
    ctx.arc(0, 0, 9.5, 0, Math.PI * 2)
    ctx.fillStyle = state.blocked ? (selected === 1 ? palette.danger : palette.warn) : palette.ink
    ctx.fill()
    ctx.strokeStyle = palette.white
    ctx.lineWidth = 2
    ctx.stroke()
    ctx.fillStyle = palette.white
    ctx.beginPath()
    ctx.moveTo(4.8, 0)
    ctx.lineTo(-3.6, -3.5)
    ctx.lineTo(-1.8, 0)
    ctx.lineTo(-3.6, 3.5)
    ctx.closePath()
    ctx.fill()
    ctx.restore()

    // 10. Crisp Central Berlin cartographic pill labels (zero overlap with icons!)
    const labels = locale === 'en'
      ? ['Start · Marienkirche', 'Finish · Siegessäule', 'Bridge blocked · HAZ001', 'Flood · HAZ002', 'B03 · Brandenburger Tor']
      : ['Старт · Marienkirche', 'Фініш · Siegessäule', 'Перекриття · HAZ001', 'Підтоплення · HAZ002', 'B03 · Brandenburger Tor']

    drawTag(ctx, startPt, labels[0], palette.ink, uiScale, true, -24)
    drawTag(ctx, endPt, labels[1], palette.ok, uiScale, true, 16)
    if (layers.hazard) {
      drawTag(ctx, hazards.bridge, labels[2], palette.danger, uiScale, false, 24)
      drawTag(ctx, hazards.flood, labels[3], palette.flood, uiScale, false, 28)
    }
    if (layers.ai) {
      drawTag(ctx, hazards.gnss, labels[4], palette.warn, uiScale, false, 48)
    }
  }

  function loop(now) {
    rafId = 0
    const dt = Math.min(0.064, (now - lastTick) / 1000)
    lastTick = now

    if (playing) {
      const cap = routeStopCap[selected]
      const speed = selected === 0 ? 0.06 : 0.05
      progress += dt * speed
      if (selected === 0) {
        if (progress > 1) progress -= 1
      } else if (progress >= cap) {
        progress = cap
        playing = false
      }
      emitTelemetry()
    }

    renderFrame()
    if (inViewport && playing) rafId = requestAnimationFrame(loop)
  }

  function redrawNow() {
    cancelAnimationFrame(rafId)
    rafId = 0
    renderFrame()
    emitTelemetry()
    schedule()
  }

  function onPointerDown(event) {
    if (!pixelW || !scale) return
    const rect = canvas.getBoundingClientRect()
    const ratio = pixelW / rect.width
    const mx = ((event.clientX - rect.left) * ratio - offsetX) / scale
    const my = ((event.clientY - rect.top) * ratio - offsetY) / scale
    progress = Math.min(closestProgressOnPolyline(routeMetrics[selected], mx, my), routeStopCap[selected])
    playing = false
    redrawNow()
  }
  canvas.addEventListener('pointerdown', onPointerDown)

  const resizeObserver = new ResizeObserver(([{ contentRect }]) => {
    const dpr = Math.min(window.devicePixelRatio || 1, 2)
    pixelW = Math.round(contentRect.width * dpr)
    pixelH = Math.round(contentRect.height * dpr)
    if (!pixelW || !pixelH) return
    canvas.width = backdrop.width = pixelW
    canvas.height = backdrop.height = pixelH
    scale = Math.min(pixelW / width, pixelH / height)
    uiScale = Math.max(0.92, Math.min(1.32, (12 * dpr) / (12 * scale)))
    offsetX = (pixelW - width * scale) / 2
    offsetY = (pixelH - height * scale) / 2

    paintBackdrop()
    redrawNow()
  })
  resizeObserver.observe(canvas)

  const visibilityObserver = new IntersectionObserver(
    ([entry]) => {
      inViewport = entry.isIntersecting
      if (inViewport && playing) schedule()
      else {
        cancelAnimationFrame(rafId)
        rafId = 0
      }
    },
    { rootMargin: '120px 0px' },
  )
  visibilityObserver.observe(canvas)

  const onReducedMotionChange = (e) => {
    if (e.matches && playing) {
      playing = false
      redrawNow()
    }
  }
  reduceMotion.addEventListener('change', onReducedMotionChange)

  document.fonts?.ready.then(() => {
    if (!disposed && pixelW) redrawNow()
  })

  return {
    selectRoute(index) {
      selected = index
      progress = index === 0 ? gnssProgress : routeStopCap[index]
      playing = false
      redrawNow()
    },
    setProgress(next) {
      progress = Math.max(0, Math.min(routeStopCap[selected], next))
      playing = false
      redrawNow()
    },
    toggleLayer(kind) {
      if (!(kind in layers)) return true
      layers[kind] = !layers[kind]
      redrawNow()
      return layers[kind]
    },
    togglePlay() {
      if (reduceMotion.matches) return false
      if (!playing && progress >= routeStopCap[selected] - 0.01) progress = 0
      playing = !playing
      redrawNow()
      return playing
    },
    dispose() {
      disposed = true
      canvas.removeEventListener('pointerdown', onPointerDown)
      reduceMotion.removeEventListener('change', onReducedMotionChange)
      resizeObserver.disconnect()
      visibilityObserver.disconnect()
      cancelAnimationFrame(rafId)
    },
  }
}
