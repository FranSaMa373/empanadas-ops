import { Link } from 'react-router'
import { mensajeDeError } from '../../shared/lib/errores'
import { Alert } from '../../shared/ui/Alert'
import { EmptyState } from '../../shared/ui/EmptyState'
import { PageHeader } from '../../shared/ui/PageHeader'
import { CompraForm } from './CompraForm'
import { useInsumos, useRegistrarCompra } from './queries'

export function NuevaCompraPage() {
  const insumos = useInsumos()
  const registrar = useRegistrarCompra()

  return (
    <>
      <PageHeader title="Cargar compra" description="Copiá el ticket: un renglón por insumo, con el total que pagaste por ese renglón." />

      {insumos.isPending ? (
        <p className="text-sm text-muted">Cargando insumos…</p>
      ) : insumos.isError ? (
        <Alert>{mensajeDeError(insumos.error)}</Alert>
      ) : insumos.data.length === 0 ? (
        <EmptyState title="Primero hace falta al menos un insumo">
          <Link to="/insumos" className="font-medium text-brand underline">
            Crear insumos
          </Link>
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
