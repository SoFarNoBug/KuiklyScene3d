#!/usr/bin/env node
/**
 * H5 冒烟：全量重建 → 8080/8083 → Playwright 双 oracle（diag/perf + 中心区 luma）。
 * 绿 ≠ 勾选 device-check-list；产物 → build/h5-smoke/。
 *
 * 用法：
 *   npm install          # 首次
 *   npm run h5-smoke
 *   H5_SMOKE_SKIP_BUILD=1 npm run h5-smoke   # 仅调试用，默认勿跳
 */
import { spawn, spawnSync } from 'node:child_process'
import { createServer } from 'node:http'
import { mkdir, writeFile, rm } from 'node:fs/promises'
import { createReadStream, existsSync, statSync } from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { chromium } from 'playwright'
import { PNG } from 'pngjs'

const __dirname = path.dirname(fileURLToPath(import.meta.url))
const ROOT = path.resolve(__dirname, '..')
const OUT = path.join(ROOT, 'build', 'h5-smoke')
const HOST_DIR = path.join(ROOT, 'h5App/build/kotlin-webpack/js/developmentExecutable')
const HOST_PORT = Number(process.env.H5_HOST_PORT || 8080)
const BUNDLE_PORT = Number(process.env.H5_BUNDLE_PORT || 8083)
const SKIP_BUILD = process.env.H5_SMOKE_SKIP_BUILD === '1'
const LUMA_MIN = Number(process.env.H5_SMOKE_LUMA_MIN || 6)
/** 中心区 luma>16 的像素占比下限（与均值闸二选一，对齐审讯宽松亮度）。 */
const BRIGHT_PCT_MIN = Number(process.env.H5_SMOKE_BRIGHT_PCT || 0.02)
const PAGE_WAIT_MS = Number(process.env.H5_SMOKE_WAIT_MS || 25_000)

const results = []
let failed = false

function log(...args) {
  console.log('[h5-smoke]', ...args)
}

function fail(step, reason, extra = {}) {
  failed = true
  const row = { step, ok: false, reason, ...extra }
  results.push(row)
  console.error('[h5-smoke] FAIL', step, reason)
  return row
}

function pass(step, extra = {}) {
  const row = { step, ok: true, ...extra }
  results.push(row)
  log('PASS', step, extra)
  return row
}

function contentType(filePath) {
  if (filePath.endsWith('.html')) return 'text/html; charset=utf-8'
  if (filePath.endsWith('.js')) return 'application/javascript; charset=utf-8'
  if (filePath.endsWith('.map')) return 'application/json; charset=utf-8'
  if (filePath.endsWith('.wasm')) return 'application/wasm'
  if (filePath.endsWith('.glb')) return 'model/gltf-binary'
  if (filePath.endsWith('.css')) return 'text/css; charset=utf-8'
  if (filePath.endsWith('.png')) return 'image/png'
  if (filePath.endsWith('.jpg') || filePath.endsWith('.jpeg')) return 'image/jpeg'
  return 'application/octet-stream'
}

function freePort(port) {
  const r = spawnSync('bash', ['-lc', `lsof -nP -iTCP:${port} -sTCP:LISTEN -t 2>/dev/null | xargs -r kill -9`], {
    stdio: 'ignore',
  })
  // macOS xargs has no -r; retry without it
  if (process.platform === 'darwin') {
    spawnSync('bash', ['-lc', `pids=$(lsof -nP -iTCP:${port} -sTCP:LISTEN -t 2>/dev/null); [ -n "$pids" ] && kill -9 $pids || true`], {
      stdio: 'ignore',
    })
  }
  void r
}

function startStaticServer(rootDir, port, label) {
  return new Promise((resolve, reject) => {
    const server = createServer((req, res) => {
      const urlPath = decodeURIComponent((req.url || '/').split('?')[0])
      const rel = urlPath === '/' ? '/index.html' : urlPath
      const safeRel = path.normalize(rel).replace(/^(\.\.[/\\])+/, '')
      const filePath = path.join(rootDir, safeRel)
      if (!filePath.startsWith(rootDir)) {
        res.writeHead(403)
        res.end('forbidden')
        return
      }
      if (!existsSync(filePath) || !statSync(filePath).isFile()) {
        res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' })
        res.end(`not found: ${rel}\n`)
        return
      }
      res.writeHead(200, {
        'Content-Type': contentType(filePath),
        'Access-Control-Allow-Origin': '*',
        'Cache-Control': 'no-store',
      })
      createReadStream(filePath).pipe(res)
    })
    server.on('error', (err) => reject(err))
    server.listen(port, '127.0.0.1', () => {
      log(`${label} listening on ${port} → ${rootDir}`)
      resolve({ server, reused: false, port })
    })
  })
}

