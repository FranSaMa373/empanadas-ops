import type { DiaSemana, IntervaloJornada } from './pedidosApi'

/** Texts and defaults of the week's opening hours (S15). */

export const NOMBRE_DIA: Record<DiaSemana, string> = {
  LUNES: 'Lunes',
  MARTES: 'Martes',
  MIERCOLES: 'Miércoles',
  JUEVES: 'Jueves',
  VIERNES: 'Viernes',
  SABADO: 'Sábado',
  DOMINGO: 'Domingo',
}

/** "19:00" + minutes, capped at 23:45 (a day's hours stay in the day, D1). */
function sumar(hhmm: string, minutos: number): string {
  const [h, m] = hhmm.split(':').map(Number)
  const total = Math.min(h * 60 + m + minutos, 23 * 60 + 45)
  return `${String(Math.floor(total / 60)).padStart(2, '0')}:${String(total % 60).padStart(2, '0')}`
}

/** The interval "+" adds: 19:00–23:00 on a closed day, otherwise two hours after the last one ends. */
export function intervaloNuevo(intervalos: readonly IntervaloJornada[]): IntervaloJornada {
  const ultimo = intervalos[intervalos.length - 1]
  if (!ultimo?.hasta) return { desde: '19:00', hasta: '23:00' }
  return { desde: ultimo.hasta, hasta: sumar(ultimo.hasta, 120) }
}

/** "Abre 5 días por semana" / "Abre 1 día por semana" / "No abre ningún día". */
export function textoDiasQueAbre(dias: number): string {
  if (dias === 0) return 'No abre ningún día'
  return `Abre ${dias} ${dias === 1 ? 'día' : 'días'} por semana`
}
