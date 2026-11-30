// Live board check (odd/tasks/cocina-tiempo-real.md, T2: S2), against the production build with a
// mocked API and a real mocked event stream (scripts/en-vivo/servidor.mjs):
//
//   npm run build && node scripts/tablero-en-vivo.mjs
//
// Checks: one stream while logged in; an event refetches the orders and the print queue, a burst
// only once; order changes carry this tab's X-Origen; a cut stream reconnects and refetches; the
// polling is slow while the stream is up and back to 10 s while it is down; offline and logout close
// the stream, online opens it again. Takes about a minute. Exit code 1 on a failure.
import { chromium } from '@playwright/test'
import { arrancar, esperar, hasta, pedido, revisor } from './en-vivo/servidor.mjs'

const cuenta = revisor()
const { revisar } = cuenta
const mock = await arrancar({ pedidos: [pedido(41, 'EN_PREPARACION'), pedido(42, 'PARA_RETIRAR')] })
const navegador = await chromium.launch()
try {
  const contexto = await navegador.newContext({ viewport: { width: 1366, height: 768 }, serviceWorkers: 'allow' })
  const pagina = await contexto.newPage()
  const errores = []
  pagina.on('pageerror', (e) => { errores.push(e.message); if (process.env.DEPURAR) console.log('PAGEERROR', e.stack) })
  const tarjeta = pagina.locator('article[data-pedido="41"]')

  // 1. Logged in: one stream.
  await pagina.goto(`${mock.url}/pedidos`)
  await tarjeta.waitFor({ timeout: 15_000 })
  revisar(await hasta(() => mock.estado.streams.size === 1), `one stream open (${mock.estado.streams.size})`)
  await esperar(1_000)

  // 2. An event from another tab refetches the orders and the print queue; a burst refetches once.
  let desde = Date.now()
  mock.emitir({ tipo: 'TOMADO', pedidoId: 43, numeroDelDia: 43, estado: 'TOMADO', origen: 'otra-pestania' })
  revisar(await hasta(() => mock.contar('/api/pedidos', desde) >= 1, 2_000), 'event: /api/pedidos refetched within 2 s')
  revisar(mock.contar('/api/pedidos/cola-impresion', desde) >= 1, 'event: print queue refetched too')
  await esperar(1_000)
  desde = Date.now()
  for (let i = 0; i < 6; i++) mock.emitir({ tipo: 'ESTADO_CAMBIADO', pedidoId: 41, numeroDelDia: 41, estado: 'PARA_RETIRAR', origen: null })
  await esperar(1_500)
  revisar(mock.contar('/api/pedidos', desde) === 1, `burst of 6 events: one refetch (${mock.contar('/api/pedidos', desde)})`)

  // 3. A change to an order carries this tab's id.
  desde = Date.now()
  await tarjeta.locator('button[aria-expanded]').first().click()
  await tarjeta.locator('[data-accion-principal]').click()
  await hasta(() => mock.estado.llamadas.some((l) => l.metodo === 'POST' && l.t >= desde))
  const post = mock.estado.llamadas.find((l) => l.metodo === 'POST' && l.t >= desde)
  const id = await pagina.evaluate(() => sessionStorage.getItem('empanadas-ops:origen'))
  revisar(post?.origen != null && post.origen === id && /^[A-Za-z0-9_-]{1,64}$/.test(id), `POST ${post?.ruta} with X-Origen = this tab (${post?.origen})`)
  const csrf = mock.estado.llamadas.find((l) => l.ruta === '/api/auth/csrf')
  revisar(csrf?.origen == null, 'X-Origen only on order changes')

  // 4. The deploy cuts the stream: the browser reconnects and refetches once.
  await esperar(1_000)
  desde = Date.now()
  const abiertos = mock.estado.abiertos
  mock.cortar()
  revisar(await hasta(() => mock.estado.abiertos > abiertos, 6_000), 'cut stream: reconnected')
  revisar(await hasta(() => mock.contar('/api/pedidos', desde) >= 1, 2_000), 'reconnected: /api/pedidos refetched')

  // 5. Stream up: polling slows to 30 s (instead of 10 s).
  await esperar(500)
  desde = Date.now()
  await esperar(21_000)
  const conStream = mock.contar('/api/pedidos', desde)
  revisar(conStream <= 1, `stream up: ${conStream} poll(s) of /api/pedidos in 21 s`)

  // 6. Offline closes the stream and opens nothing; online opens it again and refetches.
  await contexto.setOffline(true)
  revisar(await hasta(() => mock.estado.streams.size === 0, 3_000), 'offline: stream closed')
  const abiertosOffline = mock.estado.abiertos
  await esperar(4_000)
  revisar(mock.estado.abiertos === abiertosOffline, 'offline: no reconnect attempts')
  desde = Date.now()
  await contexto.setOffline(false)
  revisar(await hasta(() => mock.estado.streams.size === 1, 5_000), 'online again: stream reopened')
  revisar(await hasta(() => mock.contar('/api/pedidos', desde) >= 1, 3_000), 'online again: /api/pedidos refetched')

  // 7. Stream down (503 on reconnect): back to polling every 10 s.
  mock.estado.caido = true
  mock.cortar()
  desde = Date.now()
  await esperar(24_000)
  const sinStream = mock.contar('/api/pedidos', desde)
  revisar(sinStream >= 1 && mock.estado.streams.size === 0, `stream down: ${sinStream} poll(s) of /api/pedidos in 24 s`)
  mock.estado.caido = false

  // 8. Logout closes the stream.
  revisar(await hasta(() => mock.estado.streams.size === 1, 30_000), 'stream back after the server recovers')
  await pagina.getByRole('button', { name: 'Salir' }).first().click()
  await pagina.getByRole('button', { name: /Ingresar|Entrar/ }).first().waitFor({ timeout: 10_000 })
  revisar(await hasta(() => mock.estado.streams.size === 0, 3_000), 'logout: stream closed')
  const abiertosFuera = mock.estado.abiertos
  await esperar(4_000)
  revisar(mock.estado.abiertos === abiertosFuera, 'logged out: no stream')

  revisar(errores.length === 0, `no page errors${errores.length ? `: ${errores.join(' | ')}` : ''}`)
  await contexto.close()
} finally {
  await navegador.close()
  await mock.cerrar()
}

console.log(cuenta.fallas === 0 ? 'Todo bien.' : `${cuenta.fallas} falla(s).`)
process.exit(cuenta.fallas === 0 ? 0 : 1)
