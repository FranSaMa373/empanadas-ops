import { useEffect, useRef, useState, useSyncExternalStore } from 'react'
import { NavLink, Outlet, useLocation } from 'react-router'
import type { Me } from '../api/client'
import { cn } from '../shared/lib/cn'
import { Button } from '../shared/ui/Button'
import { IconoCerrar, IconoEngranaje, IconoMenu, IconoSalir } from '../shared/ui/icons'
import { Logo } from '../shared/ui/Logo'
import { Tooltip } from '../shared/ui/Tooltip'
import { configuracion, grupos, migas, type Enlace } from './navegacion'

type Props = {
  usuario: Me
  onLogout: () => Promise<void>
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

/** One sidebar link: 44px touch rows in the drawer, 36px in the fixed sidebar. */
function EnlaceLateral({ enlace, pathname, onIr }: { enlace: Enlace; pathname: string; onIr: () => void }) {
  const clases = (activo: boolean) =>
    cn(
      'relative flex min-h-11 items-center gap-2.5 rounded-control px-2.5 text-base font-medium transition-colors duration-150 lg:min-h-9',
      activo
        ? 'bg-rail-active font-semibold text-white before:absolute before:inset-y-1.5 before:left-0 before:w-[3px] before:rounded-full before:bg-pastel'
        : 'text-rail-soft hover:bg-white/8 hover:text-rail-ink',
    )
  const propio = enlace.activa?.(pathname)
  return (
    <NavLink
      to={enlace.to}
      end={enlace.to === '/'}
      onClick={onIr}
      // With its own rule, NavLink's aria-current follows it too.
      aria-current={propio === undefined ? undefined : propio ? 'page' : false}
      className={({ isActive }) => clases(propio ?? isActive)}
    >
      {enlace.icono}
      {enlace.label}
    </NavLink>
  )
}

const iconoPie =
  'inline-grid size-11 shrink-0 place-items-center rounded-control text-rail-soft transition-colors duration-150 hover:bg-white/10 hover:text-rail-ink lg:size-9'

/**
 * The gear at the end of the profile line (S9, S11: "Dueño ……… ⚙"): a universal symbol, so no visible
 * label — aria-label and tooltip only. Lit like a sidebar link while on Configuración.
 */
function EngranajeConfiguracion({ onIr }: { onIr: () => void }) {
  return (
    <Tooltip texto={configuracion.label} alinear="fin">
      <NavLink
        to={configuracion.to}
        onClick={onIr}
        aria-label={configuracion.label}
        className={({ isActive }) => cn(iconoPie, isActive && 'bg-rail-active text-white')}
      >
        <IconoEngranaje className="size-5" />
      </NavLink>
    </Tooltip>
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
        {/* The universal ☰ alone (S11): its name is the aria-label. */}
        <Button
          ref={botonMenuRef}
          variant="rail"
          icono
          className="shrink-0"
          aria-label="Menú"
          aria-expanded={abierto}
          aria-controls="panel-lateral"
          onClick={() => setAbierto(true)}
        >
          <IconoMenu className="size-5" />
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
          <Button variant="rail" icono className="lg:hidden" aria-label="Cerrar menú" onClick={() => setAbierto(false)}>
            <IconoCerrar className="size-4.5" />
          </Button>
        </div>

        <nav aria-label="Principal" className="flex-1 space-y-4 overflow-y-auto px-3 py-4">
          {gruposVisibles.map((grupo) => (
            <div key={grupo.etiqueta}>
              <p className="px-2.5 pb-1 text-xs font-semibold tracking-wider text-rail-soft uppercase">{grupo.etiqueta}</p>
              <ul className="space-y-0.5">
                {grupo.enlaces.map((enlace) => (
                  <li key={enlace.to}>
                    <EnlaceLateral enlace={enlace} pathname={pathname} onIr={() => setAbierto(false)} />
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </nav>

        {/*
          One line (S11, L13): the profile, then the owner's gear and the logout, right-aligned.
          Universal symbols carry no visible label: aria-label and tooltip only.
        */}
        <div data-perfil className="flex items-center gap-1 border-t border-rail-line py-3 pr-2 pl-4">
          <span
            aria-hidden="true"
            className="grid size-8 shrink-0 place-items-center rounded-control bg-rail-active text-sm font-semibold"
          >
            {iniciales(usuario.nombre)}
          </span>
          <div className="ml-1.5 min-w-0 flex-1 leading-tight">
            <p className="truncate text-base font-semibold">{usuario.nombre}</p>
            {usuario.nombre !== rolVisible && <p className="truncate text-xs text-rail-soft">{rolVisible}</p>}
          </div>
          {usuario.rol === 'DUENIO' && (
            <EngranajeConfiguracion onIr={() => setAbierto(false)} />
          )}
          <Tooltip texto={saliendo ? 'Saliendo…' : 'Salir'} alinear="fin">
            <button
              type="button"
              className={cn(iconoPie, 'disabled:cursor-not-allowed disabled:opacity-50')}
              aria-label={saliendo ? 'Saliendo…' : 'Salir'}
              onClick={handleLogout}
              disabled={saliendo}
            >
              <IconoSalir className="size-5" />
            </button>
          </Tooltip>
        </div>
      </aside>

      <main id="contenido" tabIndex={-1} className="focus-visible:outline-none lg:pl-60">
        <div className="mx-auto max-w-[80rem] px-3 py-4 sm:px-6 sm:py-5 lg:px-8 lg:py-6">
          <Outlet />
        </div>
      </main>
    </div>
  )
}
