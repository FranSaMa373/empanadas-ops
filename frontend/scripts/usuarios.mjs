// User screens check (odd/tasks/usuarios-y-portfolio.md, T2: S1, S2, S4, S5).
//
// A mocked API (a real HTTP server, as in scripts/en-vivo/servidor.mjs) behind `vite preview` of
// the production build, so no backend or user is needed:
//
//   npm run build && node scripts/usuarios.mjs
//
// Owner: sees the Usuarios tab; their own "Desactivar" is aria-disabled with its tooltip; creating
// a user shows the server's rule error, then succeeds with an Idempotency-Key; a version conflict
// (409) shows the message, refetches and the retry sends the new version; deactivating asks first
// and says the sessions close; offline the existing guard refuses a change and sends nothing; Mi cuenta: a wrong current password shows the server message and a
// new alias shows in the sidebar at once; demoting yourself ends on the login screen (401).
// Employee: no Configuración, and /configuracion/usuarios is refused without asking the API.
// Read-only, writes nothing to disk. Exit code 1 on a failure.
import { createServer } from 'node:http'
import { fileURLToPath } from 'node:url'
import { chromium } from '@playwright/test'
import { preview } from 'vite'
import { hasta, revisor } from './en-vivo/servidor.mjs'

const MSJ_VERSION = 'Alguien más lo modificó mientras lo editabas. Recargá y volvé a intentar.'
const MSJ_ACTUAL = 'La contraseña actual no es correcta.'

/** The backend's S3 rule and messages (docs/arquitectura.md §6.3.7). */
function errorRegla(p) {
  const corta = p.length < 10
  const pocos = (p.match(/[0-9]/g) ?? []).length < 3
  const espacios = /\s/.test(p)
  if (!corta && !pocos && !espacios) return null
  if (espacios && !corta && !pocos) return 'La contraseña no puede tener espacios.'
  const faltas = [corta && 'al menos 10 caracteres', pocos && '3 números', espacios && 'ningún espacio'].filter(Boolean)
  const lista = faltas.length === 1 ? faltas[0] : `${faltas.slice(0, -1).join(', ')} y ${faltas.at(-1)}`
  return `La contraseña necesita ${faltas.length === 1 && pocos ? 'al menos 3 números' : lista}.`
}

