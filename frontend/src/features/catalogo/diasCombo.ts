import type { ComboVista } from './catalogoApi'

/** A weekday as the backend sends it (java.time.DayOfWeek). */
export type DiaSemana = ComboVista['dias'][number]

/** Monday first, like the week on the wall: letter for the toggle, short and full names. */
export const DIAS: readonly { valor: DiaSemana; letra: string; corto: string; nombre: string }[] = [
  { valor: 'MONDAY', letra: 'L', corto: 'Lun', nombre: 'lunes' },
  { valor: 'TUESDAY', letra: 'M', corto: 'Mar', nombre: 'martes' },
  { valor: 'WEDNESDAY', letra: 'M', corto: 'Mié', nombre: 'miércoles' },
  { valor: 'THURSDAY', letra: 'J', corto: 'Jue', nombre: 'jueves' },
  { valor: 'FRIDAY', letra: 'V', corto: 'Vie', nombre: 'viernes' },
  { valor: 'SATURDAY', letra: 'S', corto: 'Sáb', nombre: 'sábado' },
  { valor: 'SUNDAY', letra: 'D', corto: 'Dom', nombre: 'domingo' },
]

/** In week order, whatever order they were picked in. */
export function ordenarDias(dias: readonly DiaSemana[]): DiaSemana[] {
  return DIAS.map((d) => d.valor).filter((v) => dias.includes(v))
}

/** "Mar, Mié" or "Todos los días" (no day marked = every day, ajustes S12). */
export function diasBreves(dias: readonly DiaSemana[]): string {
  if (dias.length === 0 || dias.length === DIAS.length) return 'Todos los días'
  return DIAS.filter((d) => dias.includes(d.valor))
    .map((d) => d.corto)
    .join(', ')
}
