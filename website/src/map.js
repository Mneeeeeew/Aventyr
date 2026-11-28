import data from './map-data.json'

const { width, height, groups, water = [], routes, hazards, landmarks } = data
const startPt = routes[0][0]
const endPt = routes[0].at(-1)

const palette = {
  bg: '#eef2f0',
  water: '#c5dbe7',
  waterEdge: '#9fc0d3',
  minor: '#dde4e0',
  local: '#c5d1cb',
  majorCase: '#93a69c',
  major: '#ffffff',
  ok: '#0d6e42',
  warn: '#a65e00',
  danger: '#b83227',
  flood: '#1463a0',
  floodFill: 'rgba(20, 99, 160, 0.14)',
  floodHatch: 'rgba(20, 99, 160, 0.34)',
  ewFill: 'rgba(166, 94, 0, 0.09)',
  ewStroke: 'rgba(166, 94, 0, 0.65)',
  inactive: '#83948b',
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

const roadPaths = {
  minor: buildPath(groups.minor || []),
  local: buildPath(groups.local || []),
  major: buildPath(groups.major || []),
}
const waterPath = buildPath(water)
const routePaths = routes.map((r) => buildPath([r]))
const routeMetrics = routes.map(measurePolyline)

const [fx, fy] = hazards.flood
const floodPoly = new Path2D()
floodPoly.moveTo(fx - 30, fy - 22)
floodPoly.bezierCurveTo(fx - 12, fy - 32, fx + 12, fy - 24, fx + 28, fy - 10)
floodPoly.bezierCurveTo(fx + 38, fy + 4, fx + 28, fy + 22, fx + 10, fy + 26)
floodPoly.bezierCurveTo(fx - 10, fy + 30, fx - 34, fy + 16, fx - 36, fy - 4)
floodPoly.closePath()

const floodHatch = new Path2D()
for (let i = -72; i <= 46; i += 7) {
  floodHatch.moveTo(fx + i, fy - 38)
  floodHatch.lineTo(fx + i + 58, fy + 38)
}

const routeStopCap = [
  1,
  Math.max(0.12, closestProgressOnPolyline(routeMetrics[1], hazards.bridge[0], hazards.bridge[1]) - 0.045),
  Math.max(0.14, closestProgressOnPolyline(routeMetrics[2], hazards.flood[0], hazards.flood[1]) - 0.045),
]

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

function renderStaticBackdrop(ctx) {
  ctx.fillStyle = palette.bg
  ctx.fillRect(0, 0, width, height)

  // Spree River & Landwehr / Spree canals
  if (water.length) {
    ctx.strokeStyle = palette.waterEdge
    ctx.lineWidth = 9.5
    ctx.stroke(waterPath)
    ctx.strokeStyle = palette.water
    ctx.lineWidth = 7.5
    ctx.stroke(waterPath)
  }

  ctx.strokeStyle = palette.minor
  ctx.lineWidth = 0.8
  ctx.stroke(roadPaths.minor)

  ctx.strokeStyle = palette.local
  ctx.lineWidth = 1.25
  ctx.stroke(roadPaths.local)

  ctx.strokeStyle = palette.majorCase
  ctx.lineWidth = 4.2
  ctx.stroke(roadPaths.major)

  ctx.strokeStyle = palette.major
  ctx.lineWidth = 2.4
  ctx.stroke(roadPaths.major)
}

export function createRouteMap(canvas, { locale, initialRoute = 0, initialProgress = 0.65, onTelemetry }) {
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

  let pixelW = 0
  let pixelH = 0
  let scale = 1
  let offsetX = 0
  let offsetY = 0
  let uiScale = 1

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
    const inEwZone = selected === 0 && distToEw < 64
    const gnssAcc = inEwZone ? Math.round(15 + 55 * Math.max(0, 1 - distToEw / 64)) : 5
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
    ctx.arc(gx, gy, 54, 0, Math.PI * 2)
    ctx.fillStyle = palette.ewFill
    ctx.fill()
    ctx.setLineDash([4, 4])
    ctx.strokeStyle = palette.ewStroke
    ctx.lineWidth = state.inEwZone ? 1.8 : 1.1
    ctx.stroke()
    ctx.setLineDash([])

    // 2. Flood polygon on R3 (Muehlendamm HAZ002)
    ctx.fillStyle = palette.floodFill
    ctx.fill(floodPoly)
    ctx.save()
    ctx.clip(floodPoly)
    ctx.strokeStyle = palette.floodHatch
    ctx.lineWidth = 1
    ctx.stroke(floodHatch)
    ctx.restore()
    ctx.strokeStyle = palette.flood
    ctx.lineWidth = selected === 2 ? 1.8 : 1.1
    ctx.stroke(floodPoly)

    // 3. Inactive corridors
    for (let i = 0; i < routes.length; i++) {
      if (i === selected) continue
      ctx.setLineDash([5, 6])
      ctx.strokeStyle = palette.inactive
      ctx.lineWidth = 2
      ctx.stroke(routePaths[i])
      ctx.setLineDash([])
    }

    // 4. Active corridor
    const routeColor = selected === 0 ? palette.ok : selected === 1 ? palette.danger : palette.warn
    ctx.strokeStyle = palette.white
    ctx.lineWidth = 7.4
    ctx.stroke(routePaths[selected])
    ctx.strokeStyle = routeColor
    ctx.lineWidth = 4.2
    ctx.stroke(routePaths[selected])

    // 5. Hazard markers (Cathedral Bridge HAZ001 & Muehlendamm Flood HAZ002)
    const [bx, by] = hazards.bridge
    for (const [[hx, hy], col] of [[[bx, by], palette.danger], [[fx, fy], palette.flood]]) {
      ctx.beginPath()
      ctx.arc(hx, hy, 7, 0, Math.PI * 2)
      ctx.fillStyle = palette.white
      ctx.fill()
      ctx.strokeStyle = col
      ctx.lineWidth = 2
      ctx.stroke()
      ctx.beginPath()
      ctx.moveTo(hx - 2.6, hy - 2.6); ctx.lineTo(hx + 2.6, hy + 2.6)
      ctx.moveTo(hx + 2.6, hy - 2.6); ctx.lineTo(hx - 2.6, hy + 2.6)
      ctx.lineWidth = 1.6
      ctx.stroke()
    }

    // 6. Validated Berlin Package Landmarks
    for (const lm of landmarks) {
      const isTarget = selected === 0 && state.landmarkLocked && lm.id === state.nearest.id
      ctx.beginPath()
      ctx.arc(lm.p[0], lm.p[1], isTarget ? 5.2 : 4, 0, Math.PI * 2)
      ctx.fillStyle = isTarget ? palette.ok : lm.degraded ? palette.warn : palette.ink
      ctx.fill()
      ctx.strokeStyle = palette.white
      ctx.lineWidth = 1.8
      ctx.stroke()
      if (isTarget) {
        ctx.save()
        ctx.setLineDash([3, 3])
        ctx.strokeStyle = state.inEwZone ? palette.warn : palette.ok
        ctx.lineWidth = 1.5
        ctx.beginPath()
        ctx.moveTo(state.pos.x, state.pos.y)
        ctx.lineTo(lm.p[0], lm.p[1])
        ctx.stroke()
        ctx.restore()
      }
    }

    // 7. Start (Marienkirche) & Destination (Siegessaeule)
    for (const [pt, col] of [[startPt, palette.ink], [endPt, palette.ok]]) {
      ctx.beginPath()
      ctx.arc(pt[0], pt[1], 7, 0, Math.PI * 2)
      ctx.fillStyle = palette.white
      ctx.fill()
      ctx.strokeStyle = col
      ctx.lineWidth = 2.6
      ctx.stroke()
    }

    // 8. Crew vehicle indicator
    const { x: vx, y: vy, angle } = state.pos
    if (state.inEwZone) {
      ctx.beginPath()
      ctx.arc(vx, vy, 20, 0, Math.PI * 2)
      ctx.fillStyle = 'rgba(166, 94, 0, 0.14)'
      ctx.fill()
      ctx.strokeStyle = palette.warn
      ctx.lineWidth = 1.1
      ctx.stroke()
    }
    ctx.save()
    ctx.translate(vx, vy)
    ctx.rotate(angle)
    ctx.beginPath()
    ctx.arc(0, 0, 9.5, 0, Math.PI * 2)
    ctx.fillStyle = palette.ink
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

    // 9. Crisp Central Berlin cartographic labels
    const labels = locale === 'en'
      ? ['Start · Marienkirche', 'Siegessäule', 'Bridge blocked · HAZ001', 'Flood · HAZ002', 'B03 · Brandenburger Tor']
      : ['Старт · Marienkirche', 'Siegessäule', 'Перекриття · HAZ001', 'Підтоплення · HAZ002', 'B03 · Brandenburger Tor']

    drawTag(ctx, startPt, labels[0], palette.ink, uiScale, false, -26)
    drawTag(ctx, endPt, labels[1], palette.ok, uiScale, true, 24)
    drawTag(ctx, hazards.bridge, labels[2], palette.danger, uiScale, false, 24)
    drawTag(ctx, hazards.flood, labels[3], palette.flood, uiScale, false, 26)
    drawTag(ctx, hazards.gnss, labels[4], palette.warn, uiScale, false, -28)
  }

  function loop(now) {
    rafId = 0
    const dt = Math.min(0.064, (now - lastTick) / 1000)
    lastTick = now

    if (playing) {
      const cap = routeStopCap[selected]
      const speed = selected === 0 ? 0.06 : 0.09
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

    baseCtx.setTransform(1, 0, 0, 1, 0, 0)
    baseCtx.fillStyle = palette.bg
    baseCtx.fillRect(0, 0, pixelW, pixelH)
    baseCtx.setTransform(scale, 0, 0, scale, offsetX, offsetY)
    baseCtx.lineCap = 'round'
    baseCtx.lineJoin = 'round'
    renderStaticBackdrop(baseCtx)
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
    if (pixelW) redrawNow()
  })

  return {
    selectRoute(index) {
      selected = index
      progress = index === 0 ? 0.65 : routeStopCap[index]
      playing = false
      redrawNow()
    },
    setProgress(next) {
      progress = Math.max(0, Math.min(routeStopCap[selected], next))
      playing = false
      redrawNow()
    },
    togglePlay() {
      if (reduceMotion.matches) return false
      if (!playing && progress >= routeStopCap[selected] - 0.01) progress = 0
      playing = !playing
      redrawNow()
      return playing
    },
    dispose() {
      canvas.removeEventListener('pointerdown', onPointerDown)
      reduceMotion.removeEventListener('change', onReducedMotionChange)
      resizeObserver.disconnect()
      visibilityObserver.disconnect()
      cancelAnimationFrame(rafId)
    },
  }
}
