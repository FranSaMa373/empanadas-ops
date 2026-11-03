import { useParams } from 'react-router'
import { formatFecha } from '../../shared/lib/fechas'
import { ButtonLink } from '../../shared/ui/Button'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import type { Compra, CompraItem, UnidadCompra } from './abastecimientoApi'
import { CompraForm } from './CompraForm'
import type { LineaBorrador } from './CompraForm'
import { useCompras, useCorregirCompra, useInsumos } from './queries'

const pesosEditables = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 2 })
const decimal = new Intl.NumberFormat('es-AR', { maximumFractionDigits: 4, useGrouping: false })

/**
 * The API stores quantities in the base unit (1000 g). Show them the way they were
 * probably typed: whole kilos/liters back as kg/l, anything else in g/ml/u.
 */
function aRenglon(item: CompraItem): Omit<LineaBorrador, 'clave'> {
  let unidad: UnidadCompra = item.unidadBase
  let cantidad = item.cantidad
  if (item.unidadBase !== 'UNIDAD' && cantidad >= 1000 && cantidad % 1000 === 0) {
    unidad = item.unidadBase === 'GRAMO' ? 'KILOGRAMO' : 'LITRO'
    cantidad = cantidad / 1000
  }
  return {
    insumoId: String(item.insumoId),
    cantidad: decimal.format(cantidad),
    unidad,
    costo: pesosEditables.format(item.costoCentavos / 100),
  }
}

export function EditarCompraPage() {
  const id = Number(useParams().id)
  const compras = useCompras()
  const insumos = useInsumos()
  const corregir = useCorregirCompra(id)

  if (compras.isPending || insumos.isPending) {
    return (
      <Cargando etiqueta="Cargando…">
        <div className="space-y-4">
          <Esqueleto className="h-9 w-56" />
          <Esqueleto className="h-32 w-full" />
          <Esqueleto className="h-64 w-full" />
        </div>
      </Cargando>
    )
  }
  if (compras.isError || insumos.isError) {
    return (
      <ErrorState
        error={compras.error ?? insumos.error}
        onRetry={() => {
          void compras.refetch()
          void insumos.refetch()
        }}
      />
    )
  }

  const original: Compra | undefined = compras.data.find((c) => c.id === id)
  if (!original) {
    return (
      <EmptyState
        title="Esa compra no existe."
        action={<ButtonLink to="/compras" variant="secondary">Volver a compras</ButtonLink>}
      />
    )
  }
  if (original.anulada) {
    return (
      <EmptyState
        title="Esta compra ya fue anulada o editada."
        action={<ButtonLink to="/compras" variant="secondary">Volver a compras</ButtonLink>}
      >
        Para cambiarla, editá la versión vigente desde la lista de compras.
      </EmptyState>
    )
  }

  return (
    <>
      <PageHeader
        title="Editar compra"
        description={`Ticket del ${formatFecha(original.fecha)}. Al guardar, esta versión reemplaza a la anterior, que queda guardada como copia.`}
      />
      <CompraForm
        insumos={insumos.data}
        inicial={{ fecha: original.fecha, proveedor: original.proveedor ?? '', lineas: original.items.map(aRenglon) }}
        textoGuardar="Guardar cambios"
        guardando={corregir.isPending}
        error={corregir.error}
        onGuardar={corregir.mutateAsync}
      />
    </>
  )
}
