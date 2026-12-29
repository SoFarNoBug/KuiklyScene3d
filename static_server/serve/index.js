/**
 * H5 业务 JS 静态服：8083 提供 packLocalJSBundle* 产出的 nativevue2.js。
 * 用法：node static_server/serve/index.js
 */
const http = require('http')
const fs = require('fs')
const path = require('path')

const PORT = Number(process.env.H5_BUNDLE_PORT || 8083)
const REPO_ROOT = path.join(__dirname, '..', '..')

const CANDIDATE_DIRS = [
  process.env.H5_BUNDLE_DIR,
  'scene3dDemo/build/dist/js/developmentExecutable',
  'scene3dDemo/build/kotlin-webpack/js/developmentExecutable',
  'scene3dDemo/build/dist/js/productionExecutable',
  'scene3dDemo/build/outputs/kuikly/js/debug/local',
  'scene3dDemo/build/outputs/kuikly/js/release/local',
].filter(Boolean)

function resolveBundleDir() {
  for (const rel of CANDIDATE_DIRS) {
    const abs = path.isAbsolute(rel) ? rel : path.join(REPO_ROOT, rel)
    const js = path.join(abs, 'nativevue2.js')
    if (fs.existsSync(js) && fs.statSync(js).size > 100_000) {
      return abs
    }
  }
  return null
}

function contentType(filePath) {
  if (filePath.endsWith('.js')) return 'application/javascript; charset=utf-8'
  if (filePath.endsWith('.map')) return 'application/json; charset=utf-8'
  if (filePath.endsWith('.wasm')) return 'application/wasm'
  return 'application/octet-stream'
}

const bundleDir = resolveBundleDir()
console.log(bundleDir
  ? `[8083] serving ${bundleDir}`
  : '[8083] nativevue2.js not found yet — pack first')

const server = http.createServer((req, res) => {
  if (!bundleDir) {
    res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' })
    res.end(
      'nativevue2.js not found. Run:\n' +
        '  ./gradlew :scene3dDemo:packLocalJSBundleDebug\n' +
        'then restart this server.\n',
    )
    return
  }

  const urlPath = decodeURIComponent((req.url || '/').split('?')[0])
  const rel = urlPath === '/' ? '/nativevue2.js' : urlPath
  const safeRel = path.normalize(rel).replace(/^(\.\.[/\\])+/, '')
  const filePath = path.join(bundleDir, safeRel)

  if (!filePath.startsWith(bundleDir)) {
    res.writeHead(403)
    res.end('forbidden')
    return
  }

  fs.readFile(filePath, (err, data) => {
    if (err) {
      res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' })
      res.end(`not found: ${rel}\nroot=${bundleDir}\n`)
      return
    }
    res.writeHead(200, {
      'Content-Type': contentType(filePath),
      'Access-Control-Allow-Origin': '*',
      'Cache-Control': 'no-store',
    })
    res.end(data)
  })
})

server.listen(PORT, '127.0.0.1', () => {
  console.log(`[8083] http://127.0.0.1:${PORT}/nativevue2.js`)
})
