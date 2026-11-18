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
import { Select } from '../../shared/ui/Select'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { IconoMas } from '../../shared/ui/icons'
import { useDialogo } from '../../shared/ui/useDialogo'
import { LineaMovimiento, type FilaMovimiento, type ItemMovimiento } from './LineaMovimiento'
import { cantidadDe, useRegistrarMovimientos, useSaldos, type LineaNueva } from './queries'
import type { Operacion, SaldoItem, TipoItem } from './stockApi'
import { etiquetaOperacion, parseStock } from './stockVista'

/** The backend's limit (StockService.MAXIMO_LINEAS). */
const LINEAS_MAXIMAS = 100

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

const filaVacia = (clave: number): FilaMovimiento => ({
  clave,
  itemId: '',
  cantidad: '',
  motivo: '',
  usarInsumos: false,
  visto: 0,
})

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
          {filas.map((fila, indice) => (
            <LineaMovimiento
              key={fila.clave}
              fila={fila}
              indice={indice}
              items={items}
              elegidos={elegidos}
              operacion={operacion}
              empanadas={empanadas}
              error={intentado ? errores[indice] : null}
              puedeQuitar={filas.length > 1}
              onCambiar={(cambios) => cambiarFila(fila.clave, cambios)}
              onElegirItem={(itemId) => elegirItem(fila.clave, itemId)}
              onQuitar={() => quitarFila(fila.clave)}
            />
          ))}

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
