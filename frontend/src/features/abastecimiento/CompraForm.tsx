import { useId, useState } from 'react'
import type { FormEvent } from 'react'
import { Link } from 'react-router'
import { cn } from '../../shared/lib/cn'
import { formatPesos, parsePesos } from '../../shared/lib/dinero'
import { hoyIso } from '../../shared/lib/fechas'
import { mensajeDeError } from '../../shared/lib/errores'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { CuerpoDialog, PieDialog } from '../../shared/ui/Dialog'
import { Field } from '../../shared/ui/Field'
import { useDialogo } from '../../shared/ui/useDialogo'
import { IconoMas } from '../../shared/ui/icons'
import type { Insumo, LineaCompra, NuevaCompra, UnidadCompra } from './abastecimientoApi'
import { columnasItem, ItemCompraFila } from './ItemCompraFila'
import { unidadesDeCompra } from './unidades'

/** What the person is typing: always strings, converted only on submit. */
export type LineaBorrador = {
  clave: number
  insumoId: string
  cantidad: string
  unidad: UnidadCompra | ''
  costo: string
}

// A plain counter, not crypto.randomUUID(): that API only exists on HTTPS or
// localhost, and the shop's tablet opens the app over plain HTTP on the LAN.
let siguienteClave = 1
const lineaVacia = (): LineaBorrador => ({ clave: siguienteClave++, insumoId: '', cantidad: '', unidad: '', costo: '' })

/** "1,5" or "1.5" -> 1.5; at most 4 decimals, like the column numeric(18,4). */
function parseCantidad(texto: string): number | null {
  const normalizado = texto.trim().replace(',', '.')
  if (!/^\d+(\.\d{1,4})?$/.test(normalizado)) return null
  const valor = Number(normalizado)
  return valor > 0 ? valor : null
}

type Props = {
  insumos: Insumo[]
  /** Pre-filled values (editing a purchase); a blank form otherwise. */
  inicial?: { fecha: string; proveedor: string; lineas: Omit<LineaBorrador, 'clave'>[] }
  textoGuardar: string
  guardando: boolean
  error: unknown
  onGuardar: (compra: NuevaCompra) => Promise<unknown>
}

