import { useId, useState } from 'react'
import type { FormEvent } from 'react'
import { ApiError } from '../../api/client'
import { mensajeDeError } from '../../shared/lib/errores'
import { nombreEnUso } from '../../shared/lib/texto'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { CuerpoDialog, PieDialog } from '../../shared/ui/Dialog'
import { Field } from '../../shared/ui/Field'
import { Select } from '../../shared/ui/Select'
import { useDialogo } from '../../shared/ui/useDialogo'
import { useAjustarInsumo } from '../stock/queries'
import { formatStock, parseStock, stockParaEditar } from '../stock/stockVista'
import type { Insumo, UnidadBase } from './abastecimientoApi'
import { useActualizarInsumo } from './queries'
import { nombreUnidad, nombreUnidadBase } from './unidades'

type Props = {
  insumo: Insumo
  /** Every supply (every status): a new name must not be taken by another one. */
  insumos: readonly Insumo[]
  /** The balance when the dialog opened, in the base unit. */
  stock: number
  /** Asks the balance again (after a 409) and returns it. */
  refrescarStock: () => Promise<number>
}

/**
 * The body of "Editar insumo" (EditarInsumoDialogo). Name always; unit only while the supply has
 * no purchases. The list only says whether it has a valid purchase (it has a cost): then the unit
 * is locked and says why. A supply whose only purchases were voided looks free here, and the
 * backend answers with the reason (409).
 *
 * The stock field is the count ("editar -> cambiás el número"): saving a different number sends
 * it with the balance seen when the dialog opened, and the backend records the difference as an
 * adjustment. If the balance moved meanwhile (a purchase), it answers 409 and nothing changes.
 */
export function EditarInsumoForm({ insumo, insumos, stock, refrescarStock }: Props) {
  const { marcarSucio, estaSucio, solicitarCierre, cerrar } = useDialogo()
  const actualizar = useActualizarInsumo(insumo.id)
  const ajustar = useAjustarInsumo(insumo.id)
  const idAyudaUnidad = useId()
  const [nombre, setNombre] = useState(insumo.nombre)
  const [unidadBase, setUnidadBase] = useState<UnidadBase>(insumo.unidadBase)
  // The balance the person is editing from; after a 409 it becomes the current one.
  const [visto, setVisto] = useState(stock)
  const [stockTexto, setStockTexto] = useState(() => stockParaEditar(stock))
  const [errorNombre, setErrorNombre] = useState<string | null>(null)
  const [errorStock, setErrorStock] = useState<string | null>(null)
  // The adjustment was saved but the name was not: see handleSubmit.
  const [nombreSinGuardar, setNombreSinGuardar] = useState(false)
  const unidadBloqueada = insumo.costoActualizadoEn != null

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    // Nothing was touched: nothing to save, no request.
    if (!estaSucio()) {
      cerrar()
      return
    }
    const contado = parseStock(stockTexto, { cero: true })
    if (contado == null) {
      setErrorStock('Escribí un número de 0 en adelante, con hasta 4 decimales.')
      return
    }
    // Read at submit time: once a request is saved the list refetches, so a retry only resends what still differs.
    const cambiaNombre = nombre.trim() !== insumo.nombre
    const cambiaUnidad = !unidadBloqueada && unidadBase !== insumo.unidadBase
    const cambiaInsumo = cambiaNombre || cambiaUnidad
    const cambiaStock = contado !== visto

    // Validated before sending anything, so a bad name never leaves the adjustment saved alone.
    if (cambiaInsumo) {
      if (!nombre.trim()) {
        setErrorNombre('Escribí un nombre.')
        return
      }
      if (nombreEnUso(nombre, insumo.id, insumos)) {
        setErrorNombre(`Ya existe un insumo llamado '${nombre.trim()}'`)
        return
      }
    }
    // The adjustment would give the supply a movement, and then the backend refuses the new unit.
    if (cambiaUnidad && cambiaStock) {
      setErrorStock('Para cambiar la unidad, dejá el stock como está: guardá la unidad y después ajustá el stock.')
      return
    }

    actualizar.reset()
    ajustar.reset()
    setNombreSinGuardar(false)
    // Adjustment first, then the supply's PUT ("si uno falla todo falla", L18–L19): the adjustment
    // is the request that can answer 409 because the stock moved, and the name was validated above,
    // so a failed adjustment leaves nothing saved. Gap left: the PUT failing after the adjustment
    // (network, a concurrent edit). The adjustment stays (it is in Movimientos) and the form says so;
    // the next "Guardar" only resends the supply, because `visto` is now the counted stock.
    if (cambiaStock) {
      try {
        await ajustar.mutateAsync({ contado, visto })
      } catch (error) {
        // Rendered from ajustar.error below. On a 409 the next try starts from the current balance.
        if (error instanceof ApiError && error.status === 409) setVisto(await refrescarStock())
        return
      }
      setVisto(contado)
    }
    if (cambiaInsumo) {
      try {
        await actualizar.mutateAsync({
          nombre: nombre.trim(),
          unidadBase: unidadBloqueada ? undefined : unidadBase,
          // Read at submit time: after a 409 the list is refetched and this is the current version.
          version: insumo.version,
        })
      } catch {
        // Rendered from actualizar.error below.
        // Only the name can follow an adjustment: a new unit with a new stock was refused above.
        if (cambiaStock) setNombreSinGuardar(true)
        return
      }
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

        <div className="space-y-1">
          <label htmlFor="editar-unidad-base" className="block text-sm font-semibold">
            Se mide en
          </label>
          <Select
            id="editar-unidad-base"
            value={unidadBase}
            disabled={unidadBloqueada}
            aria-describedby={unidadBloqueada ? idAyudaUnidad : undefined}
            onChange={(e) => {
              marcarSucio()
              setErrorStock(null)
              setUnidadBase(e.target.value as UnidadBase)
            }}
          >
            {(Object.keys(nombreUnidadBase) as UnidadBase[]).map((u) => (
              <option key={u} value={u}>
                {nombreUnidadBase[u]}
              </option>
            ))}
          </Select>
          {unidadBloqueada && (
            <p id={idAyudaUnidad} className="text-sm text-soft">
              No se puede cambiar: este insumo ya tiene compras. Si la unidad está mal, creá un insumo nuevo y desactivá
              este.
            </p>
          )}
        </div>

        <Field
          label={`Stock (${nombreUnidad[insumo.unidadBase]})`}
          inputMode="decimal"
          autoComplete="off"
          value={stockTexto}
          error={errorStock ?? undefined}
          hint={`Registrado: ${formatStock(visto, insumo.unidadBase)}. Si contaste otra cantidad, escribila: la diferencia queda anotada como un ajuste.`}
          onChange={(e) => {
            marcarSucio()
            setErrorStock(null)
            setStockTexto(e.target.value)
          }}
        />

        {actualizar.isError &&
          (nombreSinGuardar ? (
            <Alert>
              El stock se ajustó y quedó anotado en Movimientos, pero no se guardó el nombre:{' '}
              {mensajeDeError(actualizar.error)} Tocá “Guardar cambios” para volver a intentarlo.
            </Alert>
          ) : (
            <Alert>{mensajeDeError(actualizar.error)}</Alert>
          ))}
        {ajustar.isError && <Alert>{mensajeDeError(ajustar.error)}</Alert>}
      </CuerpoDialog>

      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={actualizar.isPending || ajustar.isPending}>
            {actualizar.isPending || ajustar.isPending ? 'Guardando…' : 'Guardar cambios'}
          </Button>
        </div>
      </PieDialog>
    </form>
  )
}