async function ensureHostServer(rootDir, port) {
  freePort(port)
  await new Promise((r) => setTimeout(r, 300))
  return startStaticServer(rootDir, port, '8080-host')
}

function run(cmd, args, opts = {}) {
  log('run', cmd, args.join(' '))
  const r = spawnSync(cmd, args, {
    cwd: ROOT,
    stdio: 'inherit',
    env: process.env,
    ...opts,
  })
  if (r.status !== 0) {
    throw new Error(`${cmd} ${args.join(' ')} exited ${r.status}`)
  }
}

async function fullRebuild() {
  if (SKIP_BUILD) {
    log('SKIP_BUILD=1 — skip gradle/webpack')
    return
  }
  run('./gradlew', [
    ':scene3dDemo:packLocalJSBundleDebug',
    ':h5App:jsBrowserDevelopmentWebpack',
    '--quiet',
  ])
  run('bash', ['scripts/prepare-h5-serve.sh'])
}

function spawnBundleServer() {
  freePort(BUNDLE_PORT)
  const child = spawn(process.execPath, ['static_server/serve/index.js'], {
    cwd: ROOT,
    env: { ...process.env, H5_BUNDLE_PORT: String(BUNDLE_PORT) },
    stdio: ['ignore', 'pipe', 'pipe'],
  })
  child.stdout.on('data', (d) => process.stdout.write(`[8083] ${d}`))
  child.stderr.on('data', (d) => process.stderr.write(`[8083] ${d}`))
  return child
}

async function waitHttpOk(url, timeoutMs = 60_000) {
  const start = Date.now()
  while (Date.now() - start < timeoutMs) {
    try {
      const res = await fetch(url, { cache: 'no-store' })
      if (res.ok) return
    } catch {
      /* retry */
    }
    await new Promise((r) => setTimeout(r, 400))
  }
  throw new Error(`timeout waiting ${url}`)
}

async function readDiag(page) {
  return page.evaluate(() => {
    const d = window.__scene3dDiag || []
    const wgpu = window.__kmpWgpu || {}
    const draco = window.__kmpDraco || {}
    return {
      diag: d.slice(),
      wgpuReady: !!wgpu.ready,
      wgpuError: wgpu.error || null,
      dracoReady: !!draco.ready,
      dracoError: draco.error || null,
    }
  })
}

async function clearDiag(page) {
  await page.evaluate(() => {
    window.__scene3dDiag = []
  })
}

async function waitForDiag(page, stage, { detailIncludes = null, timeoutMs = PAGE_WAIT_MS } = {}) {
  const start = Date.now()
  while (Date.now() - start < timeoutMs) {
    const snap = await readDiag(page)
    const hit = snap.diag.find(
      (e) =>
        e.stage === stage &&
        (detailIncludes == null ||
          (typeof e.detail === 'string' && e.detail.includes(detailIncludes))),
    )
    if (hit) return { ...snap, hit }
    const fail = snap.diag.find((e) => e.stage === 'model-load-fail')
    if (fail) {
      throw new Error(`model-load-fail before ${stage}: ${JSON.stringify(snap.diag.slice(-5))}`)
    }
    await page.waitForTimeout(400)
  }
  const last = await readDiag(page)
  throw new Error(
    `timeout waiting diag stage=${stage} detailIncludes=${detailIncludes}; last=${JSON.stringify(last.diag.slice(-8))}`,
  )
}

async function waitPerfDraws(page, minDraws, timeoutMs = PAGE_WAIT_MS) {
  const start = Date.now()
  let lastText = ''
  while (Date.now() - start < timeoutMs) {
    lastText = await page.locator('body').innerText().catch(() => '')
    const m = lastText.match(/draws=(\d+)/)
    if (m && Number(m[1]) >= minDraws) {
      const tris = lastText.match(/tris=(\d+)/)
      return { draws: Number(m[1]), tris: tris ? Number(tris[1]) : null, text: lastText }
    }
    await page.waitForTimeout(500)
  }
  throw new Error(`timeout waiting draws>=${minDraws}; hud=${lastText.slice(0, 200)}`)
}

function lumaStatsCenter(pngBuf, crop = 0.5) {
  const png = PNG.sync.read(pngBuf)
  const { width, height, data } = png
  const x0 = Math.floor(width * (0.5 - crop / 2))
  const y0 = Math.floor(height * (0.5 - crop / 2))
  const x1 = Math.floor(width * (0.5 + crop / 2))
  const y1 = Math.floor(height * (0.5 + crop / 2))
  let sum = 0
  let n = 0
  let bright = 0
  for (let y = y0; y < y1; y++) {
    for (let x = x0; x < x1; x++) {
      const i = (width * y + x) << 2
      const r = data[i]
      const g = data[i + 1]
      const b = data[i + 2]
      const luma = 0.2126 * r + 0.7152 * g + 0.0722 * b
      sum += luma
      n++
      if (luma > 16) bright++
    }
  }
  return {
    mean: n ? sum / n : 0,
    brightPct: n ? bright / n : 0,
  }
}

