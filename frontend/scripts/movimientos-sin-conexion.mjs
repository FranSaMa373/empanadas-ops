// Offline board moves check (odd/tasks/cocina-tiempo-real.md, T5: S5), against the production build
// with the mocked API of scripts/en-vivo/servidor.mjs, here with real order states and Idempotency-Key
// replays (a repeated key answers the first result without moving the order again):
//
//   npm run build && node scripts/movimientos-sin-conexion.mjs
//
// Checks: offline, a button move and a drag over two columns show on the board at once and are
// queued (key and X-Origen of this tab) with nothing sent; the count shows next to the pill; the
// first print is refused with its message and not queued; a reload offline keeps the queue and the
// board; back online the queue goes in order, a 409 drops that move, reverts the card and says which
// order and why while the later moves still go; an answer lost mid-flush stops, and the next
// reconnect resends that step with the same key (applied once). Exit code 1 on a failure.
import { chromium } from '@playwright/test'
import { arrancar, hasta, pedido, revisor } from './en-vivo/servidor.mjs'

const MENSAJE_IMPRESION = 'Sin conexión: para pasarlo a En preparación hay que imprimir la comanda, y eso necesita conexión. Probá cuando vuelva.'
const MENSAJE_SIN_CONEXION = 'Sin conexión: no se hizo ningún cambio. Probá de nuevo cuando vuelva.'
const COLA = 'empanadas-ops:movimientos-pendientes'

const cuenta = revisor()
const { revisar } = cuenta
const pedidos = [pedido(41, 'EN_PREPARACION'), pedido(42, 'PARA_RETIRAR'), pedido(43, 'TOMADO'), pedido(44, 'EN_PREPARACION')]

/** The backend's state rules for the board moves, and Idempotency-Key replays. */
const respuestas = new Map()
const aplicados = []
const SIGUIENTE = {
  listo: (e) => (e === 'EN_PREPARACION' || e === 'EN_CAMINO' ? 'PARA_RETIRAR' : null),
  retirado: (e) => (e === 'PARA_RETIRAR' ? 'RETIRADO' : null),
  volver: (e) => ({ PARA_RETIRAR: 'EN_PREPARACION', EN_CAMINO: 'EN_PREPARACION', EN_PREPARACION: 'TOMADO' })[e] ?? null,
}
function alModificar(req, res, pathname) {
  const [, , , id, paso] = pathname.split('/')
  const p = pedidos.find((x) => x.id === Number(id))
  if (!p || !SIGUIENTE[paso]) return false
  const clave = req.headers['idempotency-key']
  const responder = ({ status, cuerpo }) => {
    res.writeHead(status, { 'content-type': status === 200 ? 'application/json' : 'application/problem+json' })
    res.end(JSON.stringify(cuerpo))
  }
  if (respuestas.has(clave)) return responder(respuestas.get(clave)), true
  const nuevo = SIGUIENTE[paso](p.estado)
  if (!nuevo) {
    const detalle = paso === 'retirado' ? `Primero pasá el pedido N° ${p.numero} a Para retirar.` : `El pedido N° ${p.numero} no puede hacer eso.`
    return responder({ status: 409, cuerpo: { status: 409, detail: detalle } }), true
  }
  p.estado = nuevo
  aplicados.push(`${id}/${paso}`)
  const respuesta = { status: 200, cuerpo: { ...p } }
  respuestas.set(clave, respuesta)
  return responder(respuesta), true
}

