// Visual check of every screen (odd/tasks/rediseno-ui.md, T1).
//
// Logs into the running dev app with a real user and screenshots each route at desktop and phone
// width, reporting horizontal overflow and browser errors. Read-only: it only navigates.
//
//   E2E_EMAIL=... E2E_PASSWORD=... npm run capturas          # app on http://localhost:5173
//   BASE_URL=http://localhost:4173 ... npm run capturas      # another origin
//   ... npm run capturas -- /pedidos /productos              # only some routes
//
// Credentials come from the environment only and are never written anywhere.
// Screenshots go to frontend/capturas/ (git-ignored). Exit code 1 when any page overflows or errors.
import { chromium } from '@playwright/test'
import { mkdir } from 'node:fs/promises'
import path from 'node:path'

const BASE_URL = process.env.BASE_URL ?? 'http://localhost:5173'
const EMAIL = process.env.E2E_EMAIL
const PASSWORD = process.env.E2E_PASSWORD
const SALIDA = path.resolve(import.meta.dirname, '../capturas')

const RUTAS = [
  '/',
  '/pedidos',
  '/productos',
  '/productos/movimientos',
  '/insumos',
  '/insumos/movimientos',
  '/compras',
  '/catalogo',
  '/catalogo/tarifas',
  '/catalogo/combos',
  '/catalogo/cotizar',
  '/finanzas/cierre',
  '/finanzas/equilibrio',
  '/configuracion',
  '/configuracion/costos-fijos',
]

const ANCHOS = [
  { nombre: 'escritorio', width: 1440, height: 900 },
  { nombre: 'telefono', width: 390, height: 844 },
]

if (!EMAIL || !PASSWORD) {
  console.error('Faltan E2E_EMAIL y E2E_PASSWORD en el entorno (un usuario de desarrollo).')
  process.exit(2)
}

const pedidas = process.argv.slice(2).filter((a) => a.startsWith('/'))
const rutas = pedidas.length > 0 ? pedidas : RUTAS
const archivo = (ruta) => (ruta === '/' ? 'inicio' : ruta.slice(1).replaceAll('/', '-'))

await mkdir(SALIDA, { recursive: true })
const navegador = await chromium.launch()
let problemas = 0

try {
  for (const ancho of ANCHOS) {
    const contexto = await navegador.newContext({ viewport: { width: ancho.width, height: ancho.height } })
    const pagina = await contexto.newPage()
    let errores = []
    pagina.on('pageerror', (e) => errores.push(e.message))
    pagina.on('console', (m) => m.type() === 'error' && errores.push(m.text()))

    await pagina.goto(BASE_URL)
    await pagina.getByLabel('Email').fill(EMAIL)
    await pagina.getByLabel('Contraseña').fill(PASSWORD)
    await pagina.getByRole('button', { name: 'Ingresar' }).click()
    await pagina.locator('#contenido').waitFor({ timeout: 15_000 })

    for (const ruta of rutas) {
      errores = []
      await pagina.goto(BASE_URL + ruta)
      await pagina.waitForLoadState('networkidle')
      const ancho_doc = await pagina.evaluate(() => document.documentElement.scrollWidth)
      const destino = path.join(SALIDA, `${archivo(ruta)}-${ancho.nombre}.png`)
      await pagina.screenshot({ path: destino })
      const desborda = ancho_doc > ancho.width
      const mal = desborda || errores.length > 0
      if (mal) problemas++
      console.log(
        `${mal ? 'FALLA' : 'ok   '} ${ancho.nombre.padEnd(10)} ${ruta.padEnd(28)} ancho ${ancho_doc}` +
          (errores.length ? ` · errores: ${errores.join(' | ')}` : ''),
      )
    }
    await contexto.close()
  }
} finally {
  await navegador.close()
}

console.log(`\n${problemas === 0 ? 'Sin problemas.' : `${problemas} captura(s) con problemas.`} Capturas en ${SALIDA}`)
process.exit(problemas === 0 ? 0 : 1)
