import { useId, useRef, useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import { ApiError } from '../../api/client'
import { mensajeDeError } from '../../shared/lib/errores'
import { useCerrarModal } from '../../shared/lib/useCerrarModal'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { CuerpoDialog, Dialog, PieDialog } from '../../shared/ui/Dialog'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Input } from '../../shared/ui/Input'
import { Select } from '../../shared/ui/Select'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { Tooltip } from '../../shared/ui/Tooltip'
import { IconoMas, IconoQuitar } from '../../shared/ui/icons'
import { useDialogo } from '../../shared/ui/useDialogo'
import type { UnidadBase } from '../abastecimiento/abastecimientoApi'
import { nombreUnidad } from '../abastecimiento/unidades'
import { cantidadDe, useRegistrarMovimientos, useSaldos, type LineaNueva } from './queries'
import type { Operacion, SaldoItem, TipoItem } from './stockApi'
import { etiquetaOperacion, formatStock, parseStock } from './stockVista'

const MOTIVO_MAXIMO = 200
/** The backend's limit (StockService.MAXIMO_LINEAS). */
const LINEAS_MAXIMAS = 100

/** What the dialog needs to know about a supply or an empanada. */
export type ItemMovimiento = {
  id: number
  nombre: string
  /** Null = an empanada: whole units. */
  unidad: UnidadBase | null
  /** An empanada without recipe cannot go up (the backend refuses): it is not offered for an Ingreso. */
  sinReceta: boolean
}

type Props = {
  tipo: TipoItem
  /** The tab's ledger: where the dialog goes back to. */
  lista: string
  /** The items to offer (active ones); undefined while they load. */
  items: ItemMovimiento[] | undefined
  /** The items failed to load. */
  error: unknown
  onReintentar: () => void
}

/**
 * Route /insumos/movimientos/nuevo or /productos/movimientos/nuevo: several items of the tab in
 * one request, all saved or none. One operation for the whole list (the user's choice, L16); the
 * API takes it per line, so the form sends it on each one.
 */
export function NuevoMovimientoDialogo({ tipo, lista, items, error, onReintentar }: Props) {
  const cerrar = useCerrarModal(lista)
  // Asked again on open (staleTime 0): each line shows, and an Ajuste sends, the current balance.
  const saldos = useSaldos(tipo)

  return (
    <Dialog
      titulo="Nuevo movimiento"
      descripcion={
        tipo === 'INSUMO'
          ? 'Uno o varios insumos en un solo paso: se guardan todos o ninguno.'
          : 'Una o varias empanadas en un solo paso: se guardan todas o ninguna.'
      }
      ancho="lg"
      onCerrar={cerrar}
    >
      {error != null ? (
        <SoloCerrar onCerrar={cerrar}>
          <ErrorState
            error={error}
            title={tipo === 'INSUMO' ? 'No se pudieron cargar los insumos' : 'No se pudieron cargar los productos'}
            onRetry={onReintentar}
          />
        </SoloCerrar>
      ) : saldos.isError ? (
        <SoloCerrar onCerrar={cerrar}>
          <ErrorState error={saldos.error} title="No se pudo cargar el stock" onRetry={() => void saldos.refetch()} />
        </SoloCerrar>
      ) : !items || !saldos.data ? (
        <CuerpoDialog>
          <Cargando etiqueta="Cargando…">
            <Esqueleto className="h-48 w-full" />
          </Cargando>
        </CuerpoDialog>
      ) : items.length === 0 ? (
        <SoloCerrar onCerrar={cerrar}>
          <EmptyState title={tipo === 'INSUMO' ? 'No hay insumos activos' : 'No hay productos activos'}>
            {tipo === 'INSUMO' ? 'Creá un insumo en la pestaña Insumos.' : 'Creá un producto en la pestaña Productos.'}
          </EmptyState>
        </SoloCerrar>
      ) : (
        <NuevoMovimientoForm
          tipo={tipo}
          items={items}
          saldos={saldos.data}
          refrescarSaldos={async () => (await saldos.refetch()).data}
        />
      )}
    </Dialog>
  )
}

