import type { Ref } from 'react'
import { cn } from '../../../shared/lib/cn'
import { formatPesos } from '../../../shared/lib/dinero'
import { Button } from '../../../shared/ui/Button'
import { Field } from '../../../shared/ui/Field'
import type { CotizacionPedido } from '../pedidosApi'
import { IconoImprimir, IconoVolver } from './iconos'
import { nombresCombos, plural, totalCobrado } from './tomaPedido'

/** Step 2 (L14, S9): the customer's name and phone, both marked "Opcional" (S14 of ajustes-pedidos). */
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
    <section aria-label="Cliente" className="grid max-w-xl gap-3 sm:grid-cols-2">
      <Field
        ref={nombreRef}
        id="toma-nombre"
        label="Nombre"
        hint="Opcional"
        autoComplete="off"
        maxLength={60}
        value={nombre}
        onChange={(e) => onNombre(e.target.value)}
      />
      <Field
        id="toma-telefono"
        label="Teléfono"
        hint="Opcional"
        inputMode="tel"
        autoComplete="off"
        maxLength={30}
        value={telefono}
        onChange={(e) => onTelefono(e.target.value)}
      />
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
      className="dinero flex flex-wrap items-baseline gap-x-6 gap-y-0.5 rounded-panel bg-wash/60 px-3 py-2 text-sm"
    >
      <p>
        <strong className="text-base font-semibold">{plural(cantidad, 'empanada')}</strong>{' '}
        <span className="text-soft">
          · {horno} horno · {plural(fritas, 'frita')}
        </span>
      </p>
      <p className="text-base font-semibold">Total {formatPesos(totalCobrado(cantidad, cotizacion, sinCombo))}</p>
      <p className="text-soft">{textoCombo(cotizacion, cotizacionFallo, sinCombo)}</p>
    </section>
  )
}

function textoCombo(cotizacion: CotizacionPedido | undefined, fallo: boolean, sinCombo: boolean): string {
  if (!cotizacion) return fallo ? 'Sin precio: se calcula al guardar.' : 'Calculando…'
  if (cotizacion.limiteSuperado || cotizacion.combos.length === 0) return 'Sin combo'
  if (sinCombo) return 'Por unidad, sin combo'
  return `${nombresCombos(cotizacion)} · ahorra ${formatPesos(cotizacion.ahorro)}`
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
    <div data-pie-toma className="mt-auto flex flex-wrap items-center gap-x-4 gap-y-2 border-t border-line pt-2.5">
      <Button variant="secondary" onClick={onVolver} disabled={imprimiendo}>
        <IconoVolver className="size-4.5" />
        Volver
      </Button>
      {/* S14 of ajustes-pedidos: why it is blocked shows on phones too, one short line above the buttons. */}
      {falta && (
        <p id="toma-falta" className="min-w-0 truncate text-sm text-accent max-sm:order-first max-sm:basis-full sm:ml-auto">
          {falta}
        </p>
      )}
      <Button
        aria-disabled={bloqueado}
        aria-describedby={falta ? 'toma-falta' : undefined}
        onClick={() => !bloqueado && onImprimir()}
        className={cn('px-4 max-sm:flex-1', !falta && 'sm:ml-auto')}
      >
        <IconoImprimir className="size-4.5" />
        {imprimiendo ? 'Imprimiendo…' : 'Imprimir comanda'}
        <kbd className="rounded-sm border border-current/50 px-1 text-xs font-normal pointer-coarse:hidden">Ctrl+P</kbd>
      </Button>
    </div>
  )
}
