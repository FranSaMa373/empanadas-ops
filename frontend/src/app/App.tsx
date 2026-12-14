import { LoginPage } from '../features/auth/LoginPage'
import { useEnviarMovimientosPendientes } from '../features/pedidos/comandas/movimientosPendientes'
import { useTableroEnVivo } from '../features/pedidos/enVivo/tableroEnVivo'
import { useSesion } from '../features/auth/useSesion'
import { Button } from '../shared/ui/Button'
import { Cargando, Esqueleto } from '../shared/ui/Skeleton'
import { IconoAlerta, IconoReintentar } from '../shared/ui/icons'
import { AppRoutes } from './AppRoutes'
import { NOMBRE_LOCAL } from './local'
import { leerPlegada } from './menuLateral'

export default function App() {
  const { estado, iniciarSesion, cerrarSesion, reintentar } = useSesion()

  if (estado.fase === 'cargando') {
    // The shell's outline (light sidebar at its remembered width, phone bar, 48px top bar) while the session loads.
    const plegada = leerPlegada()
    return (
      <main className={plegada ? 'min-h-dvh lg:pl-16' : 'min-h-dvh lg:pl-48'}>
        <div className="h-[53px] border-b border-line bg-panel lg:hidden" aria-hidden="true" />
        <div
          className={`fixed inset-y-0 left-0 hidden border-r border-line bg-panel lg:block ${plegada ? 'w-16' : 'w-48'}`}
          aria-hidden="true"
        />
        <div className="hidden h-12 border-b border-line lg:block" aria-hidden="true" />
        <Cargando etiqueta="Cargando…">
          <div className="mx-auto max-w-[80rem] space-y-3 px-3 py-5 sm:px-6 lg:px-8 lg:pt-6">
            <Esqueleto className="h-7 w-48" />
            <Esqueleto className="h-4 w-full max-w-md" />
            <Esqueleto className="h-24 w-full" />
            <Esqueleto className="h-64 w-full" />
          </div>
        </Cargando>
      </main>
    )
  }

  if (estado.fase === 'error') {
    return (
      <main className="grid min-h-dvh place-items-center p-4 sm:p-6">
        <div className="w-full max-w-md overflow-hidden rounded-panel border border-line bg-panel">
          <div className="bg-rail px-5 py-3.5 text-rail-ink">
            <p className="text-lg font-semibold">{NOMBRE_LOCAL}</p>
            <p className="text-xs text-rail-soft">Empanadas Ops</p>
          </div>
          <div className="space-y-3 p-5">
            <div className="flex items-center gap-2.5 text-danger">
              <IconoAlerta className="size-5" />
              <h1 className="text-xl font-semibold">No se pudo conectar</h1>
            </div>
            <p className="text-base text-soft">{estado.mensaje}</p>
            <Button className="w-full" onClick={reintentar}>
              <IconoReintentar className="size-4" />
              Reintentar
            </Button>
          </div>
        </div>
      </main>
    )
  }

  if (estado.fase === 'anonimo') {
    return <LoginPage onLogin={iniciarSesion} aviso={estado.aviso} />
  }

  return (
    <>
      <TableroEnVivo />
      <AppRoutes usuario={estado.usuario} onLogout={cerrarSesion} />
    </>
  )
}

/**
 * The live board's one subscription (S2) and the sending of board moves made offline (S5): mounted
 * only with a session, so logging out stops both.
 */
function TableroEnVivo() {
  useTableroEnVivo()
  useEnviarMovimientosPendientes()
  return null
}
