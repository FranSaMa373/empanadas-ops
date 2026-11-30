// Sound alerts check (odd/tasks/cocina-tiempo-real.md, T3: S3), against the production build with a
// mocked API and a real mocked event stream (scripts/en-vivo/servidor.mjs):
//
//   npm run build && node scripts/alertas-sonido.mjs
//
// The chimes are watched two ways: the app's `empanadas:sonido` window event (one per chime that
// played, with its motivo) and a spy on AudioContext.createOscillator (the notes really scheduled).
// Checks: "Activar sonido" until a tap; a new order from another tab chimes, one from this tab or a
// state change does not; the pickup reminder sounds once per order (not again after a reload, not
// for an order taken already inside its window, not from data restored offline); mute silences
// everything and is remembered; the reminder minutes in Configuración › Pedidos (5–60). Exit 1 on a failure.
import { chromium } from '@playwright/test'
import { arrancar, esperar, hasta, horaLocal, pedido, revisor } from './en-vivo/servidor.mjs'

function conRetiro(id, estado, enMinutos, creadoHaceMin) {
  const retiro = horaLocal(enMinutos)
  return pedido(id, estado, { retiraA: retiro.hora, fecha: retiro.fecha, creadoEn: horaLocal(-creadoHaceMin).instante })
}

const PEDIDOS = [
  conRetiro(41, 'EN_PREPARACION', 10, 60), // due (N = 15): reminds once
  conRetiro(42, 'PARA_RETIRAR', 5, 60), // ready already: never
  conRetiro(43, 'TOMADO', 40, 60), // not yet with 15; due with 60
  conRetiro(44, 'EN_PREPARACION', 8, 2), // taken already inside its window: never
]

