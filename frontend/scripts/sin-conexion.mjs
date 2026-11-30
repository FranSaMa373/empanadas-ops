// Offline check (odd/tasks/cocina-tiempo-real.md, T4: S4, S6).
//
// Runs against the production build served by `npm run preview` (the service worker only exists
// in a build) with the API mocked in the browser, so no backend or user is needed:
//
//   npm run build && npm run preview          # http://localhost:4173
//   npm run sin-conexion                      # BASE_URL=... to use another origin
//
// It loads Pedidos and Tarifas online, goes offline and checks: the "Sin conexión, datos de HH:MM"
// pill, moving between tabs with the saved data and no error, a refused action (Cobrar; board state
// moves are queued instead, see scripts/movimientos-sin-conexion.mjs) with its message and no request sent, a reload offline that still opens the app with the data, and that coming back
// online hides the pill and refetches. Read-only, writes nothing to disk. Exit code 1 on a failure.
import { chromium } from '@playwright/test'

const BASE_URL = process.env.BASE_URL ?? 'http://localhost:4173'
const MENSAJE = 'Sin conexión: no se hizo ningún cambio. Probá de nuevo cuando vuelva.'

const hoy = new Date().toISOString().slice(0, 10)
function pedido(id, numero, estado, retiraA, nombre) {
  return {
    id, numero, fecha: hoy, canal: 'MANUAL', retiraA, mostrador: false, horaPedido: '20:00', nombre,
    telefono: null, estado, pago: 'SIN_PAGAR', medioPago: null, usarCombos: false, total: 1200000,
    totalPorUnidad: 1200000, ahorro: 0, combos: [], cantidadEmpanadas: 12, horno: 12, fritas: 0,
    lineas: [{ productoId: 1, nombre: 'Carne', nombreCorto: 'Carne', horno: 12, frita: 0, precioUnidad: 100000 }],
    avisosStock: [], impresoEn: estado === 'TOMADO' ? null : `${hoy}T20:01:00`, cobradoEn: null,
    retiradoEn: null, canceladoEn: null, creadoEn: `${hoy}T20:00:00`,
  }
}
const PEDIDOS = [pedido(41, 41, 'EN_PREPARACION', '21:30', 'María'), pedido(42, 42, 'PARA_RETIRAR', '21:45', 'Juan')]
const TARIFAS = [{ id: 1, nombre: 'Común', comun: true, activo: true, version: 0, precioUnidad: 100000, precioMediaDocena: 600000, precioDocena: 1200000 }]

const llamadas = { get: [], modifica: [] }
let sesionVencida = false
let fallas = 0
function revisar(condicion, texto) {
  console.log(`${condicion ? 'ok  ' : 'FALLA'} ${texto}`)
  if (!condicion) fallas++
}

