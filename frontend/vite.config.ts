import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { createHash } from 'node:crypto'
import { readdirSync, readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { defineConfig, loadEnv, type Plugin } from 'vite'

const paquete = JSON.parse(readFileSync(new URL('./package.json', import.meta.url), 'utf8')) as { version: string }

/**
 * Emits /sw.js on `vite build` only (S4, S6): sw/sw.js with the list of built files and public
 * files to keep, and a version hashed from that list, so every deploy with new files gets a new
 * worker. The dev server never sees it. No dependency, no web manifest (not installable).
 */
function serviceWorker(): Plugin {
  return {
    name: 'empanadas-service-worker',
    apply: 'build',
    enforce: 'post',
    generateBundle(_opciones, bundle) {
      const construidos = Object.keys(bundle).filter((archivo) => archivo !== 'index.html' && !archivo.endsWith('.map'))
      const publicos = readdirSync(new URL('./public', import.meta.url), { withFileTypes: true })
        .filter((entrada) => entrada.isFile())
        .map((entrada) => entrada.name)
      const archivos = [...construidos, ...publicos].map((archivo) => `/${archivo}`).sort()
      const version = createHash('sha256').update(archivos.join('\n')).digest('hex').slice(0, 12)
      const fuente = readFileSync(new URL('./sw/sw.js', import.meta.url), 'utf8')
        .replace("'__VERSION__'", JSON.stringify(version))
        .replace('/* ARCHIVOS */ []', JSON.stringify(archivos))
      this.emitFile({ type: 'asset', fileName: 'sw.js', source: fuente })
    },
  }
}

/** The shop's name when an installation does not set VITE_NOMBRE_LOCAL (S2): the current shop. */
const NOMBRE_LOCAL_POR_DEFECTO = 'La Casa de las Empanadas'

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  // Vite reads VITE_* from process.env (and .env files) after loading this file, and only replaces
  // %VITE_NOMBRE_LOCAL% in index.html when it is defined: filling the default here gives the HTML and
  // import.meta.env the same name.
  if (!loadEnv(mode, fileURLToPath(new URL('.', import.meta.url)), 'VITE_').VITE_NOMBRE_LOCAL?.trim()) {
    process.env.VITE_NOMBRE_LOCAL = NOMBRE_LOCAL_POR_DEFECTO
  }
  return {
    plugins: [react(), tailwindcss(), serviceWorker()],
    define: {
      __VERSION_APP__: JSON.stringify(paquete.version),
    },
    server: {
      // Para probar desde la tablet por LAN (http://192.168.x.x:5173).
      host: true,
      proxy: {
        // Mismo origen en desarrollo: la cookie SESSION y el CSRF funcionan sin CORS.
        '/api': {
          target: 'http://localhost:8080',
          changeOrigin: true,
        },
      },
    },
  }
})
