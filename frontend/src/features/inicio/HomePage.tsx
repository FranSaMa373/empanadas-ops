import { Link } from 'react-router'
import type { Me } from '../../api/client'
import { Card } from '../../shared/ui/Card'
import { PageHeader } from '../../shared/ui/PageHeader'

type Props = {
  usuario: Me
}

export function HomePage({ usuario }: Props) {
  return (
    <>
      <PageHeader title="Hoy" description="Acá va a vivir el tablero de pedidos." />

      {usuario.rol === 'DUENIO' && (
        <div className="grid gap-4 sm:grid-cols-2">
          <Link to="/compras/nueva" className="rounded-card focus-visible:ring-2 focus-visible:ring-brand/40 focus-visible:outline-none">
            <Card className="h-full transition-colors hover:border-brand/40">
              <p className="font-medium">Cargar una compra</p>
              <p className="mt-1 text-sm text-muted">El ticket del mayorista: actualiza el costo de cada insumo.</p>
            </Card>
          </Link>
          <Link to="/insumos" className="rounded-card focus-visible:ring-2 focus-visible:ring-brand/40 focus-visible:outline-none">
            <Card className="h-full transition-colors hover:border-brand/40">
              <p className="font-medium">Ver insumos</p>
              <p className="mt-1 text-sm text-muted">Cuánto cuesta hoy cada insumo, según la última compra.</p>
            </Card>
          </Link>
        </div>
      )}
    </>
  )
}
