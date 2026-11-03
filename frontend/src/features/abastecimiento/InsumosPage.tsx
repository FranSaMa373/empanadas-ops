import { useState } from 'react'
import type { FormEvent } from 'react'
import { formatInstante } from '../../shared/lib/fechas'
import { mensajeDeError } from '../../shared/lib/errores'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { Card } from '../../shared/ui/Card'
import { EmptyState } from '../../shared/ui/EmptyState'
import { Field } from '../../shared/ui/Field'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Select } from '../../shared/ui/Select'
import type { Insumo, UnidadBase } from './abastecimientoApi'
import { useCrearInsumo, useInsumos } from './queries'
import { formatCostoUnitario, nombreUnidadBase } from './unidades'

export function InsumosPage() {
  const insumos = useInsumos()

  return (
    <>
      <PageHeader
        title="Insumos"
        description="El costo de cada insumo sale de su última compra. Se actualiza solo al cargar o anular compras."
      />

      <div className="grid gap-6 lg:grid-cols-[1fr_20rem]">
        <section aria-label="Lista de insumos">
          {insumos.isPending ? (
            <p className="text-sm text-muted">Cargando insumos…</p>
          ) : insumos.isError ? (
            <Alert>{mensajeDeError(insumos.error)}</Alert>
          ) : insumos.data.length === 0 ? (
            <EmptyState title="Todavía no hay insumos">Creá el primero con el formulario.</EmptyState>
          ) : (
            <Card className="p-0">
              <ul className="divide-y divide-line">
                {insumos.data.map((insumo) => (
                  <FilaInsumo key={insumo.id} insumo={insumo} />
                ))}
              </ul>
            </Card>
          )}
        </section>

        <NuevoInsumoForm />
      </div>
    </>
  )
}

function FilaInsumo({ insumo }: { insumo: Insumo }) {
  // The API sends null (not undefined) before the first purchase: `== null` covers both.
  const costo = insumo.costoUnitario == null ? null : formatCostoUnitario(insumo.costoUnitario, insumo.unidadBase)

  return (
    <li className="flex flex-wrap items-center justify-between gap-2 px-6 py-4">
      <div>
        <p className="font-medium">{insumo.nombre}</p>
        <p className="text-xs text-muted">
          {insumo.costoActualizadoEn ? `Actualizado ${formatInstante(insumo.costoActualizadoEn)}` : 'Sin compras'}
        </p>
      </div>
      {costo ? (
        <div className="text-right">
          <p className="font-medium tabular-nums">{costo.principal}</p>
          {costo.detalle && <p className="text-xs text-muted tabular-nums">{costo.detalle}</p>}
        </div>
      ) : (
        <p className="text-sm text-muted">—</p>
      )}
    </li>
  )
}

function NuevoInsumoForm() {
  const crear = useCrearInsumo()
  const [nombre, setNombre] = useState('')
  const [unidadBase, setUnidadBase] = useState<UnidadBase>('GRAMO')

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    try {
      await crear.mutateAsync({ nombre: nombre.trim(), unidadBase })
      setNombre('')
    } catch {
      // The error is rendered from crear.error below.
    }
  }

  return (
    <Card className="h-fit">
      <h2 className="font-semibold">Nuevo insumo</h2>
      <form onSubmit={handleSubmit} className="mt-4 space-y-4">
        <Field
          label="Nombre"
          required
          placeholder="Ej: Queso muzzarella"
          value={nombre}
          onChange={(e) => setNombre(e.target.value)}
        />

        <div className="space-y-1.5">
          <label htmlFor="unidad-base" className="block text-sm font-medium">
            Se mide en
          </label>
          <Select id="unidad-base" value={unidadBase} onChange={(e) => setUnidadBase(e.target.value as UnidadBase)}>
            {(Object.keys(nombreUnidadBase) as UnidadBase[]).map((u) => (
              <option key={u} value={u}>
                {nombreUnidadBase[u]}
              </option>
            ))}
          </Select>
        </div>

        {crear.isError && <Alert>{mensajeDeError(crear.error)}</Alert>}

        <Button type="submit" className="w-full" disabled={crear.isPending}>
          {crear.isPending ? 'Guardando…' : 'Crear insumo'}
        </Button>
      </form>
    </Card>
  )
}
