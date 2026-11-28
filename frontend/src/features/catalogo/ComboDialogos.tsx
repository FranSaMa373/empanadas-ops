import { useState } from 'react'
import type { FormEvent, ReactNode } from 'react'
import { useParams } from 'react-router'
import { parsePesos, pesosParaEditar } from '../../shared/lib/dinero'
import { mensajeDeError } from '../../shared/lib/errores'
import { useCerrarModal } from '../../shared/lib/useCerrarModal'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { CuerpoDialog, Dialog, PieDialog } from '../../shared/ui/Dialog'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { useDialogo } from '../../shared/ui/useDialogo'
import type { ComboVista, TarifaVista } from './catalogoApi'
import { useActualizarCombo, useCombos, useCrearCombo, useTarifas } from './queries'

const LISTA = '/catalogo/combos'

/** Route /catalogo/combos/nuevo. */
export function NuevoComboDialogo() {
  const cerrar = useCerrarModal(LISTA)
  const tarifas = useTarifas()
  return (
    <Dialog titulo="Nuevo combo" descripcion="Una cantidad fija de empanadas a un precio fijo." onCerrar={cerrar}>
      <ConDatos tarifas={tarifas.data} error={tarifas.error} onReintentar={() => void tarifas.refetch()} onCerrar={cerrar}>
        {(lista) => <ComboForm tarifas={lista} />}
      </ConDatos>
    </Dialog>
  )
}

/** Route /catalogo/combos/:id/editar. */
export function EditarComboDialogo() {
  const id = Number(useParams().id)
  const cerrar = useCerrarModal(LISTA)
  const tarifas = useTarifas()
  const combos = useCombos()
  const combo = combos.data?.find((c) => c.id === id)
  const noExiste = combos.data && !combo ? new Error('No existe ese combo') : null

  return (
    <Dialog titulo={combo ? `Editar ${combo.nombre}` : 'Editar combo'} onCerrar={cerrar}>
      <ConDatos
        tarifas={combo ? tarifas.data : undefined}
        error={tarifas.error ?? combos.error ?? noExiste}
        onReintentar={() => void Promise.all([tarifas.refetch(), combos.refetch()])}
        onCerrar={cerrar}
      >
        {(lista) => <ComboForm tarifas={lista} combo={combo} />}
      </ConDatos>
    </Dialog>
  )
}

type ConDatosProps = {
  tarifas: TarifaVista[] | undefined
  error: unknown
  onReintentar: () => void
  onCerrar: () => void
  children: (tarifas: TarifaVista[]) => ReactNode
}

function ConDatos({ tarifas, error, onReintentar, onCerrar, children }: ConDatosProps) {
  if (error) {
    return (
      <>
        <CuerpoDialog>
          <ErrorState error={error} title="No se pudo cargar" onRetry={onReintentar} />
        </CuerpoDialog>
        <PieDialog>
          <span />
          <Button variant="secondary" onClick={onCerrar}>
            Cerrar
          </Button>
        </PieDialog>
      </>
    )
  }
  if (!tarifas) {
    return (
      <CuerpoDialog>
        <Cargando etiqueta="Cargando…">
          <Esqueleto className="h-32 w-full" />
        </Cargando>
      </CuerpoDialog>
    )
  }
  return children(tarifas)
}