function SoloCerrar({ onCerrar, children }: { onCerrar: () => void; children: ReactNode }) {
  return (
    <>
      <CuerpoDialog>{children}</CuerpoDialog>
      <PieDialog>
        <span />
        <Button variant="secondary" onClick={onCerrar}>
          Cerrar
        </Button>
      </PieDialog>
    </>
  )
}

type FilaMovimiento = {
  clave: number
  itemId: string
  cantidad: string
  motivo: string
  usarInsumos: boolean
  /** The balance shown when the item was chosen: what an Ajuste sends as `visto`. */
  visto: number
}

const filaVacia = (clave: number): FilaMovimiento => ({ clave, itemId: '', cantidad: '', motivo: '', usarInsumos: false, visto: 0 })

type FormProps = {
  tipo: TipoItem
  items: ItemMovimiento[]
  saldos: SaldoItem[]
  /** Asks the balances again (after a 409) and returns them. */
  refrescarSaldos: () => Promise<SaldoItem[] | undefined>
}

/**
 * The operation on top, then one line per item: the item, the quantity (for an Ajuste, the stock
 * counted), a reason for Ingreso / Egreso and, for empanadas coming in, "Usar insumos actuales"
 * (unchecked by default). Each line freezes the balance it shows when its item is chosen; an
 * Ajuste sends it as `visto`, and if the stock moved meanwhile the backend answers 409, nothing
 * is saved and the lines show the current balance for the next try.
 */
