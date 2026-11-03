import { Link, useParams } from 'react-router'
import { formatFecha } from '../../shared/lib/fechas'
import { mensajeDeError } from '../../shared/lib/errores'
import { Alert } from '../../shared/ui/Alert'
import { EmptyState } from '../../shared/ui/EmptyState'
import { PageHeader } from '../../shared/ui/PageHeader'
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

export function CorregirCompraPage() {
  const id = Number(useParams().id)
  const compras = useCompras()
  const insumos = useInsumos()
  const corregir = useCorregirCompra(id)

  if (compras.isPending || insumos.isPending) return <p className="text-sm text-muted">Cargando…</p>
  if (compras.isError || insumos.isError) return <Alert>{mensajeDeError(compras.error ?? insumos.error)}</Alert>

  const original: Compra | undefined = compras.data.find((c) => c.id === id)
  if (!original) return <EmptyState title="Esa compra no existe." />
  if (original.anulada) {
    return (
      <EmptyState title="Esta compra ya fue anulada o corregida.">
        <Link to="/compras" className="font-medium text-brand underline">
          Volver a compras
        </Link>
      </EmptyState>
    )
  }

  return (
    <>
      <PageHeader
        title="Corregir compra"
        description={`Ticket del ${formatFecha(original.fecha)}. Al guardar, esta versión reemplaza a la anterior, que queda registrada como corregida.`}
      />
      <CompraForm
        insumos={insumos.data}
        inicial={{ fecha: original.fecha, proveedor: original.proveedor ?? '', lineas: original.items.map(aRenglon) }}
        textoGuardar="Guardar corrección"
        guardando={corregir.isPending}
        error={corregir.error}
        onGuardar={corregir.mutateAsync}
      />
    </>
  )
}
