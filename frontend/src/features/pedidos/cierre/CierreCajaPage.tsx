import { useId, useState } from 'react'
import { formatPesos } from '../../../shared/lib/dinero'
import { formatFecha, formatInstante, hoyIso } from '../../../shared/lib/fechas'
import { Card } from '../../../shared/ui/Card'
import { ErrorState } from '../../../shared/ui/ErrorState'
import { Input } from '../../../shared/ui/Input'
import { Insignia } from '../../../shared/ui/Insignia'
import { GrillaKpis, Kpi } from '../../../shared/ui/Kpi'
import { PageHeader } from '../../../shared/ui/PageHeader'
import { PestaniasFinanzas } from '../../finanzas/PestaniasFinanzas'
import { Cargando, Esqueleto } from '../../../shared/ui/Skeleton'
import { IconoAlerta, IconoCobrar, IconoMoneda, IconoPagado } from '../../../shared/ui/icons'
import { etiquetaEstado, tituloPedido } from '../comandas/comandasVista'
import { useCierreCaja, type CierreCajaVista, type CierreRegistrado } from './cierreApi'
import { CierreForm } from './CierreForm'
import { textoDiferencia } from './cierreVista'

/**
 * Route /finanzas/cierre (S7, S14: Finanzas > Cierre de caja, owner only): how much there should be in Mercado Pago and in cash
 * (paid orders by method), what was counted, and the stored difference. Today by default; an
 * earlier day can be looked at or closed late.
 */
export function CierreCajaPage() {
  const idFecha = useId()
  const hoy = hoyIso()
  const [fecha, setFecha] = useState(hoy)
  const cierre = useCierreCaja(fecha)

  return (
    <>
      <PageHeader
        title="Finanzas"
        actions={
          <div className="flex items-center gap-2">
            <label htmlFor={idFecha} className="text-sm font-semibold">
              Día
            </label>
            <Input
              id={idFecha}
              type="date"
              className="w-auto"
              max={hoy}
              value={fecha}
              onChange={(e) => setFecha(e.target.value || hoy)}
            />
          </div>
        }
      />
      <PestaniasFinanzas />

      {cierre.isPending ? (
        <Cargando etiqueta="Cargando la caja…">
          <Esqueleto className="h-64 w-full" />
        </Cargando>
      ) : cierre.isError ? (
        <ErrorState error={cierre.error} title="No se pudo cargar la caja" onRetry={() => void cierre.refetch()} />
      ) : (
        <Contenido vista={cierre.data} esHoy={fecha === hoy} />
      )}
    </>
  )
}

function Contenido({ vista, esHoy }: { vista: CierreCajaVista; esHoy: boolean }) {
  const dia = esHoy ? 'hoy' : `el ${formatFecha(vista.fecha)}`
  return (
    <div className="space-y-4">
      <GrillaKpis columnas={3}>
        <Kpi etiqueta="Esperado Mercado Pago" valor={formatPesos(vista.esperadoMp)} icono={<IconoPagado className="size-4.5" />} />
        <Kpi etiqueta="Esperado efectivo" valor={formatPesos(vista.esperadoEfectivo)} icono={<IconoCobrar className="size-4.5" />} />
        <Kpi
          etiqueta="Total esperado"
          valor={formatPesos(vista.esperadoTotal)}
          icono={<IconoMoneda className="size-4.5" />}
          detalle={`${vista.cantidadPedidos} ${vista.cantidadPedidos === 1 ? 'pedido' : 'pedidos'} ${dia}, sin cancelados`}
        />
      </GrillaKpis>

      <section
        aria-labelledby="titulo-por-estado"
        className="flex flex-wrap items-center gap-x-3 gap-y-1.5 rounded-panel border border-line bg-panel px-3 py-2"
      >
        <h2 id="titulo-por-estado" className="text-xs font-medium text-soft">
          Pedidos por estado
        </h2>
        <ul className="flex flex-wrap gap-1.5">
          {vista.porEstado
            .filter((e) => e.estado !== 'EN_CAMINO' || e.cantidad > 0)
            .map((e) => (
              <li key={e.estado} className="inline-flex items-center gap-1.5 rounded-full bg-page px-2.5 py-0.5 text-sm">
                {etiquetaEstado[e.estado]}
                <span className="dinero font-semibold">{e.cantidad}</span>
              </li>
            ))}
        </ul>
      </section>

      {vista.sinCobrar.length > 0 && (
        <div className="flex items-start gap-2 rounded-panel border border-accent/25 bg-accent-wash px-3 py-2 text-sm text-accent">
          <IconoAlerta className="mt-0.5 size-4 shrink-0" />
          <div className="min-w-0">
            <p>
              <span className="font-semibold">
                {vista.sinCobrar.length === 1 ? '1 pedido sin cobrar' : `${vista.sinCobrar.length} pedidos sin cobrar`} (
                <span className="dinero">{formatPesos(vista.totalSinCobrar)}</span>)
              </span>
              {!vista.cierre && ': no entra en lo esperado.'}
            </p>
            <ul className="flex flex-wrap gap-x-3 text-xs" aria-label="Pedidos sin cobrar">
              {vista.sinCobrar.map((p) => (
                <li key={p.id}>
                  {tituloPedido(p)} · {etiquetaEstado[p.estado]} · <span className="dinero">{formatPesos(p.total)}</span>
                </li>
              ))}
            </ul>
          </div>
        </div>
      )}

      {vista.cierre ? <CierreGuardado cierre={vista.cierre} /> : <CierreForm key={vista.fecha} vista={vista} />}
    </div>
  )
}