function brightnessOk(stats, lumaMin = LUMA_MIN, brightPctMin = BRIGHT_PCT_MIN) {
  return stats.mean >= lumaMin || stats.brightPct >= brightPctMin
}

async function canvasLuma(page, shotName) {
  const canvas = page.locator('canvas').first()
  await canvas.waitFor({ state: 'visible', timeout: 15_000 })
  // 等几帧再截：大模刚 load-ok 时可能还是清屏色
  await page.waitForTimeout(1200)
  const buf = await canvas.screenshot({ type: 'png' })
  await writeFile(path.join(OUT, shotName), buf)
  const stats = lumaStatsCenter(buf)
  return { ...stats, shot: shotName }
}

async function assertPage(page, {
  name,
  url,
  minDraws,
  minTris = null,
  requireModelOk = false,
  modelDetailIncludes = null,
  requireDraco = false,
  clickText = null,
  minLuma = null,
  minBrightPct = null,
}) {
  const lumaFloor = minLuma != null ? Number(minLuma) : LUMA_MIN
  const brightFloor = minBrightPct != null ? Number(minBrightPct) : BRIGHT_PCT_MIN
  log('→', name, url || clickText || '')
  if (url) {
    await clearDiag(page)
    await page.goto(url, { waitUntil: 'domcontentloaded', timeout: 60_000 })
  }

  const readyStart = Date.now()
  while (Date.now() - readyStart < PAGE_WAIT_MS) {
    const snap = await readDiag(page)
    if (snap.wgpuReady) break
    if (snap.wgpuError) throw new Error(`wgpu error: ${snap.wgpuError}`)
    await page.waitForTimeout(300)
  }
  let snap = await readDiag(page)
  if (!snap.wgpuReady) throw new Error(`wgpu not ready: ${snap.wgpuError}`)

  if (requireDraco) {
    const t0 = Date.now()
    while (Date.now() - t0 < PAGE_WAIT_MS) {
      snap = await readDiag(page)
      if (snap.dracoReady) break
      if (snap.dracoError) throw new Error(`draco error: ${snap.dracoError}`)
      await page.waitForTimeout(300)
    }
    if (!snap.dracoReady) throw new Error(`draco not ready: ${snap.dracoError}`)
  }

  if (clickText) {
    await clearDiag(page)
    await page.getByText(clickText, { exact: true }).first().click({ timeout: 10_000 })
  }

  if (requireModelOk) {
    await waitForDiag(page, 'model-load-ok', {
      detailIncludes: modelDetailIncludes,
    })
  }

  const failStages = (await readDiag(page)).diag.filter((e) => e.stage === 'model-load-fail')
  const bodyText = await page.locator('body').innerText().catch(() => '')
  if (/CREATE_FAILED|MODEL_LOAD_FAILED|ERR:/.test(bodyText)) {
    throw new Error(`error text on page: ${bodyText.slice(0, 240)}`)
  }
  if (failStages.length) {
    throw new Error(`diag fail: ${JSON.stringify(failStages)}`)
  }

  const perf = await waitPerfDraws(page, minDraws)
  if (minTris != null && (perf.tris == null || perf.tris < minTris)) {
    throw new Error(`tris ${perf.tris} < ${minTris}`)
  }
  const { mean, brightPct, shot } = await canvasLuma(page, `${name}.png`)
  if (!brightnessOk({ mean, brightPct }, lumaFloor, brightFloor)) {
    throw new Error(
      `brightness fail mean=${mean.toFixed(2)} brightPct=${(brightPct * 100).toFixed(2)}% ` +
        `(need mean>=${lumaFloor} or brightPct>=${(brightFloor * 100).toFixed(1)}%; shot=${shot})`,
    )
  }

  snap = await readDiag(page)
  const texDiag = await page.evaluate(() => window.__scene3dTexDiag || [])
  if (texDiag.length) {
    log('texDiag', name, JSON.stringify(texDiag))
  }
  pass(name, {
    draws: perf.draws,
    tris: perf.tris,
    luma: Number(mean.toFixed(2)),
    brightPct: Number((brightPct * 100).toFixed(2)),
    wgpuReady: snap.wgpuReady,
    dracoReady: snap.dracoReady,
    texDiag,
    shot,
  })
}

