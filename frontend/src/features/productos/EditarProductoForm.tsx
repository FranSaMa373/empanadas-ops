import { useState } from 'react'
import type { FormEvent } from 'react'
import { ApiError } from '../../api/client'
import { mensajeDeError } from '../../shared/lib/errores'
import { nombreEnUso } from '../../shared/lib/texto'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { CuerpoDialog, PieDialog } from '../../shared/ui/Dialog'
import { Field } from '../../shared/ui/Field'
import { useDialogo } from '../../shared/ui/useDialogo'
import type { TarifaVista } from '../catalogo/catalogoApi'
import { useAsignarTarifa } from '../catalogo/queries'
import { SelectorTarifa } from '../catalogo/SelectorTarifa'
import { useAjustarProducto } from '../stock/queries'
import { formatStock, parseStock, stockParaEditar } from '../stock/stockVista'
import type { ProductoDetalle } from './productosApi'
import { AYUDA_NOMBRE_CORTO, errorNombreCorto } from './productosVista'
import { useRenombrarProducto } from './queries'

type Props = {
  producto: ProductoDetalle
  /** The other products (every status, see EditarProductoDialogo): a new name must not be taken. */
  productos: readonly { id: number; nombre: string }[]
  /** The balance when the dialog opened, in empanadas. */
  stock: number
  /** Asks the balance again (after a 409) and returns it. */
  refrescarStock: () => Promise<number>
  /** Every tarifa (the selector offers the active ones) and the product's current one. */
  tarifas: readonly TarifaVista[]
  tarifaId: number
}

/**
 * The body of "Editar producto" (EditarProductoDialogo). Name and stock count, like a supply: a
 * different number is sent with the balance seen when the dialog opened, and the backend records
 * the difference as an adjustment (409 if the balance moved meanwhile). Without a recipe the count
 * can only go down: the backend says so.
 */
