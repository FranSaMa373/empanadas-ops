import { useEffect, useRef, useState, useSyncExternalStore } from 'react'
import { NavLink, Outlet, useLocation } from 'react-router'
import type { Me } from '../api/client'
import { cn } from '../shared/lib/cn'
import { IconoCerrar, IconoEngranaje, IconoMenu, IconoSalir } from '../shared/ui/icons'
import { useAlertasPedidos } from '../features/pedidos/alertas/useAlertasPedidos'
import { cantidadPendiente } from '../features/pedidos/comandas/movimientosPendientes'
import { AvisoSinConexion } from './AvisoSinConexion'
import { ControlSonido } from './ControlSonido'
import { IrA, type Destino } from './IrA'
import { consultaEscritorio, guardarPlegada, leerPlegada } from './menuLateral'
import { configuracion, cuenta, grupos, migas, type Enlace } from './navegacion'
import { PistaLateral } from './PistaLateral'
import { useEnLinea } from './useConexion'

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

const NOMBRE_LOCAL = 'La Casa de las Empanadas'

/** The shop's mark (the favicon, a placeholder until the real logo exists). Decorative: the name is beside it. */
function Marca() {
  return <img src="/favicon.svg" alt="" width={28} height={28} className="size-7 shrink-0 rounded-control" />
}

/** The shop block: mark and name; folded, only the mark (the name stays for screen readers). */
function Producto({ plegada = false }: { plegada?: boolean }) {
  return (
    <div className={cn('flex min-h-11 min-w-0 items-center gap-2', plegada ? 'justify-center' : 'flex-1 pl-1.5')}>
      <Marca />
      <p className={cn('min-w-0 text-sm leading-tight font-semibold tracking-tight text-ink', plegada && 'sr-only')}>
        {NOMBRE_LOCAL}
      </p>
    </div>
  )
}

/** Quiet icon-only control of the light sidebar and phone bar: 44px hit area, soft ink. */
const iconoBoton =
  'inline-grid size-11 shrink-0 place-items-center rounded-control text-soft transition-colors duration-150 hover:bg-wash hover:text-ink disabled:cursor-not-allowed disabled:opacity-50'

/** One sidebar link: icon first, 44px rows. Bordo only on the current page. */
function EnlaceLateral(props: { enlace: Enlace; pathname: string; onIr: () => void; plegada: boolean }) {
  const { enlace, pathname, onIr, plegada } = props
  const clases = (activo: boolean) =>
    cn(
      'flex min-h-11 items-center gap-2.5 rounded-control text-base transition-colors duration-150',
      plegada ? 'justify-center' : 'px-2.5',
      activo ? 'bg-wash font-semibold text-bordo' : 'font-medium text-soft hover:bg-page hover:text-ink',
    )
  const propio = enlace.activa?.(pathname)
  return (
    <PistaLateral texto={enlace.label} activa={plegada} className="block">
      <NavLink
        to={enlace.to}
        end={enlace.to === '/'}
        onClick={onIr}
        // With its own rule, NavLink's aria-current follows it too.
        aria-current={propio === undefined ? undefined : propio ? 'page' : false}
        className={({ isActive }) => clases(propio ?? isActive)}
      >
        {enlace.icono}
        <span className={cn('truncate', plegada && 'sr-only')}>{enlace.label}</span>
      </NavLink>
    </PistaLateral>
  )
}

/** The fold control (S3): icon only, tucked in the brand row's corner; under the mark when folded. */
function IconoPlegar({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 24 24" aria-hidden="true" focusable="false" className={className} fill="none" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" strokeLinejoin="round">
      <rect x="3.5" y="4" width="17" height="16" rx="2" />
      <path d="M9 4v16M15.5 9.5 13 12l2.5 2.5" />
    </svg>
  )
}

function suscribirEscritorio(avisar: () => void) {
  const media = window.matchMedia(consultaEscritorio)
  media.addEventListener('change', avisar)
  return () => media.removeEventListener('change', avisar)
}

