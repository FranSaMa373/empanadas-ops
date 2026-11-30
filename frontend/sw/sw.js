// Service worker of the app shell (S4, S6). Built by the `serviceWorker` plugin in vite.config.ts,
// which fills ARCHIVOS with the build's files and VERSION with a hash of them.
//
// - It keeps index.html and the built assets, so the app opens without connection.
// - It NEVER touches /api (or /actuator): the data and its saved copy belong to the query cache.
// - Pages go to the network first and fall back to the saved index.html only when offline, so a
//   new deploy is picked up on the next reload; assets are hashed, so cache first is safe.
// - A new version takes over at once (skipWaiting + clients.claim) and drops the old cache.
// - Not installable: there is no web manifest.

const VERSION = '__VERSION__'
const ARCHIVOS = /* ARCHIVOS */ []
const PREFIJO = 'empanadas-shell-'
const CACHE = PREFIJO + VERSION
const INDICE = '/index.html'

self.addEventListener('install', (evento) => {
  evento.waitUntil(
    caches
      .open(CACHE)
      // 'reload': straight from the server, never an older copy from the HTTP cache.
      .then((cache) => cache.addAll([INDICE, ...ARCHIVOS].map((url) => new Request(url, { cache: 'reload' }))))
      .then(() => self.skipWaiting()),
  )
})

self.addEventListener('activate', (evento) => {
  evento.waitUntil(
    caches
      .keys()
      .then((nombres) => Promise.all(nombres.filter((n) => n.startsWith(PREFIJO) && n !== CACHE).map((n) => caches.delete(n))))
      .then(() => self.clients.claim()),
  )
})

self.addEventListener('fetch', (evento) => {
  const pedido = evento.request
  if (pedido.method !== 'GET') return
  const url = new URL(pedido.url)
  if (url.origin !== self.location.origin) return
  if (url.pathname.startsWith('/api/') || url.pathname.startsWith('/actuator/')) return

  if (pedido.mode === 'navigate') {
    // Network first: online always the current deploy; offline the saved shell (SPA routes).
    evento.respondWith(fetch(pedido).catch(() => caches.match(INDICE, { cacheName: CACHE }).then((r) => r ?? Response.error())))
    return
  }

  if (ARCHIVOS.includes(url.pathname)) {
    evento.respondWith(caches.match(url.pathname, { cacheName: CACHE }).then((guardada) => guardada ?? fetch(pedido)))
  }
})