const navegador = await chromium.launch()
try {
  const contexto = await navegador.newContext({ viewport: { width: 1366, height: 768 }, serviceWorkers: 'allow' })
  await contexto.route('**/api/**', (ruta) => {
    const pedidoHttp = ruta.request()
    const { pathname } = new URL(pedidoHttp.url())
    if (pedidoHttp.method() !== 'GET') {
      llamadas.modifica.push(`${pedidoHttp.method()} ${pathname}`)
      return ruta.fulfill({ status: 500, body: '' })
    }
    llamadas.get.push(pathname)
    const json = (cuerpo) => ruta.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(cuerpo) })
    if (pathname === '/api/me' && sesionVencida) {
      return ruta.fulfill({ status: 401, contentType: 'application/problem+json', body: '{"status":401}' })
    }
    if (pathname === '/api/me') return json({ nombre: 'Prueba Offline', email: 'prueba@example.com', rol: 'DUENIO' })
    if (pathname === '/api/pedidos') return json(PEDIDOS)
    if (pathname === '/api/catalogo/tarifas') return json(TARIFAS)
    return json([])
  })
  const pagina = await contexto.newPage()
  const errores = []
  pagina.on('pageerror', (e) => errores.push(e.message))

  const tarjeta = pagina.locator('article[data-pedido="41"]')
  const pastilla = pagina.locator('[data-sin-conexion]:visible')
  const errorCarga = pagina.getByText(/No se pudo cargar|No se pudieron cargar/)

  // 1. Online: load two tabs, let the worker take over and the cache be saved (throttled 1 s).
  await pagina.goto(`${BASE_URL}/pedidos`)
  await tarjeta.waitFor({ timeout: 15_000 })
  await pagina.goto(`${BASE_URL}/catalogo/tarifas`)
  await pagina.getByText('Común').first().waitFor()
  await pagina.getByRole('link', { name: 'Pedidos' }).first().click()
  await tarjeta.waitFor()
  await pagina.evaluate(() => navigator.serviceWorker.ready)
  await pagina.waitForFunction(() => navigator.serviceWorker.controller !== null, null, { timeout: 10_000 })
  await pagina.waitForTimeout(1_500)
  revisar(await pastilla.count() === 0, 'online: no "Sin conexión" pill')
  const enCache = await pagina.evaluate(async () => {
    const urls = []
    for (const nombre of await caches.keys()) for (const r of await (await caches.open(nombre)).keys()) urls.push(r.url)
    return urls
  })
  revisar(enCache.some((u) => u.endsWith('/index.html')) && !enCache.some((u) => u.includes('/api/')), `worker keeps the shell (${enCache.length} files), never /api`)
  const guardado = await pagina.evaluate(() => localStorage.getItem('empanadas-ops:consultas') ?? '')
  revisar(guardado.includes('"noche"') && !guardado.includes('cola-impresion'), 'cache saved, without the print queue')

  // 2. Offline: pill, tabs with the saved data, no error screen.
  await contexto.setOffline(true)
  await pastilla.waitFor({ timeout: 5_000 })
  const texto = (await pastilla.textContent())?.trim() ?? ''
  revisar(/^Sin conexión, datos de \d{2}:\d{2}$/.test(texto), `pill reads "${texto}"`)
  await pagina.getByRole('link', { name: 'Catálogo' }).first().click()
  await pagina.getByRole('link', { name: 'Tarifas' }).first().click()
  await pagina.getByText('Común').first().waitFor({ timeout: 5_000 })
  revisar(await errorCarga.count() === 0, 'offline: Tarifas from the saved data, no error')
  await pagina.getByRole('link', { name: 'Pedidos' }).first().click()
  await tarjeta.waitFor({ timeout: 5_000 })
  revisar(await errorCarga.count() === 0, 'offline: Pedidos from the saved data, no error')

  // 3. An action other than a board move is refused with the message, nothing is sent, the card stays as it was.
  const antes = llamadas.modifica.length
  await tarjeta.locator('button[aria-expanded]').first().click()
  await tarjeta.getByRole('button', { name: /^Cobrar/ }).click()
  await tarjeta.getByRole('button', { name: 'Efectivo' }).click()
  await pagina.getByText(MENSAJE).first().waitFor({ timeout: 5_000 })
  revisar(llamadas.modifica.length === antes && (await tarjeta.getAttribute('data-estado')) === 'EN_PREPARACION', `refused Cobrar sent nothing, card still En preparación (${llamadas.modifica.length - antes} requests)`)
  revisar(await pagina.getByText(MENSAJE).first().isVisible(), 'refused action shows the message')
  revisar(await pagina.getByRole('button', { name: /Salir/ }).first().isDisabled(), 'Salir is disabled offline')

  // 4. Reload without connection: the worker opens the app, the saved data shows.
  await pagina.reload()
  await tarjeta.waitFor({ timeout: 10_000 })
  await pastilla.waitFor({ timeout: 5_000 })
  revisar(await errorCarga.count() === 0 && (await pagina.getByText('No se pudo conectar').count()) === 0, 'offline reload: app and saved Pedidos, no error')

  // 5. Back online: the pill goes away and the data is refetched.
  const getsAntes = llamadas.get.filter((p) => p === '/api/pedidos').length
  await contexto.setOffline(false)
  await pastilla.waitFor({ state: 'detached', timeout: 5_000 })
  await pagina.waitForTimeout(1_500)
  const getsDespues = llamadas.get.filter((p) => p === '/api/pedidos').length
  revisar(getsDespues > getsAntes, `online again: pill gone, /api/pedidos refetched (${getsDespues - getsAntes}×)`)

  // 6. The server says the session is over: logged out, and nothing of that user stays saved.
  sesionVencida = true
  await pagina.reload()
  await pagina.getByRole('button', { name: /Ingresar|Entrar/ }).first().waitFor({ timeout: 10_000 })
  await pagina.waitForTimeout(1_500)
  const restos = await pagina.evaluate(() => localStorage.getItem('empanadas-ops:consultas') ?? '')
  revisar(!restos.includes('Prueba Offline') && !restos.includes('"noche"'), 'session over (401): login screen, saved data dropped')
  await contexto.setOffline(true)
  await pagina.reload()
  await pagina.getByText('No se pudo conectar').waitFor({ timeout: 10_000 })
  revisar(await tarjeta.count() === 0, 'offline reload after that: not let in')

  revisar(errores.length === 0, `no page errors${errores.length ? `: ${errores.join(' | ')}` : ''}`)
  await contexto.close()
} finally {
  await navegador.close()
}

console.log(fallas === 0 ? 'Todo bien.' : `${fallas} falla(s).`)
process.exit(fallas === 0 ? 0 : 1)