function NuevoMovimientoForm({ tipo, items, saldos, refrescarSaldos }: FormProps) {
  const { marcarSucio, solicitarCierre, cerrar } = useDialogo()
  const registrar = useRegistrarMovimientos(tipo)
  const idOperacion = useId()
  const [operacion, setOperacion] = useState<Operacion>('INGRESO')
  const [filas, setFilas] = useState<FilaMovimiento[]>(() => [filaVacia(0)])
  const [intentado, setIntentado] = useState(false)
  const siguienteClave = useRef(1)

  const empanadas = tipo === 'PRODUCTO'
  const nombreItem = empanadas ? 'producto' : 'insumo'
  const porId = new Map(items.map((i) => [String(i.id), i]))
  const elegidos = new Set(filas.map((f) => f.itemId).filter(Boolean))
  const ajuste = operacion === 'AJUSTE'
  const sinRecetaBloquea = empanadas && operacion === 'INGRESO'

  const errores = filas.map((fila) => {
    const item = porId.get(fila.itemId)
    if (!item) return `Elegí un ${nombreItem}`
    if (sinRecetaBloquea && item.sinReceta) return 'No tiene receta: no se le puede agregar stock'
    if (parseStock(fila.cantidad, { entera: empanadas, cero: ajuste }) == null) {
      if (empanadas) return ajuste ? 'Un número entero, de 0 en adelante' : 'Un número entero, mayor a cero'
      return ajuste ? 'Un número de 0 en adelante, hasta 4 decimales' : 'Un número mayor a cero, hasta 4 decimales'
    }
    return null
  })
  const valido = errores.every((e) => e == null)

  function cambiarFila(clave: number, cambios: Partial<FilaMovimiento>) {
    marcarSucio()
    setFilas((actuales) => actuales.map((f) => (f.clave === clave ? { ...f, ...cambios } : f)))
  }
  function elegirItem(clave: number, itemId: string) {
    cambiarFila(clave, { itemId, usarInsumos: false, visto: itemId ? cantidadDe(saldos, Number(itemId)) : 0 })
  }
  function agregarFila() {
    marcarSucio()
    setFilas((actuales) => [...actuales, filaVacia(siguienteClave.current++)])
  }
  function quitarFila(clave: number) {
    marcarSucio()
    setFilas((actuales) => actuales.filter((f) => f.clave !== clave))
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setIntentado(true)
    if (!valido) return
    const lineas: LineaNueva[] = filas.map((fila) => ({
      itemId: Number(fila.itemId),
      operacion,
      cantidad: parseStock(fila.cantidad, { entera: empanadas, cero: ajuste })!,
      visto: ajuste ? fila.visto : undefined,
      motivo: ajuste ? undefined : fila.motivo.trim() || undefined,
      usarInsumos: empanadas && operacion === 'INGRESO' ? fila.usarInsumos : undefined,
    }))
    try {
      await registrar.mutateAsync(lineas)
      cerrar()
    } catch (error) {
      // Rendered from registrar.error below. On a 409 the next try starts from the current balances.
      if (error instanceof ApiError && error.status === 409) {
        const actuales = await refrescarSaldos()
        if (actuales) {
          setFilas((previas) =>
            previas.map((f) => (f.itemId ? { ...f, visto: cantidadDe(actuales, Number(f.itemId)) } : f)),
          )
        }
      }
    }
  }

  const libres = items.filter((i) => !elegidos.has(String(i.id)) && !(sinRecetaBloquea && i.sinReceta))
  const puedeAgregar = libres.length > 0 && filas.length < LINEAS_MAXIMAS
  const algunoSinReceta = sinRecetaBloquea && items.some((i) => i.sinReceta)

  return (
    <form onSubmit={handleSubmit} noValidate className="flex min-h-0 flex-1 flex-col">
      <CuerpoDialog className="space-y-4">
        <div className="max-w-xs space-y-1">
          <label htmlFor={idOperacion} className="block text-sm font-semibold">
            Operación
          </label>
          <Select
            id={idOperacion}
            data-autofocus
            value={operacion}
            aria-describedby={`${idOperacion}-ayuda`}
            onChange={(e) => {
              marcarSucio()
              setOperacion(e.target.value as Operacion)
            }}
          >
            {(Object.keys(etiquetaOperacion) as Operacion[]).map((o) => (
              <option key={o} value={o}>
                {etiquetaOperacion[o]}
              </option>
            ))}
          </Select>
          <p id={`${idOperacion}-ayuda`} className="text-sm text-soft">
            {ajuste
              ? 'Escribí el stock que contaste: la diferencia queda anotada como ingreso o egreso, con origen Ajuste.'
              : operacion === 'INGRESO'
                ? 'Lo que entra sin una compra.'
                : 'Lo que se usó, se tiró o se perdió.'}
          </p>
        </div>

        <fieldset className="space-y-3">
          <legend className="mb-2 text-sm font-semibold">{empanadas ? 'Productos' : 'Insumos'}</legend>
          {filas.map((fila, indice) => {
            const item = porId.get(fila.itemId)
            const error = intentado ? errores[indice] : null
            const unidad = item ? (item.unidad ? nombreUnidad[item.unidad] : 'u') : ''
            const nombreFila = item?.nombre ?? `${nombreItem} ${indice + 1}`
            return (
              <div key={fila.clave} className="space-y-2 rounded-control border border-line p-3">
                <div className="grid grid-cols-[1fr_auto] items-start gap-2 sm:grid-cols-[1fr_10rem_auto]">
                  <div className="col-span-2 space-y-1 sm:col-span-1">
                    <label htmlFor={`item-${fila.clave}`} className="sr-only">
                      {empanadas ? 'Producto' : 'Insumo'} {indice + 1}
                    </label>
                    <Select
                      id={`item-${fila.clave}`}
                      value={fila.itemId}
                      onChange={(e) => elegirItem(fila.clave, e.target.value)}
                    >
                      <option value="">Elegí un {nombreItem}…</option>
                      {items
                        .filter((i) => String(i.id) === fila.itemId || !elegidos.has(String(i.id)))
                        .map((i) => (
                          // Shown but not choosable: the line explains why instead of the item vanishing.
                          <option key={i.id} value={i.id} disabled={sinRecetaBloquea && i.sinReceta}>
                            {i.nombre}
                            {sinRecetaBloquea && i.sinReceta ? ' (sin receta)' : ''}
                          </option>
                        ))}
                    </Select>
                    {item && (
                      <p className="text-sm text-soft">
                        Hay <span className="dinero font-semibold text-ink">{formatStock(fila.visto, item.unidad)}</span>
                      </p>
                    )}
                    {error && <p className="text-sm font-semibold text-danger">{error}</p>}
                  </div>
                  <div className="relative">
                    <label htmlFor={`cantidad-${fila.clave}`} className="sr-only">
                      {ajuste ? 'Stock contado' : 'Cantidad'} de {nombreFila}
                    </label>
                    <Input
                      id={`cantidad-${fila.clave}`}
                      inputMode={empanadas ? 'numeric' : 'decimal'}
                      autoComplete="off"
                      placeholder={ajuste ? 'Contado' : 'Cantidad'}
                      value={fila.cantidad}
                      onChange={(e) => cambiarFila(fila.clave, { cantidad: e.target.value })}
                      className="pr-9"
                    />
                    <span
                      aria-hidden="true"
                      className="pointer-events-none absolute top-1/2 right-3 -translate-y-1/2 text-sm text-soft"
                    >
                      {unidad}
                    </span>
                  </div>
                  <Tooltip texto={filas.length === 1 ? 'Hace falta al menos una línea' : 'Quitar'}>
                    <Button
                      variant="danger-quiet"
                      icono
                      aria-label={`Quitar ${nombreFila}`}
                      disabled={filas.length === 1}
                      onClick={() => quitarFila(fila.clave)}
                    >
                      <IconoQuitar className="size-4.5" />
                    </Button>
                  </Tooltip>
                </div>

                {!ajuste && (
                  <div>
                    <label htmlFor={`motivo-${fila.clave}`} className="sr-only">
                      Motivo de {nombreFila} (opcional)
                    </label>
                    <Input
                      id={`motivo-${fila.clave}`}
                      maxLength={MOTIVO_MAXIMO}
                      placeholder={operacion === 'INGRESO' ? 'Motivo (opcional)' : 'Motivo (opcional), ej: se echó a perder'}
                      value={fila.motivo}
                      onChange={(e) => cambiarFila(fila.clave, { motivo: e.target.value })}
                    />
                  </div>
                )}

                {empanadas && operacion === 'INGRESO' && item && !item.sinReceta && (
                  <div className="flex items-start gap-3">
                    <input
                      id={`usar-insumos-${fila.clave}`}
                      type="checkbox"
                      className="mt-0.5 size-5 shrink-0 cursor-pointer"
                      checked={fila.usarInsumos}
                      onChange={(e) => cambiarFila(fila.clave, { usarInsumos: e.target.checked })}
                    />
                    <label htmlFor={`usar-insumos-${fila.clave}`} className="min-w-0 cursor-pointer text-base">
                      <span className="block font-semibold">Usar insumos actuales</span>
                      <span className="block text-sm text-soft">
                        {fila.usarInsumos
                          ? 'Descuenta de cada insumo lo que lleva la receta. Si alguno no alcanza, no se guarda nada.'
                          : 'Sin el tilde, las empanadas entran sin descontar insumos.'}
                      </span>
                    </label>
                  </div>
                )}
              </div>
            )
          })}

          <div className="flex flex-wrap items-center gap-3">
            <Button variant="secondary" onClick={agregarFila} disabled={!puedeAgregar}>
              <IconoMas className="size-4" />
              Agregar {nombreItem}
            </Button>
            {!puedeAgregar && (
              <span className="text-sm text-soft">
                {filas.length >= LINEAS_MAXIMAS
                  ? `Hasta ${LINEAS_MAXIMAS} líneas por movimiento.`
                  : `Ya están todos los ${empanadas ? 'productos' : 'insumos'} que se pueden elegir.`}
              </span>
            )}
          </div>
          {algunoSinReceta && (
            <p className="text-sm text-soft">
              Los productos sin receta no se pueden ingresar: cargales la receta desde sus detalles.
            </p>
          )}
        </fieldset>

        {registrar.isError && <Alert>{mensajeDeError(registrar.error)}</Alert>}
      </CuerpoDialog>

      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={registrar.isPending}>
            {registrar.isPending ? 'Guardando…' : 'Guardar movimiento'}
          </Button>
        </div>
      </PieDialog>
    </form>
  )
}
