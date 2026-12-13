// Demo login panel check (S5).
//
// A mocked API (a real HTTP server, as in scripts/usuarios.mjs) behind `vite preview` of the
// production build. It checks whichever build is in dist/, using the same flag the build used:
//
//   npm run build && node scripts/demo.mjs                                       # no panel
//   VITE_DEMO_MODE=true npm run build && VITE_DEMO_MODE=true node scripts/demo.mjs  # panel
//
// Without demo mode: no panel, and the panel's text is not in the built files (tree-shaken).
// With demo mode: the panel shows the password and the cold-start line; a failed "Entrar como
// Dueño" shows the server message in the panel's Alert; while a button is pending it says
// "Ingresando…" and every other button is disabled; "Entrar como Empleado" posts the demo user and
// opens the app. Read-only, writes nothing to disk. Exit code 1 on a failure.
import { readdirSync, readFileSync } from 'node:fs'
import { createServer } from 'node:http'
import { fileURLToPath } from 'node:url'
import { chromium } from '@playwright/test'
import { preview } from 'vite'
import { revisor } from './en-vivo/servidor.mjs'

const MODO_DEMO = process.env.VITE_DEMO_MODE === 'true'
const PASSWORD = 'empanadas123'
const FRIO = 'La primera carga puede tardar alrededor de 1 minuto: el servidor gratuito se está despertando.'
const MSJ_CAIDO = 'El servidor no responde. Probá de nuevo.'

function arrancarApi() {
  const estado = {
    usuario: null,
    /** Next login answers 503 with MSJ_CAIDO. */
    fallarLogin: true,
    logins: [],
  }
  const server = createServer(async (req, res) => {
    const { pathname } = new URL(req.url, 'http://x')
    let texto = ''
    for await (const parte of req) texto += parte
    const json = (c, status = 200) => {
      res.writeHead(status, { 'content-type': 'application/json' })
      res.end(JSON.stringify(c))
    }
    const problema = (status, detail) => {
      res.writeHead(status, { 'content-type': 'application/problem+json' })
      res.end(JSON.stringify({ status, detail }))
    }

    if (pathname === '/api/auth/csrf') return json({ token: 't', headerName: 'X-XSRF-TOKEN', parameterName: '_csrf' })
    if (pathname === '/api/pedidos/eventos') return problema(503, 'sin stream')
    if (pathname === '/api/auth/login') {
      const datos = Object.fromEntries(new URLSearchParams(texto))
      estado.logins.push(datos)
      // Slow enough to see the pending state.
      await new Promise((listo) => setTimeout(listo, 600))
      if (estado.fallarLogin) {
        estado.fallarLogin = false
        return problema(503, MSJ_CAIDO)
      }
      if (datos.password !== PASSWORD) return problema(401, 'Credenciales inválidas')
      const rol = datos.email === 'duenio@demo.com' ? 'DUENIO' : 'EMPLEADO'
      estado.usuario = { id: rol === 'DUENIO' ? 1 : 2, nombre: rol === 'DUENIO' ? 'Dueño' : 'Empleado', email: datos.email, rol }
      res.writeHead(204)
      return res.end()
    }
    if (!estado.usuario) return problema(401, 'Sesión inválida')
    if (pathname === '/api/me') return json(estado.usuario)
    return json([])
  })
  return new Promise((listo) => server.listen(0, '127.0.0.1', () => listo({ server, estado })))
}

const cuenta = revisor()
const { revisar } = cuenta
const raiz = fileURLToPath(new URL('..', import.meta.url))

// Tree-shaking: the panel's text only exists in a demo build.
const assets = new URL('../dist/assets/', import.meta.url)
const enBuild = readdirSync(assets)
  .filter((archivo) => archivo.endsWith('.js'))
  .some((archivo) => readFileSync(new URL(archivo, assets), 'utf8').includes('el servidor gratuito se está despertando'))
revisar(enBuild === MODO_DEMO, MODO_DEMO ? 'build demo: el panel está en dist/' : 'build normal: el panel no está en dist/ (tree-shaking)')

