import { useEffect, useRef, useState, useSyncExternalStore } from 'react'
import type { ReactNode } from 'react'
import { NavLink, Outlet, useLocation } from 'react-router'
import type { Me } from '../api/client'
import { cn } from '../shared/lib/cn'
import { Button } from '../shared/ui/Button'
import { IconoCerrar, IconoCompras, IconoInicio, IconoInsumos, IconoMenu, IconoSalir } from '../shared/ui/icons'

type Props = {
  usuario: Me
  onLogout: () => Promise<void>
}

type Enlace = { to: string; label: string; icono: ReactNode; soloDuenio?: boolean }
type Grupo = { etiqueta: string; enlaces: Enlace[] }

const grupos: Grupo[] = [
  { etiqueta: 'General', enlaces: [{ to: '/', label: 'Inicio', icono: <IconoInicio className="size-5" /> }] },
  {
    etiqueta: 'Abastecimiento',
    enlaces: [
      { to: '/insumos', label: 'Insumos', icono: <IconoInsumos className="size-5" />, soloDuenio: true },
      { to: '/compras', label: 'Compras', icono: <IconoCompras className="size-5" />, soloDuenio: true },
    ],
  },
]

/** Breadcrumb of the current screen, from the first URL segment. */
function migas(pathname: string): string[] {
  if (pathname.startsWith('/insumos')) return ['Abastecimiento', 'Insumos']
  if (pathname.startsWith('/compras')) return ['Abastecimiento', 'Compras']
  return ['Inicio']
}

function iniciales(nombre: string): string {
  const letras = nombre
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((palabra) => palabra[0]?.toUpperCase() ?? '')
    .join('')
  return letras || '?'
}

/** The product block: initials mark, name and subtitle. */
function Producto({ oscuro }: { oscuro: boolean }) {
  return (
    <div className="flex min-w-0 items-center gap-3">
      <span
        aria-hidden="true"
        className="grid size-9 shrink-0 place-items-center rounded-control bg-accent text-sm font-semibold text-white"
      >
        EO
      </span>
      <div className="min-w-0 leading-tight">
        <p className={cn('truncate font-semibold', oscuro ? 'text-rail-ink' : 'text-ink')}>Empanadas Ops</p>
        <p className={cn('truncate text-xs', oscuro ? 'text-rail-soft' : 'text-soft')}>Gestión del local</p>
      </div>
    </div>
  )
}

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
  const { pathname } = useLocation()
  const ruta = migas(pathname)
  const gruposVisibles = grupos
    .map((g) => ({ ...g, enlaces: g.enlaces.filter((e) => !e.soloDuenio || usuario.rol === 'DUENIO') }))
    .filter((g) => g.enlaces.length > 0)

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
        className="sr-only focus:not-sr-only focus:fixed focus:top-2 focus:left-2 focus:z-50 focus:rounded-control focus:bg-navy focus:px-4 focus:py-2 focus:font-semibold focus:text-white"
      >
        Saltar al contenido
      </a>

      {/* Below 1024px: product name and the button that opens the sidebar as a drawer. */}
      <header className="sticky top-0 z-20 flex items-center justify-between gap-3 border-b border-line bg-panel px-4 py-2 sm:px-6 lg:hidden">
        <Producto oscuro={false} />
        <Button
          ref={botonMenuRef}
          variant="secondary"
          aria-expanded={abierto}
          aria-controls="panel-lateral"
          onClick={() => setAbierto(true)}
        >
          <IconoMenu className="size-5" />
          Menú
        </Button>
      </header>

      {/* From 1024px: top bar with the breadcrumb. */}
      <header className="sticky top-0 z-20 hidden h-14 items-center border-b border-line bg-panel px-10 lg:ml-64 lg:flex">
        <nav aria-label="Ruta">
          <ol className="flex items-center gap-2 text-sm">
            {ruta.map((miga, i) => {
              const ultima = i === ruta.length - 1
              return (
                <li key={miga} className="flex items-center gap-2">
                  {i > 0 && (
                    <span aria-hidden="true" className="text-soft">
                      /
                    </span>
                  )}
                  <span aria-current={ultima ? 'page' : undefined} className={ultima ? 'font-semibold text-ink' : 'text-soft'}>
                    {miga}
                  </span>
                </li>
              )
            })}
          </ol>
        </nav>
      </header>

      <div
        aria-hidden="true"
        onClick={() => setAbierto(false)}
        className={cn(
          'fixed inset-y-0 right-0 left-0 z-30 bg-ink/50 transition-opacity duration-200 lg:hidden',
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
        <div className="flex items-center justify-between gap-2 border-b border-rail-line px-4 py-4">
          <Producto oscuro />
          <Button variant="rail" className="lg:hidden" onClick={() => setAbierto(false)}>
            <IconoCerrar className="size-5" />
            <span className="sr-only">Cerrar menú</span>
          </Button>
        </div>

        <nav aria-label="Principal" className="flex-1 space-y-5 overflow-y-auto px-3 py-4">
          {gruposVisibles.map((grupo) => (
            <div key={grupo.etiqueta}>
              <p className="px-3 pb-1.5 text-xs font-semibold tracking-wider text-rail-soft uppercase">{grupo.etiqueta}</p>
              <ul className="space-y-0.5">
                {grupo.enlaces.map((enlace) => (
                  <li key={enlace.to}>
                    <NavLink
                      to={enlace.to}
                      end={enlace.to === '/'}
                      onClick={() => setAbierto(false)}
                      className={({ isActive }) =>
                        cn(
                          'relative flex min-h-11 items-center gap-3 rounded-control px-3 text-sm font-medium transition-colors duration-150',
                          isActive
                            ? 'bg-rail-active text-white before:absolute before:inset-y-2 before:left-0 before:w-0.5 before:rounded-full before:bg-white'
                            : 'text-rail-soft hover:bg-white/5 hover:text-rail-ink',
                        )
                      }
                    >
                      {enlace.icono}
                      {enlace.label}
                    </NavLink>
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </nav>

        <div className="space-y-3 border-t border-rail-line px-4 py-4">
          <div className="flex items-center gap-3">
            <span
              aria-hidden="true"
              className="grid size-9 shrink-0 place-items-center rounded-control bg-rail-active text-sm font-semibold"
            >
              {iniciales(usuario.nombre)}
            </span>
            <div className="min-w-0 leading-tight">
              <p className="truncate text-sm font-semibold">{usuario.nombre}</p>
              {usuario.nombre !== rolVisible && <p className="truncate text-xs text-rail-soft">{rolVisible}</p>}
            </div>
          </div>
          <Button variant="rail" className="w-full" onClick={handleLogout} disabled={saliendo}>
            <IconoSalir className="size-5" />
            {saliendo ? 'Saliendo…' : 'Salir'}
          </Button>
        </div>
      </aside>

      <main id="contenido" tabIndex={-1} className="focus-visible:outline-none lg:pl-64">
        <div className="mx-auto max-w-[80rem] px-4 py-6 sm:px-6 lg:px-10 lg:py-8">
          <Outlet />
        </div>
      </main>
    </div>
  )
}