function arrancarApi() {
  const estado = {
    yo: 1,
    rolSesion: 'DUENIO',
    sesionAbierta: true,
    /** Next PUT /api/usuarios/2/nombre answers 409 (someone else changed Ana meanwhile). */
    conflictoAna: false,
    usuarios: [
      { id: 1, email: 'dueno@example.com', nombre: 'Dueño', rol: 'DUENIO', activo: true, version: 0 },
      { id: 2, email: 'ana@example.com', nombre: 'Ana', rol: 'EMPLEADO', activo: true, version: 0 },
      { id: 3, email: 'carla@example.com', nombre: 'Carla', rol: 'EMPLEADO', activo: false, version: 2 },
    ],
    llamadas: [],
  }
  const server = createServer(async (req, res) => {
    const { pathname } = new URL(req.url, 'http://x')
    let texto = ''
    for await (const parte of req) texto += parte
    const cuerpo = texto ? JSON.parse(texto) : null
    estado.llamadas.push({ metodo: req.method, ruta: pathname, cuerpo, clave: req.headers['idempotency-key'] ?? null })
    const json = (c, status = 200) => {
      res.writeHead(status, { 'content-type': 'application/json' })
      res.end(JSON.stringify(c))
    }
    const problema = (status, detail) => {
      res.writeHead(status, { 'content-type': 'application/problem+json' })
      res.end(JSON.stringify({ status, detail }))
    }
    const vacio = () => {
      res.writeHead(204)
      res.end()
    }

    if (pathname === '/api/auth/csrf') return json({ token: 't', headerName: 'X-XSRF-TOKEN', parameterName: '_csrf' })
    if (pathname === '/api/pedidos/eventos') return problema(503, 'sin stream')
    if (!estado.sesionAbierta) return problema(401, 'Sesión inválida')
    if (pathname === '/api/auth/logout') return vacio()

    const yo = estado.usuarios.find((u) => u.id === estado.yo)
    const me = () => ({ id: yo.id, nombre: yo.nombre, email: yo.email, rol: estado.rolSesion })
    if (pathname === '/api/me' && req.method === 'GET') return json(me())
    if (pathname === '/api/me/nombre') {
      yo.nombre = cuerpo.nombre.trim()
      yo.version++
      return json(me())
    }
    if (pathname === '/api/me/password') {
      if (cuerpo.actual !== 'vieja12345') return problema(400, MSJ_ACTUAL)
      const e = errorRegla(cuerpo.nueva)
      return e ? problema(400, e) : vacio()
    }

    if (pathname.startsWith('/api/usuarios')) {
      if (estado.rolSesion !== 'DUENIO') return problema(403, 'Acceso denegado')
      const partes = pathname.split('/')
      if (partes.length === 3) {
        if (req.method === 'GET') return json(estado.usuarios)
        const e = errorRegla(cuerpo.password)
        if (e) return problema(400, e)
        if (estado.usuarios.some((u) => u.email === cuerpo.email.toLowerCase())) return problema(409, 'Ya existe un usuario con ese email.')
        const nuevo = { id: estado.usuarios.length + 1, email: cuerpo.email, nombre: cuerpo.nombre, rol: cuerpo.rol, activo: true, version: 0 }
        estado.usuarios.push(nuevo)
        return json(nuevo, 201)
      }
      const u = estado.usuarios.find((x) => x.id === Number(partes[3]))
      if (!u) return problema(404, 'No existe el usuario.')
      const accion = partes[4]
      if (accion === 'nombre' && estado.conflictoAna && u.id === 2) {
        estado.conflictoAna = false
        u.version++
        return problema(409, MSJ_VERSION)
      }
      if (cuerpo?.version !== undefined && cuerpo.version !== u.version) return problema(409, MSJ_VERSION)
      if (accion === 'nombre') u.nombre = cuerpo.nombre.trim()
      if (accion === 'rol') {
        u.rol = cuerpo.rol
        // Your own role changed: the backend closes every session of yours.
        if (u.id === estado.yo) estado.sesionAbierta = false
      }
      if (accion === 'desactivar') {
        if (u.id === estado.yo) return problema(409, 'No podés desactivarte a vos mismo.')
        u.activo = false
      }
      if (accion === 'reactivar') u.activo = true
      u.version++
      return json(u)
    }
    return json([])
  })
  return new Promise((listo) => server.listen(0, '127.0.0.1', () => listo({ server, estado })))
}

const cuenta = revisor()
const { revisar } = cuenta
const { server, estado } = await arrancarApi()
const web = await preview({
  root: fileURLToPath(new URL('..', import.meta.url)),
  logLevel: 'warn',
  preview: {
    port: 4191,
    strictPort: false,
    host: '127.0.0.1',
    proxy: { '/api': { target: `http://127.0.0.1:${server.address().port}`, changeOrigin: true } },
  },
})
const URL_BASE = web.resolvedUrls.local[0].replace(/\/$/, '')
const navegador = await chromium.launch()
const errores = []