/** The stored close: expected (when it was closed), counted and the difference in words. */
function CierreGuardado({ cierre }: { cierre: CierreRegistrado }) {
  const filas = [
    { medio: 'Mercado Pago', esperado: cierre.esperadoMp, contado: cierre.contadoMp, diferencia: cierre.diferenciaMp },
    {
      medio: 'Efectivo',
      esperado: cierre.esperadoEfectivo,
      contado: cierre.contadoEfectivo,
      diferencia: cierre.diferenciaEfectivo,
    },
    {
      medio: 'Total',
      esperado: cierre.esperadoMp + cierre.esperadoEfectivo,
      contado: cierre.contadoMp + cierre.contadoEfectivo,
      diferencia: cierre.diferenciaTotal,
    },
  ]
  return (
    <Card className="space-y-3">
      <div className="flex flex-wrap items-start justify-between gap-2">
        <div>
          <h2 className="text-base font-semibold">Caja cerrada</h2>
          <p className="text-sm text-soft">
            La cerró {cierre.cerradoPor} el {conPunto(formatInstante(cierre.creadoEn))}
          </p>
        </div>
        <Insignia tono="ok">Cerrada</Insignia>
      </div>
      <table className="w-full text-left">
        <caption className="sr-only">Esperado, contado y diferencia por medio de pago</caption>
        <thead>
          <tr className="border-b border-line text-xs font-semibold text-soft">
            <th scope="col" className="py-2.5 font-semibold">
              Medio
            </th>
            <th scope="col" className="py-2 text-right font-semibold">
              Esperado
            </th>
            <th scope="col" className="py-2 text-right font-semibold">
              Contado
            </th>
            <th scope="col" className="py-2 text-right font-semibold">
              Diferencia
            </th>
          </tr>
        </thead>
        <tbody>
          {filas.map((f) => (
            <tr key={f.medio} className={f.medio === 'Total' ? 'border-t border-line-strong font-semibold' : 'border-t border-line first:border-t-0'}>
              <th scope="row" className="py-2.5 font-semibold">
                {f.medio}
              </th>
              <td className="dinero py-2.5 text-right">{formatPesos(f.esperado)}</td>
              <td className="dinero py-2.5 text-right">{formatPesos(f.contado)}</td>
              <td className={f.diferencia < 0 ? 'dinero py-2.5 text-right font-semibold text-danger' : 'dinero py-2.5 text-right'}>
                {textoDiferencia(f.diferencia)}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
      {cierre.nota && (
        <p>
          <span className="font-semibold">Nota:</span> {cierre.nota}
        </p>
      )}
    </Card>
  )
}

/** Ends the sentence with one period: es-AR times already end in "a. m." / "p. m.". */
function conPunto(texto: string): string {
  return texto.endsWith('.') ? texto : `${texto}.`
}