const esEscritorioAhora = () => window.matchMedia(consultaEscritorio).matches

export function AppLayout({ usuario, onLogout }: Props) {
  const [saliendo, setSaliendo] = useState(false)
  // Logging out needs the server (S4): offline it would leave the session open there.
  const enLinea = useEnLinea()
  // Sound alerts for new orders and close pickups (S3), on every screen of the session.
  useAlertasPedidos()
  const [abierto, setAbierto] = useState(false)
  const [colapsada, setColapsada] = useState(leerPlegada)
  const escritorio = useSyncExternalStore(suscribirEscritorio, esEscritorioAhora, () => true)
  const panelRef = useRef<HTMLElement>(null)
  const botonMenuRef = useRef<HTMLButtonElement>(null)
  const esDuenio = usuario.rol === 'DUENIO'
  const rolVisible = esDuenio ? 'Dueño' : 'Empleado'
  const { pathname } = useLocation()
  const ruta = migas(pathname)
  const gruposVisibles = grupos
    .map((g) => ({ ...g, enlaces: g.enlaces.filter((e) => !e.soloDuenio || esDuenio) }))
    .filter((g) => g.enlaces.length > 0)
  const destinos: Destino[] = [
    ...gruposVisibles.flatMap((g) => g.enlaces.map((e) => ({ to: e.to, label: e.label, grupo: g.etiqueta, icono: e.icono }))),
    ...(esDuenio ? [{ to: configuracion.to, label: configuracion.label, grupo: 'Cuenta', icono: configuracion.icono }] : []),
    { to: cuenta.to, label: cuenta.label, grupo: 'Cuenta', icono: cuenta.icono },
  ]

  // Below 1024px the sidebar is a drawer: while open it is a modal dialog.
  const modal = !escritorio && abierto
  // Folding only applies to the fixed desktop sidebar; the phone drawer always shows the labels.
  const plegada = escritorio && colapsada
  const nombrePlegar = plegada ? 'Desplegar menú' : 'Plegar menú'
  const cerrarCajon = () => setAbierto(false)

  function alternarPlegada() {
    setColapsada((actual) => {
      const nueva = !actual
      guardarPlegada(nueva)
      return nueva
    })
  }

  useEffect(() => {
    if (!modal) return
    const panel = panelRef.current
    const botonMenu = botonMenuRef.current
    if (!panel) return

    // Only what is on screen: the desktop fold control sits in the drawer's DOM but is hidden there.
    const enfocables = () =>
      Array.from(panel.querySelectorAll<HTMLElement>('a[href], button:not([disabled])')).filter(
        (el) => el.getClientRects().length > 0,
      )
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
    // Moves made offline that did not reach the server yet are dropped on logout (S5): say so first.
    const pendientes = cantidadPendiente()
    const aviso =
      pendientes === 1
        ? 'Hay 1 cambio de estado sin enviar. Si salís, se pierde. ¿Salir igual?'
        : `Hay ${pendientes} cambios de estado sin enviar. Si salís, se pierden. ¿Salir igual?`
    if (pendientes > 0 && !window.confirm(aviso)) return
    setSaliendo(true)
    try {
      await onLogout()
    } finally {
      setSaliendo(false)
    }
  }

  const nombreSalir = saliendo ? 'Saliendo…' : enLinea ? 'Salir' : 'Salir (sin conexión, esperá a que vuelva)'

  return (
    <div className="min-h-dvh">
      <a
        href="#contenido"
        className="sr-only focus:not-sr-only focus:fixed focus:top-2 focus:left-2 focus:z-50 focus:rounded-control focus:bg-bordo focus:px-4 focus:py-2 focus:font-semibold focus:text-white"
      >
        Saltar al contenido
      </a>

      {/* Below 1024px: a light bar with the ☰ that opens the sidebar as a drawer, and the shop. */}
      <header className="sticky top-0 z-20 flex items-center gap-1 border-b border-line bg-panel px-1.5 py-1 sm:px-4 lg:hidden">
        <button
          ref={botonMenuRef}
          type="button"
          className={iconoBoton}
          aria-label="Menú"
          aria-expanded={abierto}
          aria-controls="panel-lateral"
          onClick={() => setAbierto(true)}
        >
          <IconoMenu className="size-5" />
        </button>
        <Producto />
        <AvisoSinConexion />
        <ControlSonido />
      </header>

      {/* From 1024px: a slim 48px bar with the breadcrumb and "Ir a…" (the Pedidos board's height counts on it). */}
      <header
        className={cn(
          'sticky top-0 z-20 hidden h-12 items-center gap-4 border-b border-line bg-page px-8 motion-safe:transition-[margin] motion-safe:duration-200 lg:flex',
          plegada ? 'lg:ml-16' : 'lg:ml-48',
        )}
      >
        <nav aria-label="Ruta" className="min-w-0">
          <ol className="flex items-baseline gap-1.5">
            {ruta.map((miga, i) => {
              const ultima = i === ruta.length - 1
              return (
                <li key={miga} className="flex min-w-0 items-baseline gap-1.5">
                  {i > 0 && (
                    <span aria-hidden="true" className="text-sm text-soft">
                      /
                    </span>
                  )}
                  <span
                    aria-current={ultima ? 'page' : undefined}
                    className={cn('truncate', ultima ? 'text-base font-semibold tracking-tight text-ink' : 'text-sm text-soft')}
                  >
                    {miga}
                  </span>
                </li>
              )
            })}
          </ol>
        </nav>
        <div className="ml-auto flex items-center gap-3">
          <AvisoSinConexion />
          <ControlSonido />
          <IrA destinos={destinos} />
        </div>
      </header>

      <div
        aria-hidden="true"
        onClick={cerrarCajon}
        className={cn(
          'fixed inset-0 z-30 bg-ink/50 transition-opacity duration-200 lg:hidden',
          abierto ? 'opacity-100' : 'pointer-events-none opacity-0',
        )}
      />

      <aside
        id="panel-lateral"
        ref={panelRef}
        data-lateral
        role={modal ? 'dialog' : undefined}
        aria-modal={modal ? true : undefined}
        aria-label="Menú"
        inert={!escritorio && !abierto}
        className={cn(
          'fixed inset-y-0 left-0 z-40 flex w-64 max-w-[85vw] flex-col border-r border-line bg-panel text-ink',
          'transition-[transform,width] duration-200 ease-out motion-reduce:transition-none lg:max-w-none lg:translate-x-0',
          plegada ? 'lg:w-16' : 'lg:w-48',
          abierto ? 'translate-x-0 shadow-dialog lg:shadow-none' : '-translate-x-full',
        )}
      >
        {/* Brand row: the shop, and in its corner the quiet fold control (desktop) or the drawer's X (phone). */}
        <div className={cn('flex px-2 pt-3 pb-2', plegada ? 'flex-col items-center gap-1' : 'items-center gap-1')}>
          <Producto plegada={plegada} />
          <PistaLateral texto={nombrePlegar} className="hidden lg:inline-flex">
            <button
              type="button"
              aria-label={nombrePlegar}
              aria-expanded={!plegada}
              aria-controls="panel-lateral"
              onClick={alternarPlegada}
              className={iconoBoton}
            >
              <IconoPlegar className={cn('size-4.5', plegada && '-scale-x-100')} />
            </button>
          </PistaLateral>
          <button type="button" className={cn(iconoBoton, 'lg:hidden')} aria-label="Cerrar menú" onClick={cerrarCajon}>
            <IconoCerrar className="size-4.5" />
          </button>
        </div>

        {/* A group of one link (Inicio, Pedidos) needs no visible heading: its name stays for screen readers. */}
        <nav aria-label="Principal" className="flex-1 overflow-x-hidden overflow-y-auto px-2 py-2">
          {gruposVisibles.map((grupo, i) => {
            const titulado = grupo.enlaces.length > 1
            return (
              <div key={grupo.etiqueta} className={cn(i > 0 && (titulado || plegada ? 'mt-3.5' : 'mt-0.5'))}>
                {plegada ? (
                  <>
                    <p className="sr-only">{grupo.etiqueta}</p>
                    {i > 0 && <hr aria-hidden="true" className="mx-2.5 mb-2 border-line" />}
                  </>
                ) : titulado ? (
                  <p className="truncate px-2.5 pb-1 text-xs font-medium text-soft">{grupo.etiqueta}</p>
                ) : (
                  <p className="sr-only">{grupo.etiqueta}</p>
                )}
                <ul className="space-y-0.5">
                  {grupo.enlaces.map((enlace) => (
                    <li key={enlace.to}>
                      <EnlaceLateral enlace={enlace} pathname={pathname} onIr={cerrarCajon} plegada={plegada} />
                    </li>
                  ))}
                </ul>
              </div>
            )
          })}
        </nav>

        {/*
          The profile in two rows: who is signed in, then the owner's gear and the logout.
          Universal symbols carry no visible label: aria-label and a hint only. Folded, all stack.
        */}
        <div
          data-perfil
          className={cn(
            'mx-2 flex border-t border-line pt-2 pb-3',
            plegada ? 'flex-col items-center gap-1' : 'flex-wrap items-center gap-x-2 gap-y-1 px-1.5',
          )}
        >
          {/* Who is signed in, as the link to Mi cuenta (S5): the alias, the role under it. */}
          <PistaLateral
            texto={plegada ? `${cuenta.label} · ${usuario.nombre} · ${rolVisible}` : cuenta.label}
            className={cn('flex min-w-0', !plegada && 'flex-1')}
          >
            <NavLink
              to={cuenta.to}
              onClick={cerrarCajon}
              data-cuenta
              className={({ isActive }) =>
                cn(
                  'flex min-h-11 min-w-0 flex-1 items-center gap-2 rounded-control transition-colors duration-150 hover:bg-wash',
                  plegada ? 'justify-center' : '-ml-1.5 px-1.5',
                  isActive && 'bg-wash',
                )
              }
            >
              <span
                aria-hidden="true"
                className="grid size-8 shrink-0 place-items-center rounded-full bg-pastel text-xs font-semibold text-bordo"
              >
                {iniciales(usuario.nombre)}
              </span>
              <span className={cn('min-w-0 flex-1 leading-tight', plegada && 'sr-only')}>
                <span className="sr-only">{cuenta.label}: </span>
                <span className="block truncate text-sm font-semibold">{usuario.nombre}</span>
                {usuario.nombre !== rolVisible && <span className="block truncate text-xs text-soft">{rolVisible}</span>}
              </span>
            </NavLink>
          </PistaLateral>
          <div className={cn('flex gap-1', plegada ? 'flex-col' : '-ml-1.5 basis-full')}>
            {esDuenio && (
              <PistaLateral texto={configuracion.label} className="inline-flex">
                <NavLink
                  to={configuracion.to}
                  onClick={cerrarCajon}
                  aria-label={configuracion.label}
                  className={({ isActive }) => cn(iconoBoton, isActive && 'bg-wash text-bordo hover:text-bordo')}
                >
                  <IconoEngranaje className="size-4.5" />
                </NavLink>
              </PistaLateral>
            )}
            <PistaLateral texto={nombreSalir} className="inline-flex">
              <button type="button" className={iconoBoton} aria-label={nombreSalir} onClick={handleLogout} disabled={saliendo || !enLinea}>
                <IconoSalir className="size-4.5" />
              </button>
            </PistaLateral>
          </div>
        </div>
      </aside>

      <main
        id="contenido"
        tabIndex={-1}
        className={cn(
          'focus-visible:outline-none motion-safe:transition-[padding] motion-safe:duration-200',
          plegada ? 'lg:pl-16' : 'lg:pl-48',
        )}
      >
        <div className="mx-auto max-w-[80rem] px-3 py-4 sm:px-6 sm:py-5 lg:px-8 lg:py-6">
          <Outlet />
        </div>
      </main>
    </div>
  )
}
