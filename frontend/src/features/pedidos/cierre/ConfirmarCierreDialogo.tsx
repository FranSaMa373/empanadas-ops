import { formatPesos } from '../../../shared/lib/dinero'
import { formatFecha } from '../../../shared/lib/fechas'
import { mensajeDeError } from '../../../shared/lib/errores'
import { Alert } from '../../../shared/ui/Alert'
import { Button } from '../../../shared/ui/Button'
import { CuerpoDialog, Dialog, PieDialog } from '../../../shared/ui/Dialog'
import type { CierreCajaVista } from './cierreApi'
import { textoDiferencia } from './cierreVista'

type Props = {
  vista: CierreCajaVista
  contadoMp: number
  contadoEfectivo: number
  cerrando: boolean
  error: unknown
  onConfirmar: () => void
  onVolver: () => void
}

/**
 * Last look before closing the cash (S7): closing is final, so it shows the orders still unpaid
 * (after the close they can no longer be charged) and what was expected against what was counted.
 */
export function ConfirmarCierreDialogo({ vista, contadoMp, contadoEfectivo, cerrando, error, onConfirmar, onVolver }: Props) {
  const filas = [
    { medio: 'Mercado Pago', esperado: vista.esperadoMp, contado: contadoMp },
    { medio: 'Efectivo', esperado: vista.esperadoEfectivo, contado: contadoEfectivo },
    { medio: 'Total', esperado: vista.esperadoTotal, contado: contadoMp + contadoEfectivo },
  ]
  return (
    <Dialog titulo={`¿Cerrar la caja del ${formatFecha(vista.fecha)}?`} onCerrar={onVolver}>
      <CuerpoDialog className="space-y-4">
        <p className="font-semibold">
          El cierre es definitivo: después no se pueden cobrar ni anular cobros de los pedidos de ese día.
        </p>
        {vista.sinCobrar.length > 0 ? (
          <div className="rounded-panel border border-accent/30 bg-accent-wash px-3.5 py-3 text-accent">
            <p className="font-semibold">
              {vista.sinCobrar.length === 1
                ? 'Queda 1 pedido sin cobrar'
                : `Quedan ${vista.sinCobrar.length} pedidos sin cobrar`}{' '}
              (<span className="dinero">{formatPesos(vista.totalSinCobrar)}</span>):
            </p>
            <ul className="mt-1 text-sm" aria-label="Pedidos sin cobrar">
              {vista.sinCobrar.map((p) => (
                <li key={p.id}>
                  N° {p.numero} · {p.nombre?.trim() || 'Sin nombre'} ·{' '}
                  <span className="dinero">{formatPesos(p.total)}</span>
                </li>
              ))}
            </ul>
          </div>
        ) : (
          <p className="text-soft">No quedan pedidos sin cobrar.</p>
        )}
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
                <td className="dinero py-2.5 text-right">{textoDiferencia(f.contado - f.esperado)}</td>
              </tr>
            ))}
          </tbody>
        </table>
        {error != null && <Alert>{mensajeDeError(error)}</Alert>}
      </CuerpoDialog>
      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2.5 sm:flex-row">
          <Button variant="secondary" onClick={onVolver} disabled={cerrando} data-autofocus>
            Volver
          </Button>
          <Button onClick={onConfirmar} disabled={cerrando}>
            {cerrando ? 'Cerrando…' : 'Cerrar caja'}
          </Button>
        </div>
      </PieDialog>
    </Dialog>
  )
}