try {
  // --- Owner ---------------------------------------------------------------------------------
  const contexto = await navegador.newContext({ viewport: { width: 1366, height: 800 }, serviceWorkers: 'block' })
  const p = await contexto.newPage()
  p.on('pageerror', (e) => errores.push(e.message))
  const avisos = []
  p.on('dialog', (d) => {
    avisos.push(d.message())
    void d.accept()
  })

  await p.goto(`${URL_BASE}/configuracion/pedidos`)
  const tab = p.getByRole('navigation', { name: 'Secciones de Configuración' }).getByRole('link', { name: 'Usuarios' })
  await tab.waitFor({ timeout: 15_000 })
  revisar(await tab.isVisible(), 'dueño: ve la pestaña Usuarios en Configuración')
  await tab.click()
  const tabla = p.getByRole('table', { name: 'Usuarios' })
  await tabla.getByText('ana@example.com').waitFor()
  revisar(p.url().endsWith('/configuracion/usuarios'), 'dueño: la pestaña abre /configuracion/usuarios')
  revisar(await tabla.getByText('carla@example.com').isVisible(), 'dueño: la lista trae también a los inactivos')

  // Self-deactivate: aria-disabled with the reason as its tooltip, and clicking sends nothing.
  const propio = tabla.getByRole('button', { name: /^Desactivar a Dueño:/ })
  revisar((await propio.getAttribute('aria-disabled')) === 'true', 'desactivarse a uno mismo: aria-disabled')
  await propio.hover()
  const pista = tabla.getByText('No podés desactivarte a vos mismo', { exact: true })
  revisar(await pista.isVisible(), 'desactivarse a uno mismo: tooltip "No podés desactivarte a vos mismo"')
  const antes = estado.llamadas.length
  await propio.click({ force: true })
  await p.waitForTimeout(300)
  revisar(!estado.llamadas.slice(antes).some((l) => l.metodo === 'POST'), 'desactivarse a uno mismo: no se manda nada')
  const rolPropio = tabla.getByRole('button', { name: /^Cambiar el rol de Dueño:/ })
  revisar((await rolPropio.getAttribute('aria-disabled')) === 'true', 'único dueño activo: cambiar su rol está deshabilitado')

  // Create: the server's rule error first, then the happy path.
  await p.getByRole('link', { name: 'Nuevo usuario' }).click()
  const dialogo = p.getByRole('dialog', { name: 'Nuevo usuario' })
  await dialogo.getByLabel('Email').fill('bruno@example.com')
  await dialogo.getByLabel('Alias').fill('Bruno')
  await dialogo.getByLabel('Contraseña inicial').fill('corta1')
  revisar(await dialogo.getByText('Mínimo 10 caracteres, 3 números, sin espacios').isVisible(), 'alta: muestra la regla de la contraseña')
  revisar(await dialogo.getByText('3 números: falta').count() === 1, 'alta: pista en vivo "3 números" sin cumplir')
  await dialogo.getByRole('button', { name: 'Crear usuario' }).click()
  await dialogo.getByText('La contraseña necesita al menos 10 caracteres y 3 números.').waitFor({ timeout: 3_000 }).catch(() => undefined)
  revisar(
    await dialogo.getByText('La contraseña necesita al menos 10 caracteres y 3 números.').isVisible(),
    'alta: muestra el 400 del servidor con lo que falta',
  )
  await dialogo.getByLabel('Contraseña inicial').fill('empanadas123')
  revisar(await dialogo.getByText('3 números: cumple').count() === 1, 'alta: la pista "3 números" se tilda en vivo')
  await dialogo.getByRole('button', { name: 'Crear usuario' }).click()
  await dialogo.waitFor({ state: 'detached', timeout: 5_000 }).catch(() => undefined)
  revisar(!(await dialogo.isVisible()), 'alta: el diálogo se cierra al crear')
  await tabla.getByText('bruno@example.com').waitFor({ timeout: 5_000 }).catch(() => undefined)
  revisar(await tabla.getByText('bruno@example.com').isVisible(), 'alta: el usuario nuevo aparece en la lista')
  const alta = estado.llamadas.filter((l) => l.metodo === 'POST' && l.ruta === '/api/usuarios')
  revisar(
    alta.length === 2 && alta.every((l) => /^[0-9a-f-]{36}$/.test(l.clave ?? '')) && alta[1].cuerpo.rol === 'EMPLEADO',
    'alta: manda Idempotency-Key y rol Empleado por defecto',
  )

  // 409: someone else changed Ana; the message shows, the list refetches, the retry sends the new version.
  estado.conflictoAna = true
  await tabla.getByRole('link', { name: 'Editar el alias de Ana' }).click()
  const alias = p.getByRole('dialog', { name: 'Alias de Ana' })
  await alias.getByLabel('Alias').fill('Anita')
  const getsAntes = estado.llamadas.filter((l) => l.metodo === 'GET' && l.ruta === '/api/usuarios').length
  await alias.getByRole('button', { name: 'Guardar' }).click()
  await alias.getByText(MSJ_VERSION).waitFor({ timeout: 3_000 }).catch(() => undefined)
  revisar(await alias.getByText(MSJ_VERSION).isVisible(), '409: muestra el mensaje del servidor')
  revisar(
    await hasta(() => estado.llamadas.filter((l) => l.metodo === 'GET' && l.ruta === '/api/usuarios').length > getsAntes),
    '409: vuelve a pedir la lista',
  )
  await p.waitForTimeout(300)
  await alias.getByRole('button', { name: 'Guardar' }).click()
  await alias.waitFor({ state: 'detached', timeout: 5_000 }).catch(() => undefined)
  const renombres = estado.llamadas.filter((l) => l.ruta === '/api/usuarios/2/nombre')
  revisar(renombres.length === 2 && renombres[0].cuerpo.version === 0 && renombres[1].cuerpo.version === 1, '409: el reintento manda la versión nueva')
  await tabla.getByText('Anita').waitFor({ timeout: 5_000 }).catch(() => undefined)
  revisar(await tabla.getByText('Anita').isVisible(), '409: el reintento guarda el alias')

  // Deactivate asks first and says the sessions close.
  await tabla.getByRole('button', { name: 'Desactivar a Anita' }).click()
  await hasta(() => estado.llamadas.some((l) => l.ruta === '/api/usuarios/2/desactivar'))
  revisar(avisos.some((m) => m.includes('¿Desactivar a Anita?') && m.includes('se cierran sus sesiones')), 'desactivar: confirma y avisa que se cierran sus sesiones')

  // Offline: the existing guard refuses the change before anything is sent.
  await contexto.setOffline(true)
  await p.getByRole('link', { name: 'Nuevo usuario' }).click()
  const sinRed = p.getByRole('dialog', { name: 'Nuevo usuario' })
  await sinRed.getByLabel('Email').fill('offline@example.com')
  await sinRed.getByLabel('Alias').fill('Offline')
  await sinRed.getByLabel('Contraseña inicial').fill('empanadas123')
  const postsAntes = estado.llamadas.filter((l) => l.metodo !== 'GET').length
  await sinRed.getByRole('button', { name: 'Crear usuario' }).click()
  const MSJ_SIN_RED = 'Sin conexión: no se hizo ningún cambio. Probá de nuevo cuando vuelva.'
  await sinRed.getByText(MSJ_SIN_RED).waitFor({ timeout: 3_000 }).catch(() => undefined)
  revisar(await sinRed.getByText(MSJ_SIN_RED).isVisible(), 'sin conexión: el alta se rechaza con el mensaje de siempre')
  revisar(estado.llamadas.filter((l) => l.metodo !== 'GET').length === postsAntes, 'sin conexión: no se manda nada')
  await contexto.setOffline(false)
  await sinRed.getByRole('button', { name: 'Cerrar' }).click()
  await sinRed.waitFor({ state: 'detached', timeout: 5_000 }).catch(() => undefined)

  // Mi cuenta: wrong current password, then a new alias that the shell shows at once.
  await p.locator('[data-cuenta]').click()
  await p.getByRole('heading', { name: 'Mi cuenta' }).waitFor()
  revisar(p.url().endsWith('/cuenta'), 'mi cuenta: se abre desde el bloque del usuario en el menú')
  const formPass = p.getByRole('form', { name: 'Contraseña' })
  await formPass.getByLabel('Contraseña actual').fill('equivocada1')
  await formPass.getByLabel('Nueva contraseña').fill('nuevaClave123')
  await formPass.getByLabel('Repetí la nueva').fill('nuevaClave123')
  await formPass.getByRole('button', { name: 'Cambiar contraseña' }).click()
  await formPass.getByText(MSJ_ACTUAL).waitFor({ timeout: 3_000 }).catch(() => undefined)
  revisar(await formPass.getByText(MSJ_ACTUAL).isVisible(), 'mi contraseña: muestra "La contraseña actual no es correcta."')
  await formPass.getByLabel('Contraseña actual').fill('vieja12345')
  await formPass.getByRole('button', { name: 'Cambiar contraseña' }).click()
  await formPass.getByText('Contraseña cambiada.', { exact: false }).waitFor({ timeout: 3_000 }).catch(() => undefined)
  revisar(await formPass.getByText('Se cerraron tus otras sesiones', { exact: false }).isVisible(), 'mi contraseña: confirma el cambio')

  const formAlias = p.getByRole('form', { name: 'Alias' })
  await formAlias.getByLabel('Cómo te ve el sistema').fill('Marcelo')
  await formAlias.getByRole('button', { name: 'Guardar alias' }).click()
  const perfil = p.locator('[data-perfil]')
  await perfil.getByText('Marcelo', { exact: true }).waitFor({ timeout: 3_000 }).catch(() => undefined)
  revisar(
    (await perfil.getByText('Marcelo', { exact: true }).isVisible()) && (await perfil.getByText('Dueño', { exact: true }).isVisible()),
    'mi alias: el menú muestra "Marcelo" con "Dueño" abajo, sin recargar',
  )

  // Demote yourself once there is another owner: the session closes and the app logs out cleanly.
  await p.goto(`${URL_BASE}/configuracion/usuarios`)
  await tabla.getByRole('link', { name: 'Cambiar el rol de Bruno' }).click()
  const rolAna = p.getByRole('dialog', { name: 'Rol de Bruno' })
  await rolAna.getByLabel('Rol').waitFor()
  revisar(await rolAna.getByText('se cierran sus sesiones', { exact: false }).isVisible(), 'cambiar rol: avisa que se cierran sus sesiones')
  await rolAna.getByLabel('Rol').selectOption('DUENIO')
  await rolAna.getByRole('button', { name: 'Cambiar rol' }).click()
  await rolAna.waitFor({ state: 'detached', timeout: 5_000 }).catch(() => undefined)
  const miRol = tabla.getByRole('link', { name: 'Cambiar el rol de Marcelo' })
  await miRol.waitFor({ timeout: 5_000 })
  await miRol.click()
  const rolPropioDialogo = p.getByRole('dialog', { name: 'Rol de Marcelo' })
  await rolPropioDialogo.getByLabel('Rol').waitFor()
  revisar(await rolPropioDialogo.getByText('se cierra tu sesión', { exact: false }).isVisible(), 'mi rol: avisa que se cierra tu sesión')
  await rolPropioDialogo.getByLabel('Rol').selectOption('EMPLEADO')
  await rolPropioDialogo.getByRole('button', { name: 'Cambiar rol' }).click()
  await p.getByRole('form', { name: 'Ingresar' }).waitFor({ timeout: 8_000 }).catch(() => undefined)
  revisar(await p.getByRole('form', { name: 'Ingresar' }).isVisible(), 'mi rol: con la sesión cerrada (401) vuelve al login')
  revisar(await p.getByText('Tu sesión se cerró. Ingresá de nuevo.').isVisible(), 'mi rol: el login dice que la sesión se cerró')
  const guardado = await p.evaluate(() => localStorage.getItem('empanadas-ops:consultas'))
  revisar(guardado === null || !guardado.includes('ana@example.com'), 'mi rol: no queda la lista de usuarios guardada en el navegador')
  await contexto.close()

  // --- Employee ------------------------------------------------------------------------------
  estado.sesionAbierta = true
  estado.yo = 2
  estado.rolSesion = 'EMPLEADO'
  const llamadasAntes = estado.llamadas.length
  const contextoE = await navegador.newContext({ viewport: { width: 1366, height: 800 }, serviceWorkers: 'block' })
  const e = await contextoE.newPage()
  e.on('pageerror', (err) => errores.push(err.message))
  await e.goto(`${URL_BASE}/`)
  await e.locator('[data-perfil]').waitFor({ timeout: 15_000 })
  revisar(await e.getByRole('link', { name: 'Configuración' }).count() === 0, 'empleado: no ve Configuración (ni la pestaña Usuarios)')
  revisar(await e.locator('[data-cuenta]').isVisible(), 'empleado: ve Mi cuenta')
  await e.goto(`${URL_BASE}/configuracion/usuarios`)
  await e.getByText('No tenés permiso para ver esta sección.').waitFor({ timeout: 5_000 }).catch(() => undefined)
  revisar(await e.getByText('No tenés permiso para ver esta sección.').isVisible(), 'empleado: la URL directa se rechaza')
  revisar(await e.getByRole('link', { name: 'Usuarios' }).count() === 0, 'empleado: ninguna pestaña Usuarios')
  revisar(!estado.llamadas.slice(llamadasAntes).some((l) => l.ruta.startsWith('/api/usuarios')), 'empleado: nunca pide /api/usuarios')
  await e.goto(`${URL_BASE}/configuracion/usuarios/1/rol`)
  await e.getByText('No tenés permiso para ver esta sección.').waitFor({ timeout: 5_000 }).catch(() => undefined)
  revisar(await e.getByRole('dialog').count() === 0, 'empleado: tampoco abre los diálogos por URL')
  await e.goto(`${URL_BASE}/cuenta`)
  await e.getByRole('heading', { name: 'Mi cuenta' }).waitFor({ timeout: 5_000 }).catch(() => undefined)
  revisar(await e.getByRole('heading', { name: 'Mi cuenta' }).isVisible(), 'empleado: puede abrir Mi cuenta')
  await contextoE.close()

  revisar(errores.length === 0, `sin errores de página${errores.length ? `: ${errores.join(' | ')}` : ''}`)
} finally {
  await navegador.close()
  await web.close()
  server.closeAllConnections()
  await new Promise((listo) => server.close(listo))
}

console.log(cuenta.fallas === 0 ? '\nTodo bien.' : `\n${cuenta.fallas} falla(s).`)
process.exit(cuenta.fallas === 0 ? 0 : 1)