/** Name, how many empanadas, the price and which tarifas can go in ("con lomo" = Común + Lomo). */
function ComboForm({ tarifas, combo }: { tarifas: TarifaVista[]; combo?: ComboVista }) {
  const { marcarSucio, estaSucio, solicitarCierre, cerrar } = useDialogo()
  const crear = useCrearCombo()
  const actualizar = useActualizarCombo(combo?.id ?? 0)
  const mutacion = combo ? actualizar : crear
  const comun = tarifas.find((t) => t.comun)
  const [nombre, setNombre] = useState(combo?.nombre ?? '')
  const [cantidadTexto, setCantidadTexto] = useState(combo ? String(combo.cantidad) : '')
  const [precioTexto, setPrecioTexto] = useState(combo ? pesosParaEditar(combo.precio) : '')
  const [elegidas, setElegidas] = useState<number[]>(
    combo ? combo.tarifas.map((t) => t.id) : comun ? [comun.id] : [],
  )
  const [errores, setErrores] = useState<{ cantidad?: string; precio?: string; tarifas?: string }>({})
  // Active tarifas, plus any inactive one the combo still lists (so it can be unticked).
  const opciones = tarifas.filter((t) => t.activo || elegidas.includes(t.id))

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (combo && !estaSucio()) {
      cerrar()
      return
    }
    const cantidad = Number(cantidadTexto)
    const precio = parsePesos(precioTexto)
    const nuevos = {
      cantidad: Number.isInteger(cantidad) && cantidad > 0 ? undefined : 'Escribí un número entero de empanadas, mayor a cero.',
      precio: precio != null ? undefined : 'Escribí un monto mayor a cero (ej: 40.000).',
      tarifas: elegidas.length > 0 ? undefined : 'Elegí al menos una tarifa.',
    }
    setErrores(nuevos)
    if (nuevos.cantidad || nuevos.precio || nuevos.tarifas) return
    try {
      const datos = { nombre: nombre.trim(), cantidad, precio: precio!, tarifaIds: elegidas }
      if (combo) await actualizar.mutateAsync({ ...datos, version: combo.version })
      else await crear.mutateAsync(datos)
      cerrar()
    } catch {
      // Rendered from mutacion.error below.
    }
  }

  function alternar(id: number) {
    marcarSucio()
    setErrores((e) => ({ ...e, tarifas: undefined }))
    setElegidas((actual) => (actual.includes(id) ? actual.filter((x) => x !== id) : [...actual, id]))
  }

  return (
    <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
      <CuerpoDialog className="space-y-4">
        <Field
          label="Nombre"
          required
          data-autofocus
          placeholder="Ej: 2,5 docenas con lomo"
          value={nombre}
          onChange={(e) => {
            marcarSucio()
            setNombre(e.target.value)
          }}
        />
        <div className="grid gap-4 sm:grid-cols-2">
          <Field
            label="Empanadas"
            required
            inputMode="numeric"
            autoComplete="off"
            placeholder="30"
            value={cantidadTexto}
            error={errores.cantidad}
            onChange={(e) => {
              marcarSucio()
              setErrores((x) => ({ ...x, cantidad: undefined }))
              setCantidadTexto(e.target.value)
            }}
          />
          <Field
            label="Precio"
            required
            inputMode="decimal"
            autoComplete="off"
            placeholder="40.000"
            value={precioTexto}
            error={errores.precio}
            onChange={(e) => {
              marcarSucio()
              setErrores((x) => ({ ...x, precio: undefined }))
              setPrecioTexto(e.target.value)
            }}
          />
        </div>
        <fieldset className="space-y-2">
          <legend className="text-sm font-semibold">Tarifas que admite</legend>
          {opciones.map((t) => (
            <label key={t.id} className="flex min-h-11 items-center gap-2.5 text-base sm:min-h-0">
              <input type="checkbox" className="size-4.5 accent-bordo" checked={elegidas.includes(t.id)} onChange={() => alternar(t.id)} />
              {t.nombre}
              {!t.activo && <span className="text-sm text-soft">(inactiva)</span>}
            </label>
          ))}
          <p className={errores.tarifas ? 'text-sm text-danger' : 'text-sm text-soft'}>
            {errores.tarifas ?? 'Solo pueden ir empanadas de estas tarifas. Para un combo sin lomo, dejá solo Común.'}
          </p>
        </fieldset>
        {mutacion.isError && <Alert>{mensajeDeError(mutacion.error)}</Alert>}
      </CuerpoDialog>
      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={mutacion.isPending}>
            {mutacion.isPending ? 'Guardando…' : combo ? 'Guardar cambios' : 'Crear combo'}
          </Button>
        </div>
      </PieDialog>
    </form>
  )
}
