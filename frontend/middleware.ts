import { rewrite } from '@vercel/functions'

/**
 * Vercel Routing Middleware (https://vercel.com/docs/routing-middleware): proxies `/api` and the health
 * check to this installation's backend, read from the Vercel project's `BACKEND_URL` variable at
 * request time. No backend URL lives in the repo, and every installation (the shop, the demo, a new
 * shop) deploys the same code with its own variable. The browser keeps a single origin, so session
 * cookies and CSRF work as before. Static settings (security headers, SPA fallback) stay in vercel.json.
 */
export const config = {
  matcher: ['/api/:path*', '/actuator/health'],
}

export default function middleware(request: Request): Response {
  const backend = process.env.BACKEND_URL?.trim().replace(/\/+$/, '') ?? ''
  if (!backend.startsWith('https://')) {
    // Misconfigured project: answer clearly instead of proxying nowhere.
    return new Response('BACKEND_URL is missing or not https:// in this Vercel project.', { status: 500 })
  }
  const url = new URL(request.url)
  return rewrite(new URL(url.pathname + url.search, backend))
}