/** The purchase form, meant to live inside <Dialog>: it marks the dialog dirty and closes it after saving. */
export function CompraForm({ insumos, inicial, textoGuardar, guardando, error, onGuardar }: Props) {
  const { marcarSucio, estaSucio, solicitarCierre, cerrar, puedeSalir } = useDialogo()
  const idAyuda = useId()
  const [fecha, setFecha] = useState(inicial?.fecha ?? hoyIso())
  const [proveedor, setProveedor] = useState(inicial?.proveedor ?? '')
  const [lineas, setLineas] = useState<LineaBorrador[]>(() =>
    inicial ? inicial.lineas.map((l) => ({ ...l, clave: siguienteClave++ })) : [lineaVacia()],
  )
  const [errorLocal, setErrorLocal] = useState<string | null>(null)

  const porId = new Map(insumos.map((i) => [String(i.id), i]))
  const total = lineas.reduce((suma, l) => suma + (parsePesos(l.costo) ?? 0), 0)

  function actualizar(clave: number, cambios: Partial<LineaBorrador>) {
    marcarSucio()
    setLineas((actuales) => actuales.map((l) => (l.clave === clave ? { ...l, ...cambios } : l)))
  }

  function elegirInsumo(clave: number, insumoId: string) {
    const insumo = porId.get(insumoId)
    // Preselect the most common unit for that supply (kg for grams, l for ml).
    actualizar(clave, { insumoId, unidad: insumo ? unidadesDeCompra[insumo.unidadBase][0] : '' })
  }

  /** Converts the draft into the API shape, or explains the first problem found. */
  function armarItems(): LineaCompra[] | string {
    const items: LineaCompra[] = []
    for (const [i, l] of lineas.entries()) {
      const item = `Ítem ${i + 1}`
      if (!l.insumoId || !l.unidad) return `${item}: elegí el insumo.`
      const cantidad = parseCantidad(l.cantidad)
      if (cantidad === null) return `${item}: la cantidad debe ser mayor a cero, con hasta 4 decimales.`
      const costoCentavos = parsePesos(l.costo)
      if (costoCentavos === null) return `${item}: el costo debe ser un monto mayor a cero (ej: 10.000 o 10000,50).`
      items.push({ insumoId: Number(l.insumoId), cantidad, unidad: l.unidad, costoCentavos })
    }
    return items
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setErrorLocal(null)

    // Editing and nothing was touched: there is nothing to save, so no request; just close.
    if (inicial && !estaSucio()) {
      cerrar()
      return
    }

    const items = armarItems()
    if (typeof items === 'string') {
      setErrorLocal(items)
      return
    }

    try {
      await onGuardar({ fecha, proveedor: proveedor.trim() || undefined, items })
      cerrar()
    } catch {
      // Rendered from `error` below; the form keeps what was typed.
    }
  }

  const usados = new Set(lineas.map((l) => l.insumoId))
  // A supply can appear only once per purchase (backend rule), so there can be at most one item per supply.
  const sinInsumosLibres = lineas.length >= insumos.length
  const ultimoItem = lineas.length === 1

  return (
    <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
      <CuerpoDialog className="space-y-5">
        <div className="grid gap-3 sm:grid-cols-2">
          <Field
            label="Fecha de la compra"
            type="date"
            required
            max={hoyIso()}
            value={fecha}
            data-autofocus
            onChange={(e) => {
              marcarSucio()
              setFecha(e.target.value)
            }}
          />
          <Field
            label="Proveedor (opcional)"
            placeholder="Ej: Mayorista Diarco"
            value={proveedor}
            onChange={(e) => {
              marcarSucio()
              setProveedor(e.target.value)
            }}
          />
        </div>

        <section aria-labelledby="titulo-items" className="space-y-2">
          <h3 id="titulo-items" className="text-lg font-semibold">
            Ítems de la compra
          </h3>

          {/* From 640px each item is one line: these are the column titles (the real labels stay on each field). */}
          <div aria-hidden="true" className={cn(columnasItem, 'border-b border-line pb-1.5 max-sm:hidden')}>
            {['Insumo', 'Cantidad', 'Unidad', 'Costo del ítem ($)'].map((titulo) => (
              <span key={titulo} className="text-xs font-semibold tracking-wider text-soft uppercase">
                {titulo}
              </span>
            ))}
          </div>

          {ultimoItem && (
            <span id={idAyuda} className="sr-only">
              Una compra necesita al menos un ítem
            </span>
          )}

          <div className="max-sm:divide-y max-sm:divide-line sm:space-y-2">
            {lineas.map((linea, i) => (
              <ItemCompraFila
                key={linea.clave}
                linea={linea}
                i={i}
                insumo={porId.get(linea.insumoId)}
                insumos={insumos}
                usados={usados}
                ultimoItem={ultimoItem}
                idAyuda={idAyuda}
                onElegirInsumo={elegirInsumo}
                onActualizar={actualizar}
                onQuitar={(clave) => {
                  marcarSucio()
                  setLineas((actuales) => actuales.filter((l) => l.clave !== clave))
                }}
              />
            ))}
          </div>

          <div className="flex flex-col items-start gap-2 pt-1 sm:flex-row sm:items-center sm:gap-3">
            <Button
              variant="secondary"
              disabled={sinInsumosLibres}
              aria-describedby={sinInsumosLibres ? `${idAyuda}-agregar` : undefined}
              onClick={() => {
                marcarSucio()
                setLineas((actuales) => [...actuales, lineaVacia()])
              }}
            >
              <IconoMas className="size-4" />
              Agregar ítem
            </Button>
            {sinInsumosLibres && (
              <p id={`${idAyuda}-agregar`} className="text-sm text-soft">
                Ya usaste todos los insumos cargados.{' '}
                <Link
                  to="/insumos/nuevo"
                  replace
                  className="font-semibold text-accent underline hover:text-bordo"
                  onClick={(event) => {
                    if (!puedeSalir()) event.preventDefault()
                  }}
                >
                  Creá uno nuevo en Insumos.
                </Link>
              </p>
            )}
          </div>
        </section>

        {(errorLocal || error != null) && <Alert>{errorLocal ?? mensajeDeError(error)}</Alert>}
      </CuerpoDialog>

      <PieDialog>
        <p className="flex items-baseline gap-3 text-sm font-semibold">
          Total
          <span className="dinero text-3xl font-semibold tracking-tight">{formatPesos(total)}</span>
        </p>
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={guardando}>
            {guardando ? 'Guardando…' : textoGuardar}
          </Button>
        </div>
      </PieDialog>
    </form>
  )
}
