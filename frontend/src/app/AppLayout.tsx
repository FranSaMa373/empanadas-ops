import { useState } from 'react'
import { NavLink, Outlet } from 'react-router'
import type { Me } from '../api/client'
import { cn } from '../shared/lib/cn'
import { Button } from '../shared/ui/Button'

type Props = {
  usuario: Me
  onLogout: () => Promise<void>
}

type Enlace = { to: string; label: string; soloDuenio?: boolean }

const enlaces: Enlace[] = [
  { to: '/', label: 'Inicio' },
  { to: '/insumos', label: 'Insumos', soloDuenio: true },
  { to: '/compras', label: 'Compras', soloDuenio: true },
]

export function AppLayout({ usuario, onLogout }: Props) {
  const [saliendo, setSaliendo] = useState(false)
  const visibles = enlaces.filter((e) => !e.soloDuenio || usuario.rol === 'DUENIO')

  async function handleLogout() {
    setSaliendo(true)
    try {
      await onLogout()
    } finally {
      setSaliendo(false)
    }
  }

  return (
    <div className="min-h-dvh">
      <header className="border-b border-line bg-surface">
        <div className="mx-auto flex max-w-5xl flex-wrap items-center justify-between gap-x-6 gap-y-2 px-6 py-3">
          <div>
            <p className="text-sm font-semibold">Empanadas Ops</p>
            <p className="text-xs text-muted">
              {usuario.nombre} · {usuario.rol === 'DUENIO' ? 'Dueño' : 'Empleado'}
            </p>
          </div>

          <nav aria-label="Principal" className="order-last flex w-full gap-1 sm:order-none sm:w-auto">
            {visibles.map((enlace) => (
              <NavLink
                key={enlace.to}
                to={enlace.to}
                end={enlace.to === '/'}
                className={({ isActive }) =>
                  cn(
                    'inline-flex min-h-11 items-center rounded-lg px-3 text-sm font-medium transition-colors',
                    isActive ? 'bg-canvas text-ink' : 'text-muted hover:bg-canvas hover:text-ink',
                  )
                }
              >
                {enlace.label}
              </NavLink>
            ))}
          </nav>

          <Button variant="ghost" onClick={handleLogout} disabled={saliendo}>
            {saliendo ? 'Saliendo…' : 'Salir'}
          </Button>
        </div>
      </header>

      <main className="mx-auto max-w-5xl px-6 py-8">
        <Outlet />
      </main>
    </div>
  )
}
