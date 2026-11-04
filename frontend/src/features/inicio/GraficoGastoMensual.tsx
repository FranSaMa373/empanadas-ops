import { useLayoutEffect, useRef, useState } from 'react'
import { formatPesos } from '../../shared/lib/dinero'
import type { GastoMensual } from '../abastecimiento/comprasVista'

type Props = { datos: GastoMensual[] }

const ALTO = 220
const MARGEN = { arriba: 22, derecha: 8, abajo: 26, izquierda: 52 }

const compacto = new Intl.NumberFormat('es-AR', { notation: 'compact', maximumFractionDigits: 1 })
const formatoMes = new Intl.DateTimeFormat('es-AR', { month: 'short' })
const formatoMesLargo = new Intl.DateTimeFormat('es-AR', { month: 'long', year: 'numeric' })

/** "2026-11" -> a local Date on the 1st (a calendar month, so no time-zone shift matters). */
function fechaDeMes(clave: string): Date {
  const [anio, mes] = clave.split('-').map(Number)
  return new Date(anio, mes - 1, 1)
}

/** A round upper bound and ticks for the axis, in pesos. */
function escala(maximo: number): { tope: number; marcas: number[] } {
  if (maximo <= 0) return { tope: 1, marcas: [0] }
  const magnitud = 10 ** Math.floor(Math.log10(maximo))
  const paso = [0.5, 1, 2, 2.5, 5, 10].map((m) => m * magnitud).find((p) => maximo / p <= 5) ?? magnitud * 10
  const tope = Math.ceil(maximo / paso) * paso
  const marcas: number[] = []
  for (let i = 0; i * paso <= tope + paso / 2; i++) marcas.push(i * paso)
  return { tope, marcas }
}

/** Monthly spend as an SVG bar chart, sized to its container so text keeps its real pixel size. */
export function GraficoGastoMensual({ datos }: Props) {
  const contenedor = useRef<HTMLDivElement>(null)
  const [ancho, setAncho] = useState(320)

  useLayoutEffect(() => {
    const elemento = contenedor.current
    if (!elemento) return
    const medir = () => setAncho(Math.max(240, Math.floor(elemento.clientWidth)))
    medir()
    const observador = new ResizeObserver(medir)
    observador.observe(elemento)
    return () => observador.disconnect()
  }, [])

  const { tope, marcas } = escala(Math.max(...datos.map((d) => d.centavos / 100)))
  const areaAncho = ancho - MARGEN.izquierda - MARGEN.derecha
  const areaAlto = ALTO - MARGEN.arriba - MARGEN.abajo
  const banda = areaAncho / datos.length
  const barra = Math.min(40, banda * 0.55)
  const y = (pesos: number) => MARGEN.arriba + areaAlto - (pesos / tope) * areaAlto
  const conValores = banda >= 60

  const resumen = datos
    .map((d) => `${formatoMesLargo.format(fechaDeMes(d.mes))}: ${formatPesos(d.centavos)}`)
    .join('; ')

  return (
    <figure>
      <div ref={contenedor} className="w-full">
        <svg width={ancho} height={ALTO} viewBox={`0 0 ${ancho} ${ALTO}`} role="img" aria-label={`Gasto por mes. ${resumen}.`} className="block">
          {marcas.map((valor) => (
            <g key={valor}>
              <line x1={MARGEN.izquierda} x2={ancho - MARGEN.derecha} y1={y(valor)} y2={y(valor)} className="stroke-line" strokeWidth={1} />
              <text x={MARGEN.izquierda - 8} y={y(valor) + 4} textAnchor="end" className="dinero fill-soft" fontSize={12}>
                {valor === 0 ? '0' : `$ ${compacto.format(valor)}`}
              </text>
            </g>
          ))}

          {datos.map((d, i) => {
            const pesos = d.centavos / 100
            const x = MARGEN.izquierda + banda * i + (banda - barra) / 2
            const actual = i === datos.length - 1
            const alto = Math.max(pesos > 0 ? 2 : 0, y(0) - y(pesos))
            return (
              <g key={d.mes}>
                <rect x={x} y={y(0) - alto} width={barra} height={alto} rx={3} className={actual ? 'fill-bordo' : 'fill-tan'} />
                {conValores && pesos > 0 && (
                  <text x={x + barra / 2} y={y(0) - alto - 6} textAnchor="middle" className="dinero fill-ink" fontSize={12} fontWeight={600}>
                    {`$ ${compacto.format(pesos)}`}
                  </text>
                )}
                <text x={x + barra / 2} y={ALTO - 8} textAnchor="middle" className={actual ? 'fill-ink' : 'fill-soft'} fontSize={12} fontWeight={actual ? 600 : 400}>
                  {formatoMes.format(fechaDeMes(d.mes)).replace('.', '')}
                </text>
              </g>
            )
          })}
        </svg>
      </div>

      <figcaption className="mt-2 flex flex-wrap gap-x-4 gap-y-1 text-xs text-soft">
        <span className="inline-flex items-center gap-1.5">
          <span aria-hidden="true" className="size-2.5 rounded-sm bg-tan" />
          Meses anteriores
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span aria-hidden="true" className="size-2.5 rounded-sm bg-bordo" />
          Mes en curso
        </span>
      </figcaption>

      <table className="sr-only">
        <caption>Gasto por mes, últimos {datos.length} meses</caption>
        <thead>
          <tr>
            <th scope="col">Mes</th>
            <th scope="col">Gasto</th>
            <th scope="col">Compras</th>
          </tr>
        </thead>
        <tbody>
          {datos.map((d) => (
            <tr key={d.mes}>
              <th scope="row">{formatoMesLargo.format(fechaDeMes(d.mes))}</th>
              <td>{formatPesos(d.centavos)}</td>
              <td>{d.compras}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </figure>
  )
}
