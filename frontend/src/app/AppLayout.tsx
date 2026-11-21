import { useEffect, useRef, useState, useSyncExternalStore } from 'react'
import type { ReactNode } from 'react'
import { NavLink, Outlet, useLocation } from 'react-router'
import type { Me } from '../api/client'
import { cn } from '../shared/lib/cn'
import { Button } from '../shared/ui/Button'
import {
  IconoCalendario,
  IconoCerrar,
  IconoCompras,
  IconoInicio,
  IconoInsumos,
  IconoMenu,
  IconoMoneda,
  IconoProductos,
  IconoReloj,
  IconoSalir,
} from '../shared/ui/icons'
import { Logo } from '../shared/ui/Logo'
import { IconoImprimir } from '../features/pedidos/toma/iconos'

type Props = {
  usuario: Me
  onLogout: () => Promise<void>
}

/** `exacto`: active only on that exact path ("/pedidos" must not light up on "/pedidos/nuevo"). */
type Enlace = { to: string; label: string; icono: ReactNode; soloDuenio?: boolean; exacto?: boolean }
type Grupo = { etiqueta: string; enlaces: Enlace[] }

const grupos: Grupo[] = [
  { etiqueta: 'General', enlaces: [{ to: '/', label: 'Inicio', icono: <IconoInicio className="size-4.5" /> }] },
  // The counter: taking orders and following them through the night (staff and owner).
  { etiqueta: 'Atención', enlaces: [
    { to: '/pedidos/nuevo', label: 'Tomar pedido', icono: <IconoImprimir className="size-4.5" /> },
    { to: '/pedidos', label: 'Comandas', icono: <IconoReloj className="size-4.5" />, exacto: true },
  ] },
  {
    // Everything behind the counter: what an empanada costs and sells for. WhatsApp will get its own group.
    etiqueta: 'Gestión',
    enlaces: [
      { to: '/productos', label: 'Productos', icono: <IconoProductos className="size-4.5" />, soloDuenio: true },
      { to: '/catalogo', label: 'Catálogo', icono: <IconoMoneda className="size-4.5" />, soloDuenio: true },
      { to: '/costos-fijos', label: 'Costos fijos', icono: <IconoCalendario className="size-4.5" />, soloDuenio: true },
      { to: '/insumos', label: 'Insumos', icono: <IconoInsumos className="size-4.5" />, soloDuenio: true },
      { to: '/compras', label: 'Compras', icono: <IconoCompras className="size-4.5" />, soloDuenio: true },
    ],
  },
]