export function EditarProductoForm({ producto, productos, stock, refrescarStock, tarifas, tarifaId: tarifaActual }: Props) {
  const { marcarSucio, estaSucio, solicitarCierre, cerrar } = useDialogo()
  const renombrar = useRenombrarProducto(producto.id)
  const ajustar = useAjustarProducto(producto.id)
  const asignar = useAsignarTarifa()
  const [tarifaId, setTarifaId] = useState(tarifaActual)
  // The tarifa saved so far: a retry only resends it if it still differs.
  const [tarifaGuardada, setTarifaGuardada] = useState(tarifaActual)
  // Something before the tarifa was saved but the tarifa was not: see handleSubmit.
  const [tarifaSinGuardar, setTarifaSinGuardar] = useState(false)
  const [nombre, setNombre] = useState(producto.nombre)
  const [nombreCorto, setNombreCorto] = useState(producto.nombreCorto ?? '')
  const [errorCorto, setErrorCorto] = useState<string | null>(null)
  // The balance the person is editing from; after a 409 it becomes the current one.
  const [visto, setVisto] = useState(stock)
  const [stockTexto, setStockTexto] = useState(() => stockParaEditar(stock))
  const [errorNombre, setErrorNombre] = useState<string | null>(null)
  const [errorStock, setErrorStock] = useState<string | null>(null)
  // The adjustment was saved but the name was not: see handleSubmit.
  const [nombreSinGuardar, setNombreSinGuardar] = useState(false)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!estaSucio()) {
      cerrar()
      return
    }
    const contado = parseStock(stockTexto, { entera: true, cero: true })
    if (contado == null) {
      setErrorStock('Escribí un número entero de empanadas, de 0 en adelante.')
      return
    }
    // Read at submit time: once a request is saved the detail is refreshed, so a retry only resends what still differs.
    // Both names travel in the same request (the PUT replaces them together).
    const cambiaNombre = nombre.trim() !== producto.nombre || nombreCorto.trim() !== (producto.nombreCorto ?? '')
    const cambiaStock = contado !== visto
    const cambiaTarifa = tarifaId !== tarifaGuardada

    // Validated before sending anything, so a bad name never leaves the adjustment saved alone.
    if (cambiaNombre) {
      if (!nombre.trim()) {
        setErrorNombre('Escribí un nombre.')
        return
      }
      if (nombreEnUso(nombre, producto.id, productos)) {
        setErrorNombre(`Ya existe un producto llamado '${nombre.trim()}'`)
        return
      }
      const error = errorNombreCorto(nombreCorto)
      if (error) {
        setErrorCorto(error)
        return
      }
    }

    renombrar.reset()
    ajustar.reset()
    asignar.reset()
    setNombreSinGuardar(false)
    setTarifaSinGuardar(false)
    // Adjustment first, then the name ("si uno falla todo falla", L18–L19): the adjustment is the
    // request that can answer 409 because the stock moved, and the name was validated above, so a
    // failed adjustment leaves nothing saved. Gap left: the rename failing after the adjustment
    // (network, a concurrent edit). The adjustment stays (it is in Movimientos) and the form says so;
    // the next "Guardar" only resends the name, because `visto` is now the counted stock.
    if (cambiaStock) {
      try {
        await ajustar.mutateAsync({ contado, visto })
      } catch (error) {
        // Rendered below. On a 409 the next try starts from the current balance.
        if (error instanceof ApiError && error.status === 409) setVisto(await refrescarStock())
        return
      }
      setVisto(contado)
    }
    if (cambiaNombre) {
      try {
        await renombrar.mutateAsync({
          nombre: nombre.trim(),
          nombreCorto: nombreCorto.trim() || undefined,
          version: producto.version,
        })
      } catch {
        // Rendered below.
        if (cambiaStock) setNombreSinGuardar(true)
        return
      }
    }
    // The tarifa last: it lives in another module and cannot conflict with the two above.
    if (cambiaTarifa) {
      try {
        await asignar.mutateAsync({ productoId: producto.id, tarifaId })
      } catch {
        if (cambiaStock || cambiaNombre) setTarifaSinGuardar(true)
        return
      }
      setTarifaGuardada(tarifaId)
    }
    cerrar()
  }

  return (
    <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
      <CuerpoDialog className="space-y-4">
        <Field
          label="Nombre"
          required
          data-autofocus
          value={nombre}
          error={errorNombre ?? undefined}
          onChange={(e) => {
            marcarSucio()
            setErrorNombre(null)
            setNombre(e.target.value)
          }}
        />
        <Field
          label="Nombre corto (comanda)"
          placeholder="Ej: JyQ"
          autoComplete="off"
          value={nombreCorto}
          error={errorCorto ?? undefined}
          hint={AYUDA_NOMBRE_CORTO}
          onChange={(e) => {
            marcarSucio()
            setErrorCorto(null)
            setNombreCorto(e.target.value)
          }}
        />
        <Field
          label="Stock (empanadas)"
          inputMode="numeric"
          autoComplete="off"
          value={stockTexto}
          error={errorStock ?? undefined}
          hint={
            `Registrado: ${formatStock(visto, null)}. Si contaste otra cantidad, escribila: la diferencia queda anotada como un ajuste.` +
            (producto.receta ? '' : ' Sin receta solo se puede bajar.')
          }
          onChange={(e) => {
            marcarSucio()
            setErrorStock(null)
            setStockTexto(e.target.value)
          }}
        />
        {renombrar.isError &&
          (nombreSinGuardar ? (
            <Alert>
              El stock se ajustó y quedó anotado en Movimientos, pero no se guardó el nombre:{' '}
              {mensajeDeError(renombrar.error)} Tocá “Guardar cambios” para volver a intentarlo.
            </Alert>
          ) : (
            <Alert>{mensajeDeError(renombrar.error)}</Alert>
          ))}
        <SelectorTarifa
          tarifas={tarifas}
          value={tarifaId}
          onChange={(id) => {
            marcarSucio()
            setTarifaId(id)
          }}
        />
        {ajustar.isError && <Alert>{mensajeDeError(ajustar.error)}</Alert>}
        {asignar.isError && (
          <Alert>
            {tarifaSinGuardar ? 'Lo demás se guardó, pero no la tarifa: ' : ''}
            {mensajeDeError(asignar.error)}
            {tarifaSinGuardar ? ' Tocá “Guardar cambios” para volver a intentarlo.' : ''}
          </Alert>
        )}
      </CuerpoDialog>
      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={renombrar.isPending || ajustar.isPending || asignar.isPending}>
            {renombrar.isPending || ajustar.isPending || asignar.isPending ? 'Guardando…' : 'Guardar cambios'}
          </Button>
        </div>
      </PieDialog>
    </form>
  )
}
