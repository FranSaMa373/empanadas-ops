import { useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { useParams } from 'react-router'
import { mensajeDeError } from '../../shared/lib/errores'
import { useCerrarModal } from '../../shared/lib/useCerrarModal'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { CuerpoDialog, Dialog, PieDialog } from '../../shared/ui/Dialog'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { Input } from '../../shared/ui/Input'
import { Select } from '../../shared/ui/Select'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { Tooltip } from '../../shared/ui/Tooltip'
import { useDialogo } from '../../shared/ui/useDialogo'
import { IconoMas, IconoQuitar } from '../../shared/ui/icons'
import type { Insumo } from '../abastecimiento/abastecimientoApi'
import { useInsumos } from '../abastecimiento/queries'
import type { ProductoDetalle } from './productosApi'
import { cantidadParaEditar, parseCantidad, parseRinde, simboloUnidadBase } from './productosVista'
import { useDefinirReceta, useProducto } from './queries'

/** One editable row; `clave` keeps React's identity stable while rows are added and removed. */
type FilaReceta = { clave: number; insumoId: string; cantidad: string }

/** Route /productos/:id/receta: the recipe editor, opened from the product's details. */
export function RecetaDialogo() {
  const id = Number(useParams().id)
  // Opened from the details: closing goes back there. Typed URL: back to the list.
  const cerrar = useCerrarModal('/productos')
  const producto = useProducto(id)
  const insumos = useInsumos('TODOS')

  const tieneReceta = producto.data?.receta != null
  return (
    <Dialog
      titulo={producto.data ? `${tieneReceta ? 'Editar' : 'Agregar'} receta de ${producto.data.nombre}` : 'Receta'}
      descripcion="Cantidades tal como salen de la bolsa, en la unidad del insumo."
      onCerrar={cerrar}
      ancho="lg"
    >
      {producto.isError || insumos.isError ? (
        <CuerpoDialog>
          <ErrorState
            error={producto.error ?? insumos.error}
            title="No se pudo cargar la receta"
            onRetry={() => void Promise.all([producto.refetch(), insumos.refetch()])}
          />
        </CuerpoDialog>
      ) : !producto.data || !insumos.data ? (
        <CuerpoDialog>
          <Cargando etiqueta="Cargando…">
            <Esqueleto className="h-48 w-full" />
          </Cargando>
        </CuerpoDialog>
      ) : (
        <RecetaForm producto={producto.data} insumos={insumos.data} />
      )}
    </Dialog>
  )
}

function filasIniciales(producto: ProductoDetalle): FilaReceta[] {
  const ingredientes = producto.receta?.ingredientes ?? []
  if (ingredientes.length === 0) return [{ clave: 0, insumoId: '', cantidad: '' }]
  return ingredientes.map((i, indice) => ({
    clave: indice,
    insumoId: String(i.insumoId),
    cantidad: cantidadParaEditar(i.cantidad),
  }))
}

function RecetaForm({ producto, insumos }: { producto: ProductoDetalle; insumos: Insumo[] }) {
  const { marcarSucio, estaSucio, solicitarCierre, cerrar } = useDialogo()
  const definir = useDefinirReceta(producto.id)
  const [rinde, setRinde] = useState(String(producto.receta?.rinde ?? 1))
  const [filas, setFilas] = useState<FilaReceta[]>(() => filasIniciales(producto))
  const [intentado, setIntentado] = useState(false)
  const siguienteClave = useRef(filas.length)

  const porId = new Map(insumos.map((i) => [String(i.id), i]))
  // Active supplies are offered; an inactive one already in the recipe stays visible so the row explains itself.
  const elegidos = new Set(filas.map((f) => f.insumoId).filter(Boolean))

  const rindeValido = parseRinde(rinde)
  const errores = filas.map((fila) => {
    const insumo = porId.get(fila.insumoId)
    if (!insumo) return 'Elegí un insumo'
    if (!insumo.activo) return 'Este insumo está inactivo: reemplazalo por otro'
    if (parseCantidad(fila.cantidad) == null) return 'Cantidad mayor a cero, hasta 4 decimales'
    return null
  })
  const valido = rindeValido != null && errores.every((e) => e == null)

  function cambiarFila(clave: number, cambios: Partial<FilaReceta>) {
    marcarSucio()
    setFilas((actuales) => actuales.map((f) => (f.clave === clave ? { ...f, ...cambios } : f)))
  }
  function agregarFila() {
    marcarSucio()
    setFilas((actuales) => [...actuales, { clave: siguienteClave.current++, insumoId: '', cantidad: '' }])
  }
  function quitarFila(clave: number) {
    marcarSucio()
    setFilas((actuales) => actuales.filter((f) => f.clave !== clave))
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    // An existing recipe with nothing touched: nothing to save, no request.
    if (producto.receta != null && !estaSucio()) {
      cerrar()
      return
    }
    setIntentado(true)
    if (!valido) return
    try {
      await definir.mutateAsync({
        rinde: rindeValido,
        version: producto.version,
        ingredientes: filas.map((f) => ({ insumoId: Number(f.insumoId), cantidad: parseCantidad(f.cantidad)! })),
      })
      cerrar()
    } catch {
      // Rendered below (a 409 refetches the product, so the next try sends the current version).
    }
  }

  const sinInsumosLibres = insumos.filter((i) => i.activo && !elegidos.has(String(i.id))).length === 0

  return (
    <form onSubmit={handleSubmit} noValidate className="flex min-h-0 flex-1 flex-col">
      <CuerpoDialog className="space-y-4">
        <div className="max-w-xs">
          <Field
            label="Rinde (empanadas)"
            inputMode="numeric"
            required
            value={rinde}
            hint="1 si cargás por empanada; si cargás una tanda, cuántas salen."
            error={intentado && rindeValido == null ? 'Un número entero, 1 o más' : undefined}
            onChange={(e) => {
              marcarSucio()
              setRinde(e.target.value)
            }}
          />
        </div>

        <fieldset className="space-y-3">
          <legend className="mb-2 text-sm font-semibold">Ingredientes</legend>
          {filas.map((fila, indice) => {
            const insumo = porId.get(fila.insumoId)
            const error = intentado ? errores[indice] : null
            return (
              <div key={fila.clave} className="grid grid-cols-[1fr_auto] items-start gap-2 sm:grid-cols-[1fr_10rem_auto]">
                <div className="col-span-2 space-y-1 sm:col-span-1">
                  <label htmlFor={`insumo-${fila.clave}`} className="sr-only">
                    Insumo {indice + 1}
                  </label>
                  <Select
                    id={`insumo-${fila.clave}`}
                    value={fila.insumoId}
                    onChange={(e) => cambiarFila(fila.clave, { insumoId: e.target.value })}
                  >
                    <option value="">Elegí un insumo…</option>
                    {insumos
                      .filter((i) => String(i.id) === fila.insumoId || (i.activo && !elegidos.has(String(i.id))))
                      .map((i) => (
                        <option key={i.id} value={i.id}>
                          {i.nombre}
                          {i.activo ? '' : ' (inactivo)'}
                        </option>
                      ))}
                  </Select>
                  {error && <p className="text-sm font-semibold text-danger">{error}</p>}
                </div>
                <div className="relative">
                  <label htmlFor={`cantidad-${fila.clave}`} className="sr-only">
                    Cantidad de {insumo?.nombre ?? `insumo ${indice + 1}`}
                  </label>
                  <Input
                    id={`cantidad-${fila.clave}`}
                    inputMode="decimal"
                    placeholder="Cantidad"
                    value={fila.cantidad}
                    onChange={(e) => cambiarFila(fila.clave, { cantidad: e.target.value })}
                    className="pr-9"
                  />
                  <span aria-hidden="true" className="pointer-events-none absolute top-1/2 right-3 -translate-y-1/2 text-sm text-soft">
                    {insumo ? simboloUnidadBase[insumo.unidadBase] : ''}
                  </span>
                </div>
                <Tooltip texto={filas.length === 1 ? 'La receta necesita al menos un ingrediente' : 'Quitar'}>
                  <Button
                    variant="danger-quiet"
                    icono
                    aria-label={`Quitar ${insumo?.nombre ?? `ingrediente ${indice + 1}`}`}
                    disabled={filas.length === 1}
                    onClick={() => quitarFila(fila.clave)}
                  >
                    <IconoQuitar className="size-4.5" />
                  </Button>
                </Tooltip>
              </div>
            )
          })}
          <div className="flex flex-wrap items-center gap-3">
            <Button variant="secondary" onClick={agregarFila} disabled={sinInsumosLibres}>
              <IconoMas className="size-4" />
              Agregar ingrediente
            </Button>
            {sinInsumosLibres && (
              <span className="text-sm text-soft">Ya están todos los insumos activos. Creá uno nuevo en Insumos.</span>
            )}
          </div>
        </fieldset>

        {definir.isError && <Alert>{mensajeDeError(definir.error)}</Alert>}
      </CuerpoDialog>

      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={definir.isPending}>
            {definir.isPending ? 'Guardando…' : 'Guardar receta'}
          </Button>
        </div>
      </PieDialog>
    </form>
  )
}