const cuenta = revisor()
const { revisar } = cuenta
const mock = await arrancar({ pedidos: PEDIDOS })
const navegador = await chromium.launch()
try {
  const contexto = await navegador.newContext({ viewport: { width: 1366, height: 768 }, serviceWorkers: 'allow' })
  await contexto.addInitScript(() => {
    window.__sonidos = []
    window.__osciladores = 0
    window.addEventListener('empanadas:sonido', (e) => window.__sonidos.push(e.detail.motivo))
    const original = AudioContext.prototype.createOscillator
    AudioContext.prototype.createOscillator = function (...args) {
      window.__osciladores++
      return original.apply(this, args)
    }
    // Headless Chromium lets audio play without a tap (it ignores --autoplay-policy). A real browser
    // does not: a new context starts suspended and resume() only works during a user gesture.
    class ComoUnNavegador extends AudioContext {
      constructor(...args) {
        super(...args)
        void super.suspend()
      }
      resume() {
        return navigator.userActivation?.isActive ? super.resume() : Promise.resolve()
      }
    }
    window.AudioContext = ComoUnNavegador
  })
  const pagina = await contexto.newPage()
  const errores = []
  pagina.on('pageerror', (e) => errores.push(e.message))
  const sonidos = () => pagina.evaluate(() => [...window.__sonidos])
  const osciladores = () => pagina.evaluate(() => window.__osciladores)
  const activar = pagina.locator('[data-activar-sonido]:visible')
  const silenciar = pagina.locator('[data-silenciar]:visible')
  const tarjeta = pagina.locator('article[data-pedido="41"]')
  const otro = (tipo = 'TOMADO', origen = 'otra-pestania') =>
    mock.emitir({ tipo, pedidoId: 50, numeroDelDia: 50, estado: 'TOMADO', origen })
  const abrir = async (ruta = '/pedidos') => {
    await pagina.goto(`${mock.url}${ruta}`)
    await pagina.locator('[data-control-sonido]:visible').waitFor({ timeout: 15_000 })
    await hasta(() => mock.estado.streams.size >= 1, 5_000)
  }

  // 1. Audio blocked until a tap: "Activar sonido" shows, nothing sounds (the due reminder waits).
  await abrir()
  await tarjeta.waitFor()
  revisar(await activar.count() === 1, '"Activar sonido" shown before any tap')
  otro()
  await esperar(1_500)
  revisar((await sonidos()).length === 0, 'blocked: nothing sounds')

  // 2. The tap unlocks: the button goes and the waiting reminder sounds once.
  await activar.click()
  await activar.waitFor({ state: 'detached', timeout: 3_000 })
  revisar(true, '"Activar sonido" gone after the tap')
  await esperar(1_500)
  let s = await sonidos()
  revisar(s.filter((m) => m === 'retiro-cerca').length === 1 && (await osciladores()) >= 3, `reminder sounded once, with its notes (${s.join(', ')}; ${await osciladores()} notes)`)
  const avisados = await pagina.evaluate(() => JSON.parse(localStorage.getItem('empanadas-ops:recordatorios-retiro') ?? '{}').ids ?? [])
  revisar(avisados.length === 1 && avisados[0] === 41, `only N° 41 reminded (not 42 ready, 43 later, 44 taken inside its window): ${JSON.stringify(avisados)}`)

  // 3. A new order from another tab chimes; one from this tab, or a state change, does not.
  let antes = (await sonidos()).length
  const notas = await osciladores()
  otro()
  await esperar(1_000)
  s = await sonidos()
  revisar(s.length === antes + 1 && s.at(-1) === 'pedido-nuevo' && (await osciladores()) > notas, 'TOMADO from another origen: chime')
  const yo = await pagina.evaluate(() => sessionStorage.getItem('empanadas-ops:origen'))
  antes = s.length
  otro('TOMADO', yo)
  otro('ESTADO_CAMBIADO')
  otro('IMPRESO')
  await esperar(1_000)
  revisar((await sonidos()).length === antes, 'TOMADO from this tab, ESTADO_CAMBIADO, IMPRESO: no chime')

  // 4. A reload does not repeat the reminder.
  await abrir()
  await activar.click()
  await esperar(1_500)
  revisar(!(await sonidos()).includes('retiro-cerca'), 'reload: the reminder of N° 41 does not repeat')

  // 5. Mute: nothing sounds, remembered after a reload, no "Activar sonido" while muted.
  await silenciar.click()
  revisar((await silenciar.getAttribute('aria-label')) === 'Quitar silencio', 'mute button now reads "Quitar silencio"')
  antes = (await sonidos()).length
  otro()
  await esperar(1_000)
  revisar((await sonidos()).length === antes, 'muted: a new order does not chime')
  await abrir()
  revisar((await silenciar.getAttribute('data-silenciado')) === 'true' && (await activar.count()) === 0, 'muted after a reload, no "Activar sonido"')
  otro()
  await esperar(1_000)
  revisar((await sonidos()).length === 0, 'muted after a reload: no chime')
  await silenciar.click()
  const sinBoton = await activar.waitFor({ state: 'detached', timeout: 3_000 }).then(() => true, () => false)
  revisar(sinBoton, 'unmuted: that tap also unlocked audio, no "Activar sonido"')

  // 6. Configuración › Pedidos: the reminder minutes, on this device.
  // Client-side navigation keeps this page (and its unlocked audio); Negocio needs data not mocked here.
  await pagina.evaluate(() => {
    history.pushState({}, '', '/configuracion/pedidos')
    dispatchEvent(new PopStateEvent('popstate'))
  })
  const campo = pagina.getByLabel('Aviso antes del retiro (minutos)')
  await campo.waitFor({ timeout: 5_000 })
  revisar((await campo.inputValue()) === '15', 'default 15 minutes')
  await campo.fill('3')
  revisar(await pagina.getByText('Entre 5 y 60 minutos, enteros.').isVisible(), '3: "Entre 5 y 60 minutos, enteros."')
  revisar((await pagina.evaluate(() => localStorage.getItem('empanadas-ops:recordatorio-minutos'))) === null, '3: nothing saved')
  antes = (await sonidos()).length
  await campo.fill('60')
  await esperar(1_500)
  revisar((await pagina.evaluate(() => localStorage.getItem('empanadas-ops:recordatorio-minutos'))) === '60', '60: saved on this device')
  s = await sonidos()
  revisar(s.length === antes + 1 && s.at(-1) === 'retiro-cerca', '60 minutes: N° 43 (40 min away) reminds now, on any screen')

  // 7. Offline: data restored from this device never sounds; back online, fresh data does.
  await pagina.evaluate(() => localStorage.removeItem('empanadas-ops:recordatorios-retiro'))
  await pagina.goto(`${mock.url}/pedidos`)
  await tarjeta.waitFor({ timeout: 10_000 })
  await esperar(1_500) // the saved cache is written throttled
  await contexto.setOffline(true)
  await pagina.reload()
  await tarjeta.waitFor({ timeout: 10_000 })
  await activar.click()
  await esperar(2_000)
  revisar((await sonidos()).length === 0, 'offline reload with due orders: no sound from restored data')
  await contexto.setOffline(false)
  revisar(await hasta(() => mock.estado.streams.size >= 1, 5_000), 'online again: stream reopened')
  await esperar(2_000)
  s = await sonidos()
  revisar(s.length === 1 && s[0] === 'retiro-cerca', `online again: fresh data reminds once (${s.join(', ')})`)

  revisar(errores.length === 0, `no page errors${errores.length ? `: ${errores.join(' | ')}` : ''}`)
  await contexto.close()
} finally {
  await navegador.close()
  await mock.cerrar()
}

console.log(cuenta.fallas === 0 ? 'Todo bien.' : `${cuenta.fallas} falla(s).`)
process.exit(cuenta.fallas === 0 ? 0 : 1)
