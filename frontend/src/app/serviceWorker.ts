/**
 * Registers /sw.js (S4, S6): it only keeps the app's own files so the app opens without
 * connection; the data comes from the saved query cache, never from the worker. Production
 * builds only: the dev server (HMR) never gets a worker. Not installable: there is no manifest.
 *
 * A new deploy ships a new sw.js; the browser checks it on every load (updateViaCache 'none'),
 * when the tab comes back and when the connection returns. The new worker takes over at once and
 * pages are always fetched from the network first, so the next reload runs the new version.
 */
export function registrarServiceWorker(): void {
  if (!import.meta.env.PROD || !('serviceWorker' in navigator)) return

  window.addEventListener('load', () => {
    navigator.serviceWorker
      .register('/sw.js', { scope: '/', updateViaCache: 'none' })
      .then((registro: ServiceWorkerRegistration | undefined) => {
        // Some browsers with workers blocked resolve without a registration.
        if (!registro) return
        const revisar = () => {
          if (navigator.onLine) void registro.update().catch(() => undefined)
        }
        window.addEventListener('online', revisar)
        document.addEventListener('visibilitychange', () => {
          if (document.visibilityState === 'visible') revisar()
        })
      })
      .catch(() => {
        // Without a worker the app still works online; only opening offline is lost.
      })
  })
}