const { server, estado } = await arrancarApi()
const web = await preview({
  root: raiz,
  logLevel: 'warn',
  preview: {
    port: 4192,
    strictPort: false,
    host: '127.0.0.1',
    proxy: { '/api': { target: `http://127.0.0.1:${server.address().port}`, changeOrigin: true } },
  },
})
const URL_BASE = web.resolvedUrls.local[0].replace(/\/$/, '')
const navegador = await chromium.launch()
const errores = []

try {
  const contexto = await navegador.newContext({ viewport: { width: 1366, height: 800 }, serviceWorkers: 'block' })
  const p = await contexto.newPage()
  p.on('pageerror', (e) => errores.push(e.message))
  await p.goto(`${URL_BASE}/`)
  await p.getByRole('form', { name: 'Ingresar' }).waitFor({ timeout: 15_000 })

  const panel = p.getByRole('region', { name: 'Demo' })
  const duenio = p.getByRole('button', { name: 'Entrar como Dueño' })
  const empleado = p.getByRole('button', { name: 'Entrar como Empleado' })
  const ingresar = p.getByRole('button', { name: 'Ingresar', exact: true })

  if (!MODO_DEMO) {
    revisar((await panel.count()) === 0, 'sin modo demo: no hay panel Demo')
    revisar((await duenio.count()) === 0 && (await empleado.count()) === 0, 'sin modo demo: no hay botones de entrada rápida')
    revisar((await p.getByText(FRIO).count()) === 0, 'sin modo demo: no hay aviso de primera carga')
    revisar(await ingresar.isVisible(), 'sin modo demo: el formulario sigue igual')
  } else {
    revisar(await panel.isVisible(), 'modo demo: se ve el panel Demo')
    revisar(await panel.getByText(PASSWORD).isVisible(), 'modo demo: muestra la contraseña')
    revisar(await panel.getByText(FRIO).isVisible(), 'modo demo: muestra el aviso de primera carga')

    // A failed login: the message shows in the panel's Alert, not in the form.
    await duenio.click()
    await p.getByRole('button', { name: 'Ingresando…' }).waitFor({ timeout: 3_000 })
    revisar(await empleado.isDisabled(), 'pendiente: el otro botón queda deshabilitado')
    revisar(await ingresar.isDisabled(), 'pendiente: "Ingresar" queda deshabilitado')
    await panel.getByRole('alert').waitFor({ timeout: 5_000 }).catch(() => undefined)
    revisar((await panel.getByRole('alert').textContent())?.includes(MSJ_CAIDO) === true, 'error: el Alert del panel muestra el mensaje del servidor')
    revisar(await empleado.isEnabled() && (await duenio.isEnabled()), 'error: los botones vuelven a estar disponibles')
    revisar(estado.logins[0]?.email === 'duenio@demo.com' && estado.logins[0]?.password === PASSWORD, 'Dueño: manda duenio@demo.com con la contraseña demo')

    // A good login opens the app (the employee: the mock answers [] for every list).
    await empleado.click()
    await p.locator('[data-perfil]').waitFor({ timeout: 15_000 }).catch(() => undefined)
    revisar(await p.locator('[data-perfil]').isVisible(), 'Empleado: entra a la aplicación')
    revisar(estado.logins[1]?.email === 'empleado@demo.com' && estado.logins[1]?.password === PASSWORD, 'Empleado: manda empleado@demo.com con la contraseña demo')
  }
  await contexto.close()

  revisar(errores.length === 0, `sin errores de página${errores.length ? `: ${errores.join(' | ')}` : ''}`)
} finally {
  await navegador.close()
  await web.close()
  server.closeAllConnections()
  await new Promise((listo) => server.close(listo))
}

console.log(cuenta.fallas === 0 ? '\nTodo bien.' : `\n${cuenta.fallas} falla(s).`)
process.exit(cuenta.fallas === 0 ? 0 : 1)
