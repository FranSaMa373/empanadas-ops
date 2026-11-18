import { useId, useState } from 'react'
import type { FormEvent } from 'react'
import { mensajeDeError } from '../../shared/lib/errores'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { CuerpoDialog, PieDialog } from '../../shared/ui/Dialog'
import { Field } from '../../shared/ui/Field'
import { useDialogo } from '../../shared/ui/useDialogo'
import { useIngresarProducto } from '../stock/queries'
import { formatStock, parseStock } from '../stock/stockVista'
import type { ProductoDetalle, Receta } from './productosApi'

const cantidadInsumo = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 4 })

/** What N empanadas take from each supply: recipe quantity × N / yield, like the backend. */
function consumoDe(receta: Receta, empanadas: number) {
  return receta.ingredientes.map((ingrediente) => ({
    id: ingrediente.insumoId,
    nombre: ingrediente.nombre,
    texto: formatStock((ingrediente.cantidad * empanadas) / receta.rinde, ingrediente.unidadBase),
  }))
}

type Props = { producto: ProductoDetalle; receta: Receta; stock: number }

/**
 * The body of "Ingresar" (IngresarProductoDialogo): whole empanadas and the checkbox, unchecked
 * by default ("si tocás el tilde esa empanada gasta los insumos"). Checked and short of a supply,
 * the backend answers 409 naming what is missing and saves nothing: the message is shown and the
 * form stays, so the owner can uncheck and retry.
 */
export function IngresarProductoForm({ producto, receta, stock }: Props) {
  const { marcarSucio, solicitarCierre, cerrar } = useDialogo()
  const ingresar = useIngresarProducto(producto.id)
  const idUsarInsumos = useId()
  const [cantidadTexto, setCantidadTexto] = useState('')
  const [usarInsumos, setUsarInsumos] = useState(false)
  const [errorCantidad, setErrorCantidad] = useState<string | null>(null)
  const cantidad = parseStock(cantidadTexto, { entera: true })

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (cantidad == null) {
      setErrorCantidad('Escribí un número entero de empanadas, mayor a cero.')
      return
    }
    try {
      await ingresar.mutateAsync({ cantidad, usarInsumos })
      cerrar()
    } catch {
      // Rendered from ingresar.error below; the form keeps what was typed.
    }
  }

  return (
    <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
      <CuerpoDialog className="space-y-4">
        <p className="text-base">
          Hay <span className="dinero font-semibold">{formatStock(stock, null)}</span>.
        </p>
        <Field
          label="Cantidad (empanadas)"
          required
          data-autofocus
          inputMode="numeric"
          autoComplete="off"
          placeholder="Ej: 60"
          value={cantidadTexto}
          error={errorCantidad ?? undefined}
          onChange={(e) => {
            marcarSucio()
            setErrorCantidad(null)
            setCantidadTexto(e.target.value)
          }}
        />

        <div className="space-y-2">
          <div className="flex items-start gap-3">
            <input
              id={idUsarInsumos}
              type="checkbox"
              className="mt-0.5 size-5 shrink-0 cursor-pointer"
              checked={usarInsumos}
              aria-describedby={`${idUsarInsumos}-ayuda`}
              onChange={(e) => {
                marcarSucio()
                setUsarInsumos(e.target.checked)
              }}
            />
            <div className="min-w-0">
              <label htmlFor={idUsarInsumos} className="block cursor-pointer text-base font-semibold">
                Usar insumos actuales
              </label>
              <p id={`${idUsarInsumos}-ayuda`} className="text-sm text-soft">
                {usarInsumos
                  ? 'Descuenta de cada insumo lo que lleva la receta. Si alguno no alcanza, no se guarda nada.'
                  : 'Sin el tilde, las empanadas entran sin descontar insumos.'}
              </p>
            </div>
          </div>
          {usarInsumos && cantidad != null && (
            <div className="rounded-control bg-page px-3 py-2 text-sm">
              <p className="font-semibold">
                Se descuentan, para {cantidadInsumo.format(cantidad)} {cantidad === 1 ? 'empanada' : 'empanadas'}:
              </p>
              <ul className="mt-1 space-y-0.5">
                {consumoDe(receta, cantidad).map((consumo) => (
                  <li key={consumo.id} className="flex justify-between gap-3">
                    <span className="min-w-0 break-words">{consumo.nombre}</span>
                    <span className="dinero shrink-0">{consumo.texto}</span>
                  </li>
                ))}
              </ul>
            </div>
          )}
        </div>

        {ingresar.isError && <Alert>{mensajeDeError(ingresar.error)}</Alert>}
      </CuerpoDialog>

      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={ingresar.isPending}>
            {ingresar.isPending ? 'Ingresando…' : 'Ingresar'}
          </Button>
        </div>
      </PieDialog>
    </form>
  )
}
