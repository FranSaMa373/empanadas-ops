/**
 * Business dates ("2026-11-02") are calendar days, not instants.
 * new Date("2026-11-02") is parsed as UTC midnight, which in Argentina (UTC-3)
 * is still November 1st: never convert them to Date just to display them.
 */

/** "2026-11-02" -> "02/11/2026" */
export function formatFecha(isoDate: string): string {
  const [anio, mes, dia] = isoDate.split('-')
  return `${dia}/${mes}/${anio}`
}

/** Today as "yyyy-mm-dd" in the device's local time (the shop's time zone). */
export function hoyIso(): string {
  const hoy = new Date()
  const mes = String(hoy.getMonth() + 1).padStart(2, '0')
  const dia = String(hoy.getDate()).padStart(2, '0')
  return `${hoy.getFullYear()}-${mes}-${dia}`
}

/** Every date in the app reads like formatFecha: two-digit day and month, four-digit year ("06/11/2026"). */
const DIA = { day: '2-digit', month: '2-digit', year: 'numeric' } as const

/** "2026-11-03T14:05:00Z" -> "03/11/2026, 11:05 a. m." in local time (instants are fine to convert). */
export function formatInstante(iso: string): string {
  return new Intl.DateTimeFormat('es-AR', { ...DIA, hour: 'numeric', minute: '2-digit' }).format(new Date(iso))
}

/** "2026-11-03T14:05:00Z" -> "03/11/2026" (the local day only): tables show the day, details show the time too. */
export function formatDiaDeInstante(iso: string): string {
  return new Intl.DateTimeFormat('es-AR', DIA).format(new Date(iso))
}
