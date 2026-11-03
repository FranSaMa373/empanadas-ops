import { Link } from 'react-router'
import type { ReactNode } from 'react'
import type { Me } from '../../api/client'
import { EmptyState } from '../../shared/ui/EmptyState'
import { PageHeader } from '../../shared/ui/PageHeader'
import { IconoCompras, IconoFlecha, IconoInsumos } from '../../shared/ui/icons'

type Props = {
  usuario: Me
}

export function HomePage({ usuario }: Props) {
  return (
    <>
      <PageHeader title="Hoy" description="Acá va a vivir el tablero de pedidos." />

      {usuario.rol === 'DUENIO' ? (
        <ul className="divide-y divide-rule overflow-hidden rounded-slip border border-rule bg-sheet shadow-slip">
          <li>
            <Atajo
              to="/compras/nueva"
              icono={<IconoCompras />}
              titulo="Cargar una compra"
              detalle="El ticket del mayorista: actualiza el costo de cada insumo."
            />
          </li>
          <li>
            <Atajo
              to="/insumos"
              icono={<IconoInsumos />}
              titulo="Ver insumos"
              detalle="Cuánto cuesta hoy cada insumo, según la última compra."
            />
          </li>
        </ul>
      ) : (
        <EmptyState title="Todavía no hay pedidos para mostrar">
          Cuando se empiecen a cargar pedidos, los vas a ver acá.
        </EmptyState>
      )}
    </>
  )
}

type AtajoProps = { to: string; icono: ReactNode; titulo: string; detalle: string }

function Atajo({ to, icono, titulo, detalle }: AtajoProps) {
  return (
    <Link
      to={to}
      className="flex min-h-20 items-center gap-4 px-4 py-4 transition-colors duration-150 hover:bg-copy sm:px-6"
    >
      <span className="text-carbon">{icono}</span>
      <span className="min-w-0 flex-1">
        <span className="block text-lg font-bold">{titulo}</span>
        <span className="block text-base text-soft">{detalle}</span>
      </span>
      <IconoFlecha className="text-soft" />
    </Link>
  )
}
