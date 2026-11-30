// Mocked API for the live-board checks (odd/tasks/cocina-tiempo-real.md, T2/T3), shared by
// scripts/tablero-en-vivo.mjs and scripts/alertas-sonido.mjs. No backend, no user, nothing on disk.
//
// A real HTTP server answers /api, so GET /api/pedidos/eventos is a real long-lived text/event-stream
// (a Playwright route can only answer a whole body at once, which ends the stream). The production
// build is served by `vite preview` started here, with /api proxied to this server (same origin, as
// in the deploy). Needs `npm run build` first.
import { createServer } from 'node:http'
import { fileURLToPath } from 'node:url'
import { preview } from 'vite'

const hoy = (d = new Date()) => {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

/** Local date "yyyy-MM-dd", "HH:mm" and "yyyy-MM-ddTHH:mm:ss" of now + `minutos` (the backend speaks the shop's local time). */
export function horaLocal(minutos) {
  const d = new Date(Date.now() + minutos * 60_000)
  const hh = String(d.getHours()).padStart(2, '0')
  const mm = String(d.getMinutes()).padStart(2, '0')
  return { fecha: hoy(d), hora: `${hh}:${mm}`, instante: `${hoy(d)}T${hh}:${mm}:${String(d.getSeconds()).padStart(2, '0')}` }
}

export function pedido(id, estado, { retiraA = '23:30', fecha = hoy(), creadoEn = `${fecha}T00:01:00`, nombre = `Cliente ${id}` } = {}) {
  return {
    id, numero: id, fecha, canal: 'MANUAL', retiraA, mostrador: retiraA === null, horaPedido: '20:00', nombre,
    telefono: null, estado, pago: 'SIN_PAGAR', medioPago: null, usarCombos: false, total: 1200000,
    totalPorUnidad: 1200000, ahorro: 0, combos: [], cantidadEmpanadas: 12, horno: 12, fritas: 0,
    lineas: [{ productoId: 1, nombre: 'Carne', nombreCorto: 'Carne', horno: 12, frita: 0, precioUnidad: 100000 }],
    avisosStock: [], impresoEn: estado === 'TOMADO' ? null : `${fecha}T20:01:00`, cobradoEn: null,
    retiradoEn: null, canceladoEn: null, creadoEn,
  }
}

/**
 * Starts the mock API and `vite preview`. `estado.pedidos` is what GET /api/pedidos answers;
 * `estado.caido` makes new streams answer 503 (the stream is down, the polling takes over).
 * `alModificar(req, res, pathname)` may answer a POST/PUT itself (return true); otherwise every
 * change answers the order as Para retirar.
 */
export async function arrancar({ pedidos = [], alModificar } = {}) {
  const estado = {
    pedidos,
    caido: false,
    /** Every request: { metodo, ruta, t, origen, clave } */
    llamadas: [],
    /** Open streams (responses). */
    streams: new Set(),
    /** How many streams were ever opened. */
    abiertos: 0,
  }

  const api = createServer((req, res) => {
    const { pathname } = new URL(req.url, 'http://x')
    estado.llamadas.push({ metodo: req.method, ruta: pathname, t: Date.now(), origen: req.headers['x-origen'] ?? null, clave: req.headers['idempotency-key'] ?? null })
    const json = (cuerpo, status = 200) => {
      res.writeHead(status, { 'content-type': 'application/json' })
      res.end(JSON.stringify(cuerpo))
    }

    if (pathname === '/api/pedidos/eventos') {
      if (estado.caido) {
        res.writeHead(503, { 'content-type': 'application/problem+json' })
        return res.end('{"status":503}')
      }
      res.writeHead(200, { 'content-type': 'text/event-stream', 'cache-control': 'no-store', 'x-accel-buffering': 'no' })
      res.write(':conectado\nretry:3000\n\n')
      estado.abiertos++
      estado.streams.add(res)
      req.on('close', () => estado.streams.delete(res))
      return
    }
    if (pathname === '/api/auth/csrf') return json({ token: 't', headerName: 'X-XSRF-TOKEN', parameterName: '_csrf' })
    if (pathname === '/api/auth/logout') {
      res.writeHead(204)
      return res.end()
    }
    if (pathname === '/api/me') return json({ nombre: 'Prueba En Vivo', email: 'prueba@example.com', rol: 'DUENIO' })
    if (req.method !== 'GET') {
      if (alModificar?.(req, res, pathname)) return
      const id = Number(pathname.split('/')[3])
      const p = estado.pedidos.find((x) => x.id === id) ?? pedido(id, 'EN_PREPARACION')
      return json({ ...p, estado: 'PARA_RETIRAR' })
    }
    if (pathname === '/api/pedidos') return json(estado.pedidos)
    return json([])
  })
  await new Promise((listo) => api.listen(0, '127.0.0.1', listo))
  const destino = `http://127.0.0.1:${api.address().port}`

  const web = await preview({
    root: fileURLToPath(new URL('../..', import.meta.url)),
    logLevel: 'warn',
    preview: { port: 4190, strictPort: false, host: '127.0.0.1', proxy: { '/api': { target: destino, changeOrigin: true } } },
  })
  const url = web.resolvedUrls.local[0].replace(/\/$/, '')

  return {
    url,
    estado,
    /** Sends one `event:pedido` frame to every open stream. */
    emitir(evento) {
      const marco = `event:pedido\ndata:${JSON.stringify(evento)}\n\n`
      for (const res of estado.streams) res.write(marco)
    },
    /** Ends every open stream (the deploy cutting it). */
    cortar() {
      for (const res of estado.streams) res.end()
      estado.streams.clear()
    },
    contar(ruta, desde = 0, metodo = 'GET') {
      return estado.llamadas.filter((l) => l.ruta === ruta && l.metodo === metodo && l.t >= desde).length
    },
    async cerrar() {
      for (const res of estado.streams) res.end()
      await web.close()
      api.closeAllConnections()
      await new Promise((listo) => api.close(listo))
    },
  }
}

export function revisor() {
  let fallas = 0
  return {
    revisar(condicion, texto) {
      console.log(`${condicion ? 'ok  ' : 'FALLA'} ${texto}`)
      if (!condicion) fallas++
    },
    get fallas() {
      return fallas
    },
  }
}

export const esperar = (ms) => new Promise((listo) => setTimeout(listo, ms))

/** Polls `condicion` until true or `ms` passed; returns the last value. */
export async function hasta(condicion, ms = 5_000) {
  const fin = Date.now() + ms
  while (Date.now() < fin) {
    if (condicion()) return true
    await esperar(100)
  }
  return condicion()
}
