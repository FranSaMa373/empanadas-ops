import type { Ref } from 'react'
import { formatPesos } from '../../../shared/lib/dinero'
import type { CotizacionPedido } from '../pedidosApi'
import { IconoImprimir, IconoVolver } from './iconos'
import { nombresCombos, plural, totalCobrado } from './tomaPedido'

const campo =
  'min-h-14 w-full rounded-control border border-line-strong bg-panel px-3 text-[20px] text-ink placeholder:text-soft hover:border-soft focus-visible:border-accent'

/** Step 2 (L14, S9): the customer's name and phone, both optional. */
export function ClienteToma({
  nombre,
  telefono,
  nombreRef,
  onNombre,
  onTelefono,
}: {
  nombre: string
  telefono: string
  nombreRef: Ref<HTMLInputElement>
  onNombre: (nombre: string) => void
  onTelefono: (telefono: string) => void
}) {
  return (
    <section aria-label="Cliente" className="grid max-w-[56rem] grid-cols-2 gap-4">
      <div>
        <label htmlFor="toma-nombre" className="mb-0.5 block text-[16px] font-semibold">
          Nombre <span className="font-normal text-soft">(opcional)</span>
        </label>
        <input
          ref={nombreRef}
          id="toma-nombre"
          autoComplete="off"
          maxLength={60}
          placeholder="Ej.: María"
          className={campo}
          value={nombre}
          onChange={(e) => onNombre(e.target.value)}
        />
      </div>
      <div>
        <label htmlFor="toma-telefono" className="mb-0.5 block text-[16px] font-semibold">
          Teléfono <span className="font-normal text-soft">(opcional)</span>
        </label>
        <input
          id="toma-telefono"
          inputMode="tel"
          autoComplete="off"
          maxLength={30}
          placeholder="Ej.: 351 555-1234"
          className={campo}
          value={telefono}
          onChange={(e) => onTelefono(e.target.value)}
        />
      </div>
    </section>
  )
}

/** Step 2 (L14): what step 1 left, read only — count, total and the combo. "Volver" changes it. */
export function ResumenToma({
  horno,
  fritas,
  cotizacion,
  cotizacionFallo,
  sinCombo,
}: {
  horno: number
  fritas: number
  cotizacion: CotizacionPedido | undefined
  cotizacionFallo: boolean
  sinCombo: boolean
}) {
  const cantidad = horno + fritas
  return (
    <section
      aria-label="Resumen del pedido"
      data-resumen-toma
      className="flex flex-wrap items-center gap-x-8 gap-y-1 rounded-panel bg-wash px-4 py-2.5"
    >
      <p className="dinero text-[20px] font-bold">
        {plural(cantidad, 'empanada')}{' '}
        <span className="text-[16px] font-normal text-soft">
          · {horno} al horno · {plural(fritas, 'frita')}
        </span>
      </p>
      <p className="dinero text-[20px] font-bold">
        Total {formatPesos(totalCobrado(cantidad, cotizacion, sinCombo))}
      </p>
      <p className="dinero text-[16px] text-soft">{textoCombo(cotizacion, cotizacionFallo, sinCombo)}</p>
    </section>
  )
}

function textoCombo(cotizacion: CotizacionPedido | undefined, fallo: boolean, sinCombo: boolean): string {
  if (!cotizacion) return fallo ? 'No se pudo calcular el precio: se calcula al guardar.' : 'Calculando el precio…'
  if (cotizacion.limiteSuperado || cotizacion.combos.length === 0) return 'Sin combo: se cobra por unidad'
  if (sinCombo) return 'Cobrando por unidad (sacaste el combo)'
  return `Se aplicó: ${nombresCombos(cotizacion)} · ahorra ${formatPesos(cotizacion.ahorro)}`
}

/** Footer of step 2: "Volver" keeps everything; "Imprimir comanda" waits for a time or Mostrador (S1). */
export function PieRetiro({
  falta,
  imprimiendo,
  onVolver,
  onImprimir,
}: {
  /** What still blocks printing; '' = ready. */
  falta: string
  imprimiendo: boolean
  onVolver: () => void
  onImprimir: () => void
}) {
  const bloqueado = falta !== '' || imprimiendo
  return (
    <div data-pie-toma className="mt-auto flex items-center gap-5 border-t-2 border-ink pt-2">
      <button
        type="button"
        onClick={onVolver}
        disabled={imprimiendo}
        className="inline-flex min-h-14 flex-none items-center justify-center gap-1.5 rounded-control border border-line-strong bg-panel px-4 text-[20px] font-semibold transition-colors duration-150 hover:bg-wash disabled:cursor-not-allowed disabled:opacity-50"
      >
        <IconoVolver />
        Volver
      </button>
      <div className="ml-auto flex items-center gap-3">
        {falta && (
          <p id="toma-falta" className="max-w-72 text-[16px] font-semibold text-accent">
            {falta}
          </p>
        )}
        <button
          type="button"
          aria-disabled={bloqueado}
          aria-describedby={falta ? 'toma-falta' : undefined}
          onClick={() => !bloqueado && onImprimir()}
          className="inline-flex min-h-17 items-center justify-center gap-1.5 rounded-control bg-bordo px-5.5 text-[22px] font-semibold text-white transition-colors duration-150 hover:bg-bordo-strong aria-disabled:cursor-not-allowed aria-disabled:opacity-50"
        >
          <IconoImprimir />
          {imprimiendo ? 'Imprimiendo…' : 'Imprimir comanda'}
          <kbd className="rounded border border-current px-1 text-[14px] font-normal">Ctrl+P</kbd>
        </button>
      </div>
    </div>
  )
}
