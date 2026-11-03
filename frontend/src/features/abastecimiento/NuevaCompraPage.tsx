import { ButtonLink } from '../../shared/ui/Button'
import { EmptyState } from '../../shared/ui/EmptyState'
import { ErrorState } from '../../shared/ui/ErrorState'
import { PageHeader } from '../../shared/ui/PageHeader'
import { Cargando, Esqueleto } from '../../shared/ui/Skeleton'
import { IconoInsumos } from '../../shared/ui/icons'
import { CompraForm } from './CompraForm'
import { useInsumos, useRegistrarCompra } from './queries'

export function NuevaCompraPage() {
  const insumos = useInsumos()
  const registrar = useRegistrarCompra()

  return (
    <>
      <PageHeader title="Cargar compra" description="Copiá el ticket: un renglón por insumo, con el total que pagaste por ese renglón." />

      {insumos.isPending ? (
        <Cargando etiqueta="Cargando insumos…">
          <div className="space-y-4">
            <Esqueleto className="h-32 w-full" />
            <Esqueleto className="h-64 w-full" />
          </div>
        </Cargando>
      ) : insumos.isError ? (
        <ErrorState error={insumos.error} title="No se pudieron cargar los insumos" onRetry={() => void insumos.refetch()} />
      ) : insumos.data.length === 0 ? (
        <EmptyState
          title="Primero hace falta al menos un insumo"
          icon={<IconoInsumos className="size-8" />}
          action={<ButtonLink to="/insumos">Crear insumos</ButtonLink>}
        >
          Cada renglón del ticket se carga contra un insumo (harina, queso, aceite). Creá los que compraste y volvé acá.
        </EmptyState>
      ) : (
        <CompraForm
          insumos={insumos.data}
          textoGuardar="Guardar compra"
          guardando={registrar.isPending}
          error={registrar.error}
          onGuardar={registrar.mutateAsync}
        />
      )}
    </>
  )
}