/** Breadcrumb of the current screen, from the first URL segment. */
function migas(pathname: string): string[] {
  if (pathname.startsWith('/pedidos')) return ['Atención', pathname.startsWith('/pedidos/nuevo') ? 'Tomar pedido' : 'Comandas']
  if (pathname.startsWith('/insumos/movimientos')) return ['Gestión', 'Insumos', 'Movimientos']
  if (pathname.startsWith('/insumos')) return ['Gestión', 'Insumos']
  if (pathname.startsWith('/productos/movimientos')) return ['Gestión', 'Productos', 'Movimientos']
  if (pathname.startsWith('/compras')) return ['Gestión', 'Compras']
  if (pathname.startsWith('/catalogo/tarifas')) return ['Gestión', 'Catálogo', 'Tarifas']
  if (pathname.startsWith('/catalogo/combos')) return ['Gestión', 'Catálogo', 'Combos']
  if (pathname.startsWith('/catalogo/cotizar')) return ['Gestión', 'Catálogo', 'Cotizar']
  if (pathname.startsWith('/catalogo')) return ['Gestión', 'Catálogo']
  if (pathname.startsWith('/costos-fijos/equilibrio')) return ['Gestión', 'Costos fijos', 'Equilibrio']
  if (pathname.startsWith('/costos-fijos')) return ['Gestión', 'Costos fijos']
  if (pathname.startsWith('/productos')) return ['Gestión', 'Productos']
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

/**
 * The shop block on the bordo surfaces (sidebar and phone top bar): initials
 * mark (a placeholder until the logo exists), the shop's name and a subtitle.
 */
function Producto() {
  return (
    <div className="flex min-w-0 items-center gap-2.5">
      <Logo />
      <p className="min-w-0 text-base leading-tight font-semibold text-rail-ink">La Casa de las Empanadas</p>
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
  // Order screen = the paper comanda at full width (artboard 05): tighter frame, no max width.
  const pantallaMostrador = pathname.startsWith('/pedidos/nuevo')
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
        className="sr-only focus:not-sr-only focus:fixed focus:top-2 focus:left-2 focus:z-50 focus:rounded-control focus:bg-bordo focus:px-4 focus:py-2 focus:font-semibold focus:text-white"
      >
        Saltar al contenido
      </a>

      {/* Below 1024px: the shop block on bordo and the button that opens the sidebar as a drawer. */}
      <header
        data-rail
        className="sticky top-0 z-20 flex items-center justify-between gap-3 bg-rail px-4 py-2 sm:px-6 lg:hidden"
      >
        <Producto />
        <Button
          ref={botonMenuRef}
          variant="rail"
          className="shrink-0"
          aria-expanded={abierto}
          aria-controls="panel-lateral"
          onClick={() => setAbierto(true)}
        >
          <IconoMenu className="size-4.5" />
          Menú
        </Button>
      </header>

      {/* From 1024px: top bar with the breadcrumb. */}
      <header className="sticky top-0 z-20 hidden h-12 items-center border-b border-line bg-panel px-8 lg:ml-60 lg:flex">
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
          'transition-transform duration-200 ease-out lg:w-60 lg:max-w-none lg:translate-x-0',
          abierto ? 'translate-x-0' : '-translate-x-full',
        )}
      >
        <div className="flex items-center justify-between gap-2 border-b border-rail-line px-4 py-3.5">
          <Producto />
          <Button variant="rail" icono className="lg:hidden" onClick={() => setAbierto(false)}>
            <IconoCerrar className="size-4.5" />
            <span className="sr-only">Cerrar menú</span>
          </Button>
        </div>

        <nav aria-label="Principal" className="flex-1 space-y-4 overflow-y-auto px-3 py-4">
          {gruposVisibles.map((grupo) => (
            <div key={grupo.etiqueta}>
              <p className="px-2.5 pb-1 text-xs font-semibold tracking-wider text-rail-soft uppercase">{grupo.etiqueta}</p>
              <ul className="space-y-0.5">
                {grupo.enlaces.map((enlace) => (
                  <li key={enlace.to}>
                    <NavLink
                      to={enlace.to}
                      end={enlace.to === '/' || enlace.exacto}
                      onClick={() => setAbierto(false)}
                      className={({ isActive }) =>
                        cn(
                          // 44px touch rows in the drawer, 36px in the fixed sidebar.
                          'relative flex min-h-11 items-center gap-2.5 rounded-control px-2.5 text-base font-medium transition-colors duration-150 lg:min-h-9',
                          isActive
                            ? 'bg-rail-active font-semibold text-white before:absolute before:inset-y-1.5 before:left-0 before:w-[3px] before:rounded-full before:bg-pastel'
                            : 'text-rail-soft hover:bg-white/8 hover:text-rail-ink',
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

        <div className="space-y-3 border-t border-rail-line px-4 py-3.5">
          <div className="flex items-center gap-2.5">
            <span
              aria-hidden="true"
              className="grid size-8 shrink-0 place-items-center rounded-control bg-rail-active text-sm font-semibold"
            >
              {iniciales(usuario.nombre)}
            </span>
            <div className="min-w-0 leading-tight">
              <p className="truncate text-base font-semibold">{usuario.nombre}</p>
              {usuario.nombre !== rolVisible && <p className="truncate text-xs text-rail-soft">{rolVisible}</p>}
            </div>
          </div>
          <Button variant="rail" className="w-full" onClick={handleLogout} disabled={saliendo}>
            <IconoSalir className="size-4.5" />
            {saliendo ? 'Saliendo…' : 'Salir'}
          </Button>
        </div>
      </aside>

      <main id="contenido" tabIndex={-1} className="focus-visible:outline-none lg:pl-60">
        <div className={pantallaMostrador ? 'p-3 lg:px-3 lg:py-2' : 'mx-auto max-w-[80rem] px-3 py-4 sm:px-6 sm:py-5 lg:px-8 lg:py-6'}>
          <Outlet />
        </div>
      </main>
    </div>
  )
}
