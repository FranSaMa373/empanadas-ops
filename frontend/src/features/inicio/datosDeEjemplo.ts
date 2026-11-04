import type { GastoMensual } from '../abastecimiento/comprasVista'

/*
 * TEMPORARY. Fixed example figures for the KPI panels (Compras, Inicio) and the
 * "Gasto por mes" chart, until the backend has a metrics endpoint. Every place
 * that shows them carries the "Datos de ejemplo" mark (<MarcaEjemplo />), so the
 * owner never takes them for his real numbers.
 *
 * To remove: delete this file, then follow the compile errors (ComprasPage,
 * HomePage) and drop the `ejemplo` marks there. Nothing else depends on it.
 */

/** KPI panels on Compras. Money in centavos, like the API. */
export const ejemploKpisCompras = {
  gastadoMesCentavos: 1_843_500_00,
  /** % vs last month. */
  variacion: 12.4,
  comprasMes: 14,
  proveedoresMes: 5,
  ultima: { fecha: '2026-10-30', totalCentavos: 214_800_00, proveedor: 'Mayorista Diarco' },
}

/** KPI panels on Inicio. */
export const ejemploKpisInicio = {
  gastoMesCentavos: 1_843_500_00,
  comprasMes: 14,
}

/** Six months of spending, oldest first; the last one is the current month. */
const GASTO_SEIS_MESES: Omit<GastoMensual, 'mes'>[] = [
  { centavos: 1_205_000_00, compras: 11 },
  { centavos: 1_382_400_00, compras: 12 },
  { centavos: 1_297_900_00, compras: 10 },
  { centavos: 1_561_300_00, compras: 13 },
  { centavos: 1_640_200_00, compras: 15 },
  { centavos: 1_843_500_00, compras: 14 },
]

function mesAnterior(clave: string): string {
  const [anio, mes] = clave.split('-').map(Number)
  return mes === 1 ? `${anio - 1}-12` : `${anio}-${String(mes - 1).padStart(2, '0')}`
}

/** The example chart, labelled with the six months ending at `hoyMes` ("2026-11"). */
export function ejemploGastoPorMes(hoyMes: string): GastoMensual[] {
  const meses = [hoyMes]
  while (meses.length < GASTO_SEIS_MESES.length) meses.unshift(mesAnterior(meses[0]))
  return meses.map((mes, i) => ({ mes, ...GASTO_SEIS_MESES[i] }))
}
