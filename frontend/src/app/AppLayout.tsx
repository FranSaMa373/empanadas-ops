import { useEffect, useRef, useState, useSyncExternalStore } from 'react'
import type { ReactNode } from 'react'
import { NavLink, Outlet } from 'react-router'
import type { Me } from '../api/client'
import { cn } from '../shared/lib/cn'
import { Button } from '../shared/ui/Button'
import { IconoCerrar, IconoCompras, IconoInicio, IconoInsumos, IconoMenu, IconoSalir } from '../shared/ui/icons'

type Props = {
  usuario: Me
  onLogout: () => Promise<void>
}

type Enlace = { to: string; label: string; icono: ReactNode; soloDuenio?: boolean }

const enlaces: Enlace[] = [
  { to: '/', label: 'Inicio', icono: <IconoInicio /> },
  { to: '/insumos', label: 'Insumos', icono: <IconoInsumos />, soloDuenio: true },
  { to: '/compras', label: 'Compras', icono: <IconoCompras />, soloDuenio: true },
]

const consultaEscritorio = '(min-width: 1024px)'

function suscribirEscritorio(avisar: () => void) {
  const media = window.matchMedia(consultaEscritorio)
  media.addEventListener('change', avisar)
  return () => media.removeEventListener('change', avisar)
}

const esEscritorioAhora = () => window.matchMedia(consultaEscritorio).matches

export function AppLayout({ usuario, onLogout }: Props) {
  const [saliendo, setSaliendo] = useState(false)
  const [abierto, setAbierto] = useState(false)
  const escritorio = useSyncExternalStore(suscribirEscritorio, esEscritorioAhora, () => true)
  const panelRef = useRef<HTMLElement>(null)
  const botonMenuRef = useRef<HTMLButtonElement>(null)
  const rolVisible = usuario.rol === 'DUENIO' ? 'Dueño' : 'Empleado'
  const visibles = enlaces.filter((e) => !e.soloDuenio || usuario.rol === 'DUENIO')

  // Below 1024px the sidebar is a drawer: while open it is a modal dialog.
  const modal = !escritorio && abierto

  useEffect(() => {
    if (!modal) return
    const panel = panelRef.current
    const botonMenu = botonMenuRef.current
    if (!panel) return

    const enfocables = () => Array.from(panel.querySelectorAll<HTMLElement>('a[href], button:not([disabled])'))
    enfocables()[0]?.focus()

    const overflowPrevio = document.body.style.overflow
    document.body.style.overflow = 'hidden'

    function onKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        setAbierto(false)
        return
      }
      if (event.key !== 'Tab') return

      // Focus trap: Tab and Shift+Tab loop inside the drawer.
      const lista = enfocables()
      const primero = lista[0]
      const ultimo = lista[lista.length - 1]
      if (!primero || !ultimo) return
      if (event.shiftKey && document.activeElement === primero) {
        event.preventDefault()
        ultimo.focus()
      } else if (!event.shiftKey && document.activeElement === ultimo) {
        event.preventDefault()
        primero.focus()
      }
    }

    document.addEventListener('keydown', onKeyDown)
    return () => {
      document.removeEventListener('keydown', onKeyDown)
      document.body.style.overflow = overflowPrevio
      botonMenu?.focus()
    }
  }, [modal])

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
      <a
        href="#contenido"
        className="sr-only focus:not-sr-only focus:fixed focus:top-2 focus:left-2 focus:z-50 focus:rounded-md focus:bg-carbon focus:px-4 focus:py-2 focus:font-semibold focus:text-white"
      >
        Saltar al contenido
      </a>

      <header className="sticky top-0 z-20 flex items-center justify-between gap-3 border-b border-rule bg-paper px-4 py-2 sm:px-6 lg:hidden">
        <p className="cifra truncate text-xl font-bold">Empanadas Ops</p>
        <Button
          ref={botonMenuRef}
          variant="secondary"
          aria-expanded={abierto}
          aria-controls="panel-lateral"
          onClick={() => setAbierto(true)}
        >
          <IconoMenu />
          Menú
        </Button>
      </header>

      <div
        aria-hidden="true"
        onClick={() => setAbierto(false)}
        className={cn(
          'fixed inset-0 z-30 bg-ink/50 transition-opacity duration-200 lg:hidden',
          abierto ? 'opacity-100' : 'pointer-events-none opacity-0',
        )}
      />

      <aside
        id="panel-lateral"
        ref={panelRef}
        data-rail
        role={modal ? 'dialog' : undefined}
        aria-modal={modal ? true : undefined}
        aria-label="Menú"
        inert={!escritorio && !abierto}
        className={cn(
          'fixed inset-y-0 left-0 z-40 flex w-72 max-w-[85vw] flex-col bg-rail text-rail-ink',
          'transition-transform duration-200 ease-out lg:w-64 lg:max-w-none lg:translate-x-0',
          abierto ? 'translate-x-0' : '-translate-x-full',
        )}
      >
        <div className="flex items-center justify-between gap-2 px-4 py-4">
          <p className="cifra text-2xl font-bold">Empanadas Ops</p>
          <Button variant="rail" className="lg:hidden" onClick={() => setAbierto(false)}>
            <IconoCerrar />
            <span className="sr-only">Cerrar menú</span>
          </Button>
        </div>

        <nav aria-label="Principal" className="flex-1 overflow-y-auto px-3 py-2">
          <ul className="space-y-1">
            {visibles.map((enlace) => (
              <li key={enlace.to}>
                <NavLink
                  to={enlace.to}
                  end={enlace.to === '/'}
                  onClick={() => setAbierto(false)}
                  className={({ isActive }) =>
                    cn(
                      'flex min-h-12 items-center gap-3 rounded-md px-3 text-base font-semibold transition-colors duration-150',
                      isActive ? 'bg-paper text-ink' : 'text-rail-ink hover:bg-white/10',
                    )
                  }
                >
                  {enlace.icono}
                  {enlace.label}
                </NavLink>
              </li>
            ))}
          </ul>
        </nav>

        <div className="space-y-3 border-t border-rail-line px-4 py-4">
          <div>
            <p className="truncate text-base font-semibold">{usuario.nombre}</p>
            {usuario.nombre !== rolVisible && <p className="text-base text-rail-soft">{rolVisible}</p>}
          </div>
          <Button variant="rail" className="w-full" onClick={handleLogout} disabled={saliendo}>
            <IconoSalir />
            {saliendo ? 'Saliendo…' : 'Salir'}
          </Button>
        </div>
      </aside>

      <main id="contenido" tabIndex={-1} className="lg:pl-64">
        <div className="mx-auto max-w-[72rem] px-4 py-6 sm:px-6 sm:py-8 lg:px-10 lg:py-10">
          <Outlet />
        </div>
      </main>
    </div>
  )
}