async function main() {
  await rm(OUT, { recursive: true, force: true })
  await mkdir(OUT, { recursive: true })

  let hostHandle = null
  let bundleChild = null
  let browser = null

  try {
    await fullRebuild()
    if (!existsSync(path.join(HOST_DIR, 'index.html'))) {
      throw new Error(`missing host index: ${HOST_DIR}`)
    }

    hostHandle = await ensureHostServer(HOST_DIR, HOST_PORT)
    bundleChild = spawnBundleServer()
    await waitHttpOk(`http://127.0.0.1:${BUNDLE_PORT}/nativevue2.js`)
    await waitHttpOk(`http://127.0.0.1:${HOST_PORT}/index.html`)
    await waitHttpOk(`http://127.0.0.1:${HOST_PORT}/assets/models/SittingBox.glb`)
    await waitHttpOk(`http://127.0.0.1:${HOST_PORT}/kmp-wgpu-native/kmp_wgpu_native_bg.wasm`)

    // Prefer system Chrome (no playwright browser download). Fallback: bundled Chromium.
    const launchArgs = {
      headless: true,
      args: [
        '--enable-unsafe-webgpu',
        '--enable-features=Vulkan,UseSkiaRenderer',
        '--ignore-gpu-blocklist',
      ],
    }
    try {
      browser = await chromium.launch({ ...launchArgs, channel: 'chrome' })
      log('browser: system chrome')
    } catch (e) {
      log('system chrome unavailable, trying bundled chromium:', e.message)
      browser = await chromium.launch(launchArgs)
      log('browser: bundled chromium')
    }
    const context = await browser.newContext({
      viewport: { width: 390, height: 844 },
      deviceScaleFactor: 2,
    })
    const page = await context.newPage()
    page.on('pageerror', (err) => log('pageerror', err.message))
    let consoleErrors = 0
    page.on('console', (msg) => {
      if (msg.type() !== 'error') return
      consoleErrors++
      if (consoleErrors <= 8) log('console.error', msg.text())
      else if (consoleErrors === 9) log('console.error (further errors suppressed)')
    })

    const base = `http://127.0.0.1:${HOST_PORT}`

    try {
      await assertPage(page, {
        name: 'home',
        url: `${base}/?page_name=home`,
        minDraws: 1,
      })
    } catch (e) {
      fail('home', String(e.message || e))
    }

    try {
      await assertPage(page, {
        name: 'models-SittingBox',
        url: `${base}/?page_name=models`,
        minDraws: 1,
        minTris: 100,
        requireModelOk: true,
        modelDetailIncludes: 'SittingBox.glb',
        // 资产 baseColor≈0.06 + morph 未上 GPU；轮廓可见即可（门禁文案「可偏暗」）。
        minLuma: 4,
      })
    } catch (e) {
      fail('models-SittingBox', String(e.message || e))
    }

    try {
      await assertPage(page, {
        name: 'models-LittlestTokyo',
        clickText: 'LittlestTokyo',
        minDraws: 10,
        minTris: 10_000,
        requireModelOk: true,
        modelDetailIncludes: 'LittlestTokyo.glb',
        requireDraco: true,
        // 剪影期 mean≈3–8 仍过全局 LUMA_MIN=6；Tokyo 彩模单独抬闸
        minLuma: 35,
      })
    } catch (e) {
      fail('models-LittlestTokyo', String(e.message || e))
    }

    try {
      await assertPage(page, {
        name: 'lights',
        url: `${base}/?page_name=lights`,
        minDraws: 1,
      })
    } catch (e) {
      fail('lights', String(e.message || e))
    }

    const summary = {
      ok: !failed,
      at: new Date().toISOString(),
      lumaMin: LUMA_MIN,
      skipBuild: SKIP_BUILD,
      results,
    }
    await writeFile(path.join(OUT, 'summary.json'), JSON.stringify(summary, null, 2))
    log('wrote', path.join(OUT, 'summary.json'))

    if (failed) {
      console.error('[h5-smoke] FAILED')
      process.exitCode = 1
    } else {
      log('ALL PASS')
    }
  } catch (e) {
    console.error('[h5-smoke] fatal', e)
    await writeFile(
      path.join(OUT, 'summary.json'),
      JSON.stringify({ ok: false, fatal: String(e.message || e), results }, null, 2),
    ).catch(() => {})
    process.exitCode = 1
  } finally {
    if (browser) await browser.close().catch(() => {})
    if (bundleChild && !bundleChild.killed) {
      bundleChild.kill('SIGTERM')
    }
    if (hostHandle?.server) {
      await new Promise((r) => hostHandle.server.close(r))
    }
  }
}

main()
