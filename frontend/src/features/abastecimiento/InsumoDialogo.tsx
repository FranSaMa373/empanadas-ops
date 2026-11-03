import { useState } from 'react'
import type { FormEvent } from 'react'
import { mensajeDeError } from '../../shared/lib/errores'
import { useCerrarModal } from '../../shared/lib/useCerrarModal'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { CuerpoDialog, Dialog, PieDialog } from '../../shared/ui/Dialog'
import { Field } from '../../shared/ui/Field'
import { Select } from '../../shared/ui/Select'
import { useDialogo } from '../../shared/ui/useDialogo'
import type { UnidadBase } from './abastecimientoApi'
import { useCrearInsumo } from './queries'
import { nombreUnidadBase } from './unidades'

/** Route /insumos/nuevo: the supplies list with this dialog open on top. */
export function NuevoInsumoDialogo() {
  const cerrar = useCerrarModal('/insumos')

  return (
    <Dialog titulo="Nuevo insumo" descripcion="Algo que comprás para cocinar: harina, queso, aceite." onCerrar={cerrar}>
      <NuevoInsumoForm />
    </Dialog>
  )
}

function NuevoInsumoForm() {
  const { marcarSucio, solicitarCierre, cerrar } = useDialogo()
  const crear = useCrearInsumo()
  const [nombre, setNombre] = useState('')
  const [unidadBase, setUnidadBase] = useState<UnidadBase>('GRAMO')

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    try {
      await crear.mutateAsync({ nombre: nombre.trim(), unidadBase })
      cerrar()
    } catch {
      // The error is rendered from crear.error below.
    }
  }

  return (
    <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
      <CuerpoDialog className="space-y-4">
        <Field
          label="Nombre"
          required
          data-autofocus
          placeholder="Ej: Queso muzzarella"
          value={nombre}
          onChange={(e) => {
            marcarSucio()
            setNombre(e.target.value)
          }}
        />

        <div className="space-y-1.5">
          <label htmlFor="unidad-base" className="block text-sm font-semibold">
            Se mide en
          </label>
          <Select
            id="unidad-base"
            value={unidadBase}
            onChange={(e) => {
              marcarSucio()
              setUnidadBase(e.target.value as UnidadBase)
            }}
          >
            {(Object.keys(nombreUnidadBase) as UnidadBase[]).map((u) => (
              <option key={u} value={u}>
                {nombreUnidadBase[u]}
              </option>
            ))}
          </Select>
        </div>

        {crear.isError && <Alert>{mensajeDeError(crear.error)}</Alert>}
      </CuerpoDialog>

      <PieDialog>
        <span />
        <div className="flex flex-col-reverse gap-2 sm:flex-row">
          <Button variant="secondary" onClick={solicitarCierre}>
            Cancelar
          </Button>
          <Button type="submit" disabled={crear.isPending}>
            {crear.isPending ? 'Guardando…' : 'Crear insumo'}
          </Button>
        </div>
      </PieDialog>
    </form>
  )
}
