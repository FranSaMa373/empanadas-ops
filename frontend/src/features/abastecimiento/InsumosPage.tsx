import { useState } from 'react'
import type { FormEvent } from 'react'
import { formatInstante } from '../../shared/lib/fechas'
import { mensajeDeError } from '../../shared/lib/errores'
import { cn } from '../../shared/lib/cn'
import { Alert } from '../../shared/ui/Alert'
import { Button } from '../../shared/ui/Button'
import { Card } from '../../shared/ui/Card'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { Field } from '../../shared/ui/Field'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Select } from '../../shared/ui/Select'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { IconoInsumos, IconoMas } from '../../shared/ui/icons'
import type { Insumo, UnidadBase } from './abastecimientoApi'
import { useCostosNuevos } from './insumosVistos'
import { useCrearInsumo, useInsumos } from './queries'
import { formatCostoUnitario, nombreUnidadBase } from './unidades'

export function InsumosPage() {
  const insumos = useInsumos()
  const nuevos = useCostosNuevos(insumos.data)

  return (
    <>
      <PageHeader
        title="Insumos"
        description="El costo de cada insumo sale de su última compra. Se actualiza solo al cargar o anular compras."
      />

      <div className="grid gap-8 lg:grid-cols-[minmax(0,1fr)_22rem] lg:items-start">
        <section aria-label="Lista de insumos">
          {insumos.isPending ? (
            <Cargando etiqueta="Cargando insumos…">
              <div className="space-y-3">
                {[0, 1, 2, 3].map((i) => (
                  <Esqueleto key={i} className="h-20 w-full" />
                ))}
              </div>
            </Cargando>
          ) : insumos.isError ? (
            <ErrorState error={insumos.error} title="No se pudieron cargar los insumos" onRetry={() => void insumos.refetch()} />
          ) : insumos.data.length === 0 ? (
            <EmptyState title="Todavía no hay insumos" icon={<IconoInsumos className="size-8" />}>
              Un insumo es algo que comprás para cocinar: harina, queso, aceite. Creá el primero con el formulario y después cargá
              una compra para ver cuánto cuesta hoy.
            </EmptyState>
          ) : (
            <ul className="overflow-hidden rounded-slip border border-rule bg-sheet shadow-slip">
              {insumos.data.map((insumo) => (
                <FilaInsumo key={insumo.id} insumo={insumo} cambio={nuevos.has(insumo.id)} />
              ))}
            </ul>
          )}
        </section>

        <NuevoInsumoForm />
      </div>
    </>
  )
}

function FilaInsumo({ insumo, cambio }: { insumo: Insumo; cambio: boolean }) {
  // The API sends null (not undefined) before the first purchase: `== null` covers both.
  const costo = insumo.costoUnitario == null ? null : formatCostoUnitario(insumo.costoUnitario, insumo.unidadBase)

  return (
    <li className="flex items-center justify-between gap-4 border-b border-rule px-4 py-4 last:border-b-0 sm:px-6">
      <div className="min-w-0">
        <p className="text-lg font-bold">{insumo.nombre}</p>
        <p className="text-base text-soft">
          {insumo.costoActualizadoEn ? `Actualizado ${formatInstante(insumo.costoActualizadoEn)}` : 'Sin compras'}
        </p>
        {cambio && <p className="text-base font-semibold">Cambió desde tu última visita</p>}
      </div>

      {costo ? (
        <div className="shrink-0 text-right">
          <p
            className={cn(
              'cifra inline-block rounded-sm px-1.5 text-2xl font-bold sm:text-3xl',
              cambio && 'bg-mark',
            )}
          >
            {costo.principal}
          </p>
          {costo.detalle && <p className="dinero text-base text-soft">{costo.detalle}</p>}
        </div>
      ) : (
        <p className="shrink-0 text-base text-soft">Sin costo todavía</p>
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
    <Card className="lg:sticky lg:top-10">
      <h2 className="text-xl font-bold">Nuevo insumo</h2>
      <form onSubmit={handleSubmit} className="mt-4 space-y-4">
        <Field
          label="Nombre"
          required
          placeholder="Ej: Queso muzzarella"
          value={nombre}
          onChange={(e) => setNombre(e.target.value)}
        />

        <div className="space-y-1.5">
          <label htmlFor="unidad-base" className="block text-base font-semibold">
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
          <IconoMas />
          {crear.isPending ? 'Guardando…' : 'Crear insumo'}
        </Button>
      </form>
    </Card>
  )
}