const mock = await arrancar({ pedidos, alModificar })
const posts = (desde = 0) => mock.estado.llamadas.filter((l) => l.metodo === 'POST' && l.t >= desde)
const navegador = await chromium.launch()
try {
  const contexto = await navegador.newContext({ viewport: { width: 1366, height: 768 }, serviceWorkers: 'allow' })
  const pagina = await contexto.newPage()
  const errores = []
  pagina.on('pageerror', (e) => errores.push(e.message))
  const tarjeta = (id) => pagina.locator(`article[data-pedido="${id}"]`)
  const estadoDe = (id) => tarjeta(id).getAttribute('data-estado')
  const porEnviar = pagina.locator('[data-por-enviar]:visible')
  const cola = () => pagina.evaluate((k) => JSON.parse(localStorage.getItem(k) ?? '[]'), COLA)
  async function abrir(id) {
    const boton = tarjeta(id).locator('button[aria-expanded]').first()
    if ((await boton.getAttribute('aria-expanded')) !== 'true') await boton.click()
  }
  async function arrastrar(id, columna) {
    const desde = await tarjeta(id).locator('button[aria-expanded]').first().boundingBox()
    const hasta_ = await pagina.locator(`[data-columna="${columna}"]`).boundingBox()
    await pagina.mouse.move(desde.x + desde.width / 2, desde.y + 10)
    await pagina.mouse.down()
    await pagina.mouse.move(desde.x + desde.width / 2 + 20, desde.y + 20, { steps: 4 })
    await pagina.mouse.move(hasta_.x + hasta_.width / 2, hasta_.y + 120, { steps: 12 })
    await pagina.mouse.up()
  }

  // 1. Online: load the board; the worker and the saved cache are needed for the offline reload.
  await pagina.goto(`${mock.url}/pedidos`)
  await tarjeta(41).waitFor({ timeout: 15_000 })
  await pagina.evaluate(() => navigator.serviceWorker.ready)
  await pagina.waitForFunction(() => navigator.serviceWorker.controller !== null, null, { timeout: 10_000 })
  await pagina.waitForTimeout(1_500)
  const pestania = await pagina.evaluate(() => sessionStorage.getItem('empanadas-ops:origen'))

  // 2. Offline: a button move and a drag over two columns show at once, queued, nothing sent.
  await contexto.setOffline(true)
  await pagina.locator('[data-sin-conexion]:visible').waitFor({ timeout: 5_000 })
  const t0 = Date.now()
  await abrir(41)
  await tarjeta(41).locator('[data-accion-principal]').click()
  await pagina.waitForTimeout(300)
  revisar((await estadoDe(41)) === 'PARA_RETIRAR', `offline "Está listo": #41 shows in Para retirar (${await estadoDe(41)})`)
  await abrir(42)
  await tarjeta(42).locator('[data-accion-principal]').click() // Entregado; someone else moves it back meanwhile
  await arrastrar(44, 'RETIRADO')
  await pagina.waitForTimeout(300)
  revisar((await estadoDe(44)) === 'RETIRADO', `offline drag En preparación → Entregado: #44 shows in Entregado (${await estadoDe(44)})`)
  let enCola = await cola()
  revisar(
    JSON.stringify(enCola.map((m) => [m.pedidoId, m.pasos.map((p) => p.paso)])) === '[[41,["listo"]],[42,["retirado"]],[44,["listo","retirado"]]]',
    `queue in order: ${JSON.stringify(enCola.map((m) => [m.pedidoId, m.pasos.map((p) => p.paso)]))}`,
  )
  const claves = enCola.flatMap((m) => m.pasos.map((p) => p.clave))
  revisar(new Set(claves).size === 4 && claves.every((c) => /^[0-9a-f-]{36}$/.test(c)), 'each queued step has its own Idempotency-Key')
  revisar(enCola.every((m) => m.origen === pestania), `each move carries this tab's X-Origen (${pestania})`)
  revisar(posts(t0).length === 0, `nothing sent offline (${posts(t0).length} POST)`)
  revisar((await porEnviar.textContent())?.trim() === '3 cambios por enviar', `count next to the pill: "${(await porEnviar.textContent())?.trim()}"`)

  // 3. The first print is refused offline with its message, and not queued; other actions stay refused.
  await abrir(43)
  await tarjeta(43).locator('[data-accion-principal]').click()
  await tarjeta(43).getByText(MENSAJE_IMPRESION).waitFor({ timeout: 3_000 })
  await arrastrar(43, 'EN_PREPARACION')
  await pagina.waitForTimeout(300)
  revisar((await pagina.getByText(MENSAJE_IMPRESION).count()) === 2, 'first print refused offline, by button and by drag, with the message')
  revisar((await estadoDe(43)) === 'TOMADO' && (await cola()).length === 3, '#43 stays in Pendiente, not queued')
  await tarjeta(41).getByRole('button', { name: /^Cobrar/ }).click()
  await tarjeta(41).getByRole('button', { name: 'Efectivo' }).click()
  await tarjeta(41).getByText(MENSAJE_SIN_CONEXION).waitFor({ timeout: 3_000 })
  revisar((await cola()).length === 3 && posts(t0).length === 0, 'Cobrar offline still refused, not queued')

  // 4. Reload offline: the queue and the board as it will be.
  await pagina.reload()
  await tarjeta(41).waitFor({ timeout: 10_000 })
  const tras = [await estadoDe(41), await estadoDe(42), await estadoDe(44)]
  revisar(tras.join() === 'PARA_RETIRAR,RETIRADO,RETIRADO' && (await cola()).length === 3, `offline reload keeps the queue and the board (${tras.join()})`)
  revisar((await porEnviar.textContent())?.trim() === '3 cambios por enviar', 'offline reload keeps the count')

  // 5. Meanwhile another device moved #42 back. Back online, with the answer of the last step lost.
  pedidos.find((p) => p.id === 42).estado = 'EN_PREPARACION'
  let cortada = false
  await contexto.route('**/api/pedidos/44/retirado', async (ruta) => {
    if (cortada) return ruta.continue()
    cortada = true
    await ruta.fetch() // the server applies it, the answer never arrives
    return ruta.abort('connectionreset')
  })
  const t1 = Date.now()
  await contexto.setOffline(false)
  await hasta(() => posts(t1).length >= 4, 8_000)
  await pagina.waitForTimeout(1_000)
  const enviados = posts(t1).map((l) => l.ruta.replace('/api/pedidos/', ''))
  revisar(enviados.join() === '41/listo,42/retirado,44/listo,44/retirado', `online: sent in order, one at a time (${enviados.join()})`)
  revisar(posts(t1).every((l) => l.origen === pestania), 'sent with the X-Origen of the tab that made them')
  revisar(JSON.stringify(posts(t1).map((l) => l.clave)) === JSON.stringify(claves), 'sent with the keys queued offline')
  const rechazo = pagina.locator('[data-rechazo-pendiente]')
  await rechazo.waitFor({ timeout: 5_000 })
  const textoRechazo = (await rechazo.textContent())?.trim() ?? ''
  revisar(textoRechazo.includes('N° 42') && textoRechazo.includes('Primero pasá el pedido N° 42 a Para retirar.'), `409: says which order and why ("${textoRechazo}")`)
  await pagina.locator('article[data-pedido="42"][data-estado="EN_PREPARACION"]').waitFor({ timeout: 5_000 }).catch(() => {})
  revisar((await estadoDe(42)) === 'EN_PREPARACION', `409: #42 back to what the server says (${await estadoDe(42)})`)
  revisar((await estadoDe(41)) === 'PARA_RETIRAR' && aplicados.includes('44/listo'), 'moves after the 409 still went')
  enCola = await cola()
  revisar(enCola.length === 1 && enCola[0].pasos.length === 1 && enCola[0].pasos[0].clave === claves[3], `lost answer: that step stays queued (${JSON.stringify(enCola.map((m) => m.pasos.map((p) => p.paso)))})`)
  revisar((await estadoDe(44)) === 'RETIRADO' && (await porEnviar.textContent())?.trim() === '1 cambio por enviar', '#44 still shows in Entregado, "1 cambio por enviar"')

  // 6. Next reconnect: the same step with the same key; the server answers the first result.
  const t2 = Date.now()
  await contexto.setOffline(true)
  await pagina.waitForTimeout(300)
  await contexto.setOffline(false)
  await hasta(() => posts(t2).length >= 1, 8_000)
  await porEnviar.waitFor({ state: 'detached', timeout: 5_000 })
  const reenvio = posts(t2)
  revisar(reenvio.length === 1 && reenvio[0].ruta === '/api/pedidos/44/retirado' && reenvio[0].clave === claves[3], `resent once with the same Idempotency-Key (${reenvio.map((l) => `${l.ruta} ${l.clave}`).join()})`)
  revisar(aplicados.filter((a) => a === '44/retirado').length === 1, `applied once on the server (${aplicados.join()})`)
  revisar((await cola()).length === 0 && (await estadoDe(44)) === 'RETIRADO', 'queue empty, #44 in Entregado')

  // 7. Logout warns while moves are queued and drops the queue.
  await contexto.setOffline(true)
  await abrir(41)
  await tarjeta(41).locator('[data-accion-principal]').click() // Entregado, queued
  await contexto.route('**/api/pedidos/41/retirado', (ruta) => ruta.abort('connectionreset'))
  await contexto.setOffline(false)
  await pagina.waitForTimeout(1_000)
  revisar((await cola()).length === 1, 'a send that fails keeps the move queued')
  let aviso = ''
  pagina.once('dialog', (d) => { aviso = d.message(); void d.dismiss() })
  await pagina.getByRole('button', { name: 'Salir' }).first().click()
  revisar(aviso.includes('1 cambio de estado sin enviar') && (await cola()).length === 1, `logout warns first ("${aviso}"); declined keeps it`)
  pagina.once('dialog', (d) => void d.accept())
  await pagina.getByRole('button', { name: 'Salir' }).first().click()
  await pagina.getByRole('button', { name: /Ingresar|Entrar/ }).first().waitFor({ timeout: 10_000 })
  revisar((await cola()).length === 0, 'logout clears the queue')

  revisar(errores.length === 0, `no page errors${errores.length ? `: ${errores.join(' | ')}` : ''}`)
  await contexto.close()
} finally {
  await navegador.close()
  await mock.cerrar()
}

console.log(cuenta.fallas === 0 ? 'Todo bien.' : `${cuenta.fallas} falla(s).`)
process.exit(cuenta.fallas === 0 ? 0 : 1)
