/**
 * Vercel configuration (https://vercel.com/docs/project-configuration/vercel-ts). It runs at build
 * time, so the backend comes from the Vercel project's `BACKEND_URL` environment variable instead of
 * a committed URL: every installation (the shop, the demo, a new shop) builds this same file with
 * its own variable. The browser keeps a single origin: Vercel proxies `/api` and the health check.
 * Only one of vercel.ts and vercel.json may exist.
 */

function backend(): string {
  const valor = process.env.BACKEND_URL?.trim() ?? ''
  if (!valor) {
    throw new Error(
      'BACKEND_URL is not set: add it to the Vercel project (Settings → Environment Variables), ' +
        'for example https://empanadas-backend.onrender.com, and redeploy.',
    )
  }
  if (!valor.startsWith('https://')) {
    throw new Error(`BACKEND_URL must start with https:// (got "${valor}").`)
  }
  return valor.replace(/\/+$/, '')
}

const BACKEND = backend()

/**
 * Never cache proxied responses: they are session data (the backend also sends no-store). A new array
 * per use: Vercel's schema check rejected the config when two header rules shared the same array.
 */
const sinCache = () => [{ key: 'x-vercel-enable-rewrite-caching', value: '0' }]

const config = {
  framework: 'vite',
  buildCommand: 'npm run build',
  outputDirectory: 'dist',
  rewrites: [
    { source: '/api/:path*', destination: `${BACKEND}/api/:path*` },
    { source: '/actuator/health', destination: `${BACKEND}/actuator/health` },
    { source: '/((?!api/|actuator/).*)', destination: '/index.html' },
  ],
  headers: [
    { source: '/api/:path*', headers: sinCache() },
    { source: '/actuator/health', headers: sinCache() },
    {
      source: '/assets/(.*)',
      headers: [{ key: 'Cache-Control', value: 'public, max-age=31536000, immutable' }],
    },
    {
      source: '/(.*)',
      headers: [
        { key: 'X-Content-Type-Options', value: 'nosniff' },
        { key: 'X-Frame-Options', value: 'DENY' },
        { key: 'Referrer-Policy', value: 'strict-origin-when-cross-origin' },
        { key: 'Permissions-Policy', value: 'camera=(), microphone=(), geolocation=(), payment=()' },
      ],
    },
  ],
}

export default config
